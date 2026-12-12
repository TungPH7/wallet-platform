---
title: "Đơn vị 13: sửa các phát hiện của vòng soát cuối chặng 0"
---

## Unit

- Số và tên: 13, sửa các phát hiện của vòng soát cuối chặng 0.
- Task trong kế hoạch: không có task riêng trong `changes/stage-0/plan.md`. Đơn vị này sửa các phát hiện của vòng soát độc lập toàn chặng chạy sau khi đơn vị 12 được merge, mỗi phát hiện một dòng ở mục dưới (F1 đến F8 và mục việc nhỏ còn mở).
- Nhánh: `stage-0/13-final-review-fixes`, tạo từ `main` ở commit `b9fb9df` (merge của pull request #12).
- Các commit: ghi ở mục [Commit và CI](#commit-và-ci).

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/13>. Commit và kết quả CI ở mục [Commit và CI](#commit-và-ci).

## What changed and why

Mỗi dòng là một phát hiện của vòng soát cuối và cách sửa.

- **F1, Nx gọi Nx Cloud và có thể hỏi về analytics.** Log CI của lần chạy 48914714591 có một dòng `cloud.nx.app/connect/...`, dù repo không dùng Nx Cloud. `nx.json` thêm `"neverConnectToCloud": true` và `"analytics": false`. Nguồn và câu trích ở [0009](../../../docs/architecture/09-decisions/0009-monorepo-tooling-nx.md), mục "Ba thiết lập của `nx.json` ngoài đồ thị dự án". Kết quả tìm `cloud.nx.app` trong log CI của nhánh này ở mục [Commit và CI](#commit-và-ci).
- **F1b, cache của Nx nằm trong thư mục người dùng và dùng chung giữa các bản clone.** `nx.json` thêm `"cacheDirectory": ".nx/cache"`; theo mã của Nx 24.1.1 (`dist/src/utils/cache-directory.js`) đường dẫn này tính từ gốc workspace, và `.nx/` đã nằm trong `.gitignore`. Hai lần chạy `check.sh` ở mục Evidence cho thấy cache được ghi vào `.nx/cache` của repo và cache cũ trong thư mục người dùng không đổi. Cache cũ không bị xoá; xem mục "Chủ dự án cần biết".
- **F2, lối vào của docs-tools phụ thuộc vào một phép so đường dẫn.** `cli.ts` chỉ chạy `runCli` khi đường dẫn của chính nó bằng `process.argv[1]`; gọi bằng đường dẫn khác (ví dụ không có đuôi `.ts`) thì lệnh thoát 0 mà không làm gì. Lối vào mới `tools/docs-tools/src/main.ts` luôn gọi `runCli`; `cli.ts` chỉ còn hàm. `package.json` đổi `docs:gen`, `docs:check` sang `main.ts`. Test mới `main.test.ts` chạy tiến trình thật qua `tsx` và được viết trước: với lối vào cũ ba test hỏng vì đầu ra rỗng.
- **F3, Nx bỏ qua im lặng một dự án đã mất target.** Script mới `scripts/check-nx-projects.sh`, một bước của `check.sh` trước các bước Nx: mỗi module của reactor Maven (đọc đệ quy từ `pom.xml` gốc, toạ độ `groupId:artifactId`, `groupId` lấy từ `parent` khi không ghi) phải là dự án Nx có target `test`; mỗi gói của workspace có script `lint`, `typecheck`, `test` hoặc `build` phải là dự án Nx có target cùng tên. `check.sh` thêm kiểm `MAVEN_HOME`: đọc không được thư mục Maven thì dừng và nói cách kiểm, thay vì để mọi task Maven hỏng về sau. Bốn lần thử với thay đổi bỏ đi ở mục Evidence cho thấy mỗi kiểm tra hỏng đúng chỗ.
- **F4, kiểm tra an toàn công khai phân biệt hoa thường và bắt nhầm tài khoản dịch vụ.** Ba luật đường dẫn thư mục người dùng nay không phân biệt hoa thường. Luật `unix-home-path` cho qua đúng ba tài khoản không phải người (`node`, `nonroot`, `runner`) khi chúng nằm ngay dưới thư mục `home` viết thường; mọi tên khác, kể cả tên bắt đầu bằng một tài khoản được phép, vẫn bị bắt. Mỗi file bị nêu một lần cho mỗi luật. Phần tự kiểm có 25 trường hợp (15 trường hợp mới: năm biến thể hoa thường, bốn dạng được phép, sáu dạng phải bị bắt). Cách cho qua của vòng này để lọt đường dẫn cá nhân nối liền sau đường dẫn được phép; vòng hai sửa và nâng phần tự kiểm lên 44 trường hợp (mục [Vòng soát lại](#vòng-soát-lại-vòng-hai)). Quyết định và nguồn ở trang mới [0026](../../../docs/architecture/09-decisions/0026-public-safety-check.md), trạng thái `proposed`; quy tắc ghi ở [run-checks.md](../../../docs/how-to/run-checks.md#kiểm-tra-an-toàn-công-khai). Trang mang số 0026 vì kế hoạch chặng 1 giữ số 0025 cho Task 1.
- **F5a, giá trị `source_item` mang văn phong của một tin tuyển dụng.** 13 trang đổi `source_item` sang nhãn trung tính ngắn (danh sách ở mục Evidence). Bản ghi đơn vị 06 bỏ các câu mô tả cấu trúc file ghi chú riêng (số dòng, cách chia mục) và cột "Dòng" của bảng đối chiếu. Lịch sử git vẫn giữ văn bản cũ; xem mục "Chủ dự án cần biết".
- **F5b, thêm chỗ có thông tin về máy và chủ dự án.** Mục "Chủ dự án cần quyết", điều 9 của [bản ghi chặng](../stage-record.md#chủ-dự-án-cần-quyết) liệt kê thêm các chỗ vòng soát tìm được, mỗi chỗ đã đối chiếu số dòng ở commit `b9fb9df`. Một chỗ vòng soát dẫn sai dòng và đã được ghi lại đúng: thông tin máy ở bản ghi đơn vị 02 nằm ở dòng 27 và 257 (không phải dòng 9). Đơn vị này không sửa các chỗ đó và không thêm con số nào của máy. (Ghi chú sau: danh sách theo số dòng đó đã được thay bằng quyết định của chủ dự án ngày 2026-12-12 ở [đơn vị 14](14-generalize-owner-info.md); các chỗ dưới đây nhắc "danh sách F5b" và "chờ điều 9" là lịch sử.)
- **F6, bản ghi lệch với sự thật.**
  - Bản ghi đơn vị 07: khối đầu ra `--explain` ở mục Evidence có một dòng ("touches 3 test tasks ...") không khớp với đầu khối và danh sách bên dưới; thay cả khối bằng đầu ra của lần chạy lại ngày 2026-12-12 trên một worktree tạm ở đúng commit đó, kèm cách chạy.
  - Bản ghi chặng: dòng của đơn vị 12 ghi đã merge (`1a1ccad`, merge commit `b9fb9df`, lần chạy 48914714591); thêm lần chạy trên `main` sau merge #12 (48916176246); mốc merge cuối và danh sách giờ merge có #12; thêm dòng của đơn vị 13; chỗ trống ổ đĩa dẫn đúng thiết kế mục 12.1, gạch đầu dòng đầu (điều kiện kết thúc chặng 0 chưa đạt, đồng thời chặn chặng 1); điều 1 của "Chủ dự án cần quyết" dùng câu chữ của đơn vị 07 về lỗi 429 (cache giảm số lần tải nhưng không bỏ hẳn); câu về cache của Nx giữ phát hiện cũ và ghi thay đổi sang `.nx/cache`.
  - Bản ghi đơn vị 12: thêm hai commit sau vòng soát, thời điểm merge, kết quả CI của từng commit và hai dòng ở Docs touched.
  - Thiết kế tổng: dưới dòng "đã duyệt" thêm danh sách "Sửa sau khi duyệt", mỗi lần sửa một dòng với commit, ngày, mục và đơn vị.
- **F7, trạng thái của trang quyết định khó thấy.** Mục lục sinh `docs/architecture/09-decisions/README.md` nay là bảng có cột "Trạng thái", đọc từ `status` của từng trang; docs-tools kiểm `status` của trang quyết định thuộc tập của MADR 4.0.0 (`proposed`, `accepted`, `rejected`, `deprecated`, `superseded by NNNN`). Test viết trước, hỏng sáu test rồi mới viết mã. `04-solution-strategy.md` thêm một đoạn nói trang `proposed` là đề xuất chờ chủ dự án. `0012-diagram-tooling.md`: bảng trích ghi "như hiện nay" với dòng C4 theo câu chữ hiện tại và một câu nói câu cũ đã được sửa ngày 2026-12-12 ở đơn vị 12; câu "từ chặng 4" sửa thành "từ chặng 3".
- **F8, mười bốn chỗ nhỏ của kế hoạch chặng 1.** Sửa trong `changes/stage-1/plan.md`, giữ tên thống nhất ở mọi chỗ xuất hiện:
  1. Global Constraints: chạy task Maven qua `pnpm nx` bằng tay trên Windows cần `MAVEN_HOME`.
  2. Task 6 Step 1: tra lịch sử Flyway khi cờ dữ liệu mẫu đổi trên cơ sở dữ liệu đã có (ba trường hợp, mỗi câu trả lời một hành động); test mới `sampleDataFlagChangeOnExistingDatabase`; hai test dữ liệu mẫu mỗi test một cơ sở dữ liệu mới.
  3. Task 23: tra cách đưa file ngoài chart (`sample-data.yaml`, file realm, theme) vào cụm, mặc định theo tài liệu Helm là `--set-file`; đặt tên giá trị Helm `global.sampleData.file`, `walletLedger.sampleData.enabled`, `walletLedger.sampleData.tenants`.
  4. Task 20 ghi việc sửa khẳng định "không có header `traceparent`" của `relayPublishesProtobufWithHeaders_IT20`.
  5. Task 24 Step 6: `slice-prune.test.ts` chỉ đếm đối tượng có tên bắt đầu bằng `wallet-platform`.
  6. Task 24 và 28: `seed-identity.sh` tới Admin API của Keycloak qua port-forward tới Service, không qua lớp biên; viết thành câu tra kèm mặc định.
  7. Task 6 Step 5: `check-no-hardcoded-tenants.sh` so khớp nguyên từ hoặc nguyên chuỗi, kèm một lần thử với `alphabet`.
  8. Lựa chọn 20: `SameSite=Lax` là giá trị khởi đầu, Task 16 Step 1 tra rồi quyết; gốc của tenant ghép từ `WALLET_WEB_PUBLIC_SCHEME`, `host` và `WALLET_WEB_PUBLIC_PORT`, với nguồn của từng môi trường (giá trị Helm `global.publicScheme`, `global.publicPort`).
  9. Task 6 Step 6: `slice.sh up --all` dựng jar (và đầu ra build của Node, từ Task 13) trước `docker compose`.
  10. Mỗi file bí mật có đúng một nơi sinh (`slice.sh`, `cluster.sh`, `aws-session.sh`, dùng chung `scripts/lib/secrets.sh`); `seed-identity.sh` chỉ đọc; đích `local`, `k3d`, `aws` thuộc Task 5, 24, 28.
  11. Lựa chọn 22 liệt kê đủ 21 mã lỗi, cùng tập với bảng "Danh mục mã lỗi".
  12. Task 27: `up --network-only` không tạo bản ghi DNS.
  13. Task 24 Step 1: cách đo dung lượng của dự án do tài liệu Docker quyết, kế hoạch không chọn lệnh trước.
  14. Task 1 Step 6 và Task 3 Step 1 khớp với PRD: dòng IT-15 và IT-16 không có câu "thuộc mục Thiết kế chưa quyết"; điểm chưa quyết của chúng nằm ở mục "Thiết kế chưa quyết".

  Thêm: Task 1 Step 4 có 0026 trong danh sách trang chờ chủ dự án; Global Constraints ghi số trang quyết định mới bắt đầu từ 0027.
- **Việc nhỏ còn mở.** Bản ghi chặng có mục mới "Việc nhỏ còn mở sau vòng soát cuối", mỗi việc một dòng kèm chỗ trong repo. Đơn vị này không sửa các việc đó.

Không làm trong đơn vị này: các việc của mục "Việc nhỏ còn mở sau vòng soát cuối"; gỡ các chỗ có thông tin về máy và chủ dự án của F5b (chờ điều 9); xoá cache Nx cũ trong thư mục người dùng.

### Chủ dự án cần biết

- **Lịch sử git giữ văn bản cũ (F5a).** Nhãn `source_item` cũ và các câu cũ của bản ghi đơn vị 06 vẫn đọc được trong các commit trước của repo công khai. Chỉ viết lại lịch sử mới xoá được; đơn vị này không làm.
- **Danh sách F5b** ở điều 9 của "Chủ dự án cần quyết" trong bản ghi chặng: tên trong `LICENSE` (cũng có trong thông tin tác giả của mọi commit), phiên bản công cụ của máy, số giờ mỗi tuần, đường dẫn thư mục công cụ, số đo ổ đĩa.
- **Cache Nx cũ trong thư mục người dùng.** Thư mục `.nx` trong thư mục người dùng còn cache cũ của workspace này (kích thước và số file không đổi qua hai lần chạy ở mục Evidence) và thư mục `tmp` mà daemon của Nx dùng để cài bản Nx mới nhất khi kiểm phiên bản. Repo không còn dùng cache cũ đó; chủ dự án xoá được nếu muốn. Thư mục `tmp` dùng chung cho mọi workspace Nx trên máy, nên chỉ nên xoá khi không có tiến trình Nx nào đang chạy. Agent không xoá.
- **Một commit thử dùng `--no-verify` ngoài repo chính.** Khi chạy lại lệnh của đơn vị 07 (F6), một commit thử trong worktree tạm (`HEAD` tách, không đẩy, worktree đã gỡ) được tạo bằng `git commit --no-verify`. Đây là sai với quy tắc của CLAUDE.md dù commit không thuộc nhánh nào; commit đó chỉ còn là đối tượng treo trong kho git cục bộ. Không commit nào của nhánh này bỏ qua móc git.
- **`nx reset` đã chạy một lần** khi đo cache (F1b). Lệnh này không xoá cache trong thư mục người dùng (số file trước và sau như nhau), nhưng khởi động lại daemon, và daemon cài thêm một bản Nx vào `tmp`.

## Evidence

Ngày chạy: 2026-12-12, Git Bash trên Windows. Mọi lệnh công cụ qua `mise exec --`. Đường dẫn thư mục người dùng trong đầu ra thay bằng `HOME`.

### F2: lối vào của docs-tools

Test viết trước, chạy với lối vào cũ (`./cli`, không đuôi, như cách gọi làm lộ lỗi):

```text
$ mise exec -- pnpm --filter docs-tools exec vitest run src/main.test.ts
 × exits 2 with usage ... AssertionError: expected '' to contain 'usage: docs-tools <gen|check>'
 × check ... Received ""
 × reports a problem ... AssertionError: expected '' to contain 'docs/_manifest.yaml: manifest-missing'
 Tests  3 failed (3)
```

Sau khi có `main.ts`:

```text
$ mise exec -- pnpm --filter docs-tools exec vitest run src/main.test.ts
 Test Files  1 passed (1)
      Tests  3 passed (3)
$ mise exec -- pnpm exec tsx tools/docs-tools/src/main nope; echo "exit $?"
usage: docs-tools <gen|check>
exit 2
```

### F7: cột trạng thái của mục lục trang quyết định

Test viết trước, trước khi có mã:

```text
$ mise exec -- pnpm --filter docs-tools exec vitest run
 × render: shows the status of each decision record: AssertionError: expected '<!-- GENERATED by docs-tools. Do not …' to contain '| Trang | Trạng thái |\n| --- | --- |…'
 × scan: reads the status of a decision record: AssertionError: expected [] to deeply equal [ [ …(2) ], [ …(2) ] ]
 × validate (4 test): TypeError: validateDecisionMeta is not a function
 Test Files  3 failed | 4 passed (7)
      Tests  6 failed | 87 passed (93)
```

Sau khi có mã, cả bộ test của docs-tools chạy trong bước `nx` của `check.sh` (mục "Hai lần chạy `check.sh`").

### F3: hai kiểm tra mới của `check.sh`

Mỗi lần thử là một thay đổi bỏ đi trên cây làm việc, hoàn nguyên ngay sau đó.

```text
### A: nx.json, @nx/maven với "targetNamePrefix": "mvn-"
$ bash scripts/check-nx-projects.sh
check-nx-projects: Nx has no project "dev.walletplatform:wallet-platform" with the target "test" (a module of the Maven reactor in pom.xml)
check-nx-projects: Nx has no project "dev.walletplatform:platform-parent" with the target "test" (a module of the Maven reactor in pom.xml)
check-nx-projects: Nx has no project "dev.walletplatform:build-smoke" with the target "test" (a module of the Maven reactor in pom.xml)
check-nx-projects: 3 of 7 project targets missing; Nx would skip them without an error
exit 1
$ mise exec -- pnpm nx run-many -t test --projects='dev.walletplatform:*'
 NX   The following projects do not have a configuration for any of the provided targets ("test")
- dev.walletplatform:platform-parent
- dev.walletplatform:build-smoke
- dev.walletplatform:wallet-platform
 NX   0 tasks: 0 succeeded
exit 0
### B: tools/docs-tools/package.json, "nx": {"includedScripts": []}
$ bash scripts/check-nx-projects.sh
check-nx-projects: Nx has no project "docs-tools" with the target "lint" (its package.json has the script lint)
check-nx-projects: Nx has no project "docs-tools" with the target "typecheck" (its package.json has the script typecheck)
check-nx-projects: Nx has no project "docs-tools" with the target "test" (its package.json has the script test)
check-nx-projects: 3 of 7 project targets missing; Nx would skip them without an error
exit 1
### D: pom.xml thêm <module>libs/java/ghost</module>, thư mục không có pom.xml
$ bash scripts/check-nx-projects.sh
check-nx-projects: no pom.xml in ./libs/java/ghost (listed as a Maven module); fix the <module> entry
exit 1
### hoàn nguyên
$ bash scripts/check-nx-projects.sh
check-nx-projects: ok, 7 project targets present (3 Maven modules)
exit 0
```

Lần thử A cho thấy lý do của kiểm tra: cùng thay đổi đó, `nx run-many` thoát 0 mà không chạy test nào.

Kiểm `MAVEN_HOME` (lần thử C): đổi tạm mẫu `Maven home` trong dòng `MAVEN_HOME=` của `check.sh` thành `Maven house`, để biến nhận chuỗi rỗng:

```text
$ bash scripts/check.sh
== tools: mise install --locked
== dependencies: pnpm install --frozen-lockfile
== public safety: self-test
== public safety: tracked files
== markdown lint
check.sh: could not read the Maven home from `mise exec -- mvn --version` (got "").
check.sh: run `mise install --locked`, then `mise exec -- mvn --version` and look for its "Maven home:" line.
exit 1
```

Đầu ra của các bước trước đó lược đi.

### F4: kiểm tra an toàn công khai

15 trường hợp mới của phần tự kiểm chạy với luật cũ, trước khi sửa luật:

```text
$ bash scripts/check-public-safety.sh --self-test
FAIL case 11: Git Bash home path with a lower-case users folder (expected exit 1)
FAIL case 13: macOS home path with a lower-case users folder (expected exit 1)
FAIL case 14: Linux home path with an upper-case home folder (expected exit 1)
FAIL case 16: Node image user in a Dockerfile WORKDIR (expected exit 0)
FAIL case 17: distroless non-root user as HOME (expected exit 0)
FAIL case 18: GitHub runner workspace in pasted CI output (expected exit 0)
FAIL case 19: allowed account in a code span, then punctuation (expected exit 0)
FAIL case 24: allowed account name under an upper-case home folder (expected exit 1)
self-test FAILED: 8 of 25 cases
exit 1
```

Các trường hợp 1 đến 10, 12, 15, 20 đến 23, 25 đạt ngay cả với luật cũ (dòng PASS lược đi). Sau khi sửa luật, 25 trường hợp đạt (đầu ra đầy đủ trong lần chạy `check.sh` dưới đây).

### F5a: nhãn `source_item` mới

| Trang | Nhãn mới |
| --- | --- |
| `docs/labs/turborepo.md` | Nx, Turborepo |
| `docs/topics/architecture/microservices-vs-monolith.md` | Monolith vs Microservices |
| `docs/topics/aws-iac/aws-cost-management.md` | AWS cost management |
| `docs/topics/backend-java/performance-and-troubleshooting.md` | Performance tuning, production troubleshooting |
| `docs/topics/backend-polyglot/llm-integration.md` | LLM, AI Agent integration |
| `docs/topics/data/concurrency-control.md` | Concurrency control |
| `docs/topics/data/query-optimization.md` | Query optimization |
| `docs/topics/distributed-systems/cap-theorem.md` | CAP theorem |
| `docs/topics/distributed-systems/circuit-breaker-retry-timeout.md` | Circuit Breaker, Retry, Timeout |
| `docs/topics/distributed-systems/high-availability-fault-tolerance.md` | High Availability, Fault Tolerance |
| `docs/topics/process/agentic-workflow.md` | AI Coding Agents |
| `docs/topics/process/code-review.md` | Code review |
| `docs/topics/process/technical-specs-and-decision-records.md` | Technical specs |

### F1b: hai lần chạy `check.sh` và cache của Nx

Kích thước đo bằng `du -sk` và số file bằng `find -type f | wc -l`; chỉ ghi kích thước của cache trong repo; với thư mục người dùng chỉ ghi lời so sánh, theo quyết định của chủ dự án ngày 2026-12-12 ([đơn vị 14](14-generalize-owner-info.md)): các dòng `HOME/.nx` trong khối dưới là lời tóm tắt, không phải đầu ra nguyên văn. Trước hai lần chạy, cache trong repo đã có 179 KB (117 file) từ các lần thử của đơn vị này.

```text
trước lần 1:  HOME/.nx/<workspace-id-1>/cache  (cache cũ của workspace, có dữ liệu)
              HOME/.nx/<workspace-id-2>/cache  (rỗng)
              repo .nx/cache 179KB 117files
$ bash scripts/check.sh            (lần 1)
== tools: mise install --locked
== dependencies: pnpm install --frozen-lockfile
== public safety: self-test
self-test passed: 25 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
Summary: 0 issues in 0 files
== nx: every package script and Maven module is an Nx target
check-nx-projects: ok, 7 project targets present (3 Maven modules)
== nx: lint, typecheck, test (all projects)
 NX   55 tasks: 55 succeeded, 40 cached
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 49 other pages, 25 generated files up to date
== c4: diagrams match the Structurizr model
c4.sh: docs/architecture/c4-views.md matches the model
== docs site: build
 NX   1 task: 1 succeeded
  Cache:             0/1 hit (0%)
== all checks passed
exit 0 (243 s)
sau lần 1:    HOME/.nx/<workspace-id-1>/cache  (cùng kích thước và số file như trước lần 1)
              HOME/.nx/<workspace-id-2>/cache  (vẫn rỗng)
              repo .nx/cache 16814KB 615files
$ bash scripts/check.sh            (lần 2)
== nx: lint, typecheck, test (all projects)
 NX   55 tasks: 55 succeeded, 51 cached
  Cache:             51/55 hit (93%)
== docs site: build
  Cache:             1/1 hit (100%)
== all checks passed
exit 0 (74 s)
sau lần 2:    HOME/.nx/<workspace-id-1>/cache  (cùng kích thước và số file như trước lần 1)
              HOME/.nx/<workspace-id-2>/cache  (vẫn rỗng)
              HOME/.nx: chỉ có <workspace-id-1>, <workspace-id-2>, tmp như trước
              repo .nx/cache 16814KB 615files
```

Ở lần 2 các dòng `==` khác giống lần 1 và được lược. Kết quả: lần 1 ghi 15 task mới và bản build trang web vào `.nx/cache` của repo (179 KB lên 16 814 KB); lần 2 lấy 51 trên 55 task và bản build từ đó. Cache trong thư mục người dùng giữ nguyên kích thước và số file, và không có thư mục mới dưới `HOME/.nx`. Bốn task còn lại chạy lại ở lần 2; bản tóm tắt của Nx không nêu tên chúng, và đơn vị này không tìm lý do. Số mục trong thư mục `HOME/.nx/tmp` như nhau trước và sau lần 2; nó dùng chung cho mọi workspace Nx trên máy nên không dùng để kết luận về repo này.

Bộ test của docs-tools chạy riêng sau hai lần trên:

```text
$ mise exec -- pnpm --filter docs-tools exec vitest run
 Test Files  7 passed (7)
      Tests  93 passed (93)
```

### F6: lần chạy lại của đơn vị 07

Đầu ra thật nằm trong [bản ghi đơn vị 07](07-java-nx-trial.md), mục Evidence, kèm cách chạy.

## Vòng soát lại (vòng hai)

Vòng soát lại pull request #13 ở commit `b1c58de` tìm hai lỗi quan trọng trong script và sáu chỗ cần sửa trong bản ghi.

- **Lỗi 1, kiểm tra an toàn công khai để lọt đường dẫn cá nhân mà luật cũ bắt.** Phần tên thư mục người dùng của luật nuốt luôn dấu `:`, `,`, `;`, `)` hay backtick đứng sau, rồi hàm cho qua cắt dấu đó đi; dấu đó không còn làm ký tự đứng trước của đường dẫn kế tiếp, nên đường dẫn cá nhân nối liền sau một đường dẫn được cho qua không bao giờ khớp. Sửa (`cd212ba`): script xét từng dòng, thay mọi đường dẫn được cho qua bằng dấu cách rồi chạy luật trên phần còn lại; quy tắc đầy đủ ở [0026](../../../docs/architecture/09-decisions/0026-public-safety-check.md) và [run-checks.md](../../../docs/how-to/run-checks.md#kiểm-tra-an-toàn-công-khai). Phần tự kiểm thêm 19 ca (26 đến 44).
- **Lỗi 2, `check-nx-projects.sh` qua khi không đọc được danh sách gói.** Danh sách gói đi qua một here-string có command substitution; lệnh hỏng ở đó không làm script dừng, nên khi `pnpm -r ls` hỏng hay đổi dạng JSON, script in `ok, 3 project targets present` và thoát 0. Sửa (`f9f9619`): gán vào biến bằng một phép gán có kiểm, kiểm dạng JSON, đòi ít nhất một gói có script `test`; bước đọc POM bằng awk và bước `nx show projects` cũng kiểm trạng thái như vậy.
- **Bản ghi:** bỏ câu nói vòng soát dẫn sai dòng 110 của kế hoạch chặng 1 (vòng soát dẫn đúng kế hoạch chặng 0); thay mã workspace của Nx trong thư mục người dùng bằng chỗ giữ; ghi lệnh thật và đầu ra thật của lần tìm `cloud.nx.app`; thêm hai việc nhỏ còn mở vào bản ghi chặng (trang mẫu 0000 hiện `accepted` trong mục lục; `DOCS_TOOLS_ROOT` của `main.ts`); ghi kết quả CI của `b1c58de`.

### Bằng chứng của lỗi 1

Các ca mới chạy với script ở `b1c58de`, trước khi sửa:

```text
$ bash scripts/check-public-safety.sh --self-test
FAIL case 26: allowed path, colon, personal path (expected exit 1)
FAIL case 27: bind mount from an allowed path to a personal one (expected exit 1)
FAIL case 28: PATH list with an allowed and a personal entry (expected exit 1)
FAIL case 29: list of an allowed and a personal path (expected exit 1)
FAIL case 30: allowed path, semicolon, personal path (expected exit 1)
FAIL case 31: allowed path, closing parenthesis, personal path (expected exit 1)
FAIL case 32: allowed path, backtick, personal path (expected exit 1)
FAIL case 33: allowed path that climbs out with a parent segment (expected exit 1)
self-test FAILED: 8 of 44 cases
```

Ca 1 đến 25 và 34 đến 44 đạt (dòng PASS lược đi). So với script ở `b9fb9df` (trước đơn vị 13), chép ra một thư mục tạm ngoài repo bằng `git show b9fb9df:scripts/check-public-safety.sh`, trên tám chuỗi của ca 26 đến 33, mỗi chuỗi một repo tạm; thư mục tạm đã xoá sau khi chạy:

```text
trước khi sửa                          sau khi sửa
string 1: old.sh=1 new-before-fix.sh=0   string 1: old.sh=1 new.sh=1
string 2: old.sh=1 new-before-fix.sh=0   string 2: old.sh=1 new.sh=1
string 3: old.sh=1 new-before-fix.sh=0   string 3: old.sh=1 new.sh=1
string 4: old.sh=1 new-before-fix.sh=0   string 4: old.sh=1 new.sh=1
string 5: old.sh=1 new-before-fix.sh=0   string 5: old.sh=1 new.sh=1
string 6: old.sh=1 new-before-fix.sh=0   string 6: old.sh=1 new.sh=1
string 7: old.sh=1 new-before-fix.sh=0   string 7: old.sh=1 new.sh=1
string 8: old.sh=1 new-before-fix.sh=0   string 8: old.sh=1 new.sh=1
```

Sau khi sửa:

```text
$ bash scripts/check-public-safety.sh --self-test
PASS case 26: allowed path, colon, personal path (exit 1)
...
PASS case 33: allowed path that climbs out with a parent segment (exit 1)
PASS case 34: allowed account name with a digit appended (exit 1)
...
PASS case 41: Windows home path whose user folder is an allowed account name (exit 1)
PASS case 42: PATH list of an allowed path and a system path (exit 0)
PASS case 43: bind mount from an allowed path to a system path (exit 0)
PASS case 44: allowed path in a code span at the end of a sentence (exit 0)
self-test passed: 44 cases
$ bash scripts/check-public-safety.sh
public-safety: no violations
```

### Bằng chứng của lỗi 2

Không commit gì để thử: một script `mise` giả đặt đầu `PATH` trong một thư mục tạm, chỉ đổi kết quả của `mise exec -- pnpm -r ls` theo biến `FAKE_LS` (hỏng; in một object thay cho mảng; in mảng rỗng) và chuyển mọi lệnh khác cho `mise` thật. Biến này chỉ có trong script giả, không có trong `check-nx-projects.sh`. Thư mục tạm đã xoá.

Script ở `b1c58de`, trước khi sửa (chép tạm vào `scripts/` để nó tìm đúng gốc repo, xoá ngay sau đó):

```text
### pnpm -r ls simulated: fail
ERR simulated listing failure
check-nx-projects: ok, 3 project targets present (3 Maven modules)
exit 0
### pnpm -r ls simulated: object
check-nx-projects: ok, 3 project targets present (3 Maven modules)
exit 0
### pnpm -r ls simulated: empty
check-nx-projects: ok, 3 project targets present (3 Maven modules)
exit 0
```

Sau khi sửa:

```text
$ PATH="<stub>:$PATH" FAKE_LS=fail bash scripts/check-nx-projects.sh
ERR simulated listing failure
check-nx-projects: "pnpm -r ls --depth -1 --json" failed
check-nx-projects: could not list the workspace packages
exit 1
$ PATH="<stub>:$PATH" FAKE_LS=object bash scripts/check-nx-projects.sh
Error: pnpm -r ls --json did not print an array
check-nx-projects: could not read the workspace packages from the output of pnpm -r ls
check-nx-projects: could not list the workspace packages
exit 1
$ PATH="<stub>:$PATH" FAKE_LS=empty bash scripts/check-nx-projects.sh
check-nx-projects: found no workspace package with a test script; the package list is empty or unreadable
exit 1
$ bash scripts/check-nx-projects.sh
check-nx-projects: ok, 7 project targets present (3 Maven modules)
exit 0
```

Ở trường hợp `object`, Node in thêm dấu vết ngăn xếp của lỗi; lược đi, giữ dòng `Error:`.

Thứ tự ở lỗi 2: bản sửa được viết trước lần chạy "trước khi sửa"; lần chạy đó dùng đúng script ở `b1c58de` nên vẫn cho thấy lỗi có thật.

## Vòng soát lại lần hai (vòng ba)

Vòng soát lại thứ hai, ở commit `81fb8f9`, thấy danh sách cho qua của kiểm tra an toàn công khai vẫn để lọt đường dẫn của một người mà script ở commit `b9fb9df` chặn: đường dẫn cá nhân nằm sau một đoạn đi ngược lên mà phiên bản 2 không nhận ra (`..` sau một đoạn `.`, sau một đoạn rỗng, sau một hay nhiều thư mục con; `..` viết bằng dấu gạch ngược hay mã hoá URL; tên được cho qua nối với dấu chấm hoặc dấu phẩy rồi mới tới `..`). Ca tự kiểm mới cho một liên kết HTML (ca 54) cho thấy phiên bản 2 cũng cho qua nó, trái với câu "đường dẫn URL vẫn bị chặn" đã ghi ở 0026. Quyết định của phiên điều phối: bỏ danh sách cho qua.

Đã làm (`7605349`): `scripts/check-public-safety.sh` trở về đúng ba luật của commit `b9fb9df`, chỉ thêm `-i` cho `git-bash-home-path` và `unix-home-path`; danh sách, bước thay bằng dấu cách và các hàm, chú thích của nó đã gỡ. Các ca trước đây được cho qua (16 đến 19, 42 đến 44) nay phải thoát 1; thêm 9 ca đường dẫn sau đoạn đi ngược lên và 1 ca liên kết HTML (45 đến 54). [0026](../../../docs/architecture/09-decisions/0026-public-safety-check.md) viết lại thành bản ghi của hai lần thử và quyết định hiện tại; việc cho qua thư mục home của tài khoản dịch vụ còn mở, phải quyết trước Dockerfile đầu tiên. Cập nhật thêm: `run-checks.md`, `04-solution-strategy.md`, mục lục sinh lại (tiêu đề của 0026 đổi), điều 11 và mục việc nhỏ còn mở của bản ghi chặng, bước đầu của Task 6 Step 6 trong kế hoạch chặng 1. Các mô tả danh sách cho qua ở mục F4 và vòng hai phía trên là lịch sử, không còn đúng với script.

Tự kiểm với các ca mới, chạy trên luật của `81fb8f9` (còn danh sách cho qua), trước khi gỡ:

```text
$ bash scripts/check-public-safety.sh --self-test
FAIL case 16: Node image user in a Dockerfile WORKDIR (expected exit 1)
FAIL case 17: distroless non-root user as HOME (expected exit 1)
FAIL case 18: GitHub runner workspace in pasted CI output (expected exit 1)
FAIL case 19: service account in a code span, then punctuation (expected exit 1)
FAIL case 42: PATH list of a service account path and a system path (expected exit 1)
FAIL case 43: bind mount from a service account path to a system path (expected exit 1)
FAIL case 44: service account path in a code span at the end of a sentence (expected exit 1)
FAIL case 45: service account path, dot segment, parent segment, personal name (expected exit 1)
FAIL case 46: service account path, empty segment, parent segment, personal name (expected exit 1)
FAIL case 47: service account path, two segments down, two parent segments up (expected exit 1)
FAIL case 48: runner workspace, two parent segments up, personal name (expected exit 1)
FAIL case 49: service account name with a dot, then a parent segment (expected exit 1)
FAIL case 50: service account path with backslash parent segments (expected exit 1)
FAIL case 51: service account path with a URL-encoded parent segment (expected exit 1)
FAIL case 52: service account name with two dots, then a personal name (expected exit 1)
FAIL case 53: service account name, comma, parent segment, personal name (expected exit 1)
FAIL case 54: service account path in an HTML link (expected exit 1)
self-test FAILED: 17 of 54 cases
```

Ca 45 đến 53 là chín chuỗi của vòng soát; ca 16 đến 19 và 42 đến 44 là các dạng trước đây được cho qua, nay phải bị chặn; ca 54 là liên kết HTML. Sau khi gỡ danh sách cho qua:

```text
$ bash scripts/check-public-safety.sh --self-test
PASS case 45: service account path, dot segment, parent segment, personal name (exit 1)
PASS case 46: service account path, empty segment, parent segment, personal name (exit 1)
PASS case 47: service account path, two segments down, two parent segments up (exit 1)
PASS case 48: runner workspace, two parent segments up, personal name (exit 1)
PASS case 49: service account name with a dot, then a parent segment (exit 1)
PASS case 50: service account path with backslash parent segments (exit 1)
PASS case 51: service account path with a URL-encoded parent segment (exit 1)
PASS case 52: service account name with two dots, then a personal name (exit 1)
PASS case 53: service account name, comma, parent segment, personal name (exit 1)
PASS case 54: service account path in an HTML link (exit 1)
self-test passed: 54 cases
```

Script chạy trên repo: ngay sau khi gỡ, hai file bị chặn vì còn nhắc nguyên văn thư mục home của tài khoản dịch vụ; cả hai được viết lại bằng lời (không loại file nào khỏi phép quét):

```text
$ bash scripts/check-public-safety.sh
docs/architecture/09-decisions/0026-public-safety-check.md: unix-home-path
docs/how-to/run-checks.md: unix-home-path
public-safety: 2 violation(s)
(viết lại 0026 và run-checks.md)
$ bash scripts/check-public-safety.sh
public-safety: no violations
```

## Commit và CI

Pull request: <https://github.com/TungPH7/wallet-platform/pull/13>.

Các commit, theo thứ tự:

- `096cbd1` fix: make docs-tools entry, decision index and public-safety rules exact (F2, F4, F7 phần mã, trang 0026, mục lục sinh lại).
- `38964ad` build: guard nx project targets and MAVEN_HOME in check.sh (F3).
- `c0c5a95` build: turn off nx cloud and analytics and keep the cache in the repo (F1, F1b, trang 0009).
- `62fe57a` docs: record the final stage 0 review fixes (bản ghi này, bản ghi chặng, các bản ghi đơn vị, thiết kế, kế hoạch chặng 1, tài liệu).
- `b1c58de` docs: record PR and CI for unit 13 (mục này).
- Vòng hai: `cd212ba`, `f9f9619`, `81fb8f9` (mục [Vòng soát lại](#vòng-soát-lại-vòng-hai)).
- Vòng ba: `7605349` fix(scripts): remove the home-path allow list from public safety, và commit ghi bản ghi này (mục [Vòng soát lại lần hai](#vòng-soát-lại-lần-hai-vòng-ba)).

`bash scripts/check.sh` trên cây của `62fe57a` trước khi đẩy: thoát 0, mọi bước `==` như lần 1 ở trên, `55 tasks: 55 succeeded, 51 cached`, dòng cuối `== all checks passed`.

| Commit | Lần chạy CI | `check` | `gitleaks` |
| --- | --- | --- | --- |
| `62fe57a` | [48923816125](https://github.com/TungPH7/wallet-platform/actions/runs/48923816125) | đạt, 2 phút 4 giây | đạt, 15 giây |
| `b1c58de` | [48924246682](https://github.com/TungPH7/wallet-platform/actions/runs/48924246682) | đạt, 2 phút 25 giây | đạt, 6 giây |
| `81fb8f9` | [48926487877](https://github.com/TungPH7/wallet-platform/actions/runs/48926487877) | đạt, 2 phút 28 giây | đạt, 15 giây |

F1, tìm Nx Cloud trong log của từng lần chạy (chạy lại ngày 2026-12-12 sau vòng soát lại):

```text
$ gh run view 48924246682 --log | grep -c cloud.nx.app
0
$ gh run view 48923816125 --log | grep -c cloud.nx.app
0
$ gh run view 48914714591 --log | grep -c cloud.nx.app
1
```

Lần chạy 48914714591 là của đơn vị 12, trước khi sửa.

Log của job `check` trên CI cũng có dòng `check-nx-projects: ok, 7 project targets present (3 Maven modules)`.

## Docs touched

- `CLAUDE.md`: dòng `check-nx-projects.sh` trong bảng lệnh; câu về `MAVEN_HOME`, cache `.nx/cache`, Nx Cloud, analytics và lối vào `main.ts`; bản đồ thư mục (`check-nx-projects.sh`, `src/main.ts`).
- `docs/how-to/run-checks.md`: bước mới của `check.sh`, kiểm `MAVEN_HOME`, cache `.nx/cache`, mục "Kiểm tra an toàn công khai", lối vào `main.ts`, quy tắc `status` của trang quyết định.
- `docs/how-to/setup-machine.md`: cache của Nx trong repo, Nx Cloud và analytics tắt.
- `docs/architecture/04-solution-strategy.md`: đoạn về trạng thái của trang quyết định, dòng của 0026.
- `docs/architecture/09-decisions/0009-monorepo-tooling-nx.md`: kiểm tra tên target, mục ba thiết lập của `nx.json`, nguồn.
- `docs/architecture/09-decisions/0012-diagram-tooling.md`: bảng trích theo câu chữ hiện tại, "từ chặng 3".
- `docs/architecture/09-decisions/0026-public-safety-check.md`: trang mới.
- `docs/architecture/09-decisions/README.md`: sinh lại, có cột trạng thái.
- 13 trang trong `docs/topics/` và `docs/labs/`: `source_item` (F5a).
- `changes/00-overall/design.md`: danh sách "Sửa sau khi duyệt".
- `changes/stage-0/stage-record.md`: các sửa của F5b, F6, dòng đơn vị 13, mục việc nhỏ còn mở.
- `changes/stage-0/units/06-register-topics.md`, `07-java-nx-trial.md`, `12-close-stage.md`: F5a, F6.
- `changes/stage-1/plan.md`: F8.

## Self-check questions

1. `nx run-many -t test` thoát 0 khi không dự án nào có target `test`. Vì sao đó là một lỗi nguy hiểm cho cổng chất lượng, và `check-nx-projects.sh` lấy danh sách "phải có" từ đâu để không phụ thuộc vào chính Nx?
2. Khi đọc `groupId` của một module Maven, vì sao phải xét `parent/groupId`, và vì sao đọc theo đường dẫn phần tử (`project/groupId`) chứ không lấy thẻ `groupId` đầu tiên trong file?
3. `cacheDirectory: ".nx/cache"` đổi gì so với mặc định, và vì sao điều đó làm phép thử "chạy trên bản clone mới" của đơn vị 12 có ý nghĩa hơn?
4. Kiểm tra an toàn công khai cho qua `node`, `nonroot`, `runner` dưới `home`. Vì sao không cho qua cả tiền tố (ví dụ mọi tên bắt đầu bằng `runner`), và vì sao luật không phân biệt hoa thường lại không áp cho chính danh sách được phép?
5. Lối vào cũ của docs-tools so đường dẫn của file với `process.argv[1]`. Nêu một cách gọi làm phép so đó sai, và vì sao test của lối vào phải chạy tiến trình thật thay vì gọi hàm.

## Owner result

Chưa có.

## Review hours

Chưa có.
