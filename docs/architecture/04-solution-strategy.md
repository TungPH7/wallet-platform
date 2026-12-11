---
title: "4. Chiến lược giải pháp"
---

Mục 4 của tài liệu kiến trúc theo arc42: các quyết định nền định hình mọi phần còn lại. Mỗi dòng một quyết định, liên kết tới trang quyết định của nó; lý do, phương án đã loại và trạng thái nằm ở trang đó, không chép lại ở đây. Nguồn của các quyết định là [thiết kế tổng](../../changes/00-overall/design.md) mục 4, 6, 7, 9 và 11; mục lục mọi trang quyết định ở [09-decisions](09-decisions/README.md).

## Sản phẩm và cách chia hệ thống

| Quyết định | Trang |
| --- | --- |
| Miền nghiệp vụ là ví điện tử trắng nhãn; tenant là công ty fintech vận hành thương hiệu ví riêng | [0002](09-decisions/0002-domain-white-label-wallet.md) |
| Lõi Java đạt mức production; mỗi ngôn ngữ khác là một service vệ tinh mỏng có lý do thật | [0003](09-decisions/0003-deep-java-core-thin-satellites.md) |
| Cổng API hai lớp: Spring Cloud Gateway làm cổng ứng dụng, Gateway API ở biên cụm K8s | [0006](09-decisions/0006-two-layer-api-gateway.md) |
| Tenant xác định theo tên miền con và đối chiếu với token; danh tính người dùng độc lập giữa các tenant | [0016](09-decisions/0016-tenant-by-subdomain-independent-identities.md) |
| Java, Spring Boot và Maven cho các service Java | [0017](09-decisions/0017-java-25-spring-boot-4-maven.md) |

## Nơi chạy và thứ tự xây

| Quyết định | Trang |
| --- | --- |
| Hằng ngày chạy từng lát trên máy; AWS dựng cả hệ thống theo đợt rồi huỷ, trong ngân sách mỗi tháng | [0004](09-decisions/0004-local-slices-and-on-demand-aws.md) |
| K8s trên AWS hai bước: bản phân phối gọn nhẹ trên EC2, rồi EKS từ chặng 4 | [0007](09-decisions/0007-kubernetes-on-ec2-then-eks.md) |
| Xây một luồng tiền xuyên suốt trước, rồi mỗi chặng thêm một năng lực | [0005](09-decisions/0005-one-money-flow-first.md) |
| Khi trễ không cắt phạm vi; các mốc lùi theo | [0015](09-decisions/0015-no-scope-cuts-when-late.md) |

## Công cụ và quy trình

| Quyết định | Trang |
| --- | --- |
| GitHub Actions là CI chính; Jenkins là pipeline đầy đủ thứ hai từ chặng 4 | [0008](09-decisions/0008-github-actions-with-jenkins-second-pipeline.md) |
| Nx là công cụ monorepo, nối Maven bằng `@nx/maven` | [0009](09-decisions/0009-monorepo-tooling-nx.md) |
| Đo tải bằng k6; contract test bằng Pact, buf, schema registry và oasdiff | [0010](09-decisions/0010-load-and-contract-testing-tools.md) |
| Khoá phiên bản công cụ dòng lệnh bằng mise và `mise.lock` | [0013](09-decisions/0013-pin-toolchain-with-mise.md) |
| `docs/` mô tả hệ thống như nó đang là; trạng thái ghi ở một nơi; mục lục sinh tự động | [0011](09-decisions/0011-documentation-structure.md) |
| Trang web tài liệu dựng từ `docs/` bằng Docusaurus | [0014](09-decisions/0014-docs-site-tool.md) |
| Mỗi quyết định đáng kể một trang theo mẫu MADR | [0001](09-decisions/0001-record-decisions-with-madr.md) |
