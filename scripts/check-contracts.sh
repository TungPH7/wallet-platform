#!/usr/bin/env bash
# Checks of the contracts in contracts/ (decision page 0010). check.sh runs the three subcommands in
# this order, before any Nx step, so that a breaking contract change is reported as such and not as a
# compile error somewhere else.
#
# Usage: bash scripts/check-contracts.sh lint           buf lint on the event contracts; needs the base
#                                                      revision too, see refuse_hidden_entries
#        bash scripts/check-contracts.sh buf-breaking   event contracts against the base revision
#        bash scripts/check-contracts.sh oasdiff        OpenAPI files against the base revision
#
# The base revision is $NX_BASE when it is set (CI: nrwl/nx-set-shas), otherwise origin/main. A
# contract that the base revision does not have is reported as skipped, never as passed.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

base="${NX_BASE:-origin/main}"

# Warnings accepted on purpose, one line each with its reason. A line counts only in the change that
# adds it. There is no such file for errors (decision page 0010).
warn_ignore=contracts/openapi/oasdiff-warn-ignore.txt

die() {
  printf 'check-contracts: %s\n' "$1" >&2
  exit 1
}

require_base() {
  git rev-parse --verify --quiet "${base}^{commit}" >/dev/null ||
    die "the base revision \"$base\" is not in this clone; run \`git fetch origin main\`, or check out with the full history"
}

# git stores a symbolic link as its target path, and lists nothing below a linked directory or a
# submodule, so either one in contracts/ would hide contracts and warnings from the comparison. The
# index is checked as well as the working tree, where a submodule is a plain directory: the change that
# adds an entry must fail, because once the entry is in the base every later change fails.
refuse_hidden_entries() {
  local found
  found="$(find contracts ! -type f ! -type d)" || die "could not list contracts in the working tree"
  [ -z "$found" ] ||
    die "contracts/ in the working tree holds an entry that is not a regular file: ${found//$'\n'/, }"
  found="$(git ls-files -s -- contracts | awk '$1 !~ /^100/')" || die "could not list contracts in the index"
  [ -z "$found" ] ||
    die "contracts/ in the index holds an entry that is not a regular file: ${found//$'\n'/, }"
  found="$(git ls-tree -r "$base" -- contracts | awk '$1 !~ /^100/')" || die "could not list contracts at $base"
  [ -z "$found" ] ||
    die "contracts/ at $base holds an entry that is not a regular file: ${found//$'\n'/, }"
}

# Reads NUL-terminated paths and refuses every one that is not a plainly named .yaml file, so that no
# later step has to handle an odd name. $1 says where the paths come from.
refuse_odd_names() {
  local LC_ALL=C path odd=0
  while IFS= read -r -d '' path; do
    # The one file here that is not a contract.
    [ "$path" != "$warn_ignore" ] || continue
    if [[ ! "$path" =~ ^contracts/openapi(/[A-Za-z0-9._-]+)+\.yaml$ ]]; then
      printf 'check-contracts: name not allowed in %s: %q; use letters, digits, dot, underscore and hyphen, and the ending .yaml\n' "$1" "$path" >&2
      odd=1
    fi
  done
  return "$odd"
}

refuse_odd_openapi_names() {
  local failed=0
  find contracts/openapi ! -type d -print0 | refuse_odd_names 'the working tree' || failed=1
  git ls-files -z -- contracts/openapi | refuse_odd_names 'the index' || failed=1
  git ls-tree -r -z --name-only "$base" -- contracts/openapi | refuse_odd_names "$base" || failed=1
  [ "$failed" -eq 0 ] || exit 1
}

# Files with the extension $2 under the directory $1 in the base revision, one path per line. With -z
# git prints every name as it is; without it, a name with a non-ASCII character comes out quoted.
base_files() {
  local paths
  paths="$(git ls-tree -r -z --name-only "$base" -- "$1" | tr '\0' '\n')" || die "could not list $1 at $base"
  awk -v ext="$2" 'substr($0, length($0) - length(ext) + 1) == ext' <<<"$paths"
}

buf_breaking() {
  local protos
  protos="$(base_files contracts/events .proto)"
  if [ -z "$protos" ]; then
    printf 'check-contracts: SKIPPED buf breaking: %s has no event contract yet, nothing to compare with\n' "$base"
    return
  fi
  # A tar of the base revision instead of buf's own git input: that one clones the repository with a
  # depth of 50 commits, and the base can be older (https://buf.build/docs/reference/inputs/#git).
  git archive --format=tar "$base" contracts |
    mise exec -- buf breaking contracts --against '-#format=tar,subdir=contracts'
  printf 'check-contracts: ok, event contracts are compatible with %s\n' "$base"
}

# oasdiff also takes options from a configuration file in the current directory, and such a file can
# hide errors (err-ignore, severity-levels). Any extension is refused: oasdiff reads more of them than
# its documentation lists.
refuse_oasdiff_config() {
  local found
  found="$(find . -maxdepth 1 \( -iname '.oasdiff.*' -o -iname 'oasdiff.*' \))" ||
    die "could not look for an oasdiff configuration file"
  [ -z "$found" ] ||
    die "oasdiff would read its options from ${found//$'\n'/, }, which can hide breaking changes; remove it"
}

# The lines of $warn_ignore that the base revision does not have. An entry that is already in the base
# belongs to an earlier change, so it must not accept the same warning again. Trailing white space is
# dropped, so that a changed line ending does not make an old line new.
added_entries() {
  local listed attributes old=''
  [ -f "$warn_ignore" ] || die "$warn_ignore is missing; it must exist even when it accepts nothing"
  # These attributes make the checked-out text differ from the stored one, so old lines would look new.
  attributes="$(git check-attr ident filter working-tree-encoding -- "$warn_ignore" |
    awk '!/: (unspecified|unset)$/')" || die "could not read the git attributes of $warn_ignore"
  [ -z "$attributes" ] || die "git attribute not allowed: ${attributes//$'\n'/, }"
  listed="$(git ls-tree --name-only "$base" -- "$warn_ignore")" || die "could not list $warn_ignore at $base"
  if [ -n "$listed" ]; then
    old="$(git show "$base:$warn_ignore")" || die "could not read $warn_ignore at $base"
  fi
  awk '{ sub(/[ \t\r]+$/, "") } !current { old[$0]; next } !($0 in old)' - current=1 "$warn_ignore" <<<"$old" ||
    die "could not compare $warn_ignore with $base"
}

# Compares two versions of an OpenAPI file. Each file must be self-contained: the content behind a $ref
# to a URL or another file can change without a change of the contract file. The level draft includes
# every endpoint; by default oasdiff leaves out those marked draft or alpha.
run_oasdiff() {
  mise exec -- oasdiff breaking --config "$work/config.yaml" --allow-external-refs=false \
    --stability-level draft --fail-on WARN --warn-ignore "$work/warn-ignore.txt" "$1" "$2"
}

oasdiff_breaking() {
  refuse_oasdiff_config
  refuse_odd_openapi_names
  local in_base in_tree file failed=0
  work="$(mktemp -d)"
  trap 'rm -rf "$work"' EXIT
  added_entries >"$work/warn-ignore.txt"
  # An explicit configuration file, here an empty one, turns off the lookup of any other.
  unset OASDIFF_CONFIG
  : >"$work/config.yaml"
  in_base="$(base_files contracts/openapi .yaml)"
  while IFS= read -r file; do
    [ -n "$file" ] || continue
    if [ ! -f "$file" ]; then
      printf 'check-contracts: %s is in %s but was removed; removing a REST contract is a breaking change\n' "$file" "$base" >&2
      failed=1
    elif run_oasdiff "$base:$file" "$file"; then
      printf 'check-contracts: ok, %s has no error and no unaccepted warning against %s\n' "$file" "$base"
    else
      printf 'check-contracts: %s has an error or an unaccepted warning, or could not be compared with %s\n' "$file" "$base" >&2
      failed=1
    fi
  done <<<"$in_base"

  in_tree=0
  while IFS= read -r file; do
    [ -n "$file" ] || continue
    [ "$file" != "$warn_ignore" ] || continue
    in_tree=$((in_tree + 1))
    case $'\n'"$in_base"$'\n' in
      *$'\n'"$file"$'\n'*) ;;
      *)
        # Compared with itself, only to refuse a file that oasdiff cannot load as the next base.
        if run_oasdiff "$file" "$file" >/dev/null; then
          printf 'check-contracts: SKIPPED oasdiff for %s: %s does not have it yet, nothing to compare with\n' "$file" "$base"
        else
          printf 'check-contracts: oasdiff cannot load the new contract %s\n' "$file" >&2
          failed=1
        fi
        ;;
    esac
  done <<<"$(find contracts/openapi -type f | LC_ALL=C sort)"
  [ "$in_tree" -gt 0 ] || die "found no OpenAPI file in contracts/openapi"
  return "$failed"
}

case "${1:-}" in
  lint | buf-breaking | oasdiff) ;;
  *) die "usage: bash scripts/check-contracts.sh lint|buf-breaking|oasdiff" ;;
esac
require_base
refuse_hidden_entries

case "$1" in
  lint)
    mise exec -- buf lint contracts
    printf 'check-contracts: ok, buf lint found nothing\n'
    ;;
  buf-breaking) buf_breaking ;;
  oasdiff) oasdiff_breaking ;;
esac
