---
title: "0018. Mô hình tenant trong Keycloak: mỗi tenant một realm"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 12. Trang là đề xuất dựa trên tài liệu đã đọc; chưa có lần chạy thử nào trên Keycloak, nên phương án được chọn chưa được kiểm chứng.

## Context and Problem Statement

Keycloak lo đăng nhập, SSO, OAuth2 và OIDC, vai trò và quyền. Thiết kế tổng mục 6.4 để người xây chọn ở chặng 1 mô hình tenant trong Keycloak, "một realm dùng tính năng tổ chức, hay mỗi tenant một realm", sau khi tra tài liệu; mục 14 cũng ghi việc này. Mô hình được chọn phải thoả hai điều của [0016](0016-tenant-by-subdomain-independent-identities.md): tenant xác định từ tên miền con của yêu cầu và phải khớp với tenant trong token, không khớp thì từ chối; danh tính người dùng độc lập giữa các tenant, cùng một người ở hai tenant là hai tài khoản không liên quan.

Chặng 1 cần (thiết kế mục 12.2): Keycloak với một tenant và hai người dùng nạp sẵn; cổng API xác thực token và nhận diện tenant. PRD còn cần một tenant thứ hai để kiểm cô lập tenant (IT-11 trong [prd.md](../../features/prd.md)). Tenant và người dùng được nạp bằng dữ liệu mẫu, không viết cứng trong code (thiết kế mục 2.3 điều 5, mục 6.1). Mở tenant mới bằng giao diện quản trị thuộc chặng 6 (thiết kế mục 11.1).

## Decision Drivers

1. Cùng một địa chỉ email đăng ký ở hai tenant tạo ra hai tài khoản riêng, đổi mật khẩu ở tenant này không ảnh hưởng tenant kia ([0016](0016-tenant-by-subdomain-independent-identities.md)).
2. Cổng API lấy được tenant từ token theo cách không giả mạo được, để đối chiếu với tên miền con; token của tenant A gửi tới tên miền con của tenant B bị từ chối.
3. Tính năng dùng phải ở trạng thái được hỗ trợ trong bản Keycloak hiện hành, không phải preview hay experimental.
4. Mỗi tenant có thương hiệu riêng, kể cả trang đăng nhập (thiết kế mục 5, 6.4).
5. Mở thêm một tenant làm được bằng dữ liệu hoặc API, không sửa code (thiết kế mục 2.3 điều 5).

## Considered Options

- Mỗi tenant một realm
- Một realm cho mọi tenant, mỗi tenant là một tổ chức (tính năng Organizations)

Đây là hai cách mà tài liệu Keycloak đã đọc tự nêu: trang tạo realm khuyên cân nhắc mức cô lập cần có khi chia realm, và trang Organizations ghi tính năng này "enables multi-tenancy within a realm". Trong các trang đã đọc không có phương án thứ ba được trình bày như một cách làm đa tenant.

## Decision Outcome

Chosen option: "Mỗi tenant một realm", because realm là đơn vị cô lập người dùng của Keycloak nên yếu tố 1 được thoả mà không cần cấu hình gì thêm, và mỗi realm là một OIDC issuer riêng nên cổng API nhận diện tenant bằng chính chữ ký và issuer của token (yếu tố 2).

Đây là đề xuất, chủ dự án chấp nhận hoặc bác. Hai điều dưới đây là suy ra từ tài liệu, chưa chạy thử; mục Confirmation ghi cách chặng 1 kiểm chúng.

- Yếu tố 1: tài liệu Organizations ghi "An organization member is basically a realm user but with a link to one or more organizations". Với một realm chung, người dùng là người dùng của realm, nên cùng một email ở hai tenant đụng nhau ở mức realm, trừ khi bật "Duplicate emails" và đặt tên đăng nhập riêng theo tenant. Mỗi tenant một realm thì hai tài khoản nằm ở hai realm, và trang master realm ghi "Realms are isolated from one another and can only manage and authenticate the users that they control".
- Yếu tố 2: điểm cuối của mỗi realm nằm dưới `/realms/{realm-name}/`, và OIDC Discovery 1.0 đòi giá trị `issuer` trùng với địa chỉ issuer dùng để lấy cấu hình. Cổng API giữ một danh sách issuer tin cậy, mỗi tenant một issuer, và đối chiếu issuer của token với tenant suy ra từ tên miền con. Spring Security có sẵn cách này cho resource server phản ứng (`JwtIssuerReactiveAuthenticationManagerResolver.fromTrustedIssuers`), và tài liệu của nó nhắc không được tin mọi issuer, phải có danh sách cho phép.

Loại "Một realm, mỗi tenant một tổ chức", vì: (a) yếu tố 1 không tự có, phải bật trùng email và tự đặt quy ước tên đăng nhập theo tenant; (b) tenant trong token nằm ở claim `organization`, chỉ có khi client xin scope `organization`; khi người dùng thuộc nhiều tổ chức thì scope `organization` bắt họ chọn tổ chức lúc đăng nhập, nghĩa là cổng phải tự kiểm thêm một claim thay vì dựa vào issuer; (c) tính năng được viết cho trường hợp B2B: trang giới thiệu nói về "customer or business partner", và tên miền của tổ chức dùng để nhận ra thành viên theo tên miền email, trong khi người dùng ví là khách hàng cá nhân với email bất kỳ.

Trạng thái của Organizations không phải lý do loại: trang Features của Keycloak xếp `organization:v1` ("Organization support within realms") vào nhóm Supported features, bật sẵn.

Phạm vi của trang: chỉ người dùng ví của tenant. Nhân viên của tenant và người vận hành nền tảng (thiết kế mục 5.1) có giao diện từ chặng 6, và nằm ở realm nào thì quyết khi đó.

### Consequences

- Good, because tài khoản của hai tenant nằm ở hai realm, không có cách nào lẫn nhau do cấu hình sai trùng email hay tên đăng nhập.
- Good, because token của tenant này không qua được kiểm tra issuer của tenant kia; cổng không phải tin một claim tự khai.
- Good, because mỗi realm có giao diện đăng nhập riêng: trang Themes ghi giao diện được chọn "For a given realm".
- Bad, because mỗi tenant cần cấu hình lại client, vai trò, giao diện trong realm của nó; mở tenant mới là tạo realm qua Admin API, việc của chặng 6. Ở chặng 1, mỗi realm được nạp từ một file cấu hình trong repo.
- Bad, because cổng API phải biết danh sách issuer tin cậy và cập nhật khi thêm tenant; thêm tenant mà quên cổng thì tenant đó không đăng nhập được.
- Bad, because số realm lớn có thể ảnh hưởng hiệu năng và giao diện quản trị của Keycloak; tài liệu chính thức đã đọc không nêu giới hạn số realm, nên điều này chưa xác nhận. Dự án chỉ có vài tenant thử.
- Đổi sau này: chuyển từ nhiều realm sang một realm có tổ chức là chuyển người dùng giữa các realm và đổi cách cổng đọc tenant (từ issuer sang claim `organization`). Làm trước khi có dữ liệu thật thì chi phí nằm ở cấu hình và test của cổng; sau chặng 5, khi có luồng mở tài khoản, thì phải chuyển cả người dùng.

### Confirmation

Điểm đầu dưới đây có test từ đơn vị 05b của chặng 1: `realmsIsolateUsersWithTheSameEmail` trong `deploy/test/seed-identity.test.ts`. Token của issuer lạ bị sổ cái từ chối: `tokenFromUntrustedIssuerIs401` trong `LedgerSecurityTest` (đơn vị 09). Phần của cổng API: `tokenOfOtherTenantIsRejected_IT10` và `untrustedIssuerIsRejected` trong `ApiGatewayTest` (đơn vị 12). Chặng 1 kiểm bằng các test sau, chạy với Keycloak thật trong container:

- Trong test tích hợp, nạp hai realm từ file cấu hình (realm của tenant nạp sẵn và realm của tenant thứ hai; tenant thứ hai là dữ liệu của test hay được nạp sẵn là câu hỏi cho chủ dự án ở [PRD](../../features/prd.md), mục Thiết kế chưa quyết), mỗi realm có một người dùng cùng địa chỉ email; Admin API trả về hai người dùng khác `id`, và đăng nhập ở realm này bằng mật khẩu của realm kia thất bại.
- Test của cổng API: token lấy từ realm của tenant A, gửi tới tên miền con của tenant A thì qua; gửi tới tên miền con của tenant B thì bị từ chối; token của một issuer không có trong danh sách tin cậy bị từ chối.
- Các test này nằm trong CI cùng tiêu chí của chặng 1 (thiết kế mục 12.2, PRD IT-11).

Nếu một trong ba điều trên không làm được với mỗi tenant một realm, dừng và báo chủ dự án trước khi chọn phương án khác. (Từ ngày 2026-12-26: agent làm task báo phiên điều phối, và phiên điều phối quyết rồi ghi lại, [0027](0027-build-all-stages-before-owner-review.md).)

## Pros and Cons of the Options

### Mỗi tenant một realm

- Good, because realm là đơn vị cô lập người dùng; trang tạo realm khuyên chia realm theo mức cô lập cần có ("a realm for the employees of your company and a separate realm for your customers").
- Good, because mỗi realm là một issuer OIDC riêng; cổng nhận diện tenant từ issuer, khớp với cách Spring Security làm resource server nhiều tenant.
- Good, because giao diện đăng nhập, chính sách mật khẩu, khoá ký token riêng theo tenant.
- Bad, because cấu hình lặp lại ở mỗi realm; mở tenant mới là tạo realm.
- Bad, because danh sách issuer ở cổng phải đồng bộ với danh sách tenant.

### Một realm, mỗi tenant một tổ chức (Organizations)

- Good, because được hỗ trợ chính thức và bật sẵn (`organization:v1` trong Supported features của Keycloak 26.8.2).
- Good, because một realm, một bộ client và cấu hình; thêm tenant là thêm một tổ chức.
- Good, because claim `organization` cho biết người dùng là thành viên tổ chức nào (ví dụ của tài liệu: một đối tượng có khoá `testcorp`), kèm mã và thuộc tính của tổ chức khi bật trong mapper; tài liệu ghi resource server dùng được claim này từ access token.
- Bad, because thành viên tổ chức là người dùng của realm, nên danh tính độc lập giữa tenant không tự có.
- Bad, because tenant trong token phụ thuộc scope `organization` mà client xin, và người dùng có thể thuộc nhiều tổ chức; cổng phải kiểm thêm claim này.
- Bad, because khi realm có tổ chức, luồng đăng nhập trình duyệt mặc định chuyển sang đăng nhập hỏi danh tính trước (identity-first), dựa trên tên miền email; với khách hàng cá nhân, phần này không có tác dụng.

## More Information

Nguồn, đọc ngày 2026-12-12:

- Bản Keycloak hiện hành: 26.8.2, phát hành ngày 2026-11-05 (<https://github.com/keycloak/keycloak/releases/tag/26.8.2>); tài liệu trên keycloak.org ghi phiên bản 26.8.2.
- Trang Features: <https://www.keycloak.org/server/features>. `organization:v1`, "Organization support within realms", nằm trong Supported features.
- Organizations, Server Administration Guide 26.8.2: <https://www.keycloak.org/docs/latest/server_admin/index.html#_managing_organizations>. Đọc từ mã nguồn tài liệu ở tag 26.8.2 vì trang HTML quá dài để đọc hết: `docs/documentation/server_admin/topics/organizations/` trong <https://github.com/keycloak/keycloak/tree/26.8.2>. Các câu đã dẫn: `intro.adoc` ("When integrating with a third party like a customer or business partner...", "It enables multi-tenancy within a realm..."); `managing-members.adoc` ("An organization member is basically a realm user but with a link to one or more organizations"); `mapping-organization-claims.adoc` (scope `organization`, `organization:<alias>`, `organization:*`; "if a member of multiple organizations, the user will be prompted to select an organization"; mã và thuộc tính không có trong claim theo mặc định); `managing-domains.adoc` (tên miền của tổ chức dùng để khớp email của người dùng); `authenticating-members.adoc` ("it defaults to an identity-first login").
- Realm: `docs/documentation/server_admin/topics/realms/proc-creating-a-realm.adoc` ("consider the kind of isolation you want to have for your users and applications"), `master.adoc` ("Realms are isolated from one another and can only manage and authenticate the users that they control"), `themes.adoc` ("For a given realm, you can change the appearance of any UI") ở cùng tag 26.8.2.
- Chữ trợ giúp của giao diện quản trị ở tag 26.8.2 (`js/apps/admin-ui/maven-resources/theme/keycloak.v2/admin/messages/messages_en.properties`): "Duplicate emails": "Allow multiple users to have the same email address."
- Điểm cuối theo realm: <https://www.keycloak.org/securing-apps/oidc-layers> (`/realms/{realm-name}/.well-known/openid-configuration`, `/realms/{realm-name}/protocol/openid-connect/auth`).
- OpenID Connect Discovery 1.0: <https://openid.net/specs/openid-connect-discovery-1_0.html>, mục 4 và 4.3 ("The issuer value returned MUST be identical to the Issuer URL").
- Spring Security 7.2.0, resource server nhiều tenant (phản ứng): <https://docs.spring.io/spring-security/reference/reactive/oauth2/resource-server/multitenancy.html> ("A resource server is considered multi-tenant when there are multiple strategies for verifying a bearer token, keyed by some tenant identifier"; `JwtIssuerReactiveAuthenticationManagerResolver.fromTrustedIssuers`; "It would be unsafe to simply take any issuer...").
- Không tìm thấy trong tài liệu chính thức đã đọc một giới hạn về số realm. Các bài trên diễn đàn cộng đồng Keycloak có nói về hiệu năng với hàng trăm realm, nhưng đó không phải nguồn chính thức nên trang này không dựa vào chúng.
- Quyết định liên quan: [0016](0016-tenant-by-subdomain-independent-identities.md) (tenant theo tên miền con), [0006](0006-two-layer-api-gateway.md) (cổng API), [0019](0019-ui-login-through-nextjs-server.md) (đường đăng nhập của giao diện).
- Thiết kế tổng mục 6.4, 12.2, 14: [design.md](../../../changes/00-overall/design.md).
