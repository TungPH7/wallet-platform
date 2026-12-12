import {
  BUILD_STATUSES,
  DECISION_STATUSES,
  GROUPS,
  LEARN_STATUSES,
  LEVELS,
  STAGES,
  SUPERSEDED_STATUS,
  TIERS,
  TOPIC_TYPES,
  type FeatureMeta,
  type Issue,
  type TopicMeta,
} from './types';

type Fields = Record<string, unknown>;
/** Returns what is wrong with a field value, or undefined when the value is fine. */
type Check = (value: unknown) => string | undefined;

const SELF_CHECK_HEADING = 'Câu hỏi tự kiểm'.normalize('NFC');
const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/;
const FENCE = /^ {0,3}(`{3,}|~{3,})/;
const H2 = /^ {0,3}##[ \t]+(.*?)[ \t]*$/;

const show = (value: unknown): string => JSON.stringify(value);

const isStringList = (value: unknown): value is string[] =>
  Array.isArray(value) && value.every((item) => typeof item === 'string' && item !== '');

// Date.parse rolls 2026-02-30 over to 2026-03-02 and rejects month 13, so compare the round trip.
function isCalendarDate(value: string): boolean {
  const time = Date.parse(`${value}T00:00:00Z`);
  return ISO_DATE.test(value) && !Number.isNaN(time) && new Date(time).toISOString().startsWith(value);
}

const nonEmptyString: Check = (v) =>
  typeof v === 'string' && v.trim() !== '' ? undefined : `must be a non-empty string, got ${show(v)}`;

const oneOf =
  (allowed: readonly unknown[]): Check =>
  (v) =>
    allowed.includes(v) ? undefined : `must be one of ${allowed.join(', ')}, got ${show(v)}`;

const stringList: Check = (v) => (isStringList(v) ? undefined : `must be a list of non-empty strings, got ${show(v)}`);

const listOneOf =
  (allowed: readonly unknown[]): Check =>
  (v) =>
    Array.isArray(v) && v.every((item) => allowed.includes(item))
      ? undefined
      : `must be a list whose entries are each one of ${allowed.join(', ')}, got ${show(v)}`;

const dateOrNull: Check = (v) =>
  v === null || (typeof v === 'string' && isCalendarDate(v))
    ? undefined
    : `must be null or a calendar date written YYYY-MM-DD, got ${show(v)}`;

const TOPIC_CHECKS: Record<keyof TopicMeta, Check> = {
  title: nonEmptyString,
  type: oneOf(TOPIC_TYPES),
  group: oneOf(GROUPS),
  also_in: listOneOf(GROUPS),
  tier: oneOf(TIERS),
  level: oneOf(LEVELS),
  stage: oneOf(STAGES),
  build_status: oneOf(BUILD_STATUSES),
  learn_status: oneOf(LEARN_STATUSES),
  last_reviewed: dateOrNull,
  source_item: nonEmptyString,
};

const FEATURE_CHECKS: Record<keyof FeatureMeta, Check> = {
  id: nonEmptyString,
  title: nonEmptyString,
  status: oneOf(BUILD_STATUSES),
  stage: oneOf(STAGES),
  services: stringList,
  topics: stringList,
};

const PAGE_CHECKS: Record<string, Check> = { title: nonEmptyString };

const decisionStatus: Check = (v) =>
  (DECISION_STATUSES as readonly unknown[]).includes(v) || (typeof v === 'string' && SUPERSEDED_STATUS.test(v))
    ? undefined
    : `must be one of ${DECISION_STATUSES.join(', ')} or "superseded by NNNN", got ${show(v)}`;

const DECISION_CHECKS: Record<string, Check> = { title: nonEmptyString, status: decisionStatus };

const asFields = (data: unknown): Fields =>
  typeof data === 'object' && data !== null && !Array.isArray(data) ? (data as Fields) : {};

/** One issue per field that is missing or fails its check; the rule is the field name. */
function checkFields(fields: Fields, checks: Record<string, Check>, file: string): Issue[] {
  const issues: Issue[] = [];
  for (const [field, check] of Object.entries(checks)) {
    const problem = Object.hasOwn(fields, field) ? check(fields[field]) : 'required field is missing';
    if (problem !== undefined) issues.push({ file, rule: field, message: problem });
  }
  return issues;
}

/** A title typed with decomposed (NFD) accents sorts and searches differently from the same text in NFC. */
function checkTitleNfc(fields: Fields, file: string): Issue[] {
  const title = fields.title;
  if (typeof title !== 'string' || title === title.normalize('NFC')) return [];
  return [{ file, rule: 'unicode-nfc', message: `title is not NFC-normalized: ${show(title)}` }];
}

/** Text of the first H2 in a markdown body, skipping lines inside fenced code blocks. */
function firstH2(body: string): string | undefined {
  let fence: string | undefined;
  for (const line of body.split(/\r?\n/)) {
    const marker = FENCE.exec(line)?.[1]?.[0];
    if (marker !== undefined) {
      if (fence === undefined) fence = marker;
      else if (fence === marker) fence = undefined;
      continue;
    }
    if (fence !== undefined) continue;
    const heading = H2.exec(line)?.[1];
    if (heading !== undefined) return heading;
  }
  return undefined;
}

function checkSelfCheckFirst(body: string, file: string): Issue[] {
  const first = firstH2(body);
  if (first?.normalize('NFC') === SELF_CHECK_HEADING) return [];
  const found = first === undefined ? 'there is no H2' : `the first H2 is "## ${first}"`;
  return [{ file, rule: 'self-check-first', message: `the first H2 must be "## ${SELF_CHECK_HEADING}", but ${found}` }];
}

export function validateTopicMeta(data: unknown, body: string, file: string): Issue[] {
  const fields = asFields(data);
  return [
    ...checkFields(fields, TOPIC_CHECKS, file),
    ...checkTitleNfc(fields, file),
    ...checkSelfCheckFirst(body, file),
  ];
}

export function validateFeatureMeta(data: unknown, file: string, knownTopicSlugs: ReadonlySet<string>): Issue[] {
  const fields = asFields(data);
  const topics = isStringList(fields.topics) ? fields.topics : [];
  return [
    ...checkFields(fields, FEATURE_CHECKS, file),
    ...checkTitleNfc(fields, file),
    ...topics
      .filter((slug) => !knownTopicSlugs.has(slug))
      .map((slug) => ({ file, rule: 'unknown-topic', message: `no topic page has the slug "${slug}"` })),
  ];
}

export function validatePageMeta(data: unknown, file: string): Issue[] {
  const fields = asFields(data);
  return [...checkFields(fields, PAGE_CHECKS, file), ...checkTitleNfc(fields, file)];
}

/** A decision record under docs/architecture/09-decisions/: a page whose status the decisions index shows. */
export function validateDecisionMeta(data: unknown, file: string): Issue[] {
  const fields = asFields(data);
  return [...checkFields(fields, DECISION_CHECKS, file), ...checkTitleNfc(fields, file)];
}
