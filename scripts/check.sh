#!/usr/bin/env bash
# One command that runs every check, in order, and stops at the first failure.
# Order: tools and quick checks, then the contract checks with the message contract tests last, then the
# other Nx steps; every other step is appended at the end. The first failure ends the run, so a breaking
# contract change has to be reported by a contract check and not by the compile error or failing test it causes.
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

step "contracts: buf lint"
bash scripts/check-contracts.sh lint

step "contracts: buf breaking"
bash scripts/check-contracts.sh buf-breaking

step "contracts: oasdiff breaking"
bash scripts/check-contracts.sh oasdiff

# Next.js reports its use when it builds (https://nextjs.org/telemetry). Several steps can reach the build of
# apps/wallet-web, so this turns it off for all of them.
export NEXT_TELEMETRY_DISABLED=1

# @nx/maven runs Maven inside its batch runner when it finds a Maven home. Without one it starts
# `mvn` through Java's ProcessBuilder, which cannot start mvn.cmd on Windows, so every Maven task
# fails there. Point it at the Maven that mise pins.
MAVEN_HOME="$(mise exec -- mvn --version | sed -n 's/^Maven home: //p' | tr -d '\r')"
if [ -z "$MAVEN_HOME" ] || [ ! -d "$MAVEN_HOME" ]; then
  printf 'check.sh: could not read the Maven home from "mise exec -- mvn --version" (got "%s").\n' "$MAVEN_HOME" >&2
  printf 'check.sh: run "mise install --locked", then "mise exec -- mvn --version" and look for its "Maven home:" line.\n' >&2
  exit 1
fi
export MAVEN_HOME

# Nx skips a project that has lost a target without an error ("No tasks were run"), so first prove
# that every package script and every Maven module the nx steps rely on is an Nx project target.
step "nx: every package script and Maven module is an Nx target"
bash scripts/check-nx-projects.sh

# CI sets NX_BASE and NX_HEAD (nrwl/nx-set-shas); then only the tasks a change reaches run.
# scripts/nx-maven.sh runs Nx where Maven tasks can be among the targets; it says why. It prints the output
# of every task, so that the log shows which tests ran and which were skipped.

# Before the tests of the services: an event that no longer holds what a consumer reads is to be reported
# here, by the name of the field, and not by a test that fails because of it.
step "contract: provider verifies the consumer pact"
if [ -n "${NX_BASE:-}" ]; then
  bash scripts/nx-maven.sh affected -t pact-verify --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"
else
  bash scripts/nx-maven.sh run-many -t pact-verify
fi

if [ -n "${NX_BASE:-}" ]; then
  step "nx: lint, typecheck, test (affected since ${NX_BASE})"
  bash scripts/nx-maven.sh affected -t lint typecheck test --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"
else
  step "nx: lint, typecheck, test (all projects)"
  bash scripts/nx-maven.sh run-many -t lint typecheck test
fi

step "java: format check (spotless)"
mise exec -- mvn -q spotless:check

step "docs: generated files, manifest and links"
mise exec -- pnpm docs:check

# Docker is not managed by mise; the Structurizr CLI runs in its pinned image.
step "c4: diagrams match the Structurizr model"
bash scripts/c4.sh check

# The documentation site (apps/docs-site) reads docs/; its Nx build target lists docs/ among its
# inputs, so the cache and nx affected see a change to any page. Docusaurus checks npm for a newer
# version on each local run (update-notifier); NO_UPDATE_NOTIFIER turns that request off.
export NO_UPDATE_NOTIFIER=1
if [ -n "${NX_BASE:-}" ]; then
  step "docs site: build (if affected since ${NX_BASE})"
  mise exec -- pnpm nx affected -t build --exclude='*,!docs-site' --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"
else
  step "docs site: build"
  mise exec -- pnpm nx build docs-site
fi

# ShellCheck reads .shellcheckrc. --format=gcc prints one line per finding without the source line: on
# Windows the default format stops with "commitBuffer: invalid argument" at the first source line
# with Vietnamese text. Only files known to git are checked; an empty list makes shellcheck fail.
step "shell: shellcheck"
git ls-files -z -- '*.sh' | xargs -0 mise exec -- shellcheck --format=gcc

step "shell: tests"
for test in scripts/test/*.test.sh; do
  bash "$test"
done

# The Nx step above has run the tests, or taken them from the cache, and left their coverage in target/. So
# --excludeTaskDependencies: without it Nx would start the tests again on a fresh checkout, because its cache
# misses there (decision 0028). A module without a coverage result fails. The log of a failure names the
# module and the ratio that is too low.
if [ -n "${NX_BASE:-}" ]; then
  step "coverage: java (affected since ${NX_BASE})"
  bash scripts/nx-maven.sh affected -t coverage --excludeTaskDependencies --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"
else
  step "coverage: java"
  bash scripts/nx-maven.sh run-many -t coverage --excludeTaskDependencies
fi

# The same for TypeScript: the Nx step has run the tests and left their coverage in .vitest/ of each package; the
# target compares it with the thresholds and fails when there is none (decision 0028). No Maven task is involved.
if [ -n "${NX_BASE:-}" ]; then
  step "coverage: typescript (affected since ${NX_BASE})"
  mise exec -- pnpm nx affected -t coverage-check --excludeTaskDependencies --output-style=static --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"
else
  step "coverage: typescript"
  mise exec -- pnpm nx run-many -t coverage-check --excludeTaskDependencies --output-style=static
fi

step "source: no hard-coded tenant or image"
bash scripts/check-no-hardcoded-values.sh

printf '== all checks passed\n'
