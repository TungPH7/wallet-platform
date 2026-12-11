---
title: "0008. CI/CD: GitHub Actions là đường chính, Jenkins là pipeline đầy đủ thứ hai từ chặng 4"
status: accepted
date: 2026-12-11
decision-makers: chủ dự án
---

## Context and Problem Statement

Repo công khai trên GitHub, chứa service của năm ngôn ngữ trong một monorepo. Mỗi thay đổi phải được build, test và quét bảo mật trước khi vào nhánh chính; từ chặng 4, việc triển khai lên K8s đi theo GitOps. Yêu cầu gốc có cả GitHub Actions, Jenkins và CircleCI. Cần chọn công cụ CI chính, và vai của các công cụ còn lại.

Đây là điều chủ dự án đã chốt ngày 2026-12-11 sau thảo luận (thiết kế mục 7.3 và mục 13 điểm 4). Vai của Jenkins là "pipeline đầy đủ thứ hai, không phải lab chạy một lần" cũng ghi "đã chốt".

## Decision Drivers

- Chạy được cho repo công khai trên GitHub mà không cần máy chủ CI.
- Chỉ build và test phần bị ảnh hưởng (monorepo, [0009](0009-monorepo-tooling-nx.md)).
- Có quét bí mật, quét lỗ hổng và phân tích mã: Gitleaks, Trivy, SonarQube.
- Việc triển khai do ArgoCD lo từ chặng 4, nên công cụ CI chỉ build, test và đẩy image.
- Có một pipeline chạy trên công cụ CI mà doanh nghiệp lớn còn dùng nhiều.

## Considered Options

- GitHub Actions là đường chính; Jenkins là pipeline đầy đủ thứ hai ở chặng 4; CircleCI là lab
- Jenkins là đường chính
- GitHub Actions là đường chính; Jenkins chỉ là lab chạy một lần

Hai phương án sau do người viết trang này nêu ra từ chính lý do ở thiết kế mục 7.3; thiết kế chỉ ghi phương án được chọn và câu "không phải lab chạy một lần".

## Decision Outcome

Chosen option: "GitHub Actions là đường chính; Jenkins là pipeline đầy đủ thứ hai ở chặng 4; CircleCI là lab", because repo công khai trên GitHub chạy được GitHub Actions mà không cần máy chủ CI, việc triển khai do ArgoCD lo nên công cụ CI chỉ build, test và đẩy image; còn Jenkins được khảo sát JetBrains 2026 xếp thứ ba trong tổ chức sau GitHub Actions và GitLab CI, và phân tích năm 2025 của JetBrains ghi nhận ở doanh nghiệp lớn GitHub Actions chưa thay được Jenkins.

Loại "Jenkins là đường chính", vì Jenkins cần một máy chủ CI, còn GitHub Actions chạy cho repo công khai trên GitHub mà không cần máy chủ CI. Thiết kế cũng ghi Jenkins bật khi cần, không chạy thường trực; môi trường AWS của dự án chỉ dựng theo đợt ([0004](0004-local-slices-and-on-demand-aws.md)).

Loại "Jenkins chỉ là lab chạy một lần", vì Jenkins vẫn được dùng nhiều trong tổ chức, nhất là doanh nghiệp lớn, nên cần một pipeline đầy đủ chứ không chỉ một lần chạy thử.

Cụ thể (thiết kế mục 7.3):

- GitHub Actions: chỉ build và test phần bị ảnh hưởng, có Gitleaks, Trivy, SonarQube.
- Triển khai lên K8s theo GitOps bằng ArgoCD từ chặng 4; trước đó triển khai bằng Helm.
- Jenkins ở chặng 4: chạy trên K8s, mỗi lần build một pod, đủ các bước như đường chính kể cả quét bảo mật. Jenkins bật khi cần, không chạy thường trực.
- CircleCI là lab: cùng pipeline viết lại, chạy một lần, so sánh.

### Consequences

- Good, because không có máy chủ CI nào phải vận hành cho đường chính.
- Good, because CI chỉ có một việc (build, test, đẩy image); triển khai tách sang ArgoCD.
- Bad, because từ chặng 4 có hai pipeline đầy đủ phải giữ đồng bộ các bước.
- Bad, because Jenkins bật khi cần, không chạy thường trực, nên không chạy trên mọi pull request như đường chính.

### Confirmation

Phần đang có ở chặng 0:

- `.github/workflows/ci.yml` chạy trên mỗi pull request và mỗi lần đẩy lên `main`, gồm job `check` (chạy `bash scripts/check.sh`, trong đó bước Nx chỉ chạy task bị ảnh hưởng khi có `NX_BASE` do `nrwl/nx-set-shas` đặt) và job `gitleaks`.
- Nhánh `main` được bảo vệ, đòi hai kiểm tra `check` và `gitleaks` qua (bản ghi `changes/stage-0/units/03-ci.md`, mục Owner result).

Chưa có: Trivy và đẩy image lên registry, thêm vào CI ở chặng 1 (thiết kế mục 12.2); ArgoCD, pipeline đủ các bước quét bảo mật, pipeline Jenkins và lab CircleCI ở chặng 4 (thiết kế mục 11.1). Thiết kế không ghi riêng chặng nào thêm SonarQube; nó thuộc đường chính ở mục 7.3.

## Pros and Cons of the Options

### GitHub Actions chính, Jenkins pipeline thứ hai, CircleCI lab

- Good, because không cần máy chủ CI cho đường chính; vẫn có một pipeline Jenkins đầy đủ.
- Bad, because hai pipeline đầy đủ từ chặng 4.

### Jenkins là đường chính

- Good, because Jenkins vẫn được dùng nhiều ở doanh nghiệp lớn.
- Bad, because cần một máy chủ CI.

### Jenkins chỉ là lab chạy một lần

- Good, because ít việc hơn: một pipeline.
- Bad, because không có pipeline Jenkins đầy đủ nào được vận hành, dù Jenkins còn được dùng nhiều trong tổ chức.

## More Information

Nguồn chép từ thiết kế mục 16:

- CI: <https://www.jetbrains.com/pages/state-of-cicd2026/> (khảo sát JetBrains 2026, Jenkins thứ ba trong tổ chức sau GitHub Actions và GitLab CI); <https://blog.jetbrains.com/teamcity/2025/10/the-state-of-cicd/> (phân tích năm 2025: ở doanh nghiệp lớn GitHub Actions chưa thay được Jenkins).

Thêm khi viết trang này, đọc ngày 2026-12-12: tài liệu của Jenkins tự mô tả là "self-contained, open source automation server" (<https://www.jenkins.io/doc/>), tức là phải có một máy chủ chạy Jenkins.

Đối chiếu ngày 2026-12-12: địa chỉ thứ nhất chuyển hướng sang một bài trên blog của JetBrains, và cả hai bài trả về mã 403 khi đọc bằng công cụ tự động, nên chưa đối chiếu lại được nội dung.

Thiết kế tổng mục 7.3, cùng mục 11.1, 12.2, 13: [design.md](../../../changes/00-overall/design.md).
