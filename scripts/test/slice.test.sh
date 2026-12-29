#!/usr/bin/env bash
# Guards the boundary of scripts/slice.sh: whatever the caller has in the environment, every Docker
# call it makes is limited to the Compose project of this repository. Other projects share the Docker
# daemon, and `down` removes containers and volumes.
#
# It needs no Docker. A copy of the script runs in a scratch directory with a fake `docker` first on
# PATH, which records each call. This proves what slice.sh asks for, not what Compose does with it.
# seed-identity.sh is replaced too: it talks to Keycloak over HTTP and makes no Docker call.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/../.."

PROJECT=wallet-platform
failures=0

fail() {
  printf 'FAIL %s\n' "$1"
  failures=$((failures + 1))
}

# 1. Compose is called in one place of slice.sh and nowhere else in the repository, unless the file is
# listed here with the reason. A listed file must itself pass the project name of the slice with
# --project-name, an explicit --env-file, and no inherited COMPOSE_* variable; the review checks that.
allowed=(
  # 'path/to/file' # reason
  'scripts/test/slice.test.sh' # the examples just below, which are never run
  'pnpm-lock.yaml' # names the npm package docker-compose, a dependency of testcontainers; it runs nothing
)
# Finds docker, or docker.exe, then any global options, then compose; the words may be separate
# arguments in quotes. Also the older command with a hyphen.
quote="['\"\`]"
gap='[[:space:],[]+'
option="${quote}?--?[[:alpha:]][^[:space:],'\"\`]*${quote}?"
option_value="${quote}?[^-[:space:],'\"\`][^[:space:],'\"\`]*${quote}?"
compose_call="docker(\\.exe)?(-compose|${quote}?(${gap}${option}(${gap}${option_value})?)*${gap}${quote}?compose)([^[:alnum:]_./-]|\\.exe|\$)"

while IFS= read -r example; do
  grep -qE "$compose_call" <<<"$example" || fail "the scan misses: $example"
done <<'CALLS'
docker compose up
docker.exe compose up
docker-compose down
docker-compose.exe down
docker --context x compose up
docker --context=x --debug compose
docker -H tcp://127.0.0.1:1 compose up
"$(docker compose ps)"
spawn('docker', ['compose', 'up'])
spawn("docker.exe", ["--context", "x", "compose", "up"])
CALLS
while IFS= read -r example; do
  if grep -qE "$compose_call" <<<"$example"; then fail "the scan wrongly reports: $example"; fi
done <<'OTHERS'
docker ps --filter label=com.docker.compose.project=x
docker run --rm image compose
docker cp deploy/compose/infra.yaml x:/
OTHERS

# Markdown and comment lines are skipped.
calls="$(git grep -nIE "$compose_call" -- ':!*.md' |
  grep -vE '^[^:]+:[0-9]+:[[:space:]]*(#|//|\*)' || true)"
in_wrapper=0
while IFS= read -r call; do
  [ -n "$call" ] || continue
  path="${call%%:*}"
  if [ "$path" = scripts/slice.sh ]; then
    in_wrapper=$((in_wrapper + 1))
  elif [[ " ${allowed[*]} " != *" $path "* ]]; then
    fail "calls Compose outside the wrapper of scripts/slice.sh: $call"
  fi
done <<<"$calls"
[ "$in_wrapper" -eq 1 ] || fail "scripts/slice.sh must call Compose once, in its wrapper; found $in_wrapper calls"

# 2. Run every command with an environment that points Compose at another project.
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/repo/scripts/lib" "$work/repo/deploy/compose" "$work/repo/services/ledger-of-test" "$work/bin"
cp scripts/slice.sh "$work/repo/scripts/"
cp scripts/lib/secrets.sh "$work/repo/scripts/lib/"
cp deploy/versions.env "$work/repo/deploy/"
cp deploy/compose/infra.yaml deploy/compose/services.yaml "$work/repo/deploy/compose/"
: >"$work/repo/services/ledger-of-test/pom.xml"

# Records its arguments and every SEED_* variable it is given.
cat >"$work/repo/scripts/seed-identity.sh" <<'FAKE'
{
  printf 'call %s\n' "$*"
  for name in $(compgen -e SEED_ | LC_ALL=C sort); do printf '%s=%s\n' "$name" "${!name}"; done
} >>"$FAKE_SEED_LOG"
FAKE
# A scratch directory has no pinned tools. slice.sh uses mise to read the sample users, to read the names
# of the services and to build them. Builds go to the log of the Docker calls, so that it shows the order.
cat >"$work/bin/mise" <<'FAKE'
#!/usr/bin/env bash
case "$*" in
  *' yq '*'.services'*) printf '%s\n' "${FAKE_SERVICES:-ledger-of-test}" ;;
  *' yq '*) printf 'alpha\tan\tsome-id\n' ;;
  *) printf 'build %s\n' "$*" >>"$FAKE_DOCKER_LOG"; exit "${FAKE_BUILD_CODE:-0}" ;;
esac
FAKE
chmod +x "$work/bin/mise"

cat >"$work/bin/docker" <<'FAKE'
#!/usr/bin/env bash
{
  printf '%s' "$*"
  for name in $(compgen -e COMPOSE_); do printf ' [env %s]' "$name"; done
  printf '\n'
} >>"$FAKE_DOCKER_LOG"
# Port 1: nothing listens there, so the port check passes.
case " $* " in
  *' config --services '*)
    printf 'infra-of-test\njob-of-test\n'
    if [[ " $* " == *services.yaml* ]]; then printf 'ledger-of-test\n'; fi
    ;;
  *' config '*) printf '        published: "1"\n' ;;
  *' ps --all '*)
    # The states of one call: the first line of the file, which then goes, unless it is the last.
    states="$(head -n 1 "$FAKE_STATES")"
    if [ "$(wc -l <"$FAKE_STATES")" -gt 1 ]; then sed -i 1d "$FAKE_STATES"; fi
    printf '%s\n' $states
    ;;
  *' logs '*) printf 'the log of %s\n' "${@: -1}" ;;
  # The listing ignores its filters on purpose: slice.sh has to check each image itself.
  ' image ls '*) printf '%s\n' ${FAKE_IMAGES:-}; exit "${FAKE_IMAGE_LS_CODE:-0}" ;;
  ' image inspect '*)
    case "${@: -1}" in
      own-*) printf '0|wallet-platform\n' ;;
      tagged-*) printf '1|wallet-platform\n' ;;
      foreign-*) printf '0|another-project\n' ;;
      *) printf '0|\n' ;;
    esac
    ;;
  ' rmi '*) if [[ "$*" == *in-use* ]]; then printf 'image is being used by a container\n' >&2; exit 1; fi ;;
  ' buildx du '*) cat "$FAKE_CACHE"; exit "${FAKE_DU_CODE:-0}" ;;
  # Prints the record it has removed, as the real command does. That one also ends with code 0 when it removed none.
  ' buildx prune '*)
    if [ -z "${FAKE_PRUNE_NOTHING:-}" ]; then printf '%s true 1B\n' "${*##*id=}"; fi
    printf 'Total: 1B\n'
    exit "${FAKE_PRUNE_CODE:-0}"
    ;;
  *' up '*) exit "${FAKE_UP_CODE:-0}" ;;
esac
FAKE
chmod +x "$work/bin/docker"

export FAKE_DOCKER_LOG="$work/calls" FAKE_SEED_LOG="$work/seed-calls" FAKE_STATES="$work/states" FAKE_CACHE="$work/cache"

# The build cache as `docker buildx du --verbose` prints it. An id has 25 characters.
cache_id() { printf '%-25s' "$1" | tr ' ' 0; }
record() { # record <id> <parent, or -> <shared> <reclaimable> <description>
  printf 'ID:\t\t%s\n' "$(cache_id "$1")"
  if [ "$2" != - ]; then printf 'Parent:\t\t%s\n' "$(cache_id "$2")"; fi
  printf 'Created at:\t2026-12-29 00:00:00 +0000 UTC\nMutable:\tfalse\nReclaimable:\t%s\nShared:\t\t%s\nSize:\t\t1MB\n' "$4" "$3"
  printf 'Description:\t%s\nUsage count:\t1\nLast used:\t3 hours ago\nType:\t\tregular\n\n' "$5"
}
# Children stand before their parents, as they do when the list is sorted by size.
{
  record oldrun oldcopy false true 'mount / from exec /bin/sh -c node -e "1"'
  record oldcopy ourroot false true '[3/3] COPY target/x.jar app.jar'
  record current ourroot true true '[3/3] COPY target/x.jar app.jar'
  record building ourroot false false '[3/3] COPY target/x.jar app.jar'
  record ourroot base true true '[2/3] WORKDIR /opt/wallet-platform/ledger-of-test'
  record base - false true 'pulled from docker.io/library/base:1'
  record theircopy theirroot false true '[3/3] COPY target/x.jar app.jar'
  record theirroot base false true '[2/3] WORKDIR /opt/ledger-of-test'
  record nearcopy nearroot false true '[3/3] COPY . .'
  record nearroot base false true '[2/3] WORKDIR /opt/wallet-platform-two/app'
  record mention base false true 'mount / from exec /bin/sh -c echo WORKDIR /opt/wallet-platform/x'
  record orphan gone false true '[3/3] COPY target/x.jar app.jar'
  record context - false true 'local source for context'
  # Nothing says that no image uses this one.
  record unknown ourroot false true '[3/3] COPY target/x.jar app.jar' | sed '/^Shared:/d'
  # The filter of prune takes an id as a pattern: the first would select every record, the second every record that has
  # these letters in its id. An id of another length is no id as we know it.
  for id in '.*' short "$(cache_id long)0"; do
    printf 'ID:\t\t%s\nParent:\t\t%s\nReclaimable:\ttrue\nShared:\t\tfalse\n\n' "$id" "$(cache_id ourroot)"
  done
  printf 'Shared:\t\t1MB\nPrivate:\t9MB\nReclaimable:\t10MB\nTotal:\t\t10MB\n'
} >"$FAKE_CACHE"
export FAKE_IMAGES='own-1 own-in-use tagged-1 foreign-1 unlabelled-1 own-2'
# As the script asks for them: service|state|health|exit code|label of a one-shot container.
all_ready='infra-of-test|running|healthy|0| job-of-test|exited||0|true ledger-of-test|running|healthy|0|'
printf '%s\n' "$all_ready" >"$FAKE_STATES"
: >"$FAKE_SEED_LOG"
export PATH="$work/bin:$PATH"
export COMPOSE_PROJECT_NAME=decoy COMPOSE_FILE=decoy.yaml COMPOSE_PROFILES=decoy \
  COMPOSE_ENV_FILES=decoy.env COMPOSE_REMOVE_ORPHANS=1 COMPOSE_STATUS_STDOUT=1
# Left over from other work, these would send the admin password of the slice to another server.
export SEED_KEYCLOAK_URL=http://decoy.test SEED_SECRETS_FILE=decoy.env SEED_TENANTS_FILE=decoy.yaml \
  SEED_SAMPLE_DATA_FILE=decoy.yaml SEED_PUBLIC_SCHEME=decoy SEED_PUBLIC_PORT=1 SEED_HTTP_TIMEOUT_SECONDS=1 SEED_DECOY=1

for arguments in up 'up --all' status logs 'logs kafka' down 'down --volumes'; do
  : >"$FAKE_DOCKER_LOG"
  # shellcheck disable=SC2086 # each entry is a command with its arguments.
  bash "$work/repo/scripts/slice.sh" $arguments >"$work/output" 2>&1 || {
    fail "slice.sh $arguments: exited with an error"
    cat "$work/output"
  }
  grep -q '^compose ' "$FAKE_DOCKER_LOG" || fail "slice.sh $arguments: made no Compose call"
  while IFS= read -r call; do
    case "$call" in
      *'[env COMPOSE_'*) fail "slice.sh $arguments: passes the caller's settings on: docker $call" ;;
      info) ;;
      'build '*) [ "$arguments" = 'up --all' ] || fail "slice.sh $arguments: builds something: $call" ;;
      "compose --project-name $PROJECT --env-file deploy/versions.env --file "*) ;;
      'ps '* | 'volume ls '*)
        [[ "$call " == *" --filter label=com.docker.compose.project=$PROJECT "* ]] ||
          fail "slice.sh $arguments: lists objects of every project: docker $call"
        ;;
      "image ls --quiet --no-trunc --filter dangling=true --filter label=com.docker.compose.project=$PROJECT" | \
        'image inspect --format '* | 'rmi --no-prune own-'* | 'buildx du --verbose' | 'buildx prune --force --filter id='*)
        [ "$arguments" = 'up --all' ] || fail "slice.sh $arguments: must not look for old builds: docker $call"
        ;;
      *) fail "slice.sh $arguments: not limited to the project: docker $call" ;;
    esac
  done <"$FAKE_DOCKER_LOG"
done

# 3. What "up" starts, and that the other commands see the containers of the services too.
run() { # run <arguments>: runs slice.sh with an empty log and prints its exit code.
  : >"$FAKE_DOCKER_LOG"
  local code=0
  # shellcheck disable=SC2086 # as above.
  bash "$work/repo/scripts/slice.sh" $1 >"$work/output" 2>&1 || code=$?
  printf '%s' "$code"
}
cp "$FAKE_SEED_LOG" "$work/seed-of-commands"
infra='--file deploy/compose/infra.yaml'
both="$infra --file deploy/compose/services.yaml"

for command in status logs down 'down --volumes'; do
  run "$command" >/dev/null
  calls="$(grep '^compose ' "$FAKE_DOCKER_LOG" | grep -vF -- "$both " || true)"
  [ -z "$calls" ] || fail "slice.sh $command: leaves out the containers of services.yaml"
done

run up >/dev/null
grep -qE -- "$both up .* infra-of-test job-of-test\$" "$FAKE_DOCKER_LOG" ||
  fail 'slice.sh up: must name the containers of infra.yaml, and so start no service'

# A port of a service that is not started may be taken, for example by that service in an editor.
if grep -qE 'services\.yaml config$' "$FAKE_DOCKER_LOG"; then
  fail 'slice.sh up: asks for the ports of services that it does not start'
fi

run 'up --all' >/dev/null
grep -qE -- "$both config\$" "$FAKE_DOCKER_LOG" || fail 'slice.sh up --all: does not check the ports of the services'
grep -qE -- "$both up .*--build" "$FAKE_DOCKER_LOG" || fail 'slice.sh up --all: does not build the images'
if grep -qE ' up .*of-test' "$FAKE_DOCKER_LOG"; then fail 'slice.sh up --all: starts only some containers'; fi
build="$(grep -m 1 -E '^(build|compose) ' "$FAKE_DOCKER_LOG")"
grep -qE '^build .*mvn .*services/ledger-of-test' <<<"$build" ||
  fail 'slice.sh up --all: must build the services before it calls Compose'
# "package" makes the jar that the Dockerfile copies. Without --also-make Maven takes the libraries of the
# service from the local repository, where they are old or missing.
for word in package --also-make; do
  [[ " $build " == *" $word "* ]] || fail "slice.sh up --all: the build lacks $word: $build"
done

[ "$(FAKE_BUILD_CODE=1 run 'up --all')" -ne 0 ] || fail 'slice.sh up --all: goes on after a failed build'
if grep -q '^compose ' "$FAKE_DOCKER_LOG"; then fail 'slice.sh up --all: calls Compose after a failed build'; fi

# A service with a package.json is built by pnpm, next to those that Maven builds. FAKE_SERVICES is one name on each line.
mkdir -p "$work/repo/services/package-of-test/image"
: >"$work/repo/services/package-of-test/package.json"
: >"$work/repo/services/package-of-test/image/left-over"
mixed=$'ledger-of-test\npackage-of-test'
[ "$(FAKE_SERVICES="$mixed" run 'up --all')" -eq 0 ] || fail 'slice.sh up --all: fails with a Java and a Node service'
mapfile -t builds < <(sed '/^compose .* up /q' "$FAKE_DOCKER_LOG" | grep '^build ')
all_builds="$(printf '%s\n' "${builds[@]}")"
grep -qE '^build .*mvn .*--projects services/ledger-of-test ' <<<"$all_builds" ||
  fail 'slice.sh up --all: Maven must build the Java service, and only that one'
# Three dots after the name: the workspace packages that the service uses are built too, before it.
grep -qE '^build .*pnpm --filter \./services/package-of-test\.\.\. run build$' <<<"$all_builds" ||
  fail 'slice.sh up --all: does not build the Node service and the packages it uses'
deploy="$(grep -E ' deploy ' <<<"$all_builds" || true)"
for word in --prod --ignore-scripts --config.inject-workspace-packages=true services/package-of-test/image; do
  [[ " $deploy " == *" $word "* ]] || fail "slice.sh up --all: the step that collects the dependencies lacks $word: $deploy"
done
# The deploy step leaves the workspace marked as "production only"; an install after it undoes that.
after_deploy="$(sed '1,/ deploy /d' <<<"$all_builds")"
[[ "$after_deploy" == *'pnpm install --frozen-lockfile' ]] ||
  fail 'slice.sh up --all: does not install again after it has collected the dependencies'
# pnpm refuses a directory that has something in it.
[ ! -e "$work/repo/services/package-of-test/image" ] || fail 'slice.sh up --all: leaves the old dependencies in place'

[ "$(FAKE_SERVICES=package-of-test run 'up --all')" -eq 0 ] || fail 'slice.sh up --all: fails without a Java service'
if grep -q '^build .*mvn' "$FAKE_DOCKER_LOG"; then fail 'slice.sh up --all: starts Maven without a Java service'; fi
[ "$(FAKE_BUILD_CODE=1 FAKE_SERVICES=package-of-test run 'up --all')" -ne 0 ] ||
  fail 'slice.sh up --all: goes on after a failed build of a Node service'
if grep -q '^compose ' "$FAKE_DOCKER_LOG"; then fail 'slice.sh up --all: calls Compose after a failed Node build'; fi

# An application is a directory of apps/ and is built the same way.
mkdir -p "$work/repo/apps/app-of-test/image"
: >"$work/repo/apps/app-of-test/package.json"
[ "$(FAKE_SERVICES=app-of-test run 'up --all')" -eq 0 ] || fail 'slice.sh up --all: fails with an application of apps/'
grep -qE '^build .*pnpm --filter \./apps/app-of-test\.\.\. run build$' "$FAKE_DOCKER_LOG" ||
  fail 'slice.sh up --all: does not build the application and the packages it uses'
# Generated code is not in the repository, and this build does not go through Nx, which would make it first.
before_build="$(sed '/ run build$/q' "$FAKE_DOCKER_LOG")"
grep -qE '^build .*pnpm --filter \./apps/app-of-test run --if-present generate$' <<<"$before_build" ||
  fail 'slice.sh up --all: does not generate the code of the application before it builds it'
grep -qE '^build .* deploy .* apps/app-of-test/image$' "$FAKE_DOCKER_LOG" ||
  fail 'slice.sh up --all: does not collect the dependencies of the application'
[ ! -e "$work/repo/apps/app-of-test/image" ] || fail 'slice.sh up --all: leaves the old dependencies of the application in place'

[ "$(FAKE_SERVICES=no-such-service run 'up --all')" -ne 0 ] || fail 'slice.sh up --all: accepts a service it cannot build'
grep -q 'no-such-service' "$work/output" || fail 'slice.sh up --all: does not name the service it cannot build'

for arguments in 'up --al' 'up --all x' 'down --all' 'status --all'; do
  [ "$(run "$arguments")" -eq 2 ] || fail "slice.sh $arguments: must be refused"
done

# 4. "up" waits until every container is ready: healthy, or for a one-shot container ended with exit code 0.
up_with() { # [wait_seconds=<n>] up_with <arguments> <states>...: one entry of states for each call of `ps`.
  local arguments="$1"
  shift
  printf '%s\n' "$@" >"$FAKE_STATES"
  : >"$FAKE_SEED_LOG"
  SLICE_WAIT_SECONDS="${wait_seconds:-60}" run "$arguments"
}
seeded() { [ -s "$FAKE_SEED_LOG" ]; }
healthy='infra-of-test|running|healthy|0|'
job_done='job-of-test|exited||0|true'

[ "$(up_with up "infra-of-test|running|starting|0| job-of-test|created||0|true" \
  "$healthy job-of-test|running||0|true" "$healthy $job_done")" -eq 0 ] || fail 'slice.sh up: does not wait for the containers'
seeded || fail 'slice.sh up: does not seed Keycloak once every container is ready'
[ "$(grep -c ' ps --all ' "$FAKE_DOCKER_LOG")" -eq 3 ] || fail 'slice.sh up: goes on before every container is ready'

[ "$(up_with up "$healthy job-of-test|exited||3|true")" -ne 0 ] || fail 'slice.sh up: accepts a one-shot container that failed'
grep -q '^slice.sh: job-of-test failed' "$work/output" || fail 'slice.sh up: does not name the one-shot container that failed'
grep -qx 'the log of job-of-test' "$work/output" || fail 'slice.sh up: does not print the log of a failed one-shot container'
grep -qE '^job-of-test +exited +hỏng \(mã 3\)$' "$work/output" || fail 'slice.sh up: does not print the exit code of a one-shot container'
if seeded; then fail 'slice.sh up: seeds Keycloak after a failed one-shot container'; fi

for state in 'running|unhealthy|0' 'exited||0' 'exited||1' 'dead||0'; do
  [ "$(up_with up "infra-of-test|$state| $job_done")" -ne 0 ] || fail "slice.sh up: accepts a container in the state $state"
  grep -q '^slice.sh: infra-of-test failed' "$work/output" || fail "slice.sh up: does not name the container in the state $state"
done
# Another container can wait for the end of a one-shot container. Then `compose up` itself fails.
[ "$(FAKE_UP_CODE=1 up_with up "$healthy job-of-test|exited||3|true")" -ne 0 ] || fail 'slice.sh up: goes on when Compose fails'
grep -q '^slice.sh: job-of-test failed' "$work/output" || fail 'slice.sh up: does not name the one-shot container that made Compose fail'
grep -qx 'the log of job-of-test' "$work/output" || fail 'slice.sh up: does not print the log of the one-shot container that made Compose fail'
[ "$(FAKE_UP_CODE=1 up_with up "infra-of-test|running|unhealthy|0| job-of-test|created||0|true")" -ne 0 ] ||
  fail 'slice.sh up: goes on when Compose fails'
grep -q '^slice.sh: not every container could be started' "$work/output" || fail 'slice.sh up: blames a one-shot container that has not run'
if seeded; then fail 'slice.sh up: seeds Keycloak after Compose failed'; fi

# One time limit for both kinds, and a container that is not there at all.
for states in "infra-of-test|running|starting|0| $job_done" "$healthy job-of-test|running||0|true" "$healthy"; do
  [ "$(wait_seconds=2 up_with up "$states")" -ne 0 ] || fail "slice.sh up: does not end at the time limit with $states"
  grep -q 'not ready within the time limit' "$work/output" || fail "slice.sh up: does not tell that the time is up with $states"
done

# A service counts for "up --all" only.
[ "$(up_with up "$healthy $job_done ledger-of-test|running|unhealthy|0|")" -eq 0 ] || fail 'slice.sh up: depends on a service'
[ "$(up_with 'up --all' "$healthy $job_done ledger-of-test|running|unhealthy|0|")" -ne 0 ] ||
  fail 'slice.sh up --all: accepts a service that is not healthy'

printf '%s\n' "$healthy $job_done" >"$FAKE_STATES"
run status >/dev/null
grep -qE '^infra-of-test +running +healthy$' "$work/output" || fail 'slice.sh status: does not print the health of a container'
grep -qE '^job-of-test +exited +đã xong$' "$work/output" || fail 'slice.sh status: does not print that a one-shot container is done'
printf '%s\n' "job-of-test|running||0|true" >"$FAKE_STATES"
run status >/dev/null
grep -qE '^job-of-test +running +-$' "$work/output" || fail 'slice.sh status: a running one-shot container is neither done nor broken'

# 5. "up --all" removes the old builds of this project, and nothing else (decision 0038). The list of allowed calls in
# part 2 already refuses every other form of removal, and any removal by another command.
removals() { grep -E '^(rmi|buildx prune|image rm|image prune|builder|system)( |$)' "$FAKE_DOCKER_LOG" || true; }
# --no-prune: without it Docker also deletes untagged parents of the image, which slice.sh has not looked at.
expected_images=$'rmi --no-prune own-1\nrmi --no-prune own-in-use\nrmi --no-prune own-2'
# A record can go only after the records that are built on it.
expected_cache="buildx prune --force --filter id=$(cache_id oldrun)
buildx prune --force --filter id=$(cache_id oldcopy)"

[ "$(up_with 'up --all' "$all_ready")" -eq 0 ] || fail 'slice.sh up --all: fails when an old image cannot be removed'
[ "$(removals)" = "$expected_images"$'\n'"$expected_cache" ] || {
  fail 'slice.sh up --all: must remove its own old images, then its own old cache records, and nothing else; it ran:'
  removals
}
grep -q 'own-in-use' "$work/output" || fail 'slice.sh up --all: does not name the old image that it could not remove'
grep -qx 'slice.sh: removed 2 old images and 2 build cache records of wallet-platform' "$work/output" ||
  fail 'slice.sh up --all: does not tell what it removed'
first_removal="$(grep -nE '^(image ls|rmi|buildx) ' "$FAKE_DOCKER_LOG" | sed -n '1s/:.*//p' || true)"
last_up="$(grep -nE ' up --detach --build$' "$FAKE_DOCKER_LOG" | sed -n '$s/:.*//p' || true)"
[ "${first_removal:-0}" -gt "$last_up" ] || fail 'slice.sh up --all: must remove old builds only after the new ones run'

# Newer versions of buildx print the parents as a list below the word.
cp "$FAKE_CACHE" "$work/cache-of-old-buildx"
sed -E $'s/^Parent:\t+(.*)$/Parents:\\\n - \\1/' "$work/cache-of-old-buildx" >"$FAKE_CACHE"
grep -q '^ - ' "$FAKE_CACHE" || fail 'the test did not rewrite the list of cache records'
up_with 'up --all' "$all_ready" >/dev/null
[ "$(removals | grep '^buildx')" = "$expected_cache" ] || fail 'slice.sh up --all: does not read the list of a newer buildx'
# A record that is built on two others belongs to nobody for certain.
sed "s/^ - $(cache_id oldcopy)\$/ - $(cache_id theircopy)\\n&/" "$FAKE_CACHE" >"$work/cache-two-parents"
cp "$work/cache-two-parents" "$FAKE_CACHE"
up_with 'up --all' "$all_ready" >/dev/null
if grep -q "$(cache_id oldrun)" <<<"$(removals)"; then fail 'slice.sh up --all: removes a cache record that has a foreign parent'; fi
cp "$work/cache-of-old-buildx" "$FAKE_CACHE"

[ "$(FAKE_PRUNE_CODE=1 up_with 'up --all' "$all_ready")" -eq 0 ] || fail 'slice.sh up --all: fails when a cache record cannot be removed'
grep -q "could not remove the build cache record $(cache_id oldcopy)" "$work/output" ||
  fail 'slice.sh up --all: does not name the cache record that it could not remove'
[ "$(FAKE_PRUNE_NOTHING=1 up_with 'up --all' "$all_ready")" -eq 0 ] || fail 'slice.sh up --all: fails when prune removes nothing'
grep -q "could not remove the build cache record $(cache_id oldcopy)" "$work/output" ||
  fail 'slice.sh up --all: does not notice that prune removed nothing'
grep -q ' and 0 build cache records ' "$work/output" || fail 'slice.sh up --all: counts a cache record that is still there'

# A list that slice.sh cannot read must not pass for an empty one: the cache would grow again and nobody would know.
unreadable='found no build step of wallet-platform in the list of the build cache'
if grep -q "$unreadable" "$work/output"; then fail 'slice.sh up --all: warns about a list of cache records that it can read'; fi
for list in '{"ID":"x","Description":"[2/3] WORKDIR /opt/wallet-platform/ledger-of-test"}' 'RECORD x: 1MB'; do
  printf '%s\n' "$list" >"$FAKE_CACHE"
  [ "$(up_with 'up --all' "$all_ready")" -eq 0 ] || fail 'slice.sh up --all: fails when it cannot read the list of cache records'
  grep -q "$unreadable" "$work/output" || fail "slice.sh up --all: does not warn about a list that it cannot read: $list"
done
cp "$work/cache-of-old-buildx" "$FAKE_CACHE"

[ "$(FAKE_DU_CODE=1 up_with 'up --all' "$all_ready")" -eq 0 ] || fail 'slice.sh up --all: fails when the cache cannot be listed'
if grep -q '^buildx' <<<"$(removals)"; then fail 'slice.sh up --all: trusts a list of cache records that broke off'; fi
[ "$(FAKE_IMAGE_LS_CODE=1 up_with 'up --all' "$all_ready")" -eq 0 ] || fail 'slice.sh up --all: fails when the images cannot be listed'
if grep -q '^rmi' <<<"$(removals)"; then fail 'slice.sh up --all: trusts a list of images that broke off'; fi
[ "$(FAKE_IMAGES='' up_with 'up --all' "$all_ready")" -eq 0 ] || fail 'slice.sh up --all: fails without an old image'

FAKE_UP_CODE=1 up_with 'up --all' "$all_ready" >/dev/null
[ -z "$(removals)" ] || fail 'slice.sh up --all: removes something although the build or the start failed'
FAKE_BUILD_CODE=1 up_with 'up --all' "$all_ready" >/dev/null
[ -z "$(removals)" ] || fail 'slice.sh up --all: removes something after a failed build of the services'
for command in up status logs down 'down --volumes'; do
  up_with "$command" "$all_ready" >/dev/null
  [ -z "$(removals)" ] || fail "slice.sh $command: removes an image or a cache record"
done

# slice.sh knows its cache records by this directory. It must come before everything that takes space, and be the
# only stage: records of another stage would not be found.
while IFS= read -r dockerfile; do
  name="$(basename "$(dirname "$dockerfile")")"
  steps="$(grep -E '^(FROM|WORKDIR|COPY|ADD|RUN) ' "$dockerfile")"
  [ "$(sed -n 2p <<<"$steps")" = "WORKDIR /opt/$PROJECT/$name" ] ||
    fail "$dockerfile: the first step after FROM must be \"WORKDIR /opt/$PROJECT/$name\""
  [ "$(grep -c '^FROM ' <<<"$steps")" -eq 1 ] || fail "$dockerfile: must have one stage"
done < <(git ls-files 'services/*/Dockerfile' 'apps/*/Dockerfile')

port_of() { sed -n "s/^$1=//p" deploy/versions.env; }
cat >"$work/seed-expected" <<EXPECTED
call local
SEED_HTTP_TIMEOUT_SECONDS=30
SEED_KEYCLOAK_URL=http://127.0.0.1:$(port_of KEYCLOAK_PORT)
SEED_PUBLIC_PORT=$(port_of WALLET_WEB_PORT)
SEED_PUBLIC_SCHEME=http
SEED_SAMPLE_DATA_FILE=deploy/tenants/sample-data.yaml
SEED_SECRETS_FILE=deploy/compose/.env.local
SEED_TENANTS_FILE=deploy/tenants/tenants.local.yaml
EXPECTED
cat "$work/seed-expected" "$work/seed-expected" | diff - "$work/seed-of-commands" ||
  fail 'slice.sh must seed Keycloak once in "up" and in "up --all", with its own inputs only (expected <, got >)'

[ "$failures" -eq 0 ] || { printf 'slice.test.sh: %d failed\n' "$failures" >&2; exit 1; }
printf 'slice.test.sh: ok, every Docker call is limited to the project %s and the seeding to its own inputs\n' "$PROJECT"
