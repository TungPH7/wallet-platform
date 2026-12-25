---
title: "0007. K8s trên AWS hai bước: bản phân phối gọn nhẹ trên EC2, rồi EKS từ chặng 4"
status: accepted
date: 2026-12-11
decision-makers: chủ dự án
---

Cập nhật 2026-12-26: [0027](0027-build-all-stages-before-owner-review.md) hạ trần hoá đơn AWS một tháng từ 20 USD xuống 10 USD. Lựa chọn của trang này không đổi; phần bối cảnh và Decision Drivers giữ con số lúc quyết.

## Context and Problem Statement

Hệ thống chạy trên K8s cả trên máy lẫn trên AWS. Trên AWS, cụm được dựng theo đợt rồi huỷ, trong ngân sách 20 USD mỗi tháng ([0004](0004-local-slices-and-on-demand-aws.md)). Cần chọn cách chạy K8s trên AWS: tự cài một bản phân phối trên EC2, hay dùng dịch vụ có sẵn của AWS là EKS, và từ khi nào.

Đây là điều chủ dự án đã chốt ngày 2026-12-11 sau thảo luận (thiết kế mục 7.2 và mục 13 điểm 3). Bản phân phối gọn nhẹ (dùng cả trên máy và trên EC2) là lựa chọn của người viết (mục 13 điểm 14), bản cụ thể được chọn ở chặng 1 (mục 14).

## Decision Drivers

- Học K8s từ nền ở giai đoạn đầu, với ít thành phần.
- Môi trường trên AWS giống môi trường trên máy.
- Dùng thẳng các dịch vụ AWS có trong yêu cầu gốc: EC2, EBS, Security Group, Elastic IP, Systems Manager.
- Về sau chạy trên thứ các công ty dùng AWS chạy thật.
- Nằm trong 20 USD mỗi tháng.
- Mục tiêu học là dùng K8s làm nền chạy ứng dụng, không phải quản trị cụm ở mức kubeadm.

## Considered Options

- Bản phân phối K8s gọn nhẹ tự cài trên EC2 ở chặng 1 đến 3, chuyển sang EKS từ chặng 4
- EKS ngay từ chặng 1
- Chỉ dùng bản phân phối gọn nhẹ trên EC2, không chuyển sang EKS
- Tự dựng cụm bằng kubeadm trên EC2

Ba phương án sau do người viết trang này nêu ra từ chính lý do ở thiết kế mục 7.2; thiết kế chỉ ghi phương án được chọn.

## Decision Outcome

Chosen option: "Bản phân phối K8s gọn nhẹ tự cài trên EC2 ở chặng 1 đến 3, chuyển sang EKS từ chặng 4", because giai đoạn đầu cần ít thành phần để học K8s từ nền, môi trường này giống môi trường trên máy và dùng thẳng EC2, EBS, Security Group, Elastic IP, Systems Manager; còn từ chặng 4, EKS là thứ các công ty dùng AWS chạy thật.

Loại "EKS ngay từ chặng 1", vì giai đoạn đầu cần ít thành phần để học K8s từ nền, và cụm gọn nhẹ trên EC2 giống cụm trên máy.

Loại "Chỉ dùng bản phân phối gọn nhẹ, không chuyển sang EKS", vì EKS là thứ các công ty dùng AWS chạy thật.

Loại "Tự dựng cụm bằng kubeadm", vì mục tiêu học là dùng K8s làm nền chạy ứng dụng, không phải quản trị cụm ở mức kubeadm.

Điều kiện kèm theo (thiết kế mục 7.2):

- Phí control plane của EKS là 0,10 USD mỗi cụm mỗi giờ khi phiên bản K8s còn trong hỗ trợ chuẩn, và 0,60 USD khi sang hỗ trợ mở rộng. Dựng rồi huỷ theo đợt thì riêng khoản này nằm trong trần 10 USD (0,40 USD cho một buổi 4 giờ); tổng chi phí của một buổi có EKS chưa tính, phải tính trước buổi đầu ở chặng 4. Luôn dùng phiên bản còn trong hỗ trợ chuẩn.
- Tài liệu AWS chỉ ghi việc tạo cụm mất "vài phút"; thời gian dựng và huỷ thật được đo ở chặng 4.
- Chặng 4 chuyển môi trường AWS sang EKS như một phần chính thức, kèm trang so sánh hai cách (thiết kế mục 11.1).

### Consequences

- Good, because chặng 1 đến 3 học K8s trên cụm ít thành phần, giống cụm trên máy.
- Good, because từ chặng 4 hệ thống chạy trên EKS, kèm một trang so sánh hai cách.
- Bad, because phải viết Terraform cho hai kiểu cụm, và chuyển đổi ở chặng 4 tốn thời gian của chặng đó.
- Bad, because EKS thêm phí control plane mỗi giờ dựng; quên huỷ hoặc để phiên bản K8s sang hỗ trợ mở rộng thì phí tăng sáu lần.

### Confirmation

Chưa có kiểm tra nào trong repo. Kiểm lần đầu ở chặng 1: lần dựng thử trên AWS dùng K8s trên EC2, có ghi thời gian và chi phí (thiết kế mục 12.2), và trang quyết định chọn bản phân phối K8s gọn nhẹ có mặt. Ở chặng 4: môi trường AWS chạy trên EKS, có số đo thời gian dựng và huỷ thật và trang so sánh hai cách.

## Pros and Cons of the Options

### Bản phân phối gọn nhẹ trên EC2, rồi EKS từ chặng 4

- Good, because học từ nền trước, rồi chạy trên thứ công ty dùng thật.
- Bad, because hai kiểu cụm, một lần chuyển đổi.

### EKS ngay từ chặng 1

- Good, because chỉ một kiểu cụm trên AWS từ đầu.
- Bad, because khác cụm trên máy; giai đoạn đầu không học K8s từ nền với ít thành phần.

### Chỉ dùng bản phân phối gọn nhẹ trên EC2

- Good, because một kiểu cụm, không có phí control plane của EKS.
- Bad, because hệ thống không bao giờ chạy trên EKS, thứ các công ty dùng AWS chạy thật.

### Tự dựng cụm bằng kubeadm

- Good, because hiểu sâu cách cụm được dựng.
- Bad, because lệch mục tiêu học: dùng K8s làm nền chạy ứng dụng, không phải quản trị cụm.

## More Information

Nguồn chép từ thiết kế mục 16:

- EKS: <https://aws.amazon.com/eks/pricing/> (phí control plane theo hỗ trợ chuẩn và mở rộng); <https://docs.aws.amazon.com/eks/latest/userguide/create-cluster.md> (thời gian tạo cụm "vài phút").

Đối chiếu ngày 2026-12-12: trang giá EKS ghi "$0.10 per cluster per hour" và "$0.60 per cluster per hour (Standard Kubernetes version support + $0.50 per cluster per hour)", khớp với thiết kế. Trang tạo cụm không mở được lúc đối chiếu (kết nối bị ngắt), nên câu "vài phút" chưa được đối chiếu lại.

Thiết kế tổng mục 7.2, cùng mục 11.1, 12.2, 13, 14: [design.md](../../../changes/00-overall/design.md).
