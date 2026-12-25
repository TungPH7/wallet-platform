---
title: "2. Ràng buộc kiến trúc"
---

Mục 2 của tài liệu kiến trúc theo arc42: những điều kiến trúc phải tuân theo mà không tự chọn được. Trang này viết lại [thiết kế tổng](../../changes/00-overall/design.md) mục 3 và 3.1; số mục trong ngoặc là mục của thiết kế tổng.

## Ràng buộc

Bảng ràng buộc của thiết kế mục 3:

| Ràng buộc | Giá trị |
| --- | --- |
| Thời gian | Kế hoạch 22 tuần; quỹ giờ mỗi tuần của chủ dự án có hạn và được giữ ngoài repo. Đây là ước lượng, không phải hạn cứng (11.3) |
| Người làm | Agent viết toàn bộ code; chủ dự án review theo từng chặng sau khi mọi chặng được xây xong ([0027](09-decisions/0027-build-all-stages-before-owner-review.md)) |
| Máy phát triển | Một máy Windows 10. Không chạy cả hệ thống cùng lúc trên máy: mỗi lát làm việc nằm trong khoảng 8 GB RAM cho container |
| Môi trường làm việc | Windows gốc, dùng Git Bash. Container là Linux chạy qua Docker Desktop. CI chạy Linux |
| Ngân sách AWS | 10 USD mỗi tháng, tới khi chủ dự án nâng (7.2). Không giả định có free tier hay credit |
| Repo | Công khai trên GitHub. Mọi thứ trong repo ai cũng đọc được, kể cả ghi chú học |
| Tên miền | Dự án dùng một tên miền con của một tên miền có sẵn (7.2) |
| Pháp lý | Dự án không thuộc tổ chức nào có giấy phép trung gian thanh toán |
| Ngôn ngữ | Tài liệu và trao đổi bằng tiếng Việt; code và comment bằng tiếng Anh |

Hệ quả cho kiến trúc (3):

- Không bao giờ chạy cả hệ thống cùng lúc trên máy. Mỗi lát (nhóm service chạy cùng nhau khi làm việc) phải nằm trong khoảng 8 GB RAM cho container. Con số 8 GB là mức hướng dẫn, không phải giới hạn cứng: nếu luồng của chặng 1 cùng bộ quan sát không vừa trên K8s trên máy, bộ quan sát được chạy bằng Docker Compose bên ngoài cụm hoặc ở chế độ một tiến trình của từng công cụ. Cách chia lát và dựng AWS theo đợt ở [0004](09-decisions/0004-local-slices-and-on-demand-aws.md).
- Mọi script của dự án chạy được cả trong Git Bash trên Windows lẫn trên Linux của CI.
- Repo công khai nên không có bí mật trong repo (6.6).

## Bối cảnh pháp lý

Thiết kế mục 3.1. Đây là bức tranh định hướng thiết kế, không phải tư vấn pháp lý.

- Vận hành ví điện tử, cổng thanh toán, thu hộ chi hộ cần giấy phép của Ngân hàng Nhà nước theo Nghị định 52/2024/NĐ-CP. Chỉ tổ chức mới được cấp.
- Thông tư 64/2024/TT-NHNN chỉ cho ngân hàng mở API cho bên thứ ba là ngân hàng hoặc tổ chức trung gian thanh toán. Chuẩn kỹ thuật của thông tư (REST, JSON, OAuth 2.0, TLS 1.2 trở lên, chữ ký JWS) là công khai và làm theo được.
- Cho vay ngang hàng và chấm điểm tín dụng thật nằm trong cơ chế thử nghiệm của Nghị định 94/2025/NĐ-CP, dành cho công ty.
- Luật Bảo vệ dữ liệu cá nhân số 91/2025/QH15 có hiệu lực từ 2026-01-01.
- Chưa xác minh: có thể đã có sửa đổi trong năm 2026 cho Nghị định 52 và Nghị định 94. Kết luận dưới đây không phụ thuộc vào con số cụ thể trong các văn bản đó.

Kết luận của thiết kế: pháp luật ràng buộc việc vận hành dịch vụ với tiền thật và khách hàng thật, không ràng buộc việc viết phần mềm nền tảng. Dự án giữ đúng các điều ở thiết kế mục 2.3 thì không vướng; bốn điều cấm của sản phẩm (không tiền thật, không dữ liệu cá nhân thật, không mạo danh, không tự nhận là dịch vụ được cấp phép) được nhắc lại ở [mục 1](01-introduction-and-goals.md#tổng-quan-yêu-cầu).

Hệ quả cho kiến trúc: mọi đối tác bên ngoài là bộ giả lập hoặc sandbox (xem [mục 3](03-context-and-scope.md)), và mỗi đối tác đứng sau một lớp chuyển đổi riêng, để bộ giả lập, sandbox và kết nối thật thay được cho nhau bằng cấu hình (5.3).
