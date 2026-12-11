// Helpers for the docs-tools tests: throwaway repositories on disk and valid page sources.
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { stringify } from 'yaml';
import type { TopicMeta } from './types';

const created: string[] = [];

/** Creates a temporary directory holding the given files (POSIX paths relative to it) and returns its path. */
export function makeRepo(files: Record<string, string>): string {
  const root = mkdtempSync(join(tmpdir(), 'docs-tools-'));
  created.push(root);
  for (const [path, content] of Object.entries(files)) {
    const target = join(root, ...path.split('/'));
    mkdirSync(dirname(target), { recursive: true });
    writeFileSync(target, content);
  }
  return root;
}

/** Deletes every directory made by makeRepo; call it from afterAll in each test file. */
export function removeRepos(): void {
  for (const root of created.splice(0)) rmSync(root, { recursive: true, force: true });
}

const TOPIC_DEFAULTS: TopicMeta = {
  title: 'T',
  type: 'topic',
  group: 'messaging',
  also_in: [],
  tier: 'deep',
  level: 'core',
  stage: 1,
  build_status: 'planned',
  learn_status: 'not-started',
  last_reviewed: null,
  source_item: 'test',
};

/** Source of a valid knowledge page; overrides replace front matter fields. */
export function topicFile(overrides: Partial<TopicMeta> = {}): string {
  return `---\n${stringify({ ...TOPIC_DEFAULTS, ...overrides })}---\n\n## Câu hỏi tự kiểm\n\nChưa viết.\n`;
}

/** Source of a plain page titled "P" with the given body. */
export function page(body: string): string {
  return `---\ntitle: P\n---\n\n${body}\n`;
}
