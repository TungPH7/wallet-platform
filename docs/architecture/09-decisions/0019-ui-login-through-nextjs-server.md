---
title: "0019. Đường đăng nhập của giao diện: phía server của ứng dụng Next.js giữ token"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 12. Trang là đề xuất dựa trên tài liệu đã đọc; chưa có lần chạy thử nào, nên phương án được chọn chưa được kiểm chứng.

## Context and Problem Statement

Thiết kế ghi Keycloak lo đăng nhập, SSO, OAuth2 và OIDC (mục 6.4), các giao diện dùng chung một lần đăng nhập (mục 6.5), và chỉ vẽ "Cổng API ── Keycloak" (mục 6.1). Thiết kế không nói giao diện chạy luồng đăng nhập với Keycloak thế nào: trình duyệt nói thẳng với Keycloak, hay một thành phần phía server làm việc đó. Đơn vị 10 ghi điều này vào danh sách thiết kế để ngỏ và để sơ đồ C4 không vẽ đường đăng nhập ([10-arc42-c4.md](../../../changes/stage-0/units/10-arc42-c4.md), [03-context-and-scope.md](../03-context-and-scope.md)). Việc này thêm vào danh sách của Task 12 vì chặng 1 cần nó.

Chặng 1 cần (thiết kế mục 12.2): giao diện Next.js đăng nhập, xem số dư, chuyển tiền, xem thông báo; cổng API xác thực token và nhận diện tenant; một trace liền từ trình duyệt qua cổng, sổ cái, Kafka tới thông báo; một kịch bản E2E. Tenant xác định theo tên miền con ([0016](0016-tenant-by-subdomain-independent-identities.md)); mô hình tenant trong Keycloak đề xuất ở [0018](0018-keycloak-realm-per-tenant.md).

Một điều về tên gọi: thiết kế dùng chữ "BFF" cho service NestJS GraphQL của chặng 6 (mục 6.1). Mẫu "Backend for Frontend" của IETF ở trang này là một vai khác (thành phần phía server giữ token cho giao diện). Để không lẫn, trang này gọi nó là "phía server của ứng dụng ví".

## Decision Drivers

1. Theo hướng dẫn hiện hành của IETF cho ứng dụng chạy trong trình duyệt dùng OAuth 2.0, cho một ứng dụng ví (dữ liệu tiền và dữ liệu cá nhân, dù chỉ là dữ liệu thử).
2. Cổng API giữ đúng vai của nó ở chặng 1: xác thực token và nhận diện tenant ([0006](0006-two-layer-api-gateway.md), thiết kế mục 12.2).
3. Trace liền từ trình duyệt tới thông báo (thiết kế mục 12.2).
4. Mỗi tenant đăng nhập ở tên miền con của mình, vào realm của mình ([0016](0016-tenant-by-subdomain-independent-identities.md), [0018](0018-keycloak-realm-per-tenant.md)).
5. Kiểm được bằng test E2E trong CI.

## Considered Options

- Phía server của ứng dụng Next.js làm OAuth client (mẫu Backend for Frontend, RFC 10017 mục 6.1)
- Cổng API làm OAuth client: Spring Cloud Gateway đăng nhập bằng `oauth2Login()` rồi chuyển token bằng bộ lọc `TokenRelay`
- Trình duyệt chạy luồng OIDC thẳng với Keycloak (client công khai, PKCE, thư viện `keycloak-js`; RFC 10017 mục 6.3)

RFC 10017 còn mô tả mẫu thứ ba, Token-Mediating Backend (mục 6.2), nhưng tự ghi chỉ nên xét nó khi yêu cầu của hệ thống ngăn dùng mẫu BFF đầy đủ; hệ thống này không có yêu cầu như vậy, nên trang không xét riêng mẫu đó.

## Decision Outcome

Chosen option: "Phía server của ứng dụng Next.js làm OAuth client", because RFC 10017 trình bày ba mẫu theo thứ tự an toàn giảm dần, mẫu BFF đứng đầu, và "strongly recommended" nó cho ứng dụng nghiệp vụ, ứng dụng nhạy cảm và ứng dụng xử lý dữ liệu cá nhân (yếu tố 1), trong khi cổng API vẫn chỉ là resource server không giữ phiên (yếu tố 2).

Đây là đề xuất, chủ dự án chấp nhận hoặc bác. Cách làm cụ thể (thư viện, nơi giữ phiên) chọn trong kế hoạch chặng 1 và chưa được thử:

- Ứng dụng ví Next.js là client bảo mật (confidential client) của realm của tenant. Phía server của nó chạy luồng authorization code với Keycloak, giữ access token và refresh token trong phiên phía server, và trình duyệt chỉ nhận một cookie phiên `HttpOnly`, `Secure`, `SameSite`. Hướng dẫn xác thực của Next.js khuyên đúng các thuộc tính cookie này và khuyên dùng thư viện xác thực thay vì tự viết.
- Server Action và Route Handler của Next.js gọi cổng API kèm access token. Cổng xác thực token và đối chiếu tenant như [0006](0006-two-layer-api-gateway.md) và [0018](0018-keycloak-realm-per-tenant.md).
- Bí mật của client nằm ngoài repo (thiết kế mục 6.6).

Loại "Cổng API làm OAuth client", vì nó biến cổng thành nơi giữ phiên đăng nhập: tài liệu Spring Cloud Gateway ghi bộ lưu token mặc định mà `TokenRelay` dùng là bộ nhớ trong tiến trình, muốn bền hơn thì phải tự viết. Cổng khi đó vừa là OAuth client vừa là resource server, khác vai mà [0006](0006-two-layer-api-gateway.md) và thiết kế mục 12.2 giao. RFC 10017 cũng nhắc mẫu BFF là một phần của giao diện, không nên lẫn với cổng API hay reverse proxy.

Loại "Trình duyệt chạy luồng OIDC thẳng với Keycloak", vì RFC 10017 ghi kiến trúc này "is vulnerable to all attack scenarios discussed earlier" khi kẻ tấn công chạy được mã trong trình duyệt. Token nằm trong bộ nhớ của trình duyệt (tài liệu `keycloak-js` ghi "Both access and refresh token are stored in memory"), và khi trình duyệt chặn cookie bên thứ ba thì `keycloak-js` tắt iframe trạng thái phiên và chuyển check-sso im lặng sang check-sso thường.

### Consequences

- Good, because không token nào tới trình duyệt; mã độc chạy trong trang chỉ gửi được yêu cầu qua phía server, không lấy được token (RFC 10017 mục 6.1).
- Good, because cổng API giữ đúng một vai: resource server không giữ phiên, nhận diện tenant từ token.
- Good, because cookie phiên gắn với tên miền con của tenant, nên phiên của tenant này không gửi sang tenant kia.
- Bad, because thêm một thành phần phía server phải vận hành: phiên, làm mới token, chống CSRF (RFC 10017 mục 6.1.3.3), và mọi lời gọi API của giao diện đi vòng qua nó.
- Bad, because đường của trace có thêm một chặng (trình duyệt, phía server Next.js, cổng). Next.js có sẵn OpenTelemetry và tạo span cho `fetch` phía server; việc ngữ cảnh trace có được truyền tiếp sang cổng API hay không thì tài liệu đã đọc không nói, chưa xác nhận.
- Bad, because chặng 6 ghép React, Vue, Angular vào khung Next.js (thiết kế mục 6.5); các phần nhúng đó gọi API qua phía server của khung hay cách khác thì phải quyết ở chặng 6.
- Đổi sau này: chuyển sang cổng làm OAuth client hay trình duyệt làm client công khai là đổi cấu hình client trong Keycloak và đổi cách giao diện gọi API; dịch vụ lõi và cổng (resource server) không đổi.

### Confirmation

Chưa có kiểm tra nào trong repo. Chặng 1 kiểm bằng kịch bản E2E Playwright chạy trong CI:

- Người dùng nạp sẵn đăng nhập ở tên miền con của tenant, qua trang đăng nhập của realm của tenant, rồi thấy số dư.
- Sau khi đăng nhập, test đọc `localStorage`, `sessionStorage` và `document.cookie` của trang: không có chuỗi nào có dạng JWT; cookie phiên có `HttpOnly`, `Secure`, `SameSite`.
- Gọi cổng API không có token thì bị từ chối.
- Trên Tempo, trace của một lệnh chuyển tiền có span của phía server Next.js là cha của span ở cổng API. Nếu không có, đó là kết quả phải ghi và báo, không phải lý do đổi phương án mà không hỏi.

## Pros and Cons of the Options

### Phía server của ứng dụng Next.js làm OAuth client

- Good, because là mẫu RFC 10017 khuyên cho ứng dụng nghiệp vụ, nhạy cảm, xử lý dữ liệu cá nhân.
- Good, because Next.js có Server Action, Route Handler, API `cookies` để giữ phiên phía server; tài liệu của nó liệt kê các thư viện xác thực dùng được.
- Bad, because phải chọn và cấu hình một thư viện OIDC cho Next.js, và tự lo phiên, làm mới token, CSRF.

### Cổng API làm OAuth client (`oauth2Login()` và `TokenRelay`)

- Good, because Spring Cloud Gateway có sẵn `TokenRelay`, cần `spring-boot-starter-oauth2-client`; logic nằm trong Java có test.
- Bad, because cổng thành nơi giữ phiên; bộ lưu mặc định ở trong bộ nhớ, nhiều bản cổng cần bộ lưu dùng chung.
- Bad, because lẫn hai vai ở cổng: OAuth client cho giao diện và resource server cho mọi bên gọi khác (API mở ở chặng 7).

### Trình duyệt chạy luồng OIDC thẳng với Keycloak

- Good, because đơn giản nhất: không có thành phần phía server; `keycloak-js` dùng PKCE S256 theo mặc định.
- Bad, because RFC 10017 ghi kiến trúc này dễ bị mọi kịch bản tấn công đã nêu khi mã độc chạy được trong trình duyệt.
- Bad, because chịu ảnh hưởng khi trình duyệt chặn cookie bên thứ ba (check-sso im lặng không chạy).

## More Information

Nguồn, đọc ngày 2026-12-12:

- IETF, RFC 10017, BCP 212, "OAuth 2.0 for Browser-Based Applications", Best Current Practice, tháng 8 năm 2026: <https://www.rfc-editor.org/rfc/rfc10017.html>. Trang theo dõi <https://datatracker.ietf.org/doc/draft-ietf-oauth-browser-based-apps/> ghi tài liệu đã thành RFC 10017 (bản nháp cuối là `-27`). Các câu đã dẫn: mục 6 "The patterns in this section are presented in decreasing order of security"; mục 6.1 ba trách nhiệm của BFF và "it is important to keep in mind that the BFF becomes the OAuth client for the frontend application"; mục 6.1.4.3 "This architecture is strongly recommended for business applications, sensitive applications, and applications that handle personal data"; mục 6.2.4.4 "Only when the use cases or system requirements would prevent the use of a proxying BFF should the token-mediating backend be considered over a full BFF"; mục 6.3 "If an attacker is able to execute malicious code in the browser, this application architecture is vulnerable to all attack scenarios discussed earlier (Section 5.1)".
- Spring Cloud Gateway 5.1.0, `TokenRelay`: <https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/gatewayfilter-factories/tokenrelay-factory.html> ("A Token Relay is where an OAuth2 consumer acts as a Client and forwards the incoming token to outgoing resource requests"; cần `spring-boot-starter-oauth2-client`; "The default implementation of `ReactiveOAuth2AuthorizedClientService` used by `TokenRelayGatewayFilterFactory` uses an in-memory data store").
- Spring Security 7.2.0, resource server nhiều tenant: <https://docs.spring.io/spring-security/reference/reactive/oauth2/resource-server/multitenancy.html>.
- Keycloak 26.8.2, JavaScript adapter: <https://www.keycloak.org/securing-apps/javascript-adapter> (client phải là public client; `pkceMethod` mặc định S256; token giữ trong bộ nhớ; hành vi khi chặn cookie bên thứ ba). Gói `keycloak-js` bản 26.2.5 (registry npm).
- Next.js 16.5.1 (registry npm, phát hành 2026-12-07). Hướng dẫn xác thực: <https://nextjs.org/docs/app/guides/authentication> (cập nhật 2026-12-03; khuyên dùng thư viện xác thực; cookie `HttpOnly`, `Secure`, `SameSite`; Server Action và Route Handler phải tự kiểm quyền). OpenTelemetry: <https://nextjs.org/docs/app/guides/open-telemetry> (cập nhật 2026-12-04; "Next.js supports OpenTelemetry instrumentation out of the box"; span `fetch [http.method] [http.url]` cho lời gọi `fetch`; trang không nói về việc truyền ngữ cảnh trace sang service phía sau).
- Quyết định liên quan: [0006](0006-two-layer-api-gateway.md), [0016](0016-tenant-by-subdomain-independent-identities.md), [0018](0018-keycloak-realm-per-tenant.md).
- Thiết kế tổng mục 6.1, 6.4, 6.5, 6.6, 12.2: [design.md](../../../changes/00-overall/design.md).
