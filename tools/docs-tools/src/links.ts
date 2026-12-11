// Checks the relative links in every hand-written page under docs/: the target must exist and stay inside the repo.
import { readdirSync } from 'node:fs';
import { isAbsolute, join, relative, resolve, sep } from 'node:path';
import { byCodePoint, readText, sortIssues, type DocsModel } from './scan';
import type { Issue } from './types';

const FENCE_OPEN = /^ {0,3}(`{3,}|~{3,})/;
const CODE_SPAN = /(?<!`)(`+)(?!`)[\s\S]*?(?<!`)\1(?!`)/g;
// [text](destination) and ![alt](destination); the destination may be wrapped in <>.
const INLINE_LINK = /!?\[[^\]]*\]\(\s*(<[^>]*>|[^\s)]+)/g;
// [label]: destination
const REFERENCE_DEFINITION = /^ {0,3}\[[^\]]+\]:\s*(<[^>]*>|\S+)/;
const SKIPPED_SCHEMES = /^(?:https?|mailto):/i;

/** Link destinations found outside fenced code blocks and inline code, with their 1-based line numbers. */
function extractLinks(markdown: string): { line: number; target: string }[] {
  const found: { line: number; target: string }[] = [];
  let fence: string | undefined;
  markdown.split('\n').forEach((raw, index) => {
    const marker = FENCE_OPEN.exec(raw)?.[1];
    if (fence !== undefined) {
      // A fence closes with the same character, at least as long, and nothing else on the line.
      const close = marker !== undefined && marker[0] === fence[0] && marker.length >= fence.length;
      if (close && raw.trim() === marker) fence = undefined;
      return;
    }
    if (marker !== undefined) {
      fence = marker;
      return;
    }
    const line = raw.replace(CODE_SPAN, (span) => ' '.repeat(span.length));
    const targets = [...line.matchAll(INLINE_LINK)].map((m) => m[1] ?? '');
    const definition = REFERENCE_DEFINITION.exec(line)?.[1];
    if (definition !== undefined) targets.push(definition);
    for (const target of targets) found.push({ line: index + 1, target: target.replace(/^<(.*)>$/, '$1') });
  });
  return found;
}

export function checkLinks(repoRoot: string, model: DocsModel): Issue[] {
  const listings = new Map<string, string[]>();
  const issues: Issue[] = [];
  const files = [...model.topics, ...model.pages].map((doc) => doc.path).sort(byCodePoint);
  for (const file of files) {
    const folder = file.split('/').slice(0, -1);
    for (const { line, target } of extractLinks(readText(repoRoot, file))) {
      if (SKIPPED_SCHEMES.test(target)) continue;
      const withoutAnchor = target.split('#', 1)[0] ?? '';
      if (withoutAnchor === '') continue;
      const problem = (rule: string, why: string): void => {
        issues.push({ file, rule, message: `line ${line}: link "${target}" ${why}` });
      };
      let decoded: string;
      try {
        decoded = decodeURIComponent(withoutAnchor);
      } catch {
        problem('broken-link', 'cannot be percent-decoded');
        continue;
      }
      // Decide by the resolved path: an absolute path or enough ".." anywhere in the link leaves the root.
      const inRepo = relative(repoRoot, resolve(repoRoot, ...folder, decoded));
      if (inRepo === '..' || inRepo.startsWith(`..${sep}`) || isAbsolute(inRepo)) {
        problem('link-outside-repo', 'points outside the repository');
      } else if (!existsWithExactCase(repoRoot, inRepo.split(sep), listings)) {
        problem('broken-link', `points to ${inRepo.split(sep).join('/')}, which does not exist`);
      }
    }
  }
  return sortIssues(issues);
}

/**
 * Walks the path one folder at a time and compares names exactly, so a link that differs only in letter case
 * fails on Windows too, as it would on Linux.
 */
function existsWithExactCase(repoRoot: string, segments: string[], listings: Map<string, string[]>): boolean {
  let dir = repoRoot;
  for (const segment of segments.filter((s) => s !== '')) {
    let names = listings.get(dir);
    if (names === undefined) {
      try {
        names = readdirSync(dir);
      } catch {
        names = []; // not a folder
      }
      listings.set(dir, names);
    }
    if (!names.includes(segment)) return false;
    dir = join(dir, segment);
  }
  return true;
}
