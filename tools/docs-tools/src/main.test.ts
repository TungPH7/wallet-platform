// Runs the real command line entry in a child process, the way `pnpm docs:check` does, so a guard that
// makes the entry skip runCli (and exit 0 without checking anything) fails here.
import { spawnSync } from 'node:child_process';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import { afterAll, describe, expect, it } from 'vitest';
import { makeRepo, removeRepos } from './testing';

afterAll(removeRepos);

const ENTRY = fileURLToPath(new URL('./main.ts', import.meta.url));
const TSX_CLI = createRequire(import.meta.url).resolve('tsx/cli');

/** Runs the entry with tsx against the repository at repoRoot and returns its exit code and output. */
function runEntry(entry: string, args: string[], repoRoot: string) {
  const result = spawnSync(process.execPath, [TSX_CLI, entry, ...args], {
    cwd: repoRoot,
    encoding: 'utf8',
    env: { ...process.env, DOCS_TOOLS_ROOT: repoRoot },
  });
  return { code: result.status, stdout: result.stdout, stderr: result.stderr };
}

describe('command line entry', () => {
  it('exits 2 with the usage line on an unknown command', () => {
    const result = runEntry(ENTRY, ['nope'], makeRepo({}));
    expect(result.stdout).toContain('usage: docs-tools <gen|check>');
    expect(result.code).toBe(2);
  }, 30_000);
  it('exits 0 and prints a summary on a valid command', () => {
    const repo = makeRepo({ 'docs/_manifest.yaml': 'topics: []\nlabs: []\n' });
    expect(runEntry(ENTRY, ['gen'], repo).code).toBe(0);
    const result = runEntry(ENTRY, ['check'], repo);
    expect(result.stdout).toMatch(/^docs-tools check: ok, /);
    expect(result.code).toBe(0);
  }, 30_000);
  it('exits 1 when the check finds a problem', () => {
    const result = runEntry(ENTRY, ['check'], makeRepo({}));
    expect(result.stdout).toContain('docs/_manifest.yaml: manifest-missing');
    expect(result.code).toBe(1);
  }, 30_000);
});
