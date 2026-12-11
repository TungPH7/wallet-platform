// Command line: `gen` writes the generated docs files, `check` exits 1 when sources, manifest, links or
// generated files have a problem. Run through tsx: `tsx tools/docs-tools/src/cli.ts <gen|check>`.
import { existsSync, mkdirSync, readFileSync, realpathSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { parse } from 'yaml';
import { checkLinks } from './links';
import { generatedFiles } from './render';
import {
  checkManifest,
  isGenerated,
  listDocFiles,
  MANIFEST_PATH,
  readText,
  scanDocs,
  sortIssues,
  type DocsModel,
} from './scan';
import type { Issue } from './types';

export interface CliResult {
  code: number;
  stdout: string;
}

const USAGE = 'usage: docs-tools <gen|check>\n';
const MANIFEST_LISTS = ['topics', 'labs'];

const onDisk = (repoRoot: string, path: string): string => join(repoRoot, ...path.split('/'));
const formatIssue = (issue: Issue): string => `${issue.file}: ${issue.rule}: ${issue.message}\n`;

/** Runs one command against the repository at repoRoot; never exits the process. */
export function runCli(args: string[], repoRoot: string): CliResult {
  if (args.length === 1 && args[0] === 'gen') return gen(repoRoot);
  if (args.length === 1 && args[0] === 'check') return check(repoRoot);
  return { code: 2, stdout: USAGE };
}

/** Generated files on disk (they start with the marker) that the current model no longer produces. */
function staleFiles(repoRoot: string, expected: Map<string, string>): string[] {
  return listDocFiles(repoRoot).filter(
    (path) => path.endsWith('.md') && !expected.has(path) && isGenerated(readText(repoRoot, path)),
  );
}

function gen(repoRoot: string): CliResult {
  const model = scanDocs(repoRoot);
  const files = generatedFiles(model);
  const lines: string[] = [];
  let unchanged = 0;
  let blocked = 0;
  for (const path of staleFiles(repoRoot, files)) {
    rmSync(onDisk(repoRoot, path));
    lines.push(`removed ${path}\n`);
  }
  for (const [path, content] of files) {
    const target = onDisk(repoRoot, path);
    if (existsSync(target)) {
      if (readFileSync(target, 'utf8') === content) {
        unchanged += 1;
        continue;
      }
      // Never overwrite a hand-written file that happens to sit where an index goes.
      if (!isGenerated(readText(repoRoot, path))) {
        blocked += 1;
        lines.push(
          formatIssue({
            file: path,
            rule: 'generated-conflict',
            message: 'a hand-written file is where docs-tools writes its index; move its content and delete it',
          }),
        );
        continue;
      }
    }
    mkdirSync(dirname(target), { recursive: true });
    writeFileSync(target, content);
    lines.push(`wrote ${path}\n`);
  }
  const issues = model.issues.length === 0 ? '' : `; ${model.issues.length} issue(s) found, run \`pnpm docs:check\``;
  lines.push(`docs-tools gen: ${files.size - unchanged - blocked} file(s) written, ${unchanged} up to date${issues}\n`);
  return { code: blocked === 0 ? 0 : 1, stdout: lines.join('') };
}

function check(repoRoot: string): CliResult {
  const model = scanDocs(repoRoot);
  const files = generatedFiles(model);
  const issues = [...model.issues, ...manifestIssues(repoRoot, model), ...checkLinks(repoRoot, model)];
  for (const [path, content] of files) {
    const target = onDisk(repoRoot, path);
    // Compare bytes: a CRLF or BOM copy of the right text is still drift.
    if (!existsSync(target)) {
      issues.push({ file: path, rule: 'generated-drift', message: 'missing; run `pnpm docs:gen`' });
    } else if (!readFileSync(target).equals(Buffer.from(content, 'utf8'))) {
      issues.push({
        file: path,
        rule: 'generated-drift',
        message: 'differs from what `pnpm docs:gen` writes; run it and commit the result',
      });
    }
  }
  for (const path of staleFiles(repoRoot, files)) {
    issues.push({
      file: path,
      rule: 'generated-stale',
      message: 'carries the docs-tools marker but is no longer generated; run `pnpm docs:gen` to remove it',
    });
  }
  if (issues.length > 0) return { code: 1, stdout: sortIssues(issues).map(formatIssue).join('') };
  const summary =
    `docs-tools check: ok, ${model.topics.length} topic and lab pages, ${model.features.length} features, ` +
    `${model.pages.length} other pages, ${files.size} generated files up to date\n`;
  return { code: 0, stdout: summary };
}

function manifestIssues(repoRoot: string, model: DocsModel): Issue[] {
  const invalid = (message: string): Issue[] => [{ file: MANIFEST_PATH, rule: 'manifest-invalid', message }];
  if (!existsSync(onDisk(repoRoot, MANIFEST_PATH))) {
    return [
      {
        file: MANIFEST_PATH,
        rule: 'manifest-missing',
        message: 'the file does not exist; it must hold the lists "topics:" and "labs:" of page slugs',
      },
    ];
  }
  let data: unknown;
  try {
    data = parse(readText(repoRoot, MANIFEST_PATH), { logLevel: 'error' });
  } catch (error) {
    return invalid(error instanceof Error ? (error.message.split('\n', 1)[0] ?? error.message) : String(error));
  }
  if (typeof data !== 'object' || data === null || Array.isArray(data)) {
    return invalid('must be a mapping with the keys "topics" and "labs"');
  }
  const fields = data as Record<string, unknown>;
  // The manifest holds identity only; a status or any other key belongs in the page's own front matter.
  const extra = Object.keys(fields).filter((key) => !MANIFEST_LISTS.includes(key));
  if (extra.length > 0) return invalid(`only "topics" and "labs" are allowed, found ${extra.join(', ')}`);
  const slugs: string[] = [];
  for (const key of MANIFEST_LISTS) {
    const list = fields[key];
    if (!Array.isArray(list) || !list.every((slug) => typeof slug === 'string' && slug !== '')) {
      return invalid(`"${key}" must be a list of slugs, got ${JSON.stringify(list)}`);
    }
    slugs.push(...(list as string[]));
  }
  return checkManifest(model, slugs);
}

// Entry point when run as a script (tsx tools/docs-tools/src/cli.ts ...), not when imported by the tests.
const self = fileURLToPath(import.meta.url);
const entry = process.argv[1];
if (entry !== undefined && existsSync(entry) && realpathSync(entry) === realpathSync(self)) {
  const result = runCli(process.argv.slice(2), resolve(dirname(self), '../../..'));
  process.stdout.write(result.stdout);
  process.exitCode = result.code;
}
