---
title: "Đơn vị 11: trang web tài liệu"
---

## Unit

- Số và tên: 11, trang web tài liệu.
- Task trong kế hoạch: `changes/stage-0/plan.md`, Task 11, Step 1 đến Step 6.
- Nhánh: `stage-0/11-docs-site`, tạo từ `main` ở commit `2baef2c`.
- Các commit, theo thứ tự:
  - `89abfbd` docs: add documentation site built from the docs folder (nội dung).
  - `424371e` docs: record PR and CI for unit 11 (bản ghi này: pull request, các commit, CI).
  - `3c6e06f` docs: state the reading rules behind the docs site tool choice (sửa theo vòng soát: luật đọc kết quả, mỗi ô một kết luận, chạy lại và chụp ảnh; trang 0014 và bản ghi này).
  - Commit kế tiếp, docs: record CI of the review fix for unit 11 (bản ghi này: CI của `3c6e06f`).

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/11>

## What changed and why

- **Chạy thử hai ứng viên, chọn Docusaurus.** Docusaurus 3.10.2 và VitePress 1.6.4 được dựng trong hai thư mục thử ngoài repo, mỗi cái trỏ vào `docs/` của repo bằng đường dẫn, và kiểm trên năm tiêu chí của kế hoạch. Docusaurus đạt cả năm; VitePress không đạt tiêu chí 3 (tìm kiếm). Theo luật của kế hoạch, chọn Docusaurus. Kết quả này dựa trên ba luật đọc kết quả do phiên điều phối đặt sau khi thấy kết quả (mục [Luật đọc kết quả](#luật-đọc-kết-quả)). Theo cách đọc chặt của tiêu chí 3, cả hai công cụ đều không đạt, và kế hoạch coi trường hợp đó là dừng và báo. Kết quả mười ô, cấu hình cần cho mỗi ứng viên và nguồn ở trang quyết định [0014](../../../docs/architecture/09-decisions/0014-docs-site-tool.md); lệnh và kết quả thật ở mục Evidence dưới đây. Các thư mục thử đã xoá sau khi xong.
- **`apps/docs-site/`, trang web tài liệu.** Hai file: `package.json` (riêng tư, tên `docs-site`, script `build`, `dev`, `preview`, phụ thuộc ghim đúng phiên bản bằng `pnpm add -D -E`) và `docusaurus.config.js`. Cấu hình đọc `../../docs`, ngôn ngữ `vi`, đọc `.md` theo CommonMark, thanh bên tự sinh, Mermaid bằng plugin chính thức, tìm kiếm tại chỗ bằng `@easyops-cn/docusaurus-search-local`, không có blog, trang riêng hay sitemap. Tiêu đề trang, thanh điều hướng, một dải thông báo không đóng được và chân trang đều ghi: "Môi trường thử nghiệm để học: không có tiền thật, không có dữ liệu cá nhân thật, không phải dịch vụ tài chính được cấp phép." (thiết kế mục 2.3 điều 4). Liên kết hỏng, neo hỏng và hai trang trùng đường dẫn đều làm build thất bại.
- **Nx.** Target `build` khai trong trường `nx` của `package.json`: `cache: true` (target `nx:run-script` của repo này không được cache nếu không khai), đầu vào `default`, `^default` (gồm `sharedGlobals` của `nx.json`) và `{workspaceRoot}/docs/**/*`, đầu ra `{projectRoot}/build`.
- **`scripts/check.sh`.** Thêm bước `== docs site: build` sau bước `c4`. Có `NX_BASE` (CI đặt biến này bằng `nrwl/nx-set-shas`) thì bước dùng `nx affected -t build --exclude='*,!docs-site'`, giống bước `nx` đã có: thay đổi không chạm `docs/`, `apps/docs-site/` hay file cấu hình chung thì không build lại, tiết kiệm khoảng 50 giây trên CI. Không có `NX_BASE` thì `nx build docs-site`; cache của Nx làm lần chạy lại khi không có gì đổi mất khoảng 2 giây. Đúng hay sai của cách này dựa trên đầu vào đã khai, nên đầu vào được kiểm bằng bốn lần thử (mục [Nx](#nx-cache-và-affected)). Script đặt `NO_UPDATE_NOTIFIER=1` để Docusaurus không hỏi npm bản mới.
- **`.gitignore`**: `apps/docs-site/build/` và `apps/docs-site/.docusaurus/`. `node_modules/` đã bị bỏ qua từ trước.
- **`pnpm-workspace.yaml`**: `allowBuilds` thêm `core-js: false`. pnpm 11 dừng cài khi một gói có script cài đặt chưa được quyết (`ERR_PNPM_IGNORED_BUILDS`); script `postinstall` của `core-js` chỉ in lời kêu gọi tài trợ.
- **`pnpm-lock.yaml`**: thêm các gói của Docusaurus. Không gói nào đã khoá trước đó bị gỡ; vite và vitest chỉ đổi hậu tố peer vì có thêm `terser`.

Lựa chọn của người viết trong đơn vị này, chủ dự án cần xác nhận hoặc sửa:

1. **Đọc `.md` theo CommonMark (`markdown.format: 'detect'`)**, chế độ mà Docusaurus còn ghi là thử nghiệm. Chế độ mặc định (MDX) hỏng ở 14 trang; muốn dùng MDX thì phải sửa các trang đó, trái tiêu chí 1.
2. **Liên kết từ `docs/` ra file khác trong repo** (`changes/`, `CLAUDE.md`) trỏ tới file đó trên GitHub, nhánh `main`. Trang web chưa đăng ở đâu, nên địa chỉ này chỉ đúng khi file đã có trên `main`.
3. **Plugin tìm kiếm cộng đồng** thay cho DocSearch, vì DocSearch là dịch vụ ngoài và cần trang đăng công khai.
4. **`@mermaid-js/layout-elk` 1.0.2** cài theo Mermaid 12 mà pnpm chọn, dù `@docusaurus/theme-mermaid` khai `^0.1.9`; `pnpm peers check` báo không khớp. Ghi ở trang 0014, mục Consequences.
5. **Bước `docs site` theo logic affected khi có `NX_BASE`**, như lý do ở trên.
6. **Chấp nhận ba luật đọc kết quả** ở mục [Luật đọc kết quả](#luật-đọc-kết-quả), nhất là luật 2 của tiêu chí 3. Lựa chọn Docusaurus dựa trên luật đó. Nếu không chấp nhận, kế hoạch đòi dừng và báo, và trang 0014 phải mở lại.

## Evidence

Ngày chạy: 2026-12-12. Máy cục bộ: Windows 10, Git Bash. Node 24.17.0, pnpm 11.8.0, Nx 24.1.1, mọi lệnh qua `mise exec --`. Đường dẫn tuyệt đối trên máy được thay bằng `<repo>` và `<trial>`.

### Phiên bản, đọc trước khi chạy thử

```text
$ mise exec -- pnpm view @docusaurus/core dist-tags time.3.10.2
latest: '3.10.2'  canary: '4.0.0-canary-...'   time.3.10.2: 2026-07-10
$ mise exec -- pnpm view vitepress dist-tags
latest: '1.6.4'  next: '2.0.0-alpha.21'
$ mise exec -- pnpm view @easyops-cn/docusaurus-search-local version time.0.55.3
0.55.3   2026-07-29
$ mise exec -- pnpm view vitepress-plugin-mermaid version peerDependencies
2.0.17   { mermaid: '10 || 11', vitepress: '^1.0.0 || ^1.0.0-alpha' }
```

### Trang chứa cụm từ, lấy trước khi tìm

```text
$ LC_ALL=C.UTF-8 grep -rli --include=*.md "sổ cái" docs | sort
docs/STATUS.md
docs/architecture/01-introduction-and-goals.md
docs/architecture/09-decisions/0002-domain-white-label-wallet.md
docs/architecture/09-decisions/0003-deep-java-core-thin-satellites.md
docs/architecture/09-decisions/0005-one-money-flow-first.md
docs/architecture/09-decisions/0010-load-and-contract-testing-tools.md
docs/architecture/09-decisions/0016-tenant-by-subdomain-independent-identities.md
docs/architecture/09-decisions/0017-java-25-spring-boot-4-maven.md
docs/architecture/12-glossary.md
docs/architecture/c4-views.md
docs/architecture/context-map.md
docs/features/README.md
docs/features/internal-transfer/README.md
docs/features/prd.md
docs/features/wallet-ledger/README.md
$ LC_ALL=C.UTF-8 grep -rli --include=*.md "đối soát" docs | sort
docs/STATUS.md
docs/architecture/12-glossary.md
docs/architecture/c4-views.md
docs/architecture/context-map.md
docs/features/README.md
docs/features/prd.md
docs/features/reconciliation/README.md
```

Trong `c4-views.md` hai cụm từ chỉ nằm trong mã nguồn Mermaid (nhãn của nút), không nằm trong chữ của trang.

### Luật đọc kết quả

Lần chạy thử đầu không đặt trước ngưỡng đạt cho tiêu chí 3 và 4. Vòng soát đầu chỉ ra điều đó. Phiên điều phối đặt ba luật dưới đây ngày 2026-12-12, sau khi đã thấy kết quả. Mỗi luật áp như nhau cho cả hai công cụ, và con số theo cách đọc chặt luôn ghi cạnh kết luận.

1. **Cấu hình (tiêu chí 1, 4, 5).** Cấu hình là đặt một tuỳ chọn mà tài liệu của công cụ mô tả, kể cả tuỳ chọn nhận một hàm do repo viết, miễn hàm đó nằm trong file cấu hình và được liệt kê.
   - Docusaurus: `parseFrontMatter`, `markdown.hooks.onBrokenMarkdownLinks`, `sidebarItemsGenerator`.
   - VitePress: `markdown.config`, `vite.plugins`, `rewrites`, `themeConfig.sidebar`, `search.options._render`.
   - Không phải cấu hình: sửa trang trong `docs/`, hoặc thay hay chép component nội bộ của công cụ.
2. **Tập trang mong đợi của tiêu chí 3** là các trang mà chữ hiện trên trang có cụm từ.
   - Trang chỉ có cụm từ trong mã nguồn khối Mermaid bị loại cho cả hai công cụ: sơ đồ vẽ trong trình duyệt, nên chỉ mục dựng lúc build không thấy nhãn sơ đồ.
   - Chỉ `c4-views.md` bị loại. `sổ cái` còn 14 trang, `đối soát` còn 6.
3. **Tiêu chí 4 xét trên trang thật của `docs/`.** Trang thử tự tạo chỉ cho quan sát, ghi theo cùng một cách cho cả hai công cụ.

Tiêu chí 3 xét trên hai kiểu màn hình khác nhau:

- Docusaurus: trang kết quả đầy đủ `/search`, tối đa 100 kết quả.
- VitePress: ô tìm kiếm, tối đa 16 kết quả. VitePress không có trang kết quả.
- Ô tìm nhanh trên thanh điều hướng của Docusaurus hiện mặc định 8 kết quả (`searchResultLimits`, README của plugin). Nếu chỉ xét ô đó, Docusaurus cũng bị giới hạn và cũng không đạt.

Có trang kết quả đầy đủ hay không là khác biệt thật giữa hai công cụ, nên cách xét được giữ, và được ghi ra ở đây.

### Mười ô

| # | Tiêu chí | Docusaurus 3.10.2 | VitePress 1.6.4 |
| --- | --- | --- | --- |
| 1 | Build từ `docs/`, không sửa file nào | Đạt (với cấu hình) | Đạt (với cấu hình) |
| 2 | `c4-views.md` hiện hai sơ đồ | Đạt | Đạt |
| 3 | Tìm `sổ cái`, `đối soát` | Đạt theo luật 2: 14 trong 14, 6 trong 6 (đọc chặt: 14 trong 15, 6 trong 7, không đạt) | Không đạt: 11 trong 14, 6 trong 6 (đọc chặt: 11 trong 15, 6 trong 7, không đạt) |
| 4 | Trường riêng; `<`, `{` | Đạt trên trang thật | Đạt trên trang thật, với cấu hình (luật markdown-it qua `markdown.config`); ở mặc định trang 0009 hiện trắng mà build thoát 0 |
| 5 | Thanh bên theo thư mục, `title` | Đạt (tự sinh) | Đạt với cấu hình (hàm đặt `themeConfig.sidebar`); công cụ không tự sinh |

Tổng: Docusaurus 5 trên 5, VitePress 4 trên 5. Theo luật chọn, chọn Docusaurus.

Theo cách đọc chặt của tiêu chí 3, cả hai đạt 4 trên 5, không ứng viên nào đạt cả năm, và kế hoạch đòi dừng và báo.

Chi tiết từng ô ở các mục dưới đây và ở trang 0014, mục Confirmation.

### `<` và `{` thật trong `docs/`, ngoài khối mã

Không có `<` hay `{` trần ngoài khối mã. Có:

- `<https://...>`: liên kết tự động, 52 dòng, phần lớn ở trang quyết định.
- `<!-- ... -->`: dòng đầu của 25 file docs-tools sinh và dấu của `c4-views.md`.
- `{` trong dấu nháy ngược ở ba chỗ: `0009-monorepo-tooling-nx.md` dòng 125 (`${{ runner.os }}-maven-${{ hashFiles('**/pom.xml') }}`), `0012-diagram-tooling.md` dòng 100 (`A@{ shape: ... }`), `how-to/run-checks.md` dòng 24 (`${NX_HEAD:-HEAD}`).

Vì `<` và `{` trần không có thật, tiêu chí 4 dùng thêm một trang thử `<trial>/synthetic/special-chars.md`, để ngoài repo, với năm dòng: (A) `a < b và x<5`, (B) `{tenantId}` và `{a, b}`, (C) `{{ 1 + 1 }}`, (D) `List<String>`, (E) `<` và `{` trong dấu nháy ngược.

### Docusaurus 3.10.2

Thư mục thử `<trial>/docusaurus`, `docs.path` trỏ tới `<repo>/docs`.

Tiêu chí 1, cấu hình mặc định:

```text
$ NO_UPDATE_NOTIFIER=1 mise exec -- pnpm exec docusaurus build
[ERROR] Client bundle compiled with errors therefore further build is impossible.
Error: MDX compilation failed for file "<repo>/docs/architecture/context-map.md"
Cause: Unexpected character `/` (U+002F) before local name, expected a character that can start a name, ...
  (14 file: 0001, 0006 đến 0013, 0017, 12-glossary, context-map, setup-machine, work-with-the-agent)
exit=1
```

Sửa lần lượt bằng cấu hình, không sửa trang:

| Lỗi | Nguyên nhân | Cấu hình |
| --- | --- | --- |
| `MDX compilation failed` ở 14 file | MDX không nhận `<https://...>` và `<!-- -->` | `markdown.format: 'detect'` |
| `Module not found: Error: Can't resolve '@mermaid-js/layout-elk'` | `@docusaurus/theme-mermaid` nạp gói tuỳ chọn này | cài `@mermaid-js/layout-elk` |
| `TypeError: require.resolveWeak is not a function` | `package.json` của trang thử có `"type": "module"` | bỏ dòng đó, cấu hình viết CommonJS |
| `Duplicate routes found!` ở `/topics/distributed-systems/` | `distributed-systems.md` và `README.md` cùng thư mục, cả hai được coi là trang mục lục | `isCategoryIndex` chỉ nhận `README`; `parseFrontMatter` giữ tên file làm đường dẫn |
| `Broken link` tới `06-runtime-view/`, `09-decisions/` | Docusaurus bỏ tiền tố số khỏi đường dẫn | `numberPrefixParser: false` |
| `Broken link` ở 25 liên kết tới `changes/`, `CLAUDE.md` | File ngoài `docs/` | hàm `onBrokenMarkdownLinks` trả về địa chỉ GitHub |

```text
$ NO_UPDATE_NOTIFIER=1 mise exec -- pnpm exec docusaurus build
[SUCCESS] Generated static files in "build".
exit=0   (khoảng 1 phút 55 giây)
$ find build -name "*.html" | wc -l
189
$ git -C <repo> status --short docs/
(không in gì)
```

Không kiểm tra nào bị tắt: `onBrokenLinks: 'throw'`, hàm `onBrokenMarkdownLinks` ném lỗi với mọi liên kết hỏng không trỏ tới file có thật trong repo.

Tiêu chí 2, trình duyệt trên `docusaurus serve`, trang `/architecture/c4-views`: hai `svg` của Mermaid; sơ đồ Containers 31 nút và 41 nhãn quan hệ, SystemContext 11 nút và 10 nhãn, bằng số nút và quan hệ trong khối `mermaid`; tên in đậm hiện như chữ, không còn thẻ `<div` thô. Lỗi duy nhất ở console: thiếu `favicon.ico` (404).

Tiêu chí 3, trang `/search`. Đạt theo luật 2; theo cách đọc chặt thì không đạt.

- `sổ cái`: "Có 100 kết quả được tìm thấy", gồm 35 trang. Ra 14 trong 14 trang theo luật 2 (đọc chặt: 14 trong 15); trang thiếu là `c4-views.md`. Trang đầu là "Ví và sổ cái" (`features/wallet-ledger/`). Ô tìm nhanh trên thanh điều hướng cũng cho "Ví và sổ cái" đầu tiên, nhưng chỉ hiện 8 dòng.
- `đối soát`: 21 kết quả, 13 trang. Ra 6 trong 6 theo luật 2 (đọc chặt: 6 trong 7); trang thiếu là `c4-views.md`. Trang đầu là "Đối soát cuối ngày và báo cáo" (`features/reconciliation/`).
- Kết quả hợp theo từng chữ (có `sổ` hoặc `cái`), nên có trang thừa, ví dụ `setup-machine` có "cửa sổ".
- Quan sát, không tính vào tiêu chí: `doi soat` (không dấu) ra 3 kết quả, không có trang đối soát; `so cai` ra 100 kết quả gần đúng, phần lớn không liên quan.

Tiêu chí 4, đạt trên trang thật. Build ở tiêu chí 1 gồm cả 122 trang kiến thức và lab có trường `tier`, `build_status`... Trang 0009 hiện `${{ runner.os }}-maven-...` nguyên văn; liên kết `<https://...>` hiện thành liên kết; comment không hiện.

Quan sát trên trang thử, được đưa vào bằng một bản thứ hai của plugin tài liệu trỏ tới `<trial>/synthetic`. A, B, C, E hiện nguyên văn. D hiện `List`: phần `<String>` là HTML thô theo CommonMark nên không hiện, và build không báo gì.

Tiêu chí 5, đạt: thanh bên tự sinh theo thư mục, nhãn trang là `title`. Mỗi thư mục là một mục, bấm vào mở `README.md` của nó. Hai file do docs-tools sinh không có phần khai báo nên lấy nhãn từ dòng `#` đầu ("Tài liệu", "Trạng thái tài liệu", "Kiến trúc", "Quyết định kiến trúc"...); thiếu hàm `parseFrontMatter` thì mọi thư mục hiện chữ "README". Thứ tự theo tên file và tên thư mục, nên `01-` đến `12-` và `0001-` đến `0017-` theo đúng số; trong `topics/` thứ tự theo tên file tiếng Anh, không theo tiêu đề tiếng Việt.

### VitePress 1.6.4

Thư mục thử `<trial>/vitepress`, `srcDir` trỏ tới `<repo>/docs`, `search.provider: 'local'`, Mermaid bằng `vitepress-plugin-mermaid` 2.0.17 với `mermaid` 11.17.2.

Tiêu chí 1, cấu hình mặc định:

```text
$ mise exec -- pnpm exec vitepress build
(!) Found dead link ./../../changes/00-overall/design in file architecture\01-introduction-and-goals.md
(!) Found dead link ./workspace.dsl in file architecture\03-context-and-scope.md
  (73 dòng Found dead link)
exit=1
```

Sửa bằng cấu hình: `rewrites` `':path(.*)/README.md': ':path/index.md'` cho trang mục lục; một luật markdown-it đổi liên kết ra ngoài `docs/` và tới file không phải trang thành địa chỉ GitHub. Tiếp theo build hỏng ở `Rollup failed to resolve import "vue/server-renderer"` từ các trang trong `<repo>/docs`, vì trang nằm ngoài thư mục có `node_modules`; sửa bằng một plugin Vite chỉ phân giải `vue` cho bản build phía server.

```text
$ mise exec -- pnpm exec vitepress build
build complete in 34.05s.
exit=0
$ find .vitepress/dist -name "*.html" | wc -l
188
$ git -C <repo> status --short docs/
(không in gì)
```

Tiêu chí 2, trình duyệt trên `vitepress preview`: hai `svg`, 31 nút và 41 nhãn; 11 nút và 10 nhãn; nhãn HTML hiện đúng.

Tiêu chí 3, ô tìm kiếm có sẵn (VitePress không có trang kết quả). Không đạt, theo luật 2 cũng như theo cách đọc chặt.

- `sổ cái`: 16 kết quả, gồm 12 trang. Ra 11 trong 14 trang theo luật 2 (đọc chặt: 11 trong 15); thiếu `01-introduction-and-goals`, `0005`, `STATUS.md` (và `c4-views.md`, trang bị loại theo luật 2). Đây là sau khi đã thêm hàm `_render` chèn tiêu đề trang vào chỉ mục. Không có hàm đó, VitePress bỏ phần chữ trước tiêu đề đầu tiên của trang (`splitPageIntoSections`), và "Ví và sổ cái" không có trong kết quả.
- `đối soát`: 16 kết quả, 11 trang. Ra 6 trong 6 theo luật 2 (đọc chặt: 6 trong 7).
- Quan sát: `doi soat` ra trang đối soát đầu tiên.
- Ba trang có cụm từ trong chữ của trang không tìm thấy được bằng ô tìm kiếm. Giới hạn 16 không đổi được qua tuỳ chọn nào trong tài liệu; dòng mã và nguồn ở mục [Sửa theo vòng soát](#sửa-theo-vòng-soát). Gỡ giới hạn bằng cách thay component nội bộ qua alias của Vite thì không thử (lý do ở trang 0014, mục VitePress).

Tiêu chí 4, đạt trên trang thật, với cấu hình. Ở cấu hình mặc định, build thoát 0, nhưng log có `TypeError: Cannot read properties of undefined (reading 'os')`, và trang 0009 hiện trắng trong trình duyệt (kèm lỗi hydration ở console): Vue đọc `${{ runner.os }}` trong dấu nháy ngược như biểu thức. Thêm luật markdown-it thoát `{` và `}` ở chữ thường và mã trong dòng thì trang 0009 hiện đúng. Luật đó gắn qua tuỳ chọn `markdown.config` có trong tài liệu, nên là cấu hình theo luật 1, cùng chuẩn với các hàm hook của Docusaurus.

Quan sát trên trang thử: A, B, C, E hiện nguyên văn; dòng D làm build hỏng:

```text
$ mise exec -- pnpm exec vitepress build
[vite:vue] ../synthetic-vp/README.md (8:21): Element is missing end tag.
exit=1
```

Tiêu chí 5, đạt với cấu hình. VitePress không tự sinh thanh bên. Trang thử dùng một hàm trong file cấu hình đọc thư mục và `title`, rồi đặt kết quả vào tuỳ chọn `themeConfig.sidebar` có trong tài liệu. Theo luật 1, đây là cấu hình. Thanh bên hiện theo thư mục, nhãn là `title`.

Ảnh chụp của lần chạy đầu bị xoá cùng thư mục thử. Ảnh chụp chụp lại cho các ô kiểm bằng trình duyệt (tiêu chí 2, 3 với cả hai cụm từ, và 5, cho cả hai công cụ, cộng ô tìm nhanh của Docusaurus) nằm ngoài repo và không đính vào pull request; danh sách file ở mục [Sửa theo vòng soát](#sửa-theo-vòng-soát).

### Trang web trong repo

```text
$ mise exec -- pnpm --filter docs-site add -D -E @docusaurus/core@latest @docusaurus/preset-classic@latest @docusaurus/theme-mermaid@latest @easyops-cn/docusaurus-search-local@latest @mdx-js/react@latest @mermaid-js/layout-elk@latest react@latest react-dom@latest
$ mise exec -- pnpm peers check
unmet peer @mermaid-js/layout-elk: Installed 1.0.2, Wanted ^0.1.9 (@docusaurus/theme-mermaid@3.10.2)
```

Trình duyệt trên `pnpm run preview` của `apps/docs-site`:

- `/architecture/c4-views`: tiêu đề tab "Sơ đồ C4 | wallet-platform: tài liệu (môi trường thử nghiệm)", `<html lang="vi">`, thanh điều hướng "wallet-platform (môi trường thử nghiệm)", dải thông báo và chân trang có câu "Môi trường thử nghiệm để học: ...". Hai `svg`, 31 nút và 41 nhãn; 11 nút và 10 nhãn. Liên kết tới `workspace.dsl` thành file tĩnh của trang.
- `/search?q=sổ cái`: "Có 100 kết quả được tìm thấy", 35 trang, 14 trong 15 mong đợi, thiếu `c4-views.md`, trang đầu `features/wallet-ledger/`.
- Yêu cầu mạng trong suốt lần duyệt: lọc mọi yêu cầu không tới `localhost`, kết quả rỗng.
- Bản build có chuỗi `open-ask-ai` trong `main.*.js`: gói tìm kiếm khai nó là module ngoài khi `askAi` không bật (`dist/server/server/index.js`), không nạp và không gọi gì.

### Nx: cache và affected

```text
$ mise exec -- pnpm nx build docs-site     (trước khi có cache: true)
$ mise exec -- pnpm nx build docs-site
  Cache: 0/1 hit   (21,5 giây; target nx:run-script không được cache)
```

Thêm `"cache": true`:

```text
$ mise exec -- pnpm nx build docs-site
  Cache: 0/1 hit   (27,8 giây)
$ mise exec -- pnpm nx build docs-site
> nx run docs-site:build  [existing outputs match the cache, left as is]
  Cache: 1/1 hit   (102 ms)
$ rm -rf apps/docs-site/build && mise exec -- pnpm nx build docs-site
> nx run docs-site:build  [local cache]
  Cache: 1/1 hit
```

Sửa một ký tự: `title: "CAP theorem"` thành `title: "CAP theorem."` trong `docs/topics/distributed-systems/cap-theorem.md`:

```text
$ mise exec -- pnpm nx build docs-site
  Cache: 0/1 hit   (27 giây, build lại)
$ git checkout -- docs/topics/distributed-systems/cap-theorem.md && mise exec -- pnpm nx build docs-site
> nx run docs-site:build  [local cache]
  Cache: 1/1 hit
```

`nx affected`, trên một nhánh tạm (`tmp/nx-affected-proof`, đã xoá), commit thứ nhất chụp toàn bộ thay đổi đang làm, commit thứ hai chỉ sửa một thứ:

```text
# commit thứ hai chỉ sửa docs/topics/distributed-systems/cap-theorem.md
$ mise exec -- pnpm nx affected -t build --base=HEAD~1 --head=HEAD --output-style=static
> nx run docs-site:build  [local cache]
 NX   Successfully ran target build for project docs-site
  Cache: 1/1 hit
exit=0
$ mise exec -- pnpm nx show projects --affected --base=<commit 1> --head=<commit 2>
["dev.walletplatform:wallet-platform","docs-site"]

# commit thứ hai chỉ thêm một dòng comment vào libs/java/build-smoke/.../BuildInfo.java
$ mise exec -- pnpm nx affected -t build --base=HEAD~1 --head=HEAD --output-style=static
 NX   No tasks were run
exit=0
$ mise exec -- pnpm nx show projects --affected --base=HEAD~1 --head=HEAD
["dev.walletplatform:build-smoke"]
```

Lần affected với commit sửa `docs/` lấy kết quả từ cache vì nội dung `docs/` khi đó trùng lần build "sửa một ký tự" ở trên; điều cần chứng minh là `docs-site:build` được chọn. Sau thử, nhánh `stage-0/11-docs-site` về lại `2baef2c` với thay đổi chưa commit như trước; `git status --short docs/` không in gì.

### Toàn bộ kiểm tra trên máy

Lần đầu sau khi thêm bước (cache của Nx chưa có kết quả cho cấu hình mới):

```text
$ bash scripts/check.sh
== tools: mise install --locked
...
== c4: diagrams match the Structurizr model
== docs site: build
  Cache:             0/1 hit (0%)
        docs-site:build    2m 0s
== all checks passed
exit=0 total=191s
```

Chạy lại, không đổi gì (số giây là thời điểm in dòng, tính từ lúc bắt đầu):

```text
$ bash scripts/check.sh
+32s == c4: diagrams match the Structurizr model
+38s == docs site: build
+40s   Cache:             1/1 hit (100%)
+40s == all checks passed
exit=0 total=40s
```

Bước thêm khoảng 2 phút khi chưa có cache, khoảng 2 giây khi có.

Với `NX_BASE=main` trước khi commit, `--head=HEAD` là `main` nên không có gì bị ảnh hưởng:

```text
$ NX_BASE=main bash scripts/check.sh
+27s == docs site: build (if affected since main)
+28s  NX   0 tasks: 0 succeeded
+29s == all checks passed
exit=0 total=29s
```

Sau commit `89abfbd`, `--head=HEAD` khác `main`, và commit sửa `docs/` lẫn `apps/docs-site/`, nên bước chọn `docs-site:build`; kết quả lấy từ cache của lần chạy trước:

```text
$ NX_BASE=main bash scripts/check.sh
+33s == docs site: build (if affected since main)
+35s  NX   1 task: 1 succeeded, 1 cached
+35s   Cache:             1/1 hit (100%)
+36s == all checks passed
exit=0 total=36s
```

`markdownlint` và `docs:check` là hai bước của `check.sh` ở trên; `docs:check` in `docs-tools check: ok, 122 topic and lab pages, 11 features, 41 other pages, 25 generated files up to date` (trang thường tăng từ 40 lên 41 vì có trang 0014).

### CI trên Linux

Commit `89abfbd`, run <https://github.com/TungPH7/wallet-platform/actions/runs/48894272345>:

```text
$ gh pr checks 11 --watch
check     pass  1m45s  https://github.com/TungPH7/wallet-platform/actions/runs/48894272345/job/150368579998
gitleaks  pass  10s    https://github.com/TungPH7/wallet-platform/actions/runs/48894272345/job/150368580787
```

Các dòng của bước `docs site` trong log job `check` (`gh run view 48894272345 --job 150368579998 --log`, bỏ mã màu):

```text
2026-12-11T23:01:52.1643916Z   NX_BASE: 2baef2cedec8b6a441fcdab08d3145240d886449
2026-12-11T23:02:34.9319374Z == docs site: build (if affected since 2baef2cedec8b6a441fcdab08d3145240d886449)
2026-12-11T23:02:35.8845053Z  NX   Running target build for project docs-site:
2026-12-11T23:03:24.0926501Z ✔  nx run docs-site:build
2026-12-11T23:03:24.1205948Z  NX   Successfully ran target build for project docs-site
2026-12-11T23:03:24.1229617Z   Cache:             0/1 hit (0%)
2026-12-11T23:03:24.1233413Z         docs-site:build    48.2s
2026-12-11T23:03:24.1544776Z == all checks passed
```

Trên CI bước này mất khoảng 49 giây. CI không giữ cache của Nx giữa các lần chạy, nên mỗi pull request chạm `docs/` hoặc `apps/docs-site/` build lại từ đầu. Job `check` mất 1 phút 45 giây; ba lần chạy của đơn vị 10 mất 39 đến 44 giây. Pull request không chạm hai thư mục đó thì `nx affected` không chọn `docs-site`; trường hợp này chưa chạy trên CI, chỉ chạy trên máy (mục [Nx](#nx-cache-và-affected), commit chỉ sửa `libs/java`).

### Sửa theo vòng soát

Vòng soát độc lập trên `424371e` nêu hai phát hiện.

- **Phát hiện 1.** Ngưỡng đạt của tiêu chí 3 và 4 không được đặt trước, và lựa chọn phụ thuộc vào chúng. Hai ô của VitePress còn mang hai kết luận.
- **Phát hiện 2.** Ảnh chụp đã bị xoá.

Phiên điều phối đặt luật đọc kết quả (mục [Luật đọc kết quả](#luật-đọc-kết-quả)) và yêu cầu chạy lại các ô kiểm bằng trình duyệt, có chụp ảnh. Theo các luật đó, tổng không đổi: Docusaurus 5 trên 5, VitePress 4 trên 5; lựa chọn giữ nguyên. Trang 0014 và bản ghi này giờ ghi rõ:

- luật do ai đặt và đặt khi nào;
- con số theo cách đọc chặt;
- mỗi ô một kết luận;
- màn hình nào được xét ở tiêu chí 3.

Thư mục thử VitePress được dựng lại ngoài repo, cùng cấu hình như lần đầu, các gói lấy từ kho của pnpm, không tải gì mới:

```text
$ mise exec node@24.17.0 pnpm@11.8.0 -- pnpm install --prefer-offline
Progress: resolved 289, reused 242, downloaded 0, added 242, done
+ mermaid 11.17.2
+ vitepress 1.6.4
+ vitepress-plugin-mermaid 2.0.17
$ REPO_DOCS=<repo>/docs mise exec node@24.17.0 pnpm@11.8.0 -- pnpm exec vitepress build
build complete in 39.96s.
exit=0
$ find .vitepress/dist -name "*.html" | wc -l
189
$ git -C <repo> status --short docs/
(không in gì)
```

Số trang là 189 thay vì 188, vì `docs/` nay có trang 0014.

Giới hạn 16 kết quả trong gói đã cài:

```text
$ grep -n '"version"' node_modules/vitepress/package.json
3:  "version": "1.6.4",
$ grep -n "slice(0, 16)" node_modules/vitepress/dist/client/theme-default/components/VPLocalSearchBox.vue
165:      .slice(0, 16) as (SearchResult & Result)[]
$ sed -n 162,165p node_modules/vitepress/dist/client/theme-default/components/VPLocalSearchBox.vue
    // Search
    results.value = index
      .search(filterTextValue)
      .slice(0, 16) as (SearchResult & Result)[]
```

Tuỳ chọn trong tài liệu:

- Trang tìm kiếm tại chỗ của VitePress bản 1 (<https://vuejs.github.io/vitepress/v1/reference/default-theme-search>) có `locales`, `miniSearch.options`, `miniSearch.searchOptions`, `_render` và `search: false`. Không có tuỳ chọn hay câu nào về số kết quả.
- `miniSearch.searchOptions` chuyển cho MiniSearch (bản 7.2.0 đã cài). `SearchOptions` của MiniSearch (<https://lucaong.github.io/minisearch/types/MiniSearch.SearchOptions.html>) không có giới hạn số kết quả.
- Tài liệu có mô tả cách thay component nội bộ bằng alias của Vite (<https://vuejs.github.io/vitepress/v1/guide/extending-default-theme>). Cách này không được thử, theo yêu cầu của phiên điều phối.

Giới hạn của Docusaurus, trong gói `@easyops-cn/docusaurus-search-local` 0.55.3 đã cài ở `apps/docs-site`:

```text
$ grep -n "searchResultLimits" dist/server/server/utils/validateOptions.js
23:    searchResultLimits: utils_validation_1.Joi.number().default(8),
$ grep -n "searchByWorker" dist/client/client/theme/SearchPage/SearchPage.jsx
49:                const results = await searchByWorker(versionUrl, searchContext, searchQuery, 100);
```

Chạy lại tìm kiếm trên bản build chạy tại máy: Docusaurus từ `apps/docs-site` (`pnpm run preview`), VitePress từ thư mục thử dựng lại (`vitepress preview`). `docs/` nay có thêm trang 0014, trang này cũng có hai cụm từ. Trang đó nằm ngoài danh sách grep ban đầu, nên không tính vào con số "trong 14" hay "trong 15".

| Công cụ, màn hình | Cụm từ | Kết quả, số trang | Theo luật 2 | Đọc chặt | Trang đầu |
| --- | --- | --- | --- | --- | --- |
| Docusaurus, `/search` | `sổ cái` | 100, 35 trang | 14 trong 14 | 14 trong 15 | `features/wallet-ledger/` |
| Docusaurus, `/search` | `đối soát` | 25, 14 trang | 6 trong 6 | 6 trong 7 | `features/reconciliation/` |
| Docusaurus, ô tìm nhanh | `sổ cái` | 8 dòng, kèm "Xem tất cả kết quả được tìm thấy" | | | "Ví và sổ cái" |
| VitePress, ô tìm kiếm | `sổ cái` | 16, 13 trang | 11 trong 14 | 11 trong 15 | `features/prd` |
| VitePress, ô tìm kiếm | `đối soát` | 16, 9 trang | 6 trong 6 | 6 trong 7 | `features/reconciliation/` |

Trang VitePress thiếu với `sổ cái` vẫn là `STATUS.md`, `01-introduction-and-goals`, `0005` (và `c4-views.md`), như lần đầu. Chạy lại cũng cho:

- tiêu chí 2: hai `svg` (31 nút, 41 nhãn; 11 nút, 10 nhãn) ở cả hai công cụ;
- tiêu chí 5: ở trang `topics/distributed-systems/cap-theorem`, thanh bên của cả hai mở "Kiến thức", "Nhóm kiến thức distributed-systems", "CAP theorem".

Ảnh chụp, nằm ngoài repo, không đính vào pull request:

```text
docusaurus-c2-c4-views.png
docusaurus-c3-search-page-so-cai.png
docusaurus-c3-search-page-doi-soat.png
docusaurus-c3-navbar-box-so-cai.png
docusaurus-c5-sidebar.png
vitepress-c2-c4-views.png
vitepress-c3-search-box-so-cai.png
vitepress-c3-search-box-doi-soat.png
vitepress-c5-sidebar.png
```

Ảnh của ô tìm kiếm VitePress chỉ thấy phần đầu danh sách 16 dòng (danh sách cuộn được). Số trang trong bảng trên đếm từ DOM của ô, không đếm từ ảnh.

`List<String>` trần, ngoài dấu nháy ngược. Kiểm GitHub hiện gì, qua API hiển thị Markdown của GitHub:

```text
$ gh api markdown -f text='Kiểu trả về là List<String> trong Java. So sánh a < b và x<5.' -f mode=gfm
<p>Kiểu trả về là List trong Java. So sánh a &lt; b và x&lt;5.</p>
```

GitHub cũng bỏ `<String>`, giống Docusaurus. Kiểm bước markdownlint của repo có chặn không, trên một file mẫu để ngoài repo:

```text
$ cat <trial>/mdl/sample.md
---
title: "Mẫu thử"
---

Kiểu trả về là List<String> trong Java.

So sánh a < b và x<5.
$ mise exec -- pnpm exec markdownlint-cli2 --config .markdownlint-cli2.jsonc <trial>/mdl/sample.md
markdownlint-cli2 v0.24.2 (markdownlint v0.42.2)
Linting: 1 file
Summary: 1 issue in 1 file
<trial>/mdl/sample.md:5:20 error MD033/no-inline-html Inline HTML [Element: String]
exit=1
```

Bước `markdown lint` của `check.sh` chạy `markdownlint-cli2 "**/*.md"` với cấu hình này, trên mọi `.md` không bị git bỏ qua, gồm cả `docs/`. Như vậy chốt chặn đã có: một trang trong `docs/` có `<String>` trần sẽ làm `check.sh` thất bại trước bước build trang web. `a < b` và `x<5` không bị báo.

Kiểm tra trên máy sau khi sửa (trang 0014 đổi, nên trang web build lại):

```text
$ mise exec -- pnpm docs:check
docs-tools check: ok, 122 topic and lab pages, 11 features, 41 other pages, 25 generated files up to date
$ bash scripts/check.sh
== markdown lint
Summary: 0 issues in 0 files
...
== docs site: build
  Cache:             0/1 hit (0%)
== all checks passed
exit=0 total=198s
```

Commit sửa: `3c6e06f`. CI ở run <https://github.com/TungPH7/wallet-platform/actions/runs/48898753530>:

```text
$ gh pr checks 11 --watch
check     pass  2m1s  https://github.com/TungPH7/wallet-platform/actions/runs/48898753530/job/150384027387
gitleaks  pass  7s    https://github.com/TungPH7/wallet-platform/actions/runs/48898753530/job/150384027761
```

Commit `424371e` cũng qua cả hai kiểm tra: run <https://github.com/TungPH7/wallet-platform/actions/runs/48894976160> (`check` 2 phút 17 giây, `gitleaks` 9 giây).

## Docs touched

- `docs/architecture/09-decisions/0014-docs-site-tool.md`: trang quyết định mới, `status: proposed`.
- `docs/architecture/09-decisions/README.md`: sinh lại bằng `docs:gen`.
- `docs/architecture/09-decisions/0011-documentation-structure.md`: trang web tài liệu chuyển từ "Chưa có" sang phần đã làm, trỏ tới 0014.
- `docs/architecture/04-solution-strategy.md`: thêm dòng cho 0014.
- `docs/how-to/run-checks.md`: bước `docs site` trong bảng các bước, mục "Trang web tài liệu", lỗi hay gặp của bước này.
- `CLAUDE.md` (file hướng dẫn cho agent): hai lệnh của trang web, ghi chú `NO_UPDATE_NOTIFIER`, bản đồ thư mục, bỏ `apps/docs-site/` khỏi danh sách "chưa có".

## Self-check questions

1. Vì sao chọn Docusaurus? Nêu luật chọn của kế hoạch, và nói nếu VitePress cũng đạt cả năm tiêu chí thì kết quả có khác không.
2. VitePress không đạt tiêu chí nào, vì điều gì trong mã của nó? Ở tiêu chí 4 và 5, nó đạt nhờ hàm repo tự viết; theo chuẩn "cấu hình" của bản ghi này, vì sao đó vẫn là cấu hình, còn thay `VPLocalSearchBox.vue` qua alias của Vite thì không?
3. Luật đếm của tiêu chí 3 loại `c4-views.md` khỏi tập trang mong đợi. Luật đó được đặt khi nào và bởi ai? Theo cách đọc chặt thì kết quả của kế hoạch là gì? Vì sao một luật đặt sau khi thấy kết quả cần được chủ dự án chấp nhận riêng?
4. Vì sao Docusaurus mặc định không build được `docs/`? `<https://example.com>` khác nhau thế nào khi đọc theo CommonMark và theo MDX? Chế độ CommonMark của Docusaurus đang ở trạng thái gì, và điều đó buộc làm gì mỗi khi nâng Docusaurus?
5. Trong VitePress, vì sao `${{ runner.os }}` nằm trong dấu nháy ngược vẫn làm trang trắng, mà lệnh build vẫn thoát 0? Vì sao lỗi im lặng kiểu này nguy hiểm hơn một build hỏng?
6. Tìm `sổ cái` trên trang web không ra `c4-views.md`, dù grep ra. Vì sao? Có phải lỗi của công cụ không?
7. Một trang trong `docs/` liên kết tới `../../changes/00-overall/design.md`. Trên trang web, liên kết đó dẫn đi đâu, và khi nào nó sai?
8. Target `build` của `docs-site` có những đầu vào nào? Nếu bỏ `{workspaceRoot}/docs/**/*` thì điều gì xảy ra với cache và với bước `docs site` trên CI? Vì sao phải khai `cache: true`?
9. Bước `docs site` của `check.sh` chọn `nx affected` khi có `NX_BASE`. Lợi gì, và rủi ro gì nếu đầu vào khai thiếu? Bốn lần thử nào chứng minh đầu vào đúng?
10. Trang web có gửi gì ra ngoài máy không, lúc build và lúc người đọc mở trang? `NO_UPDATE_NOTIFIER` tắt cái gì?

## Owner result

Chưa có.

## Review hours

Chưa có.
