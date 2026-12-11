---
title: "Bản đồ miền nghiệp vụ (context map)"
---

Bản đồ này chia hệ thống thành chín ngữ cảnh giới hạn (bounded context) và ghi kiểu quan hệ giữa chúng theo từ vựng của context mapping trong DDD. Nguồn: thiết kế tổng mục 6.1 (bản đồ service), 6.2, 6.4, 5.3 và mục 9.3 (bản đồ miền nghiệp vụ là một loại sơ đồ phải có từ chặng 0); danh sách chín ngữ cảnh và bốn quan hệ bắt buộc lấy từ Task 9 của kế hoạch chặng 0 (`changes/stage-0/plan.md`). Sơ đồ vẽ bằng Mermaid theo [0012](09-decisions/0012-diagram-tooling.md). Thuật ngữ ở [bảng thuật ngữ](12-glossary.md); năng lực nghiệp vụ và tiêu chí ở [PRD](../features/prd.md).

## Sơ đồ

```mermaid
flowchart TB
    ctxIdentity["Định danh: Keycloak<br/>dùng sẵn"]
    extSwitch[["Mạng chuyển mạch và ngân hàng<br/>bên ngoài, ở đây là bộ giả lập"]]
    subgraph ctxAll["Các ngữ cảnh dùng Định danh"]
        ctxEdge["Cổng và biên<br/>hỗ trợ"]
        ctxLedger["Ví và sổ cái<br/>lõi"]
        ctxPayment["Điều phối thanh toán<br/>lõi"]
        ctxLending["Cho vay<br/>hỗ trợ"]
        ctxNotify["Thông báo<br/>hỗ trợ"]
        ctxBank["Kết nối ngân hàng<br/>hỗ trợ"]
        ctxTenant["Quản trị tenant, merchant và đối soát<br/>hỗ trợ"]
        ctxOnboard["Mở tài khoản, eKYC và rủi ro<br/>hỗ trợ"]
    end

    ctxIdentity -->|Open Host Service: OAuth2, OIDC| ctxAll
    ctxLedger -->|Customer/Supplier| ctxPayment
    ctxLedger -.->|Published Language: sự kiện có lược đồ| ctxNotify
    ctxBank -->|Customer/Supplier| ctxPayment
    extSwitch -->|Anticorruption Layer ở phía Kết nối ngân hàng| ctxBank
```

Cách đọc:

- Mỗi hộp chữ nhật là một ngữ cảnh, kèm loại của nó (lõi, hỗ trợ, dùng sẵn; xem bảng bên dưới). Hộp có viền đôi là hệ thống bên ngoài, không phải một ngữ cảnh của dự án.
- Mũi tên đi từ phía trên (upstream, U) xuống phía dưới (downstream, D): phía trên ảnh hưởng tới phía dưới, phía dưới không ảnh hưởng ngược lại.
- Nét liền là lời gọi đồng bộ (gRPC, TCP, giao thức của OAuth2 và OIDC); nét đứt là sự kiện bất đồng bộ qua Kafka (thiết kế mục 6.2).
- Mũi tên từ Định danh dừng ở viền khung bao: quan hệ áp cho mọi ngữ cảnh trong khung. Mũi tên từ mạng chuyển mạch đi vào trong khung, tới riêng hộp Kết nối ngân hàng.

## Từ vựng của quan hệ

Định nghĩa theo Eric Evans, *Domain-Driven Design Reference* (2015), mục "Context Mapping for Strategic Design", trang 28 đến 36: <https://www.domainlanguage.com/wp-content/uploads/2016/05/DDD_Reference_2015-03.pdf>, đọc ngày 2026-12-12.

- **Upstream và downstream (phía trên và phía dưới).** Việc của nhóm phía trên ảnh hưởng tới thành công của nhóm phía dưới, còn việc của phía dưới không ảnh hưởng đáng kể tới phía trên (trang 28).
- **Customer/Supplier (bên dùng và bên cung cấp).** Một quan hệ phía trên và phía dưới mà hai bên thoả thuận rõ: ưu tiên của bên dùng (phía dưới) được tính vào kế hoạch của bên cung cấp (phía trên); test chấp nhận do hai bên cùng viết kiểm giao diện mà bên cung cấp đưa ra (trang 32).
- **Anticorruption Layer (lớp chống nhiễm).** Phía dưới dựng một lớp cách ly, nói chuyện với hệ thống phía trên qua giao diện sẵn có của nó và dịch sang mô hình của chính mình, để mô hình bên ngoài không lan vào trong (trang 34).
- **Open Host Service (dịch vụ mở).** Phía trên định nghĩa một giao thức mở cho mọi bên cần tích hợp, thay vì viết một bộ dịch riêng cho từng bên (trang 35).
- **Published Language (ngôn ngữ đã công bố).** Một ngôn ngữ chung có tài liệu, dùng làm phương tiện trao đổi thông tin giữa các ngữ cảnh; mỗi bên dịch vào và ra khỏi ngôn ngữ đó khi cần. Ngôn ngữ đã công bố hay đi cùng dịch vụ mở (trang 36).

## Các quan hệ và nguồn của chúng

Bốn quan hệ đầu do Task 9 của kế hoạch yêu cầu; quan hệ thứ năm do trang này thêm, có ghi câu thiết kế làm nguồn.

| # | Phía trên (U) | Phía dưới (D) | Kiểu | Nguồn trong thiết kế |
| --- | --- | --- | --- | --- |
| 1 | Ví và sổ cái | Điều phối thanh toán | Customer/Supplier: điều phối thanh toán là bên dùng của sổ cái | 6.1 "Service lõi có mặt gRPC từ chặng 3, khi service điều phối thanh toán cần gọi sổ cái"; 6.2 gRPC cho lời gọi đồng bộ giữa các service |
| 2 | Mạng chuyển mạch và ngân hàng (bên ngoài) | Kết nối ngân hàng | Anticorruption Layer: kết nối ngân hàng là lớp chống nhiễm giữa hệ thống và mạng chuyển mạch | 5.3 "Mỗi đối tác bên ngoài đứng sau một lớp chuyển đổi riêng. Bộ giả lập, sandbox và kết nối thật thay được cho nhau bằng cấu hình"; 6.1 "[7] Kết nối ngân hàng ── TCP ── bộ giả lập mạng chuyển mạch và ngân hàng"; 6.2 TCP "Chỉ giữa service kết nối ngân hàng và bộ giả lập" |
| 3 | Ví và sổ cái | Thông báo | Published Language: thông báo chỉ nghe sự kiện theo lược đồ đã công bố | 6.1 "Kafka: mọi service phát và nghe sự kiện ──▶ [6] Thông báo"; 6.2 lược đồ sự kiện nằm trong repo, có phiên bản; 12.2 "Kafka với một loại sự kiện có lược đồ", service thông báo "nghe sự kiện" |
| 4 | Định danh (Keycloak) | Mọi ngữ cảnh khác | Open Host Service: định danh là dịch vụ mở cho mọi ngữ cảnh | 6.4 "Keycloak lo đăng nhập, SSO, OAuth2 và OIDC, vai trò và quyền"; 6.1 "[1] Cổng API ── Keycloak" |
| 5 | Kết nối ngân hàng | Điều phối thanh toán | Customer/Supplier | 6.1 sơ đồ: "[3] Điều phối thanh toán" nối "│ gRPC" tới "[7] Kết nối ngân hàng"; 6.1 bảng: điều phối thanh toán lo "Chuyển tiền liên ngân hàng" |

Hai điều cần nói rõ:

- Quan hệ 3: thiết kế mục 6.1 ghi mọi service đều phát sự kiện mà thông báo nghe. Sơ đồ chỉ vẽ cạnh từ Ví và sổ cái, nguồn sự kiện của luồng chặng 1 (thiết kế mục 12.2), để sơ đồ còn đọc được; các ngữ cảnh khác phát sự kiện cho thông báo theo cùng kiểu quan hệ.
- Quan hệ 5: thiết kế chỉ ghi lời gọi gRPC, không gọi tên kiểu quan hệ. Gọi nó là Customer/Supplier là cách đọc của người viết trang này: kết nối ngân hàng tồn tại để phục vụ điều phối thanh toán, nên nhu cầu của điều phối thanh toán quyết định giao diện của nó. Chủ dự án xác nhận hoặc sửa khi review.

Quan hệ có trong thiết kế nhưng chưa vẽ, vì thiết kế chưa quyết kiểu quan hệ: cổng API chuyển REST tới các service và chuyển GraphQL tới BFF (6.1); BFF gọi các service lõi qua gRPC (6.1); đối soát cuối ngày cần dữ liệu giao dịch, nhưng thiết kế chưa nói lấy từ ngữ cảnh nào và bằng cách nào (5.2, 5.3); chấm điểm rủi ro giao dịch (5.2 điểm 11) chưa có quan hệ nào với điều phối thanh toán hay sổ cái trong thiết kế. Các quan hệ này được thêm khi chặng của chúng được thiết kế.

## Các ngữ cảnh

| Ngữ cảnh | Service ở thiết kế mục 6.1 | Tên trong repo | Loại |
| --- | --- | --- | --- |
| Cổng và biên | [1] Cổng API; [5] BFF | `api-gateway`; BFF chưa có tên | hỗ trợ |
| Định danh | Keycloak, thành phần dùng sẵn (không đánh số ở 6.1) | chưa có | dùng sẵn |
| Ví và sổ cái | [2] Ví và sổ cái | `wallet-ledger` | lõi |
| Điều phối thanh toán | [3] Điều phối thanh toán | `payment-orchestration` | lõi |
| Cho vay | [4] Cho vay | `lending` | hỗ trợ |
| Thông báo | [6] Thông báo | `notification` | hỗ trợ |
| Kết nối ngân hàng | [7] Kết nối ngân hàng | `bank-connector` | hỗ trợ |
| Quản trị tenant, merchant và đối soát | [8] Quản trị tenant, merchant, đối soát | `tenant-admin` | hỗ trợ |
| Mở tài khoản, eKYC và rủi ro | [9] Mở tài khoản, eKYC, rủi ro, AI (gồm cả trợ lý AI) | `onboarding-risk` | hỗ trợ |

"Tên trong repo" là tên service đang dùng trong các `feature.yaml` của [docs/features](../features/README.md). Thiết kế mục 6.1 có chín service cộng Keycloak, còn bản đồ có chín ngữ cảnh, nên một ngữ cảnh gồm hai service: BFF được xếp vào Cổng và biên, vì nó chỉ gom dữ liệu cho các giao diện và gọi lõi qua gRPC (6.1), không giữ mô hình nghiệp vụ riêng. Cách xếp này là của người viết trang; thiết kế không gom service thành ngữ cảnh.

### Ba loại ngữ cảnh

- **Lõi** (core domain): phần nghiệp vụ mang giá trị chính của hệ thống, nơi đáng dồn công sức nhất (Evans, trang 40). Ở đây là Ví và sổ cái và Điều phối thanh toán: kiểu khó của miền ví trắng nhãn là "Độ chính xác: tiền không được mất hay nhân đôi" (thiết kế mục 4.2), và hai service này giữ tiền đúng: bút toán kép, chống ghi trùng, saga và bù trừ (6.1, 6.3). Độ sâu ở thiết kế mục 6.1 khớp với điều đó: "Sâu nhất" và "Sâu".
- **Hỗ trợ**: phần nghiệp vụ hệ thống cần và tự viết, nhưng không phải lý do tồn tại của hệ thống. Thông báo là ví dụ rõ nhất: nó chỉ nghe sự kiện mà sổ cái đã ghi xong; thông báo đến muộn hay phải gửi lại không làm sai số dư nào (thiết kế mục 12.2 đòi thông báo vẫn tới sau khi service thông báo tắt rồi bật lại), và độ sâu của nó là "Mỏng" (6.1).
- **Dùng sẵn**: thành phần lấy nguyên từ bên ngoài, không tự viết (thiết kế mục 6.1 "Thành phần dùng sẵn: Keycloak, Kafka, Axon Server, Redis, bộ Grafana"). Evans khuyên cân nhắc giải pháp có sẵn cho miền con chung, không mang nét riêng của dự án (generic subdomain, trang 41). Trong các thành phần dùng sẵn, chỉ Keycloak là một ngữ cảnh nghiệp vụ (định danh); các thành phần còn lại là hạ tầng.

"Lõi" ở bản đồ này khác "lõi Java" ở thiết kế mục 2.1 và [0003](09-decisions/0003-deep-java-core-thin-satellites.md). Lõi Java nói về độ sâu kỹ thuật và gồm cả cổng API; lõi ở đây nói về giá trị nghiệp vụ. Cổng API được làm sâu và có logic nghiệp vụ riêng (đối chiếu tenant, giới hạn tần suất theo tenant; [0006](09-decisions/0006-two-layer-api-gateway.md)), nhưng nó không giữ mô hình tiền, nên Cổng và biên là ngữ cảnh hỗ trợ. Việc xếp loại do kế hoạch chặng 0 đặt (Task 9 ghi "lõi" cho đúng hai ngữ cảnh trên) và chủ dự án xác nhận khi review.

## Liên quan

- [Bảng thuật ngữ](12-glossary.md): ngữ cảnh giới hạn, các kiểu quan hệ, tên service.
- [0002](09-decisions/0002-domain-white-label-wallet.md) miền nghiệp vụ; [0003](09-decisions/0003-deep-java-core-thin-satellites.md) độ sâu; [0006](09-decisions/0006-two-layer-api-gateway.md) cổng API; [0016](09-decisions/0016-tenant-by-subdomain-independent-identities.md) tenant và danh tính; [0012](09-decisions/0012-diagram-tooling.md) công cụ vẽ bản đồ này.
