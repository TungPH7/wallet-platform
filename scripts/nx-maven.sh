#!/usr/bin/env bash
# Runs Nx for targets that may hold Maven tasks: bash scripts/nx-maven.sh run-many -t test
# On Windows it needs MAVEN_HOME, as check.sh sets it.
#
# The batch runner of @nx/maven loses the results of tasks when it uses more than one worker thread
# (nrwl/nx#38232). Nx then runs those tasks again without their order, and an "install" can fail with
# "did not assign a file to the build artifact". The runner takes its number of threads from the number
# of processors, so this script gives it one. Maven calls take turns there anyway. Decision 0009.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

one_worker='-XX:ActiveProcessorCount=1'
log="$(mktemp)"
trap 'rm -f "$log"' EXIT

# static: the output of every task is printed, which the two checks below read. The option stands right
# after the Nx command, because Nx hands everything after a "--" of the caller to the tasks.
code=0
JDK_JAVA_OPTIONS="${JDK_JAVA_OPTIONS:+$JDK_JAVA_OPTIONS }$one_worker" \
  mise exec -- pnpm nx "$1" --output-style=static "${@:2}" 2>&1 | tee "$log" || code=$?

# Surefire must hide the option from the test JVMs, or concurrency tests run on one processor. The java
# launcher prints this note whenever it reads the variable, but the note does not name the process. In a
# failed run it can be the one of the batch runner itself, whose stderr is printed then. In a green run
# it can be the one of Maven (NX_BATCH_MODE=false) or of the batch runner (NX_VERBOSE_LOGGING=true).
if [ "$code" -eq 0 ] && grep -q -- "Picked up JDK_JAVA_OPTIONS:.*$one_worker" "$log"; then
  printf 'nx-maven.sh: a java process reported that it read %s from JDK_JAVA_OPTIONS. Test JVMs must not: keep the variable in excludedEnvironmentVariables of Surefire (libs/java/platform-parent/pom.xml).\n' "$one_worker" >&2
  printf 'nx-maven.sh: with NX_BATCH_MODE=false or NX_VERBOSE_LOGGING=true it can be Maven or the batch runner instead (decision 0009).\n' >&2
  code=1
fi

# @nx/maven reads results from the stderr of the runner and does not print them. One that shows up here
# went to stdout instead: it was lost, and Nx ran the task again.
lost="$(grep -oE 'NX_RESULT:\{"task":"[^"]+' "$log" | sed 's/.*"//' | sort -u || true)"
if [ -n "$lost" ]; then
  printf 'nx-maven.sh: the batch runner of @nx/maven lost the results of these tasks, so Nx ran them again (decision 0009):\n%s\n' "$lost" >&2
  printf 'nx-maven.sh: after fixing the cause run "mise exec -- pnpm nx reset": the cache may replay this output.\n' >&2
  code=1
fi
exit "$code"
