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

## Kafka ở dự án này

Kafka chuyển sự kiện giữa các service. Hiện có một topic và một bên phát; bên nghe đầu tiên là service thông báo, chưa xây.

| Thứ | Ở đâu |
| --- | --- |
| Broker của lát | mục `kafka` của [infra.yaml](../../../deploy/compose/infra.yaml): một node, vừa là broker vừa là controller |
| Tạo topic | [create-topics.sh](../../../deploy/kafka/create-topics.sh) |
| Lược đồ message | [transfer_completed.proto](../../../contracts/events/walletplatform/wallet/v1/transfer_completed.proto) |
| Bên phát | [OutboxRelay](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/OutboxRelay.java), cấu hình ở [OutboxConfiguration](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/OutboxConfiguration.java) |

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

## Gửi và chờ xác nhận

`send()` chỉ đặt message vào bộ đệm. Message coi là đã gửi khi broker xác nhận; với `acks=all`, mặc định của thư viện, đó là khi mọi bản sao đang đồng bộ đã có nó. Lát có một broker nên chỉ có một bản.

Một lần gửi có thể chờ ở ba chỗ. Mặc định của thư viện quá dài cho một tác vụ chạy mỗi giây:

| Giới hạn | Chờ gì | Mặc định | Ở đây |
| --- | --- | --- | --- |
| `max.block.ms` | Thông tin về topic, chỗ trong bộ đệm; chặn ngay trong `send()` | 1 phút | `send-timeout` |
| `request.timeout.ms` | Câu trả lời của một yêu cầu | 30 giây | `send-timeout` |
| `delivery.timeout.ms` | Kết quả cuối, gồm cả các lần thư viện tự gửi lại | 2 phút | `send-timeout` |

Giới hạn đầu tính trong lúc gọi `send()`, giới hạn cuối tính từ lúc `send()` trả về, nên hai khoảng cộng dồn. Vì vậy tiến trình chuyển tiếp còn tự chờ không quá `send-timeout` (mặc định 5 giây) cho cả lần gửi. Sau khi nó bỏ cuộc, bên phát có thể còn làm tiếp thêm khoảng một `send-timeout` nữa và vẫn giao được message; khi đó lần gửi lại là bản trùng. `linger.ms` đặt bằng 0: tiến trình chờ từng message, nên chờ gom thêm chỉ làm chậm.

## Bên phát idempotent

Mặc định bên phát đánh số message để broker bỏ bản trùng do **chính thư viện** gửi lại. Nó không giúp khi **ứng dụng** gọi `send()` lần nữa: với Kafka đó là một message mới. Tiến trình chuyển tiếp gửi lại sau khi hết giờ hay sau khi chết là trường hợp này, nên bên nghe phải nhận ra bản trùng qua header `event-id`.

## Log không chứa khoá và nội dung

Khi gửi hỏng, listener mặc định của Spring Kafka ghi khoá của message vào log. Khoá có số ví, nên service thay listener đó bằng một listener không làm gì; tiến trình chuyển tiếp tự ghi một dòng cảnh báo:

```text
The relay of the outbox stopped its batch at event <event_id> and starts again in PT1S: <lỗi gốc>
```

Dòng này có `event_id` với mọi lỗi từ lúc tuần tự hoá sự kiện tới lúc ghi xong `published_at`, kể cả lỗi do Kafka báo. Lỗi xảy ra khi chưa đọc được hàng nào, như mất cơ sở dữ liệu, thì chỗ đó là `before its next event`. Từ `event_id` tìm được hàng trong `outbox_event`.

## Test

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
