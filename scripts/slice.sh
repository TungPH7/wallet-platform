#!/usr/bin/env bash
# The daily slice: the platform on this machine, in containers.
#
# Usage: bash scripts/slice.sh up                start the infrastructure, wait until every container of it
#                                                is ready, seed Keycloak
#        bash scripts/slice.sh up --all          build the services, then the same with the services too; removes
#                                                every image of this project that has lost its tag and that no
#                                                container uses, and its build cache that no image uses
#        bash scripts/slice.sh status            one line per container: service, state, health
#                                                (for a container that does one job: its result)
#        bash scripts/slice.sh logs [<service>]  logs of every container, or of one
#        bash scripts/slice.sh down              stop and remove the containers, keep the data
#        bash scripts/slice.sh down --volumes    the same, and delete the data of the slice
#
# A container is ready when its health check passes. One with the label wallet-platform.one-shot=true does one
# job and ends: it is ready when it has ended with exit code 0. Another code makes `up` fail and print its log.
# This also holds when a container that waits for the job is what Compose reports.
#
# SLICE_WAIT_SECONDS (default 300) limits the wait for all of them once every container has been started. It
# does not cover the time before that: building, pulling images, and holding containers back until PostgreSQL
# or Kafka is healthy, then the schema registry. Their health checks end that last wait, see
# docs/how-to/run-the-slice.md.
# Images and ports come from deploy/versions.env, passwords from deploy/compose/.env.local, which `up`
# generates. NEXT_TELEMETRY_DISABLED keeps the build of the web application from reporting its use
# (https://nextjs.org/telemetry).
#
# Other projects share the Docker daemon. Every call here is limited to the Compose project of this
# repository; scripts/test/slice.test.sh checks that.
# How to use it: docs/how-to/run-the-slice.md
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

# Settings that Compose takes from the environment can point it at another project, other files or
# other profiles. None of them is wanted here. DOCKER_HOST and DOCKER_CONTEXT stay: they choose the
# daemon, for every call alike.
unset "${!COMPOSE_@}"
# The same for the inputs of seed-identity.sh: a left-over address would receive the admin password of the
# slice. `up` sets every one of them. ensure_secrets reads the sample data file too.
unset "${!SEED_@}"
export SEED_SAMPLE_DATA_FILE=deploy/tenants/sample-data.yaml
export NEXT_TELEMETRY_DISABLED=1

# shellcheck source=lib/secrets.sh
. scripts/lib/secrets.sh

VERSIONS_FILE=deploy/versions.env
SECRETS_FILE=deploy/compose/.env.local
INFRA_FILE=deploy/compose/infra.yaml
SERVICES_FILE=deploy/compose/services.yaml
# Always both, so that every command sees the containers that `up --all` started.
COMPOSE_FILES=("$INFRA_FILE" "$SERVICES_FILE")
# The project name is defined once, as `name` in the Compose file. Compose labels every container,
# network and volume it creates with it.
PROJECT="$(sed -n 's/^name: \([a-z0-9][a-z0-9_-]*\)$/\1/p' "$INFRA_FILE")"
PROJECT_LABEL="com.docker.compose.project=$PROJECT"
# Marks the containers that do one job and end.
ONE_SHOT_LABEL=wallet-platform.one-shot

usage() {
  printf 'usage: bash scripts/slice.sh up [--all] | status | logs [<service>] | down [--volumes]\n' >&2
  exit 2
}

fail() {
  printf 'slice.sh: %s\n' "$1" >&2
  exit 1
}

require_docker() {
  command -v docker >/dev/null 2>&1 || fail 'docker is not installed or not on PATH'
  docker info >/dev/null 2>&1 ||
    fail 'Docker is not reachable: start Docker (Docker Desktop on Windows) and run again'
}

# Exports the variables of a NAME=value file. They replace variables of the same name in the calling
# shell, which Compose would otherwise prefer over the file.
load_env() {
  set -a
  # shellcheck disable=SC1090 # the path is an argument; both files hold NAME=value lines only.
  . "$1"
  set +a
}

# The Compose files refuse to load without the passwords. Commands that start nothing do not use
# them, so they must also work when the secrets file is gone.
load_secrets_or_placeholders() {
  local name
  if [ -f "$SECRETS_FILE" ]; then load_env "$SECRETS_FILE"; fi
  for name in "${SECRET_NAMES[@]}"; do
    export "$name=${!name:-unused}"
  done
}

# The only place that calls Compose. The flags win over anything else that names a project; --env-file
# also keeps Compose from reading a .env file next to the Compose file.
compose() {
  local args=(--project-name "$PROJECT" --env-file "$VERSIONS_FILE") file
  for file in "${COMPOSE_FILES[@]}"; do args+=(--file "$file"); done
  docker compose "${args[@]}" "$@"
}

# The containers of the infrastructure, one name on each line. In a subshell: reads infra.yaml alone.
infra_services() (
  COMPOSE_FILES=("$INFRA_FILE")
  compose config --services
)

# Builds what the Dockerfiles copy: a service of services.yaml is the directory services/<name> or apps/<name>,
# and its build file says which tool builds it.
build_services() {
  local names name modules=() packages=()
  names="$(mise exec -- yq '.services | keys | .[]' "$SERVICES_FILE")" || fail "could not read $SERVICES_FILE"
  while IFS= read -r name; do
    name="${name%$'\r'}"
    if [ -f "services/$name/pom.xml" ]; then
      modules+=("services/$name")
    elif [ -f "services/$name/package.json" ]; then
      packages+=("services/$name")
    elif [ -f "apps/$name/package.json" ]; then
      packages+=("apps/$name")
    else
      fail "do not know how to build \"$name\" of $SERVICES_FILE: there is no pom.xml or package.json in services/$name, and no package.json in apps/$name"
    fi
  done <<<"$names"
  if [ "${#modules[@]}" -gt 0 ]; then
    printf 'slice.sh: building %s\n' "${modules[*]}"
    (IFS=, && mise exec -- mvn --batch-mode --quiet --projects "${modules[*]}" --also-make -DskipTests package) ||
      fail 'the build of the services failed; nothing was started'
  fi
  for name in "${packages[@]}"; do
    printf 'slice.sh: building %s\n' "$name"
    build_package "$name" || fail 'the build of the services failed; nothing was started'
  done
}

# build_package <directory>: runs the script "generate" of the workspace package in it, if it has one, compiles
# it and the packages it uses (that is what the three dots mean), then puts its production dependencies into
# <directory>/image, in the versions of pnpm-lock.yaml. pnpm wants that directory empty. Two settings are
# for this command only: hoisted makes plain files, which a Dockerfile can copy, instead of links; injecting the
# workspace packages is what makes pnpm follow the lock file here (decision 0033). Install scripts do not run: the
# Dockerfile fetches native binaries for its own system.
# `pnpm deploy` also notes for the whole workspace that only production dependencies are wanted, and the next pnpm
# command would act on that; the install after it sets this right, and the one before it does after an interrupted run.
build_package() {
  mise exec -- pnpm install --frozen-lockfile &&
    mise exec -- pnpm --filter "./$1" run --if-present generate &&
    mise exec -- pnpm --filter "./$1..." run build &&
    rm -rf "$1/image" &&
    mise exec -- pnpm --config.node-linker=hoisted --config.inject-workspace-packages=true \
      --filter "./$1" deploy --prod --ignore-scripts "$1/image" &&
    mise exec -- pnpm install --frozen-lockfile
}

# Passwords are set in the data when it is first created. New ones would not open old data.
require_secrets_for_existing_data() {
  local volumes
  if [ -f "$SECRETS_FILE" ]; then return; fi
  volumes="$(docker volume ls --quiet --filter "label=$PROJECT_LABEL")"
  if [ -z "$volumes" ]; then return; fi
  {
    printf 'slice.sh: the slice has data but %s, which holds its passwords, is missing.\n' "$SECRETS_FILE"
    printf 'slice.sh: volumes found:\n'
    while IFS= read -r volume; do printf '  %s\n' "$volume"; done <<<"$volumes"
    printf 'slice.sh: put the file back, or delete the data with "bash scripts/slice.sh down --volumes" and run "up" again.\n'
  } >&2
  exit 1
}

# Checked before starting anything: Docker reports a taken port only after it has created containers,
# and on Windows it can bind 127.0.0.1 next to a program that listens on all addresses.
# Only the ports of what is started: without --all those of the infrastructure.
require_free_ports() { # require_free_ports [--all]
  local ports ours port name taken=0
  ports="$(if [ "${1:-}" != '--all' ]; then COMPOSE_FILES=("$INFRA_FILE"); fi
    load_secrets_or_placeholders && compose config | awk '$1 == "published:" { gsub(/"/, "", $2); print $2 }')"
  [ -n "$ports" ] || fail 'found no published port in the Compose files'
  ours="$(docker ps --filter "label=$PROJECT_LABEL" --format '{{.Ports}}')"
  while IFS= read -r port; do
    if [[ "$ours" == *"127.0.0.1:$port->"* ]]; then continue; fi
    if (exec 3<>"/dev/tcp/127.0.0.1/$port") 2>/dev/null; then
      name="$(sed -n "s/^\([A-Z0-9_]*_PORT\)=$port\$/\1/p" "$VERSIONS_FILE")"
      printf 'slice.sh: port %s (%s in %s) is already in use on 127.0.0.1\n' "$port" "$name" "$VERSIONS_FILE" >&2
      taken=1
    fi
  done <<<"$ports"
  [ "$taken" -eq 0 ] || fail 'stop the program that uses the port and run again; nothing was started'
}

# One line per container: service|state|health|exit code|true for a one-shot container.
containers() {
  compose ps --all --format "{{.Service}}|{{.State}}|{{.Health}}|{{.ExitCode}}|{{.Label \"$ONE_SHOT_LABEL\"}}"
}

status() {
  local lines
  lines="$(containers)"
  if [ -z "$lines" ]; then
    printf 'slice.sh: the slice has no container\n'
    return
  fi
  LC_ALL=C sort <<<"$lines" | awk -F'|' '{
    result = $3 == "" ? "-" : $3
    if ($5 == "true" && $2 == "exited") result = $4 == 0 ? "đã xong" : "hỏng (mã " $4 ")"
    printf "%-16s %-10s %s\n", $1, $2, result
  }'
}

# readiness_of <line of containers()>: prints ready, waiting or failed.
readiness_of() {
  local service state health code one_shot
  IFS='|' read -r service state health code one_shot <<<"$1"
  case "$one_shot:$state:$health:$code" in
    true:exited:*:0) printf 'ready' ;;
    true:exited:* | *:dead:*) printf 'failed' ;;
    true:*) printf 'waiting' ;;
    *:exited:* | *:unhealthy:*) printf 'failed' ;;
    *:running:healthy:*) printf 'ready' ;;
    *) printf 'waiting' ;;
  esac
}

# fail_for <service> <true for a one-shot container>: names a container that has failed; with its log when it is a one-shot container.
fail_for() {
  local name="$1" one_shot="$2"
  if [ "$one_shot" = true ]; then
    printf 'slice.sh: log of %s:\n' "$name" >&2
    compose logs --no-log-prefix "$name" >&2 || true
  fi
  fail "$name failed; see \"bash scripts/slice.sh logs $name\""
}

# fail_for_one_shot: does it for the first one-shot container that has failed, if there is one.
fail_for_one_shot() {
  local line
  while IFS= read -r line; do
    if [[ "$line" == *'|true' ]] && [ "$(readiness_of "$line")" = failed ]; then fail_for "${line%%|*}" true; fi
  done <<<"$(containers)"
}

# wait_until_ready <seconds> <service>...: waits for all of them within one time limit. A container that has
# failed ends the wait at once. Not `compose up --wait`: it takes the end of a one-shot container for a failure.
wait_until_ready() {
  local end=$((SECONDS + $1)) lines line name waiting
  shift
  while :; do
    lines="$(containers)" || fail 'could not list the containers of the slice'
    waiting=()
    for name in "$@"; do
      line="$(awk -F'|' -v name="$name" '$1 == name { print; exit }' <<<"$lines")"
      case "$(readiness_of "$line")" in
        ready) ;;
        waiting) waiting+=("$name") ;;
        failed)
          status >&2
          fail_for "$name" "${line##*|}"
          ;;
      esac
    done
    if [ "${#waiting[@]}" -eq 0 ]; then return; fi
    if [ "$SECONDS" -ge "$end" ]; then
      status >&2
      fail "not ready within the time limit: ${waiting[*]}; see \"bash scripts/slice.sh logs <service>\""
    fi
    sleep 1
  done
}

warn() { printf 'slice.sh: %s\n' "$1" >&2; }

# Prints the ids of this project's build cache records that no image uses, those built on others first. Reads
# `docker buildx du --verbose`. A record is ours when it is, or is built on, the step "WORKDIR /opt/<project>/<name>"
# that every Dockerfile here starts with, and on nothing else: BuildKit puts no label on a record. The base image
# below that step is not ours, nor is the copy of a build context, which cannot be told from that of another project.
# Fails when the list has no such step: right after a build there is one, so the list is not in a form we can read.
superseded_cache_records() {
  awk -v step="WORKDIR /opt/$PROJECT/" '
    function depth(id) { # steps from the WORKDIR step, which is 1; 0 for a record that is not ours
      if (id in ours) return 1
      if (parents[id] != 1 || !(parent[id] in seen)) return 0
      return depth(parent[id]) ? depth(parent[id]) + 1 : 0
    }
    function add_parent(name) { parents[id]++; parent[id] = name }
    { sub(/\r$/, "") }
    /^ID:/ { id = $2; seen[id] = 1; in_parents = 0; next }
    # One line with commas between them, or in newer versions of buildx a list below the word.
    /^Parents?:/ { count = split($2, names, ","); for (i = 1; i <= count; i++) add_parent(names[i]); in_parents = 1; next }
    in_parents && /^ - / { add_parent($2); next }
    { in_parents = 0 }
    # The first value counts: the totals at the end repeat two of the words.
    /^Reclaimable:/ && !(id in reclaimable) { reclaimable[id] = $2 }
    /^Shared:/ && !(id in shared) { shared[id] = $2 }
    /^Description:/ && !(id in described) {
      described[id] = 1
      sub(/^Description:[ \t]*/, "")
      sub(/^\[[^]]*\] /, "")
      if (index($0, step) == 1) ours[id] = 1
    }
    END {
      for (id in seen)
        if (reclaimable[id] == "true" && shared[id] == "false" && depth(id)) print depth(id), id
      for (id in ours) exit 0
      exit 3
    }' | LC_ALL=C sort -k1,1nr -k2 | cut -d' ' -f2
}

# Removes the old builds of this project: its images without a tag, then its build cache that no image uses. The images
# alone free nothing, their layers stay as build cache (decision 0038). Each image and each record is named by its id.
# Never a prune without an id: other projects have images and cache here too.
# A failure is told and does not stop `up`; the next run tries again.
remove_superseded_builds() {
  local list ids=() id facts output images=0 records=0
  if list="$(docker image ls --quiet --no-trunc --filter dangling=true --filter "label=$PROJECT_LABEL")"; then
    mapfile -t ids <<<"${list//$'\r'/}"
  else
    warn 'could not list the old images'
  fi
  for id in "${ids[@]}"; do
    [ -n "$id" ] || continue
    facts="$(docker image inspect --format '{{len .RepoTags}}|{{index .Config.Labels "com.docker.compose.project"}}' "$id")" || facts=''
    if [ "${facts%$'\r'}" != "0|$PROJECT" ]; then continue; fi
    # Without --force Docker keeps an image that a container uses, a stopped one too. With --no-prune it does not
    # also delete untagged parents, which nobody has looked at here.
    if output="$(docker rmi --no-prune "$id" 2>&1)"; then
      images=$((images + 1))
    else
      warn "left the old image $id: $output"
    fi
  done

  ids=()
  if ! list="$(docker buildx du --verbose)"; then
    warn 'could not list the build cache'
  elif [ -n "$list" ]; then
    if list="$(superseded_cache_records <<<"$list")"; then
      mapfile -t ids <<<"$list"
    else
      warn "found no build step of $PROJECT in the list of the build cache, so its old cache stays; the output of \"docker buildx du --verbose\" may have changed (decision 0038)"
    fi
  fi
  for id in "${ids[@]}"; do
    # The filter takes the id as a pattern, and one that is empty would match every record.
    if [[ ! "$id" =~ ^[a-z0-9]{25}$ ]]; then continue; fi
    # Without --all BuildKit itself keeps a record that an image uses.
    if output="$(docker buildx prune --force --filter "id=$id" 2>&1)" && [[ "$output" == *"$id"* ]]; then
      records=$((records + 1))
    else
      warn "could not remove the build cache record $id: $output"
    fi
  done
  printf 'slice.sh: removed %d old images and %d build cache records of %s\n' "$images" "$records" "$PROJECT"
}

up() { # up [--all]
  local wait_seconds="${SLICE_WAIT_SECONDS:-300}" names services what=()
  [[ "$wait_seconds" =~ ^[1-9][0-9]*$ ]] || fail "SLICE_WAIT_SECONDS must be a whole number of seconds, got \"$wait_seconds\""
  if [ "${1:-}" = '--all' ]; then
    build_services
    what=(--build)
  fi
  require_secrets_for_existing_data
  require_free_ports "$@"
  ensure_secrets "$SECRETS_FILE"
  load_env "$SECRETS_FILE"
  if [ "${1:-}" = '--all' ]; then
    names="$(compose config --services)" || fail "could not read ${COMPOSE_FILES[*]}"
  else
    names="$(infra_services)" || fail "could not read $INFRA_FILE"
  fi
  mapfile -t services <<<"${names//$'\r'/}"
  if [ "${1:-}" != '--all' ]; then what=("${services[@]}"); fi
  if ! compose up --detach "${what[@]}"; then
    status >&2
    # Compose stops here when a container waits for the end of a job that has failed.
    fail_for_one_shot
    fail 'not every container could be started; see "bash scripts/slice.sh logs <service>"'
  fi
  # Here the containers run on the new images, so nothing holds the old ones. Before the wait, which can fail.
  if [ "${1:-}" = '--all' ]; then remove_superseded_builds; fi
  wait_until_ready "$wait_seconds" "${services[@]}"
  SEED_KEYCLOAK_URL="http://127.0.0.1:$KEYCLOAK_PORT" SEED_SECRETS_FILE="$SECRETS_FILE" \
    SEED_TENANTS_FILE=deploy/tenants/tenants.local.yaml SEED_PUBLIC_SCHEME=http SEED_PUBLIC_PORT="$WALLET_WEB_PORT" \
    SEED_HTTP_TIMEOUT_SECONDS=30 bash scripts/seed-identity.sh local
}

command="${1:-}"
[ "$#" -eq 0 ] || shift
case "$command" in
  up) [ "$#" -eq 0 ] || { [ "$#" -eq 1 ] && [ "$1" = '--all' ]; } || usage ;;
  status) [ "$#" -eq 0 ] || usage ;;
  logs) [ "$#" -le 1 ] || usage ;;
  down) [ "$#" -eq 0 ] || { [ "$#" -eq 1 ] && [ "$1" = '--volumes' ]; } || usage ;;
  *) usage ;;
esac

[ -n "$PROJECT" ] || fail "found no project name in $INFRA_FILE"
require_docker
load_env "$VERSIONS_FILE"
case "$command" in
  up) up "$@" ;;
  status)
    load_secrets_or_placeholders
    status
    ;;
  logs)
    load_secrets_or_placeholders
    compose logs "$@"
    ;;
  down)
    load_secrets_or_placeholders
    compose down --remove-orphans "$@"
    ;;
esac
