---
title: "0022. Bản cài Gateway API cho lớp biên: Traefik có sẵn trong k3s"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 12. Trang là đề xuất dựa trên tài liệu và danh sách conformance đã đọc; chưa có lần chạy thử nào, và đề xuất phụ thuộc vào [0021](0021-lightweight-kubernetes-k3s-and-k3d.md).

## Context and Problem Statement

Cổng API có hai lớp (thiết kế mục 6.1, [0006](0006-two-layer-api-gateway.md)): cổng ứng dụng là Spring Cloud Gateway, nơi chứa logic nghiệp vụ (đối chiếu tenant từ tên miền với token, sau này giới hạn tần suất theo tenant); lớp biên của cụm K8s dùng Gateway API, không dùng Ingress kiểu cũ, vì ingress-nginx đã ngừng bảo trì từ tháng 3 năm 2026. Bản cài Gateway API chọn ở chặng 1 (mục 6.1, mục 14).

Lớp biên ở đây chỉ đưa lưu lượng từ ngoài cụm vào: kết thúc TLS với chứng chỉ wildcard của tên miền con dự án (thiết kế mục 7.2), chọn đường theo tên máy, chuyển yêu cầu tới Spring Cloud Gateway (và tới trang đăng nhập của Keycloak, giao diện Next.js), giữ nguyên tên máy để cổng ứng dụng đọc được tenant ([0016](0016-tenant-by-subdomain-independent-identities.md)). Chặng 1 chạy trên K8s trên máy và trên EC2 (thiết kế mục 12.2); bản phân phối đề xuất là k3s trên EC2 và k3d trên máy ([0021](0021-lightweight-kubernetes-k3s-and-k3d.md)).

## Decision Drivers

1. Có trong danh sách bản cài của dự án Gateway API, với trạng thái conformance ghi trong danh sách đó.
2. Ít RAM và ít thành phần thêm vào lát khoảng 8 GB (thiết kế mục 3); logic nghiệp vụ đã ở Spring Cloud Gateway nên lớp biên không cần tính năng riêng.
3. Hợp với bản phân phối K8s đã chọn, giống nhau trên máy và trên EC2.
4. Đặt được trước Spring Cloud Gateway: listener HTTPS với tên máy wildcard, `HTTPRoute` tới service của cổng, tên máy chuyển nguyên.

## Considered Options

- Traefik Proxy có sẵn trong k3s, bật nhà cung cấp Gateway API của nó
- Envoy Gateway
- NGINX Gateway Fabric

Danh sách bản cài của Gateway API còn có Istio, Cilium, Kong Operator, kgateway, Airlock Microgateway, Agentgateway và các bản khác. Trang này không xét chúng làm phương án chính: Istio là service mesh, Cilium là giải pháp mạng eBPF thay cho mạng của cụm, Kong đã bị [0006](0006-two-layer-api-gateway.md) loại làm cổng chính, còn kgateway, Airlock và Agentgateway thêm tính năng cổng API (AI, MCP, bảo mật ứng dụng) mà lớp biên này không cần.

## Decision Outcome

Chosen option: "Traefik Proxy có sẵn trong k3s", because k3s đã cài Traefik v3 và CRD Gateway API, nên lớp biên không thêm thành phần nào vào lát (yếu tố 2), giống nhau trên k3s ở EC2 và k3d trên máy (yếu tố 3); Traefik Proxy được danh sách của Gateway API ghi là conformant (yếu tố 1).

Đây là đề xuất, chủ dự án chấp nhận hoặc bác. Có một điểm chưa khớp phải kiểm ở chặng 1: k3s v1.37.3+k3s1 cài Traefik v3.7.19 và CRD Gateway API 1.7.1, còn báo cáo conformance của Traefik cho Gateway API v1.7.0 là của Traefik v3.8.0. Báo cáo mới nhất cho dòng 3.7 là của v3.7.10 với Gateway API v1.6.1 (`GATEWAY-HTTP`: "Core tests partially succeeded with 1 test skips. Extended tests succeeded.", lõi 36 bài đạt, 1 bài bỏ qua, 0 bài hỏng; `GATEWAY-GRPC` và `GATEWAY-TLS` đạt), và tài liệu k3s ghi "Traefik is compatible with Gateway API v1.6". Lớp biên chỉ dùng `Gateway` và `HTTPRoute` ở kênh standard; việc chúng chạy đúng với tổ hợp này chưa được thử.

Loại "Envoy Gateway", vì nó thêm một bộ điều khiển và một deployment Envoy cho mỗi Gateway: chart mặc định xin 100m CPU và 256Mi bộ nhớ cho bộ điều khiển (giới hạn 1024Mi), và mã nguồn đặt mặc định 100m CPU, 512Mi bộ nhớ cho mỗi deployment Envoy. Đó là mức xin, không phải số đo; dù vậy nó là thành phần thêm vào lát mà Traefik có sẵn không cần. Envoy Gateway được danh sách ghi conformant với v1.6.1 (báo cáo của Envoy Gateway v1.9.0), và là phương án nên xét lại khi sang EKS ở chặng 4 nếu Traefik không còn có sẵn.

Loại "NGINX Gateway Fabric", vì nó cũng là thành phần thêm (một mặt điều khiển và mặt dữ liệu NGINX), trong khi Traefik đã có sẵn; danh sách ghi nó conformant với v1.7.0 (báo cáo của NGINX Gateway Fabric v2.9.0). Đây là một dự án khác ingress-nginx đã ngừng bảo trì.

Cách đặt trước Spring Cloud Gateway (đề xuất, chưa thử):

- Một `Gateway` với listener HTTPS, tên máy `*.<tên miền con của dự án>.<tên miền gốc>` trên AWS và tên miền con của `localhost` trên máy (thiết kế mục 6.4), chứng chỉ wildcard lưu trong một Secret của cụm. Cách cấp chứng chỉ chưa quyết và không thuộc trang này.
- Một `HTTPRoute` với cùng tên máy wildcard trỏ tới service của Spring Cloud Gateway; các `HTTPRoute` khác cho Keycloak và giao diện. Đặc tả `HTTPRoute` đòi bản cài "MUST forward this header unmodified to the backend" khi không có bộ lọc sửa header, nên cổng ứng dụng nhận đúng tên máy của tenant.
- Tên miền là giá trị cấu hình trong Helm values, không viết cứng (thiết kế mục 7.2).

### Consequences

- Good, because không thêm pod nào vào lát; Traefik đã chạy trong k3s và k3d.
- Good, because cùng một bản cài ở hai phía, cấu hình bằng `HelmChartConfig` của k3s.
- Good, because lớp biên chỉ dùng tài nguyên chuẩn `Gateway`, `HTTPRoute`; đổi bản cài sau này không đổi các route.
- Bad, because phiên bản Traefik đi theo phiên bản k3s; muốn Traefik mới hơn thì phải chờ k3s hoặc tắt Traefik có sẵn để tự cài.
- Bad, because khi sang EKS ở chặng 4 không còn Traefik có sẵn; phải cài một bản Gateway API, có thể là chính Traefik bằng Helm hoặc một bản khác, và ghi thành trang mới.
- Bad, because tài liệu k3s cảnh báo: trước các bản tháng 4 năm 2026 (v1.33.11+k3s1, v1.34.7+k3s1, v1.35.4+k3s1), tắt Traefik sau khi đã bật thì CRD Gateway API bị xoá; bản k3s ghim phải mới hơn các bản đó.
- Đổi sau này: các `Gateway` và `HTTPRoute` giữ nguyên, đổi `gatewayClassName` và cài bản mới; mức RAM của bản mới phải đo lại.

### Confirmation

Chưa có kiểm tra nào trong repo. Chặng 1 kiểm, trên cả cụm k3d và cụm k3s trên EC2:

- `kubectl get gatewayclass` có lớp của Traefik ở trạng thái được chấp nhận; `Gateway` và `HTTPRoute` của lát có điều kiện `Accepted` và `Programmed` hoặc `ResolvedRefs` là `True`.
- Kiểm tra khói gửi yêu cầu tới hai tên miền con của hai tenant qua lớp biên; một endpoint thử trong cổng ứng dụng trả về tên máy nó nhận, khớp với tên máy đã gửi.
- `kubectl top pod` (hoặc `docker stats` trên máy) cho bộ nhớ của pod Traefik khi chạy lát; ghi số đo vào bản ghi đơn vị.

## Pros and Cons of the Options

### Traefik Proxy có sẵn trong k3s

- Good, because có sẵn; bật Gateway API bằng `providers.kubernetesGateway.enabled: true` trong `HelmChartConfig`.
- Good, because danh sách của Gateway API ghi "Gateway Conformance v1.7.0-Conformant" cho Traefik Proxy; báo cáo của Traefik v3.8.0 có `GATEWAY-HTTP` lõi 40 bài đạt, mở rộng 63 bài đạt, không bài nào hỏng hay bỏ qua.
- Bad, because bản đi kèm k3s (v3.7.19) không phải bản có báo cáo cho v1.7.0; tài liệu k3s ghi Traefik có sẵn chưa hỗ trợ `TCPRoute`, `UDPRoute` (lớp biên này không cần).
- Neutral, because chart Traefik không đặt mức xin tài nguyên mặc định (`resources: {}`); dùng bao nhiêu phải đo.

### Envoy Gateway

- Good, because dự án con của Envoy; danh sách ghi "Gateway Conformance v1.6.1-Conformant"; bản mới nhất v1.10.1.
- Good, because nhiều tính năng mở rộng (giới hạn tần suất, xác thực ngoài) nếu sau này cần ở biên.
- Bad, because thêm bộ điều khiển và deployment Envoy; mức xin mặc định cộng lại khoảng 768Mi bộ nhớ (256Mi và 512Mi), chưa kể bộ quản lý tắt máy (32Mi).

### NGINX Gateway Fabric

- Good, because danh sách ghi "Gateway Conformance v1.7.0-Conformant"; bản mới nhất v2.9.2.
- Bad, because thêm thành phần; chart không đặt mức xin tài nguyên mặc định, dùng bao nhiêu chưa biết.

## More Information

Nguồn, đọc ngày 2026-12-12:

- Danh sách bản cài: <https://gateway-api.sigs.k8s.io/implementations/>. Nhãn đọc trên trang: Envoy Gateway "Gateway Conformance v1.6.1-Conformant"; Traefik Proxy, NGINX Gateway Fabric, Istio, Kong Operator, kgateway, Airlock Microgateway, Agentgateway "v1.7.0-Conformant"; Cilium "v1.6.1-Conformant" (phần mô tả của Cilium lại ghi "passing conformance for v1.4.0 as of Cilium 1.19", hai chỗ trên cùng trang không khớp). Trang chỉ có hai mức, Conformant và Partially Conformant, và trỏ sang trang Conformance Levels để giải thích. Contour không có trên trang lúc đọc.
- Báo cáo conformance trong <https://github.com/kubernetes-sigs/gateway-api> (nhánh `main`, thư mục `conformance/reports/`): `v1.7/traefik-traefik/experimental-v3.8.0-default-report.yaml` (2026-11-18, Gateway API v1.7.0, `GATEWAY-HTTP` "Core tests succeeded. Extended tests succeeded."); `v1.6/traefik-traefik/experimental-v3.7.10-default-report.yaml` (2026-07-30, v1.6.1; `GATEWAY-HTTP` "Core tests partially succeeded with 1 test skips. Extended tests succeeded."); `v1.7/nginx-nginx-gateway-fabric/experimental-2.9.0-default-report.yaml` (2026-11-16, v1.7.0); `v1.6/envoy-gateway/experimental-v1.9.0-default-report.yaml` (2026-08-18, v1.6.1). Gateway API bản mới nhất v1.7.0, phát hành 2026-10-29.
- Mô tả của từng bản cài: `conformance/list/implementations/*/details.yaml` trong cùng repo (Istio "an open source service mesh and gateway implementation"; Cilium "an eBPF-based networking, observability and security solution"; kgateway "extending features for advanced routing in scenarios such as AI and MCP gateways").
- Đặc tả `HTTPRoute`, trường `hostnames`: `apis/v1/httproute_types.go` ở tag v1.7.0 ("Implementations MUST ignore any port value specified in the HTTP Host header while performing a match and (absent of any applicable header modification configuration) MUST forward this header unmodified to the backend"; tên máy wildcard `*.` là khớp hậu tố).
- k3s và Traefik: <https://docs.k3s.io/networking/networking-services> và mã nguồn `docs/networking/networking-services.md` của <https://github.com/k3s-io/docs> (CRD Gateway API có sẵn; Traefik v3; `providers.kubernetesGateway.enabled`; "Traefik is compatible with Gateway API v1.6"; cảnh báo về các bản trước tháng 4 năm 2026; `TCPRoute`, `UDPRoute` "are not currently supported by Traefik"). Bản k3s v1.37.3+k3s1 gồm Traefik v3.7.19 và CRD Gateway API 1.7.1 (ghi chú phát hành <https://github.com/k3s-io/k3s/releases/tag/v1.37.3%2Bk3s1>). Tài liệu nhà cung cấp Gateway API của Traefik mà danh sách trỏ tới: <https://doc.traefik.io/traefik/v3.8/reference/install-configuration/providers/kubernetes/kubernetes-gateway> (chưa đọc nội dung).
- Mức xin tài nguyên mặc định: chart Envoy Gateway `charts/gateway-helm/values.tmpl.yaml` (nhánh `main` của <https://github.com/envoyproxy/gateway>: `requests` `cpu: 100m`, `memory: 256Mi`, `limits` `memory: 1024Mi`); `api/v1alpha1/shared_types.go` cùng repo (`DefaultDeploymentCPUResourceRequests = "100m"`, `DefaultDeploymentMemoryResourceRequests = "512Mi"`, bộ quản lý tắt máy `10m` và `32Mi`); chart Traefik `traefik/values.yaml` của <https://github.com/traefik/traefik-helm-chart> (`resources: {}`); chart NGINX Gateway Fabric `charts/nginx-gateway-fabric/values.yaml` của <https://github.com/nginx/nginx-gateway-fabric> (`resources: {}`). Bản mới nhất: Envoy Gateway v1.10.1 (2026-12-10), NGINX Gateway Fabric v2.9.2 (2026-12-09).
- ingress-nginx ngừng bảo trì: nguồn ở [0006](0006-two-layer-api-gateway.md).
- Quyết định liên quan: [0006](0006-two-layer-api-gateway.md), [0016](0016-tenant-by-subdomain-independent-identities.md), [0021](0021-lightweight-kubernetes-k3s-and-k3d.md).
- Thiết kế tổng mục 3, 6.1, 6.4, 7.2, 12.2, 14: [design.md](../../../changes/00-overall/design.md).
