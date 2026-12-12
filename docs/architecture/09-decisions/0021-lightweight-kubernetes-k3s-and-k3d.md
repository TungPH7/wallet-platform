---
title: "0021. Bản phân phối K8s gọn nhẹ: k3s trên EC2, k3d (k3s trong Docker) trên máy"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 12. Trang là đề xuất dựa trên tài liệu đã đọc; chưa có lần chạy thử nào, nên phương án được chọn chưa được kiểm chứng, nhất là về RAM.

## Context and Problem Statement

[0007](0007-kubernetes-on-ec2-then-eks.md) đã chốt: chặng 1 đến 3, K8s trên AWS là một bản phân phối gọn nhẹ tự cài trên EC2, "và môi trường này giống môi trường trên máy"; từ chặng 4 chuyển sang EKS. Bản phân phối cụ thể, dùng cả trên máy và trên EC2, để chọn ở chặng 1 (thiết kế mục 7.2, mục 13 điểm 14, mục 14).

Chặng 1 cần (thiết kế mục 12.2): đóng gói bằng ảnh container và Helm chart, chạy trên K8s trên máy, một lệnh bật lát làm việc hằng ngày; trên AWS, Terraform dựng mạng, K8s trên EC2 và triển khai, kiểm tra khói, huỷ. Máy phát triển là Windows 10, container Linux chạy qua Docker Desktop, mỗi lát làm việc nằm trong khoảng 8 GB RAM cho container (thiết kế mục 3; 8 GB là mức hướng dẫn, không phải giới hạn cứng). Lớp biên của cụm dùng Gateway API ([0006](0006-two-layer-api-gateway.md)); bản cài Gateway API chọn ở [0022](0022-gateway-api-traefik-bundled-with-k3s.md).

## Decision Drivers

1. Cùng một bản phân phối, cùng một phiên bản K8s trên máy và trên EC2 ([0007](0007-kubernetes-on-ec2-then-eks.md)).
2. Chạy trên Windows 10 qua Docker Desktop, không cần thêm máy ảo riêng (thiết kế mục 3).
3. Phần của chính K8s chiếm ít RAM, để lát chặng 1 cùng bộ quan sát vừa khoảng 8 GB (thiết kế mục 3).
4. Có sẵn hoặc dễ có Gateway API ở lớp biên ([0006](0006-two-layer-api-gateway.md)).
5. Cài được trên một máy EC2 bằng một lệnh, để Terraform và lệnh khởi động của máy làm được (thiết kế mục 7.2, 12.2).
6. Khoá phiên bản được bằng mise như mọi công cụ dòng lệnh khác ([0013](0013-pin-toolchain-with-mise.md)).

## Considered Options

- k3s trên EC2, k3d (chạy k3s trong container Docker) trên máy
- kind trên máy và trên EC2
- minikube trên máy và trên EC2
- MicroK8s trên máy và trên EC2

## Decision Outcome

Chosen option: "k3s trên EC2, k3d trên máy", because cả hai phía chạy cùng một bản phân phối k3s và có thể ghim cùng một phiên bản (yếu tố 1); k3d chỉ cần Docker nên chạy qua Docker Desktop (yếu tố 2); k3s cài trên một máy Linux bằng một script và một máy chủ đơn đã là cụm đầy đủ (yếu tố 5); k3s cài sẵn CRD của Gateway API và Traefik v3 có hỗ trợ Gateway API (yếu tố 4).

Đây là đề xuất, chủ dự án chấp nhận hoặc bác. Yếu tố 3 chưa có số đo: tài liệu k3s chỉ ghi mức tối thiểu cho máy chủ là 2 nhân, 2 GB RAM, không ghi k3s tự chiếm bao nhiêu khi chạy trong Docker. Mục Confirmation ghi cách đo.

Loại "kind", vì tài liệu của nó ghi "kind was primarily designed for testing Kubernetes itself, but may be used for local development or CI"; chạy kind trên EC2 là chạy một công cụ dựng cụm thử bên trong Docker của máy chủ, khác cách một cụm thật được cài. kind có ưu điểm thật: là dự án của Kubernetes SIGs, và từ `cloud-provider-kind` v0.9.0 hỗ trợ sẵn Ingress và Gateway API.

Loại "minikube", vì tài liệu ghi "minikube is local Kubernetes, focusing on making it easy to learn and develop for Kubernetes", tức là công cụ cho máy cá nhân; trên EC2 nó cũng phải chạy qua Docker hoặc máy ảo. Mức tối thiểu ghi trong tài liệu là 2 CPU, 2 GB bộ nhớ trống, 20 GB ổ đĩa trống.

Loại "MicroK8s", vì trên Windows nó chạy trong một máy ảo riêng (Hyper-V, hoặc VirtualBox nếu không có Hyper-V), cần ít nhất 4 GB RAM và 40 GB ổ đĩa cho máy ảo đó, ngoài Docker Desktop (trái yếu tố 2); trên Linux nó cài bằng snap, không có trong registry của mise (yếu tố 6).

### Consequences

- Good, because Helm chart và manifest của lát được kiểm trên cùng bản phân phối, cùng phiên bản ở hai phía.
- Good, because k3s là một file chạy dưới 100 MB, cài thành dịch vụ systemd bằng `curl -sfL https://get.k3s.io | sh -`; kubeconfig nằm ở `/etc/rancher/k3s/k3s.yaml`.
- Good, because k3s, k3d, kind, minikube đều có trong registry của mise (`mise registry`), nên k3d được khoá phiên bản như công cụ khác.
- Bad, because k3d là dự án cộng đồng: README ghi "k3d is a community-driven project but it's not an official Rancher (SUSE) product".
- Bad, because hai phía giống nhau về bản phân phối nhưng không giống hệt: trên máy, nút K8s là container trong Docker Desktop; trên EC2, k3s chạy thẳng trên máy Linux. Khác biệt về mạng, ổ đĩa và cổng phải được ghi khi gặp.
- Bad, because k3s cài sẵn vài thành phần (Traefik, ServiceLB) mà EKS ở chặng 4 không có; chart nào dựa vào chúng phải đổi khi sang EKS.
- Đổi sau này: Helm chart không gắn với bản phân phối thì giữ nguyên; phải đổi script tạo cụm trên máy, dữ liệu khởi động của máy EC2 trong Terraform, và phần lớp biên nếu đổi bản cài Gateway API.

### Confirmation

Chưa có kiểm tra nào trong repo. Chặng 1 kiểm:

- Script bật lát tạo cụm k3d với image `rancher/k3s` ghim đúng phiên bản k3s mà lệnh khởi động của EC2 cài; `kubectl version` ở hai cụm in cùng phiên bản server.
- Cùng một Helm chart của lát triển khai được lên cả hai cụm; kiểm tra khói của chặng 1 qua ở cả hai.
- Khi lát chặng 1 cùng bộ quan sát đang chạy, `docker stats` trên máy cho tổng bộ nhớ của các container nút k3d; ghi số đo vào bản ghi đơn vị. Nếu vượt khoảng 8 GB, áp điều thiết kế mục 3 cho phép (bộ quan sát chạy bằng Docker Compose ngoài cụm hoặc ở chế độ một tiến trình) và ghi lại.
- Trên EC2, lệnh khởi động cài k3s bằng script chính thức với phiên bản ghim bằng biến `INSTALL_K3S_VERSION` (không đặt thì script lấy bản của kênh stable), không cài tay.

## Pros and Cons of the Options

### k3s trên EC2, k3d trên máy

- Good, because cùng bản phân phối; k3d tạo cụm k3s một hoặc nhiều nút trong Docker.
- Good, because k3s cài sẵn CRD Gateway API (chart `gateway-api-crd`) và Traefik v3; bật Gateway API của Traefik bằng một `HelmChartConfig`.
- Good, because một máy chủ k3s đơn "is a fully-functional Kubernetes cluster, including all the datastore, control-plane, kubelet, and container runtime components".
- Bad, because k3d là dự án cộng đồng; bản k3d v5 cần Docker từ 20.10.5.
- Bad, because tài liệu k3s không nói gì về Windows; trên máy, k3s chỉ chạy qua k3d trong container Linux.

### kind trên máy và trên EC2

- Good, because dự án của Kubernetes SIGs; chạy trên Linux, macOS, Windows với Docker, Podman hoặc nerdctl.
- Good, because `cloud-provider-kind` từ v0.9.0 hỗ trợ sẵn Ingress và Gateway API.
- Bad, because được thiết kế trước hết để kiểm thử chính Kubernetes; không phải cách cài một cụm trên máy chủ.

### minikube trên máy và trên EC2

- Good, because cài trên Windows bằng `winget`, Chocolatey hoặc file cài; nhiều driver, kể cả Docker.
- Bad, because là K8s cho máy cá nhân, để học và phát triển; trên EC2 vẫn chạy qua Docker hoặc máy ảo.
- Bad, because cách có Gateway API trên minikube chưa tra.

### MicroK8s trên máy và trên EC2

- Good, because chạy với "as little as 540MB of memory"; cài trên Linux bằng một lệnh snap.
- Bad, because trên Windows chạy trong máy ảo riêng (Hyper-V hoặc VirtualBox), ít nhất 4 GB RAM và 40 GB ổ đĩa cho máy ảo đó.
- Bad, because trang bắt đầu chỉ nhắc addon ingress, không nhắc Gateway API; không có trong registry của mise.

## More Information

Nguồn, đọc ngày 2026-12-12:

- k3s: bản mới nhất v1.37.3+k3s1, phát hành 2026-12-02, gồm Kubernetes v1.37.3, Traefik v3.7.19 (chart v42.4.1), CRD Gateway API 1.7.1 (<https://github.com/k3s-io/k3s/releases/tag/v1.37.3%2Bk3s1>). Yêu cầu phần cứng: <https://docs.k3s.io/installation/requirements> (máy chủ tối thiểu 2 nhân, 2 GB RAM; nên dùng SSD; trang không nói về Windows). Bắt đầu nhanh: <https://docs.k3s.io/quick-start> (script `https://get.k3s.io`; "A single-node server installation is a fully-functional Kubernetes cluster..."). Giới thiệu: <https://docs.k3s.io/> ("all in a binary of less than 100 MB"). Biến môi trường của script cài: mã nguồn trang `docs/reference/env-variables.md` của <https://github.com/k3s-io/docs> (`INSTALL_K3S_VERSION`: "Version of K3s to download from Github. Will attempt to download from the stable channel if not specified."). Mạng và Gateway API: <https://docs.k3s.io/networking/networking-services> ("The gateway API is natively bundled into K3s. When deploying, K3s installs the helm chart `gateway-api-crd`, which adds the gateway-api stable CRDs."; "K3s comes with Traefik v3, which includes optional support for the Gateway API"; `--disable=traefik`). Đọc thêm từ mã nguồn tài liệu `docs/networking/networking-services.md` của <https://github.com/k3s-io/docs>.
- k3d: bản mới nhất v5.9.0, phát hành 2026-06-02 (<https://github.com/k3d-io/k3d/releases>). README và <https://k3d.io/> ("k3d is a lightweight wrapper to run k3s ... in docker"; "k3d is a community-driven project but it's not an official Rancher (SUSE) product"; "k3d v5.x.x requires at least Docker v20.10.5"). Cờ `--image` của `k3d cluster create` ("Specify k3s image that you want to use for the nodes") và ví dụ `image: rancher/k3s:v1.35.2-k3s1` trong trang file cấu hình: mã nguồn `docs/usage/commands/k3d_cluster_create.md` và `docs/usage/configfile.md` của <https://github.com/k3d-io/k3d>.
- kind: bản mới nhất v0.33.0, phát hành 2026-08-26. <https://kind.sigs.k8s.io/> ("kind was primarily designed for testing Kubernetes itself, but may be used for local development or CI"; "kind supports Linux, macOS and Windows"). Ingress và Gateway API: mã nguồn trang `site/content/docs/user/ingress.md` của <https://github.com/kubernetes-sigs/kind> ("Since cloud-provider-kind v0.9.0, it natively supports Ingress"; "Gateway API is also natively supported").
- minikube: bản mới nhất v1.39.0, phát hành 2026-09-02. <https://minikube.sigs.k8s.io/docs/start/> (2 CPU, 2 GB bộ nhớ trống, 20 GB ổ đĩa trống; "minikube is local Kubernetes, focusing on making it easy to learn and develop for Kubernetes").
- MicroK8s: bản phát hành mới nhất trên GitHub v1.36 (2026-05-25); trang bắt đầu ghi lệnh `sudo snap install microk8s --classic --channel=1.35`, nên phiên bản hiện hành giữa hai nguồn chưa khớp, chưa xác nhận. <https://canonical.com/microk8s/docs/getting-started> ("MicroK8s runs in as little as 540MB of memory"; khuyên ít nhất 20G ổ đĩa và 4G bộ nhớ). Cài trên Windows: <https://canonical.com/microk8s/docs/install-windows> (kiểm Hyper-V, VirtualBox là phương án thay; "at least 4GB of available RAM and 40GB of storage").
- Registry của mise: lệnh `mise registry` (mise 2026.12.4) có `k3d` (`aqua:k3d-io/k3d`), `k3s` (`aqua:k3s-io/k3s`), `kind` (`aqua:kubernetes-sigs/kind`), `minikube` (`aqua:kubernetes/minikube`); không có MicroK8s.
- Quyết định liên quan: [0004](0004-local-slices-and-on-demand-aws.md), [0007](0007-kubernetes-on-ec2-then-eks.md), [0013](0013-pin-toolchain-with-mise.md), [0022](0022-gateway-api-traefik-bundled-with-k3s.md).
- Thiết kế tổng mục 3, 7.1, 7.2, 12.2, 13, 14: [design.md](../../../changes/00-overall/design.md).
