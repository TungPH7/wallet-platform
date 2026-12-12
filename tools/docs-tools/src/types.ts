export const GROUPS = [
  'architecture',
  'distributed-systems',
  'backend-java',
  'backend-polyglot',
  'data',
  'messaging',
  'identity-security',
  'frontend',
  'platform',
  'cicd',
  'observability',
  'aws-iac',
  'testing',
  'fintech',
  'process',
] as const;
export type GroupId = (typeof GROUPS)[number];

// The value lists below are the single source for both the types and the runtime checks in validate.ts.
export const TOPIC_TYPES = ['topic', 'lab'] as const;
export const TIERS = ['deep', 'thin', 'lab', 'explain'] as const;
export const LEVELS = ['core', 'reference'] as const;
export const STAGES = [0, 1, 2, 3, 4, 5, 6, 7] as const;
export const BUILD_STATUSES = ['planned', 'in-progress', 'done'] as const;
export const LEARN_STATUSES = ['not-started', 'learning', 'can-explain'] as const;
// MADR 4.0.0 statuses of a decision record; a superseded record names its successor: `superseded by NNNN`.
export const DECISION_STATUSES = ['proposed', 'accepted', 'rejected', 'deprecated'] as const;
export const SUPERSEDED_STATUS = /^superseded by \d{4}$/;

export type Tier = (typeof TIERS)[number];
export type BuildStatus = (typeof BUILD_STATUSES)[number];
export type LearnStatus = (typeof LEARN_STATUSES)[number];

export interface TopicMeta {
  title: string;
  type: (typeof TOPIC_TYPES)[number];
  group: GroupId;
  also_in: GroupId[];
  tier: Tier;
  level: (typeof LEVELS)[number];
  stage: (typeof STAGES)[number];
  build_status: BuildStatus;
  learn_status: LearnStatus;
  last_reviewed: string | null; // YYYY-MM-DD
  source_item: string;
}

export interface FeatureMeta {
  id: string;
  title: string;
  status: BuildStatus;
  stage: number;
  services: string[];
  topics: string[]; // topic slugs
}

export interface Issue {
  file: string;
  rule: string;
  message: string;
}
