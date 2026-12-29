---
title: "Chuyển tiền nội bộ"
---

Chuyển tiền nội bộ giữa hai ví trong cùng một tenant. Đây là năng lực số 4 trong danh sách năng lực nghiệp vụ của thiết kế tổng (mục 5.2). Các service tham gia: `api-gateway`, `wallet-ledger`, `notification`, cùng ứng dụng ví `wallet-web`. Tính năng được xây từ chặng 1.

## Đã xây

Người dùng ví đăng nhập vào [ứng dụng ví](../../../apps/wallet-web/README.md), điền số ví nhận, số tiền và ghi chú ở trang `/transfer`. Cổng API kiểm token và tenant rồi chuyển lệnh tới [wallet-ledger](../../../services/wallet-ledger/README.md), nơi ghi bút toán và phát sự kiện. Sau khi thành công, ứng dụng mở trang số dư kèm câu báo; người nhận thấy một [thông báo](../notifications/README.md).

Mỗi biểu mẫu mang một khoá chống trùng, nên gửi lại không chuyển tiền lần nữa. Ứng dụng làm gì khi chưa rõ kết quả: [0036](../../architecture/09-decisions/0036-transfer-form-and-unknown-outcomes.md).

## Tiêu chí hoàn thành

Mỗi dòng là một tiêu chí chấp nhận của [PRD, mục chuyển tiền nội bộ](../prd.md#chuyển-tiền-nội-bộ-câu-chuyện-người-dùng-và-tiêu-chí-chấp-nhận), cùng số và cùng câu chữ; nguồn thiết kế của từng tiêu chí ghi ở PRD. Ô được đánh dấu khi có bằng chứng: test hoặc kết quả chạy ghi trong bản ghi đơn vị review.

- [ ] IT-01: Có sẵn một tenant (`alpha`) và hai người dùng ví của tenant đó (`an`, `binh`), nạp bằng dữ liệu mẫu (Keycloak và migration); không có tenant hay tài khoản nào viết cứng trong code. Mỗi người dùng nạp sẵn có một ví; số dư mở đầu là 1.000.000 đồng (`an`) và 200.000 đồng (`binh`), lấy từ file dữ liệu mẫu và ghi bằng một giao dịch `OPENING` (theo [0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 3 và 4).
- [ ] IT-02: Người dùng ví nạp sẵn đăng nhập được vào ứng dụng ví Next.js qua Keycloak.
- [ ] IT-03: Sau khi đăng nhập, người dùng thấy số dư ví của chính mình. Điều kiện trước: người dùng nạp sẵn có một ví với số dư mở đầu ghi ở IT-01 (theo [0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 3).
- [ ] IT-04: Người dùng A chuyển một số tiền không lớn hơn số dư cho người dùng B cùng tenant: lệnh thành công, số dư ví gửi giảm và số dư ví nhận tăng đúng bằng số tiền chuyển. Điều kiện trước: ví của A có số dư lớn hơn 0; số dư mở đầu ghi ở IT-01 (theo [0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 3).
- [ ] IT-05: Sau khi lệnh ở IT-04 thành công, service thông báo nghe sự kiện, lưu thông báo, và người nhận thấy thông báo đó trong ứng dụng ví.
- [ ] IT-06: Giao diện ứng dụng ví và thông báo lỗi của API hiển thị được bằng tiếng Việt và tiếng Anh.
- [ ] IT-07: Ứng dụng ví ghi rõ đây là môi trường thử nghiệm.
- [ ] IT-08: Ở chặng 1, ứng dụng ví không có chức năng đăng ký; các tài khoản đăng nhập được là các tài khoản nạp sẵn.
- [ ] IT-09: Lệnh chuyển tiền không có token hợp lệ bị cổng API từ chối và không tới service ví và sổ cái.
- [ ] IT-10: Cổng API xác định tenant từ tên miền của yêu cầu; nếu tenant đó không khớp tenant trong token thì yêu cầu bị từ chối.
- [ ] IT-11: Ví nhận phải thuộc cùng tenant với ví gửi; lệnh chuyển sang ví của tenant khác không ghi gì vào sổ cái. Điều kiện trước: có một tenant thứ hai có ví; tenant đó (`beta`) chỉ là dữ liệu của test tích hợp và E2E, lát hằng ngày không nạp nó (theo [0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 5).
- [ ] IT-12: Lệnh chuyển số tiền lớn hơn số dư ví gửi bị từ chối: không có bút toán nào được ghi, số dư hai ví không đổi.
- [ ] IT-13: Mỗi lệnh chuyển tiền thành công ghi các bút toán kép mà tổng nợ bằng tổng có.
- [ ] IT-14: Lệnh chuyển tiền là một thao tác của riêng service ví và sổ cái, trong một giao dịch cơ sở dữ liệu, không đi qua service điều phối thanh toán; lỗi xảy ra giữa chừng thì không còn bút toán nào của lệnh đó và số dư hai ví không đổi.
- [ ] IT-15: Lệnh chuyển tiền mang một khoá chống trùng do bên gọi cấp. Lệnh thiếu khoá bị từ chối với mã 400 `IDEMPOTENCY_KEY_REQUIRED` (theo [0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 7).
- [ ] IT-16: Gửi cùng một lệnh chuyển tiền (cùng khoá chống trùng) hai lần thì ví gửi chỉ bị trừ tiền một lần và sổ cái chỉ có một bộ bút toán cho lệnh đó. Gửi lại một lệnh đã ghi thì nhận kết quả đã lưu, mã 200. Lệnh bị từ chối, hoặc hỏng mà chưa được ghi, không giữ khoá: gửi lại cùng khoá thì lệnh được xét lại từ đầu (theo [0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 7).
- [ ] IT-17: Mọi khoá duy nhất trong sổ cái, kể cả khoá chống trùng, gồm mã tenant: cùng một giá trị khoá ở hai tenant khác nhau là hai lệnh độc lập. Điều kiện trước: có một tenant thứ hai, như ở IT-11.
- [ ] IT-18: Bút toán đã ghi không bị sửa hay xoá; sai thì sửa bằng bút toán đảo.
- [ ] IT-19: Sự kiện của lệnh chuyển tiền được ghi theo mẫu outbox, nguyên tử với giao dịch cơ sở dữ liệu: lệnh đã ghi thì sự kiện tới Kafka; lệnh bị huỷ giữa chừng thì không có sự kiện.
- [ ] IT-20: Sự kiện chuyển tiền là một loại sự kiện có lược đồ; lược đồ nằm trong repo và có phiên bản.
- [ ] IT-21: Có một contract test cho sự kiện chuyển tiền, CI chạy nó, và CI báo lỗi khi sự kiện không còn đúng hợp đồng mà service thông báo dựa vào. Kiểm tra tương thích bằng schema registry không thuộc tiêu chí này (mục Thiết kế chưa quyết).
- [ ] IT-22: Tắt service thông báo giữa chừng rồi bật lại thì thông báo của lệnh chuyển tiền vẫn tới người nhận.
- [ ] IT-23: Một lệnh chuyển tiền tạo một trace liền từ trình duyệt qua cổng API, sổ cái, Kafka tới service thông báo, và trace đó hiển thị trên Tempo.
- [ ] IT-24: Log của các service trên luồng gắn mã trace của yêu cầu.
- [ ] IT-25: Có một bảng theo dõi tần suất, lỗi và độ trễ của luồng.
- [ ] IT-26: Có test unit, test integration với cơ sở dữ liệu và Kafka thật trong container, một contract test cho sự kiện, và một kịch bản E2E.
- [ ] IT-27: Kịch bản E2E qua trên máy và trên AWS.
- [ ] IT-28: Chi phí buổi dựng AWS để chạy IT-27 nằm trong ngân sách 20 USD của tháng đó.

Hạn mức, giữ tiền và xác thực bổ sung khi chuyển tiền không thuộc chặng 1 (thiết kế mục 12.2), nên không có tiêu chí ở đây; xem [mục tương ứng của PRD](../prd.md#không-thuộc-tiêu-chí-của-chuyển-tiền-nội-bộ-ở-chặng-1).
