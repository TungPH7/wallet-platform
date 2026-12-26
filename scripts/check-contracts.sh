#!/usr/bin/env bash
# Checks of the contracts in contracts/ (decision page 0010). check.sh runs the three subcommands in
# this order, before any Nx step, so that a breaking contract change is reported as such and not as a
# compile error somewhere else.
#
# Usage: bash scripts/check-contracts.sh lint           buf lint on the event contracts
#        bash scripts/check-contracts.sh buf-breaking   event contracts against the base revision
#        bash scripts/check-contracts.sh oasdiff        OpenAPI files against the base revision
#
# The base revision is $NX_BASE when it is set (CI: nrwl/nx-set-shas), otherwise origin/main. A
# contract that the base revision does not have is reported as skipped, never as passed.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

base="${NX_BASE:-origin/main}"

# Warnings accepted on purpose, one line each with its reason. oasdiff applies this file to warnings
# only: there is no such file for errors (decision page 0010).
warn_ignore=contracts/openapi/oasdiff-warn-ignore.txt

die() {
  printf 'check-contracts: %s\n' "$1" >&2
  exit 1
}

require_base() {
  git rev-parse --verify --quiet "${base}^{commit}" >/dev/null ||
    die "the base revision \"$base\" is not in this clone; run \`git fetch origin main\`, or check out with the full history"
}

# Files with the extension $2 under the directory $1 in the base revision, one path per line.
base_files() {
  local paths
  paths="$(git ls-tree -r --name-only "$base" -- "$1")" || die "could not list $1 at $base"
  awk -v ext="$2" 'substr($0, length($0) - length(ext) + 1) == ext' <<<"$paths"
}

buf_breaking() {
  require_base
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

oasdiff_breaking() {
  require_base
  local in_base in_tree file failed=0
  in_base="$(base_files contracts/openapi .yaml)"
  while IFS= read -r file; do
    [ -n "$file" ] || continue
    if [ ! -f "$file" ]; then
      printf 'check-contracts: %s is in %s but was removed; removing a REST contract is a breaking change\n' "$file" "$base" >&2
      failed=1
    elif mise exec -- oasdiff breaking --fail-on WARN --warn-ignore "$warn_ignore" "$base:$file" "$file"; then
      printf 'check-contracts: ok, %s has no error and no unaccepted warning against %s\n' "$file" "$base"
    else
      printf 'check-contracts: %s has an error or an unaccepted warning, or could not be compared with %s\n' "$file" "$base" >&2
      failed=1
    fi
  done <<<"$in_base"

  in_tree=0
  while IFS= read -r file; do
    [ -n "$file" ] || continue
    # The one file here that is not a contract.
    [ "$file" != "$warn_ignore" ] || continue
    if [[ "$file" != *.yaml ]]; then
      printf 'check-contracts: %s is not a .yaml file, so it would never be compared; rename or move it\n' "$file" >&2
      failed=1
      continue
    fi
    in_tree=$((in_tree + 1))
    case $'\n'"$in_base"$'\n' in
      *$'\n'"$file"$'\n'*) ;;
      *) printf 'check-contracts: SKIPPED oasdiff for %s: %s does not have it yet, nothing to compare with\n' "$file" "$base" ;;
    esac
  done <<<"$(find contracts/openapi -type f | LC_ALL=C sort)"
  [ "$in_tree" -gt 0 ] || die "found no OpenAPI file in contracts/openapi"
  return "$failed"
}

case "${1:-}" in
  lint)
    mise exec -- buf lint contracts
    printf 'check-contracts: ok, buf lint found nothing\n'
    ;;
  buf-breaking) buf_breaking ;;
  oasdiff) oasdiff_breaking ;;
  *) die "usage: bash scripts/check-contracts.sh lint|buf-breaking|oasdiff" ;;
esac
