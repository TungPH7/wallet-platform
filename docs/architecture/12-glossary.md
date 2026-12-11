---
title: "Bảng thuật ngữ"
---

Thuật ngữ của miền nghiệp vụ và của cách làm việc trong dự án, dùng thống nhất trong [PRD](../features/prd.md), [bản đồ miền nghiệp vụ](context-map.md), các [trang quyết định](09-decisions/README.md) và code.

Cách đọc:

- Bảng xếp theo cột "Thuật ngữ", so từng chữ cái theo bảng chữ cái tiếng Việt (a, ă, â, b, c, d, đ, e, ê, g, h, i, k, l, m, n, o, ô, ơ, p, q, r, s, t, u, ư, v, x, y), bỏ qua dấu thanh; từ ngắn hơn đứng trước từ dài hơn có cùng phần đầu.
- Cột "Tiếng Anh dùng trong code" ghi tên mà code sẽ dùng. "Đang dùng" là tên đã có trong repo (thư mục tính năng, `feature.yaml`, mẫu bản ghi); "đề xuất" là tên chưa có ở đâu, trang này đề xuất và code chặng sau có thể đổi khi có lý do, kèm sửa trang này. Thiết kế tổng chỉ gọi tên service, bảng và sự kiện bằng tiếng Việt, nên không có tên tiếng Anh nào lấy từ thiết kế. Thuật ngữ của DDD ghi tên gốc tiếng Anh và không thành tên trong code.
- Số mục trong ngoặc là mục của [thiết kế tổng](../../changes/00-overall/design.md).

| Thuật ngữ | Tiếng Anh dùng trong code | Định nghĩa |
| --- | --- | --- |
| bản đồ ngữ cảnh | context map (thuật ngữ DDD) | Sơ đồ chỉ ra các ngữ cảnh giới hạn của một hệ thống và kiểu quan hệ giữa từng cặp ngữ cảnh; của hệ thống này ở [bản đồ miền nghiệp vụ](context-map.md). |
| bên cung cấp và bên dùng | customer/supplier (thuật ngữ DDD) | Quan hệ giữa hai ngữ cảnh trong đó bên dùng (phía dưới, downstream) phụ thuộc bên cung cấp (phía trên, upstream), và nhu cầu của bên dùng được tính vào kế hoạch của bên cung cấp. |
| bộ giả lập | `simulator` (đề xuất) | Phần mềm đóng vai một đối tác bên ngoài (mạng chuyển mạch và ngân hàng, nhà cung cấp eKYC) và chủ động gây được lỗi: trễ, hết giờ, trả lời trùng, trả lời sai thứ tự, mất kết nối (6.1). |
| bù trừ | `Compensation` (đề xuất) | Bước làm ngược lại một bước đã xong của saga khi một bước sau nó lỗi, để luồng nhiều bên trở về trạng thái nhất quán (6.1). |
| bút toán | `LedgerEntry` (đề xuất) | Một dòng ghi nợ hoặc ghi có vào một tài khoản trong sổ cái; đã ghi thì không sửa, không xoá (12.2). |
| bút toán đảo | `ReversalEntry` (đề xuất) | Bút toán ghi ngược chiều một bút toán sai để triệt tiêu nó, thay cho việc sửa hay xoá bút toán đó (12.2). |
| bút toán kép | `LedgerTransaction` (đề xuất, tên của một bộ bút toán kép) | Cách ghi sổ mà mỗi giao dịch gồm các bút toán nợ và có với tổng nợ bằng tổng có (6.3). |
| chặng | `stage` (đang dùng: khoá `stage` trong `feature.yaml`, tên nhánh `stage-<n>/...`) | Một giai đoạn của lộ trình, đánh số 0 đến 7, mỗi chặng xây một phần như ghi ở bảng các chặng (11.1). |
| cho vay | `lending` (đang dùng: thư mục tính năng và tên service trong `feature.yaml`) | Năng lực hồ sơ vay, chấm điểm, giải ngân, lịch trả, tính lãi (5.2), do service cho vay viết bằng Java trên Oracle đảm nhận (6.1). |
| chuyển tiền nội bộ | `InternalTransfer` (đề xuất; thư mục tính năng `internal-transfer` đang dùng) | Chuyển tiền giữa hai ví trong cùng tenant, là một thao tác của riêng service ví và sổ cái trong một giao dịch cơ sở dữ liệu (5.2, 6.1). |
| cổng API | `api-gateway` (đang dùng trong `feature.yaml`) | Service đứng trước các service khác, xác thực token, nhận diện tenant, giới hạn tần suất và ngắt mạch, viết bằng Spring Cloud Gateway (6.1, [0006](09-decisions/0006-two-layer-api-gateway.md)). |
| dịch vụ mở | open host service (thuật ngữ DDD) | Giao thức mà một ngữ cảnh mở ra cho mọi ngữ cảnh cần tích hợp với nó cùng dùng, thay vì dựng một lớp dịch riêng cho từng bên. |
| điều phối thanh toán | `payment-orchestration` (đang dùng trong `feature.yaml`) | Service lõi lo các luồng có nhiều bên tham gia (chuyển tiền liên ngân hàng, QR) bằng saga và bù trừ, dùng event sourcing với Axon (6.1, 6.3). |
| định danh | `identity` (đề xuất, tên ngữ cảnh) | Ngữ cảnh lo đăng nhập, SSO, OAuth2 và OIDC, vai trò và quyền, do Keycloak đảm nhận (6.4). |
| đối soát | `reconciliation` (đang dùng: thư mục tính năng) | Việc đối chiếu cuối ngày các giao dịch đã ghi để tìm chỗ lệch, kèm báo cáo (5.2, 5.3). |
| đơn vị review | review unit (đang dùng: `changes/_templates/review-unit.md`, thư mục `changes/<chặng>/units/`) | Một phần việc đủ nhỏ để chủ dự án review trong một lần ngồi không quá 2 giờ, giao kèm bằng chứng, tài liệu đã cập nhật và câu hỏi tự kiểm (10.1). |
| eKYC | `ekyc` (đang dùng: thư mục tính năng `user-onboarding-ekyc`) | Định danh khách hàng bằng phương tiện điện tử khi mở tài khoản; trong dự án chỉ chạy trên dữ liệu giả (2.3, 5.2). |
| giữ tiền | `Hold` (đề xuất) | Tạm khoá một phần số dư của ví cho một giao dịch chưa xong, là một việc của sổ cái (5.2 điểm 3); chặng 1 chưa làm (12.2). |
| hạn mức | `Limit` (đề xuất) | Giới hạn do tenant cấu hình (5.2 điểm 1) và sổ cái áp dụng (5.2 điểm 3); loại và giá trị hạn mức thiết kế chưa quyết, chặng 1 chưa làm (12.2). |
| kết nối ngân hàng | `bank-connector` (đang dùng trong `feature.yaml`) | Service Go nói chuyện với bộ giả lập mạng chuyển mạch và ngân hàng qua TCP, là lớp chống nhiễm giữa hệ thống và mạng chuyển mạch (6.1, [bản đồ](context-map.md)). |
| khoá chống trùng | `IdempotencyKey` (đề xuất) | Khoá do bên gọi cấp cho mỗi lệnh ghi tiền, để cùng một lệnh gửi lại nhiều lần chỉ được ghi một lần; khoá này gồm mã tenant (6.3, 6.4, 6.6). |
| lát | `slice` (đề xuất) | Nhóm service chạy cùng nhau trên máy khi làm việc, bật bằng một lệnh, với mức hướng dẫn khoảng 8 GB RAM cho container (3, 7.1, [0004](09-decisions/0004-local-slices-and-on-demand-aws.md)). |
| lớp chống nhiễm | anticorruption layer (thuật ngữ DDD) | Lớp mà ngữ cảnh phía dưới dựng để dịch mô hình của hệ thống bên ngoài sang mô hình của mình, để mô hình bên ngoài không lan vào trong. |
| mã trace | `traceId` (đề xuất) | Mã gắn với một yêu cầu, đi cùng yêu cầu qua mọi service kể cả qua Kafka, để ghép log và trace của yêu cầu đó (6.6). |
| mạng chuyển mạch | `SwitchingNetwork` (đề xuất) | Mạng trung gian chuyển lệnh thanh toán giữa các ngân hàng, ngoài đời là Napas; dự án không kết nối thật, chỉ có bộ giả lập (2.2, 5.2). |
| merchant | `Merchant` (đề xuất) | Cửa hàng nhận thanh toán, thuộc một tenant, dùng cổng merchant (5.1). |
| miền lõi | core domain (thuật ngữ DDD) | Phần nghiệp vụ mang giá trị chính của hệ thống và được làm sâu nhất; ở đây là ví và sổ cái cùng điều phối thanh toán ([bản đồ](context-map.md)). |
| mở tài khoản, eKYC và rủi ro | `onboarding-risk` (đang dùng trong `feature.yaml`) | Service Python lo luồng eKYC, chấm điểm gian lận và tín dụng, và trợ lý AI cho nhân viên vận hành (5.2, 6.1). |
| nấc | `RolloutLevel` (đề xuất) | Một trong ba mức đưa nền tảng vào dùng thật, từ chạy với bộ giả lập (nấc 1) tới ví có số dư thật do tenant có giấy phép vận hành (nấc 3) (5.3). |
| ngôn ngữ đã công bố | published language (thuật ngữ DDD) | Ngôn ngữ trao đổi có tài liệu mà các ngữ cảnh dùng chung để truyền thông tin, mỗi bên dịch vào và ra khi cần; ở đây là lược đồ sự kiện có phiên bản (6.2). |
| ngữ cảnh giới hạn | bounded context (thuật ngữ DDD) | Ranh giới mà bên trong nó một mô hình nghiệp vụ được định nghĩa và áp dụng, nên mỗi thuật ngữ chỉ có một nghĩa. |
| người dùng ví | `WalletUser` (đề xuất) | Khách hàng cuối của một tenant, dùng ứng dụng ví trên web; cùng một người ở hai tenant là hai tài khoản không liên quan (5.1, 6.4). |
| outbox | `outbox` (đề xuất, tên bảng) | Mẫu ghi sự kiện vào một bảng trong cùng giao dịch cơ sở dữ liệu với thay đổi sinh ra nó rồi mới đưa ra Kafka, để sự kiện nguyên tử với giao dịch (6.2). |
| quản trị tenant, merchant và đối soát | `tenant-admin` (đang dùng trong `feature.yaml`) | Service .NET mở tenant, cấu hình phí, quản lý merchant và làm báo cáo đối soát (6.1). |
| saga | `Saga` (đề xuất) | Luồng nhiều bước qua nhiều service, mỗi bước là một giao dịch riêng và lỗi giữa chừng thì chạy các bước bù trừ; dùng cho luồng có nhiều bên, không dùng cho chuyển tiền nội bộ (6.1). |
| sổ cái | `Ledger` (đề xuất; service `wallet-ledger` đang dùng) | Nơi ghi mọi bút toán của các ví theo cách bút toán kép, chỉ ghi thêm, dùng ACID thuần trên PostgreSQL (6.3, 12.2). |
| tenant | `Tenant` (đề xuất) | Công ty fintech vận hành một thương hiệu ví riêng trên nền tảng, được xác định từ tên miền con của yêu cầu ([0002](09-decisions/0002-domain-white-label-wallet.md), [0016](09-decisions/0016-tenant-by-subdomain-independent-identities.md)). |
| thông báo | `notification` (đang dùng trong `feature.yaml`) | Service NestJS nghe sự kiện Kafka, lưu thông báo và gửi tới người dùng, thử lại khi lỗi (6.1). |
| ví | `Wallet` (đề xuất) | Tài khoản giữ số dư của một người dùng ví trong một tenant; số dư chỉ là số liệu thử (2.3, 5.2). |

Nguồn của các thuật ngữ DDD (ngữ cảnh giới hạn, bản đồ ngữ cảnh, bên cung cấp và bên dùng, lớp chống nhiễm, dịch vụ mở, ngôn ngữ đã công bố, miền lõi): Eric Evans, *Domain-Driven Design Reference* (2015), <https://www.domainlanguage.com/wp-content/uploads/2016/05/DDD_Reference_2015-03.pdf>, mục "Definitions" và các trang 28 đến 41; đọc ngày 2026-12-12. Giải thích chi tiết hơn và cách các quan hệ này áp vào hệ thống nằm ở [bản đồ miền nghiệp vụ](context-map.md); công cụ vẽ bản đồ ở [0012](09-decisions/0012-diagram-tooling.md).
