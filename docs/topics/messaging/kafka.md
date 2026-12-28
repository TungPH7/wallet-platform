---
title: "Apache Kafka"
type: topic
group: messaging
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Apache Kafka: Event streaming platform"
---

## Câu hỏi tự kiểm

1. Topic có ba partition. Kafka giữ thứ tự ở mức nào, và khoá của message quyết định điều gì?
2. Vì sao tăng số partition của một topic đang dùng lại phá thứ tự?
3. Client nối được tới địa chỉ khởi đầu mà vẫn không gửi được. Địa chỉ nào có thể sai?
4. `send()` trả về ngay. Khi nào mới được coi là đã gửi?
5. Kafka ngừng trả lời. Một lần gửi có thể chờ ở những chỗ nào, và giới hạn nào chặn từng chỗ?
6. Bên phát "idempotent" vẫn để lọt loại message trùng nào?
7. Vì sao ở đây Kafka không được tự tạo topic?
8. Khung của Confluent thêm gì vào message, và bên nghe dùng nó thế nào?
9. Vì sao service không được tự đăng ký lược đồ?
10. `BACKWARD_TRANSITIVE` cho nâng bên nào trước, và khác `BACKWARD` ở đâu?
11. Schema registry ngừng. Sự kiện nào vẫn gửi được, sự kiện nào không?
12. Bên nghe lưu xong rồi chết trước khi commit. Chuyện gì xảy ra sau khi nó chạy lại?
13. Vì sao message hỏng thì bỏ qua, còn MongoDB hỏng thì không?

## Kafka ở dự án này

Kafka chuyển sự kiện giữa các service. Hiện có một topic, một bên phát là sổ cái, và một bên nghe là service thông báo.

| Thứ | Ở đâu |
| --- | --- |
| Broker của lát | mục `kafka` của [infra.yaml](../../../deploy/compose/infra.yaml): một node, vừa là broker vừa là controller |
| Tạo topic | [create-topics.sh](../../../deploy/kafka/create-topics.sh) |
| Lược đồ message | [transfer_completed.proto](../../../contracts/events/walletplatform/wallet/v1/transfer_completed.proto) |
| Schema registry của lát | mục `schema-registry` của cùng file |
| Đăng ký lược đồ | [register-schemas.sh](../../../contracts/registry/register-schemas.sh) |
| Đóng khung message | [RegistryTransferEventSerializer](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/RegistryTransferEventSerializer.java) |
| Bên phát | [OutboxRelay](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/OutboxRelay.java), cấu hình ở [OutboxConfiguration](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/OutboxConfiguration.java) |
| Bên nghe | [transfer-events.consumer.ts](../../../services/notification/src/transfer-events/transfer-events.consumer.ts) |

## Topic, partition, khoá

Topic là một nhật ký chỉ ghi thêm, chia thành các partition. Message cùng khoá vào cùng một partition, và bên nghe đọc mỗi partition theo đúng thứ tự ghi. Giữa hai partition thì không có thứ tự.

`wallet.transfer-completed.v1` có ba partition, khoá là `<tenant_id>:<số ví nhận>`. Vì vậy các sự kiện của một người nhận nằm chung một partition, còn các người nhận khác nhau được chia ra để nhiều bên nghe cùng làm.

Partition được chọn bằng hàm băm của khoá theo số partition. Tăng số partition thì cùng một khoá có thể rơi vào partition khác: message mới có thể được đọc trước message cũ. `create-topics.sh` vì vậy không đổi topic đã có.

## Tạo topic có chủ ý

Lát tắt việc tự tạo topic (`KAFKA_AUTO_CREATE_TOPICS_ENABLE: 'false'`). Nếu bật, một client gõ sai tên sẽ tạo ra topic mới với số partition mặc định, và không ai báo lỗi.

Container `create-topics` chạy script một lần mỗi khi bật lát, sau khi Kafka khoẻ. Test tích hợp chạy đúng script đó, nên tên topic trong script và trong cấu hình của service lệch nhau thì test hỏng.

## Hai địa chỉ

Client nối tới địa chỉ khởi đầu, rồi broker trả về **địa chỉ quảng bá** và client nối lại tới đó. Mỗi listener quảng bá một địa chỉ:

| Listener | Quảng bá | Cho ai |
| --- | --- | --- |
| `INTERNAL` | `kafka:9092` | Container trong lát |
| `EXTERNAL` | `127.0.0.1:<KAFKA_PORT>` | Tiến trình trên máy |

Chỉ có một listener thì một trong hai nhóm nhận về địa chỉ mà nó không nối được, dù lần nối đầu thành công.

## Schema registry

Schema registry giữ mọi phiên bản lược đồ của một topic và từ chối phiên bản phá tương thích. Lược đồ được xếp theo **subject**; subject của giá trị message là tên topic thêm `-value`. Registry lưu lược đồ trong chính Kafka, topic `_schemas`.

Với `walletplatform.outbox.serializer=registry`, giá trị của message có thêm một khung ở đầu:

| Phần | Cỡ | Nội dung |
| --- | --- | --- |
| Byte 0 | 1 byte | Luôn là 0 |
| Mã lược đồ | 4 byte | Số mà registry cấp |
| Vị trí message | 1 byte ở đây | Message nào trong file `.proto`; 0 là message đầu tiên |
| Nội dung | còn lại | Đúng các byte trong hàng outbox |

Bên nghe đọc mã lược đồ, hỏi registry một lần để lấy lược đồ đó, rồi giải mã. Bộ giải mã Protobuf thường, không biết khung, thì không đọc được message.

**Chế độ `BACKWARD_TRANSITIVE`**: bên nghe dùng lược đồ mới phải đọc được message của **mọi** phiên bản cũ; `BACKWARD` chỉ so với phiên bản ngay trước. Vì vậy nâng bên nghe trước, bên phát sau. Với Protobuf:

| Thay đổi | Kết quả |
| --- | --- |
| Thêm trường với số chưa dùng | Nhận, thành phiên bản mới |
| Đổi `amount` từ `int64` sang `string` | Từ chối, `FIELD_SCALAR_KIND_CHANGED` |
| Đổi `int64` sang `int32` | Registry nhận, vì hai kiểu cùng cách mã hoá; `buf breaking` trong CI từ chối |
| Sửa chú thích | Không có phiên bản mới, vì lược đồ được chuẩn hoá trước khi so |

**Service không tự đăng ký lược đồ.** Chỉ `register-schemas.sh` làm việc đó, và nó đặt chế độ tương thích trước. Nếu service tự đăng ký, một bản triển khai nhầm sẽ đưa lược đồ của nó vào topic mà không ai duyệt. Service hỏi mã của đúng lược đồ mà nó được dựng cùng; lược đồ chưa đăng ký thì sự kiện chờ trong outbox, và được gửi ở chu kỳ sau khi script đã chạy.

**Registry chỉ được hỏi một lần cho mỗi lần chạy service.** Sau đó mã nằm trong bộ nhớ: registry ngừng thì service đang chạy vẫn gửi được, service vừa khởi động thì không.

## Gửi và chờ xác nhận

`send()` chỉ đặt message vào bộ đệm. Message coi là đã gửi khi broker xác nhận; với `acks=all`, mặc định của thư viện, đó là khi mọi bản sao đang đồng bộ đã có nó. Lát có một broker nên chỉ có một bản.

Một lần gửi có thể chờ ở ba chỗ. Mặc định của thư viện quá dài cho một tác vụ chạy mỗi giây:

| Giới hạn | Chờ gì | Mặc định | Ở đây |
| --- | --- | --- | --- |
| `max.block.ms` | Thông tin về topic, chỗ trong bộ đệm; chặn ngay trong `send()` | 1 phút | `send-timeout` |
| `request.timeout.ms` | Câu trả lời của một yêu cầu | 30 giây | `send-timeout` |
| `delivery.timeout.ms` | Kết quả cuối, gồm cả các lần thư viện tự gửi lại | 2 phút | `send-timeout` |

### Giới hạn thời gian của một lần gửi

Giới hạn đầu tính trong lúc gọi `send()`, giới hạn cuối tính từ lúc `send()` trả về, nên hai khoảng cộng dồn. Vì vậy tiến trình chuyển tiếp còn tự chờ không quá `send-timeout` (mặc định 5 giây) cho cả lần gửi. Sau khi nó bỏ cuộc, bên phát có thể còn làm tiếp thêm khoảng một `send-timeout` nữa và vẫn giao được message; khi đó lần gửi lại là bản trùng. `linger.ms` đặt bằng 0: tiến trình chờ từng message, nên chờ gom thêm chỉ làm chậm.

Lời gọi tới schema registry đứng trước tất cả, có giới hạn riêng là `walletplatform.schema-registry.request-timeout` (mặc định 2 giây) và không nằm trong `send-timeout`:

| Trường hợp hỏng | Tiến trình chuyển tiếp chờ lâu nhất | Mặc định |
| --- | --- | --- |
| Registry không trả lời | `request-timeout` | 2 giây |
| Đã có mã lược đồ, Kafka không xác nhận | `send-timeout` | 5 giây |
| Registry trả lời sát giới hạn, rồi Kafka không xác nhận | `request-timeout` + `send-timeout` | **7 giây** |

Hàng chưa gửi được ở lại và chu kỳ sau thử lại, cách `poll-interval` (1 giây). Service không tự gọi lại registry trong một lần gửi.

Thư viện của Confluent chỉ giới hạn lúc nối và **từng lần đọc**, mặc định mỗi thứ 60 giây, và tự thử lại ba lần. Máy chủ nhỏ giọt từng byte thì không giới hạn nào chạm tới. Vì vậy service tắt việc thử lại, và tự ngắt cả lời gọi khi hết `request-timeout`.

## Bên phát idempotent

Mặc định bên phát đánh số message để broker bỏ bản trùng do **chính thư viện** gửi lại. Nó không giúp khi **ứng dụng** gọi `send()` lần nữa: với Kafka đó là một message mới. Tiến trình chuyển tiếp gửi lại sau khi hết giờ hay sau khi chết là trường hợp này, nên bên nghe phải nhận ra bản trùng qua header `event-id`.

## Bên nghe

Bên nghe nhớ chỗ đã đọc bằng **offset** mà nhóm của nó commit. Service thông báo tắt việc tự commit, và chỉ commit sau khi thông báo đã nằm trong MongoDB. Chết ở giữa hai việc đó thì message tới lần nữa, và `_id` bằng `event_id` khiến nó không được ghi thêm.

| Chuyện xảy ra | Bên nghe làm |
| --- | --- |
| Lưu được, hoặc đã có từ trước | Commit |
| Message không giải mã được, hoặc nội dung sai | Commit; rồi ghi log lỗi kèm topic, partition, offset và tăng `notification.events.skipped` |
| MongoDB hay schema registry không trả lời, hoặc registry trả lời thứ không phải lược đồ | Thử lại; hết số lần thì thoát với mã 1, **không commit** |

Hai trường hợp sau khác nhau ở chỗ thử lại có ích không. Message hỏng thì lần nào cũng hỏng, nên giữ nó lại là chặn cả partition. Phụ thuộc hỏng thì sẽ có lúc chạy lại, nên bỏ qua là mất thông báo.

**Chưa có hàng đợi thư chết (dead-letter topic) ở chặng 1.** Message bị bỏ qua chỉ còn trong topic, ở đúng offset mà log nêu, cho tới khi hết hạn lưu. Topic riêng cho message hỏng vào ở chặng 3 ([0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md), điểm 12).

**Nhóm mới đọc từ đầu topic** (`auto.offset.reset=earliest`). Mặc định của Kafka là đọc từ cuối: sự kiện phát trước khi nhóm chạy lần đầu sẽ mất mà không ai báo.

## Log không chứa khoá và nội dung

Khi gửi hỏng, listener mặc định của Spring Kafka ghi khoá của message vào log. Khoá có số ví, nên service thay listener đó bằng một listener không làm gì; tiến trình chuyển tiếp tự ghi một dòng cảnh báo:

```text
The relay of the outbox stopped its batch at event <event_id> and starts again in PT1S: <lỗi gốc>
```

Dòng này có `event_id` với mọi lỗi từ lúc tuần tự hoá sự kiện tới lúc ghi xong `published_at`, kể cả lỗi do Kafka báo. Lỗi xảy ra khi chưa đọc được hàng nào, như mất cơ sở dữ liệu, thì chỗ đó là `before its next event`. Từ `event_id` tìm được hàng trong `outbox_event`.

Lỗi của schema registry cũng không mang nội dung sự kiện: thông báo của nó chỉ có lược đồ, địa chỉ và mã lỗi. Test `failuresDoNotTellThePayload` kiểm ba loại lỗi: registry trả 500, registry không chạy, hàng outbox hỏng.

## Test

[LedgerSchemaRegistry](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/LedgerSchemaRegistry.java) bật schema registry thật cạnh Kafka của test và chạy đúng `register-schemas.sh`. [SchemaCompatibilityTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/registry/SchemaCompatibilityTest.java) kiểm chế độ tương thích; [RegistryRelayTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/registry/RegistryRelayTest.java) kiểm khung, việc không tự đăng ký, và registry chậm.

[LedgerKafka](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/LedgerKafka.java) bật Kafka thật từ `KAFKA_IMAGE`. Hai cách làm hỏng nó cho hai kết quả khác nhau:

- **Dừng container**: kết nối bị đóng, và client biết ngay là không nối được. Lần gửi thì không hỏng ngay: bên phát tiếp tục thử nối lại, nên lần gửi vẫn kéo dài tới `send-timeout`.
- **Tạm dừng container** (`docker pause`): kết nối còn mở mà không ai trả lời. Chỉ giới hạn thời gian mới kết thúc được lần gửi.

Client của test đi qua một proxy, vì container bật lại nhận cổng mới trên máy.

## Nguồn

Đọc ngày 2026-12-28:

- Khoá, partition, thứ tự: <https://kafka.apache.org/43/getting-started/introduction/>.
- Cấu hình bên phát: <https://kafka.apache.org/43/configuration/producer-configs/>. Thư viện đang dùng là bản 4.4.
- Cảnh báo về tăng số partition: `kafka-topics.sh --help` trong `KAFKA_IMAGE`.
- Spring Kafka: <https://docs.spring.io/spring-kafka/reference/kafka/sending-messages.html>; việc ghi khoá vào log thấy khi chạy test.
- Testcontainers: <https://java.testcontainers.org/modules/kafka/>.
- Khung message, subject, thay đổi nào tương thích với Protobuf ("A new field can't reuse a field number if it has a different type"): <https://docs.confluent.io/platform/current/schema-registry/fundamentals/serdes-develop/index.html>.
- Chế độ tương thích: <https://docs.confluent.io/platform/current/schema-registry/fundamentals/schema-evolution.html>.
- Giới hạn thời gian và số lần thử lại của client: mã `SchemaRegistryClientConfig`, `RestService` ở thẻ `v8.4.1` của <https://github.com/confluentinc/schema-registry>.
