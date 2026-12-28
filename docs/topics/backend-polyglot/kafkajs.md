---
title: "KafkaJS"
type: topic
group: backend-polyglot
also_in: []
tier: thin
level: reference
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "KafkaJS: Kafka client"
---

## Câu hỏi tự kiểm

1. Vì sao dự án không dùng KafkaJS, dù nó chạy được?
2. Client thuần JavaScript và client bọc thư viện C khác nhau ở những gì khi vận hành?
3. `fromBeginning` có tác dụng khi nào, và khi nào không?
4. Vì sao phải commit offset cộng một?

## Trạng thái

Dự án **không dùng** KafkaJS. Yêu cầu gốc nêu nó, nên trang này ghi lý do và phần so sánh. Client đang dùng là `@confluentinc/kafka-javascript`; lựa chọn ở [0033](../../architecture/09-decisions/0033-node-kafka-client.md).

Lý do chính: bản phát hành gần nhất của KafkaJS là 2.2.4, ngày 2023-02-27. Commit cuối ở năm 2024, và ngày 2026-12-28 có 358 issue và 66 pull request đang mở. Dự án không bị đóng, nhưng không còn ai phát hành bản vá.

## So sánh

| | KafkaJS | `@confluentinc/kafka-javascript` |
| --- | --- | --- |
| Viết bằng | JavaScript | C (librdkafka), có lớp bọc cho Node |
| Cài | không cần gì thêm | tải file nhị phân theo hệ điều hành và phiên bản Node |
| Heartbeat của nhóm | ứng dụng gọi `heartbeat()` khi xử lý lâu | librdkafka tự gửi ở luồng riêng |
| Dừng bên nghe | `stop()` rồi chạy lại được | chỉ có `disconnect()` |
| NestJS | có transporter sẵn | tự viết bên nghe |
| OpenTelemetry | có instrumentation sẵn | tự viết |

Client của Confluent có một API gần giống KafkaJS, nên mã chuyển qua lại không khó. Khác biệt dễ gây lỗi: cấu hình nằm trong khối `kafkaJS`, và `fromBeginning`, `autoCommit` là thuộc tính của bên nghe chứ không phải của `subscribe` hay `run`.

## Hai điều đúng với cả hai client

- **`fromBeginning` chỉ dùng khi nhóm chưa có offset.** Nhóm đã commit thì luôn đọc tiếp từ chỗ đã commit.
- **Offset commit là offset của message kế tiếp.** Commit đúng số của message vừa xử lý thì sau khi khởi động lại, message đó tới lần nữa.

## Nguồn

Đọc ngày 2026-12-28:

- KafkaJS: <https://github.com/tulios/kafkajs>, <https://kafka.js.org/docs/consuming>.
- Client của Confluent: `INTRODUCTION.md` và `MIGRATION.md` trong <https://github.com/confluentinc/confluent-kafka-javascript>.
