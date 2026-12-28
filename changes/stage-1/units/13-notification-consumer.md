---
title: "Đơn vị 13: service thông báo, nghe sự kiện và lưu"
---

## Unit

- Số và tên: 13, service thông báo: nghe sự kiện và lưu.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 13.
- Nhánh: `stage-1/13-notification-consumer`, tạo từ `main` ở commit `744120a` (merge của pull request #34).
- Commit:
  - `feat: add notification service consuming transfer events`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 13`: liên kết pull request và kết quả CI.
  - Vòng sửa 1: `fix: retry when the schema registry gives no usable answer`, `fix: count a skipped message after its commit`, `build: clear old compiler output of the notification service`, `docs: record the fix round of stage 1 unit 13`.
  - Vòng sửa 2: `fix: retry when the schema in an answer is not text`, `docs: record fix round 2 of stage 1 unit 13`, `docs: record the ci run of fix round 2 of stage 1 unit 13`.
  - Vòng sửa 3, chỉ sửa câu chữ: `docs: name the image behind each slice proof of stage 1 unit 13`.

## Pull request

[Pull request #35](https://github.com/TungPH7/wallet-platform/pull/35). `check` và `gitleaks` đạt trên commit `9901d21`. Kết quả CI của commit cuối xem ở pull request #35.

## What changed and why

Chuyển tiền xong thì người nhận có một thông báo trong MongoDB. Đây là service TypeScript đầu tiên của dự án, `services/notification`, và là bên nghe Kafka đầu tiên.

- **Bên nghe** đọc `wallet.transfer-completed.v1`, giải mã bằng lược đồ lấy từ registry, lưu thông báo, rồi mới commit offset. `_id` là `event_id`, nên sự kiện tới hai lần vẫn chỉ thành một thông báo.
- **Message hỏng thì bỏ qua và đếm; phụ thuộc hỏng thì thử lại**, hết số lần thì tiến trình thoát với mã 1 mà không commit.
- **MongoDB** có tài khoản riêng cho service, `notification_app`, chỉ có quyền trên database `notification`.
- **Lát** có thêm container `notification`; `slice.sh up --all` nay dựng được cả service viết bằng Node.
- **`check.sh`** có thêm bước `coverage: typescript`; `check-nx-projects.sh` đòi mọi gói có `src/` phải vào cổng này.

Lựa chọn client Kafka: [0033](../../../docs/architecture/09-decisions/0033-node-kafka-client.md). Phần TypeScript của [0028](../../../docs/architecture/09-decisions/0028-test-coverage-gate.md) được viết lại theo cách đã chạy. Cả hai trang vẫn là `proposed`.

### Chủ dự án nên xem trước

1. **Dự án không dùng `kafkajs`, dù yêu cầu gốc nêu nó.** Không có bản phát hành nào từ tháng 2 năm 2023. Client của Confluent là module native: lúc cài và lúc dựng image, nó tải một file nhị phân từ GitHub, và script của gói không kiểm mã băm.
2. **MongoDB ngừng lâu thì `notification` khởi động lại liên tục.** Đó là hành vi đã định (0025 điểm 12): không thông báo nào mất, nhưng log và trạng thái container sẽ ồn.
3. **Message bị bỏ qua chỉ còn dấu vết trong log và metric.** Chưa có topic cho message hỏng ở chặng 1.
4. **Một kiểm tra đang có nhận thêm một ngoại lệ**, theo quyết định của phiên điều phối ở mục dưới.

### Quyết định của phiên điều phối

**`scripts/check-no-hardcoded-values.sh` không báo `'node:<module có sẵn>'`.**

- **Quyết gì:** `node:` theo sau bởi đúng tên một module có sẵn của Node, trong nháy đơn hoặc nháy kép, là lệnh nạp module. Ngoại lệ chỉ cho image tên `node`. Mọi chữ khác sau `node:` vẫn bị báo.
- **Vì sao:** kế hoạch định sẵn biến `NODE_BASE_IMAGE`, và image chính thức tên là `node`. Mọi dòng bị báo đều là lệnh nạp module, phần lớn ở file đã có từ trước; không có image nào viết cứng. Cách còn lại là ghi image thành `docker.io/library/node`, nhưng khi đó một `node:24` thật trong mã sẽ không bị thấy.
- **Cái giá nếu sai:** image viết là `node:<tên module có sẵn>` lọt qua. Image chính thức hiện không có nhãn nào như vậy.
- **Danh sách module** lấy từ Node mà `mise.toml` ghim. Node đó có trên mọi máy chạy kiểm tra, cả Git Bash lẫn CI, còn danh sách chép vào script sẽ cũ đi khi đổi phiên bản. Không đọc được danh sách thì script thoát 2.

### Lựa chọn khi làm

- **Hai điều kiện nội dung ngoài kế hoạch:** `amount` nhỏ hơn 1 và thiếu `occurred_at` cũng bị coi là message hỏng. Không có `occurred_at` thì không có `createdAt`.
- **Driver MongoDB 8 bỏ tác dụng của `timeoutMS`.** Mỗi thao tác có giới hạn cho từng chặng, và một giới hạn cho tổng, đều bằng `NOTIFICATION_MONGO_TIMEOUT_MS`.
- **Kho dữ liệu gọi `connect()` trước mỗi thao tác.** Test tìm ra: nếu MongoDB không có mặt ở lệnh đầu tiên, driver báo `Topology is closed` mãi, kể cả khi MongoDB đã chạy lại.
- **`GET /health/live` không phụ thuộc thứ gì.** Service khởi động được khi thiếu cả Kafka lẫn MongoDB, và tự nối sau.
- **Rời nhóm khi dừng có giới hạn**, `NOTIFICATION_SHUTDOWN_TIMEOUT_MS`. Khi không có Kafka, client mất hơn một phút để dừng ở lần thử đầu.
- **Kết nối HTTP nhàn rỗi được giữ 30 giây**, dài hơn 3 giây của cổng API. Đặt ở `NOTIFICATION_HTTP_KEEP_ALIVE_MS`.
- **Chỉ mục cho danh sách thông báo** được tạo cùng script tạo tài khoản, để Task 14 dùng.
- **`strictBuiltinIteratorReturn: false`** trong `tsconfig.json` của service: kiểu của `lru-cache` 10, do client registry kéo vào, không biên dịch được với tuỳ chọn này.

## Evidence

Các mục từ đây tới "Vòng sửa 1" ghi kết quả trước hai vòng sửa mã, với mã của commit `9901d21` hoặc bản nháp ngay trước nó. Kết quả sau đó nằm ở mục của từng vòng.

### Test của service

```text
$ bash scripts/nx-maven.sh run-many -t lint typecheck test -p notification      # thoát 0
 Test Files  6 passed (6)
      Tests  50 passed (50)
```

29 test không cần container. 21 test còn lại chạy với Kafka, schema registry và MongoDB thật:

- `storesNotificationForRecipient_IT05`
- `duplicateEventIsStoredOnce`
- `offsetIsCommittedOnlyAfterStore`
- `consumerStopsWithoutCommitWhenRetriesAreExhausted`
- `eventsPublishedWhileStoppedArriveAfterRestart_IT22`
- `newConsumerGroupStartsFromEarliest_IT22`
- `slowMongoWriteTimesOutAndCountsAsFailedAttempt`
- `slowSchemaRegistryIsRetriedNotSkipped`
- `malformedMessageDoesNotBlockThePartition: no frame`
- `malformedMessageDoesNotBlockThePartition: an empty value`
- `malformedMessageDoesNotBlockThePartition: a schema id that the registry does not have`
- `requiredIdsMustBeNonEmpty`
- `amountIsStoredAsInt64`
- `amountAboveSafeIntegerIsTreatedAsMalformed`
- `senderGetsNoNotification`
- `notificationKeepsTenantOfEvent`
- `createdAtIsOccurredAtOfTheEvent`
- `skippedMetricStartsAtZero`
- `appUserCannotReachOtherDatabases`
- `healthEndpointsReportReadiness`
- `answersWhileKafkaIsMissing`

Độ phủ: 97,59% dòng, 93,65% nhánh. `main.ts` tính là 0% dòng vì nó chỉ chạy trong tiến trình con.

### Test có bắt được lỗi không

Mỗi dòng là một lần sửa sai mã, chạy lại test canh chỗ đó, rồi hoàn nguyên. Cả chín lần test đều hỏng.

| Sửa sai | Test hỏng |
| --- | --- |
| Nhóm mới đọc từ cuối topic | `newConsumerGroupStartsFromEarliest_IT22` |
| Commit trước khi lưu | `offsetIsCommittedOnlyAfterStore`, `slowMongoWriteTimesOutAndCountsAsFailedAttempt` |
| Lưu `amount` bằng kiểu số mặc định của driver | `amountIsStoredAsInt64` |
| Coi registry không trả lời là message hỏng | `slowSchemaRegistryIsRetriedNotSkipped` |
| Danh sách không lọc theo tenant | `notificationKeepsTenantOfEvent` |
| Để driver tự nối | `offsetIsCommittedOnlyAfterStore` |
| `ready` không kiểm MongoDB | `healthEndpointsReportReadiness` |
| `ready` không kiểm nhóm bên nghe | `answersWhileKafkaIsMissing` |
| Không cộng 0 lúc khởi động | `skippedMetricStartsAtZero` |

### Bước độ phủ chặn được

Thêm tạm `src/untested.ts`, một hàm có 40 nhánh và không có test, rồi chạy `bash scripts/check.sh`: thoát 1 ở bước `coverage: typescript`, sau khi mọi bước trước đó đạt. Lý do trong log của target:

```text
All files          |   67.63 |    41.25 |   91.22 |   65.32 |
  untested.ts      |       0 |        0 |       0 |       0 | 2-123
ERROR: Coverage for lines (65.32%) does not meet global threshold (85%)
ERROR: Coverage for branches (41.25%) does not meet global threshold (80%)
```

Lần chạy đó không in hai dòng `ERROR` ra màn hình, nên bước này sau đó có thêm `--output-style=static`. Bỏ file đi thì `coverage-check` thoát 0.

Hai lần thử nữa: xoá số đo thì `coverage-check` thoát 1 với `ENOENT ... .vitest/blob`; bỏ script `coverage-check` khỏi `package.json` thì `check-nx-projects.sh` thoát 1:

```text
check-nx-projects: Nx has no project "notification" with the target "coverage-check" (it has src/; copy the script from another package.json, see decision 0028)
```

### Ngoại lệ của kiểm tra giá trị viết cứng

Các trường hợp mới trong `scripts/test/check-no-hardcoded-values.test.sh` viết trước. Với script chưa sửa, hai loại hỏng: lệnh nạp module bị báo nhầm, và script không từ chối khi thiếu danh sách module. Các trường hợp phải bị báo (`node:24`, `node:lts`, `node:${tag}`, `node:%s`, `node@sha256:...`, `node:fsx`, `node:test-image`, một image nằm cùng dòng với lệnh nạp module, ...) đạt cả trước lẫn sau. Sau khi sửa:

```text
$ bash scripts/test/check-no-hardcoded-values.test.sh
check-no-hardcoded-values.test.sh: ok
```

Trên mã thật, thêm tạm một dòng vào `services/notification/src/application.ts`, file cũng có `import ... from 'node:http'`:

```text
$ bash scripts/check-no-hardcoded-values.sh     # thoát 1
A container image named in the code; read it from deploy/versions.env:
services/notification/src/application.ts:27:const image = 'node:24-slim';
```

Bỏ dòng đó đi:

```text
$ bash scripts/check-no-hardcoded-values.sh     # thoát 0
check-no-hardcoded-values: ok, 16 values and 9 images not found in the code
```

### Trên lát

Lát dựng lại từ đầu, với image `notification` có mã của commit `9901d21`, trước vòng sửa 1. Mục này, hai mục Proof và mục "Chính sách khởi động lại và bộ nhớ" đều từ lần chạy đó. Image nào cho bằng chứng nào: bảng ở mục "Vòng sửa 2".

```text
$ bash scripts/slice.sh down --volumes
$ bash scripts/slice.sh up --all        # thoát 0
notification     running    healthy
wallet-ledger    running    healthy
api-gateway      running    healthy
```

Các container khác của lát cũng khoẻ hoặc đã xong. Nhóm bên nghe giữ cả ba partition (bỏ cột `CONSUMER-ID`, `HOST`):

```text
$ docker exec wallet-platform-kafka-1 bash -c "/opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group notification"
GROUP         TOPIC                         PARTITION  CURRENT-OFFSET  LOG-END-OFFSET  LAG
notification  wallet.transfer-completed.v1  0          1               1               0
notification  wallet.transfer-completed.v1  1          -               0               -
notification  wallet.transfer-completed.v1  2          -               0               -
```

### Proof IT-05

Người dùng mẫu `an` đăng nhập qua Keycloak (authorization code với PKCE) rồi chuyển 1000 đồng qua cổng API cho ví của `binh`:

```text
POST /v1/transfers 201 {"transferId":"2aa4cb7c-...","amount":1000,"currency":"VND","fromWalletNumber":"0000000001","toWalletNumber":"0000000002","createdAt":"2026-12-28T09:24:52.320016Z"}
```

MongoDB có đúng một tài liệu, cho `binh`, với `createdAt` là lúc lệnh chuyển được ghi:

```text
{
  _id: '747b1aab-1c50-4c1c-b872-9a1ef06cfebd',
  tenantId: 'alpha',
  recipientSubject: '9c2d5e7f-8a10-4b6e-b3f4-6e1a2c8d9b02',
  type: 'TRANSFER_RECEIVED',
  currency: 'VND',
  fromWalletNumber: '0000000001',
  createdAt: ISODate('2026-12-28T09:24:52.320Z'),
  amount: Long('1000')
}
```

Kết quả: đạt

### Proof IT-22

Dừng container MongoDB, chuyển tiền thêm một lần, chờ, rồi bật lại MongoDB:

```text
attempt 5 of 5 failed (topic wallet.transfer-completed.v1, partition 0, offset 1): Socket 'connect' timed out after 1999ms (connectTimeoutMS: 2000)
giving up without committing the offset (topic wallet.transfer-completed.v1, partition 0, offset 1)
```

Docker bật lại container hai lần trong lúc MongoDB ngừng (`RestartCount` từ 0 lên 2). Sau khi MongoDB chạy lại, sự kiện được lưu đúng một lần: collection có hai tài liệu cho hai lệnh chuyển, `CURRENT-OFFSET` là 2, `LAG` là 0. Phần bên nghe bị dừng rồi bật lại, và phần nhóm mới, do hai test `_IT22` kiểm.

Kết quả: đạt

### Chính sách khởi động lại và bộ nhớ

```text
$ docker inspect -f 'user={{.Config.User}} health={{.State.Health.Status}} restart={{.HostConfig.RestartPolicy.Name}} retries={{.HostConfig.RestartPolicy.MaximumRetryCount}} restarts={{.RestartCount}}' wallet-platform-notification-1
user=10001:10001 health=healthy restart=on-failure retries=0 restarts=0
```

`docker stop` kết thúc trong dưới 1 giây với mã 0, và container ở lại trạng thái dừng. Mức dùng bộ nhớ khi nghỉ: khoảng 78 MiB, so với giới hạn 256 MiB của container. Trong image có module native cho Linux, và nó chạy với glibc của image; `image/node_modules` lấy từ máy dựng không có file nhị phân nào.

### MongoDB trên CI

[Production notes của MongoDB](https://www.mongodb.com/docs/manual/administration/production-notes/) (đọc ngày 2026-12-28): `mongod` 9.0 tự thoát trên kernel 6.19 tới 7.0.13; trên kernel Ubuntu mang tên dạng `7.0.0-XX-generic`, 9.0.0 tới 9.0.3 tự thoát, từ 9.0.4 thì chạy được. Bản đang ghim là 9.0.9. Log CI ghi image `ubuntu-26.04`, phiên bản `20261214.36.1`; [README của image đó](https://github.com/actions/runner-images/blob/ubuntu26/20261214.36/images/ubuntu/Ubuntu2604-Readme.md) ghi kernel `7.0.0-1024-azure`. Log không in kernel, nên số kernel là theo README đó.

MongoDB bật được trên CI. Log của `check` trên commit `9901d21`, không có test nào bị bỏ qua:

```text
 ✓ test/notification-service.spec.ts (21 tests) 71837ms
 Test Files  6 passed (6)
      Tests  50 passed (50)
All files          |   96.37 |    93.65 |   92.85 |   97.59 |
```

### `check.sh`

```text
$ bash scripts/check.sh     # thoát 0
== all checks passed
```

Lần chạy trước đó thoát 1 ở bước cuối, `source: no hard-coded tenant or image`, vì các lệnh nạp module ở trên; đó là lý do có quyết định của phiên điều phối.

### Vòng sửa 1

Vòng soát độc lập tìm ra một lỗi quan trọng và sáu lỗi nhỏ.

**Lỗi quan trọng: sự kiện hợp lệ bị bỏ qua khi registry trả lời 200 bằng thứ không phải lược đồ.** Mã cũ liệt kê các lỗi của registry mà nó biết, và coi mọi lỗi khác là message hỏng. Một trang bảo trì đủ để mất thông báo. Client còn giữ câu trả lời xấu, nên message sau cũng mất dù registry đã chạy lại. Điều này trái 0025 điểm 12.

Quy tắc nay đảo lại: message chỉ bị coi là hỏng khi biết chắc; mọi lỗi khác được thử lại. Câu trả lời xấu bị xoá khỏi bộ nhớ đệm. Bảng phân loại ở [0033](../../../docs/architecture/09-decisions/0033-node-kafka-client.md).

| Lỗi nhỏ | Đã làm |
| --- | --- |
| `dist/` giữ file cũ, và file cũ vào image | Script `build` xoá `dist/` trước |
| Message bị bỏ qua có thể được đếm nhiều lần | Ghi log và đếm sau khi commit |
| Sai số issue của KafkaJS | Sửa ở 0033 và ở trang `kafkajs` |
| Cái giá của mã 40403 chưa được nêu | Thêm vào Consequences của 0033 |
| Lỗi không cứu được của client Kafka không làm tiến trình thoát | Nêu trong README của service; chưa đổi mã |
| Chú thích khó đọc trong `check-nx-projects.sh` | Viết lại |

Test viết trước, chạy trên mã cũ:

```text
      Tests  18 failed | 64 passed (82)
   × 200 with a web page is a failure of the registry, and is forgotten
   × a redirect to a login page is a failure of the registry, and is forgotten
   × unusableRegistryAnswerIsRetriedNotSkipped
   × counts and logs a malformed message once when its commit fails at first
```

(bốn trong 18 dòng). Sau khi sửa:

```text
$ bash scripts/nx-maven.sh run-many -t lint typecheck test -p notification      # thoát 0
      Tests  83 passed (83)
All files          |   96.98 |    93.97 |   93.75 |   97.98 |
```

`unusableRegistryAnswerIsRetriedNotSkipped` chạy với container thật: registry trả trang bảo trì, hai sự kiện tới, không sự kiện nào bị bỏ qua và metric giữ 0. Khi registry chạy lại, mỗi sự kiện được lưu đúng một lần.

Phá mã để kiểm test, mỗi lần một chỗ, rồi hoàn nguyên:

| Sửa sai | Số test hỏng |
| --- | --- |
| Coi mọi lỗi khác là message hỏng, như cũ | 15 |
| Không xoá câu trả lời xấu khỏi bộ nhớ đệm | 13 |
| Coi mọi mã lỗi của registry là message hỏng | 5 |
| Đếm trước khi commit | 3 |

Lát dựng lại từ đầu với image mới, có mã của commit `fd1ead4` (`down --volumes`, `up --all` thoát 0, `notification` khoẻ và giữ cả ba partition). Một lệnh chuyển qua cổng API:

```text
POST /v1/transfers 201 {"transferId":"9301263b-...","amount":1000,...,"toWalletNumber":"0000000002","createdAt":"2026-12-28T10:39:06.544327Z"}
```

thành đúng một thông báo cho `binh` (`_id` là `166f08a2-b4d0-4934-8972-794aff792f3c`, `amount: Long('1000')`), `LAG` là 0. Log của service không có cảnh báo hay lỗi nào. Liệt kê `dist` trong container: không còn `untested.js`, file có trong image trước. Sau đó lát được gỡ cùng dữ liệu. Lần này không dừng MongoDB.

```text
$ bash scripts/check.sh     # thoát 0
== all checks passed
```

[Lần chạy CI](https://github.com/TungPH7/wallet-platform/actions/runs/52279623040) trên commit `ff13723`: `check` và `gitleaks` đạt. Log của `check`:

```text
 ✓ test/notification-service.spec.ts (25 tests) 72928ms
    ✓ unusableRegistryAnswerIsRetriedNotSkipped 734ms
       Tests  83 passed (83)
```

### Vòng sửa 2

Lần soát lại kết luận vòng 1 đạt và nêu thêm bốn điểm nhỏ.

**Lược đồ không phải chữ vẫn bị coi là lược đồ hợp lệ.** `JSON.parse` nhận cả `null`, số và `true`, nên câu trả lời như `{"schema":null}` làm sự kiện bị bỏ qua và ở lại trong bộ nhớ đệm. Phía Protobuf cũng có lỗ này: `Buffer.from` nhận một danh sách byte. Bộ giải mã nay kiểm `schema` là chữ trước khi xét loại lược đồ; không phải chữ thì thử lại và xoá câu trả lời khỏi bộ nhớ đệm.

| Điểm còn lại | Đã làm |
| --- | --- |
| Trang `kafka` ghi thứ tự log, đếm, commit | Sửa thành commit trước; 0025 điểm 12 cũng ghi thứ tự cũ và được sửa |
| Cái giá của lược đồ có luật dành cho bên đọc chưa được nêu | Thêm vào Consequences của 0033 |
| Mô tả pull request có số cũ | Cập nhật số, và nêu việc xảy ra khi registry trả lời thứ không dùng được |

Bảy trường hợp mới viết trước, chạy riêng `transfer-event.decoder.spec.ts` trên mã cũ:

```text
      Tests  7 failed | 36 passed (43)
   × 200 with another schema as a list of bytes is a failure of the registry, and is forgotten
   × 200 with null as the schema, without a kind is a failure of the registry, and is forgotten
```

(hai trong bảy dòng). Sau khi sửa, 43 test của file này đạt. Mọi test của service, trong đó 25 test chạy với container thật:

```text
$ bash scripts/nx-maven.sh run-many -t lint typecheck test -p notification      # thoát 0
      Tests  90 passed (90)
All files          |      97 |    94.11 |   93.75 |      98 |
```

**Không có lần chạy lát nào trên mã cuối cùng.** Bằng chứng trên lát đến từ hai image cũ hơn:

| Bằng chứng trên lát | Mã trong image |
| --- | --- |
| Một lệnh chuyển thành đúng một thông báo | `9901d21` (mục "Proof IT-05"), rồi `fd1ead4` (vòng sửa 1) |
| Dừng MongoDB: container tự khởi động lại, sự kiện được lưu đúng một lần | chỉ `9901d21` (mục "Proof IT-22") |

Sau `fd1ead4`, mã chạy thật chỉ thêm hai dòng đầu của `readSchema` (`transfer-event.decoder.ts`, dòng 128 và 129: một chú thích và phép kiểm).

Trên mã cuối cùng, các test sau kiểm việc MongoDB ngừng hay chậm, với MongoDB thật:

- `consumerStopsWithoutCommitWhenRetriesAreExhausted`: MongoDB dừng, tiến trình thoát với mã 1 và không commit; bật lại cả hai thì sự kiện được lưu đúng một lần.
- `offsetIsCommittedOnlyAfterStore`: mất kết nối tới MongoDB thì chưa commit; nối lại thì lưu rồi mới commit.
- `slowMongoWriteTimesOutAndCountsAsFailedAttempt`: MongoDB trả lời chậm thì tính là một lần thử hỏng.
- `healthEndpointsReportReadiness`: MongoDB dừng thì `/health/ready` trả 503, chạy lại thì trả 200.

Việc Docker tự bật lại container không có test nào kiểm; bằng chứng của nó là lần chạy trên image `9901d21`.

```text
$ bash scripts/check.sh     # thoát 0
== all checks passed
```

[Lần chạy CI](https://github.com/TungPH7/wallet-platform/actions/runs/52287738111) trên commit `79b46fe`: `check` và `gitleaks` đạt. Log của `check`:

```text
 ✓ test/notification-service.spec.ts (25 tests) 77865ms
      Tests  90 passed (90)
```

## Docs touched

- `docs/architecture/09-decisions/0033-node-kafka-client.md`: trang mới.
- `docs/architecture/09-decisions/0028-test-coverage-gate.md`: phần TypeScript. `0020-...`: bên nghe đã xây. `0025-...`: điểm 12, thứ tự khi bỏ qua message.
- `docs/topics/backend-polyglot/nestjs.md`, `docs/topics/backend-polyglot/kafkajs.md`, `docs/topics/data/mongodb.md`: nội dung đầu tiên.
- `docs/topics/messaging/kafka.md`: mục "Bên nghe". `docs/topics/testing/integration-testing.md`: test bằng TypeScript, mã thoát của tiến trình. `docs/topics/distributed-systems/eventual-consistency.md`: chặng cuối đã có.
- `docs/how-to/run-the-slice.md`, `docs/how-to/run-checks.md`, `CLAUDE.md`, `services/notification/README.md`.
- `docs/features/notifications/`: trạng thái `in-progress`.
- `docs/STATUS.md` và mục lục trang quyết định: sinh lại.

## Self-check questions

1. Bên nghe lưu xong rồi chết trước khi commit. Kể tiếp chuyện xảy ra, và chỗ nào giữ cho chỉ có một thông báo?
2. Schema registry trả 404 và schema registry không trả lời: vì sao một bên bị bỏ qua, một bên được thử lại?
3. Vì sao tiến trình phải thoát khi hết số lần thử, thay vì bỏ qua message hay chờ mãi?
4. Metric được cộng 0 lúc khởi động. Cảnh báo nào sẽ sai nếu không làm vậy?
5. MongoDB trả lỗi hết giờ cho một lần ghi. Thông báo đã được lưu hay chưa?
6. Vì sao số tiền phải so ở kiểu `bigint` trước khi đổi sang `number`?

## Owner result

Chưa có.

## Review hours

Chưa có.
