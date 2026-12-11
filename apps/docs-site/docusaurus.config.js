// Documentation site built from the repo's docs/ folder. Decision and trial results:
// docs/architecture/09-decisions/0014-docs-site-tool.md. Options: https://docusaurus.io/docs/api/docusaurus-config
const path = require('node:path');

const DOCS = path.resolve(__dirname, '../../docs');
const REPO = path.resolve(__dirname, '../..');
// Files outside docs/ have no page on the site; links to them open the file on GitHub.
const REPO_BLOB = 'https://github.com/TungPH7/wallet-platform/blob/main/';
const NOTICE =
  'Môi trường thử nghiệm để học: không có tiền thật, không có dữ liệu cá nhân thật, không phải dịch vụ tài chính được cấp phép.';

/** @type {import('@docusaurus/types').Config} */
module.exports = {
  title: 'wallet-platform: tài liệu (môi trường thử nghiệm)',
  tagline: NOTICE,
  // Required by Docusaurus. The site is not published yet (stage 4); this host does not resolve.
  url: 'https://wallet-platform.invalid',
  baseUrl: '/',
  // Fail the build, not just warn, on a broken link or anchor and on two pages with one URL.
  onBrokenLinks: 'throw',
  onBrokenAnchors: 'throw',
  onDuplicateRoutes: 'throw',
  i18n: { defaultLocale: 'vi', locales: ['vi'] },
  markdown: {
    // .md files are CommonMark, not MDX: pages use <https://...> autolinks and <!-- --> comments,
    // which MDX rejects. https://docusaurus.io/docs/markdown-features#mdx-vs-commonmark
    format: 'detect',
    mermaid: true,
    hooks: {
      // A relative link to a file elsewhere in the repo (changes/, CLAUDE.md) points at GitHub.
      // Any other unresolved link fails the build. docs:check already verifies that every relative
      // link points at an existing file.
      onBrokenMarkdownLinks: ({ sourceFilePath, url }) => {
        const [target, hash] = url.split('#');
        const file = path.resolve(path.dirname(path.resolve(__dirname, sourceFilePath)), target);
        const rel = path.relative(REPO, file).split(path.sep).join('/');
        if (!rel.startsWith('..') && !rel.startsWith('docs/')) {
          return REPO_BLOB + rel + (hash ? `#${hash}` : '');
        }
        throw new Error(`Broken link ${url} in ${sourceFilePath}`);
      },
    },
    parseFrontMatter: async (params) => {
      const result = await params.defaultParseFrontMatter(params);
      const { frontMatter } = result;
      // Generated index pages (README.md, STATUS.md) have no front matter: use their # heading.
      if (frontMatter.title === undefined) {
        const h1 = /^# (.+)$/m.exec(params.fileContent);
        if (h1) frontMatter.title = h1[1].trim();
      }
      // A page named like its folder (topics/x/x.md) would get the folder's URL, which the
      // folder's README.md already has. Keep its file name in the URL.
      const name = path.basename(params.filePath, '.md');
      if (frontMatter.slug === undefined && name === path.basename(path.dirname(params.filePath))) {
        frontMatter.slug = name;
      }
      return result;
    },
  },
  presets: [
    [
      'classic',
      {
        docs: {
          path: DOCS,
          routeBasePath: '/',
          // Keep 01-, 09-, 0001- in URLs so links between pages keep working.
          numberPrefixParser: false,
          // Only README.md is a folder's index page (Docusaurus also counts index.md and <folder>.md).
          sidebarItemsGenerator: ({ defaultSidebarItemsGenerator, ...args }) =>
            defaultSidebarItemsGenerator({
              ...args,
              isCategoryIndex: ({ fileName }) => fileName.toLowerCase() === 'readme',
            }),
        },
        blog: false,
        pages: false,
        // No deploy URL yet, so no sitemap.
        sitemap: false,
      },
    ],
  ],
  themes: [
    '@docusaurus/theme-mermaid',
    [
      // Search index built at build time and searched in the browser; no external service.
      '@easyops-cn/docusaurus-search-local',
      {
        docsDir: DOCS,
        docsRouteBasePath: '/',
        indexBlog: false,
        indexPages: false,
        hashed: true,
        language: ['vi', 'en'],
      },
    ],
  ],
  themeConfig: {
    announcementBar: { id: 'test-environment', content: NOTICE, isCloseable: false },
    navbar: { title: 'wallet-platform (môi trường thử nghiệm)' },
    footer: { copyright: NOTICE },
  },
};
