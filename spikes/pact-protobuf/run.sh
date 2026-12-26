#!/usr/bin/env bash
# Trial: does Pact verify a Protobuf message between a TypeScript consumer and a Java provider?
#   1. the consumer test writes the contract into pacts/;
#   2. the Java provider verifies a valid message against it;
#   3. the provider builds broken messages; each run must fail and name the broken field.
# Exits 0 only when all three hold. Task 15 of stage 1 removes this directory and its CI job.
#
# Usage: bash spikes/pact-protobuf/run.sh
# Pact downloads its Protobuf plugin on first use into $PACT_PLUGIN_DIR (default: ~/.pact/plugins).
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")"

# Turns off the anonymous usage statistics Pact sends when it loads a plugin.
export PACT_DO_NOT_TRACK=true

contract='pacts/spike-notification-spike-wallet-ledger.json'
logs='provider/target/spike-logs'

step() {
  printf '== %s\n' "$1"
}

# verify <message kind>: runs the provider test and keeps its output in $logs/<kind>.log.
verify() {
  mise exec -- mvn -B -ntp -f provider/pom.xml "-Dspike.message=$1" test >"$logs/$1.log" 2>&1
}

# Prints the verification report, or the end of the log when Maven stopped before it.
report() {
  if grep -q 'Verifying a pact between' "$logs/$1.log"; then
    sed -n '/Verifying a pact between/,/Tests run:/p' "$logs/$1.log"
  else
    tail -n 40 "$logs/$1.log"
  fi
}

# expect_rejected <message kind> <field>: the verification must fail because of <field>.
expect_rejected() {
  step "provider: message \"$1\" must be rejected because of $2"
  if verify "$1"; then
    report "$1"
    printf 'run.sh: the contract accepted the broken message "%s"\n' "$1" >&2
    return 1
  fi
  report "$1"
  if ! grep -qF "body: \$.$2 " "$logs/$1.log"; then
    printf 'run.sh: the verification failed, but not because of the field "%s"\n' "$2" >&2
    return 1
  fi
}

rm -rf pacts provider/target/spike-logs
mkdir -p "$logs"

step "system: $(uname -s)"

step "consumer: install, generate, typecheck"
(
  cd consumer
  mise exec -- pnpm install --frozen-lockfile
  mise exec -- pnpm run generate
  mise exec -- pnpm run typecheck
)

step "consumer: test writes the contract"
(cd consumer && mise exec -- pnpm run test)
[ -f "$contract" ] || {
  printf 'run.sh: the consumer test did not write %s\n' "$contract" >&2
  exit 1
}
printf 'contract written: %s\n' "$contract"

step "plugin on disk"
plugins="${PACT_PLUGIN_DIR:-$HOME/.pact/plugins}"
du -sk "$plugins"/protobuf-*/ | awk '{ size = $1; sub(/^[0-9]+[ \t]+/, ""); n = split($0, p, /[\/\\]/); print p[n - 1] ": " size " KiB" }'

step "provider: valid message"
verify valid || {
  report valid
  exit 1
}
report valid

expect_rejected amount-as-string amount
expect_rejected amount-zero amount
expect_rejected transfer-id-empty transfer_id

printf '== spike passed\n'
