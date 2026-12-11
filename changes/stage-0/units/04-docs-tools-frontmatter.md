---
title: "Đơn vị 04: docs-tools, đọc và kiểm tra phần khai báo đầu file"
---

## Unit

- Số và tên: 04, docs-tools, đọc và kiểm tra phần khai báo đầu file.
- Task trong kế hoạch: `changes/stage-0/plan.md`, Task 4, Step 1 đến Step 10.
- Nhánh: `stage-0/04-docs-tools-frontmatter`, tạo từ `stage-0/03-ci` ở commit `f591430`, vì pull request #1 chưa được merge.
- Commit:
  - `95f1eb2` feat(docs-tools): parse and validate document front matter
  - commit thêm liên kết pull request và bằng chứng CI vào bản ghi này: docs: record unit 04 PR and CI evidence

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/2>, đích là `stage-0/03-ci` vì #1 chưa được merge; sẽ đổi đích sang `main` sau khi #1 được merge.

## What changed and why

- **`tools/docs-tools/` là một gói TypeScript, tên `docs-tools`.** Tên này là tên dự án Nx dùng trong các lệnh của kế hoạch. `package.json` có ba script `lint`, `typecheck`, `test`; Nx tự suy ra ba target cùng tên từ các script này, không cần `project.json`.
- **`src/types.ts`.** Các kiểu `TopicMeta`, `FeatureMeta`, `Issue` và danh sách `GROUPS` đúng như hợp đồng của Task 4. Các danh sách giá trị khác (`TIERS`, `BUILD_STATUSES`, `LEARN_STATUSES`, `LEVELS`, `STAGES`, `TOPIC_TYPES`) cũng nằm ở đây, và kiểu được suy ra từ danh sách, theo đúng cách `GROUPS` đã làm. Nhờ vậy danh sách dùng để kiểm tra lúc chạy và kiểu của trình biên dịch không thể lệch nhau.
- **`src/frontmatter.ts`.** `readFrontMatter(text, file)` tách phần YAML ở đầu file khỏi thân trang. Bỏ BOM UTF-8, đổi CRLF thành LF (nên thân trang luôn dùng LF). Lỗi nào cũng ném `FrontMatterError` có `file` và `reason` (`missing-front-matter` hoặc `invalid-yaml`), và thông điệp luôn mở đầu bằng đường dẫn file. Với YAML hỏng, thông điệp có thêm dòng và cột tính theo file (không phải theo khối YAML), vì dòng `---` mở đầu được thay bằng một dòng trống khi đưa cho trình phân tích. Phần khai báo rỗng cho `{}`; phần khai báo không phải ánh xạ khoá và giá trị (ví dụ một danh sách) bị báo `invalid-yaml`.
- **`src/validate.ts`.** Ba hàm `validateTopicMeta`, `validateFeatureMeta`, `validatePageMeta`. Mỗi trường thiếu hoặc sai sinh đúng một `Issue` có `rule` là tên trường. Hai luật đặc biệt: `unicode-nfc` (tiêu đề phải ở dạng NFC; áp dụng cho `title` của cả ba loại) và `self-check-first` (mục `## Câu hỏi tự kiểm` phải là H2 đầu tiên của thân trang, so sánh sau khi chuẩn hoá NFC; dòng nằm trong khối code rào bằng dấu ba nháy ngược không tính là tiêu đề). `validateFeatureMeta` sinh thêm một `Issue` `unknown-topic` cho mỗi slug không có trong tập `knownTopicSlugs`. `stage` của tính năng, dù kiểu khai báo là `number`, được kiểm cùng khoảng 0 đến 7 như của trang kiến thức (kế hoạch chỉ có các chặng 0 đến 7). `last_reviewed` phải là `null` hoặc một ngày có thật theo lịch (`2026-02-30` và `2026-13-01` bị từ chối).
- **Cấu hình.** `tsconfig.base.json` bật `strict` và `noUncheckedIndexedAccess`; `eslint.config.mjs` ở gốc dùng `@eslint/js` và `typescript-eslint` theo kiểu flat config; `.prettierrc.json` chỉ có `singleQuote` và `printWidth: 120`. Định dạng được kiểm bằng script `lint` của gói (`eslint src && prettier --check .`), không thêm target Nx.
- **`scripts/check.sh`.** Thêm bước `nx: lint, typecheck, test` sau bước lint markdown, chạy đúng `mise exec -- pnpm nx run-many -t lint typecheck test`. Các target này chưa bật bộ nhớ đệm (chạy hai lần liên tiếp đều `0/3 hit`), nên không có nguy cơ kết quả cũ che mất lỗi khi sửa file cấu hình ở gốc.

Ba chỗ khác với câu chữ của task, mỗi chỗ có lý do:

1. **TypeScript ghim ở 6.0.3, không phải `latest` (7.0.2).** `pnpm add typescript@latest` cài 7.0.2. Với bản này `eslint src` thoát với mã 2 vì `typescript-eslint` từ chối nạp (log ở phần Evidence). `typescript-eslint@8.75.0` khai báo `typescript >=4.8.4 <6.1.0`, và Nx 24.1.1 khai báo `^5.8.0 || ^6.0.0`. Bản 6.0.3 là bản 6.x mới nhất, thoả cả hai, và `pnpm peers check` báo `No peer dependency issues found`. Hướng thay thế mà Microsoft mô tả là chạy song song: đặt `typescript` thành bí danh của `@typescript/typescript6` và cài thêm `@typescript/native` để có `tsc` 7. Chưa chọn hướng đó vì nó phức tạp hơn và bài viết chỉ nêu cú pháp npm. Khi `typescript-eslint` hỗ trợ TypeScript 7 (theo dõi ở issue 10940 của họ) thì nâng `typescript` lên.
2. **Thêm `@eslint/js@10.0.1`** (ngoài danh sách của Step 1), vì cấu hình mẫu của `typescript-eslint` import `@eslint/js` và pnpm không cho import gói chỉ được cài gián tiếp.
3. **`allowBuilds.esbuild: false` trong `pnpm-workspace.yaml`.** `tsx` kéo `esbuild`, và pnpm 11 dừng với `ERR_PNPM_IGNORED_BUILDS` rồi ghi mục giữ chỗ `esbuild: set this to true or false`. Script `postinstall` của esbuild chỉ là bước tối ưu (thay file shim JS bằng file nhị phân gốc trên hệ không phải Windows) và là đường lùi khi thiếu gói nền tảng `@esbuild/<nền tảng>`; gói đó được cài như phụ thuộc tuỳ chọn. Chọn `false` để không chạy mã cài đặt không cần thiết. Sau đó `pnpm install --frozen-lockfile` thoát 0 và test chạy bình thường trên Windows; Linux kiểm bằng CI (xem phần CI trên Linux).

Ngoài ra, các test trong task được dùng nguyên văn về nội dung; `prettier --write` chỉ đổi cách xuống dòng và dấu phẩy cuối (so sánh chuỗi ký tự sau khi bỏ khoảng trắng, dấu phẩy, dấu chấm phẩy và ngoặc: giống hệt). Thêm 16 test ngoài 15 test của task, nằm trong các khối `describe` riêng ở cuối mỗi file test (xem Evidence); vì vậy tổng là 31 thay vì 15.

## Evidence

Ngày chạy: 2026-12-11 và 2026-12-12. Máy cục bộ: Windows 10, Git Bash. Các dòng `RUN v5.1.2 <thư mục repo>` được lược đường dẫn máy cục bộ; mọi lệnh chạy qua `mise exec --` (script của `package.json` cũng vậy).

### Step 1: dựng dự án

```text
$ mise exec -- pnpm add -D -E -w typescript@latest vitest@latest tsx@latest eslint@latest typescript-eslint@latest prettier@latest yaml@latest
devDependencies:
+ eslint 10.16.0
+ prettier 3.10.2
+ tsx 4.23.15
+ typescript 7.0.2
+ typescript-eslint 8.75.0
+ vitest 5.1.2
+ yaml 2.9.1
[ERR_PNPM_IGNORED_BUILDS] Ignored build scripts: esbuild@0.28.2
```

Sau khi đặt `esbuild: false` (xem trên):

```text
$ mise exec -- pnpm install --frozen-lockfile
Lockfile is up to date, resolution step is skipped
Done in 556ms using pnpm v11.8.0
exit=0
```

### TypeScript 7.0.2 không chạy được với typescript-eslint

```text
$ mise exec -- pnpm peers check
✕ unmet peer typescript
  Installed: 7.0.2
  Wanted:
    "^5.8.0 || ^6.0.0":
      nx@24.1.1
    ">=4.8.4 <6.1.0":
      typescript-eslint@8.75.0
      (và 7 gói con của typescript-eslint)
$ cd tools/docs-tools && mise exec -- pnpm exec eslint src
typescript-eslint does not support TS 7.0.
Please see https://devblogs.microsoft.com/typescript/announcing-typescript-7-0/#running-side-by-side-with-typescript-6.0 to run typescript-eslint using the TS 6 API.
See also https://github.com/typescript-eslint/typescript-eslint/issues/10940 for tracking typescript-eslint's support for TS >=7.1
exit=2
```

Sau khi đổi sang `typescript@6.0.3`:

```text
$ mise exec -- pnpm add -D -E -w typescript@6.0.3
$ mise exec -- pnpm peers check
No peer dependency issues found
$ mise exec -- pnpm exec tsc --version
Version 6.0.3
```

### Step 2 và 3: RED cho `readFrontMatter`

File `frontmatter.test.ts` viết trước, chưa có `frontmatter.ts`:

```text
$ mise exec -- pnpm nx test docs-tools --output-style=static --skip-nx-cache
> nx run docs-tools:test
$ vitest run
 RUN  v5.1.2 <thư mục repo>/tools/docs-tools
 FAIL  src/frontmatter.test.ts [ src/frontmatter.test.ts ]
Error: Cannot find module './frontmatter' imported from <thư mục repo>/tools/docs-tools/src/frontmatter.test.ts
 Test Files  1 failed (1)
      Tests  no tests
 NX   Running target test for project docs-tools failed
exit=1
```

### Step 4 và 5: GREEN cho `readFrontMatter`

Sau khi viết `frontmatter.ts` tối thiểu:

```text
$ mise exec -- pnpm nx test docs-tools --output-style=static --skip-nx-cache
 Test Files  1 passed (1)
      Tests  5 passed (5)
 NX   Successfully ran target test for project docs-tools
exit=0
```

Bốn test ngoài task, thêm vào khối `readFrontMatter edge cases`. Ba test đỏ trước khi sửa `frontmatter.ts` (test thứ tư, thiếu dòng `---` đóng, đã xanh sẵn vì không khớp mẫu thì báo `missing-front-matter`):

```text
× treats empty front matter as an empty mapping
× reports the file when the front matter is not a mapping
× puts the file name and the line within the file in the YAML error message
 Tests  3 failed | 6 passed (9)
exit=1
```

Sau khi sửa:

```text
 Test Files  1 passed (1)
      Tests  9 passed (9)
exit=0
```

Thông điệp lỗi thật của một file YAML hỏng (từ test thứ tư): `docs/y.md: invalid-yaml: Flow sequence in block collection must be sufficiently indented and end with a ] at line 3, column 16`; dòng 3 là dòng của file `docs/y.md`.

### Step 6 và 7: RED cho các hàm kiểm tra

File `validate.test.ts` viết trước, chưa có `validate.ts` và `types.ts`:

```text
$ mise exec -- pnpm nx test docs-tools --output-style=static --skip-nx-cache
 FAIL  src/validate.test.ts [ src/validate.test.ts ]
Error: Cannot find module './validate' imported from <thư mục repo>/tools/docs-tools/src/validate.test.ts
 Test Files  1 failed | 1 passed (2)
      Tests  9 passed (9)
exit=1
```

### Step 8: GREEN cho các hàm kiểm tra

```text
$ mise exec -- pnpm nx test docs-tools --output-style=static --skip-nx-cache
 Test Files  2 passed (2)
      Tests  19 passed (19)
exit=0
```

19 là 9 test của `frontmatter` cộng 10 test của task cho `validate`. Mười hai test ngoài task thêm vào các khối `... edge cases`; bốn test đỏ trước khi viết phần xử lý tương ứng:

```text
× accepts a real calendar date and rejects an impossible one      (2026-02-30)
× does not mistake a line inside a code fence for an H2
× rejects a title that is not NFC-normalized                      (tính năng)
× rejects a title that is not NFC-normalized                      (trang thường)
 Tests  4 failed | 28 passed (32)
exit=1
```

Sau khi viết phần xử lý:

```text
 Test Files  2 passed (2)
      Tests  31 passed (31)
exit=0
```

Tám test ngoài task còn lại xanh ngay lần đầu, nên chúng không tự chứng minh được là bắt lỗi. Hai trong số đó và các test NFC được kiểm bằng cách phá thử mã (rồi hoàn lại mã, 31 test xanh):

```text
Phá thử 1: bỏ normalize('NFC') khi so sánh tiêu đề mục tự kiểm
× accepts a self-check heading typed in NFD          Tests  1 failed | 30 passed (31)
Phá thử 2: bỏ kiểm tra title === title.normalize('NFC')
× rejects a title that is not NFC-normalized (3 test: chủ đề, tính năng, trang thường)   Tests  3 failed | 28 passed (31)
Phá thử 3: bỏ kiểm tra Number.isNaN trong isCalendarDate
× accepts a real calendar date and rejects an impossible one
RangeError: Invalid time value (từ toISOString() với tháng 13)
```

### Step 9: toàn bộ lint, typecheck, test

```text
$ mise exec -- pnpm nx run-many -t lint typecheck test --skip-nx-cache --output-style=static
 NX   Running targets lint, typecheck, test for project docs-tools:
> nx run docs-tools:test
 Test Files  2 passed (2)
      Tests  31 passed (31)
> nx run docs-tools:lint
$ eslint src && prettier --check .
Checking formatting...
All matched files use Prettier code style!
> nx run docs-tools:typecheck
$ tsc --noEmit
 NX   Successfully ran targets lint, typecheck, test for project docs-tools
exit=0
```

### Step 10: `bash scripts/check.sh`

```text
$ bash scripts/check.sh
== tools: mise install --locked
mise ████████████████ 6/6 · installed 0 tools · 6 already installed in 7ms
== dependencies: pnpm install --frozen-lockfile
Lockfile is up to date, resolution step is skipped
== public safety: self-test
self-test passed: 10 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
Linting: 8 files
Summary: 0 issues in 0 files
== nx: lint, typecheck, test
 NX   3 tasks: 3 succeeded
  Cache:             0/3 hit (0%)
== all checks passed
exit=0
```

Lần chạy này trước khi có file bản ghi này (nên là 8 file markdown). Chạy lại sau khi thêm bản ghi này: `exit=0`, `Linting: 9 files`, `Summary: 0 issues in 0 files`, `== all checks passed`.

### Nx khi một test hỏng

Thêm tạm một file test `expect(1).toBe(2)`, chạy `nx run-many` rồi xoá file. Trong phiên chạy không có terminal tương tác này, Nx chọn kiểu in `summary`: chỉ in `✖ nx run docs-tools:test` và đường dẫn một file log trên máy, không in lỗi. Với biến môi trường `CI=true` và `GITHUB_ACTIONS=true` (kiểu in mặc định cho CI):

```text
::group::❌ > nx run docs-tools:test
 FAIL  src/tmp-fail.test.ts > fails on purpose
AssertionError: expected 1 to be 2 // Object.is equality
 Test Files  1 failed | 2 passed (3)
 NX   Running targets lint, typecheck, test for project docs-tools failed
Failed tasks:
- docs-tools:test
```

Nên trên CI lỗi hiện đủ trong log. Lệnh `nx run-many --help` mô tả: `static-failures-only` "is what Nx uses by default in CI and other non-interactive environments"; `summary` là mặc định khi Nx phát hiện nó được một công cụ tự động điều khiển.

### CI trên Linux (commit `95f1eb2`)

```text
$ gh pr checks 2 --watch
check     pass  22s  https://github.com/TungPH7/wallet-platform/actions/runs/48832985289/job/150152099799
gitleaks  pass  6s   https://github.com/TungPH7/wallet-platform/actions/runs/48832985289/job/150152099001
exit=0
```

Run: <https://github.com/TungPH7/wallet-platform/actions/runs/48832985289>. Đây là lần đầu `pnpm install` chạy trên Linux với các gói mới. Log job `check` (lược mã màu):

```text
== dependencies: pnpm install --frozen-lockfile
Packages: +358
.../node_modules/nx postinstall: Done
.../lefthook@2.3.2/node_modules/lefthook postinstall: Done
== markdown lint
Linting: 9 files
Summary: 0 issues in 0 files
== nx: lint, typecheck, test
 NX   Running targets lint, typecheck, test for project docs-tools:
✔  nx run docs-tools:test
✔  nx run docs-tools:lint
✔  nx run docs-tools:typecheck
 NX   Successfully ran targets lint, typecheck, test for project docs-tools
  Run duration:      3.2s
== all checks passed
```

Script cài đặt của `esbuild` không chạy trên Linux (log chỉ có `nx` và `lefthook`), đúng với `allowBuilds.esbuild: false`, và test vẫn đạt. Vitest không dùng `esbuild`; còn `tsx` (dùng cho Task 5) cần nó, nên kiểm thêm hai điều. Một: `esbuild@0.28.2/lib/main.js` tìm file nhị phân qua `require.resolve` gói `@esbuild/<nền tảng>`, không cần `install.js`. Hai: trên Windows, `pnpm exec tsx` chạy một file `.ts` nhỏ in `tsx ok 1` với `esbuild: false`. Trên Linux chưa chạy `tsx` ở CI; Task 5 sẽ là lần đầu.

### Nguồn đã tra

Mọi trang tài liệu đọc ngày 2026-12-11, trừ khi ghi khác.

- `typescript-eslint`, trang Getting Started (<https://typescript-eslint.io/getting-started/>): cấu hình flat mẫu `eslint.config.mjs` với `defineConfig` từ `eslint/config`, `js.configs.recommended`, `tseslint.configs.recommended`; lệnh cài gồm `@eslint/js`. Trang Dependency Versions (<https://typescript-eslint.io/users/dependency-versions/>): phạm vi TypeScript hỗ trợ là `>=4.8.4 <6.1.0`. `typescript-eslint@8.75.0` `package.json` (đọc bằng `pnpm view typescript-eslint@8.75.0 peerDependencies`): cùng phạm vi, cộng `eslint ^8.57.0 || ^9.0.0 || ^10.0.0`.
- Thông báo TypeScript 7.0 (<https://devblogs.microsoft.com/typescript/announcing-typescript-7-0/>): TypeScript 7.0 không có API; gói `@typescript/typescript6` đóng vai trò tương thích, có bin `tsc6`; có thể đặt `typescript` thành `npm:@typescript/typescript6` và thêm `@typescript/native` (`npm:typescript@^7.0.2`) để có `tsc` 7. Theo dõi hỗ trợ TS 7 của `typescript-eslint`: <https://github.com/typescript-eslint/typescript-eslint/issues/10940> (chưa phát hành).
- `pnpm view typescript dist-tags`: `latest` là `7.0.2`; `pnpm view typescript@6 version`: `6.0.3`.
- ESLint, trang Configuration Files (<https://eslint.org/docs/latest/use/configure/configuration-files>): ESLint tìm `eslint.config.*` từ thư mục chứa file được kiểm rồi đi lên các thư mục cha, nên `eslint src` chạy trong `tools/docs-tools` dùng được file ở gốc repo; mẫu bỏ qua mặc định là `**/node_modules/` và `.git/`.
- Vitest, trang `include` (<https://vitest.dev/config/include>): mặc định `**/*.{test,spec}.?(c|m)[jt]s?(x)`, nên không cần file cấu hình Vitest.
- Prettier, trang Configuration (<https://prettier.io/docs/configuration>): tìm `.prettierrc.json` từ file được định dạng đi lên cây thư mục; có đọc `.editorconfig` và đổi các thuộc tính sang tuỳ chọn Prettier.
- `yaml` (<https://eemeli.org/yaml/>): `YAML.parse` ném lỗi khi gặp lỗi và có thể in cảnh báo bằng `console.warn`; `logLevel: 'error'` tắt cảnh báo; lược đồ mặc định là `core` (YAML 1.2). Kiểm bằng lệnh thật trên `yaml@2.9.1`: `parse('last_reviewed: 2026-12-11')` cho chuỗi `"2026-12-11"` (không phải `Date`); `parse('')` cho `null`; `parse('- a')` cho mảng; hai khoá trùng nhau ném `Map keys must be unique at line 2, column 1`.
- TypeScript: `tsc --help --all` (đọc ở bản 7.0.2, trước khi hạ xuống 6.0.3; sau khi hạ, `tsc --noEmit` với cùng cấu hình thoát 0) cho thấy `moduleResolution` nhận `node16`, `nodenext`, `bundler`, và `bundler` là mặc định khi `module` không phải `node16` hay `nodenext`; `noUncheckedIndexedAccess` mặc định `false` nên phải bật.
- pnpm, trang Build settings (<https://pnpm.io/settings/build>): `allowBuilds` là bản đồ từ tên gói sang `true` hoặc `false`; gói không có trong bản đồ bị coi là chưa duyệt và `strictDepBuilds: true` (mặc định) làm lệnh cài thoát khác 0 với `ERR_PNPM_IGNORED_BUILDS`; `false` nghĩa là script của gói không bao giờ chạy; pnpm ghi mục giữ chỗ vào `pnpm-workspace.yaml` để chủ dự án chọn `true` hoặc `false`. Đọc mã `esbuild@0.28.2/install.js` trong `node_modules`: `maybeOptimizePackage` chỉ thay file shim bằng file nhị phân gốc khi `os.platform() !== 'win32'`; bước tìm gói nền tảng chỉ cài lại bằng npm khi `require.resolve` không thấy gói.
- Nx, trang Project Configuration (<https://nx.dev/docs/reference/project-configuration>): script trong `package.json` được coi là target, "merges `package.json` scripts with any targets defined in `project.json`", gọi được `nx test <dự án>` không cần cấu hình thêm. Kiểm bằng lệnh thật: `pnpm nx show project docs-tools --json` liệt kê ba target `lint`, `typecheck`, `test` với executor `nx:run-script` và không có khoá `cache`.
- Nx, trang `nx.json` (<https://nx.dev/docs/reference/nx-json>): `cacheDirectory` mặc định là `~/.nx/<id>/cache`, dùng chung cho mọi bản checkout của workspace; nghĩa là bộ nhớ đệm của Nx nằm ngoài repo.
- Nx daemon: `pnpm nx daemon` báo "Nx Daemon is currently running" sau các lần chạy. Không gặp lỗi nào do daemon trên Windows, và CI trên Linux đạt, nên không tắt; tiến trình do lệnh `nx` khởi động và được dừng bằng `pnpm nx daemon --stop` khi xong việc. Trang `nx.json` không nói gì về `useDaemonProcess` hay `NX_DAEMON`, nên nếu sau này CI gặp lỗi do daemon thì phải tra thêm trước khi tắt, không đoán.

## Docs touched

- `changes/stage-0/units/04-docs-tools-frontmatter.md`: mới, bản ghi này.

## Self-check questions

1. Mỗi trang kiến thức có hai trường riêng, `build_status` và `learn_status`. Tính năng chuyển tiền nội bộ đã dùng xong Kafka (`build_status: done`) nhưng bạn chưa giải thích được Kafka cho người khác (`learn_status: not-started`). Nếu gộp hai trường thành một `status`, trang này ghi giá trị nào, và mục `## Cần ôn` của `STATUS.md` (Task 5, lấy trang `core` đã `done` xếp theo ngày ôn) mất khả năng gì?
2. Chữ `ế` có thể được lưu thành một ký tự (NFC) hoặc ba ký tự `e`, dấu mũ, dấu sắc (NFD). Hai tiêu đề `Ví điện tử` ở hai dạng này nhìn giống hệt nhau. So sánh bằng `===` và sắp xếp các tiêu đề cho kết quả thế nào, và test `rejects a title that is not NFC-normalized` tạo ra dạng NFD bằng lệnh nào?
3. Trạng thái của từng trang chỉ ghi ở phần khai báo đầu file, còn `STATUS.md` và các mục lục là file sinh ra từ đó. Nếu trạng thái còn ghi thêm ở một bảng viết tay, hai nơi sửa lệch nhau thì chuyện gì xảy ra và ai phát hiện; nhờ ghi một nơi, kiểm tra `generated-drift` ở Task 5 chỉ cần so sánh những gì?

## Owner result

Chưa có.

## Review hours

Chưa có.
