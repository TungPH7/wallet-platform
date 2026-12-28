---
title: "Multi-tenant (đa tenant)"
type: topic
group: architecture
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Multi tenant"
---

## Câu hỏi tự kiểm

1. Ba cách chia dữ liệu của nhiều tenant là gì? Mỗi cách trả giá bằng điều gì?
2. Service lấy tenant từ `iss` của token. Vì sao không lấy từ một header hay một tham số?
3. `iss` là chữ do người gửi token viết ra. Vì sao vẫn tin được, và tin từ lúc nào?
4. Token do `beta` ký, nhưng ghi `iss` là `alpha`. Bước nào từ chối nó?
5. Cổng API đã so tên miền với token. Vì sao sổ cái vẫn tự kiểm token?
6. Hai tenant có ví cùng số `0000000001`. Quên lọc tenant ở một câu truy vấn thì chuyện gì xảy ra, và test nào thấy?
7. Hỏi ví của tenant khác thì trả 404. Vì sao không trả 403?

## Multi-tenant là gì

Một **tenant** là một khách hàng của nền tảng. Ở dự án này, mỗi tenant là một công ty có thương hiệu ví riêng. Multi-tenant nghĩa là mọi tenant dùng chung một hệ thống đang chạy, và không tenant nào thấy dữ liệu của tenant khác.

Dùng chung thì rẻ và chỉ phải vận hành một hệ thống. Cái giá: một lỗi lọc dữ liệu là dữ liệu của công ty này hiện ra ở công ty kia.

Có ba cách chia dữ liệu:

| Cách | Cô lập bằng | Cái giá |
| --- | --- | --- |
| Mỗi tenant một cơ sở dữ liệu | Kết nối riêng | Nhiều thứ phải vận hành, migration chạy nhiều lần |
| Mỗi tenant một lược đồ | Tên lược đồ | Migration vẫn chạy nhiều lần |
| Chung bảng, có cột tenant | Điều kiện trong từng câu truy vấn | Quên điều kiện là lộ dữ liệu |

Sổ cái dùng cách thứ ba: mọi bảng có `tenant_id`, và mọi khoá duy nhất về nghiệp vụ, như số ví hay khoá chống trùng, bắt đầu bằng nó. Khoá chính và `event_id` của outbox thì không: chúng là UUID ngẫu nhiên. Chặng 2 so các cách trong một trang quyết định và thêm Row-Level Security của PostgreSQL, để cơ sở dữ liệu chặn cả khi mã quên lọc.

## Một yêu cầu thuộc tenant nào

Có hai nguồn, và cả hai phải khớp nhau ([0016](../../architecture/09-decisions/0016-tenant-by-subdomain-independent-identities.md)):

| Nguồn | Nơi đọc | Trạng thái |
| --- | --- | --- |
| Tên miền con, ví dụ `alpha.localhost` | Cổng API | Cổng đã làm |
| `iss` trong access token | Mọi service | Cổng, sổ cái và service thông báo đã làm |

Cổng API so hai nguồn, khác nhau thì trả 403 `TENANT_MISMATCH` ([API gateway](api-gateway.md)). Sổ cái và service thông báo chỉ thấy token, không có tên miền để so, nên không bao giờ trả mã đó.

Service không nhận tenant từ header, tham số hay cookie, vì ai cũng tự viết được chúng.

## Từ token ra tenant

Mỗi tenant là một realm của Keycloak, có khoá ký và issuer riêng ([0018](../../architecture/09-decisions/0018-keycloak-realm-per-tenant.md)). Cổng và sổ cái dùng chung mã cho ba bước đầu; service thông báo làm cùng các bước bằng TypeScript:

1. Đọc `iss` khi chưa tin gì. Tìm tenant có đúng `issuer` đó trong file tenant. Không có thì trả 401 và không gọi đâu cả.
2. Lấy khoá công khai của **tenant đó**, ở `issuerInternalUrl` ghi trong file tenant.
3. Kiểm chữ ký, rồi kiểm `aud`, `exp`, loại token, `sub`.
4. Ở sổ cái: tạo `CallerContext(tenantId, subject)`. Controller nhận nó làm tham số. Service thông báo làm tương tự với `Caller`. Cổng chỉ giữ tenant, để so với tên miền.

`iss` ở bước 1 chỉ dùng để chọn khoá. Nó đáng tin từ bước 3: chỉ realm của `alpha` có khoá ký ra chữ ký mà khoá công khai của `alpha` nhận. Token do `beta` ký mà ghi `iss` là `alpha` thì hỏng ở chữ ký.

Hai địa chỉ của một realm khác nhau: `issuer` là địa chỉ mà trình duyệt thấy và nằm trong token; `issuerInternalUrl` là đường service đi tới Keycloak. Service so `iss` với địa chỉ thứ nhất và tải khoá ở địa chỉ thứ hai.

| Thứ | Ở đâu |
| --- | --- |
| Luật của token | [TokenRules](../../../libs/java/platform-support/src/main/java/dev/walletplatform/support/identity/TokenRules.java) |
| Chọn tenant theo `iss` | [TenantTokens](../../../libs/java/platform-support/src/main/java/dev/walletplatform/support/identity/TenantTokens.java) cho sổ cái, [ReactiveTenantTokens](../../../libs/java/platform-support/src/main/java/dev/walletplatform/support/identity/ReactiveTenantTokens.java) cho cổng |
| Tải và giữ khoá | [TenantKeys](../../../libs/java/platform-support/src/main/java/dev/walletplatform/support/identity/TenantKeys.java) |
| Ba việc trên, ở service thông báo | [access-tokens.ts](../../../services/notification/src/auth/access-tokens.ts) |
| Đường dẫn nào cần token, ở sổ cái | [SecurityConfiguration](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/security/SecurityConfiguration.java) |
| Danh sách tenant | [TenantDirectory](../../../libs/java/platform-support/src/main/java/dev/walletplatform/support/tenants/TenantDirectory.java), và bản TypeScript [tenants.ts](../../../libs/ts/platform-support/src/tenants.ts), đọc [tenants.local.yaml](../../../deploy/tenants/tenants.local.yaml) |

Mỗi tenant có bộ khoá, bộ đệm và khoảng nghỉ sau lỗi riêng. Vì vậy Keycloak treo ở realm của tenant này không làm hỏng yêu cầu của tenant kia.

Luật đầy đủ, bộ đệm khoá và câu trả lời khi Keycloak chậm: [0031](../../architecture/09-decisions/0031-access-token-checks.md).

## Vì sao service tự kiểm token

Cổng API kiểm trước, nhưng sổ cái không dựa vào điều đó. Ai vào được mạng nội bộ mà không qua cổng, hoặc khi cổng cấu hình sai, thì vẫn phải có token đúng. Cổng lo phần mà chỉ nó thấy: tên miền của yêu cầu.

## Lọc theo tenant ở mọi truy vấn

Biết đúng tenant mà quên lọc thì vẫn lộ dữ liệu. Hai điều giữ việc này:

- **Mọi phương thức đọc nhận `tenantId`**, như trong [LedgerQueries](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/transfer/LedgerQueries.java).
- **Một test gọi mọi phương thức đọc**, [TenantIsolationTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/security/TenantIsolationTest.java). Nó tự tìm mọi lớp của service được nối với cơ sở dữ liệu, dù chú thích là gì, và gọi mọi phương thức không `private` của chúng, nên phương thức thêm sau cũng bị kiểm. Ba lớp được miễn đích danh trong test, ví dụ lớp ghi bút toán, vì nó có test riêng. Mỗi phương thức được gọi hai lần: với tenant chủ của hàng thì phải thấy hàng, với tenant kia thì không được thấy.

Dữ liệu của test cố ý trùng: cả hai tenant có người dùng `an`, cùng số ví, cùng khoá chống trùng. Dữ liệu không trùng thì câu truy vấn quên lọc vẫn cho kết quả đúng, và test qua nhầm.

Service thông báo có một phương thức đọc, `listForRecipient`, nhận cả tenant lẫn người nhận. `doesNotReturnOtherTenantsNotifications` lưu thông báo cho cùng một `sub` ở hai tenant và kiểm mỗi bên chỉ thấy phần của mình.

Hàng của tenant khác được trả lời giống hàng không tồn tại, 404. Trả 403 là xác nhận hàng đó có thật.

## Thêm một tenant

Hiện tại: thêm một mục vào file tenant, một file realm, rồi khởi động lại service. Mã không đổi. Mở tenant bằng giao diện quản trị thuộc chặng 6.

## Nguồn

Đọc ngày 2026-12-27:

- Resource server nhiều tenant, servlet: <https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/multitenancy.html>. Trang này gọi issuer là một cách phân biệt tenant, và nhắc phải có danh sách issuer tin cậy.
- Kiểm token: <https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html>.
- Kiểm `iss`, `aud` và loại token: [RFC 8725](https://www.rfc-editor.org/rfc/rfc8725), mục 3.8, 3.9 và 3.12.
