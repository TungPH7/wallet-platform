---
title: "0023. Công cụ hạ tầng dạng code: Terraform"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 12. Trang là đề xuất dựa trên tài liệu và giấy phép đã đọc; chưa có lần chạy thử nào.

## Context and Problem Statement

Thiết kế mục 7.5 ghi "Terraform là chính, thêm Terragrunt ở chặng 4 để tách môi trường", nhưng mục 14 để lại cho người xây "Terraform hay OpenTofu". Hai chỗ này không chốt cùng một điều: mục 7.5 chọn loại công cụ (hạ tầng dạng code kiểu Terraform, không phải CloudFormation), còn mục 14 để ngỏ bản cụ thể. Trang này chọn bản cụ thể. Mục ôn tập của dự án ghi công cụ theo tên trong danh sách kỹ năng: `source_item` "Infrastructure as Code (IaC) tools: Terraform, Terragrunt, CloudFormation,..." trong [_manifest.yaml](../../_manifest.yaml) (trang [Terraform](../../topics/aws-iac/terraform.md)).

Chặng 1 cần (thiết kế mục 12.2): cảnh báo ngân sách; dựng mạng, K8s trên EC2 và triển khai bằng công cụ này; kiểm tra khói; huỷ; ghi lại thời gian và chi phí. Chặng 4 làm Terraform hoàn chỉnh, thêm Terragrunt, chuyển sang EKS (mục 11.1). Mọi công cụ dòng lệnh khoá phiên bản bằng mise ([0013](0013-pin-toolchain-with-mise.md)); CI chạy trên GitHub Actions ([0008](0008-github-actions-with-jenkins-second-pipeline.md)).

## Decision Drivers

1. Học đúng công cụ mà danh sách kỹ năng của dự án ghi tên (mục ôn tập `terraform`).
2. Giấy phép cho phép dùng trong một dự án học công khai, không bán dịch vụ.
3. Có provider AWS hiện hành và hỗ trợ Terragrunt cho chặng 4.
4. Khoá được phiên bản bằng mise và chạy được trong GitHub Actions bằng action chính thức.
5. Đổi sang công cụ kia về sau không phải viết lại cấu hình.

## Considered Options

- Terraform
- OpenTofu

## Decision Outcome

Chosen option: "Terraform", because danh sách kỹ năng ghi tên Terraform (yếu tố 1), điều khoản dùng thêm trong giấy phép BUSL 1.1 của nó cho phép dùng trong production, trừ việc cung cấp nó cho bên thứ ba để cạnh tranh với bản trả phí của IBM, và ghi rõ sản phẩm không thu phí không tính là cạnh tranh (yếu tố 2), và cả hai đều đạt các yếu tố 3, 4 như nhau, nên điều quyết định là yếu tố 1.

Đây là đề xuất, chủ dự án chấp nhận hoặc bác. Yếu tố 5 dựa trên hướng dẫn chuyển đổi của OpenTofu, chưa thử: hướng dẫn ghi các bước sao lưu state, `tofu init`, `tofu plan` không có thay đổi, rồi `tofu apply`. Cách đọc giấy phép ở trên là đọc văn bản giấy phép, không phải ý kiến pháp lý.

Loại "OpenTofu" làm công cụ chính, dù nó theo giấy phép MPL 2.0 (mã nguồn mở) và là dự án của Linux Foundation, vì danh sách kỹ năng ghi Terraform; OpenTofu "aims to maintain compatibility with Terraform configurations", nên kiến thức chuyển được, nhưng tên công cụ trong mục ôn tập là Terraform. Nếu chủ dự án đặt nặng giấy phép mã nguồn mở hơn tên công cụ, OpenTofu là lựa chọn thay, và mọi điều ở trang này vẫn đúng với nó trừ yếu tố 1.

### Consequences

- Good, because cấu hình viết bằng HCL, dùng provider `hashicorp/aws` có trên cả registry của Terraform và của OpenTofu (bản 6.75.0 trên cả hai lúc đọc).
- Good, because `terraform` và `opentofu` đều có trong registry của mise; action `hashicorp/setup-terraform` có cho GitHub Actions.
- Good, because Terragrunt hỗ trợ cả hai (README ghi OpenTofu từ 1.6.0 và Terraform từ 0.12.0).
- Bad, because Terraform từ bản 1.6.0 không còn là mã nguồn mở theo định nghĩa OSI (BUSL 1.1); điều khoản dùng thêm do bên cấp phép định nghĩa và có thể đổi ở bản sau.
- Bad, because tính năng OpenTofu ghi trong tài liệu của mình, như mã hoá file state và plan khi lưu, không dùng được nếu Terraform không có tính năng tương đương; trang này chưa so tính năng của hai bên, chỉ so giấy phép, provider, công cụ đi kèm.
- Đổi sau này: theo hướng dẫn của OpenTofu, đổi từ Terraform là thay lệnh và tải lại provider từ registry của OpenTofu, state được cập nhật định dạng khi apply; đổi càng muộn (sau khi dùng tính năng riêng của một bên) thì càng phải kiểm kỹ. Hướng dẫn này chưa được thử trong dự án.

### Confirmation

Chưa có kiểm tra nào trong repo. Chặng 1 kiểm:

- `mise.toml` khoá `terraform` ở một phiên bản; `mise exec -- terraform version` in đúng phiên bản đó trên máy và trong CI.
- CI chạy `terraform fmt -check` và `terraform validate` trên thư mục hạ tầng ở mỗi pull request.
- Buổi dựng AWS đầu tiên: `terraform apply` dựng mạng và máy EC2, kiểm tra khói qua, `terraform destroy` xoá sạch; thời gian và chi phí ghi vào bản ghi đơn vị (thiết kế mục 12.2).

## Pros and Cons of the Options

### Terraform

- Good, because là công cụ được danh sách kỹ năng ghi tên; bản mới nhất v1.17.3.
- Good, because giấy phép BUSL 1.1 cho phép dùng trong production trừ việc cung cấp cho bên thứ ba để cạnh tranh với bản trả phí của IBM; dùng nội bộ và sản phẩm không thu phí không tính là cạnh tranh; mỗi bản chuyển sang MPL 2.0 bốn năm sau ngày phát hành.
- Bad, because không phải giấy phép mã nguồn mở OSI; bên cấp phép ghi trong `LICENSE` là International Business Machines Corporation (IBM).

### OpenTofu

- Good, because MPL 2.0; bản mới nhất v1.13.11.
- Good, because tương thích cấu hình Terraform là mục tiêu ghi trong tài liệu; có `opentofu/setup-opentofu` cho GitHub Actions.
- Bad, because không phải tên công cụ mà mục ôn tập ghi.

## More Information

Nguồn, đọc ngày 2026-12-12:

- Terraform: bản mới nhất v1.17.3, phát hành 2026-12-02 (<https://github.com/hashicorp/terraform/releases>). Giấy phép: <https://github.com/hashicorp/terraform/blob/main/LICENSE> (Business Source License 1.1; Licensor "International Business Machines Corporation (IBM)"; Licensed Work "Terraform Version 1.6.0 or later"; Additional Use Grant "You may make production use of the Licensed Work, provided Your use does not include offering the Licensed Work to third parties on a hosted or embedded basis in order to compete with IBM Corp.'s paid version(s) of the Licensed Work", "Products that are not provided on a paid basis are not competitive", "Hosting or using the Licensed Work(s) for internal purposes within an organization is not considered a competitive offering"; Change Date "Four years from the date the Licensed Work is published"; Change License MPL 2.0).
- OpenTofu: bản mới nhất v1.13.11, phát hành 2026-11-30, MPL-2.0 (<https://github.com/opentofu/opentofu/releases>). Chuyển đổi: <https://opentofu.org/docs/intro/migration/> ("OpenTofu aims to maintain compatibility with Terraform configurations. While most Terraform code will work without modification...") và các trang chuyển từ từng bản Terraform (sao lưu state; `tofu init`; `tofu plan` "No changes"; `tofu apply`).
- Provider AWS: <https://registry.terraform.io/providers/hashicorp/aws/latest> và <https://search.opentofu.org/provider/hashicorp/aws/latest>, bản 6.75.0 trên cả hai.
- Mã hoá state của OpenTofu: <https://opentofu.org/docs/language/state/encryption/> ("OpenTofu supports encrypting state and plan files at rest, both for local storage and when using a backend").
- Action: `hashicorp/setup-terraform` v4.0.1 (<https://github.com/hashicorp/setup-terraform/releases>); `opentofu/setup-opentofu` v2.0.2 (<https://github.com/opentofu/setup-opentofu/releases>).
- Terragrunt: bản mới nhất v1.2.4; README của <https://github.com/gruntwork-io/terragrunt> có nhãn hỗ trợ OpenTofu từ 1.6.0 và Terraform từ 0.12.0.
- Registry của mise: lệnh `mise registry` (mise 2026.12.4) có `terraform` và `opentofu`.
- Quyết định liên quan: [0004](0004-local-slices-and-on-demand-aws.md), [0007](0007-kubernetes-on-ec2-then-eks.md), [0013](0013-pin-toolchain-with-mise.md), [0024](0024-aws-hourly-prices-singapore.md).
- Thiết kế tổng mục 7.5, 11.1, 12.2, 14: [design.md](../../../changes/00-overall/design.md).
