#!/usr/bin/env bash
# Tests of scripts/nx-maven.sh with a fake mise, which records how it was called and prints a canned
# Nx output. Needs neither Java nor Docker.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/../.."

failures=0
fail() {
  printf 'FAIL %s\n' "$1"
  sed 's/^/     | /' "$work/output"
  failures=$((failures + 1))
}

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir "$work/bin"
cat >"$work/bin/mise" <<'FAKE'
#!/usr/bin/env bash
printf '%s\n' "$*" >"$FAKE_DIR/arguments"
printf '%s\n' "${JDK_JAVA_OPTIONS:-}" >"$FAKE_DIR/java-options"
cat "$FAKE_DIR/nx-output"
exit "$FAKE_EXIT"
FAKE
chmod +x "$work/bin/mise"

# expect <case> <exit code of nx> <expected exit code> <nx output> [text the output must hold]
expect() {
  local code=0
  printf '%s\n' "$4" >"$work/nx-output"
  FAKE_DIR="$work" FAKE_EXIT="$2" PATH="$work/bin:$PATH" \
    bash scripts/nx-maven.sh run-many -t test >"$work/output" 2>&1 || code=$?
  [ "$code" -eq "$3" ] || fail "$1: exit code $code, expected $3"
  grep -qF -- "$4" "$work/output" || fail "$1: the output of Nx is not shown"
  if [ -n "${5:-}" ]; then
    grep -qF -- "$5" "$work/output" || fail "$1: the message does not hold: $5"
  elif grep -q '^nx-maven.sh:' "$work/output"; then
    fail "$1: reports a problem"
  fi
}

lost='NX_RESULT:{"task":"example:app:compile","result":{"success":true}}'
note='NOTE: Picked up JDK_JAVA_OPTIONS: -XX:ActiveProcessorCount=1'

unset JDK_JAVA_OPTIONS
expect 'a clean run' 0 0 'BUILD SUCCESS'
[ "$(cat "$work/arguments")" = 'exec -- pnpm nx run-many -t test --output-style=static' ] ||
  fail "a clean run: called mise with: $(cat "$work/arguments")"
[ "$(cat "$work/java-options")" = '-XX:ActiveProcessorCount=1' ] ||
  fail "a clean run: JDK_JAVA_OPTIONS was: $(cat "$work/java-options")"

expect 'a failed task keeps its exit code' 3 3 'BUILD FAILURE'
expect 'a lost result' 0 1 "$lost" 'example:app:compile'
expect 'a lost result in a failed run' 3 1 "$lost" 'example:app:compile'
expect 'a test JVM with the option' 0 1 "$note" 'test JVM'
# When the batch runner fails, @nx/maven prints its stderr, which holds the note of the runner itself.
expect 'the note of the runner in a failed run' 3 3 "$note"
expect 'the usual notes of other variables' 0 0 'Picked up JAVA_TOOL_OPTIONS: -Dexample=1'

JDK_JAVA_OPTIONS=-Dexample=1 expect 'an option of the caller' 0 0 'BUILD SUCCESS'
[ "$(cat "$work/java-options")" = '-Dexample=1 -XX:ActiveProcessorCount=1' ] ||
  fail "an option of the caller: JDK_JAVA_OPTIONS was: $(cat "$work/java-options")"

[ "$failures" -eq 0 ] || { printf 'nx-maven.test.sh: %d failed\n' "$failures" >&2; exit 1; }
printf 'nx-maven.test.sh: ok\n'
