---
title: "Đơn vị 05a: realm Keycloak, theme và file tenant"
---

## Unit

- Số và tên: 05a, realm Keycloak, theme và file tenant.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 5a.
- Nhánh: `stage-1/05a-keycloak-realms`, tạo từ `main` ở commit `b663c82` (merge của pull request #21).
- Commit:
  - `feat: add keycloak realms, login theme and tenant files`: toàn bộ thay đổi và bản ghi này.
  - `ci: print the output of every nx task in the check job`: log của CI cho thấy test nào đã chạy.
  - `docs: record pull request and ci evidence for stage 1 task 5a`: liên kết pull request và bằng chứng từ CI.
  - `fix: disable the account console and harden realm tests`: bốn điểm của vòng soát, xem "Vòng sửa 1".
  - `docs: record the exemption for script-only keycloak frames`: quyết định của phiên điều phối về ba file chỉ có script.
  - `docs: record the keycloak form_post page as an open item`: xem "Vòng sửa 2".

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/22>. Kết quả CI của commit cuối xem ở pull request #22.

## What changed and why

Lát nay có realm `alpha` với trang đăng nhập hai ngôn ngữ ghi rõ là môi trường thử nghiệm. Mọi service về sau xác thực token do realm này cấp. Gói `@wallet-platform/test-support` bật một Keycloak thật có hai tenant trong container và cấp token đúng, hết hạn, thiếu audience và sai issuer cho test.

Giải thích: [Keycloak](../../../docs/topics/identity-security/keycloak.md). Cách dùng: [Chạy lát trên máy](../../../docs/how-to/run-the-slice.md).

### Chủ dự án nên xem trước

1. **`admin-cli` được khai trong file realm chỉ để tắt cấp token bằng mật khẩu.** Keycloak tự thêm client này vào mọi realm, với chế độ đó bật.
2. **Hồ sơ người dùng của realm khác mặc định.** Keycloak đòi tên đăng nhập từ 3 ký tự và đòi cả họ lẫn tên; người dùng mẫu `an` có 2 ký tự và một tên hiển thị. File realm hạ mức xuống 2 ký tự và bỏ bắt buộc `lastName`. Tên hiển thị nằm ở `firstName`, nên claim `name` của token bằng `displayName`.
3. **`KC_HOSTNAME` áp cho cả máy chủ.** Đủ cho một tenant. Khi hai tenant có tên máy riêng chạy trên cùng một Keycloak, mỗi realm phải đặt frontend URL riêng.

### Chủ dự án cần quyết

**Ba file của Keycloak được miễn dòng môi trường thử nghiệm.** Phiên điều phối đã quyết ngày 2026-12-26; chủ dự án có thể đổi.

- *Quyết định:* điều cấm 4 nói về thứ người dùng nhìn thấy. Mọi trang dưới `/realms/<id>/` của realm triển khai có nội dung nhìn thấy được phải có dòng thông báo. Ba file `login-status-iframe.html`, `3p-cookies/step1.html`, `3p-cookies/step2.html`, dưới `/protocol/openid-connect/`, được miễn đích danh, chừng nào test còn chứng minh chúng không có chữ.
- *Lý do:* chúng được nạp trong khung ẩn để kiểm phiên, chỉ chứa script, và theme không sửa được chúng. Chặn chúng có thể làm hỏng bước kiểm phiên của luồng đăng nhập mà không được lợi gì nhìn thấy được.
- *Cái giá nếu sai:* một bản Keycloak mới thêm chữ vào một trong ba file; khi đó test hỏng và việc miễn được xét lại. Hoặc chủ dự án hiểu điều cấm là áp cho mọi phản hồi HTML; khi đó phải làm theo phương án khác.
- *Phương án khác:* chặn ba đường dẫn ở lớp biên (Task 23a, Task 24) rồi kiểm lại luồng đăng nhập.

**Trang form_post của Keycloak: chưa đạt, còn mở.** Phiên điều phối đã quyết ngày 2026-12-26: trang này **không** được miễn.

- *Lý do:* trình duyệt tắt JavaScript thì trang hiện chữ mà không có dòng thông báo. Miễn nó là tạo ngoại lệ cho điều cấm 4, và chỉ chủ dự án làm được việc đó.
- *Việc phải làm:* chặn trước khi lộ ra ngoài loopback. Task 23a chặn ở lớp biên, Task 24 kiểm từ đầu tới cuối.
- *Cái giá nếu sai:* có một đường vòng không chặn được ở lớp biên; khi đó Task 23a dừng, và chủ dự án phải chọn giữa miễn trang này và cách khác.

### Lựa chọn khi làm

- **Audience là `wallet-api` ở cả hai tenant.** Issuer phân biệt tenant, `aud` phân biệt API. Mapper gắn thẳng vào client; một client scope riêng chưa cần khi chỉ có một ứng dụng.
- **`wallet-web` bắt buộc PKCE S256** (0019) và chưa có địa chỉ quay lại nào, nên chưa đăng nhập được qua nó trước Task 5b.
- **Theme chỉ thay `footer.ftl`**, chỗ Keycloak dành cho phần chân của hộp đăng nhập, thay vì chép cả trang.
- **Người dùng được nạp cùng file realm** khi `withUsers: true`, không qua lời gọi Admin API.
- **Test dùng `start-dev`**, lát dùng `start`. Trong test, issuer theo địa chỉ của container vì cổng chỉ biết sau khi bật.
- **`yaml` chuyển vào `catalog`**, vì gốc và hai gói workspace cùng dùng.
- **Script cài của `ssh2`, `cpu-features`, `protobufjs` bị tắt** trong `allowBuilds`. Hai gói đầu biên dịch phần tăng tốc mà `ssh2` chạy được khi thiếu; gói thứ ba chỉ in cảnh báo.
- **Prettier nay kiểm cả `deploy/`**, nên `deploy/compose/infra.yaml` đổi dấu nháy kép sang nháy đơn. Nội dung thật chỉ đổi ở phần `keycloak`.

- **`pnpm-lock.yaml` vào danh sách cho phép của `slice.test.sh`.** Lần chạy `check.sh` đầu tiên hỏng ở bước "shell: tests": Testcontainers kéo theo gói npm `docker-compose`, và phần quét theo chữ thấy tên gói trong file khoá. File khoá không chạy gì, nên nó được thêm vào danh sách kèm lý do, đúng cách mà Global Constraints nêu. *Cái giá nếu sai:* không có lời gọi thật nào nằm được trong file khoá. Mã của task không dùng phần Compose của Testcontainers.

- **CI in đầu ra của mọi task Nx** (`--output-style=static` trong `check.sh`, chỉ khi có `NX_BASE`). Trước đó Nx giấu đầu ra của task đạt, nên log không cho biết test với Keycloak đã chạy hay bị bỏ qua. Log dài hơn, chủ yếu do Maven.

### Test thêm ngoài kế hoạch

- `missingDockerFailsWithAClearMessage`, `silentDockerFailsInsteadOfHanging`: thiếu Docker thì hỏng ngay với thông báo rõ.
- `tenantRealmsDifferOnlyInTheirNames`: `beta` cùng cấu hình với `alpha`.
- `composeKeycloakHostnameIsTheOriginOfTheLocalIssuer`: `KC_HOSTNAME` khớp với file tenant.
- `walletWebAudienceMatchesTenantsFiles`: audience trong realm khớp với file tenant.

### Container phụ của Testcontainers

Testcontainers cho Node 12.2.3 bật thêm một container Ryuk để dọn khi tiến trình test chết giữa chừng. Image của nó ghim kèm digest ở `RYUK_IMAGE`, là biến mới; dòng "Biến image" của kế hoạch đã thêm nó. Theo mã nguồn (`reaper.ts`), nó nhận đúng một bộ lọc: nhãn `org.testcontainers.session-id` của phiên. Nếu trên máy đang có Ryuk của một dự án Node khác, thư viện dùng lại Ryuk đó và nhãn phiên của nó.

## Evidence

Ngày chạy và ngày tra: 2026-12-26. Windows, Git Bash, trừ khi ghi khác.

### Tra tài liệu (Step 1)

Tài liệu và mã nguồn Keycloak đọc ở nhãn `26.8.4`, là phiên bản đang ghim.

| Câu hỏi | Trả lời | Nguồn |
| --- | --- | --- |
| Nhập realm lúc khởi động | `--import-realm`, file `<realm>-realm.json` trong `/opt/keycloak/data/import`; realm đã có thì bỏ qua | <https://www.keycloak.org/server/importExport> |
| Người dùng nhập có giữ `id` không | Có | `DefaultExportImportManager.java` (`addUser(newRealm, userRep.getId(), ...)`), và lần chạy dưới đây |
| Issuer công khai khi gọi từ bên trong | `hostname` là URL đầy đủ, `hostname-backchannel-dynamic=true` | <https://www.keycloak.org/server/hostname> |
| Client tự thêm | Tài liệu đã đọc không liệt kê. Mã nguồn: `setupAdminCli` bật direct access grant | `RealmManager.java`, và lần chạy dưới đây |
| Thêm audience | Mapper `oidc-audience-mapper`, `included.custom.audience` | Server Administration Guide, "Audience support"; `AudienceProtocolMapper.java` |
| Thời gian sống token của một client | Thuộc tính `access.token.lifespan` | Server Administration Guide, "Advanced settings"; `OIDCConfigAttributes.java` |
| Tắt tự đăng ký | `registrationAllowed: false`; trang đăng ký ở `/realms/<id>/login-actions/registration` | Server Administration Guide, "Enabling user registration"; `LoginActionsService.java` |
| Theme kế thừa, hai ngôn ngữ | `parent=keycloak.v2`, `footer.ftl`, `messages/messages_<ngôn ngữ>.properties` | <https://www.keycloak.org/ui-customization/themes>, <https://www.keycloak.org/ui-customization/localization> |
| Chọn ngôn ngữ | `ui_locales` (ứng dụng truyền), `kc_locale` (liên kết trên trang) | Server Administration Guide, "User locale selection"; `LocaleSelectorProvider.java` |
| Trang quản trị, realm `master` | `/admin/`, `/realms/master/`: chỉ mở nội bộ. `hostname-admin` đổi địa chỉ trang quản trị nhưng **không chặn** Admin API ở địa chỉ công khai; phải chặn ở lớp biên | <https://www.keycloak.org/server/reverseproxy>, <https://www.keycloak.org/server/hostname> |
| Testcontainers cho Node | Dùng `GenericContainer`; npm không có gói `@testcontainers/keycloak` | <https://node.testcontainers.org/configuration/> và tài liệu ở nhãn `v12.2.3` |
| Test dài trong Vitest | Tham số thời gian của `beforeAll`, `afterAll` | <https://vitest.dev/api/hooks>: mặc định 10 giây |

Client của một realm thử chỉ khai `wallet-web`, đọc qua Admin API trên container `26.8.4`; người dùng thử nhập với `id` `7d9f3a52-…`:

```text
account                  directAccessGrantsEnabled=false public=true
account-console          directAccessGrantsEnabled=false public=true
admin-cli                directAccessGrantsEnabled=true public=true
broker                   directAccessGrantsEnabled=false public=false
realm-management         directAccessGrantsEnabled=false public=false
security-admin-console   directAccessGrantsEnabled=false public=true
wallet-web               directAccessGrantsEnabled=false public=false secret=generated
[ '7d9f3a52-1c84-4f0e-9b3e-5a2c8f6d1e01 an' ]
```

### An toàn công khai và test hỏng trước (Step 2)

Bản nháp đầu tiên của `startTwoTenantKeycloak` và `realms.test.ts`, đã `git add`:

```text
$ bash scripts/check-public-safety.sh
public-safety: no violations
```

Trước khi có mã của gói hỗ trợ, `libs/ts/test-support`: `Test Files 3 failed (3)`, lỗi `Cannot find module '../src/index'`. `deploy`: `realms.test.ts` không nạp được gói; `composeKeycloakHostnameIsTheOriginOfTheLocalIssuer` hỏng vì chưa có `KC_HOSTNAME`. Các file dữ liệu (realm, tenant) được viết trước test của chúng, nên bốn test còn lại của `tenants-files.test.ts` đạt ngay lần đầu.

### Test bắt được lỗi cài thử

Bỏ `admin-cli` khỏi `alpha-realm.json`, rồi hoàn nguyên:

```text
× noRunningDeployedRealmAllowsPasswordGrant
AssertionError: alpha: expected [ 'admin-cli', 'test-token', …(2) ] to deeply equal [ 'test-token', …(2) ]
```

### Proof IT-08

Phạm vi: trang đăng nhập và realm. Phần giao diện ví thuộc Task 16a.

`realmsDoNotAllowSelfRegistration_IT08` đạt. Đặt `registrationAllowed` thành `true` thì test hỏng ở thuộc tính của realm. Tạm bỏ khẳng định đó thì test hỏng ở HTML, với liên kết `<a href="/realms/alpha/login-actions/registration?...">`. Đã hoàn nguyên cả hai.

Kết quả: đạt

### Proof IT-07

Phạm vi: trang đăng nhập. Phần giao diện ví thuộc Task 16a.

`loginPageShowsTestEnvironmentNotice_IT07` đạt với `ui_locales=vi` và `ui_locales=en`; câu đọc từ file thông điệp của theme. Đã mở trang bằng trình duyệt trên lát, bản tiếng Anh: dòng thông báo nằm ở chân hộp đăng nhập.

Kết quả: đạt

### Issuer từ hai phía (Step 4)

```text
$ bash scripts/slice.sh down --volumes && bash scripts/slice.sh up
(bốn container healthy)
từ máy, http://alpha.localhost:18080/realms/alpha/.well-known/openid-configuration
"issuer":"http://alpha.localhost:18080/realms/alpha"
"jwks_uri":"http://alpha.localhost:18080/realms/alpha/protocol/openid-connect/certs"
từ container postgres của lát, http://keycloak:8080/realms/alpha/.well-known/openid-configuration
"issuer":"http://alpha.localhost:18080/realms/alpha"
"jwks_uri":"http://keycloak:8080/realms/alpha/protocol/openid-connect/certs"
```

Hai giá trị giống nhau và bằng `issuer` trong `tenants.local.yaml`. `jwks_uri` nội bộ trả `HTTP/1.1 200 OK` từ container. Client của `alpha` trên lát: bảy client như bảng ở trên, mọi `directAccessGrantsEnabled` là `false`; realm không có người dùng.

### Dọn dẹp

Một lần chạy test cố ý không gọi `stop()`: 25 giây sau khi tiến trình kết thúc, container Keycloak và Ryuk đều đã biến mất. Danh sách container, volume và mạng của Docker giống từng dòng với trước khi bắt đầu task.

### Ổ đĩa và bộ nhớ

Ổ đĩa: trên cả hai ngưỡng của thiết kế mục 3, trước và sau khi tải `RYUK_IMAGE`. Bộ nhớ của lát ngay sau khi bật: Keycloak 639 MiB, MongoDB 395 MiB, Kafka 341 MiB, PostgreSQL 97 MiB, tổng khoảng 1.473 MiB; đạt ngân sách 8 GB. Task không thêm container nào vào lát.

### Toàn bộ kiểm tra (Step 5)

```text
$ mise exec -- pnpm nx show projects
[..., "@wallet-platform/test-support", ..., "@wallet-platform/deploy", ...]
$ bash scripts/check.sh; echo exit=$?        (lần đầu)
FAIL calls Compose outside the wrapper of scripts/slice.sh: pnpm-lock.yaml:3874:  docker-compose@1.5.0:
slice.test.sh: 3 failed
exit=1
$ bash scripts/check.sh; echo exit=$?        (sau khi thêm pnpm-lock.yaml vào danh sách cho phép)
slice.test.sh: ok, every Docker call is limited to the project wallet-platform
== all checks passed
exit=0
```

### Test với Keycloak chạy trên Linux của CI

Job `check` chạy trên `ubuntu-26.04` bản `20261214.36.1`; [readme của image](https://github.com/actions/runner-images/blob/ubuntu26/20261214.36/images/ubuntu/Ubuntu2604-Readme.md) ghi có sẵn Docker Server 29.4.2. Log của [lần chạy 51895691703](https://github.com/TungPH7/wallet-platform/actions/runs/51895691703/job/160447209249), commit `c83adb9`:

```text
> nx run @wallet-platform/test-support:test
 ✓ test/container-image.test.ts (1 test) 5ms
 ✓ test/docker.test.ts (2 tests) 71ms
 ✓ test/two-tenant-keycloak.test.ts (2 tests) 57007ms
 Test Files  3 passed (3)
      Tests  5 passed (5)
> nx run @wallet-platform/deploy:test
 ✓ test/tenants-files.test.ts (5 tests) 153ms
 ✓ test/realms.test.ts (5 tests) 52067ms
 Test Files  2 passed (2)
      Tests  10 passed (10)
== all checks passed
```

Không test nào bị bỏ qua.

### Vòng sửa 1

Vòng soát độc lập kết luận đạt, với bốn điểm nhỏ. Cả bốn đã sửa.

**1. Trang tài khoản không có dòng môi trường thử nghiệm.** Quy tắc: mọi trang dưới `/realms/<id>/` của realm triển khai có nội dung nhìn thấy được phải có dòng này. Các loại trang, theo <https://www.keycloak.org/ui-customization/themes> và mã nguồn ở nhãn `26.8.4`:

| Trang | Client đứng sau | Có dòng thông báo |
| --- | --- | --- |
| Đăng nhập, lỗi, đăng xuất, thiết bị, quên mật khẩu, đăng ký, broker, 404 | client gọi tới, hoặc không có | Có, qua `footer.ftl` |
| Trang tài khoản `/account` và REST API của nó | `account`; trang đăng nhập bằng `account-console` | Không: nay tắt, trả 404 |
| `login-status-iframe.html`, `3p-cookies/step1.html`, `3p-cookies/step2.html` | không | Không: [miễn theo quyết định của phiên điều phối](#chủ-dự-án-cần-quyết) |
| Trang form_post, khi `response_mode` là `form_post` hoặc `form_post.jwt` | mọi client có địa chỉ quay lại hợp lệ, gồm `security-admin-console` có sẵn | Không: **chưa đạt, mở: chặn trước khi lộ ra ngoài loopback (Task 23a)** |

Tài liệu đã đọc không nói cách tắt trang tài khoản theo realm. [`AccountLoader.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/services/resources/account/AccountLoader.java) trả "account management not enabled" khi client `account` thiếu hoặc bị tắt, nên hai file realm khai `account` và `account-console` với `enabled: false`. Khai riêng `account-console` thì Keycloak dừng lúc nhập với `Duplicate resource error`.

`scriptOnlyFramesShowNoText_IT07` giữ điều kiện miễn: bỏ thẻ `script`, `style` và ghi chú thì phần chữ còn lại phải rỗng. Để thấy test hỏng, trang đăng nhập được tạm thêm vào danh sách, rồi hoàn nguyên:

```text
× scriptOnlyFramesShowNoText_IT07
AssertionError: /protocol/openid-connect/auth?client_id=wallet-web&...: expected 'Đăng nhập vào Alpha Wallet...' to be ''
      Tests  1 failed | 8 passed (9)
(sau khi hoàn nguyên)
      Tests  9 passed (9)
```

Test trên file realm cũ, rồi trên file mới:

```text
× accountConsoleIsNotServed_IT07
× realmFilesDisableTheAccountConsole
AssertionError: alpha/account: expected 200 to be 404
AssertionError: account in alpha-realm.json: expected undefined to be false
      Tests  2 failed | 6 passed (8)
(sau khi tắt hai client)
      Tests  8 passed (8)
(sau khi thêm test của ba tài liệu chỉ có script)
      Tests  9 passed (9)
```

`everyPageReachableWithoutLoginShowsTestEnvironmentNotice_IT07` đạt ngay trên file cũ. Cho `footer.ftl` chỉ in dòng thông báo ở trang đăng nhập thì nó hỏng ở trang lỗi của client không tồn tại. Đã hoàn nguyên.

Lát, sau `slice.sh down --volumes` và `up`: issuer từ máy và từ container vẫn là `http://alpha.localhost:18080/realms/alpha`; bảy client đều có `directAccessGrantsEnabled=false`; `/realms/alpha/account`, `/account/`, `/account/v1alpha1` trả 404 kèm dòng thông báo.

**2. Dòng "Dữ liệu mẫu" của kế hoạch** nay nói `displayName` nằm ở `firstName`.

**3. Khoá bị cấm trong file realm.** Test nay hỏng với mọi khoá có tên chứa `secret`, `password` hay `credential`, trừ `resetPasswordAllowed` (một công tắc). Cài thử ba khoá, rồi hoàn nguyên:

```text
× realmFilesHoldNoUserOrSecret
AssertionError: alpha-realm.json: expected [ 'client.secret.rotated', …(2) ] to deeply equal []
+   "client.secret.rotated",
+   "bindCredential",
+   "clientSecret",
```

**4. Keycloak không khởi động được thì lỗi nói vì sao.** Bản nháp ngoài repo có hai người dùng trùng `id`. Test hỏng sau 35 giây thay vì chờ hết 180 giây (cắt bớt):

```text
Keycloak did not start: Container exited during HTTP healthCheck, last 50 logs: ...
INFO  [...ImportUtils] (main) Realm 'untrusted' imported
ERROR [...ExecutionExceptionHandler] (main) ERROR: Failed to start server in (development) mode
ERROR [...ExecutionExceptionHandler] (main) ERROR: Duplicate resource error
```

Khi hết thời gian mà container vẫn chạy, lỗi kèm những dòng log cuối. Mọi mật khẩu sinh lúc chạy được thay bằng `***`; `startFailureShowsTheLastOutputWithoutSecrets` kiểm điều này.

### Vòng sửa 2

Vòng soát lại tìm ra một trang thứ tư không có dòng thông báo, và một nguồn thiếu liên kết cố định. Liên kết đã thêm. Trang được ghi là việc còn mở.

**Tái hiện.** Một container Keycloak `26.8.4` nạp ba realm: `alpha` đúng file của nhánh; `gamma` là bản sao ngoài repo có thêm địa chỉ quay lại cho `wallet-web` và một người dùng thử; `delta` là `gamma` có thêm một client policy. Trang trả về, rút gọn:

```text
<TITLE>OIDC Form_Post Response</TITLE> ... <BODY Onload="document.forms[0].submit()">
<NOSCRIPT> <P>JavaScript is disabled. We strongly recommend to enable it. Click the button below to continue .</P>
<INPUT name="continue" TYPE="SUBMIT" VALUE="CONTINUE" /> </NOSCRIPT>
```

| Yêu cầu tới địa chỉ xin đăng nhập, `GET` và `POST` như nhau trừ khi ghi khác | Trả về |
| --- | --- |
| `alpha`, `security-admin-console`, `form_post`, `prompt=none` | 200, trang form_post |
| `alpha`, `wallet-web` (chưa có địa chỉ quay lại) | 400, có dòng thông báo |
| `gamma`, `wallet-web`, `form_post` hoặc `form_post.jwt`, `prompt=none` | 200, trang form_post |
| như trên, không `prompt` nhưng scope sai, `response_type` sai, hoặc thiếu PKCE | 200, trang form_post |
| `form_post` hợp lệ, không `prompt` | 200, trang đăng nhập có dòng thông báo; đăng nhập xong thì là trang form_post |
| `client_id` lạ, `redirect_uri` sai hoặc thiếu | 400, có dòng thông báo |
| `query`, `query.jwt`, `fragment` | 302, không có trang |
| chế độ chỉ nằm trong `request` (JWT không ký) | 200, trang form_post |
| chế độ gửi trước qua PAR bằng `security-admin-console`, rồi `request_uri` (chỉ thử `GET`) | 200, trang form_post |
| `/login-actions/authenticate`, `required-action`, `registration`, `reset-credentials` với `client_data` chứa `form_post` (chỉ thử `GET`) | chưa đăng nhập (chỉ thử `authenticate`): 400, có dòng thông báo; đã đăng nhập: 200, trang form_post |

**Có thiết lập nào của Keycloak chặn được không: không tìm thấy.** Tra ngày 2026-12-26, tài liệu và mã nguồn ở nhãn `26.8.4`:

- Trang <https://www.keycloak.org/securing-apps/specifications> chỉ ghi "OAuth 2.0 Form Post Response Mode", "Supported". Toàn bộ tài liệu ở nhãn này không có thiết lập nào của realm hay client nói tới `form_post`.
- Client Policies (<https://www.keycloak.org/docs/latest/server_admin/#client_policies>): mục gần nhất trong danh sách executor là "Enforce Response Type of OIDC Hybrid Flow including ID Token used as detached signature", nói về `response_type`. [`SecureResponseTypeExecutor.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/services/clientpolicy/executor/SecureResponseTypeExecutor.java) với `response_type=code` chỉ nhận `response_mode=jwt`. Đã thử trên `delta`: đăng nhập bình thường bị từ chối (`invalid_request`), còn yêu cầu `form_post` **vẫn trả trang form_post**, vì [`AuthorizationEndpoint.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/protocol/oidc/endpoints/AuthorizationEndpoint.java) gửi lỗi của policy về client theo đúng chế độ được xin.
- [`OIDCRedirectUriBuilder.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/protocol/oidc/utils/OIDCRedirectUriBuilder.java) chọn trang theo chế độ, không đọc thiết lập nào.

**Rà các trang khác dựng ngoài theme.** Tìm mọi chỗ dựng HTML trong `services` và `saml-core` của nhãn này, rồi gọi 43 địa chỉ bằng `GET` và 25 bằng `POST` trên `alpha`, không đăng nhập: đăng xuất và xác nhận đăng xuất, thiết bị, CIBA, PAR, token, introspect, userinfo, revoke, certs, đăng ký client, broker, SAML, docker, authz, `.well-known`, `login-actions`. Mọi phản hồi HTML có dòng thông báo; phần còn lại là JSON hoặc thân rỗng.

Mã nguồn còn hai trang viết cứng khác dưới `/realms/<id>/`, không mở được ở realm này:

- [`BaseSAML2BindingBuilder.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/saml-core/src/main/java/org/keycloak/saml/BaseSAML2BindingBuilder.java) hiện "Redirecting, please wait." khi trả lời một client hay nhà cung cấp danh tính SAML. Realm không có cái nào.
- [`SpnegoAuthenticator.java`](https://github.com/keycloak/keycloak/blob/25276dfef2cd63ca74882346ba44a4d90cf31488/services/src/main/java/org/keycloak/authentication/authenticators/browser/SpnegoAuthenticator.java), cho đăng nhập Kerberos. Realm không cấu hình Kerberos.

Thêm một trong hai vào realm thì phải xét lại quy tắc.

### Việc còn mở

- **Trang form_post không có dòng thông báo.** Chặn ở Task 23a, trước khi có route tới `/realms/<id>`; kiểm ở Task 24.
- Chặn theo tên tham số không thấy được chế độ nằm trong `request`, trong yêu cầu đã gửi qua PAR, và trong `client_data`. Hai đường đầu chặn được bằng cách từ chối cả tham số và địa chỉ PAR, nếu ứng dụng ví không dùng chúng (Task 5b chọn). `client_data` thì chính Keycloak đặt vào địa chỉ của trang đăng nhập, nên không từ chối cả tham số được; chưa có cách chặn đã kiểm.

### Chưa chạy, chưa xác nhận

- Docker Desktop tắt thật: Docker trên máy dùng chung nên không tắt. Hai test về thiếu Docker dùng một kết nối giả.
- Đăng nhập trọn vẹn qua `wallet-web`: cần địa chỉ quay lại và người dùng của Task 5b.
- Đặt frontend URL riêng cho từng realm.

## Docs touched

- `docs/topics/identity-security/keycloak.md`: viết trang kiến thức.
- `docs/how-to/run-the-slice.md`: realm, issuer, trang quản trị.
- `docs/how-to/run-checks.md`: test chạy container thật và các biến giới hạn thời gian.
- `docs/STATUS.md`: sinh lại.
- `CLAUDE.md`: bản đồ thư mục.
- `changes/stage-1/plan.md`: `RYUK_IMAGE` ở dòng "Biến image"; `displayName` ở dòng "Dữ liệu mẫu"; kiểm tra trang tài khoản ở Task 23a và Task 24, kèm quy tắc, ba file được miễn, và việc chặn trang form_post.

## Self-check questions

1. Vì sao `iss` phải giống nhau dù service và trình duyệt gọi Keycloak ở hai địa chỉ?
2. Vì sao test về direct access grant hỏi realm đang chạy thay vì đọc file realm?
3. Sửa `alpha-realm.json` rồi chạy lại `up`: realm có đổi không? Vì sao?
4. Token hết hạn, token thiếu audience, token của issuer lạ: mỗi loại chứng minh resource server kiểm điều gì?
5. Tiến trình test bị giết giữa chừng thì ai xoá container, và làm sao nó không xoá nhầm container của dự án khác?

## Owner result

Chưa có.

## Review hours

Chưa có.
