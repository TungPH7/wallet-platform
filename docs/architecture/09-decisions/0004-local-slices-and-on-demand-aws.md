---
title: "0004. Nơi chạy: từng lát trên máy, AWS dựng theo đợt rồi huỷ trong 10 USD mỗi tháng"
status: accepted
date: 2026-12-26
decision-makers: chủ dự án
---

Cập nhật 2026-12-26: [0027](0027-build-all-stages-before-owner-review.md) đổi hai điều của trang này. Trần hoá đơn AWS một tháng từ 20 USD xuống 10 USD, và chủ dự án được báo trước buổi dựng đầu tiên thay cho việc phải có mặt. Phần bối cảnh dưới đây giữ con số lúc quyết; mục "Điều kiện của AWS" ghi quy tắc hiện hành.

## Context and Problem Statement

Hệ thống có 9 service, 4 ứng dụng giao diện và nhiều thành phần dùng sẵn (Keycloak, Kafka, Redis, bộ quan sát). Máy phát triển không chạy được cả hệ thống cùng lúc: mỗi lát làm việc nằm trong khoảng 8 GB RAM cho container, và đó là mức hướng dẫn, không phải giới hạn cứng (thiết kế mục 3). Ngân sách AWS là 20 USD mỗi tháng, không giả định có free tier hay credit. Cần quyết hệ thống chạy ở đâu hằng ngày và khi nào thì thấy được cả hệ thống.

Phần lớn quyết định này chủ dự án đã chốt; một số chi tiết là lựa chọn của người viết được duyệt cùng tài liệu:

- Đã chốt: cách A ở thiết kế mục 4.3; dùng một tên miền con của một tên miền có sẵn; agent chạy lệnh dựng và huỷ bằng tài khoản IAM quyền hẹp do chủ dự án tạo (mục 7.2).
- Lựa chọn của người viết: 20 USD là toàn bộ hoá đơn tháng, phần chưa tiêu không cộng dồn; không có bản demo chạy thường trực; Lambda làm hàm chặn ngân sách; vùng Route 53 tồn tại thường trực và tenant nằm ngay dưới tên miền con của dự án (mục 7.2, mục 13 điểm 9, 14, 23).

## Decision Drivers

- Thấy được cả hệ thống chạy, và kiểm chứng được phần AWS.
- Hoá đơn AWS không bất ngờ (thiết kế mục 2.3 điểm 8).
- Làm việc hằng ngày vừa RAM của máy.
- Không có bí mật hay thông tin đăng nhập trong repo.

## Considered Options

- A. Máy chạy từng lát, AWS dựng theo đợt rồi huỷ
- B. AWS chạy thường trực
- C. Chỉ chạy trên máy

## Decision Outcome

Chosen option: "A. Máy chạy từng lát, AWS dựng theo đợt rồi huỷ", because hằng ngày chỉ bật nhóm service đang làm, còn tới mốc thì Terraform dựng cả hệ thống trên AWS rồi huỷ, nên vừa thấy được cả hệ thống vừa nằm trong ngân sách.

Loại "B. AWS chạy thường trực", vì nó vượt xa ngân sách, dù giống vận hành thật nhất.

Loại "C. Chỉ chạy trên máy", vì khi đó không bao giờ thấy cả hệ thống chạy và phần AWS chưa được kiểm chứng.

Môi trường (thiết kế mục 7.1):

| Môi trường | Chạy gì | Khi nào |
| --- | --- | --- |
| Lát trên máy (Docker Compose) | Nhóm service đang làm và phụ thuộc trực tiếp | Hằng ngày |
| K8s trên máy | Một lát, triển khai bằng Helm | Khi kiểm chứng việc đóng gói và triển khai |
| AWS dựng theo đợt | Cả hệ thống | Tại các mốc: đo tải, diễn tập sự cố, quay bằng chứng |

Điều kiện của AWS (thiết kế mục 7.2):

- 10 USD (từ ngày 2026-12-26, trước đó 20 USD; [0027](0027-build-all-stages-before-owner-review.md)) là toàn bộ hoá đơn AWS của một tháng, gồm cả khoản tồn tại thường trực (ECR, vùng Route 53, S3, địa chỉ IP công khai). Cảnh báo ở 50% và 80%; hàm chặn ngân sách bằng Lambda chạy ở 100% và tự huỷ tài nguyên.
- Trước lần dựng đầu tiên phải có: cảnh báo ngân sách, lệnh huỷ sạch đã thử, và bảng tính chi phí mỗi giờ theo bảng giá hiện hành. Mỗi buổi dựng ghi lại thời gian và chi phí thực tế.
- Không có bản demo chạy thường trực; bằng chứng là bản ghi demo và trang tài liệu.
- Kafka, PostgreSQL, Redis chạy trong cụm, không dùng dịch vụ managed đắt tiền. Oracle chỉ chạy trên máy.
- Dịch vụ AWS dùng thật: S3 và CloudFront, ECR, Route 53, SES, CloudWatch, Systems Manager, Lambda.
- Tên miền: một tên miền con của một tên miền có sẵn, uỷ quyền cho một vùng Route 53 bằng bản ghi NS; tên miền gốc và các bản ghi khác của nó không bị đụng tới. Chứng chỉ TLS wildcard chỉ phủ một cấp tên miền con, nên tenant nằm ngay dưới tên miền con của dự án. Tên miền là giá trị cấu hình, không viết cứng trong code hay Terraform.
- Agent chạy lệnh dựng và huỷ bằng tài khoản IAM quyền hẹp do chủ dự án tạo; phiên điều phối báo chủ dự án trước buổi dựng đầu tiên và báo thời gian cùng chi phí thực tế sau mỗi buổi (từ ngày 2026-12-26, [0027](0027-build-all-stages-before-owner-review.md)); thông tin đăng nhập nằm trên máy phát triển, không vào repo.

K8s trên AWS đi hai bước (bản phân phối gọn nhẹ trên EC2, rồi EKS từ chặng 4): xem [0007](0007-kubernetes-on-ec2-then-eks.md).

### Consequences

- Good, because chi phí AWS có trần, có cảnh báo và có hàm tự chặn.
- Good, because mỗi lát làm việc hằng ngày vừa máy.
- Bad, because không có môi trường chạy thường trực; muốn xem cả hệ thống phải dựng lại.
- Bad, because mỗi mốc phải dựng lại cả hệ thống bằng Terraform và huỷ sạch; lệnh huỷ sạch phải được thử trước lần dựng đầu (thiết kế mục 2.3 điểm 8).
- Neutral, because mọi con số chi phí nêu trong buổi trao đổi là ước tính thô chưa kiểm; bảng chi phí thật được tính trước lần dựng đầu.

### Confirmation

Chưa có kiểm tra nào trong repo cho quyết định này; chặng 0 chưa dựng gì trên AWS. Kiểm lần đầu ở chặng 1 (thiết kế mục 12.2): cảnh báo ngân sách có trước khi dựng; Terraform dựng mạng, K8s trên EC2 và triển khai; kiểm tra khói; huỷ; ghi lại thời gian và chi phí. Tiêu chí xong của chặng 1 gồm "chi phí buổi dựng AWS nằm trong ngân sách". Lát hằng ngày bật bằng một lệnh, cũng có từ chặng 1.

## Pros and Cons of the Options

### A. Máy chạy từng lát, AWS dựng theo đợt rồi huỷ

- Good, because thấy được cả hệ thống ở các mốc, trong ngân sách.
- Bad, because không có môi trường chạy thường trực.

### B. AWS chạy thường trực

- Good, because giống vận hành thật nhất.
- Bad, because vượt xa ngân sách.

### C. Chỉ chạy trên máy

- Good, because không tốn tiền.
- Bad, because không bao giờ thấy cả hệ thống chạy; phần AWS chưa kiểm chứng.

## More Information

- Thiết kế tổng mục 4.3, 7.2, cùng mục 3, 7.1, 13: [design.md](../../../changes/00-overall/design.md).
- Nguồn ở thiết kế mục 16 cho phí EKS nằm ở [0007](0007-kubernetes-on-ec2-then-eks.md).
- Việc để lại cho người xây (thiết kế mục 14): bảng giá AWS hiện hành cho mọi tài nguyên trước khi dựng; Terraform hay OpenTofu; SES ở chế độ sandbox có đủ cho dự án không; nơi quản lý tên miền gốc có cho đặt bản ghi NS cho tên miền con không.
