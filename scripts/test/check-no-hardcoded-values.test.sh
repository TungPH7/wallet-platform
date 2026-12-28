#!/usr/bin/env bash
# Tests of scripts/check-no-hardcoded-values.sh. The check is a gate, so what matters most is that it
# never passes without having compared anything. Each case builds a small repository with its own values,
# which differ from the real ones, and runs the check on it.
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
template="$work/template"
repo="$work/repo"
: >"$work/output"

# put <file> <content>: writes a file of the case.
put() {
  mkdir -p "$(dirname "$repo/$1")"
  printf '%s\n' "$2" >"$repo/$1"
}
new_repo() {
  rm -rf "$repo"
  cp -R "$template" "$repo"
}
check() { bash scripts/check-no-hardcoded-values.sh "$repo" >"$work/output" 2>&1; }

# expect_hit <case> <file:line>: the check reports that line and exits 1.
expect_hit() {
  local code=0
  check || code=$?
  [ "$code" -eq 1 ] || fail "$1: exit code $code, expected 1"
  grep -qF -- "$2:" "$work/output" || fail "$1: does not name $2"
}
expect_pass() {
  check || fail "$1: exit code $?, expected 0"
}
# expect_refusal <case> <text>: the check cannot do its work, says why, and does not pass.
expect_refusal() {
  local code=0
  check || code=$?
  [ "$code" -eq 2 ] || fail "$1: exit code $code, expected 2"
  grep -qF -- "$2" "$work/output" || fail "$1: the message does not hold: $2"
}

# A clean repository: two tenant files, two sample data files, images with every form of a name.
repo="$template"
put deploy/tenants/tenants.local.yaml 'walletplatform:
  tenants:
    - id: gamma
      host: gamma.example.test'
put deploy/tenants/tenants.other.yaml 'walletplatform:
  tenants:
    - {id: delta, host: delta.example.test}'
put test-fixtures/two-tenants/tenants.yaml 'walletplatform:
  tenants:
    - {id: epsilon, host: epsilon.example.test}'
put deploy/tenants/sample-data.yaml "tenants:
  - tenantId: gamma
    users:
      - {id: 11111111-aaaa-4aaa-8aaa-000000000001, walletNumber: '0000000071'}"
put test-fixtures/two-tenants/sample-data.yaml "tenants:
  - tenantId: epsilon
    users:
      - {id: 22222222-bbbb-4bbb-8bbb-000000000002, walletNumber: '0000000072'}"
put deploy/versions.env '# comment
PLAIN_IMAGE=storedb:1.2@sha256:00ff
NESTED_IMAGE=registry.test:5000/team/broker:3@sha256:00ff
RUNTIME_IMAGE=node:1.2-slim@sha256:00ff
SOME_PORT=1234'
put services/ledger/src/main/java/App.java 'class App {}'
put services/web/package.json '{}'
put services/web/src/main.ts 'export {};'
put libs/ts/kit/package.json '{}'
git -C "$template" init -q
repo="$work/repo"

new_repo
expect_pass 'a clean repository'

APP=services/ledger/src/main/java/App.java
WEB=services/web/src/main.ts

# One run for all of these: each is a line of its own in a Java file, and every line must be reported.
new_repo
: >"$repo/$APP"
names=()
while IFS='|' read -r name text; do
  names+=("$name")
  printf '%s\n' "$text" >>"$repo/$APP"
done <<'CASES'
tenant id as a string literal|String t = "gamma";
tenant id as a word of a comment|// only for gamma, for now
tenant id next to a hyphen and a slash|"/realms/gamma-x"
tenant id at the end of the line|// gamma
tenant id of the second tenant file|"delta"
tenant id of the test fixtures|"epsilon"
host|"gamma.example.test"
user id|"11111111-aaaa-4aaa-8aaa-000000000001"
user id of the test fixtures|"22222222-bbbb-4bbb-8bbb-000000000002"
wallet number|"0000000071"
wallet number of the test fixtures|"0000000072"
image with a tag|"storedb:9"
image with a digest|"storedb@sha256:12"
image behind a registry|"docker.io/library/storedb:9"
image of a registry with a port|"registry.test:5000/team/broker:9"
image as the default of a shell variable|${X:-storedb:9}
image with a tag from a variable|`storedb:${tag}`
tenant id right after a newline escape|"x\ngamma"
tenant id after an escaped backslash and a tab escape|"\\\tgamma"
tenant id right after a Unicode escape|"\u000agamma"
wallet number right after a hexadecimal escape|"\x0a0000000071"
image right after a newline escape|"\nstoredb:9"
CASES
check || true
for i in "${!names[@]}"; do
  grep -qF -- "$APP:$((i + 1)):" "$work/output" || fail "not found: ${names[$i]}"
done

# None of these may be reported, in Java or TypeScript.
new_repo
cat >"$repo/$APP" <<'CASES'
tenant id inside a longer word: "gammaray" "ungamma" "gamma2" "gamma_x" "myGamma"
wallet number inside a longer number: "10000000071" "00000000710"
host with other characters for its dots: "gammaXexampleXtest" "xgamma_example_test"
longer word after an escaped backslash: "dir\\ngamma" "dir\\\\tgamma" "dir\\nstoredb:1"
longer word after an escape: "\nngamma" "\ngammaray" "\nmystoredb:1"
image name without a tag: "storedb" storedb: the store; storedb, "registry.test:5000/team/broker"
image name inside a longer name: "mystoredb:1" "my-storedb:1" "storedb-x:1" "storedb2:1"
image name with other characters for its dots: "registryXtest:5000/team/broker:3"
CASES
cp "$repo/$APP" "$repo/$WEB"
expect_pass 'texts that only look like a value'

# The image named node shares its name with the prefix of the modules that are built into Node. A quoted
# specifier of such a module is no image; every other text after "node:" is one.
new_repo
cat >"$repo/$WEB" <<'CASES'
import { readFileSync } from 'node:fs';
import { readFile } from "node:fs/promises";
import test from 'node:test';
const path = require('node:path');
const os = await import("node:os");
import { a } from 'node:fs'; import { b } from "node:url";
CASES
expect_pass 'modules that are built into Node'

new_repo
: >"$repo/$WEB"
names=()
while IFS='|' read -r name text; do
  names+=("$name")
  printf '%s\n' "$text" >>"$repo/$WEB"
done <<'CASES'
node with a version|'node:24'
node with a version and a variant|'node:24.1.0-slim'
node with a named tag|'node:lts'
node with a tag from a variable|`node:${tag}`
node with a tag from a format|'node:%s'
node with a digest|'node@sha256:12'
node with a word that is no built-in module|'node:nosuchmodule'
a built-in module that only starts the word|'node:fsx'
a built-in module that only starts a tag with a hyphen|'node:test-image'
a built-in module with a digest|'node:test@sha256:12'
a built-in module with a subpath that does not exist|'node:fs/nosuchpath'
a built-in module without quotes|FROM node:test
a built-in module between two kinds of quotes|'node:fs"
a built-in module in a longer string|'docker run node:test'
node behind a registry|'docker.io/library/node:fs'
an import and an image on one line|import 'node:fs'; const image = 'node:24';
an image and an import on one line|const image = 'node:24'; import 'node:fs';
an import and another image on one line|import 'node:fs'; const image = 'storedb:9';
another image with the name of a built-in module|'storedb:fs'
CASES
check || true
for i in "${!names[@]}"; do
  grep -qF -- "$WEB:$((i + 1)):" "$work/output" || fail "not found: ${names[$i]}"
done

# The list of built-in modules comes from Node. Without it the check cannot tell the two apart.
new_repo
put "$WEB" "import { readFileSync } from 'node:fs';"
real_mise="$(command -v mise)"
mkdir -p "$work/bin"
cat >"$work/bin/mise" <<'FAKE'
#!/usr/bin/env bash
if [ "$3" = node ]; then exit "$FAKE_NODE_EXIT"; fi
exec "$REAL_MISE" "$@"
FAKE
chmod +x "$work/bin/mise"
for code in 0 1; do
  REAL_MISE="$real_mise" FAKE_NODE_EXIT="$code" PATH="$work/bin:$PATH" \
    expect_refusal "no list of built-in modules, node exits $code" 'built-in modules'
done

# Where the check looks. Values of tenants: production code only. Images: tests as well.
new_repo
: >"$work/expected"
while IFS='|' read -r file kinds; do
  put "$file" '"gamma"
"storedb:9"'
  case " $kinds " in *' value '*) printf '%s:1\n' "$file" >>"$work/expected" ;; esac
  case " $kinds " in *' image '*) printf '%s:2\n' "$file" >>"$work/expected" ;; esac
done <<'PLACES'
services/ledger/src/main/resources/application.yaml|value image
services/ledger/src/main/java/With Space.java|value image
libs/java/kit/src/main/java/Kit.java|value image
services/web/src/deep/er/page.tsx|value image
libs/ts/kit/src/index.ts|value image
services/web/src/latest.ts|value image
services/web/src/main.spec.ts|image
services/web/src/main.test.ts|image
services/ledger/src/test/java/AppTest.java|image
services/ledger/Dockerfile|image
libs/ts/kit/test/kit.test.ts|image
apps/site/config.js|image
deploy/test/realms.test.ts|image
deploy/compose/infra.yaml|
docs/page.md|
scripts/run.sh|
PLACES
check || true
sed -n 's/^\(.*:[0-9]*\):".*/\1/p' "$work/output" | LC_ALL=C sort >"$work/found"
LC_ALL=C sort "$work/expected" | diff - "$work/found" || fail 'looks in other places than it should (expected <, found >)'

new_repo
put .gitignore 'dist/'
put services/web/src/dist/out.js '"gamma" "storedb:9"'
expect_pass 'a file that git ignores'

new_repo
printf 'one\r\n"gamma"\r\n' >"$repo/$APP"
expect_hit 'CRLF line endings in the code' "$APP:2"

new_repo
printf 'gamma' >"$repo/$APP"
expect_hit 'a last line without a newline' "$APP:1"

new_repo
printf 'x\0y\n"gamma"\n' >"$repo/$APP"
expect_hit 'a file with a zero byte' "$APP:2"

new_repo
printf 'PLAIN_IMAGE=storedb:1.2@sha256:00ff\r\n' >"$repo/deploy/versions.env"
put "$APP" '"storedb:9"'
expect_hit 'CRLF line endings in versions.env' "$APP:1"

new_repo
put "$APP" '"gamma"'
put "$WEB" '"delta" "storedb:9"'
expect_hit 'both kinds in one run: Java' "$APP:1"
expect_hit 'both kinds in one run: TypeScript' "$WEB:1"

new_repo
git -C "$repo" add .
rm "$repo/$WEB"
expect_pass 'a tracked file that was deleted'

# Without its inputs the check has nothing to compare, and must say so.
for file in deploy/tenants/sample-data.yaml test-fixtures/two-tenants/tenants.yaml \
  test-fixtures/two-tenants/sample-data.yaml deploy/versions.env; do
  new_repo
  rm "$repo/$file"
  expect_refusal "without $file" "$file"
done
new_repo
rm "$repo/deploy/tenants/tenants.local.yaml" "$repo/deploy/tenants/tenants.other.yaml"
expect_refusal 'without a tenant file' 'deploy/tenants/tenants*.yaml'

while IFS='|' read -r name file content; do
  new_repo
  put "$file" "$content"
  expect_refusal "$name" "$file"
done <<'BROKEN'
an empty tenant file|deploy/tenants/tenants.local.yaml|
a tenant file of another shape|deploy/tenants/tenants.local.yaml|tenants: [{id: gamma, host: gamma.example.test}]
a tenant without a host|deploy/tenants/tenants.local.yaml|walletplatform: {tenants: [{id: gamma}]}
a tenant file that is not YAML|deploy/tenants/tenants.local.yaml|a: [
a user without a wallet number|deploy/tenants/sample-data.yaml|tenants: [{users: [{id: x}]}]
a sample data file without users|deploy/tenants/sample-data.yaml|tenants: []
no image in versions.env|deploy/versions.env|SOME_PORT=1234
an image without a value|deploy/versions.env|PLAIN_IMAGE=
BROKEN

# git lists a repository inside this one as a directory, which grep cannot read.
new_repo
put services/web/src/nested/code.ts '"gamma"'
git -C "$repo/services/web/src/nested" init -q
expect_refusal 'code that cannot be read' 'grep could not read every file'

new_repo
rm -rf "$repo/services" "$repo/libs"
expect_refusal 'nothing to scan' 'no production code'

new_repo
rm -rf "$repo/.git"
expect_refusal 'not a git repository' 'git'

[ "$failures" -eq 0 ] || { printf 'check-no-hardcoded-values.test.sh: %d failed\n' "$failures" >&2; exit 1; }
printf 'check-no-hardcoded-values.test.sh: ok\n'
