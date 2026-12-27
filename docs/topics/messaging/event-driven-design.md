---
title: "Event-driven design"
type: topic
group: messaging
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Event-Driven Design"
---

## Câu hỏi tự kiểm

1. Ghi cơ sở dữ liệu rồi gửi Kafka, hoặc ngược lại. Mỗi thứ tự hỏng ra sao khi tiến trình chết ở giữa?
2. Outbox bảo đảm "ít nhất một lần". Bản trùng sinh ra ở bước nào?
3. Vì sao `event_id` được ghi vào hàng outbox mà không sinh lúc gửi?
4. Hàng `seq` 7 commit sau hàng `seq` 8. Sự kiện 7 có bị mất không? Khi nào thì điều này không thể xảy ra?
5. Hai bản của service cùng chạy. Điều gì ngăn chúng gửi cùng một hàng, và khi một bản chết thì sao?
6. Kafka ngừng một giờ. Người chuyển tiền thấy gì, người nhận thấy gì?
7. Một hàng không bao giờ gửi được. Điều gì xảy ra với các hàng sau nó, và vì sao chấp nhận điều đó?

## Bài toán ghi hai nơi

Lệnh chuyển phải vừa ghi sổ vừa báo cho service khác. PostgreSQL và Kafka không có giao dịch chung:

| Thứ tự | Tiến trình chết ở giữa |
| --- | --- |
| Commit trước, gửi sau | Tiền đã đi, không ai được báo |
| Gửi trước, commit sau | Người nhận được báo về khoản tiền không có |

Mẫu **outbox** đưa về một nơi ghi: sự kiện là một hàng trong bảng `outbox_event`, cùng giao dịch với bút toán. Một tiến trình khác đọc bảng và gửi.

```mermaid
sequenceDiagram
    participant T as TransferService
    participant P as PostgreSQL
    participant R as OutboxRelay
    participant K as Kafka
    T->>P: BEGIN
    T->>P: bút toán, số dư
    T->>P: hàng outbox_event
    T->>P: COMMIT
    Note over T: trả lời người gọi
    loop mỗi hàng chưa gửi
        R->>P: BEGIN, thử lấy khoá
        R->>P: đọc hàng chưa gửi có seq nhỏ nhất
        R->>K: gửi
        K-->>R: xác nhận
        R->>P: ghi published_at, COMMIT
    end
```

| Lớp | Việc |
| --- | --- |
| [OutboxWriter](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/OutboxWriter.java) | Ghi hàng. Gọi ngoài giao dịch thì báo lỗi |
| [OutboxRelay](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/OutboxRelay.java) | Gửi hàng, chạy mỗi giây trong chính service |
| [PlainProtobufTransferEventSerializer](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/PlainProtobufTransferEventSerializer.java) | Với `serializer=plain`: giá trị của message là đúng các byte trong hàng |
| [RegistryTransferEventSerializer](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/RegistryTransferEventSerializer.java) | Với `serializer=registry`, như trong lát: thêm khung có mã lược đồ, xem trang [Apache Kafka](kafka.md#schema-registry) |

Lệnh gửi lại cùng khoá chống trùng không ghi bút toán mới, nên cũng không có sự kiện mới.

## Message

| Phần | Giá trị |
| --- | --- |
| Topic | `wallet.transfer-completed.v1` |
| Khoá | `<tenant_id>:<số ví nhận>` |
| Nội dung | `TransferCompleted` mã hoá Protobuf; trong lát có thêm khung của schema registry ở đầu |
| Header `event-id` | Cột `event_id`, bằng `event_id` trong nội dung |
| Header `event-type` | `walletplatform.wallet.v1.TransferCompleted` |

## Ít nhất một lần

Tiến trình chuyển tiếp có thể chết sau khi Kafka nhận message và trước khi ghi `published_at`. Lần sau nó gửi lại hàng đó. Đảo thứ tự hai bước thì mất sự kiện thay vì trùng, nên chọn trùng.

Vì vậy `event_id` được sinh một lần, lúc ghi hàng. Mọi bản gửi lại mang cùng giá trị, và bên nghe dùng nó để bỏ bản trùng.

Lần gửi hết giờ cũng có thể sinh bản trùng: hết giờ nghĩa là không biết Kafka đã nhận hay chưa.

## Thứ tự

`seq` được gán lúc chèn, không phải lúc commit. Lý do và bảng đầy đủ ở [0032](../../architecture/09-decisions/0032-outbox-relay-lock-and-order.md); tóm lại:

- **Được bảo đảm**: với một người nhận, lần đầu tiên mỗi sự kiện xuất hiện trên Kafka theo đúng `seq`. Lệnh chuyển ghi hàng outbox khi đang khoá số dư của người nhận, nên lệnh thứ hai tới ví đó chỉ được nhận `seq` sau khi lệnh thứ nhất đã commit.
- **Không được bảo đảm**: thứ tự giữa hai người nhận, và vị trí của bản gửi lại.

Hàng commit muộn được gửi muộn, không bị mất: tiến trình tìm hàng chưa có `published_at`, không nhớ "đã gửi tới số mấy". Cách nhớ số cuối sẽ bỏ qua hàng 7 khi hàng 8 hiện ra trước.

## Một tiến trình hoạt động

Mỗi bản của service có một tiến trình chuyển tiếp, và chỉ bản lấy được khoá tư vấn của PostgreSQL mới gửi. Khoá sống theo giao dịch: tiến trình chết thì PostgreSQL huỷ giao dịch và nhả khoá.

Có một ngoại lệ: phiên cơ sở dữ liệu đứt mà tiến trình còn sống, ví dụ khi PostgreSQL khởi động lại. Khoá đã nhả nhưng tiến trình cũ còn đang dở một lần gửi, nên trong chốc lát hai tiến trình cùng gửi. Kết quả là một bản trùng; lần đầu của mỗi sự kiện vẫn theo đúng thứ tự.

## Khi Kafka ngừng

- **Chuyển tiền vẫn thành công**: lệnh chuyển không gọi Kafka. Vì vậy `readiness` của service cũng không kiểm Kafka.
- **Schema registry ngừng thì cũng vậy**, nhưng chỉ service chưa kịp hỏi mã lược đồ mới bị chặn.
- **Sự kiện chờ trong bảng.** Mỗi chu kỳ thử lại hàng đầu tiên; không có số lần tối đa, vì bỏ cuộc là mất sự kiện.
- **Một hàng hỏng chặn các hàng sau.** Gửi vượt lên trước sẽ phá thứ tự. Ở chặng 1 dấu hiệu chỉ có trong log: dòng `The relay of the outbox stopped its batch at event <event_id>`, lặp lại ở mỗi chu kỳ với cùng một `event_id`.

Khi phần hỏng là schema registry, thư viện của Confluent ghi thêm dòng của nó, logger `io.confluent.kafka.schemaregistry.client.rest.RestService`, một lần cho mỗi lời gọi, tức nhiều nhất một lần mỗi chu kỳ:

| Registry | Thư viện ghi thêm |
| --- | --- |
| Không nối được (bị từ chối, không tìm thấy tên máy) | Một dòng `ERROR` kèm cả stack trace, rồi một dòng `WARN` |
| Nhận kết nối mà không trả lời | Một dòng `WARN` |
| Chưa có lược đồ | Không ghi gì |

Các dòng đó có địa chỉ của registry, tên subject và lỗi; không có khoá hay nội dung của sự kiện. Chúng chỉ xuất hiện khi service chưa có mã lược đồ. Đã thử trong lát ngày 2026-12-28.

## Bảng outbox được sửa

Tiến trình chuyển tiếp ghi `outbox_event.published_at`. Điều này không trái với quy tắc bút toán chỉ được ghi thêm (IT-18): quy tắc đó dành cho `ledger_entry` và `ledger_transaction`. Tiến trình không ghi bảng nào của sổ cái, và `ledger_app` chỉ có quyền sửa đúng một cột đó của bảng outbox.

Hàng đã gửi ở lại trong bảng. Chưa có việc dọn chúng.

## Test

| Điều | Test |
| --- | --- |
| Cùng ghi hoặc cùng không | `transferWritesOutboxRowInSameTransaction_IT19`, `rolledBackTransferLeavesNoOutboxRow_IT19` |
| Gửi lại lệnh không sinh sự kiện mới | `replayedTransferWritesNoSecondEvent_IT16` |
| Nội dung và header | `relayPublishesProtobufWithHeaders_IT20` |
| Log nêu sự kiện bị kẹt | `warningNamesTheEventThatKafkaRefuses`, `warningNamesTheEventThatCannotBeSerialized` |
| Kafka ngừng | `transferSucceedsWhileKafkaIsDown`, `slowKafkaSendTimesOutAndRowStaysUnpublished`, `relayWaitsNoLongerThanItsOwnLimit` |
| Schema registry chậm, hoặc chưa có lược đồ | `slowSchemaRegistryTimesOutAndRowStaysUnpublished`, `relayDoesNotRegisterSchemasAtRuntime` |
| Chết sau khi gửi | `relayCrashAfterSendRepublishesSameEventId` |
| Một tiến trình hoạt động | `onlyOneRelayIsActiveAtATime` |
| Thứ tự | `relaySendsInSeqOrder`, `failedSendStopsTheBatch`, `eventIsNumberedWhenTheTransferBeforeItHasCommitted`, `eventsOfOneRecipientAreSentInSeqOrderWhileTransfersCompete`, `rowThatCommitsLateIsSentLate` |

Chúng nằm trong [TransferOutboxTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/TransferOutboxTest.java), [OutboxRelayTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/OutboxRelayTest.java), [EventDeliveryTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/EventDeliveryTest.java) và [RegistryRelayTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/registry/RegistryRelayTest.java).

## Nguồn

- Ba mức bảo đảm giao message: <https://kafka.apache.org/43/design/design/>, đọc ngày 2026-12-28.
- Khoá tư vấn: <https://www.postgresql.org/docs/18/explicit-locking.html>, đọc cùng ngày.
- Lựa chọn của dự án: [0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 12, 13 và [0032](../../architecture/09-decisions/0032-outbox-relay-lock-and-order.md).
