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
# The user folder is matched up to the next separator, quote or space; one
# character is enough, so names with spaces and paths with no trailing
# separator are caught. This also flags placeholders such as a user-name
# placeholder in angle brackets: docs must describe such paths in words.
# All three rules ignore case: Windows and the default macOS file system do,
# so a lower-case users folder is the same folder.
# Each regex spells one letter as a bracket class (User[s], hom[e]) so the
# regex text itself never matches the rule it implements.
content_rules=(
  'windows-home-path|-i|[A-Za-z]:[\\/]+User[s][\\/]+[^\\/"'\''[:space:]]+'
  'git-bash-home-path|-i|/[A-Za-z]/User[s]/[^/"'\''[:space:]]+'
  'unix-home-path|-i|(^|[^A-Za-z0-9._-])/(hom[e]|User[s])/[^/"'\''[:space:]]+'
)

# The only user folders that unix-home-path lets through: accounts that
# conventional container images and CI runners create, not people. The check
# works per line: each allowed path on the line is blanked out (see
# blank_allowed), then the rule runs on what is left, so a personal path next
# to an allowed one is still caught. Reasons and sources: decision record 0026.
#   node     unprivileged user of the official Node.js images
#   nonroot  non-root user of the distroless images tagged nonroot
#   runner   user of the GitHub-hosted Linux runners (workspace in its home)
# A URL path that starts with the same folder cannot be told apart from a
# file path by its text (an HTML attribute and a shell assignment look the
# same), so such URL paths stay blocked: write those links relative.
allowed_home_accounts=(node nonroot runner)

violations=0

flag() {
  printf '%s: %s\n' "$1" "$2"
  violations=$((violations + 1))
}

# blank_allowed <line>: prints <line> with every allowed path replaced by
# spaces. An allowed path is the lower-case home folder, then exactly one
# allowed account name (case-sensitive), where
#   - the character before it is the start of the line or not a name
#     character (letter, digit, dot, underscore, hyphen), as in the rule;
#   - the character after the name is the end of the line, a space, a quote,
#     or a slash that does not start a parent segment ("/.."); or a run of
#     sentence or code-span punctuation (backtick . , : ; and closing
#     parenthesis) followed by one of those. That punctuation is blanked too.
# Anything else (a longer name, a parent segment, another case) is left as
# it is, so the rule still sees it.
blank_allowed() {
  local rest="$1" out="" pre m after punct next before blank keep
  local pattern
  pattern="/hom[e]/($(IFS='|'; printf '%s' "${allowed_home_accounts[*]}"))"
  while [[ "$rest" =~ $pattern ]]; do
    m="${BASH_REMATCH[0]}"
    pre="${rest%%"$m"*}"
    after="${rest:$((${#pre} + ${#m}))}"
    before="$out$pre"
    keep=yes
    punct=""
    if [ -z "$before" ] || [[ "${before: -1}" != [A-Za-z0-9._-] ]]; then
      if [ -z "$after" ] || [[ "${after:0:1}" == [[:space:]\"\'] ]]; then
        keep=no
      elif [[ "${after:0:1}" == / ]]; then
        [[ "$after" == /..* ]] || keep=no
      else
        punct="${after%%[!\`.,:\;\)]*}"
        if [ -n "$punct" ]; then
          next="${after:${#punct}}"
          if [ -z "$next" ] || [[ "${next:0:1}" == [[:space:]\"\'/] ]]; then
            keep=no
          else
            punct=""
          fi
        fi
      fi
    fi
    if [ "$keep" = yes ]; then
      out="$before$m"
    else
      printf -v blank '%*s' $((${#m} + ${#punct})) ''
      out="$before$blank"
      after="${after:${#punct}}"
    fi
    rest="$after"
  done
  printf '%s' "$out$rest"
}

# line_violates <rule> <regex> <line>: succeeds when <line> breaks the rule
# (ignoring case), after allowed paths are blanked for unix-home-path.
line_violates() {
  local text="$3" rc=1
  [ "$1" = unix-home-path ] && text="$(blank_allowed "$text")"
  shopt -s nocasematch
  [[ "$text" =~ $2 ]] && rc=0
  shopt -u nocasematch
  return "$rc"
}

run_check() {
  local top path rule flags regex matches rc match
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
    # git grep finds the candidate lines; each is then checked as a whole by
    # line_violates. One line per hit: the file name, NUL (turned into \001,
    # which bash can hold), then the line. Each file is flagged once per rule.
    # shellcheck disable=SC2086
    matches="$(git -c core.quotePath=false grep --cached -I -z -E $flags -e "$regex" -- | tr '\000' '\001')" || rc=$?
    if [ "$rc" -gt 1 ]; then
      printf 'error: git grep failed for rule %s (exit %d)\n' "$rule" "$rc" >&2
      return 2
    fi
    local -A flagged=()
    if [ -n "$matches" ]; then
      while IFS= read -r match; do
        path="${match%%$'\001'*}"
        [ -n "${flagged[$path]:-}" ] && continue
        line_violates "$rule" "$regex" "${match#*$'\001'}" || continue
        flagged[$path]=1
        flag "$path" "$rule"
      done <<<"$matches"
    fi
    unset flagged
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

  local sep_win='\' users='Users' who='somebody' who_space='some body'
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

  # Accounts of container images and CI runners (allowed_home_accounts) are not personal.
  home_of() { printf '/%s/%s' 'home' "$1"; }
  text_case 16 "Node image user in a Dockerfile WORKDIR" 0 "WORKDIR $(home_of node)/app"
  text_case 17 "distroless non-root user as HOME" 0 "ENV HOME=$(home_of nonroot)"
  text_case 18 "GitHub runner workspace in pasted CI output" 0 "Run $(home_of runner)/work/repo/repo/scripts/check.sh"
  text_case 19 "allowed account in a code span, then punctuation" 0 "Use \`$(home_of node)\`, or $(home_of runner)."

  # A personal-looking name stays caught next to, inside or in the case of an allowed account.
  content_case 20 "personal home path on the same line as an allowed one" "$(home_of node)/app and $(home_of "$who")/app"
  content_case 21 "user folder that starts with an allowed account name" "path: $(home_of "node$who")/"
  content_case 22 "user folder that joins an allowed account name with punctuation" "path: $(home_of "node.$who")/"
  content_case 23 "allowed account name in another case" "path: $(home_of Node)/app"
  content_case 24 "allowed account name under an upper-case home folder" "path: $(printf '/%s/%s/' 'HOME' node)"
  content_case 25 "allowed account name under the macOS users folder" "path: $(printf '/%s/%s/' "$users" runner)"

  # A personal home path joined to an allowed one by a separator stays caught.
  local bq='`' alice
  alice="$(home_of alice)"
  content_case 26 "allowed path, colon, personal path" "$(home_of node):$alice"
  content_case 27 "bind mount from an allowed path to a personal one" "-v $(home_of runner):$alice/data"
  content_case 28 "PATH list with an allowed and a personal entry" "PATH=$(home_of node):$alice"
  content_case 29 "list of an allowed and a personal path" "[$(home_of node),$alice]"
  content_case 30 "allowed path, semicolon, personal path" "$(home_of node);$alice"
  content_case 31 "allowed path, closing parenthesis, personal path" "$(home_of node))$alice"
  content_case 32 "allowed path, backtick, personal path" "$(home_of node)$bq$alice"
  content_case 33 "allowed path that climbs out with a parent segment" "$(home_of node)/../alice"

  # Forms that were caught before this fix and stay caught.
  content_case 34 "allowed account name with a digit appended" "$(home_of runner2)"
  content_case 35 "allowed account name as a prefix of a longer name" "$(home_of nodejs-user)"
  content_case 36 "allowed account name under the macOS users folder, no slash after" "$(printf '/%s/%s' "$users" node)"
  content_case 37 "allowed account name with an upper-case first letter" "$(home_of Runner)"
  content_case 38 "allowed account name under an upper-case home folder, no slash after" "$(printf '/%s/%s' 'HOME' node)"
  content_case 39 "allowed path, semicolon, assignment of a personal path" "x=$(home_of node);y=$alice"
  content_case 40 "Git Bash home path in lower case with a capitalised name" "$(printf '/%s/%s/%s' 'c' 'users' 'Alice')"
  content_case 41 "Windows home path whose user folder is an allowed account name" "$(printf '%s:%s%s%s%s' 'C' "$sep_win" "$users" "$sep_win" node)"

  # Allowed forms with a separator after the allowed path.
  text_case 42 "PATH list of an allowed path and a system path" 0 "PATH=$(home_of node)/bin:/usr/bin"
  text_case 43 "bind mount from an allowed path to a system path" 0 "-v $(home_of runner)/work:/work"
  text_case 44 "allowed path in a code span at the end of a sentence" 0 "The image runs as $bq$(home_of nonroot)$bq."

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
