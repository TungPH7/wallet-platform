---
title: "0025. Quy ước của lệnh chuyển tiền và của chặng 1"
status: proposed
date: 2026-12-27
decision-makers: chủ dự án
---

## Context and Problem Statement

Chặng 1 xây một luồng chuyển tiền nội bộ từ đầu tới cuối. Thiết kế và PRD để mở nhiều điều mà luồng đó cần (PRD, mục [Thiết kế chưa quyết](../../features/prd.md#thiết-kế-chưa-quyết)): số tiền có giới hạn nào, lệnh gửi lại nhận kết quả gì, lời gọi nào phải có giới hạn thời gian. Không chốt chúng ở một nơi thì mỗi service tự chọn, và test của các task không khớp nhau.

Trang này gom 22 điểm. Tất cả là lựa chọn của người viết [kế hoạch chặng 1](../../../changes/stage-1/plan.md) (mục "Lựa chọn của người viết kế hoạch, cần chủ dự án soát"), chưa được chủ dự án quyết. Việc xây đi theo trang ở trạng thái `proposed` ([0027](0027-build-all-stages-before-owner-review.md)); điểm nào bị bác hay sửa về sau thì các task dùng điểm đó được làm lại. Số điểm giữ nguyên như trong kế hoạch, để task, test và tài liệu trích "0025 điểm N".

Chủ dự án nên xem trước:

- **Điểm 12**: hai chỗ khác thiết kế mục 6.6.
- **Điểm 7**: lệnh bị từ chối không giữ khoá chống trùng, và rủi ro đi kèm; ba chỗ khác bản nháp của IETF.
- **Điểm 20**: hai chỗ khác RFC 10017 và OWASP.

## Decision Drivers

- Tiền không được mất hay nhân đôi, kể cả khi gửi lại hay lỗi giữa chừng (thiết kế mục 4.2, 6.3).
- Mỗi điểm viết được thành test có giá trị cụ thể.
- Không làm trước phần việc mà thiết kế xếp vào chặng sau (mục 11.1, 12.2).
- Giữ bốn điều cấm của sản phẩm và không đi tắt kiểu demo (mục 2.3).
- Mỗi giá trị có một nguồn; không viết cứng trong mã.

## Considered Options

- (a) Chốt cả 22 điểm trong một trang trước khi viết mã
- (b) Để mỗi task tự chọn khi làm tới
- (c) Mỗi điểm một trang quyết định riêng

Mỗi điểm còn có các phương án riêng, ghi ngay tại điểm đó.

## Decision Outcome

Chosen option: "(a) Chốt cả 22 điểm trong một trang trước khi viết mã", because nhiều điểm được vài service cùng dùng (giới hạn số tiền, mã lỗi, cấu hình tenant), nên chúng phải có trước service đầu tiên và ở một chỗ để trích.

Loại "(b) Để mỗi task tự chọn khi làm tới", vì task sau phải đoán hoặc sửa lại lựa chọn của task trước.

Loại "(c) Mỗi điểm một trang quyết định riêng", vì đa số điểm chỉ dài vài câu và phụ thuộc nhau; 22 trang khó soát hơn một trang.

### Điểm 1: tiền

**Quyết định.** Chặng 1 chỉ có một đơn vị tiền, VND, không có phần thập phân; số tiền là số nguyên đồng. Một lệnh chuyển hợp lệ khi số tiền từ 1 tới 9.007.199.254.740.991 (2^53 − 1). Số dư của một ví người dùng cũng không vượt mức đó; lệnh làm ví nhận vượt mức bị từ chối với mã lỗi `BALANCE_LIMIT_EXCEEDED`. Cơ sở dữ liệu và message Protobuf dùng số nguyên 64 bit. Không có phí. Không có hạn mức nghiệp vụ ở chặng 1; giới hạn trên là giới hạn kỹ thuật của kiểu số.

**Phương án khác.** Cho tới hết số nguyên 64 bit và gửi số tiền trong JSON dưới dạng chuỗi; số thập phân kèm số chữ số lẻ của từng đơn vị tiền.

**Lý do.** 2^53 − 1 là số nguyên lớn nhất mà bên dùng JavaScript (service thông báo, giao diện) đọc từ JSON không mất chính xác [S1, S2]. Dạng chuỗi buộc mọi bên tự đổi kiểu, để đổi lấy khoảng giá trị mà một ví thử không cần. Phần thập phân chưa có chỗ dùng khi chỉ có VND.

**Nguồn.** PRD, "Thiết kế chưa quyết": đơn vị tiền, số chữ số thập phân, số tiền nhỏ nhất và lớn nhất; phí của chuyển tiền nội bộ. Thiết kế mục 12.2 xếp hạn mức vào "Chưa làm ở chặng 1".

### Điểm 2: tài khoản sổ cái

**Quyết định.** Mỗi tenant có một tài khoản hệ thống loại `SYSTEM_TEST_FUNDS`, là loại duy nhất được phép âm. Ví người dùng (`USER_WALLET`) không được âm.

**Phương án khác.** Không có tài khoản hệ thống, số dư mở đầu là một con số ghi thẳng vào ví; một tài khoản hệ thống dùng chung cho mọi tenant.

**Lý do.** Bút toán kép cần một bên đối ứng cho số dư mở đầu; ghi thẳng con số thì tổng nợ không bằng tổng có. Tài khoản dùng chung làm bút toán của hai tenant dính vào nhau. Tên loại nói rõ đây là tiền thử.

**Nguồn.** Thiết kế mục 6.3 "số dư không âm trừ khi tài khoản được phép"; PRD, "Thiết kế chưa quyết": loại tài khoản nào được phép có số dư âm.

### Điểm 3: ví và số dư mở đầu

**Quyết định.** Mỗi người dùng nạp sẵn có một ví. Số dư mở đầu được ghi bằng một giao dịch loại `OPENING`: ghi nợ `SYSTEM_TEST_FUNDS`, ghi có ví người dùng. Số tiền mở đầu là giá trị của file dữ liệu mẫu (1.000.000 đồng và 200.000 đồng), không nằm trong mã.

**Phương án khác.** Một chức năng nạp tiền thử trong giao diện; cập nhật thẳng cột số dư khi nạp dữ liệu.

**Lý do.** Giao diện chặng 1 không có chức năng nạp tiền (thiết kế mục 12.2). Cập nhật thẳng cột số dư tạo ra số tiền không có bút toán giải thích, trái với bất biến của mục 6.3.

**Nguồn.** PRD, "Thiết kế chưa quyết": ví mẫu và số dư ban đầu (IT-01, IT-03, IT-04). Thiết kế mục 2.3 điểm 1 và mục 6.1 "tenant và người dùng được nạp sẵn bằng dữ liệu mẫu qua migration".

### Điểm 4: tenant và người dùng mẫu

**Quyết định.** Tenant `alpha`, hai người dùng `an` và `binh`, email dưới tên miền `.test`. Tên không trùng ngân hàng hay ví thật nào. Mật khẩu của người dùng mẫu và mọi bí mật khác không nằm trong repo: script bật lát sinh ngẫu nhiên ở lần chạy đầu và lưu vào một file bị git bỏ qua.

**Phương án khác.** Mật khẩu mẫu cố định ghi trong README; tên và thương hiệu giống một ví có thật để demo quen mắt.

**Lý do.** Repo công khai, nên mật khẩu cố định là bí mật ai cũng đọc được, và cùng dữ liệu mẫu này chạy cả trên AWS. Tên giống thật vi phạm điều cấm mạo danh.

**Nguồn.** Thiết kế mục 12.2 "Keycloak với một tenant và hai người dùng nạp sẵn"; mục 2.3 điểm 2, 3 và 5; mục 6.6 "Không có bí mật trong repo".

### Điểm 5: tenant thứ hai

**Quyết định.** Tenant `beta` chỉ là dữ liệu của test tích hợp và E2E; lát hằng ngày nạp một tenant.

**Phương án khác.** Nạp sẵn cả hai tenant ở mọi môi trường.

**Lý do.** Thiết kế chỉ nạp sẵn một tenant. Các tiêu chí về cô lập vẫn cần tenant thứ hai, và test có đủ điều đó mà lát hằng ngày không phải mang thêm.

**Nguồn.** PRD, "Thiết kế chưa quyết": tenant thứ hai (IT-11, IT-17). Thiết kế mục 12.2.

### Điểm 6: người nhận

**Quyết định.** Người nhận được chỉ định bằng số ví (`walletNumber`), một chuỗi 10 chữ số duy nhất trong tenant.

**Phương án khác.** Số điện thoại hoặc email của người nhận; mã nội bộ (UUID) của ví.

**Lý do.** Số điện thoại và email là dữ liệu cá nhân, mà chuyển tiền không cần chúng. UUID khó đọc và khó gõ. Số ví là chuỗi để giữ được số 0 ở đầu.

**Nguồn.** Thiết kế mục 12.2 "chuyển tiền cho một người dùng khác cùng tenant" không nói người nhận được chỉ định bằng gì; mục 6.4 "Mọi khoá duy nhất trong sổ cái đều gồm mã tenant".

### Điểm 7: khoá chống trùng

**Quyết định.** Header `Idempotency-Key`, bắt buộc, 1 đến 64 ký tự thuộc `[A-Za-z0-9_-]`. Duy nhất theo bộ (tenant, người gọi, khoá).

Chỉ lệnh đã ghi mới giữ khoá. Lệnh bị từ chối, hoặc gặp lỗi mà chưa được ghi, thì không giữ khoá: gửi lại cùng khoá thì lệnh được xét lại từ đầu, kể cả khi nội dung đã đổi. Lỗi đúng lúc commit có thể để lại một lệnh đã ghi: khi đó khoá được giữ, và lần gửi lại nhận kết quả đã lưu. Lần gửi đồng thời đang chờ một lần đầu bị từ chối cũng được xét lại như vậy.

| Trường hợp | Kết quả |
| --- | --- |
| Lần đầu, thành công | 201 |
| Lần đầu đã ghi; gửi lại cùng khoá, cùng nội dung | 200, kết quả của lần đầu, header `Idempotent-Replayed: true` |
| Lần đầu đã ghi; cùng khoá, khác nội dung | 422 `IDEMPOTENCY_KEY_REUSED` |
| Lần đầu bị từ chối, hoặc gặp lỗi mà chưa được ghi; gửi lại cùng khoá, nội dung bất kỳ | Xét lại từ đầu, như một lần đầu |
| Thiếu khoá | 400 `IDEMPOTENCY_KEY_REQUIRED` |

**Phương án khác.** Service tự nhận ra lệnh trùng bằng cách so nội dung trong một khoảng thời gian; khoá nằm trong thân của yêu cầu; gửi lại thì báo lỗi "đã xử lý" thay vì trả lại kết quả; lưu cả lệnh bị từ chối và trả lại đúng lời từ chối đó khi gửi lại.

**Lý do.** Hai lệnh giống hệt nhau có thể đều là ý muốn thật của người dùng, nên chỉ bên gọi biết đâu là gửi lại. Trả lại kết quả của lệnh đã ghi cho phép bên gọi thử lại khi mất kết nối mà không sợ bị trừ tiền hai lần. Thêm người gọi vào bộ khoá để khoá của người này không đụng khoá của người khác.

Lệnh bị từ chối không giữ khoá (phiên điều phối quyết ngày 2026-12-26) vì hai lẽ:

- Hàng giữ khoá và các bút toán nằm trong cùng một giao dịch cơ sở dữ liệu, nên một lệnh bị từ chối không ghi gì, kể cả khoá.
- Ứng dụng ví giữ một khoá cho mỗi biểu mẫu tới khi chuyển thành công. Nếu lời từ chối được lưu, người dùng gặp `INSUFFICIENT_FUNDS` rồi giảm số tiền sẽ nhận `IDEMPOTENCY_KEY_REUSED`.

Lưu lời từ chối còn cần một bảng thứ hai, một lần ghi sống sót khi giao dịch chính bị huỷ, một quy tắc lỗi nào được lưu, và sửa sáu task.

**Rủi ro đã chấp nhận, chủ dự án cần biết.** Một bản gửi trùng tới trễ của một lệnh đã bị từ chối có thể thành công về sau, nếu trong lúc đó ví gửi đã nhận thêm tiền. Nếu trong lúc đó người dùng đã gửi một lệnh mới với khoá mới, bản trùng tới trễ vẫn có thể được ghi, và kết quả xấu nhất là hai lệnh chuyển. Mỗi khoá vẫn chỉ có tối đa một lệnh được ghi.

**So với bản nháp chuẩn của IETF** [S3], là bản nháp, chưa phải RFC. Mã 400 khi thiếu khoá và 422 khi khoá dùng lại với nội dung khác là đúng khuyến nghị của nó. Ba chỗ khác:

- *Cú pháp.* Bản nháp quy định giá trị là một chuỗi của Structured Fields, tức nằm trong dấu ngoặc kép. Ở đây giá trị viết trần, và dấu ngoặc kép nằm ngoài tập ký tự cho phép, nên bên gọi theo đúng bản nháp sẽ bị từ chối. Đổi lại, khoá dễ kiểm và dễ gõ bằng tay.
- *Gửi lại khi lần đầu chưa xong.* Bản nháp khuyên trả 409. Ở đây lần sau chờ lần đầu kết thúc: lần đầu được ghi thì nhận kết quả của nó, lần đầu bị từ chối thì được xét lại từ đầu (kế hoạch, mục "Review Focus" điểm 2). Vì vậy danh mục mã lỗi không có 409. Lệnh chuyển là một giao dịch cơ sở dữ liệu ngắn, và thời gian chờ có giới hạn của điểm 12.
- *Thời hạn của khoá.* Mục 2.3 của bản nháp khuyên bên cung cấp định ra và công bố khi nào khoá hết hạn. Ở chặng 1, khoá của lệnh đã ghi không hết hạn, vì nó nằm trong hàng giao dịch chỉ-ghi-thêm của sổ cái. Chính sách hết hạn là việc còn mở, chờ chủ dự án.

**Nguồn.** Thiết kế mục 6.6 "Mọi lệnh ghi tiền nhận một khoá chống trùng do bên gọi cấp"; PRD, "Thiết kế chưa quyết": lệnh gửi lại lần hai (IT-16) và lệnh thiếu khoá (IT-15).

### Điểm 8: chuyển tới chính ví của mình

**Quyết định.** Bị từ chối: 422, mã lỗi `SAME_WALLET`.

**Phương án khác.** Cho phép và ghi hai dòng triệt tiêu nhau; trả thành công mà không ghi gì.

**Lý do.** Lệnh như vậy không đổi số dư nào, nên gần như chắc là nhầm số ví. Trả thành công mà không ghi gì là báo sai sự thật.

**Nguồn.** PRD, "Thiết kế chưa quyết": có cho chuyển tiền tới chính ví của mình không.

### Điểm 9: ví nhận ở tenant khác hoặc không tồn tại

**Quyết định.** Cả hai cho cùng một câu trả lời: 404, mã lỗi `WALLET_NOT_FOUND`.

**Phương án khác.** Mã riêng cho ví ở tenant khác, ví dụ 403.

**Lý do.** Hai câu trả lời khác nhau để lộ rằng ví của tenant khác có tồn tại, trong khi mỗi tenant là một công ty riêng.

**Nguồn.** PRD, IT-11: lệnh chuyển sang ví của tenant khác không ghi gì, nhưng PRD không nói trả lời thế nào. Thiết kế mục 6.4 "Danh tính người dùng độc lập giữa các tenant".

### Điểm 10: thông báo

**Quyết định.** Chỉ người nhận có thông báo. Service thông báo lưu loại thông báo và tham số (số tiền, số ví gửi), không lưu câu chữ; giao diện dựng câu theo ngôn ngữ đang chọn.

**Phương án khác.** Báo cho cả người gửi; lưu sẵn câu chữ của một hoặc cả hai ngôn ngữ.

**Lý do.** Người gửi đã thấy kết quả ngay trên màn hình. Câu chữ lưu sẵn không đổi theo khi người dùng đổi ngôn ngữ, và sửa câu thì phải sửa dữ liệu cũ.

**Nguồn.** PRD, "Thiết kế chưa quyết": nội dung thông báo, và người gửi có nhận thông báo không. Thiết kế mục 12.2 "người nhận thấy thông báo"; mục 6.6 về đa ngôn ngữ.

### Điểm 11: cô lập tenant trong cơ sở dữ liệu

**Quyết định.** Ở chặng 1 mọi bảng có cột `tenant_id`; mọi khoá duy nhất gồm `tenant_id` (trừ khoá chính và `outbox_event.event_id`, là UUID sinh ngẫu nhiên, không mang giá trị nghiệp vụ nào); mọi truy vấn lọc theo tenant và có test. Row-Level Security vào ở chặng 2.

**Phương án khác.** Bật Row-Level Security ngay từ chặng 1.

**Lý do.** Thiết kế mục 11.1 xếp "cô lập tenant" vào chặng 2, cùng lúc với trang so sánh các cách cô lập (mục 6.3). Có sẵn cột và khoá từ đầu thì chặng 2 không phải sửa lược đồ. Cái giá: ở chặng 1, một truy vấn quên lọc chỉ bị test bắt, không bị cơ sở dữ liệu chặn.

**Nguồn.** PRD, "Thiết kế chưa quyết": Row-Level Security từ chặng 1 hay chặng 2. Thiết kế mục 6.3, 6.4.

### Điểm 12: giới hạn thời gian và thử lại

**Quyết định.** Ở chặng 1 mọi lời gọi ra ngoài tiến trình có giới hạn thời gian đặt bằng cấu hình: cổng tới service; service tới cơ sở dữ liệu, Kafka, Keycloak, schema registry; phía server của giao diện tới cổng, Keycloak và bộ thu trace. Mỗi chặng gọi có một test "phụ thuộc chậm thì trả lỗi có mã trong thời gian đã cấu hình".

Thử lại chỉ có ở hai nơi:

- *Tiến trình chuyển tiếp outbox* thử lại ở chu kỳ sau. Chu kỳ là cấu hình; không có số lần tối đa.
- *Bên nghe Kafka* có số lần thử và khoảng chờ là cấu hình. Hết số lần thử thì dừng tiến trình mà không ghi nhận offset, để hệ điều phối bật lại nó.

**Giới hạn thứ nhất: message hỏng thì bỏ qua, phụ thuộc hỏng thì không.** Một message không giải mã được hoặc không qua kiểm tra nội dung sẽ không bao giờ thành công khi thử lại. Bên nghe bỏ qua nó: commit offset, rồi ghi log topic, partition, offset của nó và đếm nó trong một metric. Một message hỏng vì phụ thuộc không chạy (MongoDB, schema registry) thì không bao giờ bị bỏ qua. Topic chứa message hỏng (dead-letter) vào ở chặng 3.

**Giới hạn thứ hai: hai chỗ khác thiết kế, chủ dự án cần biết.** Thiết kế mục 6.6 viết "Mọi lời gọi ra ngoài service có giới hạn thời gian, thử lại có giới hạn, và ngắt mạch".

1. **Khác thiết kế, chủ dự án cần biết: ngắt mạch và thử lại có giới hạn lùi sang chặng 3** cho mọi lời gọi ngoài tiến trình chuyển tiếp và bên nghe, cùng trang `circuit-breaker-retry-timeout`. Ở chặng 1 các lời gọi đó chỉ có giới hạn thời gian.
2. **Khác thiết kế, chủ dự án cần biết: tiến trình chuyển tiếp thử lại không có số lần tối đa.** Một outbox phải giao được sự kiện sớm hay muộn; bỏ cuộc nghĩa là mất sự kiện của một lệnh chuyển đã ghi.

**Phương án khác.** Làm đủ ba thứ của mục 6.6 cho mọi lời gọi ngay ở chặng 1; tiến trình chuyển tiếp bỏ cuộc sau N lần và đánh dấu hàng hỏng; bên nghe dừng ở mọi message lỗi, kể cả message hỏng.

**Lý do.** Mục 12.2 đã lùi ngắt mạch ở cổng, và mục 11.1 xếp "ngắt mạch, thử lại" vào chặng 3, nơi có bộ giả lập gây lỗi để thử chúng. Giới hạn thời gian thì không lùi, vì thiếu nó một phụ thuộc chậm làm treo cả luồng. Nếu bên nghe dừng ở cả message hỏng, một message duy nhất chặn mọi thông báo sau nó trong partition. Cái giá: lỗi thoáng qua của một phụ thuộc tới thẳng người dùng ở chặng 1, và người dùng thử lại bằng cùng khoá chống trùng.

**Nguồn.** PRD, "Thiết kế chưa quyết": lời gọi nào phải có giới hạn thời gian, thử lại và ngắt mạch ở chặng 1. Thiết kế mục 6.6, 11.1, 12.2.

### Điểm 13: outbox

**Quyết định.** Tiến trình chuyển tiếp là một tác vụ định kỳ trong service ví và sổ cái. Mỗi lúc chỉ một tiến trình chuyển tiếp hoạt động (giữ một khoá của cơ sở dữ liệu). Hàng được gửi theo một số thứ tự tăng dần; một lần gửi hỏng làm dừng cả lô, không gửi vượt lên trước. Công cụ đọc log thay đổi của cơ sở dữ liệu không dùng ở chặng 1.

**Phương án khác.** Đọc log thay đổi của cơ sở dữ liệu (change data capture) bằng một thành phần riêng; nhiều tiến trình chuyển tiếp chạy song song.

**Lý do.** Một tác vụ định kỳ không thêm container nào vào lát, vốn có mức hướng dẫn 8 GB. Chạy song song nhanh hơn nhưng mất thứ tự, mà lưu lượng chặng 1 không cần. Cái giá: sự kiện trễ tối đa thêm một chu kỳ quét, và một hàng không gửi được giữ lại mọi hàng sau nó.

**Nguồn.** Thiết kế mục 6.2 "Ghi sự kiện ra Kafka phải nguyên tử với giao dịch cơ sở dữ liệu sinh ra nó (mẫu outbox hoặc tương đương)"; mục 12.2 "ghi sự kiện theo mẫu outbox"; mục 3 về bộ nhớ của lát.

### Điểm 14: contract test của sự kiện

**Quyết định.** File hợp đồng được trao giữa bên nghe và bên phát qua bước build trong repo. Pact Broker vào khi có hợp đồng REST đầu tiên giữa hai service (chặng 3).

**Phương án khác.** Chạy Pact Broker ngay từ chặng 1.

**Lý do.** Cả hai bên nằm trong một repo và một lần chạy CI, nên chưa có gì để broker điều phối. Thiết kế mục 7.6 và [0010](0010-load-and-contract-testing-tools.md) gắn broker với hợp đồng REST giữa các service, không với sự kiện.

**Nguồn.** Thiết kế mục 12.2 "một contract test cho sự kiện"; mục 7.6.

### Điểm 15: trang kiến thức `nginx`

**Quyết định.** Đổi `stage` của trang `nginx` (mức mỏng, đang đăng ký ở chặng 1) sang 4, nơi giao diện tĩnh được phát qua S3 và CloudFront và có thể so với Nginx trong cụm. Nếu chủ dự án bác điểm này trước Task 30, Task 30 viết trang ở mức mỏng và ghi rõ chặng 1 không dùng Nginx ở đâu.

**Phương án khác.** Viết trang ở chặng 1 dù chưa dùng; thêm một Nginx vào lát chỉ để có chỗ dùng.

**Lý do.** Lớp biên là Traefik ([0022](0022-gateway-api-traefik-bundled-with-k3s.md)), nên chặng 1 không có chỗ nào dùng Nginx thật, trong khi mức mỏng đòi một chỗ dùng thật. Việc đổi `stage` làm ở Task 29, không làm trong đơn vị viết trang này.

**Nguồn.** Thiết kế mục 8: mức "Mỏng" nghĩa là "Có một chỗ dùng thật trong hệ thống", và Nginx ở mức đó.

### Điểm 16: nhịp làm

**Quyết định.** Các task làm lần lượt, mỗi task một nhánh và một pull request, có test, vòng soát độc lập, CI và bản ghi đơn vị trước khi merge. Task sau bắt đầu khi task trước đã merge, không chờ chủ dự án review. Không có giới hạn số đơn vị mỗi tuần. Một điểm dừng duy nhất: khi chặng 1 đã xây. Mỗi đơn vị vẫn đủ nhỏ để review trong không quá 2 giờ.

**Phương án khác.** Bản trước của điểm này: giới hạn số đơn vị mỗi tuần và điểm dừng theo nhóm task; làm nhiều task song song.

**Lý do.** Chủ dự án đã quyết không để việc xây chờ review (0027), nên bản trước bị rút. Làm lần lượt thì mỗi task đứng trên mã đã merge và đã soát.

**Nguồn.** [0027](0027-build-all-stages-before-owner-review.md) điểm 4, 6 và 11; thiết kế mục 10.1, 10.3.

### Điểm 17: trace "từ trình duyệt" (IT-23)

**Quyết định.** Trình duyệt tự tạo span đầu tiên của lệnh chuyển và gửi nó về bộ thu qua một đường cùng tên miền của ứng dụng ví, để không mở bộ thu ra ngoài. Nếu bước tra ở Task 20 cho thấy cách này không làm được với phiên bản Next.js đang dùng thì dừng và báo phiên điều phối.

**Phương án khác.** Trace bắt đầu ở phía server của ứng dụng ví; trình duyệt gửi thẳng tới bộ thu.

**Lý do.** Bắt đầu ở phía server là một cách hiểu hẹp hơn của IT-23, nên chuyển sang nó cần một trang `proposed` riêng. Gửi thẳng tới bộ thu thì phải mở bộ thu ra Internet.

**Nguồn.** Thiết kế mục 12.2 "một trace liền từ trình duyệt qua cổng, sổ cái, Kafka tới thông báo"; PRD, IT-23. Tính khả thi với Next.js **chưa xác nhận**.

### Điểm 18: registry cho image ở chặng 1

**Quyết định.** CI đẩy image lên registry của GitHub. ECR chỉ nhận image bên trong một buổi dựng AWS, sau khi hàng rào chi phí của Task 26 đã có, và kho ECR có quy tắc vòng đời giới hạn số image giữ lại. Buổi dựng dùng lại đúng image mà CI đã dựng và quét, chép sang ECR; máy của agent không dựng image cho AWS.

**Phương án khác.** CI đẩy thẳng lên ECR ở mỗi lần merge; buổi dựng tự dựng image tại chỗ.

**Lý do.** Không hành động nào trên AWS được xảy ra trước hàng rào chi phí. Mỗi lần merge đẩy bốn image thì tiền lưu trữ thường trực tăng dần. Dựng lại tại chỗ thì thứ chạy trên AWS không phải thứ đã được quét.

**Nguồn.** Thiết kế mục 12.2 "đẩy ảnh lên registry" không nói registry nào; mục 7.2 "Trước lần dựng đầu tiên phải có: cảnh báo ngân sách, lệnh huỷ sạch đã thử" và ECR trong các khoản thường trực.

### Điểm 19: lời gọi bên trong một môi trường

**Quyết định.** Không container hay pod nào phân giải tên máy của tenant.

- Phía server của ứng dụng ví gọi cổng ở một địa chỉ nội bộ là cấu hình (`WALLET_WEB_GATEWAY_URL`) và đặt header `Host` bằng `host` của tenant.
- Cổng luôn nhận diện tenant từ `Host`; lớp biên giữ nguyên `Host` khi chuyển tiếp.
- Service tới Keycloak đi qua `issuerInternalUrl` của tenant, còn `iss` của token được so với `issuer` công khai.
- Chỉ trình duyệt và bộ chạy E2E dùng tên máy của tenant.

**Phương án khác.** Gọi cổng qua lớp biên bằng tên máy công khai.

**Lý do.** Phương án kia cần mọi container phân giải được tên máy công khai, điều khác nhau giữa Compose, k3d và AWS. Trong container, tên dưới `.localhost` trỏ về địa chỉ loopback của chính container đó [S4], không về máy chủ. Cái giá: cổng phải tin `Host` do phía server của ứng dụng ví đặt, nên việc đối chiếu tenant với token vẫn là lớp chặn thật.

**Nguồn.** Thiết kế mục 6.4 "Tenant được xác định từ tên miền của yêu cầu và phải khớp với thông tin tenant trong token". Đặt `Host` từ Node: `fetch` của Node 24.17.0 bỏ qua header này mà không báo, còn `node:http` gửi đúng (chạy thử ngày 2026-12-29). Ứng dụng ví vì vậy gọi cổng bằng `node:http` ([0034](0034-wallet-web-auth-and-i18n-libraries.md)).

### Điểm 20: cookie phiên và chống CSRF

**Quyết định.** Cookie phiên của ứng dụng ví có `HttpOnly`, `Secure`, `SameSite=Lax`. Mọi Server Action và Route Handler đổi trạng thái, trừ hai bước đăng nhập, chỉ nhận yêu cầu có `Origin` bằng đúng gốc của tenant (scheme, `host`, cổng); khác thì trả 403 và không gọi cổng. `src/proxy.ts` so `Origin` cho mọi yêu cầu không phải `GET` hay `HEAD`, và Server Action so lại. Hai bước đăng nhập là `GET` nên không được so; `state` canh bước mở phiên.

Task 16a đã thử cả hai giá trị trên Chromium 159 và giữ `Lax`. `Strict` giữ được phiên trong lần đăng nhập thường, vì ứng dụng và Keycloak cùng site. Nó mất cookie khi người dùng tới từ một site khác: bấm một liên kết dẫn vào ứng dụng, hoặc bắt đầu đăng nhập từ đó trong lúc Keycloak còn phiên. Bảng kết quả ở [0034](0034-wallet-web-auth-and-i18n-libraries.md).

Giữ `Lax` là lựa chọn của phiên điều phối, theo [0027](0027-build-all-stages-before-owner-review.md):

- *Lý do:* hai trường hợp trên, và yêu cầu đổi trạng thái từ site khác, trừ hai bước đăng nhập, đã bị phép so `Origin` từ chối.
- *Cái giá:* cookie đi kèm khi một site khác đưa trình duyệt tới ứng dụng bằng `GET`. Vì vậy **không `GET` nào được đổi trạng thái, trừ hai bước đăng nhập**: `GET /auth/login` ghi cookie của lần đăng nhập, `GET /auth/callback` mở phiên mới và kết thúc phiên cũ. `state` canh bước mở phiên: chỉ nhận câu trả lời cho lần đăng nhập mà chính trình duyệt đó đã bắt đầu.

Gốc của tenant ghép từ ba phần: `host` lấy từ file tenant, scheme từ `WALLET_WEB_PUBLIC_SCHEME`, cổng từ `WALLET_WEB_PUBLIC_PORT` (trống nghĩa là cổng mặc định của scheme). Hai biến là cấu hình của ứng dụng ví:

| Môi trường | Nơi đặt | Scheme | Cổng |
| --- | --- | --- | --- |
| Lát Compose | mục `wallet-web` của `deploy/compose/services.yaml` | `http` | `WALLET_WEB_PORT` của `deploy/versions.env` |
| k3d | `global.publicScheme`, `global.publicPort` trong `values-local.yaml` | `http` | cổng k3d mở ra máy |
| AWS | `global.publicScheme`, `global.publicPort` trong `values-aws.yaml` | `https` | trống |

Lát Compose không có lớp biên: mỗi thành phần mở cổng riêng trên loopback.

**Phương án khác.** Chỉ dựa vào `SameSite`; token chống CSRF gửi kèm biểu mẫu (anti-forgery); header riêng kết hợp CORS.

**Lý do.** RFC 10017 nói `SameSite` không đủ khi các ứng dụng nằm chung một site [S5], và các tenant ở đây là tên miền con của cùng một tên miền. So `Origin` phân biệt được hai tenant và không cần giữ thêm trạng thái; OWASP nêu nó ở nhóm phòng thủ theo chiều sâu, không phải biện pháp chính [S6].

**So với tài liệu chuẩn, hai chỗ khác và một chỗ theo:**

- *Giá trị `SameSite`.* RFC 10017 mục 6.1.3.2 khuyên `Strict`; điểm này dùng `Lax`, vì hai trường hợp nêu trên [S5].
- *Cách chống CSRF.* Kiểm `Origin` cùng `Lax` là toàn bộ lớp chống CSRF ở đây. Mục 6.1.3.3 của RFC không liệt kê việc so `Origin` trong các cách nó mô tả (`SameSite`, CORS, anti-forgery) [S5]. OWASP xếp cả hai vào phòng thủ theo chiều sâu; biện pháp chính mà OWASP nêu là cơ chế có sẵn của framework, token chống CSRF hoặc Fetch Metadata [S6].
- *Tên cookie.* Mục 6.1.3.2 của RFC khuyên đặt tên cookie bắt đầu bằng một tiền tố như `__Host-Http-`, để cookie không dùng chung với tên miền con và tránh bị gán phiên (session fixation) [S5]. Điều này đáng kể ở đây vì các tenant là tên miền con ngang hàng. Cookie của ứng dụng ví dùng đúng tiền tố đó.

**Nguồn.** [0019](0019-ui-login-through-nextjs-server.md) để lại việc chống CSRF cho phía server của Next.js; thiết kế mục 6.4 về tên miền con của tenant. Cookie `Secure` ở `http://alpha.localhost`: Chromium 159 lưu và gửi lại (chạy thử ngày 2026-12-29). Firefox và Safari **chưa thử**.

### Điểm 21: cấu hình tenant và dữ liệu mẫu, mỗi thứ một nguồn

**Quyết định.**

- *Cấu hình tenant* là một file YAML có một hình dạng (lược đồ `deploy/tenants/tenants.schema.json`), mỗi môi trường một file: `deploy/tenants/tenants.local.yaml` cho lát Compose, còn Helm dựng file cùng hình dạng từ `global.tenants[]` cho k3d và AWS. Mọi tiến trình đọc file ở đường dẫn trong biến `WALLETPLATFORM_TENANTS_FILE`.
- *Người dùng mẫu của lát* (kể cả `id`, là `sub` của token) chỉ ghi ở `deploy/tenants/sample-data.yaml`, và chỉ có tenant `alpha`.
- *Dữ liệu hai tenant* `alpha` và `beta` cho test nằm ở `test-fixtures/two-tenants/`.
- *File realm* không chứa người dùng; `scripts/seed-identity.sh` tạo người dùng trong Keycloak từ `sample-data.yaml`.
- *Số dư mở đầu* được nạp bằng một migration viết bằng Java của Flyway, đọc cùng file đó, chỉ chạy khi bật bằng cấu hình. Nếu Task 6a tra thấy Flyway không chạy được migration như vậy thì dừng và báo phiên điều phối.

**Phương án khác.** Ghi người dùng ngay trong file realm và số dư trong một file SQL; mỗi service một file cấu hình tenant riêng; một bộ nạp chạy lúc khởi động ứng dụng thay cho migration.

**Lý do.** `sub` của token phải bằng chủ của ví trong sổ cái; ghi ở hai file thì chúng lệch nhau mà không ai báo. Bộ nạp lúc khởi động khác câu chữ của thiết kế mục 6.1, nên chuyển sang nó cần một trang `proposed` riêng.

**Nguồn.** Thiết kế mục 6.1 "tenant và người dùng được nạp sẵn bằng dữ liệu mẫu qua migration, không viết cứng trong code". Khả năng của Flyway **chưa xác nhận** (Task 6a).

### Điểm 22: danh mục mã lỗi

**Quyết định.** Mọi mã lỗi của sổ cái, cổng, thông báo và giao diện nằm trong một file `contracts/errors/error-codes.yaml` (mã, mã trạng thái HTTP, câu chữ tiếng Việt và tiếng Anh); không service nào chép câu chữ của lỗi.

| Mã trạng thái | Mã lỗi |
| --- | --- |
| 400 | `INVALID_AMOUNT`, `INVALID_CURRENCY`, `UNSUPPORTED_CURRENCY`, `INVALID_WALLET_NUMBER`, `INVALID_NOTE`, `MALFORMED_BODY`, `INVALID_LIMIT`, `IDEMPOTENCY_KEY_REQUIRED`, `IDEMPOTENCY_KEY_INVALID` |
| 401 | `UNAUTHENTICATED` |
| 403 | `TENANT_MISMATCH`, `ORIGIN_NOT_ALLOWED` |
| 404 | `NOT_FOUND`, `WALLET_NOT_FOUND`, `UNKNOWN_TENANT_HOST` |
| 405 | `METHOD_NOT_ALLOWED` |
| 413 | `PAYLOAD_TOO_LARGE` |
| 415 | `UNSUPPORTED_MEDIA_TYPE` |
| 422 | `INSUFFICIENT_FUNDS`, `SAME_WALLET`, `IDEMPOTENCY_KEY_REUSED`, `BALANCE_LIMIT_EXCEEDED` |
| 500 | `INTERNAL_ERROR` |
| 503 | `UPSTREAM_UNAVAILABLE`, `DEPENDENCY_TIMEOUT` |
| 504 | `UPSTREAM_TIMEOUT` |

Mã nào sinh ra ở đâu thì xem điểm 1, 7, 8, 9 và task tương ứng. Thêm mã mới thì sửa cả điểm này lẫn dòng "Danh mục mã lỗi" trong mục "Hợp đồng dùng chung giữa các task" của kế hoạch.

**Thêm ngày 2026-12-27, ở Task 8: `NOT_FOUND` và `METHOD_NOT_ALLOWED`.** Phiên điều phối quyết, chủ dự án soát sau. Bản đầu của danh mục không có mã cho đường dẫn hay phương thức không tồn tại, trong khi kế hoạch đòi mọi lỗi của API có `code` và hai ngôn ngữ. `NOT_FOUND` chỉ dùng cho đường dẫn không phải là một thao tác; không tìm thấy ví vẫn là `WALLET_NOT_FOUND`.

**Phương án khác.** Mỗi service giữ danh mục và câu chữ của mình; API chỉ trả mã, giao diện tự giữ câu chữ.

**Lý do.** Bốn thành phần viết bằng hai ngôn ngữ cùng trả các mã này; nhiều bản sao thì câu chữ và mã trạng thái lệch nhau. API cũng phải trả câu chữ hai ngôn ngữ, nên không thể để riêng giao diện giữ chúng.

**Nguồn.** Thiết kế mục 6.6 "Giao diện và thông báo lỗi của API hỗ trợ đa ngôn ngữ"; PRD, IT-06.

### Consequences

- Good, because các task sau trích được một số điểm thay vì chọn lại.
- Good, because chỗ khác thiết kế và chỗ khác tài liệu chuẩn được nêu tên ở một nơi.
- Bad, because việc xây đi trước quyết định của chủ dự án: bác điểm 1, 7 hoặc 22 về sau thì phải sửa cả hợp đồng, sổ cái lẫn giao diện.
- Bad, because hai chỗ của điểm 12 để hệ thống kém hơn thiết kế mục 6.6 cho tới chặng 3.
- Neutral, because điểm 17, 19, 20 và 21 dựa vào điều chưa xác nhận về công cụ; task ghi tại điểm đó phải tra trước khi làm.

### Confirmation

Lúc viết trang này chưa có mã hay test nào. Kế hoạch chặng 1 đặt test cho các điểm ở task dùng chúng; danh sách điểm và task ở [bản ghi đơn vị 01](../../../changes/stage-1/units/01-stage-gate.md). Điểm được kiểm lần đầu:

- Điểm 1, 2, 11: Task 6a và Task 7.
- Điểm 7, 8, 9, 22: Task 8.
- Điểm 12: từ Task 8 trở đi, một test "phụ thuộc chậm" ở mỗi chặng gọi.
- Điểm 20: Task 16a và 17.

Điểm 15 và 16 không có kiểm tra tự động.

## Pros and Cons of the Options

### (a) Chốt cả 22 điểm trong một trang trước khi viết mã

- Good, because mọi task bắt đầu từ cùng các giá trị.
- Good, because chủ dự án soát được cả bộ trong một lần đọc.
- Bad, because trang dài, và một số điểm được chọn trước khi có kinh nghiệm chạy thật.

### (b) Để mỗi task tự chọn khi làm tới

- Good, because lựa chọn được đưa ra lúc biết nhiều nhất về phần đang làm.
- Bad, because giá trị dùng chung bị chọn ở task đầu tiên chạm tới nó mà không ai xét các task sau.

### (c) Mỗi điểm một trang quyết định riêng

- Good, because chủ dự án nhận hay bác từng trang bằng trạng thái của chính nó.
- Bad, because 22 trang ngắn làm mục lục quyết định khó đọc, và các điểm trỏ chéo nhau nhiều.

## More Information

Nguồn ngoài, đọc ngày 2026-12-26:

- [S1] MDN, `Number.MAX_SAFE_INTEGER`: <https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Number/MAX_SAFE_INTEGER>. Giá trị 9007199254740991 (2^53 − 1).
- [S2] RFC 8259 mục 6: <https://www.rfc-editor.org/rfc/rfc8259#section-6>. Số nguyên trong khoảng [-(2^53)+1, (2^53)-1] được mọi bên đọc JSON kiểu số thực 64 bit hiểu giống nhau.
- [S3] Bản nháp IETF `draft-ietf-httpapi-idempotency-key-header-09` (tháng 11 năm 2026): <https://datatracker.ietf.org/doc/html/draft-ietf-httpapi-idempotency-key-header>. Mục 2.1 (cú pháp), 2.3 (thời hạn của khoá), 2.6 và 2.7 (mã 400, 409, 422).
- [S4] RFC 6761 mục 6.3: <https://www.rfc-editor.org/rfc/rfc6761#section-6.3>. Tên dưới `.localhost` trả về địa chỉ loopback.
- [S5] RFC 10017 mục 6.1.3.2 và 6.1.3.3: <https://www.rfc-editor.org/rfc/rfc10017#section-6.1.3.3>.
- [S6] OWASP, Cross-Site Request Forgery Prevention Cheat Sheet, mục "Defense In Depth Techniques", phần "Using Standard Headers to Verify Origin": <https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html>.

Trong repo:

- [Thiết kế tổng](../../../changes/00-overall/design.md) mục 2.3, 6.1 đến 6.6, 7.2, 7.6, 8, 11.1, 12.2.
- [Kế hoạch chặng 1](../../../changes/stage-1/plan.md); [PRD](../../features/prd.md).
- Trang liên quan: [0018](0018-keycloak-realm-per-tenant.md), [0019](0019-ui-login-through-nextjs-server.md), [0020](0020-event-schema-protobuf-confluent-registry.md) (định dạng sự kiện và schema registry, không thuộc 22 điểm này), [0027](0027-build-all-stages-before-owner-review.md).
