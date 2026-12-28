---
title: "Eventual consistency (nhất quán cuối)"
type: topic
group: distributed-systems
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Eventual consistency"
---

## Câu hỏi tự kiểm

1. Người nhận thấy số dư đã tăng mà chưa có thông báo. Đó là lỗi hay là hành vi đúng?
2. Phần nào của lệnh chuyển nhất quán ngay, phần nào nhất quán cuối? Ranh giới nằm ở đâu?
3. "Cuối" là bao lâu ở dự án này, khi mọi thứ chạy bình thường và khi Kafka ngừng?
4. Ba điều kiện nào phải đúng để hệ thống chắc chắn hội tụ?
5. Vì sao không chờ service thông báo lưu xong rồi mới trả lời người chuyển?

## Nhất quán ngay và nhất quán cuối

- **Nhất quán ngay**: sau khi lệnh thành công, mọi lần đọc đều thấy kết quả.
- **Nhất quán cuối**: sau khi lệnh thành công có một khoảng mà nơi khác chưa thấy kết quả. Không có thay đổi mới thì cuối cùng mọi nơi khớp nhau.

Ranh giới ở dự án này là một giao dịch cơ sở dữ liệu của sổ cái:

| Dữ liệu | Mức | Vì |
| --- | --- | --- |
| Bút toán, số dư hai ví, hàng outbox | Nhất quán ngay | Cùng một giao dịch PostgreSQL |
| Sự kiện trên Kafka, rồi thông báo của người nhận | Nhất quán cuối | Được gửi sau khi giao dịch đã commit |

Tiền không bao giờ ở trạng thái "chờ khớp": hai ví nằm trong cùng một cơ sở dữ liệu. Chỉ việc báo tin là đến sau. Chặng cuối là service thông báo, lưu vào MongoDB.

## Vì sao không chờ

Chờ service thông báo trả lời thì chuyển tiền hỏng mỗi khi service đó, hoặc Kafka, ngừng. Người dùng mất khả năng chuyển tiền vì một phần không giữ tiền.

Cái giá là khoảng trễ, và giao diện phải chịu được nó: số dư đã đổi mà thông báo chưa có là hành vi đúng.

## Trễ bao lâu

Khi Kafka chạy và không có hàng chờ, độ trễ tới Kafka gồm phần chờ chu kỳ kế tiếp (`poll-interval`, mặc định 1 giây) và một lần gửi. Test `publishLatencyStaysWithinPollIntervalPlusSendTimeout` đo 20 lệnh và đòi giá trị lớn nhất không quá 6 giây, là `poll-interval` cộng `send-timeout`. Số đo ở [bản ghi đơn vị 10](../../../changes/stage-1/units/10-outbox-kafka.md).

Khi Kafka ngừng thì **không có giới hạn trên**: sự kiện chờ tới khi Kafka chạy lại. Hàng chờ dài cũng làm trễ thêm, vì mỗi chu kỳ gửi nhiều nhất `batch-size` hàng.

## Điều kiện để hội tụ

1. **Không mất thay đổi**: sự kiện nằm trong cùng giao dịch với bút toán.
2. **Thử lại tới khi được**: tiến trình chuyển tiếp không có số lần tối đa.
3. **Nhận hai lần cho cùng kết quả như một lần**: bên nghe nhận ra bản trùng qua `event-id`.

Hai điều đầu đã có ở sổ cái, trang [Event-driven design](../messaging/event-driven-design.md). Điều thứ ba ở service thông báo: `_id` của tài liệu là `event_id`, trang [MongoDB](../data/mongodb.md).

## Test

`transferSucceedsWhileKafkaIsDown` trong [EventDeliveryTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/EventDeliveryTest.java) đi qua cả vòng: dừng Kafka, chuyển tiền thành công hai lần, bật Kafka, và cả hai sự kiện tới nơi theo đúng thứ tự.

## Nguồn

- Thiết kế tổng mục 6.2 về outbox: [design.md](../../../changes/00-overall/design.md).
- Định nghĩa: W. Vogels, "Eventually Consistent", <https://www.allthingsdistributed.com/2008/12/eventually_consistent.html>.
