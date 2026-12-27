---
title: "Đơn vị 10: outbox và phát sự kiện ra Kafka"
---

## Unit

- Số và tên: 10, outbox và phát sự kiện ra Kafka.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 10.
- Nhánh: `stage-1/10-outbox-kafka`, tạo từ `main` ở commit `dbbfe83` (merge của pull request #29).
- Commit:
  - `feat: publish transfer events through a transactional outbox`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 10`: liên kết pull request.
  - `fix: name the event that holds back the outbox`: vòng sửa sau soát.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/30>. Kết quả CI của commit cuối xem ở pull request #30.

## What changed and why

Mỗi lệnh chuyển tiền thành công nay sinh đúng một sự kiện `TransferCompleted` trên Kafka:

- **Sự kiện được ghi cùng giao dịch với bút toán**, vào bảng `outbox_event`. Có lệnh chuyển thì có sự kiện, lệnh bị huỷ thì không.
- **Một tiến trình trong sổ cái gửi hàng lên Kafka** mỗi giây, ít nhất một lần, với `event_id` không đổi.
- **Kafka ngừng thì chuyển tiền vẫn chạy.** Sự kiện chờ trong bảng.
- **Lát tạo topic khi bật**, và `slice.sh` hiểu container chạy một lần.

Giải thích: [Event-driven design](../../../docs/topics/messaging/event-driven-design.md), [Apache Kafka](../../../docs/topics/messaging/kafka.md), [Eventual consistency](../../../docs/topics/distributed-systems/eventual-consistency.md). Lựa chọn đáng kể: [0032](../../../docs/architecture/09-decisions/0032-outbox-relay-lock-and-order.md).

### Chủ dự án nên xem trước

1. **Thứ tự chỉ được bảo đảm theo từng người nhận**, và chỉ cho lần xuất hiện đầu tiên của mỗi sự kiện. Giữa hai người nhận thì không. Service nghe không được dựa vào điều gì hơn thế.
2. **Một hàng không gửi được chặn mọi hàng sau nó, của mọi tenant.** 0025 điểm 13 đã chọn như vậy. Hiện chỉ có một dòng cảnh báo trong log, nêu `event_id` của hàng đó.
3. **Máy chạy service biến mất mà không đóng kết nối** thì khoá ở lại tới khi PostgreSQL phát hiện, có thể hàng giờ. Trên một máy thì không gặp. Cần quyết trước khi chạy nhiều máy; cách chữa ở 0032.
4. **Hàng đã gửi không được dọn.** Bảng `outbox_event` lớn dần.

### Thứ tự gửi: điều gì được bảo đảm

`seq` được gán lúc chèn, nên hàng số nhỏ có thể commit sau hàng số lớn.

| Phạm vi | Bảo đảm | Test |
| --- | --- | --- |
| Mỗi lần chọn hàng | Hàng `seq` nhỏ nhất trong các hàng chưa gửi đang thấy được | `relaySendsInSeqOrder`, `failedSendStopsTheBatch` |
| Cùng người nhận | Lần đầu tiên của mỗi sự kiện theo đúng `seq` | `eventIsNumberedWhenTheTransferBeforeItHasCommitted`, `eventsOfOneRecipientAreSentInSeqOrderWhileTransfersCompete` |
| Khác người nhận | Không. Hàng commit muộn được gửi muộn, không mất | `rowThatCommitsLateIsSentLate` |
| Bản gửi lại | Không | |

Điều thứ hai đúng vì hàng outbox được chèn sau `LedgerPostingService.post`, lúc số dư của người nhận còn bị khoá tới khi commit. Lệnh thứ hai tới cùng ví vì vậy chỉ nhận `seq` khi lệnh thứ nhất đã commit.

### Trường hợp kế hoạch để mở

| Trường hợp | Đã chọn |
| --- | --- |
| Loại khoá cho "một tiến trình hoạt động" | Khoá tư vấn theo giao dịch, mỗi hàng một giao dịch (0032) |
| `batch-size` | Số hàng nhiều nhất của một chu kỳ. Hàng còn lại chờ chu kỳ sau |
| `send-timeout` | Một giới hạn cho cả lần gửi. Ba giới hạn riêng của bên phát Kafka được đặt theo nó |
| Dừng service có kế hoạch | Gửi xong hàng đang gửi rồi dừng, nên không gửi trùng |
| Kafka trong `readiness` | Không kiểm: chuyển tiền không cần Kafka |
| Số partition | 3. Kế hoạch không nêu |

### Lựa chọn khi làm

- **`libs/java/platform-parent/pom.xml` không đổi**, dù kế hoạch liệt kê nó: Spring Boot đã quản lý phiên bản của Spring Kafka, thư viện Kafka và Testcontainers.
- **Migration mới `V4`** thêm chỉ mục cho hàng chưa gửi. `V1` và `V2` không bị sửa.
- **`slice.sh up` không còn dùng `docker compose up --wait`**: lệnh đó coi container đã kết thúc là hỏng, kể cả khi mã thoát là 0. Script tự chờ, trong một giới hạn thời gian chung.
- **Log không ghi khoá của message.** Listener mặc định của Spring Kafka ghi khoá, trong đó có số ví, khi gửi hỏng; nó được thay bằng một listener không làm gì.
- **`TenantIsolationTest` miễn hai lớp mới.** `OutboxWriter` chỉ ghi, và `TransferOutboxTest` kiểm tenant của nó. `OutboxRelay` đọc hàng của mọi tenant có chủ ý: một tiến trình gửi cho tất cả, và mỗi message mang tenant trong khoá lẫn nội dung. Điều làm việc đó an toàn là không mã nào khác đọc được dữ liệu qua nó; test mới `relayGivesNoRowToACaller` kiểm mọi phương thức không `private` của nó chỉ trả `void` hoặc `boolean`.

## Evidence

### Thứ tự viết

Test được viết trước và chạy trên hai lớp `OutboxWriter`, `OutboxRelay` rỗng:

```text
$ mise exec -- mvn -pl services/wallet-ledger -am test -Dtest='TransferOutboxTest,OutboxRelayTest,EventDeliveryTest,OutboxPropertiesTest' -Dsurefire.failIfNoSpecifiedTests=false
Tests run: 18, Failures: 12, Errors: 3, Skipped: 0
```

Cả 11 test mà kế hoạch nêu tên đều hỏng. Nhiều test của tiến trình chuyển tiếp hỏng ngay ở bước chuẩn bị, vì chưa có hàng nào được ghi, nên lần này chưa chứng minh được phần khẳng định của chúng; phần "Phá mã để kiểm test" làm việc đó. Ba test đạt ngay: `defaultSettings`, `topicScriptCanRunAgain` và `OutboxPropertiesTest`, vì cấu hình và script được viết cùng test.

Lần chạy đầu với mã thật có một test hỏng, `onlyOneRelayIsActiveAtATime`, do chính test: nó giữ một lần gửi lâu hơn `send-timeout` 1 giây của lớp test, nên tiến trình thứ nhất bỏ lượt gửi đó, đúng như nó phải làm. Test nay cho riêng tiến trình thứ nhất một giới hạn dài hơn. Mức "nhận khoá trong hai chu kỳ quét" giữ nguyên.

### Proof IT-19

Lệnh đã ghi thì có sự kiện và sự kiện tới Kafka; lệnh bị huỷ thì không: `transferWritesOutboxRowInSameTransaction_IT19`, `rolledBackTransferLeavesNoOutboxRow_IT19`, `transferSucceedsWhileKafkaIsDown`, `relayCrashAfterSendRepublishesSameEventId`.

```text
$ mise exec -- mvn -q -pl services/wallet-ledger -am verify
thoát 0; sổ cái: 354 test, 0 hỏng, 0 lỗi, trong đó:
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.outbox.EventDeliveryTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.outbox.OutboxPropertiesTest
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.outbox.OutboxRelayTest
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.outbox.TransferOutboxTest
Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.security.TenantIsolationTest
```

Kết quả: đạt

### Proof IT-20

Bên nghe test đọc message từ Kafka thật và giải mã bằng lớp sinh từ `contracts/events`, đủ mười trường: `relayPublishesProtobufWithHeaders_IT20`, trong cùng lần chạy ở trên.

Kết quả: đạt

### Proof IT-16, phần sự kiện

Gửi lại một lệnh đã ghi không sinh sự kiện thứ hai: `replayedTransferWritesNoSecondEvent_IT16`, trong cùng lần chạy.

Kết quả: đạt

### Độ trễ phát

`publishLatencyStaysWithinPollIntervalPlusSendTimeout`, cấu hình mặc định, 20 lệnh chuyển, PostgreSQL và Kafka thật:

| Lần chạy | Trung vị | Lớn nhất | Mức cho phép |
| --- | --- | --- | --- |
| Chỉ các test của outbox | 996 ms | 1404 ms | 6.000 ms |
| `verify`, lần hỏng ở một test của đơn vị 09 | 999 ms | 1008 ms | 6.000 ms |
| `verify`, trước vòng sửa | 1004 ms | 1010 ms | 6.000 ms |
| `check.sh`, trước vòng sửa | 1003 ms | 1011 ms | 6.000 ms |
| `check.sh`, sau vòng sửa | 1004 ms | 1010 ms | 6.000 ms |

Các lệnh chạy nối nhau, mỗi lệnh bắt đầu ngay sau khi sự kiện trước tới nơi, tức là ngay sau một chu kỳ quét. Vì vậy con số nằm gần một chu kỳ đầy đủ, là trường hợp gần xấu nhất khi không có hàng chờ, không phải trường hợp trung bình.

### Phá mã để kiểm test

Phá từng chỗ, chạy các lớp test của phần đó, rồi trả về như cũ:

| Phá | Test hỏng |
| --- | --- |
| Bỏ khoá | `onlyOneRelayIsActiveAtATime` |
| Không ghi `published_at` | `relaySendsInSeqOrder` và bảy test khác |
| Gửi hỏng vẫn ghi `published_at` | `failedSendStopsTheBatch`, `slowKafkaSendTimesOutAndRowStaysUnpublished` |
| Ghi `published_at` trước khi gửi, trong giao dịch riêng | `relayCrashAfterSendRepublishesSameEventId`, `failedSendStopsTheBatch`, `slowKafkaSendTimesOutAndRowStaysUnpublished` |
| Gửi hỏng thì bỏ qua hàng đó và đi tiếp | `failedSendStopsTheBatch` |
| Nhớ số cuối đã gửi thay vì tìm hàng chưa gửi | `rowThatCommitsLateIsSentLate` |
| Gửi từ số lớn xuống | `relaySendsInSeqOrder` và năm test khác |
| Bỏ `batch-size` | `cycleSendsAtMostOneBatch` |
| Dừng service thì ngắt lần gửi đang chạy | `onlyOneRelayIsActiveAtATime` |
| Sinh `event-id` mới ở mỗi lần gửi | `relayPublishesProtobufWithHeaders_IT20`, `relayCrashAfterSendRepublishesSameEventId` và bảy test khác |
| Bỏ header `event-type` | `relayPublishesProtobufWithHeaders_IT20` |
| Thêm header `traceparent` | `relayPublishesProtobufWithHeaders_IT20` |
| Để listener mặc định ghi khoá vào log | `transferSucceedsWhileKafkaIsDown` |
| Bỏ giới hạn chờ thông tin topic | `slowKafkaSendTimesOutAndRowStaysUnpublished` |
| Bỏ giới hạn của tiến trình chuyển tiếp | `relayWaitsNoLongerThanItsOwnLimit` |
| Bỏ giới hạn trả lời và giao của bên phát | `limitsOfTheProducerAreTheSendTimeout` |
| `OutboxWriter` tự mở giao dịch khi không có | `eventNeedsTheTransactionOfItsTransfer` |
| `OutboxWriter` luôn dùng giao dịch riêng | `rolledBackTransferLeavesNoOutboxRow_IT19`, `transferWritesOutboxRowInSameTransaction_IT19` |
| Ghi sự kiện trước bút toán | `eventIsNumberedWhenTheTransferBeforeItHasCommitted` |
| Ghi sự kiện cả khi gửi lại lệnh | `replayedTransferWritesNoSecondEvent_IT16` |

Lần đầu, ba chỗ không làm test nào hỏng: ghi sự kiện trước bút toán, bỏ giới hạn của tiến trình chuyển tiếp, và bỏ giới hạn của bên phát. Chỗ đầu tiên là nền của bảo đảm thứ tự, và test có nhiều lệnh tranh chấp không bắt được nó. Ba test `eventIsNumberedWhenTheTransferBeforeItHasCommitted`, `relayWaitsNoLongerThanItsOwnLimit`, `limitsOfTheProducerAreTheSendTimeout` được thêm vì vậy.

Với `slice.sh`, `scripts/test/slice.test.sh` hỏng ở mỗi chỗ phá sau: script trước đơn vị này; coi mọi mã thoát của container chạy một lần là đạt; không in log của container hỏng; coi container đã dừng là sẵn sàng.

Không phá được để kiểm: gộp lấy khoá và đọc hàng vào một câu lệnh. Lỗi của nó cần hai tiến trình lệch nhau trong một khoảng rất ngắn; lý do giữ hai câu lệnh nằm ở 0032, chưa có test.

### Vòng sửa sau soát

Vòng soát thấy dòng cảnh báo khi outbox bị kẹt không nêu sự kiện nào, trừ khi chính tiến trình chuyển tiếp hết giờ chờ, trong khi trang Kafka nói là có. Test được viết trước và hỏng trên mã cũ:

```text
$ mise exec -- mvn -pl services/wallet-ledger -am test -Dtest=OutboxRelayTest -Dsurefire.failIfNoSpecifiedTests=false
Tests run: 14, Failures: 2, Errors: 0, Skipped: 0
warningNamesTheEventThatKafkaRefuses: ... stopped its batch and starts again in PT1S: ...RecordTooLargeException: The message is 2100204 bytes ...
warningNamesTheEventThatCannotBeSerialized: ... stopped its batch and starts again in PT1S: java.lang.IllegalStateException: no schema
```

Dòng cảnh báo nay nêu `event_id` với mọi lỗi từ lúc tuần tự hoá tới lúc ghi `published_at`; khoá và nội dung không có trong đó:

```text
$ mise exec -- mvn -pl services/wallet-ledger -am test -Dtest='OutboxRelayTest,EventDeliveryTest,TransferOutboxTest' -Dsurefire.failIfNoSpecifiedTests=false
Tests run: 22, Failures: 0, Errors: 0, Skipped: 0
... stopped its batch at event e74ae7ed-808d-412c-aed5-2a82e8603dc9 and starts again in PT1S: ...RecordTooLargeException: The message is 1300204 bytes ...
... stopped its batch at event 0229b33c-3eb1-4f2c-8caf-80408c2cd243 and starts again in PT1S: java.lang.IllegalStateException: no schema
```

Tài liệu cũng được sửa ở ba chỗ nói quá: hai tiến trình có thể cùng gửi trong chốc lát khi phiên cơ sở dữ liệu đứt mà tiến trình còn sống; bên phát có thể còn làm tiếp thêm khoảng một `send-timeout` sau khi tiến trình chuyển tiếp bỏ cuộc; Kafka dừng thì lần gửi vẫn chạy hết giới hạn thời gian.

### Chạy trong lát

```text
$ bash scripts/slice.sh up --all        (lát mới, chưa có dữ liệu)
thoát 0
$ bash scripts/slice.sh status
create-topics    exited     đã xong
kafka            running    healthy
keycloak         running    healthy
mongodb          running    healthy
postgres         running    healthy
wallet-ledger    running    healthy
$ kafka-topics.sh --list                (trong container kafka)
wallet.transfer-completed.v1
$ bash scripts/slice.sh logs wallet-ledger | grep -i -E 'kafka|relay|WARN|ERROR'
(không có dòng nào)
$ bash scripts/slice.sh up              (lần hai)
thoát 0
```

Địa chỉ Kafka dùng được từ cả hai phía, không phải sửa gì:

- **Từ container**: chèn một hàng thử vào `outbox_event`, sổ cái gửi nó tới `kafka:9092` và ghi `published_at`.
- **Từ máy**: một chương trình nhỏ đọc được chính message đó qua `127.0.0.1:<KAFKA_PORT>`, đủ khoá và hai header.

Cho `create-topics.sh` thoát 1 trên bản làm việc rồi chạy lại:

```text
$ bash scripts/slice.sh up
...
slice.sh: log of create-topics:
...
broken on purpose
slice.sh: create-topics failed; see "bash scripts/slice.sh logs create-topics"
thoát 1
$ bash scripts/slice.sh status
create-topics    exited     hỏng (mã 1)
```

Script đã được trả về như cũ (so từng byte), `up` lại thoát 0. Lát và dữ liệu của lần thử, gồm cả hàng thử, đã xoá bằng `down --volumes`.

Chưa chuyển tiền qua API trong lát: lát không có cách lấy token ngoài đăng nhập bằng trình duyệt. Đường đó được thử ở `EventDeliveryTest`.

### Bộ nhớ

Container `create-topics` kết thúc ngay nên không thêm mức dùng lâu dài. Sổ cái có thêm bên phát Kafka vẫn nằm dưới giới hạn 512 MB của nó.

### Độ phủ

Ngưỡng: 85% dòng, 80% nhánh. `wallet-ledger`: 921/940 dòng (98,0%), 280/292 nhánh (95,9%), theo target `coverage` của Nx.

### Toàn bộ kiểm tra

| Lần | Kết quả |
| --- | --- |
| Trước vòng sửa | `bash scripts/check.sh` thoát 0. Nx lấy 65 trong 131 task từ bộ đệm |
| Sau vòng sửa | `bash scripts/check.sh` thoát 0. Nx lấy 69 trong 131 task từ bộ đệm; sổ cái có 356 test, 0 hỏng, 0 lỗi |

Test của sổ cái chạy thật trong cả hai lần. Sau lần thứ hai chỉ bản ghi này đổi.

### Một test của đơn vị 09 hỏng một lần

Trong lần `verify` đầy đủ đầu tiên, `slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime` hỏng: yêu cầu thứ hai mất 3,09 giây, mức cho phép là dưới 1 giây.

- **Điều log cho thấy**: lời gọi Keycloak của yêu cầu đó chỉ bắt đầu khoảng 2 giây sau khi client gửi. Lúc ấy khoảng nghỉ 2 giây mà test đặt đã hết, nên service gọi lại Keycloak và chờ thêm 1 giây.
- **Điều chưa biết**: vì sao có 2 giây đó. Máy có lúc quá tải vì công việc khác, nhưng chưa chứng minh được đó là nguyên nhân.
- **Vì sao không cho là do đơn vị này**: tiến trình chuyển tiếp không chạy trong ứng dụng của test đó, và đường đi của yêu cầu không có mã mới. Đây là suy luận.
- **Chạy lại**: test đó đạt 5 trên 5 lần khi chạy riêng, và đạt trong hai lần chạy đầy đủ sau (`verify`, `check.sh`).
- **Đối chứng do vòng soát độc lập chạy**: `verify` đầy đủ đạt 2 trên 2 lần trên `main` ở commit `dbbfe83` và 2 trên 2 lần trên nhánh này. Riêng test đó đạt 40 trên 40 lần ở mỗi bên. Lần 3,09 giây không lặp lại, nên nguyên nhân vẫn chưa biết.

Không sửa test hay mức thời gian của nó.

### Nguồn đã tra

Ngày 2026-12-28. Nguồn của thiết kế nằm ở 0032 và các trang kiến thức; thêm:

- `docker compose up --wait` coi container đã kết thúc là lỗi: mã nguồn Docker Compose. Trang tài liệu của Docker không tải được lúc tra, nên thay bằng `docker compose up --help` và `ps --help`.
- `SmartLifecycle`, `KafkaTemplate`, cấu hình tự động của Kafka: mã nguồn Spring Framework 7.1.0, Spring Kafka 4.2.0, Spring Boot 4.2.0.
- Testcontainers cho Kafka: <https://java.testcontainers.org/modules/kafka/> và mã nguồn 2.0.5.

### Chưa chạy, chưa xác nhận

- Máy chạy service biến mất mà không đóng kết nối: không có test; hành vi suy ra từ tài liệu PostgreSQL.
- Nhiều bản của service trên nhiều máy: chỉ thử hai tiến trình chuyển tiếp trong một tiến trình test.
- Kafka nhiều broker: lát và test chỉ có một.

## Docs touched

- `docs/topics/messaging/kafka.md`, `docs/topics/messaging/event-driven-design.md`, `docs/topics/distributed-systems/eventual-consistency.md`: viết trang.
- `docs/architecture/09-decisions/0032-outbox-relay-lock-and-order.md`: trang mới, `proposed`.
- `docs/topics/data/postgresql.md`: chỉ mục của outbox, khoá tư vấn.
- `docs/topics/testing/integration-testing.md`: Kafka trong test.
- `docs/how-to/run-the-slice.md`, `docs/how-to/run-checks.md`: container chạy một lần, topic, thông báo lỗi mới, thời gian chờ.
- `services/wallet-ledger/README.md`, `CLAUDE.md`: cấu hình, bản đồ.
- `docs/STATUS.md`, `docs/architecture/09-decisions/README.md`: sinh lại.

## Self-check questions

1. Vì sao không gửi Kafka ngay trong giao dịch của lệnh chuyển?
2. Tiến trình chết đúng sau khi Kafka xác nhận. Bên nghe thấy gì, và làm sao biết đó là bản trùng?
3. Hàng `seq` 7 và 8 của hai người nhận khác nhau, 7 commit sau. Thứ tự trên Kafka là gì? Nếu cùng một người nhận thì sao?
4. Vì sao việc chèn hàng outbox phải đứng sau lệnh ghi bút toán?
5. Lấy khoá và đọc hàng tiếp theo là hai câu lệnh. Gộp thành một câu thì hỏng ở tình huống nào?
6. Khoá tư vấn theo phiên và bể kết nối: điều gì có thể xảy ra?
7. Kafka bị tạm dừng chứ không tắt. Lần gửi kết thúc nhờ đâu?
8. Bên phát của Kafka đã "idempotent". Vì sao vẫn có thể có message trùng?

## Owner result

Chưa có.

## Review hours

Chưa có.
