import { describe, expect, it } from 'vitest';
import { validateDecisionMeta, validateFeatureMeta, validatePageMeta, validateTopicMeta } from './validate';

const ok = {
  title: 'Kafka',
  type: 'topic',
  group: 'messaging',
  also_in: ['distributed-systems'],
  tier: 'deep',
  level: 'core',
  stage: 1,
  build_status: 'planned',
  learn_status: 'not-started',
  last_reviewed: null,
  source_item: 'message queue: rabbitmq, kafka',
};
const body = '## Câu hỏi tự kiểm\n\nChưa viết.\n';
const rules = (issues: { rule: string }[]) => issues.map((i) => i.rule);

describe('validateTopicMeta', () => {
  it('accepts a complete topic', () => expect(validateTopicMeta(ok, body, 'k.md')).toEqual([]));
  it('rejects an unknown group', () =>
    expect(rules(validateTopicMeta({ ...ok, group: 'misc' }, body, 'k.md'))).toEqual(['group']));
  it('rejects a stage outside 0..7', () =>
    expect(rules(validateTopicMeta({ ...ok, stage: 8 }, body, 'k.md'))).toEqual(['stage']));
  it('rejects a malformed review date', () =>
    expect(rules(validateTopicMeta({ ...ok, last_reviewed: '11/12/2026' }, body, 'k.md'))).toEqual(['last_reviewed']));
  it('rejects a title that is not NFC-normalized', () =>
    expect(rules(validateTopicMeta({ ...ok, title: 'Ví điện tử'.normalize('NFD') }, body, 'k.md'))).toEqual([
      'unicode-nfc',
    ]));
  it('requires the self-check heading to be the first H2', () =>
    expect(rules(validateTopicMeta(ok, '## Giải thích\n\n## Câu hỏi tự kiểm\n', 'k.md'))).toEqual([
      'self-check-first',
    ]));
  it('reports every missing field with the file name', () => {
    const issues = validateTopicMeta({ title: 'Kafka' }, body, 'docs/topics/messaging/kafka.md');
    expect(issues.every((i) => i.file === 'docs/topics/messaging/kafka.md')).toBe(true);
    expect(rules(issues)).toContain('tier');
  });
});

describe('validateFeatureMeta', () => {
  const feature = {
    id: 'internal-transfer',
    title: 'Chuyển tiền nội bộ',
    status: 'planned',
    stage: 1,
    services: ['wallet-ledger'],
    topics: ['kafka'],
  };
  it('accepts a feature whose topics exist', () =>
    expect(validateFeatureMeta(feature, 'f.yaml', new Set(['kafka']))).toEqual([]));
  it('rejects a reference to an unknown topic', () =>
    expect(rules(validateFeatureMeta(feature, 'f.yaml', new Set()))).toEqual(['unknown-topic']));
});

describe('validatePageMeta', () => {
  it('requires a title', () => expect(rules(validatePageMeta({}, 'p.md'))).toEqual(['title']));
});

describe('validateTopicMeta edge cases', () => {
  it('accepts a real calendar date and rejects an impossible one', () => {
    expect(validateTopicMeta({ ...ok, last_reviewed: '2026-12-11' }, body, 'k.md')).toEqual([]);
    expect(rules(validateTopicMeta({ ...ok, last_reviewed: '2026-02-30' }, body, 'k.md'))).toEqual(['last_reviewed']);
    expect(rules(validateTopicMeta({ ...ok, last_reviewed: '2026-13-01' }, body, 'k.md'))).toEqual(['last_reviewed']);
  });
  it('rejects values of the wrong type or outside the allowed list', () => {
    expect(rules(validateTopicMeta({ ...ok, also_in: 'messaging' }, body, 'k.md'))).toEqual(['also_in']);
    expect(rules(validateTopicMeta({ ...ok, also_in: ['misc'] }, body, 'k.md'))).toEqual(['also_in']);
    expect(rules(validateTopicMeta({ ...ok, stage: '1' }, body, 'k.md'))).toEqual(['stage']);
    expect(rules(validateTopicMeta({ ...ok, build_status: 'finished' }, body, 'k.md'))).toEqual(['build_status']);
  });
  it('reports every field when the front matter is not a mapping', () => {
    expect(rules(validateTopicMeta(null, body, 'k.md'))).toEqual(Object.keys(ok));
  });
  it('accepts a self-check heading typed in NFD', () =>
    expect(validateTopicMeta(ok, `## ${'Câu hỏi tự kiểm'.normalize('NFD')}\n`, 'k.md')).toEqual([]));
  it('reports a body without any H2', () =>
    expect(rules(validateTopicMeta(ok, '# Kafka\n\n### Detail\n', 'k.md'))).toEqual(['self-check-first']));
  it('does not mistake a line inside a code fence for an H2', () =>
    expect(validateTopicMeta(ok, '```md\n## Giải thích\n```\n\n## Câu hỏi tự kiểm\n', 'k.md')).toEqual([]));
});

describe('validateFeatureMeta edge cases', () => {
  const feature = {
    id: 'internal-transfer',
    title: 'Chuyển tiền nội bộ',
    status: 'planned',
    stage: 1,
    services: ['wallet-ledger'],
    topics: ['kafka'],
  };
  it('reports every unknown topic, once each', () =>
    expect(
      rules(validateFeatureMeta({ ...feature, topics: ['kafka', 'redis', 'rabbitmq'] }, 'f.yaml', new Set(['kafka']))),
    ).toEqual(['unknown-topic', 'unknown-topic']));
  it('rejects topics that are not a list without also reporting unknown topics', () =>
    expect(rules(validateFeatureMeta({ ...feature, topics: 'kafka' }, 'f.yaml', new Set(['kafka'])))).toEqual([
      'topics',
    ]));
  it('rejects a status outside the build statuses', () =>
    expect(rules(validateFeatureMeta({ ...feature, status: 'doing' }, 'f.yaml', new Set(['kafka'])))).toEqual([
      'status',
    ]));
  it('rejects a title that is not NFC-normalized', () =>
    expect(
      rules(validateFeatureMeta({ ...feature, title: feature.title.normalize('NFD') }, 'f.yaml', new Set(['kafka']))),
    ).toEqual(['unicode-nfc']));
});

describe('validatePageMeta edge cases', () => {
  it('accepts a page with a title', () => expect(validatePageMeta({ title: 'Kafka' }, 'p.md')).toEqual([]));
  it('rejects a title that is not NFC-normalized', () =>
    expect(rules(validatePageMeta({ title: 'Ví điện tử'.normalize('NFD') }, 'p.md'))).toEqual(['unicode-nfc']));
});

describe('validateDecisionMeta', () => {
  it('accepts every MADR status, including a supersession that names the new record', () => {
    for (const status of ['proposed', 'accepted', 'rejected', 'deprecated', 'superseded by 0025'])
      expect(validateDecisionMeta({ title: '0001. A', status }, 'd.md')).toEqual([]);
  });
  it('requires a status', () => expect(rules(validateDecisionMeta({ title: '0001. A' }, 'd.md'))).toEqual(['status']));
  it('rejects a status outside the MADR list', () => {
    for (const status of ['draft', 'Accepted', 'superseded', 'superseded by 25', 3])
      expect(rules(validateDecisionMeta({ title: '0001. A', status }, 'd.md'))).toEqual(['status']);
  });
  it('still requires a title', () =>
    expect(rules(validateDecisionMeta({ status: 'accepted' }, 'd.md'))).toEqual(['title']));
});
