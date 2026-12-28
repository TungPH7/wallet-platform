#!/usr/bin/env bash
# Guard for the Nx steps of check.sh. Nx runs only the targets it finds: a project that lost its
# target (a renamed package script, a dropped plugin, a Maven module Nx no longer reads) is skipped
# without an error, and `nx affected` prints "No tasks were run" and exits 0, which is also its
# normal output on a docs-only change. So a check could stop running and the gate would stay green.
#
# This script derives what must exist from the sources of truth, not from a list written here, and
# asks Nx whether it sees it:
#   - every workspace package (from `pnpm -r ls`, so pnpm-workspace.yaml stays the only list) that
#     declares one of the scripts in PACKAGE_TARGETS must be an Nx project with a target of that name;
#   - every Maven module of the reactor (the root pom.xml and its <module> entries, recursively) must
#     be an Nx project named groupId:artifactId with every target in MAVEN_TARGETS;
#   - every Maven module with hand-written production code (src/main) must also have the target
#     "coverage", unless it is listed in WITHOUT_COVERAGE;
#   - every workspace package with a directory src/ must also have the script and target "coverage-check",
#     unless it is listed in WITHOUT_COVERAGE;
#   - every Maven module with the profile pact-provider must also have the target "pact-verify": the ordinary
#     tests leave out what that profile runs;
#   - that target must depend on the target "pact-generate" of at least one project, each project it names must
#     have that target, and every package with the script pact-generate must be named by a pact-verify. Without
#     the first two, pact-verify would check a contract left on the disk by an earlier run.
# Prints one line per missing project and target and exits 1; prints a summary and exits 0 otherwise.
#
# Usage: bash scripts/check-nx-projects.sh   (from check.sh, after MAVEN_HOME is set)
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

# The targets check.sh runs through Nx: `-t pact-verify` (which needs pact-generate), `-t lint typecheck test`,
# `-t coverage`, `-t coverage-check` and the docs site `build`.
PACKAGE_TARGETS=(lint typecheck test build coverage-check pact-generate)
MAVEN_TARGETS=(test)
# Modules with src/main and packages with src/ outside the coverage gate (decision 0028), each with its reason.
WITHOUT_COVERAGE=(
  dev.walletplatform:test-support # helpers for tests, never part of a running service
  @wallet-platform/test-support  # the same for TypeScript
  docs-tools                     # a tool of this repository, not part of the product
)

die() {
  printf 'check-nx-projects: %s\n' "$1" >&2
  exit 1
}

# Reads one POM and prints "id <groupId>:<artifactId>" and one "module <path>" per <module> entry.
# It walks the element tags (XML comments removed first) and keeps the values whose element path is
# project/artifactId, project/groupId, project/parent/groupId and project/modules/module, so an
# artifactId inside parent, dependencies, build or profiles is never taken for the project's own.
# A POM that omits its groupId inherits the parent's (https://maven.apache.org/pom.html, "Maven
# Coordinates"). Uses only POSIX awk (index, substr, sub), so gawk in Git Bash and mawk on Ubuntu
# read it the same way.
# shellcheck disable=SC2016
POM_AWK='
function trim(x) { gsub(/^[ \t]+|[ \t]+$/, "", x); return x }
{ sub(/\r$/, ""); s = s $0 " " }
END {
  while ((i = index(s, "<!--")) > 0) {
    rest = substr(s, i + 4)
    j = index(rest, "-->")
    if (j == 0) { s = substr(s, 1, i - 1); break }
    s = substr(s, 1, i - 1) substr(rest, j + 3)
  }
  depth = 0
  pos = 1
  while ((i = index(substr(s, pos), "<")) > 0) {
    start = pos + i - 1
    rest = substr(s, start)
    j = index(rest, ">")
    if (j == 0) break
    tag = substr(rest, 2, j - 2)
    pos = start + j
    first = substr(tag, 1, 1)
    if (first == "?" || first == "!") continue
    if (first == "/") { depth--; continue }
    if (substr(tag, length(tag), 1) == "/") continue
    name = tag
    sub(/[ \t].*$/, "", name)
    depth++
    stack[depth] = name
    path = stack[1]
    for (k = 2; k <= depth; k++) path = path "/" stack[k]
    text = substr(s, pos)
    value = trim(substr(text, 1, index(text "<", "<") - 1))
    if (path == "project/artifactId") artifact = value
    else if (path == "project/groupId") group = value
    else if (path == "project/parent/groupId") parent_group = value
    else if (path == "project/modules/module") modules[++count] = value
  }
  if (group == "") group = parent_group
  print "id " group ":" artifact
  for (k = 1; k <= count; k++) print "module " modules[k]
}'

maven_ids=()
coverage_ids=()
pact_ids=()

# Adds the coordinates of the POM in directory $1 and, recursively, of its modules to maven_ids.
read_reactor() {
  local dir="$1" out line id
  [ -f "$dir/pom.xml" ] || die "no pom.xml in $dir (listed as a Maven module); fix the <module> entry"
  out="$(awk "$POM_AWK" "$dir/pom.xml")" || die "could not read $dir/pom.xml with awk"
  while IFS= read -r line; do
    case "$line" in
      "id "*)
        id="${line#id }"
        case "$id" in
          ?*:?*)
            maven_ids+=("$id")
            if [ -d "$dir/src/main" ] && [[ " ${WITHOUT_COVERAGE[*]} " != *" $id "* ]]; then coverage_ids+=("$id"); fi
            if grep -q '<id>pact-provider</id>' "$dir/pom.xml"; then pact_ids+=("$id"); fi
            ;;
          *) die "could not read groupId and artifactId from $dir/pom.xml (got \"$id\")" ;;
        esac
        ;;
      "module "*) read_reactor "$dir/${line#module }" ;;
    esac
  done <<<"$out"
}

# Prints "src <package>" for every workspace package that has a directory src/, and "<target> <package>" for
# every script in its package.json that is named like one of the targets given as arguments. The workspace
# root is left out. Returns non-zero when the listing fails or its JSON is not the expected array of
# {name, path}: the caller runs it in a command substitution, where errexit does not apply, so every step
# checks its own status.
packages_with_scripts() {
  local packages
  packages="$(mise exec -- pnpm -r ls --depth -1 --json)" || {
    printf 'check-nx-projects: "pnpm -r ls --depth -1 --json" failed\n' >&2
    return 1
  }
  # shellcheck disable=SC2016 # the single-quoted text is JavaScript; ${...} in it is for node, not for bash.
  mise exec -- node -e '
    const { existsSync, readFileSync } = require("node:fs");
    const { join, resolve } = require("node:path");
    const [packages, ...targets] = process.argv.slice(1);
    const list = JSON.parse(packages);
    if (!Array.isArray(list)) throw new Error("pnpm -r ls --json did not print an array");
    for (const { name, path } of list) {
      if (typeof name !== "string" || typeof path !== "string") throw new Error("a package without name or path");
      if (resolve(path) === resolve(".")) continue;
      if (existsSync(join(path, "src"))) console.log(`src ${name}`);
      const scripts = JSON.parse(readFileSync(join(path, "package.json"), "utf8")).scripts ?? {};
      for (const target of targets) if (Object.hasOwn(scripts, target)) console.log(`${target} ${name}`);
    }' "$packages" "$@" || {
    printf 'check-nx-projects: could not read the workspace packages from the output of pnpm -r ls\n' >&2
    return 1
  }
}

# The Nx projects that have target $1, one JSON array.
nx_projects_with() {
  mise exec -- pnpm nx show projects --with-target "$1" --json
}

# Prints the projects whose target pact-generate the target pact-verify of project $1 depends on, one per line.
# Only the forms that name a project count: {"projects": ..., "target": ...} and "<project>:pact-generate".
contract_sources_of() {
  local project
  project="$(mise exec -- pnpm nx show project "$1" --json)" || return 1
  # On stdin: the description of a project is too long for an argument on Windows.
  printf '%s' "$project" | mise exec -- node -e '
    const project = JSON.parse(require("node:fs").readFileSync(0, "utf8"));
    const suffix = ":pact-generate";
    for (const dependency of project.targets["pact-verify"].dependsOn ?? []) {
      if (typeof dependency === "string") {
        if (dependency.endsWith(suffix)) console.log(dependency.slice(0, -suffix.length));
      } else if (dependency.target === "pact-generate") {
        for (const name of [dependency.projects ?? []].flat()) console.log(name);
      }
    }'
}

read_reactor .
[ "${#maven_ids[@]}" -gt 0 ] || die "found no Maven module in pom.xml"
[ "${#coverage_ids[@]}" -gt 0 ] || die "found no Maven module with src/main, so no coverage would be checked"
[ "${#pact_ids[@]}" -gt 0 ] || die "found no Maven module with the profile pact-provider, so no message contract would be verified"

declare -A seen=()
for target in "${PACKAGE_TARGETS[@]}" "${MAVEN_TARGETS[@]}" coverage pact-verify; do
  [ -n "${seen[$target]:-}" ] && continue
  seen[$target]="$(nx_projects_with "$target")" || die "nx show projects --with-target $target failed"
  [[ "${seen[$target]}" == "["* ]] || die "nx show projects --with-target $target did not print a JSON array"
done

missing=0
checked=0
expect() { # expect <project> <target> <why the project must have the target>
  checked=$((checked + 1))
  case "${seen[$2]}" in
    *"\"$1\""*) ;;
    *)
      printf 'check-nx-projects: Nx has no project "%s" with the target "%s" (%s)\n' "$1" "$2" "$3" >&2
      missing=$((missing + 1))
      ;;
  esac
}

# A plain, checked assignment: a failure inside a here-string's command substitution would not stop
# the script, and an empty list would make the package side pass without checking anything.
package_lines="$(packages_with_scripts "${PACKAGE_TARGETS[@]}")" || die "could not list the workspace packages"
case $'\n'"$package_lines" in
  *$'\n'"test "*) ;;
  *) die "found no workspace package with a test script; the package list is empty or unreadable" ;;
esac
while IFS=' ' read -r target name; do
  case "$target" in
    '') ;;
    src)
      if [[ " ${WITHOUT_COVERAGE[*]} " != *" $name "* ]]; then
        expect "$name" coverage-check "it has src/; copy the script from another package.json, see decision 0028"
      fi
      ;;
    *) expect "$name" "$target" "its package.json has the script $target" ;;
  esac
done <<<"$package_lines"

for id in "${maven_ids[@]}"; do
  for target in "${MAVEN_TARGETS[@]}"; do
    expect "$id" "$target" "a module of the Maven reactor in pom.xml"
  done
done

for id in "${coverage_ids[@]}"; do
  expect "$id" coverage "it has src/main; copy the target from another project.json, see decision 0028"
done

contract_sources=$'\n'
for id in "${pact_ids[@]}"; do
  expect "$id" pact-verify "its pom.xml has the profile pact-provider; see services/wallet-ledger/project.json"
  [[ "${seen[pact-verify]}" == *"\"$id\""* ]] || continue
  sources="$(contract_sources_of "$id")" || die "could not read what the target pact-verify of $id depends on"
  if [ -z "$sources" ]; then
    checked=$((checked + 1))
    missing=$((missing + 1))
    printf 'check-nx-projects: the target "pact-verify" of "%s" depends on no target "pact-generate"; name the consumer in its dependsOn\n' "$id" >&2
    continue
  fi
  contract_sources+="$sources"$'\n'
  while IFS= read -r name; do
    expect "$name" pact-generate "the target pact-verify of $id depends on it"
  done <<<"$sources"
done
while IFS=' ' read -r target name; do
  [ "$target" = pact-generate ] || continue
  checked=$((checked + 1))
  [[ "$contract_sources" == *$'\n'"$name"$'\n'* ]] && continue
  missing=$((missing + 1))
  printf 'check-nx-projects: no target "pact-verify" depends on "pact-generate" of "%s"; its contract would not be verified\n' "$name" >&2
done <<<"$package_lines"

if [ "$missing" -ne 0 ]; then
  printf 'check-nx-projects: %d of %d checks failed; Nx would skip what is missing without an error\n' "$missing" "$checked" >&2
  exit 1
fi
printf 'check-nx-projects: ok, %d checks of project targets passed (%d Maven modules)\n' "$checked" "${#maven_ids[@]}"
