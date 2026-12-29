---
title: "0034. Ứng dụng ví: openid-client, phiên ở phía server, cookie mã hoá bằng iron-session, next-intl"
status: proposed
date: 2026-12-29
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm Task 16a của chặng 1 (`changes/stage-1/plan.md`); chủ dự án chấp nhận hoặc bác.

## Context and Problem Statement

Người dùng ví đăng nhập qua server của Next.js, không để token ở trình duyệt ([0019](0019-ui-login-through-nextjs-server.md)). Ứng dụng phục vụ nhiều tenant, mỗi tenant một realm và một tên máy, và có tiếng Việt lẫn tiếng Anh. Cần chọn thư viện OIDC, nơi giữ phiên, tên và thuộc tính của cookie, và thư viện đa ngôn ngữ.

## Decision Drivers

1. Client bảo mật với authorization code và PKCE, làm mới token, đăng xuất ở Keycloak. Không cần pushed authorization request, vì Keycloak ở đây đã tắt nó.
2. Trình duyệt đi tới `issuer`, còn server gọi Keycloak ở `issuerInternalUrl`.
3. Nhiều issuer, chọn theo tên máy của từng yêu cầu.
4. Hai yêu cầu cùng lúc chỉ làm mới token một lần. Trang của Next.js làm mới được token, dù trang không ghi được cookie.
5. Đăng xuất có tác dụng ngay.
6. Chữ dùng được ở cả component phía server lẫn phía trình duyệt; số và ngày viết theo ngôn ngữ.

## Considered Options

Thư viện OIDC:

- `openid-client` 6.9.1
- Better Auth 1.7.32, plugin Generic OAuth
- Auth.js (`next-auth` 4.24.15)

Nơi giữ phiên:

- Trong bộ nhớ của server; cookie mã hoá chỉ giữ tên phiên
- Toàn bộ token trong cookie mã hoá

Thư viện đa ngôn ngữ:

- `next-intl` 4.17.5
- `next-i18next` 16.6.0
- Lingui 6.13.0

## Decision Outcome

Chọn `openid-client`, phiên trong bộ nhớ của server với cookie do `iron-session` 9.1.1 mã hoá, và `next-intl`.

### OIDC: `openid-client`

Đây là thư viện duy nhất trong ba thư viện mà tài liệu cho thấy đủ yếu tố 2 và 3: lớp `Configuration` nhận thẳng từng địa chỉ, nên `issuer` và điểm xin đăng nhập là địa chỉ công khai, còn điểm token, điểm khoá và điểm thu hồi token là địa chỉ nội bộ. Mỗi tenant một `Configuration`, dựng từ file tenant.

- **Kiểm cả chữ ký của ID token** (`enableNonRepudiationChecks`). Mặc định thư viện dựa vào HTTPS tới điểm token; trong mạng nội bộ địa chỉ đó là `http`.
- **`allowInsecureRequests`** chỉ bật khi `issuerInternalUrl` là `http`.
- **Đòi tham số `iss`** trong lần quay lại từ Keycloak, để một issuer khác không trả lời thay được.
- **Một giới hạn thời gian cho cả lần trao đổi**, `WALLET_WEB_IDENTITY_TIMEOUT_MS`. Giới hạn của thư viện (`timeout`, tính bằng giây) áp cho từng lời gọi, mà một lần đăng nhập có thể gồm hai.
- **Lỗi của Keycloak không bị báo là lỗi của người dùng.** Chỉ `access_denied` và `invalid_grant` thành `UNAUTHENTICATED`; lỗi khác thành `UPSTREAM_UNAVAILABLE` và có một dòng log. Tham số `error` của địa chỉ quay lại do người gửi chọn, nên log chỉ ghi nó khi nó là một mã trong các đặc tả, và không bao giờ ghi `error_description`.

### Đăng xuất: server thu hồi refresh token

Server gọi điểm thu hồi token (RFC 7009) của Keycloak ở địa chỉ nội bộ, với refresh token và bí mật của client, rồi đưa trình duyệt về trang chủ. Không token nào đi qua trình duyệt. Cách đăng xuất chuẩn của OIDC chuyển trình duyệt tới Keycloak kèm `id_token_hint`, tức đưa ID token ra trình duyệt, nên không dùng.

Keycloak có hai điểm mà server gọi thẳng được:

| Điểm | Tài liệu của Keycloak | Kết thúc phiên của người dùng |
| --- | --- | --- |
| `/revoke` với refresh token | Mô tả là điểm thu hồi token theo RFC 7009 | Khi client này là client cuối cùng của phiên |
| `/logout` với refresh token | "It is not recommended to use it directly from your applications": dạng cũ, chỉ giữ cho các adapter cũ | Luôn luôn |

Dự án chọn `/revoke`. Việc nó kết thúc phiên của người dùng không có trong tài liệu, mà đọc từ mã của Keycloak 26.8.4 và đã thử trên lát: sau đăng xuất, lần đăng nhập tới hỏi lại mật khẩu. Tài liệu cũng nêu rằng thu hồi refresh token thì xoá sự đồng ý (consent) đã cho client; `wallet-web` không hỏi điều đó.

Phiên của ứng dụng kết thúc trước, rồi mới tới lời gọi này. Keycloak báo lỗi hoặc không trả lời trong `WALLET_WEB_IDENTITY_TIMEOUT_MS` thì:

- người dùng vẫn đăng xuất khỏi ứng dụng, và trang chủ nói rằng lần đăng nhập tới có thể không hỏi mật khẩu, kèm cách kết thúc hẳn;
- log có một dòng `Keycloak: <mã lỗi>`;
- phiên ở Keycloak sống tới khi hết hạn. Ứng dụng không tự thử lại.

Với một token hỏng, đã hết hạn, hoặc thuộc phiên không còn, `/revoke` vẫn trả 200, và `openid-client` chỉ xem mã trạng thái. Lần đăng xuất đó vì vậy được coi là trọn vẹn.

### Phiên: ở server, cookie chỉ giữ tên phiên

Token nằm trong bộ nhớ của tiến trình. Cookie chứa một mã ngẫu nhiên, được mã hoá và ký bằng `WALLET_WEB_SESSION_SECRET`.

- Trang của Next.js không ghi được cookie. Với token trong cookie, một lần làm mới lúc dựng trang sẽ mất; ở server thì không.
- Các yêu cầu cùng phiên chờ chung một lần làm mới.
- Đăng xuất xoá phiên ở server, nên bản chép của cookie cũ vô dụng ngay. RFC 10017 mục 6.1.2.3 nêu cùng ưu điểm này.
- Cookie nhỏ. Ba token của Keycloak có thể vượt giới hạn 4096 byte của một cookie.

**Cái giá:** khởi động lại là mất mọi phiên, và chỉ chạy được một bản sao. Phiên ở Keycloak còn thì đăng nhập lại không hỏi mật khẩu. Muốn chạy hai bản sao thì chuyển kho này sang Redis, thứ thiết kế đưa vào ở chặng 2; chỉ `src/auth/session-store.ts` và các chỗ gọi nó phải sửa.

Các bản đóng gói của Next.js (trang, Server Action, Route Handler) không dùng chung module, nên kho được gắn vào `globalThis`.

Khoá phiên: `iron-session` đòi ít nhất 32 ký tự. `ensure_secrets` sinh đúng 32 ký tự, nên không phải đổi gì.

### Cookie: `__Host-Http-`, `SameSite=Lax`

Hai cookie, `__Host-Http-wallet-session` và `__Host-Http-wallet-sign-in` (nối lần quay lại từ Keycloak với trình duyệt đã bắt đầu). Cả hai có `HttpOnly`, `Secure`, `Path=/`, không có `Domain`.

**Cookie của lần đăng nhập** giữ nhiều nhất năm lần đăng nhập đang mở, mỗi thẻ (tab) một lần. Mở thêm thì lần cũ nhất bị quên: người dùng ở thẻ đó thấy trang "Chưa đăng nhập được" và phải bắt đầu lại. Mỗi lần dùng được một lần, trong `WALLET_WEB_SIGN_IN_TIMEOUT_MS`, mặc định 30 phút. Con số này bằng thời gian mà Keycloak cho một lần đăng nhập ("Login timeout", `accessCodeLifespanLogin` của realm). Hai file realm trong `deploy/keycloak/realms/` không đặt nó, nên realm dùng mặc định của Keycloak, 1800 giây; đặt giá trị khác ở đó thì đổi cả biến này.

**Tiền tố.** `__Host-Http-` đòi `Secure`, `HttpOnly`, `Path=/` và không `Domain`, nên một tenant không đặt được cookie cho tenant khác. Trình duyệt chưa biết tiền tố này vẫn áp luật của `__Host-`, vì tên bắt đầu bằng `__Host-`; trình duyệt không biết cả hai thì nhận cookie như thường.

**Thử trên trình duyệt**, Chromium 159, ngày 2026-12-29. Hai máy chủ thử ở `http://alpha.localhost`, khác cổng, đóng vai ứng dụng và Keycloak; một máy chủ nữa ở `http://evil.localhost`:

| Tình huống | `Lax` | `Strict` |
| --- | --- | --- |
| Cookie `Secure`, có và không có từng tiền tố, đặt từ `http://alpha.localhost` | lưu và gửi lại | lưu và gửi lại |
| Bắt đầu đăng nhập từ trang của ứng dụng, điền biểu mẫu, quay lại | có cookie | có cookie |
| Tới từ một site khác, điền biểu mẫu, quay lại | có cookie | có cookie |
| Tới từ một site khác, Keycloak còn phiên nên chuyển thẳng về | có cookie | **không có cookie** |
| Bấm một liên kết ở site khác tới trang của ứng dụng | có cookie | **không có cookie** |

`Strict` giữ được phiên trong lần đăng nhập thường, vì ứng dụng và Keycloak cùng site: cổng không tính vào site. Nó làm hỏng hai trường hợp cuối: đăng nhập không hoàn tất, và người đang đăng nhập thấy trang chưa đăng nhập. Vì vậy giữ `Lax`, theo lựa chọn của phiên điều phối ghi ở [0025](0025-transfer-rules-stage-1.md), điểm 20.

**Trình duyệt khác chưa thử.** Theo một bảng năm 2023 của nhóm HTTP thuộc IETF, Firefox nhận cookie `Secure` ở `http://localhost`, Safari từ chối. Trên máy lập trình, Safari vì vậy có thể không đăng nhập được; với `https` thì không có vấn đề này.

Cookie không phân biệt cổng, nên trong lát Keycloak ở `alpha.localhost` cũng nhận cookie của ứng dụng. Nó đã mã hoá và Keycloak bỏ qua.

### Gọi cổng: `node:http`

`fetch` của Node 24.17.0 **bỏ qua `Host` mà không báo**: máy chủ thử nhận tên trong địa chỉ, không nhận tên được đặt. `node:http` gửi đúng `Host`. `apiFetch` vì vậy dùng `node:http` và trả về một `Response`. Giới hạn thời gian là `AbortSignal.timeout`, tính tới khi đọc hết thân.

### So `Origin`

Next.js so `Origin` với `Host` cho Server Action. Theo mã của bản 16.5.3:

- khác nhau thì trả 500, không phải 403;
- thiếu `Origin` thì cho qua và chỉ ghi cảnh báo;
- Route Handler không được kiểm;
- Server Action được tìm trong yêu cầu tới **mọi** địa chỉ, kể cả `/_next/static/...`.

`src/proxy.ts` vì vậy gọi `assertSameOrigin` cho mọi phương thức ngoài `GET` và `HEAD`, và trả 403. Nó không có `matcher`, nên chạy trước mọi yêu cầu, kể cả yêu cầu lấy file; `matcher` của Next.js không phân biệt được phương thức. Địa chỉ có phần `%` không giải mã được thì proxy trả 404, thay cho lỗi 500. Server Action gọi lại nó ở bên trong, vì tài liệu của Next.js dặn không chỉ dựa vào proxy.

### Chuyển trang sau Server Action

Khi một Server Action gọi `redirect()` tới một trang của ứng dụng, Next.js tự tải trang đó qua địa chỉ nội bộ của nó và gửi luôn cho trình duyệt. Lời gọi ấy dùng `fetch`, nên mất `Host` của tenant, và người dùng sẽ thấy trang "tên máy lạ". `src/proxy.ts` nhận ra nó vì `X-Forwarded-Host` khác `Host`, và trả một lỗi thay cho trang; khi đó trình duyệt tự tải trang đích. `X-Forwarded-Host` không bao giờ được dùng để chọn tenant.

### Đa ngôn ngữ: `next-intl`

Cùng một hàm dùng được ở component phía server và phía trình duyệt, số và ngày theo `Intl`, có sẵn phần chọn ngôn ngữ theo đường dẫn. Trình biên dịch bắt được khoá không tồn tại.

`/` là tiếng Việt, `/en` là tiếng Anh. Chỉ địa chỉ quyết định ngôn ngữ: ứng dụng không đọc `Accept-Language` và không đặt cookie, để mặc định luôn là tiếng Việt.

`next-intl` kéo theo hai gói native, `@swc/core` và `@parcel/watcher`, chỉ dùng lúc build. `next.config.mjs` không nạp plugin của `next-intl` khi chạy, nên container không cần chúng. Script cài của hai gói bị tắt trong `allowBuilds`.

### Thư viện dùng chung phải đóng gói được

Turbopack đóng gói cả gói workspace, kể cả khi gói đó nằm trong `serverExternalPackages` (thử với 16.5.3). `@wallet-platform/platform-support` trước đây đọc danh mục lỗi từ đĩa theo `import.meta.url` và hỏng trong bản đóng gói. Nay script `build` của nó đổi `error-codes.yaml` thành JSON và thư viện nhập file đó như một module.

### Consequences

- Good, because không token nào tới trình duyệt, kể cả ở dạng mã hoá, và kể cả khi đăng xuất.
- Good, because địa chỉ nội bộ và địa chỉ công khai của Keycloak tách nhau ngay trong cấu hình của client.
- Bad, because luồng đăng nhập là mã của dự án, khoảng ba file. Một thư viện đăng nhập trọn gói sẽ lo phần này.
- Bad, because khi realm có thêm một ứng dụng dùng chung phiên đăng nhập, đăng xuất ở ví không kết thúc phiên chung: lần đăng nhập tới sẽ không hỏi mật khẩu. Lúc đó phải xét lại cách đăng xuất.
- Bad, because việc thu hồi refresh token kết thúc cả phiên là hành vi của Keycloak, không phải điều RFC 7009 đòi. Nâng cấp Keycloak thì phải thử lại: test của ứng dụng dùng Keycloak giả, nên chỉ `logoutEndsTheSession` của Task 19 (`changes/stage-1/plan.md`), chạy trên lát, sẽ tự báo. Test đó phải đòi trang đăng nhập hỏi lại mật khẩu.
- Bad, because phiên mất khi khởi động lại, và ứng dụng chạy một bản sao cho tới khi có kho chung.
- Bad, because trang không tìm thấy được Next.js gửi dưới dạng dữ liệu để trình duyệt dựng; tắt JavaScript thì trang đó trống. Mã trạng thái vẫn là 404.
- Bad, because rewrite của Next.js tự gọi chính nó mãi khi `next start` nhận `--hostname 127.0.0.1`: Next.js đổi địa chỉ đó thành `localhost` ở một chỗ và không đổi ở chỗ kia. Dockerfile không đặt `--hostname`.

### Confirmation

Test trong `apps/wallet-web`: `src/auth/sign-in.test.ts` (chữ ký, `iss`, `state`, hết giờ), `src/gateway/api-fetch.test.ts` (`Host`, làm mới một lần, giới hạn thời gian), `src/proxy.test.ts` (`Origin`), `test/wallet-web.test.ts` (bản build thật, qua HTTP). Kết quả ở `changes/stage-1/units/16a-wallet-web-login.md`.

## Pros and Cons of the Options

### Better Auth

- Good, because hướng dẫn xác thực của Next.js nêu tên nó, và nó có sẵn đăng xuất ở nhà cung cấp.
- Neutral, because plugin Generic OAuth cho đặt riêng `authorizationUrl` và `tokenUrl`.
- Bad, because tài liệu của plugin không có mục cho `issuer`: nó lấy từ tài liệu discovery, tức một bộ địa chỉ cho cả trình duyệt lẫn server.
- Bad, because danh sách nhà cung cấp là một mảng cố định; tài liệu không nói tới việc chọn theo tên máy.

### Auth.js

- Bad, because dự án đã nhập vào Better Auth, và bản `latest` trên npm vẫn là 4.
- Bad, because trang về Keycloak chỉ nêu `issuer`; nó không nói tới địa chỉ nội bộ, làm mới token hay đăng xuất ở Keycloak.

### Token trong cookie mã hoá

- Good, because không có trạng thái ở server: chạy được nhiều bản sao và sống qua khởi động lại.
- Bad, because không ghi được cookie khi dựng trang, và hai yêu cầu cùng lúc mỗi bên làm mới một lần.
- Bad, because không thu hồi được một cookie đã bị chép trước khi token của nó hết hạn.

### `next-i18next`

- Good, because dùng được với App Router ở cả hai phía.
- Neutral, because README không nói tới định dạng số và ngày.

### Lingui

- Bad, because cần một plugin SWC, và phải gọi `setI18n` ở mọi trang lẫn bố cục.

## More Information

Đọc ngày 2026-12-29:

- Next.js: [xác thực](https://nextjs.org/docs/app/guides/authentication), [đa ngôn ngữ](https://nextjs.org/docs/app/guides/internationalization), [bảo mật dữ liệu](https://nextjs.org/docs/app/guides/data-security), [Server Actions](https://nextjs.org/docs/app/guides/server-actions), [proxy](https://nextjs.org/docs/app/api-reference/file-conventions/proxy), [serverExternalPackages](https://nextjs.org/docs/app/api-reference/config/next-config-js/serverExternalPackages), [telemetry](https://nextjs.org/telemetry). Việc so `Origin`: hàm `handleAction` trong `dist/server/app-render/action-handler.js` của `next` 16.5.3. Việc đổi `127.0.0.1`: `dist/server/web/next-url.js` và `dist/server/lib/router-utils/resolve-routes.js`.
- Điểm đăng xuất và điểm thu hồi token: <https://www.keycloak.org/securing-apps/oidc-layers>, mục "Logout endpoint" và "Token Revocation endpoint"; RFC 7009, <https://www.rfc-editor.org/rfc/rfc7009.html>; hàm `revokeToken` trong `DefaultRefreshTokenProvider.java` của Keycloak 26.8.4. Trả 200 cho token không nhận: hàm `checkToken` và phần kiểm phiên trong [`TokenRevocationEndpoint.java`](https://github.com/keycloak/keycloak/blob/26.8.4/services/src/main/java/org/keycloak/protocol/oidc/endpoints/TokenRevocationEndpoint.java), RFC 7009 mục 2.2, và hàm `processRevocationResponse` của `oauth4webapi` 3.8.9, thư viện mà `openid-client` dùng. "Login timeout": `docs/documentation/server_admin/topics/sessions/timeouts.adoc` trong <https://github.com/keycloak/keycloak>, thẻ 26.8.4.
- Mã lỗi được ghi vào log: RFC 6749 mục 4.1.2.1 và 5.2, RFC 7009 mục 2.2.1, OpenID Connect Core 1.0 mục 3.1.2.6.
- `openid-client`: <https://github.com/panva/openid-client>, và `build/index.d.ts` của bản 6.9.1.
- `iron-session`: <https://github.com/vvo/iron-session>.
- Better Auth: <https://better-auth.com/docs/plugins/generic-oauth>. Auth.js: <https://authjs.dev/getting-started/providers/keycloak>.
- `next-intl`: <https://next-intl.dev/docs/routing/configuration>, <https://next-intl.dev/docs/usage/numbers>. `next-i18next`: <https://github.com/i18next/next-i18next>. Lingui: <https://lingui.dev/tutorials/react-rsc>.
- Cookie: RFC 10017 mục 6.1.2 và 6.1.3, <https://www.rfc-editor.org/rfc/rfc10017.html>; <https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Set-Cookie>; site và cổng: <https://developer.mozilla.org/en-US/docs/Glossary/Site>; bảng trình duyệt năm 2023: <https://github.com/httpwg/http-extensions/issues/2605>. Bảng đó ghi Chrome từ chối `__Host-` ở `http://localhost`; lần thử ở trên cho thấy bản 159 nhận.
- Phiên bản và ngày phát hành: trang npm của từng gói.
