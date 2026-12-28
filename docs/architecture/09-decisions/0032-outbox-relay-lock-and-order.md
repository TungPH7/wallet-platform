---
title: "0032. Tiến trình chuyển tiếp outbox: mỗi hàng một giao dịch, khoá tư vấn theo giao dịch"
status: proposed
date: 2026-12-28
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm Task 10 của chặng 1 (`changes/stage-1/plan.md`); chủ dự án chấp nhận hoặc bác. [0025](0025-transfer-rules-stage-1.md) điểm 12 và 13 đã định: một tiến trình chuyển tiếp hoạt động, gửi theo số tăng dần, lần gửi hỏng dừng lô, thử lại ở chu kỳ sau. Loại khoá, ranh giới giao dịch và mức bảo đảm thứ tự do trang này chọn.

## Context and Problem Statement

Tiến trình chuyển tiếp đọc hàng chưa gửi của `outbox_event`, gửi lên Kafka, rồi ghi `published_at`. Nhiều bản của service có thể chạy cùng lúc, và một bản có thể chết ở bất cứ bước nào. Cần chọn khoá để chỉ một bản gửi, và nói đúng thứ tự nào được bảo đảm: `seq` được gán lúc chèn, nên hàng số nhỏ có thể hiện ra sau hàng số lớn.

## Decision Drivers

- Không mất sự kiện; gửi trùng càng ít càng tốt.
- Khoá tự được nhả khi tiến trình chết, không cần dọn tay.
- Sự kiện của cùng một người nhận tới theo đúng thứ tự.
- Ít bộ phận, dễ kiểm bằng test.

## Considered Options

- Khoá tư vấn theo giao dịch, mỗi hàng một giao dịch
- Khoá tư vấn theo giao dịch, cả lô một giao dịch
- Khoá tư vấn theo phiên, giữ qua nhiều chu kỳ
- Khoá hàng của một bảng điều phối

## Decision Outcome

Chosen option: "Khoá tư vấn theo giao dịch, mỗi hàng một giao dịch", because khoá không thể bị bỏ quên, và tiến trình chết giữa chừng chỉ làm gửi lại nhiều nhất một hàng.

Mỗi hàng đi qua năm bước trong một giao dịch: thử lấy khoá, đọc hàng chưa gửi có `seq` nhỏ nhất, gửi, chờ Kafka xác nhận, ghi `published_at`. Một chu kỳ lặp lại việc đó tới khi hết hàng, đủ `batch-size`, hoặc một hàng gửi hỏng.

- **Lấy khoá và đọc hàng là hai câu lệnh.** Ở `READ COMMITTED` mỗi câu lệnh thấy dữ liệu đã commit lúc nó bắt đầu. Gộp làm một thì có thể đọc phải hàng mà bản giữ khoá trước đó vừa đánh dấu.
- **Gửi từng hàng, chờ xác nhận.** Nhờ vậy lần gửi hỏng chặn được mọi hàng sau nó.
- **Một giới hạn cho cả lần gửi**, `walletplatform.outbox.send-timeout`. Bên phát của Kafka có ba giới hạn riêng (`max.block.ms`, `request.timeout.ms`, `delivery.timeout.ms`); cả ba được đặt theo giá trị này, và tiến trình chuyển tiếp chờ không quá nó tính từ lúc gọi. Giới hạn đầu và giới hạn cuối của bên phát nối tiếp nhau, nên sau khi tiến trình chuyển tiếp bỏ cuộc, bên phát có thể còn làm tiếp thêm khoảng một `send-timeout` và sinh bản trùng. Lời gọi tới schema registry đứng trước lần gửi và có giới hạn riêng, `walletplatform.schema-registry.request-timeout`.
- **Dừng có kế hoạch thì gửi xong hàng đang gửi rồi mới dừng**, nên không gửi trùng.
- **Có thêm chỉ mục** cho hàng chưa gửi (migration `V4`). Hàng đã gửi ở lại trong bảng; thiếu chỉ mục thì câu hỏi "hàng nào tiếp theo" chậm dần.

### Thứ tự được bảo đảm

| Phạm vi | Bảo đảm | Dựa vào |
| --- | --- | --- |
| Mỗi lần chọn hàng | Gửi hàng có `seq` nhỏ nhất trong các hàng chưa gửi đang thấy được | Câu lệnh đọc |
| Cùng `message_key`, tức cùng người nhận | **Lần xuất hiện đầu tiên** của mỗi sự kiện trên Kafka theo đúng `seq`, và cũng là thứ tự commit | Hàng outbox được chèn khi đang giữ khoá số dư của người nhận ([0029](0029-ledger-posting-concurrency.md)); lệnh sau chỉ được chèn khi lệnh trước đã commit |
| Khác `message_key` | **Không bảo đảm.** Hàng `seq` 7 commit muộn thì được gửi sau hàng `seq` 8 | |
| Bản gửi lại | **Không bảo đảm** vị trí. Bản trùng có thể đứng sau sự kiện mới hơn | |

Hàng commit muộn không bị mất, vì tiến trình chuyển tiếp tìm hàng chưa có `published_at`, không nhớ số cuối đã gửi.

Bảo đảm theo người nhận còn cần hai điều: mọi nơi ghi outbox đều ghi sau `LedgerPostingService.post`, và số partition của topic không đổi.

### Consequences

- Good, because không có trạng thái khoá nào phải dọn, và kết nối trả về bể luôn sạch.
- Good, because khoá và câu ghi `published_at` đi trên cùng một kết nối: mất kết nối là mất khoá, và cũng không đánh dấu được nữa.
- Bad, because mỗi sự kiện tốn một giao dịch và một lần chờ Kafka. Một chu kỳ gửi nhiều nhất `batch-size` hàng, nên với giá trị mặc định tốc độ không quá 100 sự kiện mỗi giây.
- Bad, because "mỗi lúc chỉ một bản gửi" có một ngoại lệ: phiên cơ sở dữ liệu đứt mà tiến trình còn sống (PostgreSQL khởi động lại, kết nối rơi) thì khoá đã nhả trong khi lần gửi còn dở, và bản khác có thể gửi cùng lúc. Hàng đang gửi dở có thêm một bản trùng; không mất gì, và lần đầu của mỗi sự kiện vẫn theo `seq`.
- Bad, because trong lúc gửi, một kết nối của bể bị giữ, lâu nhất bằng `request-timeout` của schema registry cộng `send-timeout`: 7 giây với giá trị mặc định. Khi service đã có mã lược đồ thì chỉ còn `send-timeout`.
- Bad, because một hàng không bao giờ gửi được sẽ chặn mọi hàng sau nó, của mọi tenant (0025 điểm 13 đã nhận cái giá này). Ở chặng 1 dấu hiệu chỉ có trong log: dòng cảnh báo có `event_id` của hàng đó. Khi service không gọi được schema registry, logger `RestService` của thư viện Confluent còn ghi thêm ở mỗi lời gọi, có lúc kèm stack trace, không có nội dung sự kiện ([bảng từng trường hợp](../../topics/messaging/event-driven-design.md#khi-kafka-ngừng)).
- Bad, because khi máy chạy service biến mất mà không đóng kết nối, PostgreSQL chỉ biết qua TCP keepalive. Mặc định đó là của hệ điều hành và có thể tới hàng giờ; trong lúc ấy không bản nào gửi được. Chuyển tiền không bị ảnh hưởng. Cách chữa khi chạy nhiều máy: đặt `idle_in_transaction_session_timeout` hoặc `tcp_keepalives_idle`.
- Bad, because hàng đã gửi không được xoá; bảng lớn dần.

### Confirmation

`OutboxRelayTest`, `TransferOutboxTest` và `EventDeliveryTest` của `services/wallet-ledger`. Kết quả, và danh sách chỗ phá mã để kiểm test: [bản ghi đơn vị 10](../../../changes/stage-1/units/10-outbox-kafka.md). Trường hợp máy biến mất không có test.

## Pros and Cons of the Options

### Mỗi hàng một giao dịch

- Good, because chết giữa chừng thì gửi lại nhiều nhất một hàng.
- Neutral, because giữa hai hàng khoá được nhả trong chốc lát, nên hai bản có thể thay nhau gửi. Thứ tự không đổi.
- Bad, because nhiều lượt đi về cơ sở dữ liệu hơn.

### Cả lô một giao dịch

- Good, because một lần commit cho cả lô.
- Bad, because chết ở hàng thứ 90 thì cả 90 hàng được gửi lại.
- Bad, because giao dịch mở lâu bằng cả lô; PostgreSQL không dọn được hàng cũ trong lúc đó.

### Khoá theo phiên

- Good, because một bản giữ khoá liên tục, và mỗi hàng vẫn được đánh dấu ngay.
- Bad, because khoá còn nguyên khi giao dịch bị huỷ, và bể kết nối không tự nhả nó. Quên nhả ở một nhánh lỗi là không bản nào gửi được nữa.

### Khoá hàng của một bảng điều phối

- Good, because là khoá hàng thông thường, nhìn thấy ngay trong lược đồ.
- Bad, because cần thêm một bảng, quyền trên nó và hàng khởi tạo, mà hành vi giống khoá tư vấn theo giao dịch.

## More Information

Đọc ngày 2026-12-28:

- Khoá tư vấn: khoá theo giao dịch "are automatically released at the end of the transaction", khoá theo phiên "is held until explicitly released or the session ends" và còn lại sau khi huỷ giao dịch: <https://www.postgresql.org/docs/18/explicit-locking.html>. Khoá tư vấn riêng cho từng database: <https://www.postgresql.org/docs/18/view-pg-locks.html>.
- PostgreSQL nhận ra kết nối đã mất khi nào, `tcp_keepalives_idle`: <https://www.postgresql.org/docs/18/runtime-config-connection.html>.
- Giới hạn của bên phát, `linger.ms` mặc định 5 từ Kafka 4.0: <https://kafka.apache.org/43/configuration/producer-configs/>. Thư viện đang dùng là bản 4.4, tài liệu đọc là của 4.3.
- Gửi rồi chờ có giới hạn: <https://docs.spring.io/spring-kafka/reference/kafka/sending-messages.html>.
