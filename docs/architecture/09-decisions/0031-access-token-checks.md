---
title: "0031. Service Java kiểm access token và tải khoá của Keycloak thế nào"
status: proposed
date: 2026-12-27
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm Task 9 của chặng 1 (`changes/stage-1/plan.md`); chủ dự án chấp nhận hoặc bác. Kế hoạch đã định nguồn của danh sách issuer, giới hạn `fetch-timeout` 2 giây và mã `DEPENDENCY_TIMEOUT`. Luật của token, bộ đệm khoá và cách trả lời các đường dẫn do trang này chọn.

## Context and Problem Statement

Sổ cái phải tự biết ai gọi và thuộc tenant nào. Nguồn duy nhất là access token do realm của tenant ký ([0018](0018-keycloak-realm-per-tenant.md)). Để kiểm chữ ký, service cần khoá công khai của realm, tức là phải gọi Keycloak. Cần định: token nào được nhận, khi nào gọi Keycloak, và trả lời gì khi Keycloak chậm hoặc ngừng.

## Decision Drivers

- Không gì trong token được quyết định service gọi tới đâu.
- Mọi lời gọi ra ngoài tiến trình có giới hạn đặt bằng cấu hình ([0025](0025-transfer-rules-stage-1.md) điểm 12), và Keycloak chậm không được giữ các luồng xử lý lâu hơn giới hạn đó.
- Người gọi phân biệt được "token hỏng" với "chưa kiểm được token".
- Task 12 dùng lại cho service Java thứ hai.

## Considered Options

- Bộ kiểm token của Spring Security, với phần tải khoá tự viết
- Bộ kiểm token của Spring Security, với bộ đệm khoá có sẵn của thư viện
- Hỏi Keycloak về từng token (token introspection)

## Decision Outcome

Chosen option: "Bộ kiểm token của Spring Security, với phần tải khoá tự viết", because phần kiểm chữ ký và claim có sẵn đã đủ, còn bộ đệm khoá có sẵn không giữ được giới hạn thời gian khi nhiều yêu cầu cùng chờ.

### Token được nhận khi

| Điều kiện | Lý do |
| --- | --- |
| `iss` bằng đúng `issuer` của một tenant trong file tenant | Không khớp thì từ chối ngay, không gọi đâu cả |
| Ký bằng RS256, với một khoá của đúng tenant đó | Danh sách thuật toán cố định thì token không chọn được `none` hay HS256 |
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
| `walletplatform.identity.key-cache-time` | 5 phút | Dùng khoá đã tải bao lâu rồi tải lại. Khoá bị gỡ khỏi Keycloak còn được nhận tối đa chừng này |
| `walletplatform.identity.key-refresh-interval` | 10 giây | Token mang khoá lạ gây nhiều nhất một lời gọi trong khoảng này, tính riêng từng tenant |
| `walletplatform.identity.clock-skew` | 5 giây | Đồng hồ hai máy được lệch bao nhiêu |

- **Mỗi tenant có nhiều nhất một lời gọi tại một lúc.** Các yêu cầu tới cùng lúc chờ chung lời gọi đó, nên mỗi yêu cầu chờ nhiều nhất một `fetch-timeout`.
- **Khoá mới được nhận trước khi hết 5 phút**: token mang khoá lạ làm service tải lại khoá. Khoá đổi ngay sau một lần tải thì token mới có thể bị từ chối trong tối đa 10 giây.
- **Không kéo dài khoá cũ khi Keycloak ngừng.** Token chỉ sống vài phút và Keycloak ngừng thì không ai lấy được token mới, nên kéo dài không giúp được bao nhiêu.

### Khi chưa kiểm được token

| Tình huống | Trả lời |
| --- | --- |
| Khoá đã tải, Keycloak ngừng | Vẫn phục vụ tới khi hết `key-cache-time` |
| Cần khoá, Keycloak không trả lời trong giới hạn | 503 `DEPENDENCY_TIMEOUT` |
| Cần khoá, không nối được, hoặc Keycloak trả thứ không phải khoá | 503 `UPSTREAM_UNAVAILABLE` |
| Khoá lạ, Keycloak ngừng | Như hai dòng trên: không biết khoá đó mới hay bịa |

### Đường dẫn

- Mọi đường dẫn mà có mã xử lý thì cần token. Service hỏi Spring MVC điều này, nên controller mới được tính mà không phải ghi vào danh sách nào.
- Đường dẫn không có, và phương thức sai, trả 404 và 405 cả khi không có token. Hợp đồng API là công khai nên câu trả lời đó không lộ gì. Gửi kèm token hỏng thì luôn nhận 401.
- Actuator chỉ mở hai điểm kiểm khoẻ. Phần còn lại trả 404, cả khi có token.
- Không có phiên, không có cookie. Trình duyệt không tự gắn token vào yêu cầu, nên trang lạ không mượn được danh tính người dùng; phần chống CSRF vì vậy tắt.

Loại bộ đệm có sẵn: khi khoá chưa có, các yêu cầu đang chờ lần lượt tự gọi Keycloak, mỗi lần một giới hạn mới. Hai mươi yêu cầu thì yêu cầu cuối chờ gấp nhiều lần giới hạn. Cách dựng mặc định của Spring Security (`withJwkSetUri`) còn tắt giới hạn tần suất, nên mỗi token mang khoá bịa là một lời gọi.

Loại token introspection, vì mỗi yêu cầu của ví thành một lời gọi tới Keycloak, và Keycloak ngừng thì ví ngừng ngay.

### Consequences

- Good, because thêm tenant chỉ là thêm vào file tenant.
- Good, because Keycloak chậm không làm cạn luồng xử lý của service.
- Bad, because service có một lớp đồng thời tự viết (`TenantKeys`), phải tự kiểm khi nâng thư viện.
- Bad, because token đã cấp còn dùng được tới `exp`, dù người dùng đã bị khoá trong Keycloak.
- Bad, because đổi thuật toán ký của realm thì phải sửa mã service trước.

### Confirmation

Trong `services/wallet-ledger`: `TenantTokensTest` cho luật của token và khoá, với một nơi cấp token giả ký được mọi thứ; `LedgerSecurityTest` cho cả ứng dụng, với token của Keycloak thật. Kết quả ở [bản ghi đơn vị 09](../../../changes/stage-1/units/09-ledger-security.md).

## Pros and Cons of the Options

### Phần tải khoá tự viết

- Good, because mọi yêu cầu chờ chung một lời gọi và một giới hạn.
- Bad, because thêm mã phải hiểu và giữ.

### Bộ đệm khoá có sẵn

- Good, because không phải viết gì.
- Bad, because giới hạn chỉ đúng cho một yêu cầu, không đúng khi nhiều yêu cầu cùng chờ.

### Token introspection

- Good, because khoá người dùng có tác dụng ngay.
- Bad, because Keycloak nằm trên đường đi của mọi yêu cầu.

## More Information

Đọc ngày 2026-12-27, Spring Security 7.2.0 và Nimbus JOSE JWT 10.9.1:

- Nhiều issuer trong ứng dụng servlet, `JwtIssuerAuthenticationManagerResolver`: <https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/multitenancy.html>. Trang này cũng nhắc không được tin mọi issuer.
- Lệch đồng hồ mặc định 60 giây, kiểm audience, giới hạn thời gian mặc định 30 giây khi tải khoá, bộ đệm 5 phút: <https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html>.
- Khi nào tắt chống CSRF: <https://docs.spring.io/spring-security/reference/features/exploits/csrf.html>.
- Token không có `exp` được nhận theo mặc định: mã `JwtTimestampValidator`. `withJwkSetUri` tắt giới hạn tần suất: mã `NimbusJwtDecoder`. Các yêu cầu xếp hàng rồi tự gọi: mã `CachingJWKSetSource` của Nimbus.
- `WWW-Authenticate` và `invalid_token`: [RFC 6750](https://www.rfc-editor.org/rfc/rfc6750), mục 3.
- [RFC 8725](https://www.rfc-editor.org/rfc/rfc8725): không để token chọn thuật toán (mục 3.1), không gọi địa chỉ ghi trong token (3.10), phân biệt loại token (3.12).
