#!/usr/bin/env bash
# Guards the boundary of scripts/slice.sh: whatever the caller has in the environment, every Docker
# call it makes is limited to the Compose project of this repository. Other projects share the Docker
# daemon, and `down` removes containers and volumes.
#
# It needs no Docker. A copy of the script runs in a scratch directory with a fake `docker` first on
# PATH, which records each call. This proves what slice.sh asks for, not what Compose does with it.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/../.."

PROJECT=wallet-platform
failures=0

fail() {
  printf 'FAIL %s\n' "$1"
  failures=$((failures + 1))
}

# 1. slice.sh calls Compose in one place, and no other script calls it at all. Comments are skipped.
calls="$(git ls-files -z -- '*.sh' ':!scripts/test/' | xargs -0 grep -nE 'docker([[:space:]]+|-)compose' /dev/null |
  grep -vE '^[^:]+:[0-9]+:[[:space:]]*#' || true)"
if [ "$(grep -c . <<<"$calls")" -ne 1 ] || [[ "$calls" != scripts/slice.sh:* ]]; then
  fail 'docker compose must be called once, in the wrapper of scripts/slice.sh; found:'
  printf '%s\n' "$calls"
fi

# 2. Run every command with an environment that points Compose at another project.
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/repo/scripts/lib" "$work/repo/deploy/compose" "$work/bin"
cp scripts/slice.sh "$work/repo/scripts/"
cp scripts/lib/secrets.sh "$work/repo/scripts/lib/"
cp deploy/versions.env "$work/repo/deploy/"
cp deploy/compose/infra.yaml "$work/repo/deploy/compose/"

cat >"$work/bin/docker" <<'FAKE'
#!/usr/bin/env bash
{
  printf '%s' "$*"
  for name in $(compgen -e COMPOSE_); do printf ' [env %s]' "$name"; done
  printf '\n'
} >>"$FAKE_DOCKER_LOG"
# Port 1: nothing listens there, so the port check passes.
case " $* " in *' config '*) printf '        published: "1"\n' ;; esac
FAKE
chmod +x "$work/bin/docker"

export FAKE_DOCKER_LOG="$work/calls"
export PATH="$work/bin:$PATH"
export COMPOSE_PROJECT_NAME=decoy COMPOSE_FILE=decoy.yaml COMPOSE_PROFILES=decoy \
  COMPOSE_ENV_FILES=decoy.env COMPOSE_REMOVE_ORPHANS=1 COMPOSE_STATUS_STDOUT=1

for arguments in up status logs 'logs kafka' down 'down --volumes'; do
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
      "compose --project-name $PROJECT --env-file deploy/versions.env --file "*) ;;
      'ps '* | 'volume ls '*)
        [[ "$call " == *" --filter label=com.docker.compose.project=$PROJECT "* ]] ||
          fail "slice.sh $arguments: lists objects of every project: docker $call"
        ;;
      *) fail "slice.sh $arguments: not limited to the project: docker $call" ;;
    esac
  done <"$FAKE_DOCKER_LOG"
done

[ "$failures" -eq 0 ] || { printf 'slice.test.sh: %d failed\n' "$failures" >&2; exit 1; }
printf 'slice.test.sh: ok, every Docker call is limited to the project %s\n' "$PROJECT"
