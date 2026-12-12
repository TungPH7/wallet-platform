// Command line entry: `tsx tools/docs-tools/src/main.ts <gen|check>`. It always runs the command; it has no
// "am I the main module" guard, because such a guard can be false and then the docs gate exits 0 having
// checked nothing. Tests import runCli from cli.ts and never import this file.
// The repository is the one this file sits in; DOCS_TOOLS_ROOT points the entry at another one (main.test.ts).
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { runCli } from './cli';

const repoRoot = process.env.DOCS_TOOLS_ROOT ?? resolve(dirname(fileURLToPath(import.meta.url)), '../../..');
const result = runCli(process.argv.slice(2), repoRoot);
process.stdout.write(result.stdout);
process.exitCode = result.code;
