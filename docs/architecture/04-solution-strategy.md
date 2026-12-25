---
title: "4. Chiến lược giải pháp"
---

Mục 4 của tài liệu kiến trúc theo arc42: các quyết định nền định hình mọi phần còn lại. Mỗi dòng một quyết định, liên kết tới trang quyết định của nó; lý do, phương án đã loại và trạng thái nằm ở trang đó, không chép lại ở đây. Nguồn của các quyết định là [thiết kế tổng](../../changes/00-overall/design.md) mục 4, 6, 7, 9 và 11; mục lục mọi trang quyết định ở [09-decisions](09-decisions/README.md).

Trạng thái của từng quyết định nằm ở cột trạng thái của mục lục đó, sinh từ phần khai báo đầu mỗi trang. Trang ở trạng thái `proposed` là đề xuất chờ chủ dự án chấp nhận hoặc bác, chưa phải quyết định đã chốt, dù nó có một dòng trong các bảng dưới đây. Việc xây đi theo trang `proposed` mà không chờ; trang bị bác về sau thì phần việc liên quan được làm lại ([0027](09-decisions/0027-build-all-stages-before-owner-review.md)).

## Sản phẩm và cách chia hệ thống

| Quyết định | Trang |
| --- | --- |
| Miền nghiệp vụ là ví điện tử trắng nhãn; tenant là công ty fintech vận hành thương hiệu ví riêng | [0002](09-decisions/0002-domain-white-label-wallet.md) |
| Lõi Java đạt mức production; mỗi ngôn ngữ khác là một service vệ tinh mỏng có lý do thật | [0003](09-decisions/0003-deep-java-core-thin-satellites.md) |
| Cổng API hai lớp: Spring Cloud Gateway làm cổng ứng dụng, Gateway API ở biên cụm K8s | [0006](09-decisions/0006-two-layer-api-gateway.md) |
| Tenant xác định theo tên miền con và đối chiếu với token; danh tính người dùng độc lập giữa các tenant | [0016](09-decisions/0016-tenant-by-subdomain-independent-identities.md) |
| Java, Spring Boot và Maven cho các service Java | [0017](09-decisions/0017-java-25-spring-boot-4-maven.md) |
| Keycloak: mỗi tenant một realm; cổng API nhận diện tenant theo issuer của token | [0018](09-decisions/0018-keycloak-realm-per-tenant.md) |
| Giao diện đăng nhập qua phía server của ứng dụng Next.js, token không tới trình duyệt | [0019](09-decisions/0019-ui-login-through-nextjs-server.md) |
| Sự kiện Kafka dùng lược đồ Protobuf, Confluent Schema Registry, chế độ `BACKWARD_TRANSITIVE` | [0020](09-decisions/0020-event-schema-protobuf-confluent-registry.md) |

## Nơi chạy và thứ tự xây

| Quyết định | Trang |
| --- | --- |
| Hằng ngày chạy từng lát trên máy; AWS dựng cả hệ thống theo đợt rồi huỷ, trong ngân sách mỗi tháng | [0004](09-decisions/0004-local-slices-and-on-demand-aws.md) |
| K8s trên AWS hai bước: bản phân phối gọn nhẹ trên EC2, rồi EKS từ chặng 4 | [0007](09-decisions/0007-kubernetes-on-ec2-then-eks.md) |
| Bản phân phối K8s gọn nhẹ: k3s trên EC2, k3d trên máy | [0021](09-decisions/0021-lightweight-kubernetes-k3s-and-k3d.md) |
| Lớp biên Gateway API: Traefik có sẵn trong k3s | [0022](09-decisions/0022-gateway-api-traefik-bundled-with-k3s.md) |
| Bảng giá theo giờ cho buổi dựng AWS ở Singapore; máy t3a.xlarge | [0024](09-decisions/0024-aws-hourly-prices-singapore.md) |
| Xây một luồng tiền xuyên suốt trước, rồi mỗi chặng thêm một năng lực | [0005](09-decisions/0005-one-money-flow-first.md) |
| Khi trễ không cắt phạm vi; các mốc lùi theo | [0015](09-decisions/0015-no-scope-cuts-when-late.md) |

## Công cụ và quy trình

| Quyết định | Trang |
| --- | --- |
| GitHub Actions là CI chính; Jenkins là pipeline đầy đủ thứ hai từ chặng 4 | [0008](09-decisions/0008-github-actions-with-jenkins-second-pipeline.md) |
| Nx là công cụ monorepo, nối Maven bằng `@nx/maven` | [0009](09-decisions/0009-monorepo-tooling-nx.md) |
| Đo tải bằng k6; contract test bằng Pact, buf, schema registry và oasdiff | [0010](09-decisions/0010-load-and-contract-testing-tools.md) |
| Khoá phiên bản công cụ dòng lệnh bằng mise và `mise.lock` | [0013](09-decisions/0013-pin-toolchain-with-mise.md) |
| Hạ tầng dạng code bằng Terraform | [0023](09-decisions/0023-terraform-for-infrastructure-as-code.md) |
| `docs/` mô tả hệ thống như nó đang là; trạng thái ghi ở một nơi; mục lục sinh tự động | [0011](09-decisions/0011-documentation-structure.md) |
| Trang web tài liệu dựng từ `docs/` bằng Docusaurus | [0014](09-decisions/0014-docs-site-tool.md) |
| Mỗi quyết định đáng kể một trang theo mẫu MADR | [0001](09-decisions/0001-record-decisions-with-madr.md) |
| Kiểm tra an toàn công khai chặn đường dẫn thư mục người dùng, không phân biệt hoa thường, không có danh sách cho qua; cho qua thư mục home của tài khoản dịch vụ hay không còn mở | [0026](09-decisions/0026-public-safety-check.md) |
