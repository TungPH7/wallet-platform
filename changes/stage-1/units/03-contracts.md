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
  - `docs: apply coordinator rulings for stage 1 task 3`: các quyết định của phiên điều phối.
  - `docs: record the clean clone run for stage 1 task 3`: bằng chứng chạy lại trên bản clone sạch.
  - `fix: declare typescript in contracts-events and check every openapi file`: các sửa sau vòng soát độc lập.
  - `docs: say how to add a catalog tool`: cách thêm công cụ đã có trong `catalog`.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/20>. Kết quả CI của commit cuối xem ở pull request #20.

## What changed and why

Repo có hợp đồng trước khi có service: một sự kiện Protobuf (`TransferCompleted`) và hai file OpenAPI. Mã Java và TypeScript sinh từ sự kiện lúc build, không commit. `check.sh` chặn thay đổi phá hợp đồng trước mọi bước Nx.

### Chủ dự án cần quyết

**oasdiff: giữ `--fail-on ERR` (0010) hay siết thành `--fail-on WARN`.** Danh sách luật của phiên bản đang khoá có 375 luật mức `error` và 24 luật mức `warning`.

| | `--fail-on ERR` (đang dùng) | `--fail-on WARN` |
| --- | --- | --- |
| Chặn | Mức `ERR`, ví dụ xoá `balance` khỏi câu trả lời | Mức `ERR` và `WARN`, ví dụ thêm việc xoá `toWalletNumber` khỏi thân yêu cầu |
| Cái giá | Thay đổi mức `WARN` chỉ để lại vài dòng đầu ra | Chặn cả thay đổi chủ ý, như đổi `pattern` của một trường. Muốn cho qua thì phải ghi nó vào một file và truyền bằng cờ `--warn-ignore` ([tài liệu oasdiff](https://github.com/oasdiff/oasdiff/blob/main/docs/IGNORING-CHANGES.md), đọc ngày 2026-12-26) |

Người làm task đề xuất `--fail-on WARN`, vì repo chưa có bên gọi ngoài nào nên báo thừa rẻ hơn bỏ sót. Phiên điều phối giữ `ERR`, xem mục dưới.

### Quyết định của phiên điều phối

1. **Giữ `--fail-on ERR`** (ngày 2026-12-26).
   - *Lý do:* 0010 đã được chủ dự án nhận và ghi đúng mức này; đổi nó là việc của chủ dự án. Mong đợi của Task 3 Step 6 sai với mức đó, nên kế hoạch được sửa, không phải cổng kiểm.
   - *Bù lại:* mục "Global Constraints" của kế hoạch buộc task sửa `contracts/openapi/` dán toàn bộ đầu ra của bước này và giải thích từng cảnh báo.
   - *Cái giá nếu sai:* một thay đổi mức `WARN` của hợp đồng REST công khai có thể được merge mà chỉ để lại vài dòng đầu ra.

### Sửa ngoài file của task, theo phiên điều phối

- 0025 điểm 7 và kế hoạch điểm 7: lệnh gặp lỗi chỉ không giữ khoá khi **chưa được ghi**; lỗi lúc commit có thể để lại lệnh đã ghi, và khi đó khoá được giữ. Trang giữ `proposed`. Câu tương ứng ở tiêu đề quyết định trong bản ghi đơn vị 01 sửa theo.
- 0025 điểm 7 và bản ghi đơn vị 01, phần rủi ro đã chấp nhận: thêm kết quả xấu nhất, hai lệnh chuyển cùng được ghi.
- Kế hoạch, Task 8 Step 4: câu về lời gọi thua cuộc đua chỉ đúng khi lần đầu đã được ghi.
- Kế hoạch, Task 3 Step 6 và "Global Constraints": như quyết định ở trên.

### Điều các task sau cần biết

1. **Thứ tự build** khai ở khoá `nx:run-script` của `targetDefaults`: mọi script của gói TypeScript chờ `build` của các gói nó phụ thuộc. Khai theo tên target không có tác dụng, vì khoá theo executor thắng. Module Maven đã có sẵn thứ tự này qua `install`.
2. **Project thêm `dependsOn` riêng** thì viết `["...", "build"]`. Thiếu `"..."` là mất `^build`.
3. **Module Maven sinh mã** phải khai đầu ra mã sinh trong `project.json`. Không khai thì Nx lấy lại `generate-sources` từ cache mà không trả lại mã sinh, và mã cũ nằm lại trên đĩa. Đã gặp thật khi thử, đã sửa cho `contracts-events`.
4. **Trường của sự kiện không xoá được trong `v1`**, kể cả khi đã `reserved`. Trong `v1` sự kiện chỉ lớn thêm; xoá hay đổi tên một trường nghĩa là một phiên bản gói mới.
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

Clone mới của nhánh ở commit `69036f0`. Commit sau nó chỉ sửa bản ghi này. `NX_DEFAULT_OUTPUT_STYLE=static` làm Nx in tên từng task; đầu ra rút gọn, giữ nguyên thứ tự:

```text
$ NX_DEFAULT_OUTPUT_STYLE=static NX_SKIP_NX_CACHE=true bash scripts/check.sh; echo exit=$?
check-nx-projects: ok, 12 project targets present (4 Maven modules)
> nx run @wallet-platform/contracts-events:build
> nx run @wallet-platform/contracts-events:lint
> nx run @wallet-platform/contracts-events:test
      Tests  2 passed (2)
> nx run @wallet-platform/contracts-events:typecheck
 NX   Successfully ran targets lint, typecheck, test for 6 projects and 64 tasks they depend on
== all checks passed
exit=0
```

Lần thử dưới đây chạy trên bản đầu của commit `feat`; `nx.json` từ đó không đổi. Project thử `trial-consumer` (không commit) chỉ import `TransferCompleted`. Trước mỗi lần chạy đều xoá mã sinh:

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

**oasdiff, hai thay đổi mức `ERR`**: bị chặn. Sửa trên cây làm việc của bản clone thử, không commit, so với `f784841`. Các đoạn dưới lược dòng của `notification-v1.yaml` (`No changes detected`).

```text
--- xoá balance khỏi câu trả lời của GET /v1/wallets/me
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 1 error, 0 warning, 0 info
error [response-required-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API GET /v1/wallets/me
    removed the required property `balance` from the response with the `200` status
check-contracts: contracts/openapi/wallet-ledger-v1.yaml breaks its clients, or could not be compared with f784841
exit=1
--- note thành trường bắt buộc của POST /v1/transfers
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 1 error, 0 warning, 0 info
error [request-property-became-required] at contracts/openapi/wallet-ledger-v1.yaml
  in API POST /v1/transfers
    the request property `note` became required
check-contracts: contracts/openapi/wallet-ledger-v1.yaml breaks its clients, or could not be compared with f784841
exit=1
```

**Xoá `toWalletNumber` khỏi thân của `POST /v1/transfers`** (commit `c0d1eee`): mức `WARN`, in cảnh báo và thoát 0.

```text
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 0 error, 1 warning, 0 info
warning [request-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API POST /v1/transfers
    removed the request property `toWalletNumber`
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no ERR-level change against f784841
exit=0
```

Cùng thay đổi, gọi thẳng oasdiff với `--fail-on WARN` thì thoát 1. Xoá cả file `notification-v1.yaml` thì `check-contracts.sh` thoát 1.

Kết quả: đạt

Giới hạn: thay đổi mức `WARN` được báo, không bị chặn.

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

### Sửa sau vòng soát độc lập

Vòng soát kết luận đúng yêu cầu của task, và nêu một lỗi quan trọng, hai lỗi nhỏ. Cả ba đã sửa.

**1. `contracts-events` dùng `tsc` mà không khai `typescript`.** `@bufbuild/protoc-gen-es` kéo theo TypeScript 5.4.5. Khi một gói mới phụ thuộc `contracts-events` được thêm vào cây đã cài, pnpm nối bản 5.4.5 đó vào gói, và nó che bản ở gốc. Chạy cùng một chuỗi lệnh trên hai bản clone mới, `services/trial` là gói thử:

| Bước | Trước khi sửa (`ea50a7f`) | Sau khi sửa |
| --- | --- | --- |
| `pnpm install --frozen-lockfile` | `tsc` 6.0.3, `typecheck` thoát 0 | `tsc` 6.0.3, `typecheck` thoát 0 |
| Thêm `services/trial`, `pnpm install --no-frozen-lockfile` | `tsc` 5.4.5, `typecheck` thoát 2 | `tsc` 6.0.3, `typecheck` thoát 0 |
| `pnpm install --frozen-lockfile` lần nữa | `tsc` 5.4.5, `typecheck` thoát 2 | `tsc` 6.0.3, `typecheck` thoát 0 |

Lỗi trước khi sửa:

```text
../../../tsconfig.base.json(3,15): error TS6046: Argument for '--target' option must be: 'es5', 'es6', [...]
```

- `lint` và `test` cũng gọi công cụ chưa khai, nên gói khai thêm `eslint`, `prettier`, `vitest`. `build` gọi `buf`, do mise quản lý, và `protoc-gen-es`, đã khai từ trước.
- Giữ phiên bản của gói bằng phiên bản ở gốc: số phiên bản của bốn công cụ chỉ nằm ở mục `catalog` của `pnpm-workspace.yaml`; `package.json` ở gốc và của gói đều ghi `catalog:`. Nguồn: <https://pnpm.io/catalogs>, đọc ngày 2026-12-26. Trang đó không nói rõ `package.json` ở gốc có dùng được `catalog:` không; đã thử với `pnpm add -w -D -E --save-catalog`, dùng được.
- `docs-tools` cũng gọi công cụ của gốc nhưng không có phụ thuộc npm riêng, nên không có bản khác để che. Không sửa ở đây.

- Thêm công cụ đã có trong `catalog` vào một gói khác: dùng `pnpm add -D <gói>@catalog:`. Thử ngày 2026-12-26 trong một bản clone ở commit `18a5fcd`, pnpm 11.8.0, hai gói mới `services/trial-a` và `services/trial-b`:

  ```text
  $ mise exec -- pnpm add -D -E typescript@latest; echo exit=$?      (services/trial-a)
  exit=0        package.json: "typescript": "7.1.2"      tsc --version: 7.1.2
  $ mise exec -- pnpm add -D typescript@catalog:; echo exit=$?       (services/trial-b)
  exit=0        package.json: "typescript": "catalog:"   tsc --version: 6.0.3
  ```

  Nguồn, đọc cùng ngày: <https://pnpm.io/catalogs> ghi `catalogMode` mặc định là `manual`, tức `pnpm add` không tự dùng `catalog`. Trang đó và <https://pnpm.io/cli/add> không nêu dạng `<gói>@catalog:`, nên căn cứ của dạng này là lần thử ở trên.

**2. `check-contracts.sh oasdiff` bỏ qua file ngoài `contracts/openapi/*.yaml` mà không báo.** Script giờ liệt kê cả thư mục con, và hỏng khi có file không mang đuôi `.yaml`. File thử đã xoá; đầu ra lược hai dòng `SKIPPED` của hai hợp đồng thật:

```text
--- contracts/openapi/trial.yml          (trước khi sửa: không có dòng nào về nó, exit=0)
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: contracts/openapi/trial.yml is not a .yaml file, so it would never be compared; rename or move it
exit=1
--- contracts/openapi/sub/trial.yaml     (trước khi sửa: không có dòng nào về nó, exit=0)
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: SKIPPED oasdiff for contracts/openapi/sub/trial.yaml: origin/main does not have it yet, nothing to compare with
exit=0
```

**3. 0013** còn một chỗ ghi "sáu công cụ"; đổi thành "mọi công cụ". Quyết định không đổi.

### Chưa chạy

- Hai bước so sánh trên Linux với một bản gốc có thật: pull request này là lần đầu, nên CI của nó cũng in `SKIPPED`. Lần đầu so thật là pull request kế tiếp.

## Docs touched

- `docs/topics/architecture/rest-api.md`: viết nội dung; `build_status` là `in-progress` vì chưa có service.
- `docs/features/prd.md`, `docs/features/internal-transfer/README.md`: giá trị của 0025 ở IT-01, IT-03, IT-04, IT-11, IT-15, IT-16. IT-17 giữ nguyên, vì điều kiện trước của IT-11 không đổi nghĩa.
- `docs/how-to/run-checks.md`: ba bước mới, mục "Hợp đồng và nhánh gốc", bảng lỗi.
- Trang quyết định 0009 (thứ tự build, đầu ra của mã sinh), 0010 và 0020 (kết quả kiểm), 0013 (hai công cụ mới, mục `catalog`), 0025 (câu chữ của điểm 7).
- `changes/stage-1/plan.md`, `changes/stage-1/units/01-stage-gate.md`: các sửa theo phiên điều phối; dòng về nơi ghi phiên bản gói npm trong "Global Constraints".
- `docs/how-to/setup-machine.md`, `CLAUDE.md`: công cụ, lệnh, bản đồ thư mục, nơi ghi phiên bản gói npm.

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
