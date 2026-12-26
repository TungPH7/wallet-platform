#!/usr/bin/env bash
# Public-safety check for tracked files.
#
# Usage:
#   bash scripts/check-public-safety.sh              check the current git repo
#   bash scripts/check-public-safety.sh --self-test  prove the check catches every rule
#
# Prints each violation as "file: rule" and exits 1 when any is found.
set -euo pipefail

script_path="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/$(basename "${BASH_SOURCE[0]}")"

# Rules on tracked file contents: name, extra git-grep flags, extended regex.
# A match needs only the first character of the user name after the home
# directory, so names with spaces and paths with no trailing separator are
# caught. This also flags placeholders such as a user-name placeholder in
# angle brackets: docs must describe such paths in words.
# Each regex spells one letter as a bracket class (User[s], hom[e]) so the
# regex text itself never matches the rule it implements.
# All three rules ignore case: Windows and the default macOS file system do,
# so a lower-case users folder is the same folder. There is no allow list:
# every home path is caught, including the home folders of the accounts that
# container images and CI runners create (decision record 0026).
content_rules=(
  'windows-home-path|-i|[A-Za-z]:[\\/]+User[s][\\/]+[^\\/"'\''[:space:]]'
  'git-bash-home-path|-i|/[A-Za-z]/User[s]/[^/"'\''[:space:]]'
  'unix-home-path|-i|(^|[^A-Za-z0-9._-])/(hom[e]|User[s])/[^/"'\''[:space:]]'
)

violations=0

flag() {
  printf '%s: %s\n' "$1" "$2"
  violations=$((violations + 1))
}

run_check() {
  local top path rule flags regex matches rc
  top="$(git rev-parse --show-toplevel)"
  cd "$top"

  # Rules on tracked file paths, read from the index.
  while IFS= read -r -d '' path; do
    case "/$path" in
      */raw-expectiation.txt) flag "$path" "private-notes-file" ;;
      */.claude/settings.local.json) flag "$path" "local-claude-settings" ;;
    esac
  done < <(git -c core.quotePath=false ls-files -z)

  # Rules on tracked text contents (staged version; binary files skipped).
  local entry
  for entry in "${content_rules[@]}"; do
    rule="${entry%%|*}"
    flags="${entry#*|}"; flags="${flags%%|*}"
    regex="${entry#*|*|}"
    rc=0
    # shellcheck disable=SC2086
    matches="$(git -c core.quotePath=false grep --cached -I -l -E $flags -e "$regex" --)" || rc=$?
    if [ "$rc" -gt 1 ]; then
      printf 'error: git grep failed for rule %s (exit %d)\n' "$rule" "$rc" >&2
      return 2
    fi
    if [ -n "$matches" ]; then
      while IFS= read -r path; do
        flag "$path" "$rule"
      done <<<"$matches"
    fi
  done

  if [ "$violations" -ne 0 ]; then
    printf 'public-safety: %d violation(s)\n' "$violations" >&2
    return 1
  fi
  printf 'public-safety: no violations\n'
}

# ---------------------------------------------------------------------------
# Self-test: build throwaway git repos, stage one violating file per case,
# and require exit 1 for each; a clean repo must exit 0.
# The violating strings are assembled at runtime so this file never matches
# its own rules.
# ---------------------------------------------------------------------------

self_test() {
  local tmp_root failures=0 case_no=0
  tmp_root="$(mktemp -d)"
  # shellcheck disable=SC2064
  trap "rm -rf '$tmp_root'" EXIT

  local sep_win="\\" users='Users' who='somebody' who_space='some body'
  local win_home unix_c_home linux_home mac_home
  local win_home_space unix_c_home_space win_home_bare linux_home_quoted
  win_home="$(printf '%s:%s%s%s%s%s' 'C' "$sep_win" "$users" "$sep_win" "$who" "$sep_win")"
  unix_c_home="$(printf '/%s/%s/%s/' 'c' "$users" "$who")"
  linux_home="$(printf '/%s/%s/' 'home' "$who")"
  mac_home="$(printf '/%s/%s/' "$users" "$who")"
  win_home_space="$(printf '%s:%s%s%s%s%s' 'C' "$sep_win" "$users" "$sep_win" "$who_space" "$sep_win")"
  unix_c_home_space="$(printf '/%s/%s/%s/' 'c' "$users" "$who_space")"
  win_home_bare="$(printf '%s:%s%s%s%s' 'C' "$sep_win" "$users" "$sep_win" "$who")"
  linux_home_quoted="$(printf '{"dir": "/%s/%s"}' 'home' "$who")"

  new_repo() {
    local dir="$tmp_root/case-$1"
    mkdir -p "$dir"
    git -C "$dir" -c init.defaultBranch=main init -q
    git -C "$dir" config core.autocrlf false
    git -C "$dir" config core.safecrlf false
    printf 'harmless content\n' >"$dir/README.md"
    git -C "$dir" add README.md
    printf '%s' "$dir"
  }

  # expect_exit <expected> <dir>: run the real check inside <dir>.
  expect_exit() {
    local expected="$1" dir="$2" got=0
    (cd "$dir" && bash "$script_path" >/dev/null 2>&1) || got=$?
    [ "$got" -eq "$expected" ]
  }

  report() {
    local ok="$1" desc="$2" expected="$3"
    case_no=$((case_no + 1))
    if [ "$ok" = yes ]; then
      printf 'PASS case %d: %s (exit %s)\n' "$case_no" "$desc" "$expected"
    else
      printf 'FAIL case %d: %s (expected exit %s)\n' "$case_no" "$desc" "$expected"
      failures=$((failures + 1))
    fi
  }

  # text_case <n> <description> <expected exit> <text>: stage a file holding <text>.
  text_case() {
    local d ok=no
    d="$(new_repo "$1")"
    printf '%s\n' "$4" >"$d/notes.md"
    git -C "$d" add notes.md
    expect_exit "$3" "$d" && ok=yes
    report "$ok" "$2" "$3"
  }
  # content_case <n> <description> <text>: a violation, expect exit 1.
  content_case() { text_case "$1" "$2" 1 "$3"; }

  local dir ok

  dir="$(new_repo 1)"
  printf 'private notes\n' >"$dir/raw-expectiation.txt"
  git -C "$dir" add -f raw-expectiation.txt
  ok=no; expect_exit 1 "$dir" && ok=yes
  report "$ok" "tracked file named raw-expectiation.txt" 1

  dir="$(new_repo 2)"
  mkdir -p "$dir/.claude"
  printf '{}\n' >"$dir/.claude/settings.local.json"
  git -C "$dir" add -f .claude/settings.local.json
  ok=no; expect_exit 1 "$dir" && ok=yes
  report "$ok" "tracked file .claude/settings.local.json" 1

  dir="$(new_repo 3)"
  printf 'path: %s\n' "$win_home" >"$dir/notes.md"
  git -C "$dir" add notes.md
  ok=no; expect_exit 1 "$dir" && ok=yes
  report "$ok" "text file containing a Windows home path (drive, Users, name)" 1

  dir="$(new_repo 4)"
  printf 'path: %s\n' "$unix_c_home" >"$dir/notes.md"
  git -C "$dir" add notes.md
  ok=no; expect_exit 1 "$dir" && ok=yes
  report "$ok" "text file containing a Git Bash home path (drive letter, Users, name)" 1

  dir="$(new_repo 5)"
  printf 'path: %s\n' "$linux_home" >"$dir/linux.md"
  git -C "$dir" add linux.md
  ok=no
  if expect_exit 1 "$dir"; then
    git -C "$dir" rm -q --cached linux.md
    rm -f "$dir/linux.md"
    printf 'path: %s\n' "$mac_home" >"$dir/mac.md"
    git -C "$dir" add mac.md
    expect_exit 1 "$dir" && ok=yes
  fi
  report "$ok" "text file containing a Linux or macOS home path (home or Users, then a name)" 1

  content_case 6 "text file containing a Windows home path whose user folder has a space" "path: $win_home_space"
  content_case 7 "text file containing a Git Bash home path whose user folder has a space" "path: $unix_c_home_space"
  content_case 8 "text file containing a Windows home path with no trailing separator" "path: $win_home_bare"
  content_case 9 "text file containing a Linux home path that ends at a closing quote" "$linux_home_quoted"

  dir="$(new_repo 10)"
  ok=no; expect_exit 0 "$dir" && ok=yes
  report "$ok" "clean repo" 0

  # Case variants: the home-path rules ignore case, as Windows and macOS file systems do.
  content_case 11 "Git Bash home path with a lower-case users folder" "path: $(printf '/%s/%s/%s/' 'c' 'users' "$who")"
  content_case 12 "Git Bash home path with an upper-case drive letter" "path: $(printf '/%s/%s/%s/' 'C' "$users" "$who")"
  content_case 13 "macOS home path with a lower-case users folder" "path: $(printf '/%s/%s/' 'users' "$who")"
  content_case 14 "Linux home path with an upper-case home folder" "path: $(printf '/%s/%s/' 'HOME' "$who")"
  content_case 15 "Windows home path in lower case" "path: $(printf '%s:%s%s%s%s' 'c' "$sep_win" 'users' "$sep_win" "$who")"

  # Home folders of the accounts that container images and CI runners create
  # (node, nonroot, runner) are caught like any other: there is no allow list
  # (decision record 0026). These pin that behaviour.
  home_of() { printf '/%s/%s' 'home' "$1"; }
  content_case 16 "Node image user in a Dockerfile WORKDIR" "WORKDIR $(home_of node)/app"
  content_case 17 "distroless non-root user as HOME" "ENV HOME=$(home_of nonroot)"
  content_case 18 "GitHub runner workspace in pasted CI output" "Run $(home_of runner)/work/repo/repo/scripts/check.sh"
  content_case 19 "service account in a code span, then punctuation" "Use \`$(home_of node)\`, or $(home_of runner)."

  # Personal-looking names next to, inside or in another case of a service account.
  content_case 20 "personal home path on the same line as a service account one" "$(home_of node)/app and $(home_of "$who")/app"
  content_case 21 "user folder that starts with a service account name" "path: $(home_of "node$who")/"
  content_case 22 "user folder that joins a service account name with punctuation" "path: $(home_of "node.$who")/"
  content_case 23 "service account name in another case" "path: $(home_of Node)/app"
  content_case 24 "service account name under an upper-case home folder" "path: $(printf '/%s/%s/' 'HOME' node)"
  content_case 25 "service account name under the macOS users folder" "path: $(printf '/%s/%s/' "$users" runner)"

  # A personal home path joined to a service account one by a separator.
  local bq='`' alice
  alice="$(home_of alice)"
  content_case 26 "service account path, colon, personal path" "$(home_of node):$alice"
  content_case 27 "bind mount from a service account path to a personal one" "-v $(home_of runner):$alice/data"
  content_case 28 "PATH list with a service account and a personal entry" "PATH=$(home_of node):$alice"
  content_case 29 "list of a service account and a personal path" "[$(home_of node),$alice]"
  content_case 30 "service account path, semicolon, personal path" "$(home_of node);$alice"
  content_case 31 "service account path, closing parenthesis, personal path" "$(home_of node))$alice"
  content_case 32 "service account path, backtick, personal path" "$(home_of node)$bq$alice"
  content_case 33 "service account path that climbs out with a parent segment" "$(home_of node)/../alice"

  # Other forms of a home path.
  content_case 34 "service account name with a digit appended" "$(home_of runner2)"
  content_case 35 "service account name as a prefix of a longer name" "$(home_of nodejs-user)"
  content_case 36 "service account name under the macOS users folder, no slash after" "$(printf '/%s/%s' "$users" node)"
  content_case 37 "service account name with an upper-case first letter" "$(home_of Runner)"
  content_case 38 "service account name under an upper-case home folder, no slash after" "$(printf '/%s/%s' 'HOME' node)"
  content_case 39 "service account path, semicolon, assignment of a personal path" "x=$(home_of node);y=$alice"
  content_case 40 "Git Bash home path in lower case with a capitalised name" "$(printf '/%s/%s/%s' 'c' 'users' 'Alice')"
  content_case 41 "Windows home path whose user folder is a service account name" "$(printf '%s:%s%s%s%s' 'C' "$sep_win" "$users" "$sep_win" node)"
  content_case 42 "PATH list of a service account path and a system path" "PATH=$(home_of node)/bin:/usr/bin"
  content_case 43 "bind mount from a service account path to a system path" "-v $(home_of runner)/work:/work"
  content_case 44 "service account path in a code span at the end of a sentence" "The image runs as $bq$(home_of nonroot)$bq."

  # A personal home path behind a later parent segment (forms that passed the
  # second allow list).
  content_case 45 "service account path, dot segment, parent segment, personal name" "$(home_of node)/./../alice"
  content_case 46 "service account path, empty segment, parent segment, personal name" "$(home_of node)//../alice"
  content_case 47 "service account path, two segments down, two parent segments up" "$(home_of node)/app/../../alice"
  content_case 48 "runner workspace, two parent segments up, personal name" "$(home_of runner)/work/../../alice"
  content_case 49 "service account name with a dot, then a parent segment" "$(home_of node.)/../alice"
  content_case 50 "service account path with backslash parent segments" "$(home_of node)/.\\..\\alice"
  content_case 51 "service account path with a URL-encoded parent segment" "$(home_of node)/%2e%2e/alice"
  content_case 52 "service account name with two dots, then a personal name" "$(home_of node..)/alice"
  content_case 53 "service account name, comma, parent segment, personal name" "$(home_of node,)/../alice"
  content_case 54 "service account path in an HTML link" "href=\"$(home_of node)/x\""

  if [ "$failures" -ne 0 ]; then
    printf 'self-test FAILED: %d of %d cases\n' "$failures" "$case_no"
    return 1
  fi
  printf 'self-test passed: %d cases\n' "$case_no"
}

case "${1:-}" in
  --self-test) self_test ;;
  "") run_check ;;
  *)
    printf 'usage: %s [--self-test]\n' "$0" >&2
    exit 2
    ;;
esac
