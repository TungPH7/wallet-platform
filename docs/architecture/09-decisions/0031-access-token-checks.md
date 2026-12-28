---
title: "0031. Service kiểm access token và tải khoá của Keycloak thế nào"
status: proposed
date: 2026-12-27
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm Task 9 của chặng 1 (`changes/stage-1/plan.md`); chủ dự án chấp nhận hoặc bác. Kế hoạch đã định nguồn của danh sách issuer, giới hạn `fetch-timeout` 2 giây và mã `DEPENDENCY_TIMEOUT`. Luật của token, bộ đệm khoá và cách trả lời các đường dẫn do trang này chọn.

Ngày 2026-12-28 (Task 12), trang thêm mục "Một thư viện cho hai service" vì cổng API dùng cùng luật. Luật, giá trị mặc định và câu trả lời của sổ cái không đổi.

Cùng ngày (Task 14), trang thêm mục "Service viết bằng NestJS": service thông báo áp cùng bảng luật, bằng thư viện `jose`; mục đó ghi những chỗ vẫn khác phần Java. Phần Java không đổi.

## Context and Problem Statement

Sổ cái phải tự biết ai gọi và thuộc tenant nào. Nguồn duy nhất là access token do realm của tenant ký ([0018](0018-keycloak-realm-per-tenant.md)). Để kiểm chữ ký, service cần khoá công khai của realm, tức là phải gọi Keycloak. Cần định: token nào được nhận, khi nào gọi Keycloak, và trả lời gì khi Keycloak chậm hoặc ngừng.

## Decision Drivers

- Không gì trong token được quyết định service gọi tới đâu.
- Mọi lời gọi ra ngoài tiến trình có giới hạn đặt bằng cấu hình ([0025](0025-transfer-rules-stage-1.md) điểm 12), và Keycloak chậm không được giữ các luồng xử lý lâu hơn giới hạn đó.
- Người gọi phân biệt được "token hỏng" với "chưa kiểm được token".
- Task 12 dùng lại cho service Java thứ hai.

## Considered Options

- Bộ kiểm token của Spring Security nối bằng tay, với phần tải khoá tự viết
- `oauth2ResourceServer()` của Spring Security, với bộ đệm khoá có sẵn được chỉnh lại
- Hỏi Keycloak về từng token (token introspection)

## Decision Outcome

Chosen option: "Bộ kiểm token của Spring Security nối bằng tay, với phần tải khoá tự viết", because cách này giữ một giới hạn thời gian cho mọi yêu cầu và không mở thêm trang nào. Phần đọc token, kiểm chữ ký và claim vẫn là lớp có sẵn của Spring Security.

**Chủ dự án có thể đảo lại lựa chọn này.** Cách có sẵn làm được gần hết việc; hai cách được so ở mục "Cách có sẵn làm được tới đâu".

### Một thư viện cho hai service

Cổng API và sổ cái phải nhận đúng cùng một tập token. Hai bản chép của luật sẽ lệch nhau, nên phần này nằm ở `libs/java/platform-support`, gói `dev.walletplatform.support.identity`:

| Lớp | Việc |
| --- | --- |
| `TokenRules` | Token nào được nhận |
| `TenantKeys` | Tải, giữ khoá, khoảng nghỉ sau lỗi. Không chặn luồng nào |
| `IdentityProperties` | Các khoảng thời gian và luật thứ tự của chúng |
| `TenantTokens` | Dạng chờ, cho service dùng Spring MVC như sổ cái |
| `ReactiveTenantTokens` | Dạng không chờ, cho service dùng WebFlux như cổng |

Mỗi service tự nối phần này vào chuỗi bảo mật của mình và tự chọn mã lỗi. Hai chỗ khác nhau là cố ý:

- **Cổng dùng `oauth2ResourceServer()`.** Bản WebFlux không thêm trang mô tả tài nguyên, và nhận thẳng bộ xử lý lỗi, nên hai lý do sổ cái phải nối bằng tay không còn.
- **Cổng từ chối yêu cầu có hơn một header `Authorization`** với 401. Thư viện chỉ đọc header đầu, còn service phía sau có thể đọc header khác.

Thư viện nằm ở `platform-support` chứ không thành module riêng, vì mọi service Java đều kiểm token. Cái giá: module đó kéo theo Spring Security.

### Service viết bằng NestJS

`services/notification/src/auth/` áp từng dòng của bảng luật ở mục "Token được nhận khi", bằng thư viện `jose`. Các chỗ khác nằm ở bảng "Khác với phần Java" và đoạn "Token viết khác thường".

| Lựa chọn | Vì sao |
| --- | --- |
| **`jose`** (chọn) | Kiểm chữ ký, `iss`, `aud`, `exp`, `nbf`; tải khoá ở một địa chỉ khác `iss`; có giới hạn thời gian, bộ đệm, khoảng nghỉ cho khoá lạ. Không có phụ thuộc nào |
| `@nestjs/authentication` | Từ chối địa chỉ khoá không phải `https` (trừ loopback), mà `issuerInternalUrl` trong mạng nội bộ là `http`. Nó cũng dùng tiếp khoá cũ sau khi tải lại hỏng, và nhớ lần tải đầu bị hỏng |
| `passport-jwt` với `jwks-rsa` | `jwks-rsa` chỉ tải khoá và tự nó dùng `jose`; thêm hai thư viện mà không bớt mã |

Khác với phần Java:

| Điểm | Java | `jose` |
| --- | --- | --- |
| Token không ghi `kid`, realm có nhiều khoá ký | Thử từng khoá | Từ chối. Keycloak luôn ghi `kid` |
| Sau một lần tải khoá hỏng | Trả lời ngay trong `key-retry-pause` | Yêu cầu sau gọi lại và chờ; vẫn nhiều nhất một lời gọi tại một lúc cho mỗi tenant |
| Token hỏng gửi tới đường dẫn không có | 401 | 404: guard của NestJS chỉ chạy khi có handler |
| Token hỏng gửi với phương thức sai | 401 | 405: handler trả câu này mở cho mọi người (`@Public()`), vì nó không có gì để giữ |
| `iat` bằng hoặc sau `exp` | Từ chối: lớp `Jwt` của Spring Security không cho tạo | Nhận, nếu còn hạn |
| Đổi được các khoảng thời gian | Cả năm | Chỉ giới hạn tải khoá (`NOTIFICATION_IDENTITY_FETCH_TIMEOUT_MS`); 5 phút, 10 giây và 5 giây là hằng số bằng mặc định của Java |

**Token viết khác thường.** Ngày 2026-12-28, cùng 118 token được gửi cho cả hai bên. Ngoài `iat` so với `exp`, hai bên trả lời khác nhau ở các dạng sau. Token của Keycloak trong các test không có dạng nào như vậy:

- Chỉ Java từ chối: một tên trường ghi hai lần; header có `enc`, hoặc có `b64` là `false` mà không có `crit`; `cty`, `jwk`, `jku`, `x5c` sai dạng; header rất dài; `jti` không phải chữ; `aud` có phần tử không phải chữ; `exp` quá lớn.
- Chỉ service này từ chối: `iat`, `nbf`, `kid` là `null`; `crit` rỗng; phần chữ ký không viết đúng base64url.
- `cnf` không phải object: service này từ chối, còn lớp kiểm của Spring Security ném `ClassCastException`.
- `sub` và header `typ` chỉ gồm khoảng trắng đặc biệt, như dấu cách không ngắt: Java và JavaScript định nghĩa khoảng trắng khác nhau.

Không dạng nào mở đường cho người ngoài:

- Chữ ký viết theo kiểu base64 khác thì ai giữ một token tốt cũng làm được, không cần khoá. Service này từ chối nó. Java nhận, nhưng đó vẫn là token tốt ban đầu: cùng claim, cùng hạn, cùng chữ ký.
- Các dạng còn lại nằm trong phần được ký, nên phải có khoá riêng của realm mới tạo được.

Không có `key-retry-pause` thì đổi lấy gì: Keycloak khoẻ lại là người dùng vào được ngay. Node không giữ luồng nào cho yêu cầu đang chờ, nên Keycloak treo không làm chậm tenant khác, và đó là lý do Java cần khoảng nghỉ. Cái giá: khi Keycloak treo, mỗi yêu cầu cần khoá chờ tới hết giới hạn, và Keycloak đang hỏng nhận lời gọi nối tiếp nhau.

### Token được nhận khi

| Điều kiện | Lý do |
| --- | --- |
| `iss` bằng đúng `issuer` của một tenant trong file tenant | Không khớp thì từ chối ngay, không gọi đâu cả |
| Ký bằng RS256, với một khoá của đúng tenant đó | Danh sách thuật toán cố định thì token không chọn được `none` hay HS256 |
| `typ` trong phần header là `JWT`, không phân biệt hoa thường, hoặc không có. Trống và `null` tính là không có | Loại khác như `at+jwt`, `logout+jwt` có luật riêng mà service không kiểm. Spring Security kiểm điều này mặc định |
| `aud` có `audience` của tenant | Token cấp cho ứng dụng khác không gọi được ví |
| `typ` trong phần claim là `Bearer` | Keycloak ký ID token bằng cùng khoá, chỉ khác `typ` là `ID` |
| Có `exp`, chưa quá `exp`; đã tới `nbf` nếu có | Mặc định thư viện nhận token không có `exp` |
| `sub` có chữ | Thiếu nó thì không biết ai gọi |
| Không có `cnf` | Token gắn với khoá của client cần bằng chứng giữ khoá, mà service không kiểm |

Mọi trường hợp còn lại là 401 `UNAUTHENTICATED`. Header `WWW-Authenticate` là `Bearer` khi không gửi token, và `Bearer error="invalid_token"` khi token bị từ chối. Nó không nói token sai ở đâu.

### Khoá

Service tải khoá ở `<issuerInternalUrl>/protocol/openid-connect/certs`, lần đầu khi cần. Nó không đi theo chuyển hướng, và không đọc `jku`, `x5u`, `jwk` trong token.

| Cấu hình | Mặc định | Nghĩa |
| --- | --- | --- |
| `walletplatform.identity.fetch-timeout` | 2 giây | Giới hạn cho cả lời gọi, từ lúc nối tới byte cuối |
| `walletplatform.identity.key-retry-pause` | 5 giây | Sau một lời gọi hỏng, để yên Keycloak chừng này, tính riêng từng tenant |
| `walletplatform.identity.key-refresh-interval` | 10 giây | Khi khoá đã tải, token mang khoá lạ gây nhiều nhất một lời gọi trong khoảng này, tính riêng từng tenant |
| `walletplatform.identity.key-cache-time` | 5 phút | Dùng khoá đã tải bao lâu rồi tải lại. Khoá bị gỡ khỏi Keycloak còn được nhận tối đa chừng này |
| `walletplatform.identity.clock-skew` | 5 giây | Đồng hồ hai máy được lệch bao nhiêu |

Bốn khoảng thời gian đầu phải theo thứ tự `fetch-timeout` < `key-retry-pause` ≤ `key-refresh-interval` < `key-cache-time`; sai thứ tự thì service không khởi động. Trái thứ tự đó, một yêu cầu có thể chờ hai lời gọi, hoặc Keycloak đang treo bị gọi liên tục.

- **Mỗi tenant có nhiều nhất một lời gọi tại một lúc.** Các yêu cầu tới cùng lúc chờ chung lời gọi đó, nên mỗi yêu cầu chờ nhiều nhất một `fetch-timeout`.
- **Khoá mới được nhận trước khi hết 5 phút**: token mang khoá lạ làm service tải lại khoá. Khoá đổi ngay sau một lần tải thì token mới có thể bị từ chối trong tối đa 10 giây.
- **Không kéo dài khoá cũ khi Keycloak ngừng.** Token chỉ sống vài phút và Keycloak ngừng thì không ai lấy được token mới, nên kéo dài không giúp được bao nhiêu.

### Sau một lời gọi hỏng

Ai cũng gửi được token bịa. Nếu không nhớ lần hỏng, mỗi token như vậy là một lời gọi tới Keycloak đang gặp sự cố, và mọi luồng xử lý có thể cùng đứng chờ, kéo theo các tenant khác.

- Trong `key-retry-pause`, yêu cầu cần tải khoá nhận ngay câu trả lời của lần hỏng, không gọi và không chờ.
- Hết khoảng đó, **một** yêu cầu gọi lại và chờ. Các yêu cầu khác vẫn nhận ngay câu trả lời cũ tới khi lời gọi đó mang khoá về.
- Khoá đã tải vẫn kiểm được token của nó. Tenant khác không bị ảnh hưởng.

Mặc định 5 giây vì: Keycloak treo thì mỗi tenant chỉ giữ một luồng trong 2 giây của mỗi 7 giây; Keycloak trả lỗi thì nhận nhiều nhất một lời gọi trong 5 giây từ mỗi bản chạy của service; và 5 giây đủ ngắn để người dùng thử lại là được.

### Khi chưa kiểm được token

| Tình huống | Trả lời |
| --- | --- |
| Khoá đã tải, Keycloak ngừng | Vẫn phục vụ tới khi hết `key-cache-time` |
| Cần khoá, Keycloak không trả lời trong giới hạn | 503 `DEPENDENCY_TIMEOUT` |
| Cần khoá, không nối được, hoặc Keycloak trả thứ không phải khoá | 503 `UPSTREAM_UNAVAILABLE` |
| Khoá lạ, Keycloak ngừng | Như hai dòng trên: không biết khoá đó mới hay bịa |

### Đường dẫn

- Mọi yêu cầu cần token, trừ hai điểm kiểm khoẻ. Mã được thêm sau này cũng vậy, dù viết theo cách nào.
- Yêu cầu không có token bị từ chối trong mọi trường hợp; chỉ mã lỗi khác nhau. Service hỏi Spring MVC: có thao tác thì 401, không có đường dẫn thì 404, sai phương thức thì 405. Hỏi sai thì chỉ sai mã lỗi, không mở đường nào. Hợp đồng API là công khai nên 404 và 405 không lộ gì.
- Gửi kèm token hỏng thì nhận 401, trừ dưới `/actuator`, nơi service không đọc token.
- Actuator chỉ mở hai điểm kiểm khoẻ, trả 200 dù có token hỏng. Phần còn lại trả 404, cả khi có token.
- `/error` mở, vì máy chủ web chuyển lỗi tới đó. Gọi thẳng từ ngoài thì nhận 404.
- Không có phiên, không có cookie. Trình duyệt không tự gắn token vào yêu cầu, nên trang lạ không mượn được danh tính người dùng; phần chống CSRF vì vậy tắt.

### Cách có sẵn làm được tới đâu

Hai dòng đầu được thử trên chính sổ cái. Hai dòng về 20 yêu cầu đến từ một phép thử riêng với bộ đệm của Nimbus, không qua sổ cái: nguồn khoá là giả lập và hỏng sau 1 giây.

| Điểm | `oauth2ResourceServer()` và bộ đệm có sẵn |
| --- | --- |
| Tải khoá hỏng | Mặc định thành 500. Đặt được bộ xử lý lỗi bằng một post processor; khi đó mọi test của `LedgerSecurityTest` lúc ấy qua, trừ dòng dưới |
| Trang `/.well-known/oauth-protected-resource` | Luôn mở, không có cách tắt |
| 20 yêu cầu cùng chờ khoá, thời gian chờ mặc định 15 giây | Từ 1 tới 15 giây |
| Như trên, thời gian chờ đặt bằng giới hạn | 19 yêu cầu khoảng 1 giây, một yêu cầu 2 giây |

Phần này được đo trước khi có `key-retry-pause`. Chưa thử bộ đệm có sẵn với một khoảng nghỉ như vậy.

Cái giá của cách đã chọn: một lớp đồng thời tự viết phải bảo trì.

Muốn đảo lại: thay phần nối bằng tay trong `SecurityConfiguration` bằng `oauth2ResourceServer()` với bộ xử lý lỗi, thay `TenantKeys` bằng bộ đệm của thư viện, chấp nhận trang mô tả ở trên hoặc chặn nó ở cổng, và chấp nhận một yêu cầu chờ gấp đôi giới hạn. Luật của token, `Refusals` và luật đường dẫn giữ nguyên.

Loại token introspection, vì mỗi yêu cầu của ví thành một lời gọi tới Keycloak, và Keycloak ngừng thì ví ngừng ngay.

### Consequences

- Good, because thêm tenant chỉ là thêm vào file tenant.
- Good, because Keycloak treo ở một tenant không làm chậm tenant khác, trừ đợt chờ đầu tiên ở dòng dưới.
- Good, because cổng API không có đợt chờ ở dòng dưới: yêu cầu chờ khoá không giữ luồng nào của cổng.
- Bad, because ở sổ cái, lần đầu Keycloak treo, chưa ai biết điều đó: mọi yêu cầu cần khoá cùng chờ. Đủ nhiều yêu cầu thì mọi luồng bận, và cả tenant khác lẫn điểm kiểm khoẻ chậm khoảng một `fetch-timeout` cộng thời gian trả lời số yêu cầu đã dồn lại, một lần cho mỗi sự cố. Mỗi lần treo mới là một sự cố: tải được khoá thì service quên lần hỏng trước, nên Keycloak lúc chạy lúc treo sẽ gây lại đợt chờ này mỗi lần.
- Bad, because Keycloak chậm mà vẫn trả lời trong `fetch-timeout` thì không tính là hỏng, nên không có khoảng nghỉ. Khi có token bịa, mỗi lần tải lại (mỗi `key-refresh-interval`) có thể giữ các luồng xử lý tới khi có câu trả lời, lâu nhất một `fetch-timeout`; trước khi có `key-retry-pause` cũng vậy. Phép thử của người soát, không phải test trong repo, với câu trả lời sau 1,5 giây và 400 client: tenant kia mất 1293 và 1001 ms ở 2 trong 3 lần tải lại.
- Bad, because sau khi Keycloak khoẻ lại, người dùng của tenant đó còn có thể nhận 503 thêm tối đa một `key-retry-pause` và thời gian của lời gọi lại.
- Bad, because service có một lớp đồng thời tự viết (`TenantKeys`), phải tự kiểm khi nâng thư viện.
- Bad, because token đã cấp còn dùng được tới `exp`, dù người dùng đã bị khoá trong Keycloak.
- Bad, because đổi thuật toán ký của realm thì phải sửa mã service trước.

### Confirmation

Trong `libs/java/platform-support`: `TenantTokensTest` cho luật của token và khoá, với một nơi cấp token giả ký được mọi thứ. Mọi test của nó chạy hai lần, cho `TenantTokens` và cho `ReactiveTenantTokens`.

Trong `services/api-gateway`: `ApiGatewayTest` cho cả ứng dụng, với token của Keycloak thật; `BackendCallTest` cho Keycloak treo dưới tải. Kết quả ở [bản ghi đơn vị 12](../../../changes/stage-1/units/12-api-gateway.md).

Trong `services/notification`: `access-tokens.spec.ts` lặp lại phần lớn các trường hợp của `TenantTokensTest` với một nơi cấp token giả. Nó không có test cho khoảng nghỉ sau lỗi, vì service không có khoảng đó, cho token được kiểm trong lúc Keycloak lúc hỏng lúc chậm, và cho việc huỷ lời gọi quá hạn; `notifications-api.spec.ts` cho cả ứng dụng, với token của Keycloak thật. Kết quả ở [bản ghi đơn vị 14](../../../changes/stage-1/units/14-notification-api.md).

Trong `services/wallet-ledger`: `LedgerSecurityTest` cho cả ứng dụng, với token của Keycloak thật; `AddedHandlerTest` cho mã thêm sau; `HangingKeycloakTest` cho Keycloak treo dưới tải. Kết quả ở [bản ghi đơn vị 09](../../../changes/stage-1/units/09-ledger-security.md).

## Pros and Cons of the Options

### Nối bằng tay, tải khoá tự viết

- Good, because mọi yêu cầu chờ chung một lời gọi và một giới hạn.
- Good, because không có trang nào ngoài các thao tác của API.
- Bad, because thêm mã đồng thời phải hiểu và giữ.

### `oauth2ResourceServer()`, bộ đệm có sẵn

- Good, because ít mã hơn, và là cách tài liệu Spring Security hướng dẫn.
- Bad, because trang mô tả tài nguyên luôn mở.
- Bad, because một trong các yêu cầu cùng chờ vẫn có thể chờ gấp đôi giới hạn.

### Token introspection

- Good, because khoá người dùng có tác dụng ngay.
- Bad, because Keycloak nằm trên đường đi của mọi yêu cầu.

## More Information

Đọc ngày 2026-12-27, Spring Security 7.2.0 và Nimbus JOSE JWT 10.9.1:

- Nhiều issuer trong ứng dụng servlet, `JwtIssuerAuthenticationManagerResolver`: <https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/multitenancy.html>. Trang này cũng nhắc không được tin mọi issuer.
- Lệch đồng hồ mặc định 60 giây, kiểm audience, giới hạn thời gian mặc định 30 giây khi tải khoá, bộ đệm 5 phút: <https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html>.
- Khi nào tắt chống CSRF: <https://docs.spring.io/spring-security/reference/features/exploits/csrf.html>.
- Token không có `exp` được nhận theo mặc định: mã `JwtTimestampValidator`. `withJwkSetUri` tắt giới hạn tần suất: mã `NimbusJwtDecoder`. Các yêu cầu xếp hàng rồi tự gọi: mã `CachingJWKSetSource` của Nimbus. Trang mô tả luôn được thêm: mã `OAuth2ResourceServerConfigurer`.
- Header `typ`, đọc ngày 2026-12-28 trong mã Spring Security 7.2.0: `JwtValidators.createDefaultWithValidators` thêm `JwtTypeValidator.jwt()`, lớp này so bằng `equalsIgnoreCase` và cho qua khi header trống. Tuỳ chọn `typ` của `jwtVerify` trong `jose` thì từ chối cả token không có header đó. `iat` và `exp`: thấy qua phép thử; `Jwt` đưa hai giá trị này cho hàm dựng của lớp cha `AbstractOAuth2Token`.
- `WWW-Authenticate` và `invalid_token`: [RFC 6750](https://www.rfc-editor.org/rfc/rfc6750), mục 3.
- Thư viện cho Node, đọc ngày 2026-12-28. `jose` 6.3.1: <https://github.com/panva/jose/blob/main/docs/jwks/remote/interfaces/RemoteJWKSetOptions.md>, và mã `dist/webapi/jwks/remote.js` cho chuyển hướng, lời gọi chung và lần tải hỏng. `@nestjs/authentication` 1.1.0: <https://docs.nestjs.com/security/authentication>, và mã lớp `JwksClient`. `jwks-rsa` 4.1.0: <https://github.com/auth0/node-jwks-rsa>.
- [RFC 8725](https://www.rfc-editor.org/rfc/rfc8725): không để token chọn thuật toán (mục 3.1), không gọi địa chỉ ghi trong token (3.10), phân biệt loại token (3.12).
