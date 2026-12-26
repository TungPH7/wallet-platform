---
title: "Đơn vị 03: hợp đồng trong repo và kiểm phá tương thích"
---

## Unit

- Số và tên: 03, hợp đồng trong repo và kiểm phá tương thích.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 3.
- Nhánh: `stage-1/03-contracts`, tạo từ `main` ở commit `17c3996` (merge của pull request #19).
- Commit:
  - `feat: add event and REST contracts with compatibility checks`: hợp đồng, hai project sinh mã, ba bước của `check.sh`.
  - `docs: document the contracts and their checks`: trang kiến thức, PRD, trang quyết định và bản ghi này.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/20>. Kết quả CI của commit cuối xem ở pull request #20.

## What changed and why

Repo có hợp đồng trước khi có service: một sự kiện Protobuf (`TransferCompleted`) và hai file OpenAPI. Mã Java và TypeScript sinh từ sự kiện lúc build, không commit. `check.sh` chặn thay đổi phá hợp đồng trước mọi bước Nx.

### Cần quyết: oasdiff không chặn việc xoá `toWalletNumber`

Kế hoạch (Task 3 Step 6) mong `oasdiff breaking --fail-on ERR` hỏng khi xoá `toWalletNumber` khỏi thân của `POST /v1/transfers`. **Thực tế nó in cảnh báo và thoát 0**, vì oasdiff 1.46.0 xếp luật `request-property-removed` vào mức `WARN`. Bước `oasdiff` đang giữ đúng `--fail-on ERR` như 0010 ghi; nó vẫn chặn thay đổi mức `ERR` (đã thử hai trường hợp dưới đây).

| Cách | Kết quả với thay đổi này | Cái giá |
| --- | --- | --- |
| Giữ `--fail-on ERR` | Không chặn, chỉ in cảnh báo | Một thay đổi như vậy qua được CI |
| `--fail-on WARN` | Chặn (thoát 1) | Chặn cả các luật `WARN` khác, ví dụ đổi `pattern` của một trường |
| Nâng riêng luật này lên `err` bằng `--severity-levels` | Chặn (thoát 1) | Thêm một file cấu hình phải giữ |

Người làm task đề xuất `--fail-on WARN`: repo chưa có bên gọi ngoài nào, nên báo thừa rẻ hơn bỏ sót. Chưa áp dụng, vì nó khác câu chữ của 0010 và kế hoạch.

### Điều các task sau cần biết

1. **Thứ tự build** khai ở khoá `nx:run-script` của `targetDefaults`: mọi script của gói TypeScript chờ `build` của các gói nó phụ thuộc. Khai theo tên target không có tác dụng, vì khoá theo executor thắng. Module Maven đã có sẵn thứ tự này qua `install`.
2. **Project thêm `dependsOn` riêng** thì viết `["...", "build"]`. Thiếu `"..."` là mất `^build`.
3. **Module Maven sinh mã** phải khai đầu ra mã sinh trong `project.json`. Không khai thì Nx lấy lại `generate-sources` từ cache mà không trả lại mã sinh, và mã cũ nằm lại trên đĩa. Đã gặp thật khi thử, đã sửa cho `contracts-events`.
4. **Trường của sự kiện không xoá được trong `v1`**, kể cả khi đã `reserved`.
5. **`amount` trong TypeScript là `bigint`**, không phải `number`.

### Lựa chọn khi làm

- `scripts/check-contracts.sh` chứa ba kiểm tra, `check.sh` gọi nó ba lần, để chạy lại riêng được từng bước.
- `buf breaking` đọc bản gốc từ `git archive`, không dùng đầu vào git của buf: đầu vào đó clone với độ sâu 50 commit khi có `ref`, mà bản gốc có thể cũ hơn.
- File OpenAPI có ở nhánh gốc mà bị xoá thì bước hỏng; oasdiff không tự thấy trường hợp này.
- OpenAPI 3.0.3. Hai file là hợp đồng nhìn từ bên ngoài cổng, nên có cả mã lỗi do cổng trả (`TENANT_MISMATCH`, `UNKNOWN_TENANT_HOST`, `UPSTREAM_TIMEOUT`).
- `code` của lỗi và `type` của thông báo là chuỗi, không phải danh sách đóng, để thêm giá trị mới là thay đổi tương thích.
- `.github/workflows/ci.yml` không đổi: job `check` đã checkout đủ lịch sử (`fetch-depth: 0`).
- `.gitignore` đã bỏ qua `dist/` và `target/`, nên chỉ thêm comment.

## Evidence

Ngày chạy và ngày tra: 2026-12-26. Windows, Git Bash, trừ khi ghi khác.

### Tra tài liệu (Step 1)

- buf 1.76.0: <https://buf.build/docs/breaking/>, <https://buf.build/docs/breaking/rules/>, <https://buf.build/docs/lint/rules/>, <https://buf.build/docs/reference/inputs/> (đầu vào git và tar; độ sâu "defaults to 50 if ref is used and 1 otherwise"), `buf lint --help`. Có trong registry của mise. Biến `BUF_CACHE_DIR`: mã nguồn `private/buf/bufcli/cache.go`.
- oasdiff 1.46.0: `docs/BREAKING-CHANGES.md`, `docs/GIT-REVISION.md` (cú pháp `<ref>:<đường dẫn>`), `docs/WHAT-IS-BREAKING.md` trong <https://github.com/oasdiff/oasdiff>, `oasdiff checks changelog`. Không có trong registry của mise, nên khai là `github:oasdiff/oasdiff`; `mise.lock` ghi checksum.
- `@bufbuild/protobuf`, `@bufbuild/protoc-gen-es` 2.17.0: registry npm. Java dùng `io.github.ascopes:protobuf-maven-plugin`, phiên bản do Spring Boot quản lý; tham số đọc từ `plugin.xml` của bản 5.1.12.
- Nx: <https://nx.dev/docs/reference/nx-json>, <https://nx.dev/docs/reference/project-configuration>, <https://nx.dev/docs/reference/inputs>, <https://nx.dev/docs/reference/nx-commands> (`show projects --affected --base --head`).

### Test viết trước

Trước khi có file `.proto`, cả hai bên hỏng vì thiếu mã sinh:

```text
$ mise exec -- pnpm run test        (libs/ts/contracts-events)
Error: Failed to resolve entry for package "@wallet-platform/contracts-events".
$ mise exec -- mvn -q -pl libs/java/contracts-events -am test
[ERROR] Generation failed - NO SOURCES: No valid protobuf sources were found.
```

### Lint và sinh mã (Step 2, 4)

```text
$ mise exec -- buf lint contracts; echo $?
0
$ mise exec -- mvn -q -pl libs/java/contracts-events -am verify; echo $?
0
$ mise exec -- pnpm nx build @wallet-platform/contracts-events; echo $?
 NX  1 task: 1 succeeded
0
$ mise exec -- pnpm nx show projects
["dev.walletplatform:contracts-events","dev.walletplatform:platform-parent","@wallet-platform/contracts-events","dev.walletplatform:build-smoke","docs-tools","docs-site","dev.walletplatform:wallet-platform"]
$ mise exec -- oasdiff validate contracts/openapi/<file>     (cả hai file)
No findings detected
```

### Thứ tự build trong `nx.json` (Step 4)

Thử khoá theo tên cạnh khoá theo executor: thêm `"typecheck": {"dependsOn": ["^build"]}` thì `typecheck` của `docs-tools` vẫn không có `dependsOn`. Với khoá `nx:run-script`, trích từ `nx show project <tên> --json`:

```text
docs-tools lint {"dependsOn":["^build"],"inputs":["default","^default"]}
docs-tools typecheck {"dependsOn":["^build"],"inputs":["default","^default"]}
docs-tools test {"dependsOn":["^build"],"inputs":["default","^default"]}
@wallet-platform/contracts-events lint {"dependsOn":["^build"],"inputs":["default","^default"]}
@wallet-platform/contracts-events typecheck {"dependsOn":["^build","build"],"inputs":["default","^default"]}
@wallet-platform/contracts-events test {"dependsOn":["^build","build"],"inputs":["default","^default"]}
```

### Bản checkout sạch (Step 4)

Clone mới, bản đầu của commit `feat` (trước khi sửa cache và nới test):

```text
$ NX_SKIP_NX_CACHE=true bash scripts/check.sh; echo exit=$?
check-nx-projects: ok, 12 project targets present (4 Maven modules)
 NX   74 tasks: 74 succeeded
== all checks passed
exit=0
```

`check.sh` không in thứ tự từng task, nên chạy riêng project đó sau khi xoá `dist/`:

```text
$ NX_SKIP_NX_CACHE=true mise exec -- pnpm nx run-many -t lint typecheck test -p @wallet-platform/contracts-events --output-style=static
> nx run @wallet-platform/contracts-events:build
> nx run @wallet-platform/contracts-events:lint
> nx run @wallet-platform/contracts-events:test
      Tests  2 passed (2)
> nx run @wallet-platform/contracts-events:typecheck
```

Project thử `trial-consumer` (không commit) chỉ import `TransferCompleted`. Trước mỗi lần chạy đều xoá mã sinh:

```text
$ NX_SKIP_NX_CACHE=true mise exec -- pnpm nx run trial-consumer:typecheck
--- có dependsOn
> nx run @wallet-platform/contracts-events:build
> nx run trial-consumer:typecheck
exit=0
--- gỡ dependsOn khỏi nx.json
> nx run trial-consumer:typecheck
src/index.ts:1:40 - error TS2307: Cannot find module '@wallet-platform/contracts-events' or its corresponding type declarations.
exit=1
--- trả lại dependsOn
exit=0
```

### Cache của Nx với mã Java sinh ra

Tạm cho `build-smoke` phụ thuộc `contracts-events`, rồi chạy `nx run dev.walletplatform:build-smoke:test` với hợp đồng gốc, thêm một trường, trả lại:

| Lần | Trước khi khai đầu ra | Sau khi khai đầu ra |
| --- | --- | --- |
| Thêm trường | Sinh lại, mã có trường mới | Sinh lại, mã có trường mới; `build-smoke:test` chạy lại |
| Trả lại như cũ | `generate-sources [local cache]`, mã trên đĩa **vẫn có trường thử** | `generate-sources [local cache]`, mã đúng bản gốc |

Cũng từ lần thử này, test số trường được nới: thêm trường mới không làm nó hỏng, vì đó là thay đổi tương thích.

### Proof IT-20

Nhánh thử `trial/03-base` là commit `f784841` (hợp đồng, chưa có tài liệu), đẩy lên remote và dùng làm nhánh gốc: `NX_BASE=origin/trial/03-base`. Các nhánh thử đã xoá khỏi remote, không merge.

**Xoá `amount`, không `reserved`** (commit `8e3bb3a`): bị chặn, trước mọi bước Nx.

```text
$ bash scripts/check-contracts.sh buf-breaking; echo exit=$?
contracts\events\walletplatform\wallet\v1\transfer_completed.proto:14:1:Previously present field "8" with name "amount" on message "TransferCompleted" was deleted.
exit=100
$ bash scripts/check.sh; echo exit=$?
== markdown lint
== contracts: buf lint
check-contracts: ok, buf lint found nothing
== contracts: buf breaking
contracts\events\walletplatform\wallet\v1\transfer_completed.proto:14:1:Previously present field "8" with name "amount" on message "TransferCompleted" was deleted.
exit=100
```

**Thêm `reserved 8;` và `reserved "amount";`** (commit `c5b15d2`): vẫn bị chặn, cùng thông báo, thoát 100. Với `--error-format json`, luật là `FIELD_NO_DELETE`. Trong `buf config ls-breaking-rules`, luật này thuộc nhóm `FILE` và `PACKAGE`; biến thể cho phép xoá khi đã `reserved` chỉ có ở `WIRE_JSON` và `WIRE`.

**Xoá `toWalletNumber` khỏi thân của `POST /v1/transfers`** (commit `c0d1eee`): **không bị chặn, trái với kế hoạch**.

```text
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 0 error, 1 warning, 0 info
warning  [request-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API POST /v1/transfers
    removed the request property `toWalletNumber`
exit=0
```

Cùng thay đổi: `--fail-on WARN` thoát 1; `--fail-on ERR` với `--severity-levels` nâng luật này lên `err` thoát 1.

Thử thêm trên cây làm việc, không commit, để biết bước này có chặn được gì không:

| Thay đổi | Luật | Kết quả |
| --- | --- | --- |
| Xoá `balance` khỏi câu trả lời của `GET /v1/wallets/me` | `response-required-property-removed`, `error` | thoát 1 |
| `note` thành bắt buộc | `request-property-became-required`, `error` | thoát 1 |
| Xoá file `notification-v1.yaml` | kiểm của `check-contracts.sh` | thoát 1 |

Chưa ghi dòng kết quả đạt cho IT-20: phần sự kiện đúng như mong đợi, phần oasdiff thì không và đang chờ quyết (mục "Cần quyết" ở trên).

### Project bị ảnh hưởng (Step 7)

Commit `8e3bb3a` chỉ sửa file `.proto`. So với `origin/trial/03-base`, vì `origin/main` chưa có hợp đồng:

```text
$ mise exec -- pnpm nx show projects --affected --base=origin/trial/03-base --head=HEAD
["dev.walletplatform:wallet-platform","@wallet-platform/contracts-events","dev.walletplatform:contracts-events"]
```

### `check.sh`

Chạy trên cây có mọi thay đổi của đơn vị, trước khi commit tài liệu. `origin/main` chưa có hợp đồng nên hai bước so sánh ghi là bỏ qua:

```text
$ bash scripts/check.sh; echo exit=$?
== contracts: buf lint
check-contracts: ok, buf lint found nothing
== contracts: buf breaking
check-contracts: SKIPPED buf breaking: origin/main has no event contract yet, nothing to compare with
== contracts: oasdiff breaking
check-contracts: SKIPPED oasdiff for contracts/openapi/notification-v1.yaml: origin/main does not have it yet, nothing to compare with
check-contracts: SKIPPED oasdiff for contracts/openapi/wallet-ledger-v1.yaml: origin/main does not have it yet, nothing to compare with
check-nx-projects: ok, 12 project targets present (4 Maven modules)
 NX   74 tasks: 74 succeeded
docs-tools check: ok, 122 topic and lab pages, 11 features, 51 other pages, 25 generated files up to date
== all checks passed
exit=0
```

### Chưa chạy

- Hai bước so sánh trên Linux với một bản gốc có thật: pull request này là lần đầu, nên CI của nó cũng in `SKIPPED`. Lần đầu so thật là pull request kế tiếp.

## Docs touched

- `docs/topics/architecture/rest-api.md`: viết nội dung; `build_status` là `in-progress` vì chưa có service.
- `docs/features/prd.md`, `docs/features/internal-transfer/README.md`: giá trị của 0025 ở IT-01, IT-03, IT-04, IT-11, IT-15, IT-16. IT-17 giữ nguyên, vì điều kiện trước của IT-11 không đổi nghĩa.
- `docs/how-to/run-checks.md`: ba bước mới, mục "Hợp đồng và nhánh gốc", bảng lỗi.
- Trang quyết định 0009 (thứ tự build, đầu ra của mã sinh), 0010 và 0020 (kết quả kiểm), 0013 (hai công cụ mới).
- `docs/how-to/setup-machine.md`, `CLAUDE.md`: công cụ, lệnh, bản đồ thư mục.

## Self-check questions

1. Vì sao ba bước hợp đồng phải đứng trước các bước Nx? Nếu đứng sau, xoá `amount` sẽ được báo bằng lỗi gì?
2. `buf breaking` với nhóm `FILE` từ chối xoá trường dù đã `reserved`. `reserved` bảo vệ điều gì, và vì sao nhóm `FILE` vẫn không cho?
3. `nx affected` thấy file `.proto` đổi là nhờ khai báo nào? Thiếu nó thì chuyện gì xảy ra với `notification` ở Task 13?
4. Một task lấy kết quả từ cache nhưng thiếu một đầu ra trong khai báo. Vì sao lỗi này khó thấy, và CI có bắt được không?
5. Vì sao `code` của lỗi khai là chuỗi thay vì `enum`?
6. Hợp đồng chưa có ở nhánh gốc thì bước so sánh in `SKIPPED`. Vì sao không in `ok`?

## Owner result

Chưa có.

## Review hours

Chưa có.
