---
title: "Keycloak"
type: topic
group: identity-security
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Keycloak"
---

## Câu hỏi tự kiểm

1. Vì sao mỗi tenant là một realm, thay vì một realm chung có thêm trường tenant?
2. Service gọi Keycloak ở địa chỉ nội bộ, trình duyệt ở địa chỉ công khai. Vì sao `iss` vẫn phải là một giá trị duy nhất?
3. File realm không khai `admin-cli`. Vì sao realm đang chạy vẫn có client đó, và rủi ro nằm ở đâu?
4. Một token đúng chữ ký, đúng issuer, còn hạn. Vì sao resource server vẫn phải kiểm `aud`?
5. Bạn sửa file realm rồi bật lại Keycloak mà không thấy gì đổi. Vì sao?
6. Vì sao kiểm "không client nào cấp token bằng mật khẩu" phải hỏi realm đang chạy, không chỉ đọc file?
7. Đặt `hostname-admin` đã đủ để giấu trang quản trị khỏi Internet chưa?
8. Vì sao người dùng mẫu được tạo bằng nhập từng phần, không bằng lời gọi tạo người dùng?

## Keycloak ở dự án này

Keycloak giữ tài khoản, hiện trang đăng nhập và cấp token. Service không tự kiểm mật khẩu; chúng chỉ kiểm token.

Mỗi tenant là một **realm**: một vùng riêng có người dùng, client, khoá ký và trang đăng nhập riêng. Người dùng `an` của `alpha` và `an` của `beta` là hai người không liên quan, dù cùng địa chỉ email. Lý do chọn ở [0018](../../architecture/09-decisions/0018-keycloak-realm-per-tenant.md).

| Thứ | Ở đâu |
| --- | --- |
| Realm của hai tenant | [alpha-realm.json](../../../deploy/keycloak/realms/alpha-realm.json), [beta-realm.json](../../../deploy/keycloak/realms/beta-realm.json) (chỉ test nạp) |
| Theme trang đăng nhập | [footer.ftl](../../../deploy/keycloak/themes/wallet-platform/login/footer.ftl) và hai file câu chữ trong `messages/` |
| Cấu hình tenant mà service đọc | [tenants.local.yaml](../../../deploy/tenants/tenants.local.yaml), lược đồ [tenants.schema.json](../../../deploy/tenants/tenants.schema.json) |
| Nạp người dùng mẫu và bí mật | [seed-identity.sh](../../../scripts/seed-identity.sh) |
| Test với Keycloak thật | [realms.test.ts](../../../deploy/test/realms.test.ts), [seed-identity.test.ts](../../../deploy/test/seed-identity.test.ts), [two-tenant-keycloak.ts](../../../libs/ts/test-support/src/two-tenant-keycloak.ts), [TwoTenantKeycloak.java](../../../libs/java/test-support/src/main/java/dev/walletplatform/testsupport/TwoTenantKeycloak.java) |

Hiện realm, trang đăng nhập và người dùng mẫu đã chạy. Sổ cái kiểm access token ([Multi-tenant](../architecture/multi-tenant.md)); chưa có giao diện nào đăng nhập.

## Nạp realm từ file

Keycloak chạy với `--import-realm` thì đọc mọi file `.json` trong `/opt/keycloak/data/import` trước khi báo sẵn sàng. **Realm đã có thì bị bỏ qua**, nên sửa file không đổi realm đang chạy.

File realm không có người dùng, mật khẩu hay bí mật của client. Client `wallet-web` không khai bí mật thì Keycloak tự sinh một giá trị ngẫu nhiên. `id` ghi cho một người dùng trong file nhập được giữ nguyên, và `id` đó là `sub` trong token.

## Nạp người dùng và bí mật sau khi nhập realm

`seed-identity.sh` gọi Admin API bằng tài khoản `admin` của realm `master`. Access token của tài khoản này chỉ sống một phút, nên mỗi bước lấy token riêng.

- **Người dùng** được tạo bằng nhập từng phần (`partialImport`), vì lời gọi tạo người dùng (`POST .../users`) bỏ qua `id` gửi lên và tự sinh `id` khác. Nhập từng phần giữ `id`, tức giữ `sub` của token.
- **Khi người dùng đã có**, nhập từng phần có ba cách: `FAIL` báo lỗi, `SKIP` bỏ qua, `OVERWRITE` xoá rồi tạo lại. Script tự tìm người dùng trước, chỉ nhập người còn thiếu, và dùng `FAIL`. `SKIP` sẽ che việc một người cùng tên có `id` khác; `OVERWRITE` sẽ làm mất mật khẩu và phiên.
- **Mật khẩu** được đặt bằng một lời gọi riêng, chỉ khi người dùng chưa có mật khẩu. Vì vậy chạy lại không đổi gì, và lần chạy bị ngắt giữa hai bước tự được làm nốt ở lần sau.
- **Client `wallet-web`** nhận bí mật, `redirectUris` là đúng một địa chỉ, `<gốc công khai>/auth/callback`, và `post.logout.redirect.uris` là `-`, nghĩa là không nhận địa chỉ nào sau đăng xuất. Để trống thuộc tính này, hay ghi `+`, thì Keycloak nhận cả `redirectUris`. Ứng dụng ví không dùng trang đăng xuất của Keycloak: server của nó thu hồi refresh token, và Keycloak kết thúc phiên khi không còn client nào trong đó ([0034](../../architecture/09-decisions/0034-wallet-web-auth-and-i18n-libraries.md)).

## Client mà Keycloak tự thêm

Keycloak thêm sáu client vào mỗi realm được nạp nếu file không khai chúng: `account`, `account-console`, `admin-cli`, `broker`, `realm-management`, `security-admin-console`. Trong đó `admin-cli` bật **direct access grant**: ai biết tên và mật khẩu của người dùng thì đổi thẳng lấy token, không qua trang đăng nhập.

Hai file realm vì vậy khai `admin-cli` với `directAccessGrantsEnabled: false`, và khai `account`, `account-console`, `security-admin-console` để tắt hẳn (mục "Trang nào của realm người ngoài mở được"). `security-admin-console` phục vụ quản trị viên nằm trong chính realm đó; ở đây không có ai, việc quản trị đi qua realm `master`. Test liệt kê client của realm đang chạy, nên cũng bắt được một client mà phiên bản Keycloak sau này tự thêm.

## Một issuer, hai địa chỉ

Trình duyệt tới Keycloak bằng địa chỉ công khai, service tới bằng địa chỉ nội bộ. Resource server so `iss` của token với issuer từng ký tự, nên issuer phải giống nhau từ cả hai phía:

| Trong cấu hình OIDC | Hỏi từ ngoài | Hỏi từ container |
| --- | --- | --- |
| `issuer` | `http://alpha.localhost:18080/realms/alpha` | giống hệt |
| `jwks_uri` (khoá công khai) | `http://alpha.localhost:18080/...` | `http://keycloak:8080/...` |

Hai thiết lập tạo ra điều đó: `KC_HOSTNAME` là một URL đầy đủ, và `KC_HOSTNAME_BACKCHANNEL_DYNAMIC=true` cho các địa chỉ gọi từ service đi theo tên máy của yêu cầu. `KC_HOSTNAME` áp cho cả máy chủ. Khi nhiều tenant có tên máy riêng cùng chạy trên một Keycloak, mỗi realm cần đặt địa chỉ công khai của nó (thuộc tính frontend URL của realm); dự án chưa làm điều này.

## Audience và thời gian sống của token

- **`aud`** nói token dành cho ai. Client `wallet-web` có một mapper thêm `wallet-api` vào access token. Thiếu bước kiểm này, token cấp cho một ứng dụng khác trong cùng realm cũng gọi được API ví.
- **Loại token**: Keycloak ký access token và ID token bằng cùng một khoá, và phần đầu của cả hai ghi `JWT`. Chúng khác nhau ở claim `typ`: `Bearer` và `ID`.
- **Thời gian sống** của access token là thiết lập của realm; thuộc tính `access.token.lifespan` của client ghi đè nó. Client thử `test-token-short-lived` đặt 1 giây để test có token hết hạn thật.

## Hồ sơ người dùng

Keycloak mặc định đòi tên đăng nhập ít nhất 3 ký tự và đòi cả họ lẫn tên. Người dùng mẫu `an` có 2 ký tự và một tên hiển thị duy nhất, nên file realm khai lại hồ sơ: tên đăng nhập từ 2 ký tự, không bắt buộc `lastName`, tên hiển thị nằm ở `firstName`. Chỉ quản trị viên sửa được các trường này.

## Trang đăng nhập hai ngôn ngữ

Theme `wallet-platform` kế thừa theme mặc định `keycloak.v2` và chỉ thay `footer.ftl`, chỗ Keycloak dành cho phần chân của hộp đăng nhập. Nhờ vậy nâng cấp Keycloak không phải chép lại cả trang.

Ngôn ngữ được chọn theo thứ tự: người dùng chọn trên trang, hồ sơ người dùng, tham số `ui_locales` của ứng dụng, cookie, `Accept-Language`, rồi mặc định của realm (`vi`).

## Trang nào của realm người ngoài mở được

Quy tắc: mọi trang của Keycloak mà lớp biên đưa ra công khai và có nội dung nhìn thấy được phải có dòng môi trường thử nghiệm, trừ ba file được miễn đích danh và phần còn lại của `client_data` đã được chấp nhận (mục "Trang form_post"). Lớp biên chỉ mở `/realms/<id>` của từng tenant và tài nguyên của theme. Theme của Keycloak chia theo loại, và mỗi loại phục vụ một nhóm trang:

| Loại theme | Trang | Ở dự án này |
| --- | --- | --- |
| Login | Đăng nhập, đăng xuất, nhập mã thiết bị, quên mật khẩu, đăng ký, lỗi, 404 | Đều qua `footer.ftl`, nên có dòng thông báo. Một trang không qua theme: xem "Trang form_post" bên dưới |
| Account | Trang tài khoản, `/realms/<id>/account` | **Tắt** |
| Admin | Trang quản trị, `/admin/` | Không bao giờ có route |
| Welcome | Trang chào ở gốc máy chủ | Không có route |
| Email | Thư, không phải trang web | Chưa gửi thư nào |

Trang tài khoản có giao diện riêng, không có dòng thông báo, và chặng 1 không cần nó vì tài khoản được tạo sẵn. Hai client đứng sau nó đều bị tắt trong file realm:

- `account`: Keycloak chỉ phục vụ trang và REST API của nó khi client này bật. Tắt rồi thì mọi đường dẫn dưới `/account` trả 404.
- `account-console`: client mà trang đó dùng để đăng nhập. Keycloak tự tạo nó cùng lúc với `account`, nên file realm phải khai cả hai: khai riêng nó thì Keycloak không nhập được realm và dừng (`Duplicate resource error`).

Ba file được miễn, đích danh: `login-status-iframe.html`, `3p-cookies/step1.html`, `3p-cookies/step2.html`, dưới `/protocol/openid-connect/`. Keycloak trả chúng như file tĩnh để ứng dụng kiểm phiên trong khung ẩn, nên theme không chạm tới. Chúng chỉ chứa script. Một test hỏng khi một trong ba file có chữ, và khi đó phải xét lại việc miễn.

### Trang form_post

Ứng dụng có thể xin Keycloak trả kết quả đăng nhập bằng `response_mode=form_post` hoặc `form_post.jwt`. Khi đó Keycloak trả một trang viết cứng trong mã nguồn, không qua theme. Trang tự gửi đi ngay; trình duyệt tắt JavaScript thì hiện một câu và nút CONTINUE, **không có dòng thông báo**.

Keycloak không có thiết lập nào để từ chối riêng chế độ `form_post`, nên cấu hình thu hẹp những đường dẫn tới nó:

- **`security-admin-console` tắt** trong hai realm tenant. Client này có sẵn một địa chỉ quay lại hợp lệ, nên trước đó ai cũng mở được trang qua nó.
- **Tính năng `par` tắt** cho cả máy chủ (`KC_FEATURES_DISABLED`). Pushed authorization request cho gửi tham số trước, rồi trỏ tới bằng `request_uri`, nên lớp biên không thấy chế độ được xin.

Chỉ với file realm trong repo thì không client nào của hai realm tenant mở được trang. `seed-identity.sh` đặt địa chỉ quay lại cho `wallet-web`, và từ đó trang mở được qua client này bằng ba đường (đã thử trên lát đã nạp ngày 2026-12-26; hiện chỉ ở loopback):

1. Tham số `response_mode` trên địa chỉ xin đăng nhập, hoặc trong thân `POST` tới đó. Trang hiện ngay khi yêu cầu có lỗi, hoặc sau khi người dùng đăng nhập xong.
2. Cùng tham số đó bên trong JWT của tham số `request`: không ký, ký bằng bí mật của client, hoặc mã hoá bằng khoá công khai của realm.
3. Bên trong `client_data` (JSON mã hoá base64url) của các địa chỉ `/login-actions/`, khi người dùng đã đăng nhập. Chính Keycloak đặt tham số này vào địa chỉ của trang đăng nhập, nên không từ chối cả tham số được.

Lớp biên xử lý chúng như sau (Task 23a):

- Keycloak trả lời điểm xin đăng nhập ở cả `/auth` lẫn `/auth/`, nên luật viết cho cả hai. Những cách viết khác đã thử (`//auth`, `/%61uth`, `/auth;x=1`, `/x/../auth`, `/AUTH`) bị Keycloak trả 400 hoặc 404. Địa chỉ nào dưới `/protocol/openid-connect/` không được mở đích danh thì bị chặn.
- Chỉ `GET` tới địa chỉ xin đăng nhập có route, và yêu cầu mang `response_mode`, `request` hoặc `request_uri` bị từ chối. Hai đường đầu đóng lại.
- `client_data` không bị chặn. Phần còn lại này được chủ dự án chấp nhận ngày 2026-12-26: chỉ người đã đăng nhập, tắt JavaScript, và mở một yêu cầu được dựng sẵn mới thấy trang.

Client `security-admin-console` của realm `master` vẫn mở được trang, nhưng chỉ ở loopback: `/admin` và `/realms/master` không bao giờ có route.

## Đường dẫn không được mở ra Internet

- `/admin/`: trang quản trị và Admin API.
- `/realms/master/`: đăng nhập của tài khoản quản trị.
- Cổng 9000: kiểm khoẻ và số đo.

`hostname-admin` đưa trang quản trị sang một địa chỉ khác, nhưng tài liệu Keycloak ghi rõ nó không chặn Admin API ở địa chỉ công khai. Việc chặn phải làm ở lớp biên.

## Nguồn

Tài liệu Keycloak ở nhãn `26.8.4`, đọc ngày 2026-12-26:

- Nhập realm: <https://www.keycloak.org/server/importExport>.
- Tên máy, địa chỉ nội bộ, trang quản trị ở tên máy riêng: <https://www.keycloak.org/server/hostname>.
- Đường dẫn nên và không nên mở: <https://www.keycloak.org/server/reverseproxy>.
- Theme và câu chữ: <https://www.keycloak.org/ui-customization/themes>, <https://www.keycloak.org/ui-customization/localization>.
- Audience, thời gian sống của token, chọn ngôn ngữ, tự đăng ký: Server Administration Guide, <https://www.keycloak.org/docs/latest/server_admin/>.
- Loại theme: <https://www.keycloak.org/ui-customization/themes>, mục "Theme types". Trang tài khoản: Server Administration Guide, "Account Console". Tài liệu đã đọc không nói cách tắt trang này theo realm; điều kiện nằm ở [`AccountLoader.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/services/resources/account/AccountLoader.java), và đã kiểm bằng container.
- Trang form_post: [`OIDCRedirectUriBuilder.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/protocol/oidc/utils/OIDCRedirectUriBuilder.java); `client_data`: [`SessionCodeChecks.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/services/resources/SessionCodeChecks.java). Danh sách "Executor" của Client Policies (<https://www.keycloak.org/docs/latest/server_admin/#client_policies>) không có mục nào hạn chế `response_mode`; trang <https://www.keycloak.org/securing-apps/specifications> ghi chế độ này là "Supported". Tắt tính năng: <https://www.keycloak.org/server/features>, `par:v1`.
- Nhập từng phần và ba giá trị của `ifResourceExists`, đặt mật khẩu, đổi bí mật của client: Server Administration Guide, mục "Admin CLI", <https://www.keycloak.org/docs/latest/server_admin/#admin-cli>. Tài liệu đã đọc không nói cách nào giữ `id`; đọc từ [`UsersResource.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/services/resources/admin/UsersResource.java) (`createUser` không đọc `id`), [`UsersPartialImport.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/partialimport/UsersPartialImport.java) (`create` chỉ sinh `id` khi thiếu; `remove` xoá người dùng khi `OVERWRITE`), [`AbstractPartialImport.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/partialimport/AbstractPartialImport.java) (ba cách), và đã kiểm bằng container.
- Địa chỉ quay lại: Server Administration Guide, "Basic settings" của client OIDC (dấu `*` chỉ ở cuối, còn lại so khớp từng ký tự). Địa chỉ sau đăng xuất: câu trợ giúp `validPostLogoutRedirectURIsHelp` của trang quản trị ("A value of '-' does not allow any post logout redirect URIs", "A value of '+' or an empty field uses the list of valid redirect URIs"), ở [`messages_en.properties`](https://github.com/keycloak/keycloak/blob/26.8.4/js/apps/admin-ui/maven-resources/theme/keycloak.v2/admin/messages/messages_en.properties); [`OIDCAdvancedConfigWrapper.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/protocol/oidc/OIDCAdvancedConfigWrapper.java), `getPostLogoutRedirectUris`, và [`OIDCConfigAttributes.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/server-spi-private/src/main/java/org/keycloak/protocol/oidc/OIDCConfigAttributes.java).
- Client tự thêm: tài liệu đã đọc không liệt kê; đọc từ mã nguồn (`RealmManager.java`, `setupAdminCli`) và kiểm bằng container.
