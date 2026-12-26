---
title: "Đơn vị 02: thử contract test cho message Protobuf"
---

## Unit

- Số và tên: 02, thử contract test cho message Protobuf.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 2.
- Nhánh: `stage-1/02-pact-protobuf-spike`, tạo từ `main` ở commit `e2694a5` (merge của pull request #18).
- Commit:
  - `a579020` test: try pact message contracts with protobuf (mã thử và job CI).
  - `docs: record the pact protobuf trial`: trang 0020, `CLAUDE.md`, một comment và bản ghi này.
  - `docs: apply review fixes for stage 1 task 2`: bốn sửa của vòng soát.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/19>. Kết quả CI của commit cuối xem ở pull request #19.

## What changed and why

**Câu trả lời: được, trên cả Windows và Linux.** Pact kiểm được message Protobuf giữa bên nghe viết bằng TypeScript và bên phát viết bằng Java. [0020](../../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md) giữ Protobuf; không cần phương án dự phòng JSON Schema. Trang giữ trạng thái `proposed`.

| Bước | Git Bash trên Windows | Linux của CI |
| --- | --- | --- |
| Bên nghe sinh file hợp đồng (Step 2) | Đạt | Đạt |
| Bên phát xác minh message hợp lệ (Step 3) | Đạt | Đạt |
| `amount` thành chuỗi: hỏng và nêu `amount` (Step 4) | Đạt | Đạt |
| `amount` bằng 0: hỏng và nêu `amount` (làm thêm) | Đạt | Đạt |
| `transfer_id` rỗng: hỏng và nêu `transfer_id` (làm thêm) | Đạt | Đạt |

Hai dòng làm thêm có mặt vì proto3 không ghi trường mang giá trị mặc định lên message, và Task 15 Step 4 dựa đúng vào việc Pact bắt được một trường bị bỏ trống.

### Cách chạy

`bash spikes/pact-protobuf/run.sh` chạy cả chuỗi và chỉ thoát 0 khi message hợp lệ đạt và cả ba message hỏng bị từ chối vì đúng trường. Bên phát chọn message bằng thuộc tính `spike.message`, mặc định `valid`. Vì vậy Step 4 không cần sửa rồi hoàn nguyên mã: kiểu sai của `amount` nằm trong một file `.proto` riêng (`spike/broken/v1/`), và CI lặp lại phép thử ở mỗi lần chạy.

### Vì sao thư mục thử đứng riêng

- `consumer/` có `pnpm-workspace.yaml` và file khoá riêng; workspace gốc chỉ gồm `tools/*` và `apps/*`. `provider/` không phải module của `pom.xml` gốc. Nhờ đó `check.sh` và `check-nx-projects.sh` không đổi và vẫn thấy đúng các project như trước.
- Cái giá: `check.sh` không kiểm mã thử. Prettier, ESLint và Spotless chạy bằng tay (mục "Định dạng và lint của mã thử").
- `provider/pom.xml` kế thừa `platform-parent`, để thử Pact-JVM với đúng các phiên bản mà service thật sẽ dùng.
- Phiên bản gói của lần thử ghi trong `package.json` và `pom.xml` của chính nó, tới khi Task 15 gỡ thư mục.

### Điều Task 15 cần biết

1. **Gói đã dùng**: `@pact-foundation/pact` 17.1.6; plugin `protobuf` 0.8.1; `au.com.dius.pact.provider:junit5` 4.7.7; `@bufbuild/protobuf`, `@bufbuild/protoc-gen-es` 2.17.0. Test bên phát chạy với JUnit 6.1.3 do Spring Boot quản lý, dù Pact-JVM khai JUnit 5.14.4.
2. **Bên nghe**: `usingPlugin`, rồi `withPluginContents` với một chuỗi JSON có `pact:proto`, `pact:message-type`, `pact:content-type` và mỗi trường một biểu thức. `notEmpty('...')` bắt trường chuỗi bị bỏ trống. Số nguyên lớn hơn 0 viết bằng `matching(regex, '[1-9][0-9]*', '...')`. Nội dung nhận trong `executeTest` là chuỗi base64.
3. **Bên phát**: phương thức `@PactVerifyProvider` trả `MessageAndMetadata`, và `contentType` phải là `application/protobuf;message=.<gói>.<message>`. Chỉ ghi `application/protobuf` thì thân đạt nhưng metadata hỏng.
4. **Plugin tự tải trong lần chạy đầu**, ngay trong test của bên nghe. Trên Windows lần đó vượt giới hạn 5 giây mặc định của Vitest, nên test đặt giới hạn dài hơn. CI tải lại ở mỗi lần chạy, trừ khi lưu thư mục plugin vào bộ đệm.
5. **`typecheck` cần `@types/express`**: khai báo kiểu của `@pact-foundation/pact` nhập `express`, và `tsconfig.base.json` không bật `skipLibCheck`.
6. **Thiếu file hợp đồng thì bước xác minh hỏng** với `NoPactsFoundException`, đúng điều Task 15 đòi.
7. **Pact gửi số liệu dùng ẩn danh khi nạp plugin**, trừ khi `PACT_DO_NOT_TRACK=true`. `run.sh` đặt biến này.

## Evidence

Ngày chạy và ngày tra: 2026-12-26.

### Tra tài liệu (Step 1)

| Gói | Bản mới nhất | Phát hành | Nguồn |
| --- | --- | --- | --- |
| `@pact-foundation/pact` | 17.1.6 | 2026-12-22 | registry npm |
| Plugin `protobuf` của Pact | 0.8.1 | 2026-10-05 | <https://github.com/pact-foundation/pact-protobuf-plugin/releases> |
| `au.com.dius.pact.provider:junit5` | 4.7.7 | 2026-11-04 | Maven Central, <https://github.com/pact-foundation/pact-jvm/releases> |

- Plugin trong `pact-js`: <https://github.com/pact-foundation/pact-js/blob/master/docs/plugins.md>, mục "Asynchronous Messages". README của ví dụ `examples/plugins` ghi cùng API đó dùng được với plugin Protobuf; danh sách bản Pact được hỗ trợ trong README của plugin vẫn không nhắc `pact-js`.
- Cách khai message Protobuf và biến `PACT_PLUGIN_DIR` (mặc định `$HOME/.pact/plugins`): README của <https://github.com/pact-foundation/pact-protobuf-plugin>.
- Biểu thức so khớp: <https://github.com/pact-foundation/pact-plugins/blob/main/docs/matching-rule-definition-expressions.md>.
- Kiểm message và file hợp đồng cần plugin bằng Pact-JVM: <https://github.com/pact-foundation/pact-jvm/blob/master/provider/junit5/README.md>. Trang này nói phải cài plugin trước; mã của trình nạp plugin tự tải khi thiếu.
- `PACT_DO_NOT_TRACK`: mã nguồn trình nạp plugin, `drivers/rust/driver/src/metrics.rs` và `PluginMetrics.kt` trong <https://github.com/pact-foundation/pact-plugins>.

### Plugin tải về đâu, nặng bao nhiêu

| Hệ | Thư mục | Dung lượng của `protobuf-0.8.1` |
| --- | --- | --- |
| Windows | `<tools-dir>/pact/plugins`, đặt bằng `PACT_PLUGIN_DIR` | 9449 KiB |
| Linux của CI | mặc định, `.pact/plugins` trong thư mục người dùng của máy chạy | 9092 KiB |

Bản 0.8.1 không tải `protoc` về thư mục plugin. Ngoài file chạy và file khai báo của plugin, ở đó chỉ có các thư mục log (`logs/`, `protobuf-0.8.1/log/`) và chỉ mục plugin (`repository.index` cùng file `.sha256` của nó). `protoc` mà bên phát dùng để sinh mã Java do Maven tải vào kho Maven.

### Windows, Git Bash (Step 2 đến 5)

Lần chạy đầu bắt đầu khi thư mục plugin chưa có và đạt (thoát 0); dung lượng ở bảng trên là của lần đó. Đoạn dưới là lần chạy lại sau vòng soát, khi `run.sh` chỉ còn liệt kê thư mục của plugin; dung lượng lớn hơn vì file log của plugin dài thêm. Lược đi: dòng tên hệ thống, các dòng của `pnpm`, `buf`, `tsc` và Vitest, phần đầu của mỗi báo cáo xác minh và phần thời gian ở cuối dòng `Tests run`.

```text
$ bash spikes/pact-protobuf/run.sh; echo exit=$?
== consumer: test writes the contract
      Tests  1 passed (1)
contract written: pacts/spike-notification-spike-wallet-ledger.json
== plugin on disk
protobuf-0.8.1: 9454 KiB
== provider: valid message
  a completed transfer sample
    generates a message which
      has a matching body (OK)
      has matching metadata (OK)
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
== provider: message "amount-as-string" must be rejected because of amount
      has a matching body (FAILED)
      has matching metadata (OK)
    1.1) body: $.amount Expected and actual field have different types: 2:(amount, Varint, Integer64) and 2:(amount, LengthDelimited, Unknown)
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0
== provider: message "amount-zero" must be rejected because of amount
    1.1) body: $.amount Expected 0 to match '[1-9][0-9]*'
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0
== provider: message "transfer-id-empty" must be rejected because of transfer_id
    1.1) body: $.transfer_id Expected  to not be empty
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0
== spike passed
exit=0
```

### Linux của CI (Step 2 đến 5)

Job `pact-protobuf-spike` trên commit `a579020`, image `ubuntu-26.04`: [lần chạy 51874503915](https://github.com/TungPH7/wallet-platform/actions/runs/51874503915/job/160379186453), đạt. Lược như trên. Dòng `logs` là thư mục log của Pact, không phải plugin; bản `run.sh` của commit đó còn liệt kê nó:

```text
== system: Linux
      Tests  1 passed (1)
contract written: pacts/spike-notification-spike-wallet-ledger.json
== plugin on disk
logs: 4 KiB
protobuf-0.8.1: 9092 KiB
== provider: valid message
      has a matching body (OK)
      has matching metadata (OK)
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
== provider: message "amount-as-string" must be rejected because of amount
      has a matching body (FAILED)
      has matching metadata (OK)
    1.1) body: $.amount Expected and actual field have different types: 2:(amount, Varint, Integer64) and 2:(amount, LengthDelimited, Unknown)
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0
== provider: message "amount-zero" must be rejected because of amount
    1.1) body: $.amount Expected 0 to match '[1-9][0-9]*'
== provider: message "transfer-id-empty" must be rejected because of transfer_id
    1.1) body: $.transfer_id Expected  to not be empty
== spike passed
```

### Thiếu file hợp đồng

Chạy test bên phát khi `pacts/` không có, trên Windows:

```text
[ERROR] Tests run: 1, Failures: 0, Errors: 1, Skipped: 0
au.com.dius.pact.provider.junitsupport.loader.NoPactsFoundException:
No Pact files were found to verify
```

### Định dạng và lint của mã thử

Chạy trong `spikes/pact-protobuf/`. Cảnh báo duy nhất của ESLint nằm trong mã do `protoc-gen-es` sinh, không được commit. Đầu ra của Maven chỉ giữ dòng kết quả, đường dẫn viết lại thành tương đối:

```text
$ mise exec -- pnpm exec prettier --check consumer/src/transfer-handler.ts consumer/test consumer/package.json consumer/tsconfig.json consumer/buf.gen.yaml consumer/pnpm-workspace.yaml
All matched files use Prettier code style!
exit=0
$ mise exec -- pnpm exec eslint consumer/src consumer/test
consumer/src/gen/spike/v1/transfer_sample_pb.ts
  5:1  warning  Unused eslint-disable directive (no problems were reported)
✖ 1 problem (0 errors, 1 warning)
exit=0
$ mise exec -- mvn -B -ntp -f provider/pom.xml spotless:check
[INFO] Spotless.Java is keeping 2 files clean - 0 needs changes to be clean, 2 were already clean, 0 were skipped because caching determined they were already clean
[INFO] BUILD SUCCESS
exit=0
```

### `check.sh`

Chạy trên cây có mọi thay đổi của đơn vị; sau lần chạy này chỉ thêm đoạn kết quả dưới đây, rồi chạy lại một lần trước khi commit. Đầu ra rút gọn:

```text
$ mise exec -- pnpm docs:gen
docs-tools gen: 0 file(s) written, 25 up to date
$ bash scripts/check.sh; echo exit=$?
public-safety: no violations
Summary: 0 issues in 0 files
check-nx-projects: ok, 7 project targets present (3 Maven modules)
docs-tools check: ok, 122 topic and lab pages, 11 features, 51 other pages, 25 generated files up to date
== all checks passed
exit=0
```

Chạy lại sau bốn sửa của vòng soát, trước khi commit: `docs:gen` ghi 0 file, `check.sh` in `== all checks passed` và thoát 0.

## Vòng soát

Vòng soát độc lập đọc commit `6ccf0cd`: đạt về yêu cầu, một phát hiện mức Important và ba mức Minor, đều đã sửa.

1. Trang 0020 tự mâu thuẫn: các câu ngày 2026-12-12 vẫn viết ở thì hiện tại. Nay chúng ghi ngày và trỏ tới kết quả ở mục Confirmation; quyết định, các phương án và trạng thái không đổi.
2. Bản ghi thiếu lệnh và kết quả của Prettier, ESLint, Spotless, và không nhắc cảnh báo của ESLint.
3. Mô tả thư mục plugin thiếu thư mục log và chỉ mục plugin.
4. `run.sh` liệt kê thư mục `logs/` như một plugin.

## Docs touched

- `docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md`: kết quả điểm 1 của mục Confirmation; các câu ngày 2026-12-12 nói chưa thử ghi rõ ngày và trỏ tới kết quả đó.
- `CLAUDE.md`: thêm `spikes/pact-protobuf/` vào bản đồ thư mục.
- `changes/stage-1/units/02-pact-protobuf-spike.md`: bản ghi này.

## Self-check questions

1. Bước xác minh của bên phát đọc file hợp đồng mà không cần Kafka hay service thông báo chạy. Vậy nó chứng minh điều gì, và không chứng minh điều gì?
2. Bên phát đổi `amount` từ `int64` sang `string` nhưng giữ số trường 2. Bên nghe thấy gì trên message, và vì sao Pact nhận ra?
3. Vì sao `amount` bằng 0 và `transfer_id` rỗng không có mặt trên message proto3? Biểu thức nào trong hợp đồng bắt được chúng?
4. `buf breaking` cũng bắt được việc đổi kiểu của `amount`. Lỗi nào chỉ Pact bắt được?
5. Vì sao thư mục thử không nằm trong workspace pnpm và reactor Maven gốc? Cái giá là gì?

## Owner result

Chưa có.

## Review hours

Chưa có.
