#!/usr/bin/env bash
# One command that runs every check, in order, and stops at the first failure.
# Later tasks append their steps at the end.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

step() {
  printf '== %s\n' "$1"
}

step "tools: mise install --locked"
mise install --locked

step "dependencies: pnpm install --frozen-lockfile"
mise exec -- pnpm install --frozen-lockfile

step "public safety: self-test"
bash scripts/check-public-safety.sh --self-test

step "public safety: tracked files"
bash scripts/check-public-safety.sh

step "markdown lint"
mise exec -- pnpm exec markdownlint-cli2 "**/*.md"

step "nx: lint, typecheck, test"
mise exec -- pnpm nx run-many -t lint typecheck test

step "docs: generated files, manifest and links"
mise exec -- pnpm docs:check

printf '== all checks passed\n'
