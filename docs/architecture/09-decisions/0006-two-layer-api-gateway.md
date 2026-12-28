---
title: "0006. Cổng API hai lớp: Spring Cloud Gateway và Gateway API ở biên cụm"
status: accepted
date: 2026-12-11
decision-makers: chủ dự án
---

## Context and Problem Statement

Mọi yêu cầu từ bốn ứng dụng giao diện và từ bên thứ ba đi vào hệ thống qua cổng API. Ở hệ thống này, cổng làm logic nghiệp vụ: xác thực token, nhận diện tenant từ tên miền và đối chiếu với token, giới hạn tần suất theo tenant, ngắt mạch (thiết kế mục 6.1). Ngoài ra cụm K8s cần một lớp biên đưa lưu lượng từ ngoài vào cổng. Cần chọn công cụ cho cả hai lớp.

Đây là điều chủ dự án đã chốt ngày 2026-12-11 sau thảo luận (thiết kế mục 6.1 và mục 13 điểm 2). Trang này ghi quyết định; cổng được xây từ chặng 1.

## Decision Drivers

- Logic ở cổng là logic nghiệp vụ, nên phải viết được bằng ngôn ngữ của lõi và có test.
- Chạy được trên máy (lát làm việc, K8s trên máy), không chỉ trên AWS.
- Lớp biên của cụm dùng chuẩn còn được bảo trì.
- Có chỗ để so sánh với một cổng chuyên quản lý API khi API mở cần quản lý bên thứ ba và hạn ngạch.

## Considered Options

Cổng ứng dụng:

- Spring Cloud Gateway
- Kong
- Apache APISIX
- Envoy Gateway
- AWS API Gateway

Lớp biên của cụm K8s:

- Gateway API
- Ingress kiểu cũ với ingress-nginx

## Decision Outcome

Chosen option: "Spring Cloud Gateway" làm cổng ứng dụng và "Gateway API" làm lớp biên của cụm, because logic ở cổng của hệ thống này là logic nghiệp vụ (đối chiếu tenant từ tên miền với token, giới hạn tần suất theo tenant), nên viết bằng Java và có test; còn ingress-nginx đã ngừng bảo trì từ tháng 3 năm 2026.

Loại các phương án làm cổng chính:

- Kong: cộng đồng báo bản mã nguồn mở ngừng phát hành image từ 3.10; chưa thấy thông báo chính thức.
- Apache APISIX: logic riêng viết bằng Lua.
- Envoy Gateway: logic nghiệp vụ phải đẩy ra service ngoài.
- AWS API Gateway: không chạy được trên máy.

Loại "Ingress kiểu cũ với ingress-nginx", vì ingress-nginx đã ngừng bảo trì từ tháng 3 năm 2026.

Apache APISIX không bị bỏ hẳn: nó là lab ở chặng 7, khi API mở cần quản lý bên thứ ba và hạn ngạch, kèm trang so sánh với Spring Cloud Gateway.

Theo chặng:

- Chặng 1: cổng làm xác thực token và nhận diện tenant (thiết kế mục 12.2). Giới hạn tần suất và ngắt mạch ở cổng chưa làm ở chặng 1. Bản cài Gateway API cho lớp biên được chọn ở chặng 1, ghi thành trang quyết định riêng (thiết kế mục 6.1, mục 14).
- REST qua cổng API là hợp đồng công khai lâu dài của các service lõi, có phiên bản và có kiểm tra phá tương thích từ chặng 1. Cổng chuyển REST thẳng tới service và chuyển GraphQL tới BFF (BFF có từ chặng 6). Phần này là lựa chọn của người viết (thiết kế mục 6.1, mục 13 điểm 12).
- Chặng 7: lab Apache APISIX.

Cách cổng nhận diện tenant từ tên miền: [0016](0016-tenant-by-subdomain-independent-identities.md).

### Consequences

- Good, because logic nhận diện tenant và giới hạn tần suất nằm trong mã Java, có test cùng bộ công cụ với lõi.
- Good, because cổng chạy giống nhau trên máy, trên K8s trên máy và trên AWS.
- Good, because lớp biên theo chuẩn mà Kubernetes khuyên dùng thay cho Ingress.
- Bad, because cổng là thêm một service Java phải tự vận hành, đo tải và giữ chạy đúng.
- Bad, because các tính năng quản lý API có sẵn ở cổng chuyên dụng (bên thứ ba, hạn ngạch) phải tự làm hoặc so sánh ở lab APISIX.

### Confirmation

Cổng ứng dụng có từ đơn vị 12 của chặng 1; `ApiGatewayTest` kiểm token và tenant với token của Keycloak thật. Lớp biên và luồng E2E chưa có. Phần còn lại kiểm ở chặng 1: luồng E2E của chặng 1 đi qua cổng với token của Keycloak và tenant được nhận diện (thiết kế mục 12.2), và trang quyết định về bản cài Gateway API có mặt trong `docs/architecture/09-decisions/`.

## Pros and Cons of the Options

### Spring Cloud Gateway

- Good, because logic nghiệp vụ viết bằng Java, có test.
- Good, because chạy được trên máy.
- Bad, because thêm một service phải tự vận hành.

### Kong

- Good, because là cổng chuyên dụng.
- Bad, because cộng đồng báo bản mã nguồn mở ngừng phát hành image từ 3.10, chưa thấy thông báo chính thức.

### Apache APISIX

- Good, because là cổng chuyên dụng, hợp với việc quản lý bên thứ ba và hạn ngạch của API mở (lý do nó là lab ở chặng 7).
- Bad, because logic riêng viết bằng Lua.

### Envoy Gateway

- Bad, because logic nghiệp vụ phải đẩy ra service ngoài.

### AWS API Gateway

- Bad, because không chạy được trên máy.

### Gateway API

- Good, because là chuẩn thay thế cho Ingress.
- Neutral, because bản cài cụ thể chưa chọn; chọn ở chặng 1.

### Ingress kiểu cũ với ingress-nginx

- Bad, because ingress-nginx đã ngừng bảo trì từ tháng 3 năm 2026.

## More Information

Nguồn chép từ thiết kế mục 16:

- Cổng API: <https://dzone.com/articles/evaluating-apache-apisix-vs-spring-cloud-gateway> (so sánh APISIX và Spring Cloud Gateway); <https://github.com/Kong/kong/discussions/14405> và <https://discuss.konghq.com/t/is-opensource-support-for-kong-ceased/13529> (cộng đồng hỏi về việc bản mã nguồn mở của Kong ngừng phát hành image).
- Lớp biên Gateway API: <https://www.kubernetes.io/blog/2025/11/11/ingress-nginx-retirement/> ; <https://www.kubernetes.io/blog/2026/01/29/ingress-nginx-statement/>.

Đối chiếu ngày 2026-12-12: bài ngày 2025-11-11 của Kubernetes ghi "In March 2026, Ingress NGINX maintenance will be halted, and the project will be retired" và khuyên chuyển sang Gateway API. Thảo luận số 14405 trên GitHub của Kong vẫn ở trạng thái chưa có trả lời, không có phản hồi của người bảo trì, khớp với câu "chưa thấy thông báo chính thức" của thiết kế.

Thiết kế tổng mục 6.1, cùng mục 12.2, 13, 14: [design.md](../../../changes/00-overall/design.md).
