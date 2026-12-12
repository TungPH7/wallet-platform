# Chặng 0 (nền móng) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Dựng repo công khai `wallet-platform` với công cụ được khoá phiên bản, một lệnh kiểm tra chạy được trên Git Bash và Linux CI, khung tài liệu tự sinh mục lục và trạng thái, và bộ tài liệu khởi đầu (PRD, kiến trúc mục 1 đến 4, các trang quyết định), để chặng 1 bắt đầu viết service ngay.

**Architecture:** Monorepo dùng Nx. Phiên bản công cụ khoá bằng mise; mọi kiểm tra gom vào `scripts/check.sh` và CI chỉ gọi đúng script đó. Trạng thái tài liệu chỉ nằm ở phần khai báo đầu mỗi file markdown; công cụ `tools/docs-tools` (TypeScript) đọc các file đó để sinh mục lục và `STATUS.md`, và báo lỗi khi file sinh ra lệch với nguồn.

**Tech Stack:** Node 24.17.0, pnpm 11.8.0, Nx 24.1.1, TypeScript, vitest, ESLint, Prettier, mise, lefthook, commitlint, gitleaks, markdownlint-cli2, lychee, Java (Amazon Corretto 25), Maven 3.9, Spring Boot 4.2.0 (chỉ làm POM cha), Structurizr 2026.09.19 (Docker), GitHub Actions.

**Spec:** `changes/00-overall/design.md` (mục 9, 10, 12.1 là phần chặng này hiện thực; mục 16 là nguồn đã tra).

## Phạm vi của kế hoạch này

Kế hoạch này chỉ phủ chặng 0. Kế hoạch chặng 1 được viết ở Task 12, vì nó phụ thuộc hai thứ chỉ có sau khi chạy chặng 0: kết quả chạy thử plugin Maven của Nx trên Windows (Task 7), và các quyết định mà thiết kế để lại cho chặng 1 (mô hình tenant trong Keycloak, định dạng lược đồ sự kiện, bản phân phối K8s, bản cài Gateway API), mỗi quyết định cần tra tài liệu và có trang quyết định riêng.

Mỗi task là một đơn vị review: một nhánh, một pull request, một bản ghi trong `changes/stage-0/units/`. Thiết kế giới hạn mỗi đơn vị ở 2 giờ review; 12 task là tối đa 24 giờ review, nên chặng 0 có thể dài hơn một tuần nếu tổng đó vượt quỹ giờ mỗi tuần của chủ dự án (quỹ này có hạn và được giữ ngoài repo). Số giờ thật được ghi ở từng bản ghi và dùng để tính lại lộ trình (thiết kế mục 11.3).

## Global Constraints

- Tài liệu và trao đổi bằng tiếng Việt có dấu; code, comment, tên file, tên thư mục, thông điệp commit bằng tiếng Anh.
- Mọi script chạy được cả trong Git Bash trên Windows 10 lẫn trên Linux của CI. Không dùng lệnh chỉ có ở một bên.
- Mọi lệnh công cụ chạy qua `mise exec -- <lệnh>`. Không phụ thuộc vào công cụ cài sẵn trên máy.
- Phiên bản đã tra và phải dùng đúng: Node `24.17.0`, pnpm `11.8.0`, Nx `24.1.1`, Spring Boot `4.2.0`, Java `corretto-25`, image `structurizr/structurizr:2026.09.19-noble`, `actions/checkout@v7`, `jdx/mise-action@v5`, `gitleaks/gitleaks-action@v3`, `lycheeverse/lychee-action@v2`, `nrwl/nx-set-shas@v5`. Gói npm khác cài bằng `pnpm add -D -E <gói>@latest` để khoá đúng phiên bản vào `package.json`.
- Action của bên thứ ba trong workflow ghi bằng mã commit đầy đủ, kèm comment tên phiên bản.
- Thông điệp commit theo Conventional Commits.
- Thông điệp commit không có dòng `Co-Authored-By` hay `Claude-Session`, và mô tả pull request không nhắc tới công cụ AI nào (chủ dự án quyết ngày 2026-12-11).
- Tài liệu và mọi file trong repo không chứa thông tin về chủ dự án: kinh nghiệm, mục tiêu cá nhân, lịch làm việc, cấu hình máy, tài khoản.
- Agent commit, đẩy nhánh và mở pull request. Agent làm task không tự merge. Phiên điều phối merge pull request bằng merge commit khi đủ hai điều kiện: vòng soát độc lập kết luận đạt, và hai kiểm tra bắt buộc `check`, `gitleaks` qua trên commit mới nhất (chủ dự án quyết ngày 2026-12-11, thay cho quy tắc trước đó là chỉ chủ dự án merge).
- Không có bí mật trong repo. `raw-expectiation.txt` và `.claude/settings.local.json` nằm trong `.gitignore`. Không file nào được theo dõi chứa đường dẫn thư mục người dùng trên máy.
- Agent không dọn, không chuyển dữ liệu Docker, không cài MCP server, không sửa repo khác.
- Trước khi nêu một điều về công cụ (lệnh, cờ, phiên bản), tra tài liệu chính thức hoặc chạy `--help`, và ghi nguồn vào trang quyết định liên quan.
- Nói một bước là đạt thì dán lệnh đã chạy và kết quả của nó vào bản ghi đơn vị review. Chưa chạy thì ghi là chưa chạy.
- Khi một bước kiểm tra không cho kết quả mong đợi: dừng, ghi lại kết quả thật, báo chủ dự án. Không tự đổi sang công cụ khác.
- Trang quyết định theo mẫu MADR 4.0.0. Trạng thái của mỗi trang kiến thức chỉ ghi ở phần khai báo đầu file của chính nó.

## Review Focus

Năm tình huống thiết kế không nêu, test của từng task dễ bỏ sót, và dễ gây lỗi nhất khi dùng thật. Mỗi dòng có test ở task ghi trong ngoặc.

1. File sinh trên Windows khác file sinh trên Linux (xuống dòng CRLF, dấu `\` trong đường dẫn, thứ tự sắp xếp), làm kiểm tra lệch báo lỗi giả trên CI. Mong đợi: kết quả sinh giống nhau từng byte trên hai hệ. (Task 5)
2. Tiêu đề tiếng Việt gõ ở dạng Unicode tổ hợp rời (NFD) làm sắp xếp và tìm kiếm sai. Mong đợi: công cụ báo lỗi chỉ rõ file. (Task 4)
3. File markdown thiếu phần khai báo, có BOM do trình soạn thảo Windows thêm, hoặc YAML hỏng. Mong đợi: báo tên file và lý do, không văng lỗi chung chung. (Task 4)
4. Liên kết trong tài liệu trỏ ra ngoài repo (`../../..`), có neo `#L10`, hoặc có khoảng trắng mã hoá `%20`. Mong đợi: liên kết ra ngoài repo bị từ chối; neo và mã hoá được xử lý đúng. (Task 5)
5. File riêng tư lọt lên repo công khai ngay lần đẩy đầu tiên. Mong đợi: kiểm tra chặn `raw-expectiation.txt`, file cấu hình cục bộ và đường dẫn thư mục người dùng. (Task 2)

---

## Cấu trúc file

```text
.editorconfig  .gitattributes  .gitignore  .markdownlint-cli2.jsonc  .prettierrc.json
mise.toml  mise.lock  package.json  pnpm-workspace.yaml  pnpm-lock.yaml  nx.json
tsconfig.base.json  eslint.config.mjs  commitlint.config.js  lefthook.yml  pom.xml
README.md  CLAUDE.md
.github/workflows/ci.yml  .github/workflows/links.yml
scripts/check.sh                 one command that runs every check
scripts/check-public-safety.sh   blocks private files and local paths
scripts/c4.sh                    validate and export the Structurizr workspace
tools/docs-tools/                TypeScript: validate front matter, generate indexes and STATUS.md
libs/java/platform-parent/pom.xml   parent POM for every Java service
libs/java/build-smoke/              temporary module that proves the Nx to Maven wiring
docs/                            as in design section 9.1
  _manifest.yaml                 required page slugs (identity only, no status)
  features/prd.md
  architecture/workspace.dsl  c4-views.md (generated)  context-map.md  09-decisions/
changes/_templates/review-unit.md
changes/stage-0/units/NN-<slug>.md
apps/docs-site/                  Task 11
```

---

### Task 1: Cổng chỗ trống ổ đĩa và Docker

Không có nhánh hay pull request. Chạy sau khi chủ dự án báo đã dọn Docker.

**Files:**

- Create: `changes/stage-0/units/01-disk-gate.md` (commit cùng Task 2)

- [ ] **Step 1: Đo chỗ trống**

Run: `powershell -NoProfile -Command "Get-PSDrive C,D | Select-Object Name,@{n='FreeGB';e={[math]::Round($_.Free/1GB,1)}}"`
Expected: ổ chứa dữ liệu Docker `FreeGB >= 35` và ổ hệ thống `FreeGB >= 15` (thiết kế mục 3; ngưỡng 35 thay cho 40 theo quyết định của chủ dự án ngày 2026-12-11).

- [ ] **Step 2: Kiểm tra Docker chạy và nơi nó lưu dữ liệu**

Run: `docker info --format '{{.ServerVersion}} {{.DockerRootDir}}'` và `docker system df`
Expected: in ra phiên bản server; không lỗi kết nối daemon.

- [ ] **Step 3: Ghi kết quả**

Dán nguyên kết quả hai bước trên vào `changes/stage-0/units/01-disk-gate.md`. (Từ ngày 2026-12-12, theo quyết định của chủ dự án, bản ghi chỉ giữ lệnh và kết quả so với ngưỡng; số đo của máy được giữ ngoài repo.) Nếu một ngưỡng không đạt: dừng và báo chủ dự án, không sang Task 2.

---

### Task 2: Khung repo, khoá công cụ, một lệnh kiểm tra, repo GitHub công khai

**Files:**

- Create: `.gitignore`, `.gitattributes`, `.editorconfig`, `mise.toml`, `mise.lock`, `package.json`, `pnpm-workspace.yaml`, `nx.json`, `commitlint.config.js`, `lefthook.yml`, `.markdownlint-cli2.jsonc`, `README.md`, `scripts/check.sh`, `scripts/check-public-safety.sh`, `changes/_templates/review-unit.md`, `docs/how-to/setup-machine.md`, `changes/stage-0/units/02-repo-skeleton.md`

**Interfaces:**

- Produces: `bash scripts/check.sh` (thoát mã 0 khi mọi kiểm tra qua; các task sau thêm bước vào đây), `bash scripts/check-public-safety.sh [--self-test]`, script npm `check`, mẫu `changes/_templates/review-unit.md` với các mục: `Unit`, `Pull request`, `What changed and why`, `Evidence` (lệnh và kết quả), `Docs touched`, `Self-check questions`, `Owner result`, `Review hours`.

- [ ] **Step 1: Cài mise và đặt nơi lưu công cụ ở ổ không phải ổ hệ thống**

Chọn một thư mục công cụ trên ổ không phải ổ hệ thống; trong lệnh dưới, thay `<tools-dir>` bằng đường dẫn của nó.
Run: `winget install jdx.mise`, rồi `setx MISE_DATA_DIR "<tools-dir>\mise"`, mở lại Git Bash.
Run: `mise --version` và `mise registry | grep -E '^(pnpm|maven|gitleaks|lychee) '`
Expected: in phiên bản mise; đủ bốn dòng. Thiếu dòng nào thì dừng và báo.

- [ ] **Step 2: `git init -b main`, viết `.gitignore` và `.gitattributes`**

`.gitignore` gồm: `raw-expectiation.txt`, `.claude/settings.local.json`, `node_modules/`, `.nx/`, `dist/`, `target/`, `*.log`.
`.gitattributes`: `* text=auto eol=lf`.

- [ ] **Step 3: Viết test cho kiểm tra an toàn công khai (chế độ tự kiểm)**

`scripts/check-public-safety.sh --self-test` tạo repo git tạm, lần lượt thêm từng file vi phạm, và đòi script thoát mã 1 cho mỗi trường hợp, mã 0 khi repo sạch:

```bash
# cases the self-test must cover (each must make the check exit 1)
#  1. tracked file named raw-expectiation.txt
#  2. tracked file .claude/settings.local.json
#  3. tracked text file containing a Windows home path: drive letter, colon, backslash, "Users", backslash, a user name, backslash
#  4. tracked text file containing a Git Bash home path: slash, drive letter, slash, "Users", slash, a user name, slash
#  5. tracked text file containing a Linux home path ("home" then a user name, slash-separated) or a macOS one ("Users" then a user name)
#  6. as case 3, but the user name contains a space
#  7. as case 4, but the user name contains a space
#  8. as case 3, but with no trailing backslash after the user name
#  9. a Linux home path that ends at a closing quote (no trailing slash)
# clean repo -> exit 0
```

- [ ] **Step 4: Chạy tự kiểm, thấy nó thất bại**

Run: `bash scripts/check-public-safety.sh --self-test`
Expected: FAIL (script chưa có phần kiểm tra).

- [ ] **Step 5: Viết `scripts/check-public-safety.sh`**

Đọc danh sách từ `git ls-files`; in từng vi phạm theo dạng `file: rule`; thoát mã 1 nếu có vi phạm.

- [ ] **Step 6: Chạy tự kiểm, thấy nó qua**

Run: `bash scripts/check-public-safety.sh --self-test`
Expected: PASS, in 10 trường hợp.

- [ ] **Step 7: Viết `mise.toml` và khoá phiên bản**

```toml
[settings]
lockfile = true

[tools]
node = "24.17.0"
pnpm = "11.8.0"
```

Run: `mise use --pin java@corretto-25 maven@3.9 gitleaks lychee`, rồi `mise install`, rồi `mise lock --platform windows-x64,linux-x64`
Expected: `mise.toml` có sáu công cụ với phiên bản đầy đủ; `mise.lock` được tạo; `mise exec -- java -version` in `25`.

- [ ] **Step 8: Viết `package.json`, `pnpm-workspace.yaml`, `nx.json`**

`package.json`: `"name": "wallet-platform"`, `"private": true`, `"type": "module"`, `"packageManager": "pnpm@11.8.0"`, scripts `"check": "bash scripts/check.sh"`.
`pnpm-workspace.yaml`: `packages: ["tools/*", "apps/*"]`, `allowBuilds` cho `lefthook` và `nx` (pnpm 11 đã bỏ `onlyBuiltDependencies`).
`nx.json`: `"$schema": "./node_modules/nx/schemas/nx-schema.json"`, `"defaultBase": "main"`.

Run: `mise exec -- pnpm add -D -E -w nx@24.1.1 lefthook@latest @commitlint/cli@latest @commitlint/config-conventional@latest markdownlint-cli2@latest`
Expected: `pnpm-lock.yaml` được tạo; `mise exec -- pnpm nx --version` in `24.1.1`.

- [ ] **Step 9: Móc git**

`commitlint.config.js`: `export default { extends: ['@commitlint/config-conventional'] };`
`lefthook.yml`:

```yaml
commit-msg:
  commands:
    commitlint:
      run: mise exec -- pnpm exec commitlint --edit {1}
pre-commit:
  commands:
    public-safety:
      run: bash scripts/check-public-safety.sh
    secrets:
      run: mise exec -- gitleaks <subcommand that scans staged changes>
```

Lấy lệnh con quét phần đã stage từ `mise exec -- gitleaks --help` và ghi lệnh đó vào file.

Run: `mise exec -- pnpm exec lefthook install`, rồi thử `git commit --allow-empty -m "bad message"`
Expected: commit bị từ chối bởi commitlint.
Run: stage một file tạm chứa chuỗi có dạng khoá AWS giả (`AKIA` cộng 16 ký tự chữ hoa và số), `git commit -m "test: secret"`
Expected: commit bị từ chối bởi gitleaks. Bỏ file tạm.

- [ ] **Step 10: Viết `scripts/check.sh`**

Chạy theo thứ tự, dừng ở lỗi đầu tiên (`set -euo pipefail`): `mise install --locked`, `mise exec -- pnpm install --frozen-lockfile`, `bash scripts/check-public-safety.sh --self-test`, `bash scripts/check-public-safety.sh`, `mise exec -- pnpm exec markdownlint-cli2 "**/*.md"`. Mỗi bước in một dòng tiêu đề `== <tên bước>`.

`.markdownlint-cli2.jsonc` bỏ qua `node_modules` và `.nx`, và tắt luật giới hạn độ dài dòng (`MD013`) vì bảng và liên kết trong tài liệu vượt giới hạn mặc định. Lỗi markdownlint khác ở các file đã có (`changes/00-overall/design.md`, `changes/stage-0/plan.md`) thì sửa file, không tắt thêm luật.

- [ ] **Step 11: Viết `README.md`, `docs/how-to/setup-machine.md`, mẫu bản ghi đơn vị review**

`README.md`: sản phẩm là gì (một đoạn), dòng "Môi trường thử nghiệm, không có tiền thật và dữ liệu cá nhân thật", cách chạy kiểm tra (`bash scripts/check.sh`), liên kết tới `changes/00-overall/design.md`. `setup-machine.md`: cài mise, đặt `MISE_DATA_DIR`, chạy `bash scripts/check.sh`, ghi ngày chạy thành công gần nhất.

- [ ] **Step 12: Chạy toàn bộ kiểm tra**

Run: `bash scripts/check.sh`
Expected: mã thoát 0, mọi dòng `==` đều có.

- [ ] **Step 13: Commit**

```bash
git add -A
git commit -m "chore: bootstrap repository skeleton and pinned toolchain"
```

- [ ] **Step 14: Cổng công khai: chủ dự án duyệt danh sách file**

Run: `git ls-files`
Gửi danh sách này cho chủ dự án và chờ họ đồng ý. Đây là lần đầu nội dung lên Internet. Trước khi đẩy, tài liệu trong repo không được chứa thông tin về chủ dự án, và thông điệp commit không có dòng đồng tác giả hay liên kết phiên làm việc của agent.

- [ ] **Step 15: Tạo repo công khai và đẩy**

Run: `gh repo create wallet-platform --public --source=. --remote=origin --push --description "White-label multi-tenant e-wallet platform (test environment, no real money)"`
Run: `gh repo view --json visibility,defaultBranchRef --jq '.visibility, .defaultBranchRef.name'`
Expected: `PUBLIC` và `main`.

Câu hỏi tự kiểm về: vì sao khoá phiên bản công cụ; `mise exec` khác gì việc thêm công cụ vào PATH; Conventional Commits để làm gì.

---

### Task 3: CI và bảo vệ nhánh chính

**Files:**

- Create: `.github/workflows/ci.yml`, `.github/workflows/links.yml`, `changes/stage-0/units/03-ci.md`

**Interfaces:**

- Consumes: `bash scripts/check.sh` (Task 2).
- Produces: hai kiểm tra bắt buộc tên `check` và `gitleaks`. Các task sau không sửa workflow; chỉ thêm bước vào `scripts/check.sh`.

- [ ] **Step 1: Viết `.github/workflows/ci.yml`**

```yaml
name: ci
on:
  pull_request:
  push:
    branches: [main]
permissions:
  contents: read
jobs:
  check:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v7
        with:
          fetch-depth: 0
      - uses: jdx/mise-action@v5
      - run: bash scripts/check.sh
  gitleaks:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v7
        with:
          fetch-depth: 0
      - uses: gitleaks/gitleaks-action@v3
        env:
          GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}
```

Thay mỗi `@vN` của action bên thứ ba bằng mã commit đầy đủ, giữ `# vN` ở cuối dòng. Lấy mã bằng `gh api repos/<owner>/<repo>/git/ref/tags/<tag> --jq .object.sha`.

- [ ] **Step 2: Viết `.github/workflows/links.yml`**

Chạy theo lịch hằng tuần và khi gọi tay; một job dùng `lycheeverse/lychee-action@v2` với `args: --no-progress './**/*.md'`. Không phải kiểm tra bắt buộc, vì liên kết ngoài hỏng không được chặn pull request.

- [ ] **Step 3: Đẩy nhánh, mở pull request, xem CI**

Run: `git switch -c stage-0/03-ci && git add -A && git commit -m "ci: add check and gitleaks workflows" && git push -u origin HEAD && gh pr create --fill`
Run: `gh pr checks --watch`
Expected: `check` và `gitleaks` đều `pass`.

- [ ] **Step 4: Chứng minh CI bắt được lỗi**

Thêm một commit tạm vào nhánh làm `markdownlint` báo lỗi (một tiêu đề lặp cấp), đẩy, chạy `gh pr checks --watch`.
Expected: `check` là `fail`. Gỡ commit tạm bằng một commit đảo, đẩy lại, `check` trở lại `pass`.

- [ ] **Step 5: Bật bảo vệ nhánh `main` (sau khi chủ dự án merge pull request này)**

```bash
gh api -X PUT "repos/{owner}/{repo}/branches/main/protection" --input - <<'JSON'
{
  "required_status_checks": { "strict": true, "checks": [ { "context": "check" }, { "context": "gitleaks" } ] },
  "enforce_admins": true,
  "required_pull_request_reviews": { "required_approving_review_count": 0 },
  "restrictions": null,
  "allow_force_pushes": false,
  "allow_deletions": false
}
JSON
```

Số người duyệt bắt buộc là 0 vì agent và chủ dự án dùng chung một tài khoản, và GitHub không cho tác giả tự duyệt pull request của mình.

Run: `gh api "repos/{owner}/{repo}/branches/main/protection" --jq '.required_status_checks.checks[].context, .enforce_admins.enabled'`
Expected: `check`, `gitleaks`, `true`.

- [ ] **Step 6: Chứng minh không đẩy thẳng được lên `main`**

Run: trên `main`, `git commit --allow-empty -m "test: direct push" && git push`
Expected: GitHub từ chối. Sau đó `git reset --hard origin/main`.

Câu hỏi tự kiểm về: vì sao CI chỉ gọi một script; ghim action bằng mã commit chống được rủi ro gì; `enforce_admins` làm gì.

---

### Task 4: docs-tools, đọc và kiểm tra phần khai báo đầu file

**Files:**

- Create: `tsconfig.base.json`, `eslint.config.mjs`, `.prettierrc.json`, `tools/docs-tools/package.json`, `tools/docs-tools/tsconfig.json`, `tools/docs-tools/src/types.ts`, `tools/docs-tools/src/frontmatter.ts`, `tools/docs-tools/src/validate.ts`, `tools/docs-tools/src/frontmatter.test.ts`, `tools/docs-tools/src/validate.test.ts`, `changes/stage-0/units/04-docs-tools-frontmatter.md`
- Modify: `scripts/check.sh` (thêm bước `mise exec -- pnpm nx run-many -t lint typecheck test`)

**Interfaces:**

- Produces (trong `src/types.ts`):

```ts
export const GROUPS = ['architecture', 'distributed-systems', 'backend-java', 'backend-polyglot',
  'data', 'messaging', 'identity-security', 'frontend', 'platform', 'cicd', 'observability',
  'aws-iac', 'testing', 'fintech', 'process'] as const;
export type GroupId = (typeof GROUPS)[number];
export type Tier = 'deep' | 'thin' | 'lab' | 'explain';
export type BuildStatus = 'planned' | 'in-progress' | 'done';
export type LearnStatus = 'not-started' | 'learning' | 'can-explain';
export interface TopicMeta {
  title: string; type: 'topic' | 'lab'; group: GroupId; also_in: GroupId[];
  tier: Tier; level: 'core' | 'reference'; stage: 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7;
  build_status: BuildStatus; learn_status: LearnStatus;
  last_reviewed: string | null;   // YYYY-MM-DD
  source_item: string;
}
export interface FeatureMeta {
  id: string; title: string; status: BuildStatus; stage: number;
  services: string[]; topics: string[];   // topic slugs
}
export interface Issue { file: string; rule: string; message: string }
```

- Produces (hàm): `readFrontMatter(text: string, file: string): { data: Record<string, unknown>; body: string }` (ném `FrontMatterError` có `file` và `reason`), `validateTopicMeta(data: unknown, body: string, file: string): Issue[]`, `validateFeatureMeta(data: unknown, file: string, knownTopicSlugs: ReadonlySet<string>): Issue[]`, `validatePageMeta(data: unknown, file: string): Issue[]` (trang thường chỉ cần `title`).

- [ ] **Step 1: Dựng dự án TypeScript**

Run: `mise exec -- pnpm add -D -E -w typescript@latest vitest@latest tsx@latest eslint@latest typescript-eslint@latest prettier@latest yaml@latest`
`tools/docs-tools/package.json` có scripts `lint` (`eslint src`), `typecheck` (`tsc --noEmit`), `test` (`vitest run`). `tsconfig.base.json` bật `strict` và `noUncheckedIndexedAccess`.

- [ ] **Step 2: Viết test thất bại cho `readFrontMatter`**

```ts
import { describe, expect, it } from 'vitest';
import { FrontMatterError, readFrontMatter } from './frontmatter';

describe('readFrontMatter', () => {
  it('splits YAML front matter from the body', () => {
    const r = readFrontMatter('---\ntitle: Kafka\n---\n# Body\n', 'a.md');
    expect(r.data).toEqual({ title: 'Kafka' });
    expect(r.body).toBe('# Body\n');
  });
  it('accepts CRLF line endings', () => {
    expect(readFrontMatter('---\r\ntitle: Kafka\r\n---\r\nBody\r\n', 'a.md').data).toEqual({ title: 'Kafka' });
  });
  it('strips a UTF-8 BOM', () => {
    expect(readFrontMatter('\uFEFF---\ntitle: Kafka\n---\n', 'a.md').data).toEqual({ title: 'Kafka' });
  });
  it('reports the file when front matter is missing', () => {
    expect(() => readFrontMatter('# No front matter\n', 'docs/x.md'))
      .toThrowError(expect.objectContaining({ file: 'docs/x.md', reason: 'missing-front-matter' }));
  });
  it('reports the file when YAML is invalid', () => {
    expect(() => readFrontMatter('---\ntitle: [unclosed\n---\n', 'docs/y.md'))
      .toThrowError(expect.objectContaining({ file: 'docs/y.md', reason: 'invalid-yaml' }));
    expect(new FrontMatterError('f', 'invalid-yaml')).toBeInstanceOf(Error);
  });
});
```

- [ ] **Step 3: Chạy, thấy thất bại**

Run: `mise exec -- pnpm nx test docs-tools`
Expected: FAIL, không tìm thấy `./frontmatter`.

- [ ] **Step 4: Viết `src/frontmatter.ts`** theo chữ ký ở phần Interfaces, dùng gói `yaml`.

- [ ] **Step 5: Chạy, thấy qua**

Run: `mise exec -- pnpm nx test docs-tools`
Expected: PASS 5 test.

- [ ] **Step 6: Viết test thất bại cho các hàm kiểm tra**

```ts
import { describe, expect, it } from 'vitest';
import { validateFeatureMeta, validatePageMeta, validateTopicMeta } from './validate';

const ok = {
  title: 'Kafka', type: 'topic', group: 'messaging', also_in: ['distributed-systems'],
  tier: 'deep', level: 'core', stage: 1, build_status: 'planned', learn_status: 'not-started',
  last_reviewed: null, source_item: 'message queue: rabbitmq, kafka',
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
    expect(rules(validateTopicMeta({ ...ok, title: 'Ví điện tử'.normalize('NFD') }, body, 'k.md'))).toEqual(['unicode-nfc']));
  it('requires the self-check heading to be the first H2', () =>
    expect(rules(validateTopicMeta(ok, '## Giải thích\n\n## Câu hỏi tự kiểm\n', 'k.md'))).toEqual(['self-check-first']));
  it('reports every missing field with the file name', () => {
    const issues = validateTopicMeta({ title: 'Kafka' }, body, 'docs/topics/messaging/kafka.md');
    expect(issues.every((i) => i.file === 'docs/topics/messaging/kafka.md')).toBe(true);
    expect(rules(issues)).toContain('tier');
  });
});

describe('validateFeatureMeta', () => {
  const feature = { id: 'internal-transfer', title: 'Chuyển tiền nội bộ', status: 'planned', stage: 1, services: ['wallet-ledger'], topics: ['kafka'] };
  it('accepts a feature whose topics exist', () =>
    expect(validateFeatureMeta(feature, 'f.yaml', new Set(['kafka']))).toEqual([]));
  it('rejects a reference to an unknown topic', () =>
    expect(rules(validateFeatureMeta(feature, 'f.yaml', new Set()))).toEqual(['unknown-topic']));
});

describe('validatePageMeta', () => {
  it('requires a title', () => expect(rules(validatePageMeta({}, 'p.md'))).toEqual(['title']));
});
```

- [ ] **Step 7: Chạy, thấy thất bại.** Run: `mise exec -- pnpm nx test docs-tools`. Expected: FAIL, không tìm thấy `./validate`.

- [ ] **Step 8: Viết `src/types.ts` và `src/validate.ts`** theo phần Interfaces. Mỗi trường sai sinh đúng một `Issue` với `rule` là tên trường.

- [ ] **Step 9: Chạy toàn bộ**

Run: `mise exec -- pnpm nx run-many -t lint typecheck test`
Expected: PASS, 15 test.

- [ ] **Step 10: Thêm bước vào `scripts/check.sh`, chạy `bash scripts/check.sh`, commit, mở pull request**

```bash
git commit -m "feat(docs-tools): parse and validate document front matter"
```

Câu hỏi tự kiểm về: vì sao tách trạng thái xây và trạng thái học; NFC và NFD khác nhau thế nào; vì sao trạng thái chỉ ghi ở một nơi.

---

### Task 5: docs-tools, quét, sinh mục lục và STATUS, kiểm tra lệch và liên kết

**Files:**

- Create: `tools/docs-tools/src/scan.ts`, `render.ts`, `links.ts`, `cli.ts`, và file `.test.ts` cho từng file; `tools/docs-tools/src/testing.ts`; `changes/stage-0/units/05-docs-tools-generate.md`
- Modify: `package.json` (scripts `docs:gen`, `docs:check`), `scripts/check.sh` (thêm `mise exec -- pnpm docs:check`)

**Interfaces:**

- Consumes: mọi thứ Task 4 sinh ra.
- Produces:

```ts
export interface TopicDoc { slug: string; path: string; meta: TopicMeta }      // path: POSIX, relative to repo root
export interface FeatureDoc { path: string; meta: FeatureMeta }
export interface PageDoc { path: string; title: string }
export interface DocsModel { topics: TopicDoc[]; features: FeatureDoc[]; pages: PageDoc[]; issues: Issue[] }
export function scanDocs(repoRoot: string): DocsModel;
export function renderDirIndex(dir: string, model: DocsModel): string;          // README.md for one docs folder
export function renderStatus(model: DocsModel): string;                         // docs/STATUS.md
export function generatedFiles(model: DocsModel): Map<string, string>;          // path -> content
export function checkManifest(model: DocsModel, manifestSlugs: string[]): Issue[];
export function checkLinks(repoRoot: string, model: DocsModel): Issue[];
```

- CLI: `tsx tools/docs-tools/src/cli.ts gen` ghi mọi file sinh; `... check` thoát mã 1 và in từng `file: rule: message` khi có `Issue`, khi file sinh trên đĩa khác nội dung vừa sinh (`rule: generated-drift`), hoặc khi manifest không khớp.
- Quy ước: file sinh mở đầu bằng `<!-- GENERATED by docs-tools. Do not edit. -->`. Thư mục có mục lục sinh: `docs/`, `docs/topics/`, từng `docs/topics/<group>/`, `docs/labs/`, `docs/features/`, `docs/architecture/`, `docs/architecture/09-decisions/`, `docs/how-to/`, `docs/reference/`, `docs/interview/`. Thư mục con của từng tính năng không có mục lục sinh, vì `README.md` ở đó là nội dung viết tay.
- `docs/STATUS.md` gồm theo thứ tự: số trang theo `build_status` và `learn_status`; bảng theo chặng (slug viết trong dấu backtick, tiêu đề, mức, trạng thái xây, trạng thái học, ngày ôn); bảng tính năng; mục `## Cần ôn` là các trang `level: core` có `build_status: done`, xếp theo `last_reviewed` tăng dần, `null` đứng đầu.
- Hỗ trợ test (trong `src/testing.ts`): `makeRepo(files: Record<string, string>): string` tạo một thư mục tạm chứa các file đã cho và trả về đường dẫn gốc; `topicFile(overrides?: Partial<TopicMeta>): string` trả về nội dung một trang kiến thức hợp lệ; `page(body: string): string` trả về một trang thường có `title: P`.
- `runCli(args: string[], repoRoot: string): { code: number; stdout: string }` xuất từ `src/cli.ts`.

- [ ] **Step 1: Viết `src/testing.ts` và test thất bại cho `scanDocs` và `checkManifest`**

```ts
const root = makeRepo({
  'docs/topics/messaging/kafka.md': topicFile({ title: 'Kafka', group: 'messaging', also_in: ['distributed-systems'] }),
  'docs/topics/data/postgresql.md': topicFile({ title: 'PostgreSQL', group: 'data' }),
  'docs/topics/fintech/vi-dien-tu.md': topicFile({ title: 'Ví điện tử', group: 'fintech' }),
  'docs/how-to/broken.md': '# No front matter\n',
});

it('collects topics sorted by slug, with POSIX paths', () => {
  const m = scanDocs(root);
  expect(m.topics.map((t) => t.slug)).toEqual(['kafka', 'postgresql', 'vi-dien-tu']);
  expect(m.topics.every((t) => !t.path.includes('\\'))).toBe(true);
});
it('turns a file without front matter into an issue instead of throwing', () => {
  expect(scanDocs(root).issues).toContainEqual(
    expect.objectContaining({ file: 'docs/how-to/broken.md', rule: 'missing-front-matter' }));
});
it('reports duplicate slugs across groups', () => {
  const dup = makeRepo({
    'docs/topics/data/kafka.md': topicFile({ group: 'data' }),
    'docs/topics/messaging/kafka.md': topicFile({ group: 'messaging' }),
  });
  expect(scanDocs(dup).issues.map((i) => i.rule)).toContain('duplicate-slug');
});
it('reports manifest slugs with no page and pages missing from the manifest', () => {
  const rules = checkManifest(scanDocs(root), ['kafka', 'redis']).map((i) => i.rule);
  expect(rules).toEqual(expect.arrayContaining(['manifest-missing-page', 'page-not-in-manifest']));
});
```

- [ ] **Step 2: Chạy, thấy thất bại.** Run: `mise exec -- pnpm nx test docs-tools`. Expected: FAIL, không tìm thấy `./scan`.

- [ ] **Step 3: Viết `src/scan.ts`.** Duyệt `docs/` theo thứ tự mã ký tự của đường dẫn; đổi `\` thành `/`.

- [ ] **Step 4: Chạy, thấy qua.**

- [ ] **Step 5: Viết test thất bại cho phần sinh**

Dùng lại `root` của Step 1.

```ts
it('renders identical bytes regardless of input order', () => {
  const m = scanDocs(root);
  const shuffled = { ...m, topics: [...m.topics].reverse() };
  expect(renderStatus(shuffled)).toBe(renderStatus(m));
});
it('uses LF only and ends with a single newline', () => {
  const out = renderStatus(scanDocs(root));
  expect(out.includes('\r')).toBe(false);
  expect(out.endsWith('\n') && !out.endsWith('\n\n')).toBe(true);
});
it('lists a topic under its main group and every also_in group', () => {
  expect(renderDirIndex('docs/topics/distributed-systems', scanDocs(root))).toContain('../messaging/kafka.md');
});
it('puts never-reviewed core topics first in the review list', () => {
  const done = { level: 'core', build_status: 'done' } as const;
  const r = makeRepo({
    'docs/topics/data/redis.md': topicFile({ ...done, group: 'data', last_reviewed: '2026-12-01' }),
    'docs/topics/data/postgresql.md': topicFile({ ...done, group: 'data', last_reviewed: null }),
  });
  const section = renderStatus(scanDocs(r)).split('## Cần ôn')[1] ?? '';
  expect(section.indexOf('postgresql')).toBeGreaterThan(-1);
  expect(section.indexOf('postgresql')).toBeLessThan(section.indexOf('redis'));
});
it('marks every generated file with the GENERATED header', () => {
  for (const content of generatedFiles(scanDocs(root)).values())
    expect(content.startsWith('<!-- GENERATED by docs-tools. Do not edit. -->\n')).toBe(true);
});
```

- [ ] **Step 6: Chạy, thấy thất bại; viết `src/render.ts`; chạy, thấy qua.**

- [ ] **Step 7: Viết test thất bại cho `checkLinks`**

```ts
const rulesFor = (files: Record<string, string>) => {
  const r = makeRepo(files);
  return checkLinks(r, scanDocs(r)).map((i) => i.rule);
};

it('accepts a relative link to an existing file, ignoring the anchor', () =>
  expect(rulesFor({ 'docs/how-to/a.md': page('[x](../../tools/x.ts#L10)'), 'tools/x.ts': '' })).toEqual([]));
it('decodes %20 before resolving', () =>
  expect(rulesFor({ 'docs/how-to/a.md': page('[x](./my%20file.md)'), 'docs/how-to/my file.md': page('') })).toEqual([]));
it('reports a link to a file that does not exist', () =>
  expect(rulesFor({ 'docs/how-to/a.md': page('[x](./nope.md)') })).toEqual(['broken-link']));
it('rejects a link that escapes the repository root', () =>
  expect(rulesFor({ 'docs/how-to/a.md': page('[x](../../../outside.md)') })).toEqual(['link-outside-repo']));
it('skips http, https and mailto links', () =>
  expect(rulesFor({ 'docs/how-to/a.md': page('[a](https://example.com) [b](mailto:a@example.com)') })).toEqual([]));
```

- [ ] **Step 8: Chạy, thấy thất bại; viết `src/links.ts`; chạy, thấy qua.**

- [ ] **Step 9: Viết `src/cli.ts` và test cho lệnh `check`**

```ts
it('exits 0 right after gen, and 1 with generated-drift after a manual edit', () => {
  const r = makeRepo({
    'docs/_manifest.yaml': 'topics:\n  - kafka\nlabs: []\n',
    'docs/topics/messaging/kafka.md': topicFile({ group: 'messaging' }),
  });
  expect(runCli(['gen'], r).code).toBe(0);
  expect(runCli(['check'], r).code).toBe(0);
  appendFileSync(join(r, 'docs/STATUS.md'), 'edited by hand\n');
  const result = runCli(['check'], r);
  expect(result.code).toBe(1);
  expect(result.stdout).toContain('docs/STATUS.md: generated-drift');
});
```

- [ ] **Step 10: Chạy toàn bộ**

Run: `mise exec -- pnpm nx run-many -t lint typecheck test`
Expected: PASS.

- [ ] **Step 11: Thêm scripts và bước `docs:check` vào `scripts/check.sh`, commit, mở pull request, xem `check` qua trên Linux**

```bash
git commit -m "feat(docs-tools): generate indexes and status, check drift and links"
```

Câu hỏi tự kiểm về: vì sao file sinh phải giống nhau từng byte trên Windows và Linux; kiểm tra lệch hoạt động thế nào; vì sao manifest không chứa trạng thái.

---

### Task 6: Cây tài liệu và đăng ký mọi mục của yêu cầu gốc

**Files:**

- Create: `docs/_manifest.yaml`; mọi trang ở Phụ lục A (`docs/topics/<group>/<slug>.md`, `docs/labs/<slug>.md`); 11 thư mục `docs/features/<id>/` với `feature.yaml` và `README.md`; `docs/how-to/run-checks.md`; các file sinh (`README.md` mục lục, `docs/STATUS.md`); `changes/stage-0/units/06-register-topics.md`

**Interfaces:**

- Consumes: `pnpm docs:gen`, `pnpm docs:check` (Task 5).
- Produces: slug của trang kiến thức và id của tính năng, là tên mà các chặng sau dùng để liên kết.

- [ ] **Step 1: Viết `docs/_manifest.yaml`** với hai danh sách `topics:` và `labs:` gồm đúng các slug ở Phụ lục A.

- [ ] **Step 2: Chạy kiểm tra, thấy thất bại**

Run: `mise exec -- pnpm docs:check`
Expected: thoát mã 1, 121 dòng `manifest-missing-page` (110 trang kiến thức và 11 lab).

- [ ] **Step 3: Tạo trang cho từng dòng của Phụ lục A**

Mỗi trang có phần khai báo theo `TopicMeta`: `type` là `lab` cho phần Lab và `topic` cho phần còn lại; `level` là `core` khi `tier: deep`, ngược lại `reference`; `also_in: []`; `build_status: planned`; `learn_status: not-started`; `last_reviewed: null`; `source_item` chép nguyên văn mục tương ứng trong `raw-expectiation.txt`, hoặc `design: <số mục>` với mục do thiết kế thêm. Thân trang:

```markdown
## Câu hỏi tự kiểm

Chưa viết. Nội dung được viết khi chặng <stage> chạm tới mục này.
```

- [ ] **Step 4: Tạo 11 tính năng** theo thiết kế mục 5.2, mỗi cái một `feature.yaml` (`FeatureMeta`) và một `README.md` có `title`, một đoạn mô tả, và mục `## Tiêu chí hoàn thành` để trống có ghi chặng:

| id | Chặng | services |
| --- | --- | --- |
| `tenant-onboarding` | 6 | `tenant-admin` |
| `user-onboarding-ekyc` | 5 | `onboarding-risk` |
| `wallet-ledger` | 1 | `wallet-ledger` |
| `internal-transfer` | 1 | `api-gateway`, `wallet-ledger`, `notification` |
| `interbank-transfer` | 3 | `payment-orchestration`, `bank-connector`, `wallet-ledger` |
| `qr-payment` | 6 | `payment-orchestration`, `tenant-admin` |
| `reconciliation` | 3 | `tenant-admin`, `payment-orchestration` |
| `lending` | 7 | `lending` |
| `open-api` | 7 | `api-gateway` |
| `notifications` | 1 | `notification` |
| `risk-and-ai-assistant` | 5 | `onboarding-risk` |

- [ ] **Step 5: Sinh và kiểm tra**

Run: `mise exec -- pnpm docs:gen && mise exec -- pnpm docs:check`
Expected: thoát mã 0.
Run:

```bash
grep -oE '^\s+- [a-z0-9-]+' docs/_manifest.yaml | sed 's/.*- //' | while read -r s; do
  grep -q "\`$s\`" docs/STATUS.md || echo "MISSING $s"
done
```

Expected: không in dòng nào, nghĩa là cả 121 slug của Phụ lục A đều có trong `docs/STATUS.md`.

- [ ] **Step 6: Đối chiếu với yêu cầu gốc**

Đọc `raw-expectiation.txt` từng dòng (dòng 16 đến 130 và dòng 133 đến 156). Với mỗi mục, ghi slug phủ nó vào bảng trong bản ghi đơn vị review. Mục nào không có slug thì thêm trang, thêm vào manifest, rồi chạy lại Step 5.

- [ ] **Step 7: `bash scripts/check.sh`, commit, mở pull request**

```bash
git commit -m "docs: register every requirement item as a topic, lab or feature"
```

Câu hỏi tự kiểm về: tìm một mục kiến thức bằng cách nào; `STATUS.md` cho biết cần ôn gì; khác nhau giữa tính năng và trang kiến thức.

---

### Task 7: Quy ước Java và chạy thử Nx với Maven

**Files:**

- Create: `pom.xml` (gốc, `packaging` là `pom`, liệt kê hai module), `libs/java/platform-parent/pom.xml`, `libs/java/build-smoke/pom.xml`, `libs/java/build-smoke/src/main/java/dev/walletplatform/smoke/BuildInfo.java`, `libs/java/build-smoke/src/test/java/dev/walletplatform/smoke/BuildInfoTest.java`, `docs/architecture/09-decisions/0009-monorepo-tooling-nx.md`, `docs/architecture/09-decisions/0017-java-25-spring-boot-4-maven.md`, `changes/stage-0/units/07-java-nx-trial.md`
- Modify: `nx.json`, `scripts/check.sh`, `.github/workflows/ci.yml` (thêm `nrwl/nx-set-shas@v5` trước bước chạy script)

**Interfaces:**

- Produces: POM cha `dev.walletplatform:platform-parent:0.1.0-SNAPSHOT`, kế thừa `org.springframework.boot:spring-boot-starter-parent:4.2.0`, đặt `java.version` là `25`, bật `maven-enforcer-plugin` (đòi Java 25 và Maven từ 3.9) và `spotless-maven-plugin` với google-java-format. Mọi service Java ở chặng 1 kế thừa POM này. Module `build-smoke` là tạm, bị xoá khi service Java đầu tiên vào repo.

Thứ tự thử đã định trước: `@nx/maven` trước, vì Maven đã được khoá ở 3.9 từ Task 2 và Spring Boot 4.2.0 đòi Maven từ 3.6.3; tài liệu Nx ghi plugin này còn thử nghiệm. Năm tiêu chí dưới đây phải đạt hết. Không đạt thì chạy lại năm tiêu chí với `@nx/gradle`. Cả hai không đạt thì dùng `project.json` viết tay gọi `mvn` qua `nx:run-commands`, khai phụ thuộc bằng `implicitDependencies`. Phương án nào được dùng cũng phải được chủ dự án duyệt qua trang quyết định 0009.

- [ ] **Step 1: Viết test thất bại**

```java
package dev.walletplatform.smoke;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

class BuildInfoTest {
  @Test
  void reportsTheJavaFeatureVersionTheBuildRequires() {
    assertThat(BuildInfo.requiredJavaFeatureVersion()).isEqualTo(25);
    assertThat(Runtime.version().feature()).isEqualTo(BuildInfo.requiredJavaFeatureVersion());
  }
}
```

- [ ] **Step 2: Viết ba file POM, chạy, thấy thất bại**

Lấy phiên bản mới nhất của `spotless-maven-plugin` từ trang Maven Central của nó và ghi đúng số đó vào POM cha.
Run: `mise exec -- mvn -q -pl libs/java/build-smoke -am test`
Expected: FAIL, không biên dịch được vì thiếu `BuildInfo`.

- [ ] **Step 3: Viết `BuildInfo` với `public static int requiredJavaFeatureVersion()`, chạy, thấy qua**

Run: `mise exec -- mvn -q verify`
Expected: BUILD SUCCESS, 1 test.

- [ ] **Step 4: Chứng minh Spotless bắt được code sai định dạng**

Thêm một dòng thụt lề sai vào `BuildInfo.java`. Run: `mise exec -- mvn -q spotless:check`. Expected: FAIL chỉ đúng file đó. Run: `mise exec -- mvn -q spotless:apply`, rồi `spotless:check`. Expected: PASS.

- [ ] **Step 5: Thêm plugin Nx và chạy năm tiêu chí trên Git Bash**

Run: `mise exec -- pnpm nx add @nx/maven`

| # | Lệnh | Kết quả phải thấy |
| --- | --- | --- |
| 1 | `pnpm nx show projects` | Có `build-smoke` và `platform-parent` cạnh `docs-tools` |
| 2 | `pnpm nx show project build-smoke`, rồi chạy target test mà nó liệt kê | Maven chạy, 1 test qua |
| 3 | Chạy lại đúng lệnh test ở dòng 2 | Kết quả lấy từ cache của Nx |
| 4 | Sửa `BuildInfo.java`, commit; `pnpm nx affected -t <target test ở dòng 2> --base=HEAD~1 --head=HEAD` | Test của `build-smoke` chạy; không có task nào của `docs-tools` |
| 5 | Sửa một file trong `docs/`, commit; cùng lệnh ở dòng 4 | Không có task nào của `build-smoke` chạy |

Mọi lệnh chạy qua `mise exec --`. Dán kết quả từng dòng vào bản ghi đơn vị review.

- [ ] **Step 6: Đưa vào kiểm tra chung và chạy năm tiêu chí trên Linux**

Trong `scripts/check.sh`, đổi bước Nx thành: khi biến `NX_BASE` có giá trị thì chạy `pnpm nx affected -t lint typecheck test`, ngược lại chạy `pnpm nx run-many -t lint typecheck test`. Nếu target test của Maven ở dòng 2 có tên khác `test` thì thêm tên đó vào cả hai lệnh. Thêm bước `mise exec -- mvn -q spotless:check`. Trong `ci.yml`, thêm `nrwl/nx-set-shas@v5` (ghim bằng mã commit) trước bước chạy script.
Run: đẩy nhánh, `gh pr checks --watch`, rồi `gh run view --log` để lấy phần log của bước Nx.
Expected: `check` qua; log cho thấy target test của `build-smoke` chạy trên Linux.

- [ ] **Step 7: Viết hai trang quyết định theo MADR**

`0009-monorepo-tooling-nx.md`: bối cảnh và các phương án (Nx, Turborepo, không dùng công cụ) lấy từ thiết kế mục 7.3.1; mục `### Confirmation` chứa bảng năm tiêu chí với kết quả thật trên Windows và Linux. `0017-java-25-spring-boot-4-maven.md`: Java 25 vì là bản LTS mới nhất của Corretto và Spring Boot 4.2.0 chạy được từ Java 17 đến 27; Maven hay Gradle theo kết quả ở Step 5. Cả hai trang có mục `## More Information` liệt kê nguồn.

- [ ] **Step 8: `pnpm docs:gen`, `bash scripts/check.sh`, commit, mở pull request**

```bash
git commit -m "build: add Java parent POM and wire Maven into Nx"
```

Câu hỏi tự kiểm về: Nx biết dự án nào bị ảnh hưởng bằng cách nào; cache của Nx dựa vào đâu; POM cha giải quyết việc gì; vì sao một plugin còn thử nghiệm vẫn được chấp nhận ở đây.

---

### Task 8: Hướng dẫn cho agent, quy trình làm việc, và các trang quyết định từ thiết kế

**Files:**

- Create: `CLAUDE.md`, `docs/how-to/work-with-the-agent.md`, `docs/architecture/09-decisions/0000-template.md`, mười ba trang quyết định ở bảng dưới, `changes/stage-0/units/08-agent-workflow-adrs.md`

**Interfaces:**

- Produces: số và tên các trang quyết định, là thứ các task và chặng sau dẫn chiếu.

| Số | Tên file | Nguồn trong thiết kế |
| --- | --- | --- |
| 0001 | `record-decisions-with-madr` | mục 9.2 điểm 8 |
| 0002 | `domain-white-label-wallet` | mục 4.2 |
| 0003 | `deep-java-core-thin-satellites` | mục 4.1 |
| 0004 | `local-slices-and-on-demand-aws` | mục 4.3, 7.2 |
| 0005 | `one-money-flow-first` | mục 4.4 |
| 0006 | `two-layer-api-gateway` | mục 6.1 |
| 0007 | `kubernetes-on-ec2-then-eks` | mục 7.2 |
| 0008 | `github-actions-with-jenkins-second-pipeline` | mục 7.3 |
| 0010 | `load-and-contract-testing-tools` | mục 7.6 |
| 0011 | `documentation-structure` | mục 9.1, 9.2 |
| 0013 | `pin-toolchain-with-mise` | Task 2 của kế hoạch này |
| 0015 | `no-scope-cuts-when-late` | mục 4.5, 11.3 |
| 0016 | `tenant-by-subdomain-independent-identities` | mục 6.4 |

Số 0009 và 0017 thuộc Task 7, 0012 thuộc Task 9, 0014 thuộc Task 11.

- [ ] **Step 1: Viết `0000-template.md`** với các tiêu đề của MADR 4.0.0: `## Context and Problem Statement`, `## Decision Drivers`, `## Considered Options`, `## Decision Outcome` (có dòng `Chosen option: "...", because ...`), `### Consequences`, `### Confirmation`, `## Pros and Cons of the Options`, `## More Information`. Phần khai báo: `title`, `status` (`accepted`), `date`, `decision-makers`.

- [ ] **Step 2: Viết mười ba trang quyết định.** Mỗi trang: nội dung lấy từ mục thiết kế tương ứng; phải có ít nhất hai phương án đã xét và lý do loại từng phương án; `## More Information` chép các nguồn liên quan từ thiết kế mục 16. Trang 0013 ghi nguồn tài liệu mise và kết quả thật của Task 2.

- [ ] **Step 3: Viết `CLAUDE.md`** gồm: sản phẩm trong ba câu; mọi dòng của phần Global Constraints trong kế hoạch này; các lệnh (`bash scripts/check.sh`, `pnpm docs:gen`, `pnpm docs:check`); bản đồ thư mục; quy trình một đơn vị review; ba giới hạn của agent ở thiết kế mục 10.3; bốn điều cấm về tiền thật, dữ liệu thật, mạo danh và tự nhận có giấy phép ở thiết kế mục 2.3.

- [ ] **Step 4: Viết `docs/how-to/work-with-the-agent.md`**: vòng đời một chặng (trao đổi, thiết kế, kế hoạch, xây, review); một đơn vị review gồm gì và khi nào xong (thiết kế mục 10.1); cách chủ dự án review một pull request; cách ghi số giờ; một ví dụ thật lấy từ đơn vị 04.

- [ ] **Step 5: Kiểm tra**

Run: `mise exec -- pnpm docs:gen && bash scripts/check.sh`
Expected: thoát mã 0; `docs/architecture/09-decisions/README.md` liệt kê đủ các trang.
Run: `grep -L "## Considered Options" docs/architecture/09-decisions/0*.md`
Expected: không in file nào.

- [ ] **Step 6: Commit, mở pull request**

```bash
git commit -m "docs: add agent guide, workflow and decision records from the design"
```

Câu hỏi tự kiểm về: chọn ba trang quyết định bất kỳ, nêu phương án bị loại và lý do; một đơn vị review xong khi nào.

---

### Task 9: PRD, bảng thuật ngữ, bản đồ miền nghiệp vụ

**Files:**

- Create: `docs/features/prd.md`, `docs/architecture/12-glossary.md`, `docs/architecture/context-map.md`, `docs/architecture/09-decisions/0012-diagram-tooling.md`, `changes/stage-0/units/09-prd-glossary-context-map.md`
- Modify: `docs/features/internal-transfer/README.md` (điền tiêu chí hoàn thành)

- [ ] **Step 1: Viết `docs/features/prd.md`** (phiên bản 1) theo thứ tự: vấn đề và người dùng (thiết kế mục 5.1); 11 năng lực, mỗi năng lực liên kết tới thư mục tính năng của nó; ba nấc đưa vào dùng thật (mục 5.3); ngoài phạm vi và điều không được làm (mục 2.2, 2.3); yêu cầu xuyên suốt (mục 6.6). Riêng chuyển tiền nội bộ viết đủ câu chuyện người dùng và tiêu chí chấp nhận, lấy từ "Tiêu chí xong" của thiết kế mục 12.2.

- [ ] **Step 2: Điền `docs/features/internal-transfer/README.md`** với danh sách tiêu chí hoàn thành dạng ô đánh dấu, từng dòng khớp một tiêu chí ở Step 1.

- [ ] **Step 3: Viết `docs/architecture/12-glossary.md`** dạng bảng (thuật ngữ tiếng Việt, tiếng Anh dùng trong code, định nghĩa một câu) cho ít nhất: tenant, ví, sổ cái, bút toán kép, bút toán đảo, giữ tiền, hạn mức, khoá chống trùng, outbox, saga, bù trừ, đối soát, bộ giả lập, mạng chuyển mạch, merchant, eKYC, lát, chặng, đơn vị review, nấc.

- [ ] **Step 4: Viết `0012-diagram-tooling.md`.** Ghi các công cụ ở thiết kế mục 9.3 và quyết định cho bản đồ miền nghiệp vụ: dùng sơ đồ luồng Mermaid có nhãn quan hệ, vì thiết kế giới hạn ba chặng đầu ở Mermaid, Structurizr và tbls. Phương án đã xét: Context Mapper (ngôn ngữ riêng cho bản đồ ngữ cảnh, chạy dưới dạng plugin Eclipse hoặc tiện ích VS Code, sinh ảnh qua Graphviz). Nguồn: <https://contextmapper.org/docs/home/> và <https://contextmapper.org/docs/context-map-generator> .

- [ ] **Step 5: Viết `docs/architecture/context-map.md`** với một sơ đồ Mermaid và một bảng. Chín ngữ cảnh: Cổng và biên; Định danh (Keycloak); Ví và sổ cái (lõi); Điều phối thanh toán (lõi); Cho vay; Thông báo; Kết nối ngân hàng; Quản trị tenant, merchant và đối soát; Mở tài khoản, eKYC và rủi ro. Quan hệ phải thể hiện: Điều phối thanh toán là bên dùng của Ví và sổ cái; Kết nối ngân hàng là lớp chống nhiễm giữa hệ thống và mạng chuyển mạch; Thông báo chỉ nghe sự kiện theo lược đồ đã công bố; Định danh là dịch vụ mở cho mọi ngữ cảnh. Bảng ghi mỗi ngữ cảnh ứng với service nào ở thiết kế mục 6.1 và thuộc loại lõi, hỗ trợ hay dùng sẵn.

- [ ] **Step 6: Kiểm tra sơ đồ hiển thị được**

Run: `mise exec -- pnpm docs:gen && bash scripts/check.sh`
Expected: thoát mã 0.
Mở pull request và xem `context-map.md` trên GitHub; chụp ảnh sơ đồ đã hiển thị, đính vào pull request.

- [ ] **Step 7: Commit**

```bash
git commit -m "docs: add PRD v1, glossary and context map"
```

Câu hỏi tự kiểm về: vì sao Ví và sổ cái là lõi còn Thông báo thì không; lớp chống nhiễm là gì; tiêu chí chấp nhận của chuyển tiền nội bộ.

---

### Task 10: Tài liệu kiến trúc mục 1 đến 4 và sơ đồ C4

**Files:**

- Create: `docs/architecture/01-introduction-and-goals.md`, `02-architecture-constraints.md`, `03-context-and-scope.md`, `04-solution-strategy.md`, `06-runtime-view/README.md` (trang giữ chỗ có `title`), `docs/architecture/workspace.dsl`, `docs/architecture/c4-views.md` (sinh), `scripts/c4.sh`, `changes/stage-0/units/10-arc42-c4.md`
- Modify: `scripts/check.sh` (thêm `bash scripts/c4.sh check`)

**Interfaces:**

- Produces: `bash scripts/c4.sh validate` (kiểm tra DSL), `bash scripts/c4.sh export` (ghi `docs/architecture/c4-views.md`), `bash scripts/c4.sh check` (validate, export ra thư mục tạm, thoát mã 1 nếu khác file đã commit). Khoá view: `SystemContext`, `Containers`.

- [ ] **Step 1: Viết `scripts/c4.sh` phần `validate`**

```bash
# Git Bash rewrites /usr/... arguments unless path conversion is disabled.
MSYS_NO_PATHCONV=1 docker run --rm \
  -v "$(cd docs/architecture && pwd -W 2>/dev/null || pwd):/usr/local/structurizr" \
  structurizr/structurizr:2026.09.19-noble validate -workspace workspace.dsl
```

- [ ] **Step 2: Chạy khi chưa có workspace, thấy thất bại**

Run: `bash scripts/c4.sh validate`
Expected: FAIL, không tìm thấy `workspace.dsl`.

- [ ] **Step 3: Viết `docs/architecture/workspace.dsl`**

Một `softwareSystem` tên `Wallet Platform`. Người: bốn vai ở thiết kế mục 5.1 (vận hành nền tảng, nhân viên tenant, người dùng ví, merchant) và bên thứ ba. Hệ thống ngoài: mạng chuyển mạch và ngân hàng (bộ giả lập), nhà cung cấp eKYC (bộ giả lập), nhà cung cấp thanh toán (sandbox), API mô hình ngôn ngữ, dịch vụ email. Container: 9 service, 4 ứng dụng giao diện, Keycloak, Kafka, Axon Server, Redis, và từng cơ sở dữ liệu, đúng bảng ở thiết kế mục 6.1; mỗi container ghi công nghệ. Quan hệ ghi giao thức theo thiết kế mục 6.2. Hai view: `systemContext` khoá `SystemContext`, `container` khoá `Containers`, đều `include *` và `autoLayout`.

- [ ] **Step 4: Chạy, thấy qua**

Run: `bash scripts/c4.sh validate`
Expected: thoát mã 0.

- [ ] **Step 5: Chứng minh kiểm tra bắt được DSL sai**

Đổi tên một định danh đang được tham chiếu, chạy `bash scripts/c4.sh validate`. Expected: FAIL nêu định danh đó. Hoàn lại.

- [ ] **Step 6: Viết phần `export` và `check`**

`export` chạy `export -workspace workspace.dsl -format mermaid -output <thư mục tạm>`, rồi ghép các file xuất ra thành `docs/architecture/c4-views.md`: dòng đầu là `<!-- GENERATED by scripts/c4.sh. Do not edit. -->`, phần khai báo `title: Sơ đồ C4`, mỗi view một tiêu đề cấp hai và một khối mã `mermaid`, xếp theo khoá view.

Run: `bash scripts/c4.sh export` hai lần liên tiếp, rồi `git diff --stat docs/architecture/c4-views.md` sau lần hai.
Expected: lần hai không tạo khác biệt. Nếu có khác biệt, dừng và báo, vì kiểm tra lệch sẽ không dùng được.
Run: `bash scripts/c4.sh check`
Expected: thoát mã 0.

- [ ] **Step 7: Viết bốn trang arc42**

`01-introduction-and-goals.md`: mục tiêu, ba mục tiêu chất lượng hàng đầu (đúng đắn của tiền, cô lập tenant, quan sát được), các bên liên quan; nguồn là thiết kế mục 1 và 2. `02-architecture-constraints.md`: bảng ràng buộc ở thiết kế mục 3 và bối cảnh pháp lý mục 3.1. `03-context-and-scope.md`: liên kết tới view `SystemContext` trong `c4-views.md` và bảng giao diện với từng hệ thống ngoài. `04-solution-strategy.md`: mỗi quyết định nền một dòng, liên kết tới trang quyết định của nó ở Task 7 và Task 8.

- [ ] **Step 8: Kiểm tra toàn bộ trên máy và trên CI**

Run: `mise exec -- pnpm docs:gen && bash scripts/check.sh`
Expected: thoát mã 0.
Đẩy nhánh, `gh pr checks --watch`. Expected: `check` qua, nghĩa là `c4.sh check` cho cùng kết quả trên Linux. Xem `c4-views.md` trên GitHub, chụp ảnh hai sơ đồ đã hiển thị, đính vào pull request.

- [ ] **Step 9: Commit**

```bash
git commit -m "docs: add arc42 sections 1-4 and C4 context and container views"
```

Câu hỏi tự kiểm về: bốn mức của C4 và hai mức đã vẽ; đi theo sơ đồ container, một lệnh chuyển tiền nội bộ đi qua những đâu; vì sao sơ đồ được sinh từ DSL chứ không vẽ tay.

---

### Task 11: Chọn công cụ và dựng trang tài liệu

**Files:**

- Create: `apps/docs-site/` (cấu hình của công cụ được chọn), `docs/architecture/09-decisions/0014-docs-site-tool.md`, `changes/stage-0/units/11-docs-site.md`
- Modify: `scripts/check.sh` (thêm bước build trang)

Hai ứng viên đã tra tài liệu (Material for MkDocs đã bị loại ở thiết kế mục 9.2; Starlight bị loại vì tài liệu của nó chỉ nêu nội dung nằm trong `src/content/docs/` của chính trang):

| | Docusaurus 3.10 | VitePress 1.6.4 |
| --- | --- | --- |
| Đọc markdown từ thư mục ngoài | Tuỳ chọn `path` của plugin tài liệu | Tuỳ chọn `srcDir` |
| Tìm kiếm tại chỗ | Chỉ có plugin cộng đồng; chính thức là Algolia DocSearch | Có sẵn (`search.provider: 'local'`) |
| Mermaid | Plugin chính thức `@docusaurus/theme-mermaid` | Plugin cộng đồng `vitepress-plugin-mermaid` |
| Rủi ro đã biết | File `.md` mặc định được đọc như MDX; chế độ CommonMark (`markdown.format: 'detect'`) còn thử nghiệm | Biểu thức `{{ }}` trong markdown bị Vue đánh giá |

Năm tiêu chí, kiểm trên chính thư mục `docs/` của repo:

1. Build thành công từ `docs/` mà không chuyển hay sửa file nào trong đó.
2. `docs/architecture/c4-views.md` hiển thị hai sơ đồ Mermaid.
3. Tìm `sổ cái` và `đối soát` (có dấu) ra đúng trang.
4. Các trang có trường khai báo riêng (`tier`, `build_status`) và có ký tự `<`, `{` trong thân vẫn build được.
5. Thanh bên hiện theo cấu trúc thư mục, dùng `title` trong phần khai báo.

Luật chọn: ứng viên đạt cả năm thì được chọn. Nếu cả hai đều đạt, chọn Docusaurus, vì Mermaid có ở mọi trang kiến trúc và được plugin chính thức lo, còn tìm kiếm có đường lui chính thức là DocSearch. Nếu không ứng viên nào đạt, dừng và báo.

- [ ] **Step 1: Dựng thử từng ứng viên trong thư mục tạm ngoài repo** và chạy năm tiêu chí; ghi kết quả đạt hay không đạt kèm lệnh và ảnh chụp cho từng ô.

- [ ] **Step 2: Viết `0014-docs-site-tool.md`** với bảng kết quả thật ở Step 1 trong mục `### Confirmation` và nguồn tài liệu của cả hai công cụ.

- [ ] **Step 3: Dựng `apps/docs-site/` bằng công cụ được chọn**, có script `build` trong `package.json` để Nx nhận ra; cấu hình trỏ tới `../../docs`.

- [ ] **Step 4: Thêm bước `mise exec -- pnpm nx build docs-site` vào `scripts/check.sh`, chạy**

Run: `bash scripts/check.sh`
Expected: thoát mã 0, thư mục build của trang được tạo.

- [ ] **Step 5: Commit, mở pull request, xem `check` qua trên Linux**

```bash
git commit -m "docs: add documentation site built from the docs folder"
```

Việc đưa trang lên S3 và CloudFront thuộc chặng 4 (thiết kế mục 7.2).

Câu hỏi tự kiểm về: vì sao chọn công cụ này; tiêu chí nào ứng viên kia không đạt.

---

### Task 12: Đóng chặng 0 và chuẩn bị chặng 1

**Files:**

- Create: `changes/stage-0/stage-record.md`, các trang quyết định cho chặng 1 (đánh số tiếp từ 0018), `changes/stage-1/plan.md`, `changes/stage-0/units/12-close-stage.md`

- [ ] **Step 1: Kiểm tra tiêu chí xong của chặng 0 trên bản clone mới**

Run: `git clone https://github.com/<owner>/wallet-platform.git "<thư mục tạm>/wp-fresh" && cd "<thư mục tạm>/wp-fresh" && bash scripts/check.sh`
Expected: thoát mã 0. Dán toàn bộ các dòng `==` và mã thoát vào bản ghi.

- [ ] **Step 2: Kiểm tra `STATUS.md` phủ đủ yêu cầu gốc**

Đối chiếu bảng đã lập ở Task 6 Step 6 với `docs/STATUS.md` hiện tại. Expected: không mục nào của `raw-expectiation.txt` thiếu slug.

- [ ] **Step 3: Viết `changes/stage-0/stage-record.md`**

Bảng mỗi đơn vị review một dòng: số giờ review thật, kết quả tự kiểm, liên kết pull request. Tổng số giờ, số tuần thật, số tuần lệch so với 1 tuần kế hoạch, và ngày kết thúc dự kiến mới của cả dự án (thiết kế mục 11.3). Dung lượng ổ đĩa đo lại bằng lệnh ở Task 1 Step 1.

- [ ] **Step 4: Tra cứu và viết trang quyết định cho các lựa chọn thiết kế để lại cho chặng 1**

Mỗi lựa chọn một trang MADR, có ít nhất hai phương án và nguồn tài liệu chính thức: mô hình tenant trong Keycloak (một realm dùng tính năng tổ chức, hay mỗi tenant một realm); định dạng lược đồ sự kiện và schema registry (Confluent hay Apicurio) cùng chế độ tương thích; bản phân phối K8s gọn nhẹ dùng cả trên máy và trên EC2; bản cài Gateway API cho lớp biên; Terraform hay OpenTofu; bảng giá AWS mỗi giờ cho buổi dựng ở vùng Singapore theo bảng giá hiện hành.

- [ ] **Step 5: Viết kế hoạch chặng 1**

Dùng skill `superpowers:writing-plans` với thiết kế mục 12.2, các trang quyết định ở Step 4 và kết quả Task 7. Lưu vào `changes/stage-1/plan.md`.

- [ ] **Step 6: Commit, mở pull request, chờ chủ dự án duyệt kế hoạch chặng 1**

```bash
git commit -m "docs: close stage 0 and add stage 1 decisions and plan"
```

---

## Phụ lục A: danh sách trang đăng ký

Ghi chú sau Task 6: Task 6 đăng ký 111 trang kiến thức và 122 trang tổng cộng, tức thêm `code-review` (nhóm `process`) vào 110 trang của danh sách dưới đây; lý do ở [bản ghi đơn vị 06](units/06-register-topics.md). Các con số 110 và 121 trong kế hoạch này giữ nguyên như lúc viết.

Cột "Chặng" là chặng đầu tiên chạm tới mục đó. Mức theo thiết kế mục 8; mục thiết kế không xếp sẵn thì người viết kế hoạch xếp. Thiết kế nói "khoảng 12 nhóm"; danh sách này dùng 15 nhóm.

### Trang kiến thức (`docs/topics/<nhóm>/<slug>.md`), 110 trang

| Nhóm | slug (mức, chặng) |
| --- | --- |
| `architecture` | `system-design` (deep, 0); `microservices-vs-monolith` (explain, 0); `production-ready-architecture` (deep, 1); `api-gateway` (deep, 1); `rest-api` (deep, 1); `ddd` (deep, 0); `event-sourcing-cqrs` (deep, 3); `saga` (deep, 3); `multi-tenant` (deep, 1); `saas` (deep, 6); `communication-protocols` (deep, 3) |
| `distributed-systems` | `distributed-systems` (deep, 1); `cap-theorem` (explain, 2); `consensus` (explain, 3); `eventual-consistency` (deep, 1); `consistent-hashing` (thin, 2); `replication` (deep, 2); `sharding` (thin, 2); `circuit-breaker-retry-timeout` (deep, 3); `load-balancing` (deep, 4); `horizontal-scaling` (deep, 4); `high-availability-fault-tolerance` (deep, 3) |
| `backend-java` | `java-spring-boot` (deep, 1); `axon-framework` (deep, 3); `axon-server` (deep, 3); `performance-and-troubleshooting` (deep, 2) |
| `backend-polyglot` | `nestjs` (thin, 1); `dotnet` (thin, 6); `go` (thin, 3); `python` (thin, 5); `graphql` (thin, 6); `grpc` (deep, 3); `tcp` (thin, 3); `grpc-js` (thin, 6); `kafkajs` (thin, 1); `llm-integration` (thin, 5) |
| `data` | `postgresql` (deep, 1); `mysql` (thin, 6); `mongodb` (thin, 1); `oracle` (thin, 7); `redis` (deep, 2); `indexing` (deep, 2); `acid-transactions` (deep, 1); `concurrency-control` (deep, 2); `query-optimization` (deep, 2) |
| `messaging` | `kafka` (deep, 1); `rabbitmq` (thin, 5); `event-driven-design` (deep, 1) |
| `identity-security` | `keycloak` (deep, 1); `oauth2-oidc` (deep, 1); `sso` (deep, 6); `roles-and-permissions` (deep, 2); `security-best-practices` (deep, 4) |
| `frontend` | `nextjs` (thin, 1); `react` (thin, 6); `vue` (thin, 6); `angular` (thin, 6); `micro-frontend` (thin, 6) |
| `platform` | `kubernetes` (deep, 1); `helm` (deep, 1); `argocd` (deep, 4); `eks` (deep, 4); `linux-server` (thin, 1); `nginx` (thin, 1) |
| `cicd` | `cicd-pipelines` (deep, 0); `github-actions` (deep, 0); `jenkins` (deep, 4); `gitleaks` (deep, 0); `trivy` (deep, 1); `sonarqube` (deep, 4) |
| `observability` | `observability-three-pillars` (deep, 1); `opentelemetry` (deep, 1); `opentelemetry-node-sdk` (thin, 1); `prometheus` (deep, 1); `grafana` (deep, 1); `loki` (deep, 1); `tempo` (deep, 1); `log-shipping-alloy` (thin, 1) |
| `aws-iac` | `terraform` (deep, 1); `terragrunt` (thin, 4); `aws-ec2-ebs-elastic-ip` (thin, 1); `aws-vpc-security-group` (thin, 1); `aws-s3-cloudfront` (thin, 4); `aws-ecr` (thin, 1); `aws-alb` (thin, 4); `aws-route53` (thin, 1); `aws-cloudwatch` (thin, 4); `aws-systems-manager` (thin, 1); `aws-lambda` (thin, 1); `aws-ses` (thin, 5); `aws-cost-management` (thin, 1) |
| `testing` | `tdd` (deep, 0); `unit-testing` (deep, 1); `integration-testing` (deep, 1); `contract-testing` (deep, 1); `e2e-testing-playwright` (deep, 1); `load-testing-k6` (deep, 2) |
| `fintech` | `e-wallet` (deep, 1); `payment-platform` (deep, 3); `interbank-transfer-napas` (deep, 3); `citad` (explain, 3); `qr-payment` (thin, 6); `ekyc` (thin, 5); `digital-lending` (thin, 7); `open-banking` (thin, 7); `push-notification` (thin, 5) |
| `process` | `sdlc` (explain, 0); `monorepo-nx` (deep, 0); `agentic-workflow` (deep, 0); `technical-specs-and-decision-records` (deep, 0) |

### Lab (`docs/labs/<slug>.md`), 11 trang

| slug | Nhóm | Chặng |
| --- | --- | --- |
| `circleci` | `cicd` | 4 |
| `elk` | `observability` | 4 |
| `datadog` | `observability` | 4 |
| `podman` | `platform` | 4 |
| `openshift` | `platform` | 4 |
| `red-hat-ubi` | `platform` | 4 |
| `cloudformation` | `aws-iac` | 4 |
| `cypress` | `testing` | 6 |
| `selenium` | `testing` | 6 |
| `turborepo` | `process` | 6 |
| `apisix` | `architecture` | 7 |

## Phụ lục B: nguồn đã tra cho kế hoạch này (ngày 2026-12-11)

| Điều dùng trong kế hoạch | Nguồn |
| --- | --- |
| Nx 24.1.1; `nx init`; `nrwl/nx-set-shas@v5`; `actions/checkout@v7` | <https://registry.npmjs.org/nx/latest> ; <https://nx.dev/docs/getting-started/installation> ; <https://nx.dev/docs/features/ci-features/affected> |
| `@nx/maven` còn thử nghiệm, cần Java từ 17 và Maven từ 3.6.0; lệnh `nx add @nx/maven` | <https://nx.dev/docs/technologies/java/maven/introduction> ; <https://nx.dev/docs/technologies/java/introduction> |
| Spring Boot 4.2.0, Java 17 đến 27, Maven từ 3.6.3 | <https://docs.spring.io/spring-boot/system-requirements.html> |
| Corretto 25 là bản LTS | <https://docs.aws.amazon.com/corretto/latest/corretto-25-ug/what-is-corretto-25.html> |
| mise: cài trên Windows, `mise exec`, `mise use --pin`, `mise.lock`, `MISE_DATA_DIR`, `jdx/mise-action@v5` | <https://mise.jdx.dev/installing-mise.html> ; <https://mise.jdx.dev/cli/exec.html> ; <https://mise.jdx.dev/dev-tools/mise-lock.html> ; <https://mise.jdx.dev/continuous-integration.html> ; <https://mise.jdx.dev/lang/java.html> |
| lefthook với pnpm và commitlint | <https://lefthook.dev/installation/node/> ; <https://lefthook.dev/examples/commitlint/> ; <https://commitlint.js.org/guides/getting-started.html> |
| gitleaks-action v3, tài khoản cá nhân không cần khoá giấy phép | <https://github.com/gitleaks/gitleaks-action> |
| lychee: `--offline`, `--root-dir`, action v2 | <https://lychee.cli.rs/guides/cli/> ; <https://github.com/lycheeverse/lychee-action> |
| Bảo vệ nhánh có trên repo công khai của GitHub Free; nội dung lệnh PUT | <https://docs.github.com/en/rest/branches/branch-protection> |
| `gh repo create --public --source --remote --push`; `gh pr checks --watch`; `gh run view --log`; chỗ giữ `{owner}` và `{repo}` của `gh api` | `--help` của gh 2.103.3 chạy trên máy ngày 2026-12-11 |
| Structurizr 2026.09.19: image, `validate`, `export -format mermaid`, từ khoá DSL | <https://docs.structurizr.com/binaries> ; <https://docs.structurizr.com/validate> ; <https://docs.structurizr.com/export> ; <https://docs.structurizr.com/dsl/language> |
| MADR 4.0.0 và các tiêu đề của mẫu | <https://adr.github.io/madr/> |
| Docusaurus 3.10 và VitePress 1.6.4 | <https://docusaurus.io/docs/api/plugins/@docusaurus/plugin-content-docs> ; <https://docusaurus.io/docs/markdown-features/diagrams> ; <https://docusaurus.io/docs/search> ; <https://docusaurus.io/docs/markdown-features> ; <https://vitepress.dev/reference/site-config> ; <https://vitepress.dev/reference/default-theme-search> ; <https://github.com/emersonbottero/vitepress-plugin-mermaid> ; <https://starlight.astro.build/manual-setup/> |
| Context Mapper | <https://contextmapper.org/docs/home/> |

Ba điều đã tìm mà không xác nhận được, nên kế hoạch có bước kiểm tra thay vì khẳng định: tên của `pnpm`, `maven`, `gitleaks`, `lychee` trong registry của mise (Task 2 Step 1); lệnh con của gitleaks để quét phần đã stage (Task 2 Step 9); `@nx/maven` có chạy được trên Windows với Git Bash không (Task 7 Step 5).
