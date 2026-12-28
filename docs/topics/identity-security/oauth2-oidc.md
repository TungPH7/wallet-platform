---
title: "OAuth 2.0 và OpenID Connect"
type: topic
group: identity-security
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "OAuth2/OIDC"
---

## Câu hỏi tự kiểm

1. OAuth 2.0 trả lời câu hỏi nào, OpenID Connect thêm câu trả lời nào?
2. Ở dự án này, thành phần nào giữ vai client, resource server, authorization server?
3. Access token, ID token, refresh token: mỗi loại gửi cho ai? Gửi ID token tới API thì sao?
4. Vì sao Keycloak trả về một mã (`code`) rồi mới đổi mã lấy token, không trả thẳng token?
5. PKCE chặn kiểu tấn công nào?
6. Cổng kiểm được token mà không hỏi Keycloak ở từng yêu cầu. Nhờ đâu, và cái giá là gì?
7. Khi nào trả 401, khi nào trả 403? Vì sao Keycloak ngừng thì không trả 401?
8. Khoá ký của realm vừa đổi. Service biết bằng cách nào?

## Hai chuẩn, hai câu hỏi

**OAuth 2.0** trả lời: ứng dụng này có được gọi API thay cho người dùng không? Kết quả là một **access token**. Ứng dụng không bao giờ thấy mật khẩu.

**OpenID Connect (OIDC)** là một lớp mỏng đặt trên OAuth 2.0, trả lời thêm: người vừa đăng nhập là ai? Kết quả là một **ID token**.

| Vai trong OAuth 2.0 | Ở dự án này |
| --- | --- |
| Resource owner: chủ của dữ liệu | Người dùng ví |
| Client: ứng dụng gọi API thay người dùng | Phía server của ứng dụng ví Next.js ([0019](../../architecture/09-decisions/0019-ui-login-through-nextjs-server.md)), xây ở phần sau của chặng 1 |
| Authorization server: đăng nhập, cấp token | Keycloak, mỗi tenant một realm ([0018](../../architecture/09-decisions/0018-keycloak-realm-per-tenant.md)) |
| Resource server: giữ API, nhận token | [api-gateway](../../../services/api-gateway/README.md), [wallet-ledger](../../../services/wallet-ledger/README.md) và [notification](../../../services/notification/README.md) |

## Ba loại token

| Token | Gửi cho | Dùng để |
| --- | --- | --- |
| Access token | API | Gọi API; sống vài phút |
| ID token | Client | Biết ai vừa đăng nhập |
| Refresh token | Chỉ Keycloak | Lấy access token mới mà không phải đăng nhập lại |

Keycloak ký ID token và access token bằng cùng khoá, nên chữ ký không phân biệt được hai loại. Service so thêm claim `typ`: chỉ `Bearer` được nhận. Test `otherTokensOfASignInAreRejected` gửi ID token và refresh token tới cổng và nhận 401.

## Luồng authorization code

1. Ứng dụng chuyển trình duyệt tới trang đăng nhập của Keycloak.
2. Người dùng nhập mật khẩu ở Keycloak.
3. Keycloak chuyển trình duyệt về ứng dụng, kèm một `code` dùng một lần.
4. Phía server của ứng dụng gửi `code` và bí mật của client thẳng tới Keycloak, nhận về các token.

Bước 3 đi qua địa chỉ trang web, chỗ dễ lộ: lịch sử trình duyệt, log. Vì vậy ở đó chỉ có `code`. Token đi ở bước 4, thẳng giữa hai máy chủ.

**PKCE** bảo vệ trường hợp `code` bị lấy trộm. Ở bước 1 ứng dụng tạo một chuỗi ngẫu nhiên và chỉ gửi mã băm của nó. Ở bước 4 ứng dụng gửi chuỗi gốc; Keycloak băm lại và so. Kẻ chỉ có `code` không có chuỗi gốc.

RFC 9700 bắt buộc PKCE với client công khai và khuyên dùng với client có bí mật; nó cũng cấm luồng gửi mật khẩu qua ứng dụng. File realm của dự án đòi PKCE `S256` ở client của ứng dụng ví, và tắt luồng implicit lẫn luồng mật khẩu ở mọi client.

## Kiểm một access token

Access token của Keycloak là một JWT có chữ ký. Service có khoá công khai của realm thì tự kiểm được, không phải hỏi Keycloak ở từng yêu cầu:

| Kiểm | Chặn |
| --- | --- |
| Chữ ký, đúng khoá của đúng realm, chỉ RS256 | Token bịa, token tự chọn thuật toán |
| `iss` là một tenant đã biết | Token của nơi cấp lạ |
| `aud` có tên API này | Token cấp cho ứng dụng khác |
| `exp`, `nbf` | Token hết hạn, chưa tới hạn |
| `typ` trong claim là `Bearer` | ID token, refresh token |
| `typ` trong header là `JWT` hoặc không có | Loại JWT khác, như `logout+jwt` |

Cái giá: token đã cấp dùng được tới khi hết hạn, kể cả khi người dùng vừa bị khoá. Token sống ngắn để giảm khoảng đó.

Cổng và sổ cái dùng chung một bộ luật, [TokenRules](../../../libs/java/platform-support/src/main/java/dev/walletplatform/support/identity/TokenRules.java). Service thông báo viết bằng TypeScript nên có bản riêng, [access-tokens.ts](../../../services/notification/src/auth/access-tokens.ts), áp cùng bảng luật và lặp lại phần lớn test của bản Java. Luật đầy đủ, lý do, và những chỗ hai bản vẫn khác nhau: [0031](../../architecture/09-decisions/0031-access-token-checks.md).

## Khoá công khai của realm

Mỗi realm công bố khoá ở `/realms/<tenant>/protocol/openid-connect/certs`. Mỗi khoá có tên `kid`, và token ghi `kid` của khoá đã ký nó. [TenantKeys](../../../libs/java/platform-support/src/main/java/dev/walletplatform/support/identity/TenantKeys.java) giữ khoá 5 phút. Gặp `kid` lạ thì nó tải lại, vì realm có thể vừa đổi khoá, nhưng không quá một lần trong 10 giây: ai cũng gửi được `kid` bịa.

Realm có hai địa chỉ. `issuer` là địa chỉ trình duyệt thấy, nằm trong token. `issuerInternalUrl` là đường service đi tới Keycloak, dùng để tải khoá.

## 401, 403, 503

| Mã | Nghĩa | Bên gọi nên |
| --- | --- | --- |
| 401 `UNAUTHENTICATED` | Không có token, hoặc token không được nhận | Lấy token mới |
| 403 `TENANT_MISMATCH` | Token tốt, nhưng của tenant khác | Dừng; token mới cũng vậy |
| 503 `DEPENDENCY_TIMEOUT`, `UPSTREAM_UNAVAILABLE` | Chưa kiểm được token vì không tải được khoá | Thử lại sau |

Trả 401 khi Keycloak ngừng thì ứng dụng sẽ đi lấy token mới, đúng ở nơi đang hỏng.

Header `WWW-Authenticate` đi kèm 401. Không gửi token thì nó chỉ ghi `Bearer`; token bị từ chối thì thêm `error="invalid_token"`. Nó không nói token sai ở đâu.

Sau khi Keycloak khoẻ lại, tenant đó còn có thể nhận 503 trong tối đa 5 giây, vì cổng và sổ cái để yên Keycloak một lúc sau mỗi lần tải khoá hỏng. Service thông báo thì gọi lại ngay ở yêu cầu sau ([0031](../../architecture/09-decisions/0031-access-token-checks.md#service-viết-bằng-nestjs)).

## Nguồn

Đọc ngày 2026-12-28:

- Các vai: [RFC 6749](https://www.rfc-editor.org/rfc/rfc6749), mục 1.1.
- 401 và `WWW-Authenticate`: [RFC 6750](https://www.rfc-editor.org/rfc/rfc6750), mục 3 và 3.1.
- PKCE: [RFC 7636](https://www.rfc-editor.org/rfc/rfc7636), mục 1.
- Khuyến nghị hiện hành, PKCE và luồng mật khẩu: [RFC 9700](https://www.rfc-editor.org/rfc/rfc9700), mục 2.1.1 và 2.4.
- ID token và quan hệ với OAuth 2.0: <https://openid.net/specs/openid-connect-core-1_0.html>, mục 1 và 2.
- Resource server nhiều tenant, dạng không chặn: <https://docs.spring.io/spring-security/reference/reactive/oauth2/resource-server/multitenancy.html>.
