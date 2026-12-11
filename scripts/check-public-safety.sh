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
content_rules=(
  'windows-home-path|-i|[A-Za-z]:[\\/]+User[s][\\/]+[^\\/"'\''[:space:]]'
  'git-bash-home-path||/[A-Za-z]/User[s]/[^/"'\''[:space:]]'
  'unix-home-path||(^|[^A-Za-z0-9._-])/(hom[e]|User[s])/[^/"'\''[:space:]]'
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

  # content_case <n> <description> <text>: stage a file holding <text>, expect exit 1.
  content_case() {
    local d ok=no
    d="$(new_repo "$1")"
    printf '%s\n' "$3" >"$d/notes.md"
    git -C "$d" add notes.md
    expect_exit 1 "$d" && ok=yes
    report "$ok" "$2" 1
  }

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
