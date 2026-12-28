---
title: "Đơn vị 11: schema registry và chế độ tương thích"
---

## Unit

- Số và tên: 11, schema registry và chế độ tương thích.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 11.
- Nhánh: `stage-1/11-schema-registry`, tạo từ `main` ở commit `d62e07c` (merge của pull request #30).
- Commit:
  - `feat: add schema registry with backward-transitive compatibility`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 11`: liên kết pull request.
  - `test: show that the registry compares with every earlier version`: vòng sửa sau soát.
  - Merge `main` ở `ee37ee5` (đơn vị 11a) vào nhánh.
  - `docs: record the merge of unit 11a into stage 1 unit 11`: bản ghi này.
  - `docs: record the ci run of stage 1 unit 11`: kết quả CI sau khi merge `main`.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/31>. `check` từng đỏ trên commit `74fa1ef`; lý do và kết quả sau đó ở mục [CI](#ci). Kết quả CI của commit cuối xem ở pull request #31.

## What changed and why

Lược đồ của sự kiện chuyển tiền nay được một schema registry canh, theo đề xuất của [0020](../../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md):

- **Lát có Confluent Schema Registry.** Container `register-schemas` đặt `BACKWARD_TRANSITIVE` rồi đăng ký lược đồ mỗi khi bật lát.
- **Message trong lát có khung của Confluent**: một byte 0, mã lược đồ, vị trí message, rồi nội dung như trước.
- **Sổ cái không tự đăng ký lược đồ.** Lược đồ chưa có thì sự kiện chờ trong outbox.
- **Registry chậm hay ngừng không chặn chuyển tiền.** Lời gọi tới nó bị ngắt sau 2 giây.

`OutboxRelay` và `OutboxWriter` không đổi. Giải thích: trang [Apache Kafka](../../../docs/topics/messaging/kafka.md#schema-registry).

### Chủ dự án nên xem trước

1. **Một thư viện trong jar của sổ cái theo Confluent Community License**, không phải Apache 2.0 như 0020 viết trước đây: `kafka-protobuf-provider`, phụ thuộc bắt buộc của serializer. Dùng thì được; đẩy image của sổ cái lên registry công khai thì phải kèm đoạn thông báo giấy phép. Việc này chưa làm; Task 22 và Task 25 của kế hoạch nay có yêu cầu đó.
2. **Một lần gửi hỏng nay lâu nhất 7 giây** thay vì 5, và giữ một kết nối cơ sở dữ liệu suốt thời gian đó. Chỉ xảy ra khi service chưa có mã lược đồ.
3. **Service vừa khởi động cần registry để gửi sự kiện đầu tiên.** Sau đó registry ngừng cũng không sao.

### Lựa chọn khi làm

- **Hỏi mã của đúng lược đồ mà service được dựng cùng**, không lấy "phiên bản mới nhất". Nhờ vậy message luôn mang mã của lược đồ đã ghi ra nó, kể cả khi topic đã có phiên bản mới hơn.
- **Service tự ngắt cả lời gọi khi hết `request-timeout`.** Thư viện chỉ giới hạn lúc nối và từng lần đọc, nên một máy chủ trả lời nhỏ giọt giữ được nó mãi. Việc tự thử lại của thư viện bị tắt, vì chu kỳ sau của outbox đã là lần thử lại.
- **Subject cố định là tên topic thêm `-value`.** Mặc định của thư viện bản 8.4.1 hỏi registry thêm một lời gọi để tìm subject.
- **Giá trị mặc định của `serializer` vẫn là `plain`**; lát đặt `registry`. Test cũ không đổi.
- **Registry không mở cổng ra máy.** Chưa có gì trên máy cần nó.
- **`slice.sh` được sửa.** `register-schemas` chờ `create-topics`, nên khi `create-topics` hỏng thì chính `docker compose up` báo lỗi, và script cũ không nêu tên hay log của container hỏng.

### Thay đổi không tương thích dùng trong test

Đổi `amount` từ `int64` sang `string`. Trang của Confluent: "A new field can't reuse a field number if it has a different type", và `int64`, `string` nằm ở hai nhóm kiểu khác nhau (<https://docs.confluent.io/platform/current/schema-registry/fundamentals/serdes-develop/index.html>, đọc ngày 2026-12-28).

## Evidence

### Test viết trước

Chạy khi `register-schemas.sh` và lớp `RegistryTransferEventSerializer` còn rỗng:

```text
$ mise exec -- mvn -pl services/wallet-ledger -am test -Dtest='SchemaCompatibilityTest,RegistryRelayTest,RegistryTransferEventSerializerTest,SchemaRegistryPropertiesTest' -Dsurefire.failIfNoSpecifiedTests=false
Tests run: 11, Failures: 5, Errors: 5, Skipped: 0
```

| Test | Hỏng vì |
| --- | --- |
| `subjectUsesBackwardTransitive` | 404, subject không có chế độ riêng |
| `incompatibleSchemaIsRejectedByRegistry` | 404, subject chưa có |
| `compatibleSchemaIsAccepted` | Phiên bản là `[1]`, không phải `[1, 2]` |
| `registerSchemasIsIdempotent` | 404, subject chưa có |
| `relayPublishesFramedMessage` | `Error deserializing Protobuf message`: message không có khung |
| `relayDoesNotRegisterSchemasAtRuntime` | Hết 60 giây chờ: sự kiện được gửi dù chưa có lược đồ |
| `slowSchemaRegistryTimesOutAndRowStaysUnpublished` | Hết 60 giây chờ: lần gửi không hỏng |

`incompatibleSchemaIsRejectedByRegistry` và `registerSchemasIsIdempotent` hỏng trước khi tới phần khẳng định chính; phần "Phá mã" chứng minh phần đó.

### Phá mã để kiểm test

Phá từng chỗ, chạy các lớp test canh chỗ đó, rồi trả về như cũ:

| Phá | Test hỏng |
| --- | --- |
| Bật tự đăng ký lược đồ | `relayDoesNotRegisterSchemasAtRuntime` |
| Service không yêu cầu chuẩn hoá lược đồ | `relayPublishesFramedMessage` và hai test khác của `RegistryRelayTest` |
| Bỏ giới hạn của cả lời gọi, giữ giới hạn của thư viện | `limitCoversTheWholeCall` |
| Bỏ mọi giới hạn | `slowSchemaRegistryTimesOutAndRowStaysUnpublished`, `limitCoversTheWholeCall` |
| Không ngắt lời gọi đã bỏ | `limitCoversTheWholeCall` |
| Để thư viện tự thử lại | `failuresDoNotTellThePayload` |
| Để thư viện tự tìm subject | `asksTheRegistryOnceForTheIdOfItsSchema` |
| Gửi message không khung | `relayPublishesFramedMessage`, `asksTheRegistryOnceForTheIdOfItsSchema` |
| Script đặt `BACKWARD` | `subjectUsesBackwardTransitive`, `schemaIsComparedWithEveryEarlierVersion` (thêm ở vòng sửa) |
| Script đặt `NONE` | `incompatibleSchemaIsRejectedByRegistry`, `subjectUsesBackwardTransitive` |
| Script đăng ký một lược đồ khác ở mỗi lần chạy | `registerSchemasIsIdempotent`, `compatibleSchemaIsAccepted` |
| Script không yêu cầu chuẩn hoá | `relayPublishesFramedMessage` và hai test khác của `RegistryRelayTest` |
| Script dùng sai tên subject | `relayPublishesFramedMessage`, `registerSchemasIsIdempotent` và các test khác |

Lần đầu, bỏ giới hạn của cả lời gọi làm `limitCoversTheWholeCall` treo mãi thay vì hỏng; test nay có giới hạn 30 giây. Cũng ở bước này, log cho thấy thư viện mặc định gọi registry thêm một lần để tìm subject; subject được cố định và `asksTheRegistryOnceForTheIdOfItsSchema` được thêm.

### Registry chậm

`slowSchemaRegistryTimesOutAndRowStaysUnpublished`: giới hạn 1 giây, câu trả lời chậm 3 giây. Bốn lần gửi liền nhau đều hỏng trong mức 1,5 giây; hai lệnh `POST /v1/transfers` trong lúc đó trả 201; bỏ độ chậm thì cả hai sự kiện được gửi ở chu kỳ sau.

### Lát

```text
$ bash scripts/slice.sh down --volumes && bash scripts/slice.sh up --all
thoát 0
$ bash scripts/slice.sh status
create-topics    exited     đã xong
kafka            running    healthy
keycloak         running    healthy
mongodb          running    healthy
postgres         running    healthy
register-schemas exited     đã xong
schema-registry  running    healthy
wallet-ledger    running    healthy
$ (trong container schema-registry) GET /subjects, /config/<subject>, /subjects/<subject>/versions
["wallet.transfer-completed.v1-value"]
{"compatibilityLevel":"BACKWARD_TRANSITIVE"}
[1]
```

`up` lần hai thoát 0 và subject vẫn chỉ có phiên bản 1. Chèn một hàng thử vào `outbox_event` thì sổ cái gửi nó, và message trên topic có khung:

```text
00 00 00 00 01 00 0a 04 74 65 73 74
```

Một lần chạy lát trước đó không được tính: nó bắt đầu khi lần phá mã cuối chưa xong, nên dùng script đã bị phá.

Phá từng file rồi chạy `up`, sau đó trả về như cũ (so từng byte) và `up` lại thoát 0:

| Phá | Kết quả |
| --- | --- |
| `create-topics.sh` thoát 1 | `up` thoát 1, `create-topics failed`, in log của nó |
| `amount` thành `string` | `up` thoát 1, `register-schemas failed`, `status 409`, `FIELD_SCALAR_KIND_CHANGED` |
| File `.proto` không đọc được | `up` thoát 1, `register-schemas failed`, `status 422` |

Test mới trong `scripts/test/slice.test.sh` hỏng hai chỗ với `slice.sh` cũ và đạt với bản mới.

Lát và dữ liệu của lần thử đã xoá bằng `down --volumes`.

### Bộ nhớ

Khi nghỉ, registry dùng khoảng 263 MiB và cả lát, kể cả `wallet-ledger`, khoảng 1,8 GiB. Mức của thiết kế mục 3 là khoảng 8 GB: đạt.

### Dung lượng ổ đĩa

Sau khi tải image của registry, cả hai ổ vẫn trên ngưỡng.

### Cổng độ phủ: khai `maxsize`

Lần chạy `check.sh` đầu tiên không có gì chạy cạnh nó thoát 1, ở bước độ phủ:

```text
RequireFilesSize failed with message: ...
<repo>/services/wallet-ledger/target/jacoco.exec size (10719) too large. Max. is 10000
```

Quy tắc này dùng để bắt file số đo rỗng ([0028](../../../docs/architecture/09-decisions/0028-test-coverage-gate.md)) và chỉ khai `minsize`. Mức 10000 byte là mặc định của plugin. File của `wallet-ledger` lớn dần theo số lớp: 9803 byte sau đơn vị 10, 10719 byte nay. Agent làm task dừng và báo.

- **Quyết định** (phiên điều phối, ngày 2026-12-28): khai `maxsize` cho quy tắc `requireFilesSize` của `coverage-data`. Ngưỡng của `jacoco:check` không đổi.
- **Lý do**: quy tắc có để bắt file rỗng hoặc thiếu; không ai chọn mức trần 10000 byte.
- **Cái giá nếu sai**: không mất gì mà cổng này cần bắt, miễn là file rỗng vẫn làm nó hỏng.

Kiểm sau khi sửa, với `jacoco.exec` của `platform-support` bị thay bằng file 0 byte:

```text
$ mise exec -- mvn -pl services/wallet-ledger enforcer:enforce@coverage-data       (file thật, 10719 byte)
thoát 0; Rule 1: ...RequireFilesSize passed
$ mise exec -- mvn -pl libs/java/platform-support enforcer:enforce@coverage-data   (file 0 byte)
thoát 1
Rule 1: org.apache.maven.enforcer.rules.files.RequireFilesSize failed with message:
platform-support: the last test run recorded no coverage (target/jacoco.exec is empty or missing). ...
<repo>/libs/java/platform-support/target/jacoco.exec size (0) too small. Min. is 1
$ mise exec -- mvn -pl libs/java/platform-support -am test                         (lấy lại file thật)
thoát 0
$ mise exec -- mvn -pl libs/java/platform-support enforcer:enforce@coverage-data
thoát 0
```

Plugin nhận giá trị đã khai, `9223372036854775807`.

### Vòng sửa sau soát

Vòng soát đạt, với năm điểm nhỏ. Cả năm đã sửa:

- **Phần "transitive" nay có test theo hành vi**, `schemaIsComparedWithEveryEarlierVersion`: phiên bản 1 có trường `int64`, phiên bản 2 bỏ trường, phiên bản 3 dùng lại số đó cho `string`. Test dùng chế độ mà script đã đặt, trên một subject riêng.
- **Trang Event-driven design và 0032** nói đúng những dòng log xuất hiện khi schema registry hỏng. Trước đó hai trang nói chỉ có một dòng.
- **Trang Chạy các kiểm tra** nêu Kafka và schema registry trong các container mà test của sổ cái bật.
- **0020** liệt kê đủ tám thư viện của Confluent trong jar, nơi đọc giấy phép của từng cái, và ghi rõ câu nào là cách hiểu của người viết. Task 22 và Task 25 của kế hoạch nhận yêu cầu kèm thông báo giấy phép.
- **Một comment bị ngắt dòng sai** trong `RegistryTransferEventSerializer` được viết lại.

```text
$ mise exec -- mvn -pl services/wallet-ledger -am test -Dtest=SchemaCompatibilityTest -Dsurefire.failIfNoSpecifiedTests=false     (script đặt BACKWARD)
Tests run: 5, Failures: 2, Errors: 0, Skipped: 0
schemaIsComparedWithEveryEarlierVersion: expected: 409 but was: 200
subjectUsesBackwardTransitive: hỏng
$ mise exec -- mvn -pl services/wallet-ledger -am test -Dtest='SchemaCompatibilityTest,RegistryTransferEventSerializerTest' -Dsurefire.failIfNoSpecifiedTests=false     (script thật)
Tests run: 8, Failures: 0, Errors: 0, Skipped: 0
```

Log khi registry hỏng, xem trong lát với sổ cái vừa khởi động lại và một hàng chờ gửi:

| Cách làm hỏng | Dòng của `RestService` |
| --- | --- |
| Dừng container của registry | `ERROR` kèm stack trace, rồi `WARN` |
| Registry đang khởi động, chưa nhận kết nối | `ERROR` kèm stack trace, rồi `WARN` |
| Tạm dừng container (`docker pause`) | `WARN` |
| Xoá subject | Không có |

Cả bốn lần đều có dòng cảnh báo nêu `event_id`, và không dòng nào chứa khoá hay nội dung của sự kiện.

### Toàn bộ kiểm tra

```text
$ mise exec -- mvn -q -pl services/wallet-ledger -am verify      (trước khi khai maxsize)
thoát 0; sổ cái: 368 test, 0 hỏng, 0 lỗi
$ bash scripts/check.sh                                          (sau khi khai maxsize)
== all checks passed
thoát 0; sổ cái: 368 test, 0 hỏng, 0 lỗi
$ bash scripts/check.sh                                          (sau vòng sửa)
== all checks passed
thoát 0; sổ cái: 369 test, 0 hỏng, 0 lỗi
$ bash scripts/check.sh                                          (sau khi merge main, có đơn vị 11a)
== all checks passed
thoát 0; sổ cái: 369 test, 0 hỏng, 0 lỗi; bước nx: 118 task trong một lượt, 0 kết quả mất
```

Độ phủ của `wallet-ledger`: 957/979 dòng (97,8%), 286/298 nhánh (96,0%) ở lần chạy cuối. Ngưỡng: 85% dòng, 80% nhánh.

Sau lần chạy cuối chỉ có bản ghi đơn vị được sửa.

### CI

Trên `74fa1ef`, commit của vòng sửa, `gitleaks` xanh nhưng **`check` đỏ** (lần chạy 52189327776):

```text
dev.walletplatform:contracts-events:install
The packaging plugin for project contracts-events did not assign a file to the build artifact
```

369 test của sổ cái đã qua trong lần đó; các bước sau bước `nx` không chạy. Nguyên nhân không nằm ở thay đổi của đơn vị này: bộ chạy Maven của Nx làm mất kết quả của task, và Nx chạy lại chúng sai thứ tự. `main` cũng đỏ vì lỗi này. [Đơn vị 11a](11a-ci-install-race.md) xử lý nó, rồi `main` được merge vào nhánh.

Kiểm phần của đơn vị này với cách xử lý đó:

- Test và hàm hỗ trợ mới không mở tiến trình `java` nào trên máy. Registry và `register-schemas.sh` chạy trong container, không nhận biến môi trường của máy.
- `services/wallet-ledger/project.json` giữ `"..."`, nên `JDK_JAVA_OPTIONS` vẫn là đầu vào của các target của sổ cái.
- Lần chạy `check.sh` ở trên chạy cả 369 test của sổ cái, không lấy từ cache, và có 0 dòng `Picked up JDK_JAVA_OPTIONS`.

Sau khi merge `main`, trên `9ef318b` (lần chạy 52217399520): `check` và `gitleaks` xanh. Đọc từ log đầy đủ của job `check`:

| Bước | Lượt | Kết quả mất | `Picked up JDK_JAVA_OPTIONS` | Test của sổ cái |
| --- | --- | --- | --- | --- |
| `nx` | 1 (118 task Maven) | 0 | 0 | 369 qua, 0 hỏng, 0 lỗi, 0 bỏ qua |
| `coverage` | 1 (2 task) | 0 | 0 | không chạy test |

Commit sau đó chỉ sửa bản ghi này.

## Docs touched

- `docs/topics/messaging/kafka.md`: phần Schema registry; giới hạn thời gian của một lần gửi, gồm lời gọi tới registry.
- `docs/topics/messaging/event-driven-design.md`, `docs/topics/testing/integration-testing.md`: serializer mới, test mới.
- `docs/how-to/run-the-slice.md`: registry, `register-schemas`, cách sửa lược đồ, lỗi mới, thời gian chờ tối đa.
- `docs/how-to/run-checks.md`: điều `slice.test.sh` kiểm thêm.
- `docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md`: kết quả của Confirmation điểm 4, bộ nhớ đo được, giấy phép của từng thư viện. Vẫn `proposed`.
- `docs/architecture/09-decisions/0028-test-coverage-gate.md`: vì sao quy tắc `requireFilesSize` khai `maxsize`. Vẫn `proposed`.
- `docs/architecture/09-decisions/0032-outbox-relay-lock-and-order.md`: kết nối bị giữ lâu nhất bao lâu.
- `docs/architecture/workspace.dsl`, `docs/architecture/c4-views.md`: thêm schema registry.
- `services/wallet-ledger/README.md`: hai biến mới, cách chạy ngoài lát.
- `changes/stage-1/plan.md`: một yêu cầu về thông báo giấy phép ở Task 22 và một ở Task 25.
- `CLAUDE.md`: bảng lệnh, bản đồ thư mục.

## Self-check questions

1. Message có khung thì bên nghe cần gì để đọc nó? Bên nghe không biết khung thì thấy gì?
2. `BACKWARD_TRANSITIVE` cho nâng bên nào trước? Khi nào nó từ chối một thay đổi mà `BACKWARD` nhận?
3. Vì sao script đặt chế độ tương thích trước khi đăng ký, và vì sao service không được tự đăng ký?
4. Registry ngừng một giờ. Service đang chạy ra sao, service vừa khởi động ra sao, người chuyển tiền thấy gì?
5. Giới hạn đọc 2 giây của một HTTP client vì sao chưa phải là giới hạn 2 giây của cả lời gọi?
6. Đổi `int64` sang `int32`: registry nhận, `buf breaking` từ chối. Vì sao, và vì sao giữ cả hai?

## Owner result

Chưa có.

## Review hours

Chưa có.
