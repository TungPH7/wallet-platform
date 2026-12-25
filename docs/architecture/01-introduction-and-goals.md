---
title: "1. Giới thiệu và mục tiêu"
---

Mục 1 của tài liệu kiến trúc theo arc42: hệ thống làm gì, ba mục tiêu chất lượng hàng đầu, và ai quan tâm tới kiến trúc. Trang này viết lại [thiết kế tổng](../../changes/00-overall/design.md) mục 1 và 2, không thêm phạm vi; số mục trong ngoặc là mục của thiết kế tổng. Yêu cầu sản phẩm chi tiết ở [PRD](../features/prd.md), thuật ngữ ở [bảng thuật ngữ](12-glossary.md).

## Tổng quan yêu cầu

`wallet-platform` là nền tảng ví điện tử trắng nhãn đa tenant: mỗi tenant là một công ty fintech vận hành thương hiệu ví riêng trên cùng một hệ thống ví, sổ cái và điều phối thanh toán (4.2, 5). Đây là môi trường thử nghiệm: không có tiền thật, không có dữ liệu cá nhân thật (2.3).

Dự án nhằm ba việc (1):

1. Làm chỗ học có hệ thống về backend, hệ phân tán, hạ tầng và vận hành, sâu nhất ở Java và hệ phân tán trong miền fintech.
2. Có một dự án mẫu để tham khảo cho các dự án sau.
3. Minh hoạ việc dùng AI coding agent một cách có kỷ luật trong toàn bộ vòng đời phát triển.

Toàn bộ code do agent viết; chủ dự án review và kiểm chứng. Thước đo của mục tiêu học là lượng công việc đã được review và giải thích được, không phải lượng code được sinh ra (1). Việc xây không chờ review của chủ dự án ([0027](09-decisions/0027-build-all-stages-before-owner-review.md)).

Mục tiêu (2.1):

- Một nền tảng ví điện tử trắng nhãn chạy được, gồm 9 service và 4 ứng dụng giao diện; xem [sơ đồ container](c4-views.md#containers).
- Lõi Java (cổng API, ví và sổ cái, điều phối thanh toán) đạt mức production: đúng khi có lỗi giữa chừng, có test các tầng, có số đo tải, có quan sát đầy đủ.
- Mỗi mục của danh sách công nghệ gốc có một chỗ trong hệ thống hoặc trong tài liệu, kèm trạng thái; trạng thái gom ở [STATUS.md](../STATUS.md).
- Tài liệu đủ để sau này quay lại biết bắt đầu từ đâu, cần ôn chỗ nào, và hiểu toàn hệ thống.
- Thiết kế sẵn đường để sau này cho tiền thật chạy qua mà không phải viết lại phần lõi.

Ngoài phạm vi (2.2): ứng dụng mobile; kết nối thật tới Napas, Citad, CIC, ngân hàng hoặc cơ sở dữ liệu dân cư; chạy nhiều vùng; chứng minh tải ở quy mô hàng triệu người dùng; làm sâu cả năm ngôn ngữ backend và bốn framework giao diện; dựng thường trực mọi công cụ trùng vai.

Điều không được làm (2.3). Bốn điều đầu là điều cấm của sản phẩm:

1. Tiền thật. Số dư ví chỉ là số liệu thử. Không nạp, rút với tài khoản ngân hàng thật.
2. Dữ liệu cá nhân thật. eKYC chỉ chạy trên dữ liệu giả. Bản demo công khai dùng tài khoản tạo sẵn, không mở đăng ký.
3. Mạo danh. Bộ giả lập không dùng tên, logo hay giao diện của ngân hàng và Napas thật trên bản công khai.
4. Tự nhận là dịch vụ được cấp phép. Mọi giao diện công khai ghi rõ đây là môi trường thử nghiệm.
5. Đi tắt kiểu demo: tài khoản viết cứng, bỏ qua xác thực, tenant viết cứng trong code.
6. Code mà chủ dự án không giải thích được.
7. Tài liệu lệch với code, hoặc trạng thái ghi tay ở nhiều nơi.
8. Hoá đơn AWS bất ngờ.
9. Cắt phạm vi để kịp hạn.
10. Chép quyết định từ các repo tham khảo mà không kiểm chứng độc lập.

## Mục tiêu chất lượng

Ba mục tiêu chất lượng hàng đầu. Thiết kế không xếp hạng giữa ba mục này; số thứ tự chỉ để gọi tên. Mỗi mục ghi mục thiết kế làm nguồn.

| # | Mục tiêu | Nghĩa là | Nguồn |
| --- | --- | --- | --- |
| 1 | Đúng đắn của tiền | Tiền không được mất hay nhân đôi, kể cả khi có lỗi giữa chừng. Trong mỗi giao dịch tổng nợ bằng tổng có; số dư không âm trừ khi tài khoản được phép; cùng một yêu cầu gửi lại nhiều lần chỉ ghi một lần; mọi lệnh ghi tiền nhận một khoá chống trùng do bên gọi cấp | 2.1, 4.2, 6.3, 6.6 |
| 2 | Cô lập tenant | Dữ liệu của tenant này không lộ sang tenant khác. Tenant xác định từ tên miền của yêu cầu và phải khớp với token; mọi khoá duy nhất trong sổ cái gồm mã tenant; không có tenant viết cứng trong code | 2.3, 5.3, 6.3, 6.4 |
| 3 | Quan sát được | Một yêu cầu mang cùng một mã trace qua mọi service, kể cả qua Kafka; có log, metric và trace đầy đủ cho lõi Java | 2.1, 6.6, 7.4 |

## Các bên liên quan

| Bên | Quan tâm gì tới kiến trúc | Nguồn |
| --- | --- | --- |
| Chủ dự án | Review và kiểm chứng mọi đơn vị việc, theo từng chặng sau khi mọi chặng đã xây; phải tự giải thích được từng phần của hệ thống | 1, 2.3, 10.1 |
| Agent viết code | Viết toàn bộ code và tài liệu theo thiết kế, kèm bằng chứng cho mỗi đơn vị review | 1, 10.2 |
| Người đọc dự án mẫu | Đọc repo công khai để tham khảo cho dự án sau: cần tài liệu kiến trúc đọc được từ bên ngoài | 1, 3, 11.2 |
| Người dùng của sản phẩm: người vận hành nền tảng, nhân viên của tenant, người dùng ví, merchant, bên thứ ba | Năng lực nghiệp vụ và giao diện của vai mình; xem [bối cảnh và phạm vi](03-context-and-scope.md) | 5.1, 5.2 |
| Đối tác bên ngoài: ngân hàng, mạng chuyển mạch, nhà cung cấp eKYC | Ở dự án này là bộ giả lập; mỗi đối tác đứng sau một lớp chuyển đổi để sau này thay được bằng kết nối thật | 5.1, 5.3 |
