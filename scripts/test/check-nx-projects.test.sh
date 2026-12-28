#!/usr/bin/env bash
# Tests of the contract rules in scripts/check-nx-projects.sh. A copy of the script runs in a small workspace
# with one Maven module (the provider) and one package (the consumer). A fake mise answers for pnpm and Nx and
# runs the real node. Needs neither Nx nor Docker.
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
mkdir -p "$work/bin" "$work/repo/scripts" "$work/repo/ledger/src/main" "$work/repo/consumer"
cp scripts/check-nx-projects.sh "$work/repo/scripts/"

REAL_NODE="$(mise exec -- node -p process.execPath)"
export REAL_NODE FAKE_DIR="$work"
cat >"$work/bin/mise" <<'FAKE'
#!/usr/bin/env bash
shift 2 # exec --
case "$*" in
  "node "*) shift && exec "$REAL_NODE" "$@" ;;
  "pnpm -r ls "*)
    "$REAL_NODE" -p 'JSON.stringify([{ name: "consumer", path: require("node:path").resolve("consumer") }])'
    ;;
  "pnpm nx show projects --with-target pact-generate --json") cat "$FAKE_DIR/generate" ;;
  "pnpm nx show projects --with-target pact-verify --json") cat "$FAKE_DIR/verify" ;;
  "pnpm nx show projects --with-target "*) printf '["example:root","example:ledger","consumer"]\n' ;;
  "pnpm nx show project example:ledger --json")
    printf '{"targets":{"pact-verify":{"dependsOn":%s}}}\n' "$(cat "$FAKE_DIR/depends-on")"
    ;;
  *) printf 'the fake mise does not know: %s\n' "$*" >&2 && exit 9 ;;
esac
FAKE
chmod +x "$work/bin/mise"

cat >"$work/repo/pom.xml" <<'POM'
<project><groupId>example</groupId><artifactId>root</artifactId><modules><module>ledger</module></modules></project>
POM
cat >"$work/repo/ledger/pom.xml" <<'POM'
<project><parent><groupId>example</groupId></parent><artifactId>ledger</artifactId>
<profiles><profile><id>pact-provider</id></profile></profiles></project>
POM

with_script='{ "scripts": { "test": "x", "pact-generate": "x" } }'
without_script='{ "scripts": { "test": "x" } }'
named='["process-test-classes",{"projects":["consumer"],"target":"pact-generate"}]'

# expect <case> <expected exit code> <package.json> <projects with pact-generate> <projects with pact-verify>
#        <dependsOn of pact-verify> <text the output must hold>
expect() {
  local code=0
  printf '%s\n' "$3" >"$work/repo/consumer/package.json"
  printf '%s\n' "$4" >"$work/generate"
  printf '%s\n' "$5" >"$work/verify"
  printf '%s\n' "$6" >"$work/depends-on"
  PATH="$work/bin:$PATH" bash "$work/repo/scripts/check-nx-projects.sh" >"$work/output" 2>&1 || code=$?
  [ "$code" -eq "$2" ] || fail "$1: exit code $code, expected $2"
  grep -qF -- "$7" "$work/output" || fail "$1: the output does not hold: $7"
}

expect 'both targets, connected' 0 \
  "$with_script" '["consumer"]' '["example:ledger"]' "$named" 'check-nx-projects: ok'
expect 'the short form of the dependency' 0 \
  "$with_script" '["consumer"]' '["example:ledger"]' '["consumer:pact-generate"]' 'check-nx-projects: ok'
expect 'the script of the consumer is gone' 1 \
  "$without_script" '[]' '["example:ledger"]' "$named" \
  'no project "consumer" with the target "pact-generate" (the target pact-verify of example:ledger depends on it)'
expect 'the script is there, but Nx has no target' 1 \
  "$with_script" '[]' '["example:ledger"]' "$named" 'no project "consumer" with the target "pact-generate"'
expect 'the dependency is gone' 1 \
  "$with_script" '["consumer"]' '["example:ledger"]' '["process-test-classes"]' \
  'the target "pact-verify" of "example:ledger" depends on no target "pact-generate"'
expect 'no dependsOn at all' 1 \
  "$with_script" '["consumer"]' '["example:ledger"]' 'null' 'depends on no target "pact-generate"'
expect 'the script and the dependency are both gone' 1 \
  "$without_script" '[]' '["example:ledger"]' '[]' 'depends on no target "pact-generate"'
expect 'the contract of another package is verified' 1 \
  "$with_script" '["consumer","other"]' '["example:ledger"]' '["other:pact-generate"]' \
  'no target "pact-verify" depends on "pact-generate" of "consumer"'
expect 'the provider lost its target' 1 \
  "$with_script" '["consumer"]' '[]' "$named" 'no project "example:ledger" with the target "pact-verify"'

[ "$failures" -eq 0 ] || { printf 'check-nx-projects.test.sh: %d failed\n' "$failures" >&2; exit 1; }
printf 'check-nx-projects.test.sh: ok\n'
