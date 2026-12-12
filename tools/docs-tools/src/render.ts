// Turns a DocsModel into the generated markdown: one README.md index per listed docs folder, and docs/STATUS.md.
// Output depends only on the model: lists are sorted here, lines end in LF, and there are no dates or absolute paths.
import { posix } from 'node:path';
import { byCodePoint, DECISIONS_DIR, GENERATED_MARKER, type DocsModel, type TopicDoc } from './scan';
import { BUILD_STATUSES, GROUPS, LEARN_STATUSES } from './types';

export const STATUS_PATH = 'docs/STATUS.md';

const FOLDER_TITLES: Record<string, string> = {
  docs: 'Tài liệu',
  'docs/topics': 'Kiến thức',
  'docs/labs': 'Lab so sánh công cụ',
  'docs/features': 'Tính năng',
  'docs/architecture': 'Kiến trúc',
  'docs/architecture/09-decisions': 'Quyết định kiến trúc',
  'docs/how-to': 'Hướng dẫn thực hành',
  'docs/reference': 'Tra cứu',
  'docs/interview': 'Câu hỏi phỏng vấn',
};
const GROUP_DIRS = GROUPS.map((group) => `docs/topics/${group}`);

/** Folders that get a generated README.md index, in code point order. */
export const INDEX_DIRS: readonly string[] = [...Object.keys(FOLDER_TITLES), ...GROUP_DIRS].sort(byCodePoint);

const INDEX_NOTE =
  'Mục lục này được sinh từ phần khai báo đầu mỗi trang. Không sửa tay; chạy `pnpm docs:gen` để sinh lại.';
const DECISIONS_NOTE =
  'Cột trạng thái lấy từ trường `status` trong phần khai báo đầu mỗi trang. Trang `proposed` là đề xuất chờ chủ dự án chấp nhận hoặc bác; chỉ trang `accepted` là quyết định đã chốt.';
const STATUS_NOTE =
  'Trang này được sinh từ phần khai báo đầu mỗi trang kiến thức, lab và từng `feature.yaml`. Không sửa tay; sửa trang nguồn rồi chạy `pnpm docs:gen`.';

// HTML character references keep titles from opening links, code spans, emphasis or table cells.
const ESCAPES: Record<string, string> = {
  '\\': '&#92;',
  '|': '&#124;',
  '[': '&#91;',
  ']': '&#93;',
  '<': '&lt;',
  '>': '&gt;',
  '`': '&#96;',
  '*': '&#42;',
  _: '&#95;',
};
const text = (value: string): string => value.replace(/[\\|[\]<>`*_]/g, (c) => ESCAPES[c] ?? c);

// Link destinations: percent-encode the characters that would end or split a markdown link.
const href = (path: string): string =>
  path.replace(/[% ()<>]/g, (c) => `%${c.charCodeAt(0).toString(16).toUpperCase().padStart(2, '0')}`);

const link = (title: string, target: string): string => `[${text(title)}](${href(target)})`;
const code = (value: string): string => `\`${value}\``;

/** Blocks separated by one blank line, the marker first, LF endings and exactly one trailing newline. */
const document = (blocks: string[]): string => `${[GENERATED_MARKER, ...blocks].join('\n\n')}\n`;

const table = (header: string[], rows: string[][]): string =>
  [header, header.map(() => '---'), ...rows].map((cells) => `| ${cells.join(' | ')} |`).join('\n');

const byTarget = <T extends { target: string }>(a: T, b: T): number => byCodePoint(a.target, b.target);
const bySlug = (a: TopicDoc, b: TopicDoc): number => byCodePoint(a.slug, b.slug) || byCodePoint(a.path, b.path);

function folderTitle(dir: string, model: DocsModel): string {
  const known = FOLDER_TITLES[dir];
  if (known !== undefined) return known;
  if (GROUP_DIRS.includes(dir)) return `Nhóm kiến thức ${dir.slice('docs/topics/'.length)}`;
  const feature = model.features.find((f) => posix.dirname(f.path) === dir);
  if (feature !== undefined) return feature.meta.title;
  const readme = model.pages.find((p) => p.path === `${dir}/README.md`);
  return readme?.title ?? posix.basename(dir);
}

/** README.md for one docs folder: the pages directly inside it, topics that name it in also_in, its sub-folders. */
export function renderDirIndex(dir: string, model: DocsModel): string {
  const inDir = (path: string): boolean => posix.dirname(path) === dir;
  const group = GROUP_DIRS.includes(dir) ? dir.slice('docs/topics/'.length) : undefined;

  const own = [...model.topics, ...model.pages]
    .filter((doc) => inDir(doc.path))
    .map((doc) => ({
      target: posix.relative(dir, doc.path),
      title: 'meta' in doc ? doc.meta.title : doc.title,
      status: 'status' in doc ? doc.status : undefined,
    }))
    .sort(byTarget);
  const borrowed = model.topics
    .filter((t) => group !== undefined && !inDir(t.path) && (t.meta.also_in as string[]).includes(group))
    .map((t) => ({ target: posix.relative(dir, t.path), title: t.meta.title, group: t.meta.group }))
    .sort(byTarget);

  const everyPath = [
    ...model.topics.map((t) => t.path),
    ...model.features.map((f) => f.path),
    ...model.pages.map((p) => p.path),
    ...INDEX_DIRS.map((d) => `${d}/README.md`),
  ];
  const subFolders = [
    ...new Set(
      everyPath
        .filter((path) => path.startsWith(`${dir}/`) && path.indexOf('/', dir.length + 1) !== -1)
        .map((path) => path.slice(dir.length + 1).split('/')[0] ?? ''),
    ),
  ].sort(byCodePoint);

  const blocks = [`# ${text(folderTitle(dir, model))}`, INDEX_NOTE];
  if (dir === 'docs')
    blocks.push(`Trạng thái của từng trang kiến thức và tính năng: ${link('STATUS.md', 'STATUS.md')}.`);
  if (own.length > 0 && dir === DECISIONS_DIR)
    blocks.push(
      '## Trang',
      DECISIONS_NOTE,
      table(
        ['Trang', 'Trạng thái'],
        own.map((p) => [link(p.title, p.target), p.status === undefined ? 'không có' : code(p.status)]),
      ),
    );
  else if (own.length > 0) blocks.push('## Trang', own.map((p) => `- ${link(p.title, p.target)}`).join('\n'));
  if (borrowed.length > 0)
    blocks.push(
      '## Trang của nhóm khác',
      borrowed.map((p) => `- ${link(p.title, p.target)} (nhóm chính: ${code(p.group)})`).join('\n'),
    );
  if (subFolders.length > 0)
    blocks.push(
      '## Thư mục con',
      subFolders.map((name) => `- ${link(folderTitle(`${dir}/${name}`, model), `${name}/`)}`).join('\n'),
    );
  if (own.length === 0 && borrowed.length === 0 && subFolders.length === 0) blocks.push('Chưa có trang nào.');
  return document(blocks);
}

const fromDocs = (path: string): string => posix.relative('docs', path);

/** docs/STATUS.md: counts by status, one table per stage, the features, and the core topics due for review. */
export function renderStatus(model: DocsModel): string {
  const topics = [...model.topics].sort(bySlug);
  const labs = topics.filter((t) => t.meta.type === 'lab').length;
  const blocks = [
    '# Trạng thái tài liệu',
    STATUS_NOTE,
    '## Số trang theo trạng thái',
    `Tổng cộng ${topics.length} trang: ${topics.length - labs} trang kiến thức và ${labs} lab.`,
    table(
      ['Trạng thái xây', 'Số trang'],
      BUILD_STATUSES.map((s) => [code(s), String(topics.filter((t) => t.meta.build_status === s).length)]),
    ),
    table(
      ['Trạng thái học', 'Số trang'],
      LEARN_STATUSES.map((s) => [code(s), String(topics.filter((t) => t.meta.learn_status === s).length)]),
    ),
    '## Theo chặng',
  ];

  const stages = [...new Set(topics.map((t) => t.meta.stage))].sort((a, b) => a - b);
  if (stages.length === 0) blocks.push('Chưa có trang nào.');
  for (const stage of stages) {
    blocks.push(
      `### Chặng ${stage}`,
      table(
        ['Slug', 'Tiêu đề', 'Mức', 'Trạng thái xây', 'Trạng thái học', 'Ngày ôn'],
        topics
          .filter((t) => t.meta.stage === stage)
          .map((t) => [
            code(t.slug),
            link(t.meta.title, fromDocs(t.path)),
            code(t.meta.level),
            code(t.meta.build_status),
            code(t.meta.learn_status),
            t.meta.last_reviewed ?? 'chưa ôn',
          ]),
      ),
    );
  }

  blocks.push('## Tính năng');
  const features = [...model.features].sort((a, b) => byCodePoint(a.path, b.path));
  const list = (values: string[]): string => (values.length === 0 ? 'không có' : values.map(code).join(', '));
  blocks.push(
    features.length === 0
      ? 'Chưa có tính năng nào.'
      : table(
          ['Id', 'Tiêu đề', 'Chặng', 'Trạng thái', 'Service', 'Kiến thức liên quan'],
          features.map((f) => [
            code(f.meta.id),
            link(f.meta.title, `${fromDocs(posix.dirname(f.path))}/`),
            String(f.meta.stage),
            code(f.meta.status),
            list(f.meta.services),
            list(f.meta.topics),
          ]),
        ),
  );

  // Never reviewed (null) first, then the oldest review date; ISO dates sort correctly as strings.
  const due = topics
    .filter((t) => t.meta.level === 'core' && t.meta.build_status === 'done')
    .sort(
      (a, b) =>
        (a.meta.last_reviewed === null ? 0 : 1) - (b.meta.last_reviewed === null ? 0 : 1) ||
        byCodePoint(a.meta.last_reviewed ?? '', b.meta.last_reviewed ?? '') ||
        bySlug(a, b),
    );
  blocks.push(
    '## Cần ôn',
    'Các trang có `level: core` và `build_status: done`: trang chưa ôn lần nào đứng đầu, sau đó đến trang có ngày ôn cũ nhất.',
    due.length === 0
      ? 'Không có trang nào cần ôn.'
      : table(
          ['Slug', 'Tiêu đề', 'Ngày ôn', 'Trạng thái học'],
          due.map((t) => [
            code(t.slug),
            link(t.meta.title, fromDocs(t.path)),
            t.meta.last_reviewed ?? 'chưa ôn',
            code(t.meta.learn_status),
          ]),
        ),
  );
  return document(blocks);
}

/** Every file docs-tools owns, path to content, in code point order of the path. */
export function generatedFiles(model: DocsModel): Map<string, string> {
  const entries: [string, string][] = INDEX_DIRS.map((dir) => [`${dir}/README.md`, renderDirIndex(dir, model)]);
  entries.push([STATUS_PATH, renderStatus(model)]);
  return new Map(entries.sort(([a], [b]) => byCodePoint(a, b)));
}
