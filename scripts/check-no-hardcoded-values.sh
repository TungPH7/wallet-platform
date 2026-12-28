#!/usr/bin/env bash
# Refuses values in the code that belong to configuration:
#   - in production code (src/main of services and libraries, src of Node projects without *.spec.ts and
#     *.test.ts): the id and host of every tenant, and the id and wallet number of every sample user;
#   - in services/, libs/, apps/ and deploy/test/, tests included: the name of a container image of
#     deploy/versions.env in front of a tag or a digest.
# The values are read from the files that own them, on every run. A value counts only as a whole word:
# the characters around it are not letters, digits or underscores, or an escape such as \n comes before it.
#
# One exemption, for the image named "node" only: 'node:<module>' in single or double quotes, where <module> is
# exactly the name of a module built into Node ('node:fs', "node:fs/promises"), is an import and no image. So an
# image written as node:<name of a built-in module> is not seen. Anything else after "node:" is a finding.
#
# Reads the files that git tracks or would add. Prints file:line:text for each finding.
# Exit code: 0 nothing found, 1 findings, 2 the check could not do its work (an input is missing or empty,
# or there is nothing to scan); it never passes without having compared something.
#
# Usage: bash scripts/check-no-hardcoded-values.sh [<directory>]
#        <directory>: another repository to check; for scripts/test/check-no-hardcoded-values.test.sh
# What it cannot see, and what to do about a finding: docs/how-to/run-checks.md
set -euo pipefail

# yq comes from the mise.toml of this repository, so the script stays in it and names files from there.
cd "$(dirname "${BASH_SOURCE[0]}")/.."
root="${1:-.}"

die() {
  printf 'check-no-hardcoded-values: %s\n' "$1" >&2
  exit 2
}

work="$(mktemp -d)" || die 'could not make a temporary directory'
trap 'rm -rf "$work"' EXIT

# read_values <file> <yq expression>: adds the values that the expression prints, one on each line. The
# expression names every required field, so a missing one is printed as "null".
values=()
read_values() {
  local text value
  [ -f "$root/$1" ] || die "$1 is missing"
  text="$(mise exec -- yq "$2" "$root/$1")" || die "could not read $1"
  text="${text//$'\r'/}"
  [ -n "$text" ] || die "$1 holds no value to look for"
  while IFS= read -r value; do
    case "$value" in '' | null) die "$1 has an entry without a value that is looked for" ;; esac
    values+=("$value")
  done <<<"$text"
}

tenant_files=()
for file in "$root"/deploy/tenants/tenants*.yaml; do
  if [ -f "$file" ]; then tenant_files+=("${file#"$root"/}"); fi
done
[ "${#tenant_files[@]}" -gt 0 ] || die 'found no file deploy/tenants/tenants*.yaml'
for file in "${tenant_files[@]}" test-fixtures/two-tenants/tenants.yaml; do
  read_values "$file" '.walletplatform.tenants[] | (.id, .host)'
done
for file in deploy/tenants/sample-data.yaml test-fixtures/two-tenants/sample-data.yaml; do
  read_values "$file" '.tenants[].users[] | (.id, .walletNumber)'
done

# <name>:<tag>@<digest>; the name can hold a colon too, before the port of a registry.
images=()
versions=deploy/versions.env
[ -f "$root/$versions" ] || die "$versions is missing"
while IFS= read -r line || [ -n "$line" ]; do
  line="${line%$'\r'}"
  [[ "$line" =~ ^[A-Z0-9_]+_IMAGE=(.*)$ ]] || continue
  name="${BASH_REMATCH[1]%%@*}"
  if [[ "${name##*/}" == *:* ]]; then name="${name%:*}"; fi
  [ -n "$name" ] || die "$versions has an image without a value"
  images+=("$name")
done <"$root/$versions"
[ "${#images[@]}" -gt 0 ] || die "$versions names no image"

# any_of <text>...: one extended regular expression that matches each text literally.
any_of() {
  printf '%s\n' "$@" | LC_ALL=C sort -u | sed 's/[][\\.^$*+?(){}|]/\\&/g' | paste -sd '|' -
}
# An escape in a string, such as \n, also ends the word in front, though its last character is a letter. Two
# backslashes are a backslash of the text: in "dir\\new" the word is "new".
escape='(^|[^\\])(\\\\)*\\([abefnrstv0]|x[0-9A-Fa-f]{2}|u[0-9A-Fa-f]{4})'
value_pattern="(^|[^A-Za-z0-9_]|$escape)($(any_of "${values[@]}"))([^A-Za-z0-9_]|\$)"
# ":-" comes before the default of a shell variable. Any other hyphen makes a longer image name.
image_pattern="(^|[^A-Za-z0-9_.-]|:-|$escape)($(any_of "${images[@]}"))(:[A-Za-z0-9_\$%{]|@[A-Za-z0-9\$%{])"

git -C "$root" ls-files -z --cached --others --exclude-standard >"$work/files" ||
  die 'git could not list the files'

# Directories that hold a package.json: the Node projects. The root has no code of its own, and a trial
# under spikes/ is not part of the product.
declare -A node_projects=()
while IFS= read -r -d '' file; do
  case "$file" in
    spikes/*) ;;
    */package.json) node_projects["${file%/package.json}"]=1 ;;
  esac
done <"$work/files"

is_production() { # is_production <file>
  local project="$1"
  [[ "$1" =~ ^(services/[^/]+|libs/[^/]+/[^/]+)/src/main/ ]] && return 0
  case "$1" in *.spec.ts | *.test.ts) return 1 ;; esac
  while [[ "$project" == */src/* ]]; do
    project="${project%/src/*}"
    if [ -n "${node_projects["$project"]:-}" ]; then return 0; fi
  done
  return 1
}

: >"$work/production"
: >"$work/all"
while IFS= read -r -d '' file; do
  # A deleted file that is still in the index.
  if [ ! -e "$root/$file" ] && [ ! -L "$root/$file" ]; then continue; fi
  if is_production "$file"; then printf '%s\0' "$file" >>"$work/production"; fi
  case "$file" in
    services/* | libs/* | apps/* | deploy/test/*) printf '%s\0' "$file" >>"$work/all" ;;
  esac
done <"$work/files"
[ -s "$work/production" ] || die 'found no production code to scan'

# scan <pattern> <file list>: prints the findings. grep exits 1 when it finds nothing, which is fine here,
# and with 2 when it could not read a file, which must not pass.
scan() {
  # shellcheck disable=SC2016 # the inner shell expands its own arguments.
  (cd "$root" && LC_ALL=C xargs -0 sh -c '
    pattern=$1; shift
    grep -HnE --binary-files=text -e "$pattern" -- "$@" || [ "$?" -eq 1 ]' sh "$1") <"$2" ||
    die 'grep could not read every file'
}

scan "$value_pattern" "$work/production" >"$work/value-hits"
scan "$image_pattern" "$work/all" >"$work/image-hits"

# Drops the findings that are only modules built into Node. The names come from the Node that mise.toml pins:
# it is there on every machine that runs the checks, and a list kept here would go stale with the next version.
# Each finding is searched again without the quoted specifiers, so an image on the same line still counts.
node_image=''
for name in "${images[@]}"; do
  if [ "$name" = node ]; then node_image=1; fi
done
if [ -n "$node_image" ] && [ -s "$work/image-hits" ]; then
  # Some names in the list carry the prefix already, such as node:test.
  text="$(mise exec -- node -p "require('node:module').builtinModules.map((name) => name.replace(/^node:/, '')).join('\n')")" ||
    die 'could not read the list of built-in modules from Node'
  text="${text//$'\r'/}"
  [ -n "$text" ] || die 'Node gave an empty list of built-in modules'
  mapfile -t modules <<<"$text"
  specifier="(['\"])node:($(any_of "${modules[@]}"))\\1"
  LC_ALL=C sed -E -e 's/^[^:]*:[0-9]+://' -e "s#$specifier#\\1\\1#g" "$work/image-hits" >"$work/image-texts" ||
    die 'could not set the built-in modules aside'
  { LC_ALL=C grep -nE --binary-files=text -e "$image_pattern" "$work/image-texts" || [ "$?" -eq 1 ]; } |
    LC_ALL=C sed 's/:.*/p/' >"$work/kept" || die 'could not search the findings again'
  LC_ALL=C sed -n -f "$work/kept" "$work/image-hits" >"$work/image-kept" || die 'could not list the findings'
  mv "$work/image-kept" "$work/image-hits"
fi

if [ -s "$work/value-hits" ]; then
  printf 'A tenant or sample user in production code; read it from the tenants file or the sample data file:\n'
  cat "$work/value-hits"
fi
if [ -s "$work/image-hits" ]; then
  printf 'A container image named in the code; read it from %s:\n' "$versions"
  cat "$work/image-hits"
fi
if [ -s "$work/value-hits" ] || [ -s "$work/image-hits" ]; then exit 1; fi
printf 'check-no-hardcoded-values: ok, %d values and %d images not found in the code\n' \
  "${#values[@]}" "${#images[@]}"
