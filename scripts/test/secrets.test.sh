#!/usr/bin/env bash
# Tests of ensure_secrets in scripts/lib/secrets.sh, on scratch files with dummy values.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/../.."
# shellcheck source=../lib/secrets.sh
. scripts/lib/secrets.sh

# The test has its own names, so a task that adds a credential does not change it.
SECRET_NAMES=(FIRST SECOND THIRD)

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
file="$work/secrets.env"
failures=0

# check <description> <command...>: the command must succeed.
check() {
  local description="$1"
  shift
  if "$@"; then
    printf 'PASS %s\n' "$description"
  else
    printf 'FAIL %s\n' "$description"
    failures=$((failures + 1))
  fi
}

value_of() { sed -n "s/^$1=//p" "$file"; }
is_value() { [ "$(value_of "$1")" = "$2" ]; }
is_generated() { [[ "$(value_of "$1")" =~ ^[A-Za-z0-9]{32}$ ]]; }
is_unchanged() { cmp -s "$file" "$work/before"; }
output_has() { grep -q -- "$1" "$work/output"; }
output_lacks() { ! output_has "$1"; }

# run <expected exit code: 0, or 1 for any failure>
run() {
  local got=0
  cp "$file" "$work/before" 2>/dev/null || : >"$work/before"
  (ensure_secrets "$file") >"$work/output" 2>&1 || got=1
  [ "$got" -eq "$1" ]
}

check 'missing file: succeeds' run 0
for name in "${SECRET_NAMES[@]}"; do check "missing file: generates $name" is_generated "$name"; done
check 'missing file: prints no value' output_lacks "$(value_of FIRST)"
check 'complete file: succeeds' run 0
check 'complete file: is unchanged' is_unchanged

printf '# comment\nFIRST=dummy1\nSECOND=dummy2' >"$file"
check 'no final newline: succeeds' run 0
check 'no final newline: keeps the last value' is_value SECOND dummy2
check 'no final newline: generates the missing name' is_generated THIRD
check 'no final newline: keeps the comment' grep -qx '# comment' "$file"

printf 'FIRST=dummy1\nSECOND=\nTHIRD=dummy3\n' >"$file"
check 'empty value: succeeds' run 0
check 'empty value: is replaced, the name stays on one line' is_generated SECOND
check 'empty value: keeps the other values' is_value THIRD dummy3

printf 'FIRST=dummy1\r\nSECOND=dummy2\r\n' >"$file"
check 'CRLF: fails' run 1
check 'CRLF: leaves the file alone' is_unchanged
check 'CRLF: says why' output_has 'CRLF'
check 'CRLF: prints no value' output_lacks dummy

printf 'FIRST=dummy1\nFIRST=dummy2\n' >"$file"
check 'name twice: fails' run 1
check 'name twice: leaves the file alone' is_unchanged
check 'name twice: names it' output_has FIRST
check 'name twice: prints no value' output_lacks dummy

# The new content is prepared in <file>.new. Whatever goes wrong, that file must not stay behind and
# the old file must be as it was. The functions below replace a step of ensure_secrets, in a subshell.
no_leftover() { [ ! -e "$file.new" ]; }
# shellcheck disable=SC2329 # ensure_secrets calls the replacement.
random_secret_fails() { (random_secret() { return 1; }; run 1); }
# shellcheck disable=SC2329 # ensure_secrets calls the replacement.
move_fails() { (mv() { return 1; }; run 1); }
# Stops the process that is about to move the finished file into place.
# shellcheck disable=SC2329 # ensure_secrets calls the replacement.
interrupted_before_move() { (mv() { kill -TERM "$BASHPID"; }; run 1); }
for problem in random_secret_fails move_fails interrupted_before_move; do
  printf 'FIRST=dummy1\n' >"$file"
  rm -f "$file.new"
  check "$problem: fails" "$problem"
  check "$problem: leaves the file alone" is_unchanged
  check "$problem: leaves no temporary file" no_leftover
done
rm -f "$file.new"

# Permissions. Some file systems do not keep them (Git Bash on NTFS), so ask this one first.
mode_of() { stat -c '%a' "$1"; }
: >"$work/probe"
chmod 644 "$work/probe"
open_mode="$(mode_of "$work/probe")"
chmod 600 "$work/probe"
if [ "$open_mode" = 644 ] && [ "$(mode_of "$work/probe")" = 600 ]; then
  is_private() { [ "$(mode_of "$file")" = 600 ]; }
  # Notes the mode of the temporary file while the passwords are being written to it.
  run_watched() {
    (
      # shellcheck disable=SC2329 # ensure_secrets calls the replacement.
      random_secret() {
        mode_of "$file.new" >>"$work/modes"
        printf 'dummydummydummydummydummydummy12'
      }
      run 0
    )
  }
  was_private_throughout() { [ "$(sort -u "$work/modes")" = 600 ]; }

  umask 022
  rm -f "$file" "$work/modes"
  check 'permissions, new file: succeeds' run_watched
  check 'permissions, new file: only the owner can read it' is_private
  check 'permissions, new file: nor was the temporary file open to others' was_private_throughout

  printf 'FIRST=dummy1\n' >"$file"
  chmod 600 "$file"
  rm -f "$work/modes"
  check 'permissions, name added to a 0600 file: succeeds' run_watched
  check 'permissions, name added to a 0600 file: only the owner can read it' is_private
  check 'permissions, name added to a 0600 file: nor was the temporary file open to others' was_private_throughout

  # Left by a run that was killed outright, readable by everyone.
  printf 'FIRST=dummy1\n' >"$file"
  : >"$file.new"
  chmod 644 "$file.new"
  rm -f "$work/modes"
  check 'permissions, old temporary file in the way: succeeds' run_watched
  check 'permissions, old temporary file in the way: only the owner can read the result' is_private
  check 'permissions, old temporary file in the way: its mode is not reused' was_private_throughout
else
  printf 'SKIP permissions: this file system does not keep file modes\n'
fi

[ "$failures" -eq 0 ] || { printf 'secrets.test.sh: %d failed\n' "$failures" >&2; exit 1; }
