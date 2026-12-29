---
title: "Đơn vị 16a: Ứng dụng ví, hai ngôn ngữ và đăng nhập"
---

## Unit

- Số và tên: 16a, khung của ứng dụng ví trên web: tenant từ tên máy, hai ngôn ngữ, đăng nhập và đăng xuất.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 16a.
- Nhánh: `stage-1/16a-wallet-web-login`, tạo từ `main` ở commit `a97f4a1` (merge của pull request #37).
- Commit:
  - `feat: add wallet web app with server-side login and two languages`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 16a`: liên kết pull request.
  - `fix: register no after-logout address for the wallet web client`: địa chỉ sau đăng xuất, và câu chữ mà vòng soát lại nêu.
  - `docs: say which requests the origin check covers`: câu chữ về phép kiểm `Origin`, gồm một chú thích trong mã.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/39>. Kết quả CI của commit cuối xem ở pull request #39.

## What changed and why

Người dùng mẫu nay đăng nhập được vào ứng dụng ví bằng trình duyệt, qua Keycloak của tenant. Sau khi đăng nhập, trang chủ chỉ chào tên; số dư, chuyển tiền và thông báo thuộc Task 17.

- **`apps/wallet-web`** là ứng dụng Next.js mới. Server của nó giữ token; trình duyệt chỉ có một cookie đã mã hoá, mang tên của phiên. `getSession()`, `apiFetch()` và `assertSameOrigin()` là ba hàm mà Task 17 dùng.
- **Lát** có thêm container `wallet-web`. `slice.sh` nay dựng được cả ứng dụng trong `apps/`.
- **Địa chỉ quay lại** đăng ký ở Keycloak là đúng `/auth/callback`, thay cho mọi đường dẫn của ứng dụng. Client này không có địa chỉ nào sau đăng xuất, vì server tự kết thúc phiên ở Keycloak.
- **`libs/ts/platform-support`** nhập danh mục mã lỗi như một module JSON, vì bản đóng gói của Next.js không đọc được file YAML cạnh thư viện.

Lựa chọn thư viện, nơi giữ phiên và cookie nằm ở [0034](../../../docs/architecture/09-decisions/0034-wallet-web-auth-and-i18n-libraries.md), trạng thái `proposed`.

### Chủ dự án nên xem trước

1. **`SameSite` là `Lax`: lựa chọn của phiên điều phối theo [0027](../../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md), trái với lời khuyên `Strict` của RFC 10017.**
   - Lý do: `Strict` làm mất cookie khi đăng nhập bắt đầu từ một site khác trong lúc Keycloak còn phiên, và khi bấm một liên kết thường từ site khác. Yêu cầu đổi trạng thái từ site khác, trừ hai bước đăng nhập, đã bị phép kiểm `Origin` từ chối.
   - Cái giá: cookie đi kèm khi site khác dẫn trình duyệt tới đây bằng `GET`, nên không `GET` nào được đổi trạng thái, trừ hai bước đăng nhập (`/auth/login` ghi cookie của lần đăng nhập, `/auth/callback` mở phiên). `state` canh bước mở phiên.
2. **Phiên nằm trong bộ nhớ của server.** Khởi động lại thì mọi người phải đăng nhập lại, và ứng dụng chạy một bản sao cho tới khi có kho chung (Redis, chặng 2).
3. **Đăng xuất dựa vào một hành vi của Keycloak.** Server thu hồi refresh token, và Keycloak kết thúc phiên khi không còn client nào dùng nó. RFC 7009 không đòi điều này. Realm có thêm ứng dụng dùng chung phiên thì phải xét lại cách đăng xuất.
4. **Cookie `Secure` trên `http://alpha.localhost` mới thử với Chromium.** Firefox và Safari chưa thử; một bảng năm 2023 nói Safari từ chối cookie như vậy ở `localhost`.

### Khác với kế hoạch

| Khác | Lý do |
| --- | --- |
| Yêu cầu thiếu `Origin` cũng bị từ chối | Trình duyệt luôn gửi header này với phương thức ngoài `GET` và `HEAD`. Next.js cho qua trường hợp này |
| `Origin` được kiểm hai lần, ở `src/proxy.ts` và trong từng Server Action | Next.js trả 500 khi `Origin` sai, kế hoạch đòi 403; tài liệu của Next.js dặn không chỉ dựa vào proxy |
| Đăng xuất gọi Keycloak từ server, không chuyển trình duyệt tới đó | Cách chuẩn của OIDC đưa ID token vào địa chỉ của trình duyệt, trái với [0019](../../../docs/architecture/09-decisions/0019-ui-login-through-nextjs-server.md) |
| Client `wallet-web` không có địa chỉ quay lại sau đăng xuất; kế hoạch đòi đúng trang chủ | Phiên điều phối quyết ngày 2026-12-29: đăng xuất không đi qua trang của Keycloak nữa. Cái giá nếu sai: sau này muốn đăng xuất qua trình duyệt thì phải đăng ký lại địa chỉ |
| Tối đa năm lần đăng nhập mở cùng lúc, mỗi lần 30 phút (`WALLET_WEB_SIGN_IN_TIMEOUT_MS`) | Hai thẻ đăng nhập từng làm hỏng nhau; trang của Keycloak cũng sống 30 phút |
| `apiFetch` dùng `node:http`, không dùng `fetch` | `fetch` của Node bỏ qua `Host` mà không báo |
| Sửa `libs/ts/platform-support`, và đưa `jose`, `react`, `react-dom` vào `catalog` | Nêu ở trên; mỗi gói nay có hai nơi dùng |
| Tắt thống kê sử dụng của Next.js trong script và image | Next.js gửi thống kê mỗi lần build (<https://nextjs.org/telemetry>) |

## Evidence

### Test

```text
$ mise exec -- pnpm nx run-many -t lint typecheck test build -p wallet-web      # thoát 0
Tests  71 passed (71)     dòng 98,69%, nhánh 89,21%
$ bash scripts/nx-maven.sh test @wallet-platform/deploy
Tests  30 passed (30)
```

- 17 test mà kế hoạch nêu tên đều có. `test/wallet-web.test.ts` chạy **bản build thật** qua HTTP, với Keycloak và cổng API giả; các test khác gọi thẳng hàm.
- Không file nào bị loại khỏi phép đo độ phủ.
- Test được viết và chạy hỏng trước khi có mã. Riêng phần địa chỉ quay lại, lần chạy hỏng cho thấy `redirectUris` là `.../*` trong khi test đòi `.../auth/callback`.
- `noAddressIsAcceptedAfterLogoutEvenInARealmSeededBefore` chạy với Keycloak thật: đặt lại địa chỉ cũ thì Keycloak nhận nó (302); chạy lại script thì Keycloak từ chối cả trang chủ lẫn `/auth/callback` (400); chạy lần nữa không đổi gì. Test hỏng trước khi script được sửa.

### Test có bắt được lỗi không

31 lần, mỗi lần bỏ một luật, dựng lại ứng dụng, chạy lại test rồi hoàn nguyên. Cả 31 đều bị bắt:

| Nhóm | Luật bị bỏ |
| --- | --- |
| Đăng nhập | chữ ký của ID token; tham số `iss`; `nonce`; `state`; địa chỉ công khai cho trình duyệt; giới hạn thời gian cho cả lần trao đổi |
| Nhiều thẻ | giữ lần đăng nhập của thẻ khác; `state` lạ không xoá gì; mỗi lần dùng một lần; tối đa năm lần; hết hạn |
| Phiên | phiên của tenant khác bị từ chối; hai yêu cầu làm mới một lần; đăng nhập mới xoá phiên cũ |
| Đăng xuất | xoá phiên ở server; xoá trước khi gọi Keycloak; gọi Keycloak; báo và ghi log khi gọi hỏng; không có token trong địa chỉ |
| Lỗi của Keycloak | không đổ lỗi cho người dùng; không ghi chữ của người gửi vào log |
| `Origin` | so đủ scheme, tên máy, cổng; từ chối khi thiếu; kiểm trong proxy; kiểm cả ở địa chỉ của file; kiểm trong Server Action |
| Proxy | địa chỉ không giải mã được; yêu cầu Next.js tự gửi cho nó |
| `apiFetch` | gửi `Host` của tenant; không rời khỏi cổng API |

Ở lần chạy đầu tiên của đơn vị, khi mới có 16 luật, hai luật không bị bắt:

- **giới hạn cho cả lần trao đổi**: chưa test nào kiểm. Đã thêm `theLimitCoversAllCallsOfALoginTogether`;
- **phiên của tenant khác**: chỉ `theSessionOfOneTenantIsNoneOfAnother` bắt được, mà test này chạy trên bản build và lần đó không được chạy. Nay lần nào cũng chạy đủ.

### Trên lát

Lát mới, dữ liệu trống, chạy với mã của commit `3e56408`. Sau đó chỉ một giá trị mà `seed-identity.sh` đặt là đổi (địa chỉ sau đăng xuất), cùng chú thích và tài liệu; ứng dụng không dùng giá trị đó, và test với Keycloak thật ở trên kiểm nó. Riêng các lời gọi `curl` dưới đây là của lần chạy trước vòng soát; các phần sau là của lần chạy cuối.

```text
$ bash scripts/slice.sh up --all        # thoát 0
$ bash scripts/slice.sh status
wallet-web       running    healthy     (các container khác cũng khoẻ hoặc đã xong)
$ curl http://alpha.localhost:<WALLET_WEB_PORT>/                200
$ curl .../auth/login                                          303
  Location: http://alpha.localhost:<KEYCLOAK_PORT>/realms/alpha/protocol/openid-connect/auth?redirect_uri=...%2Fauth%2Fcallback&...&code_challenge_method=S256&...
  Set-Cookie: __Host-Http-wallet-sign-in=...; Path=/; ...; Secure; HttpOnly; SameSite=lax
$ curl .../health/live, .../health/ready                       200, 200
$ curl .../no-such-page                                        404
$ curl http://127.0.0.1:<WALLET_WEB_PORT>/                     404     (tên máy lạ)
$ curl -X POST -H 'Origin: http://evil.localhost' .../         403 {"code":"ORIGIN_NOT_ALLOWED",...}
```

Đăng nhập, đăng xuất qua HTTP với người dùng mẫu `an`:

| Tình huống | Kết quả |
| --- | --- |
| Lần đăng nhập đầu tiên sau `up --all` | vào được, trong giới hạn 2000 ms |
| Đăng xuất | về `/en`; Keycloak nhận `/revoke`; lần đăng nhập tới hỏi mật khẩu |
| Hai thẻ đăng nhập, điền thẻ cũ trước | cả hai đều vào được |
| Đăng xuất khi Keycloak bị tạm dừng | sau khoảng 2 giây về `/en?signOut=incomplete`, trang nói rõ; log có `Keycloak: DEPENDENCY_TIMEOUT`; lần đăng nhập tới không hỏi mật khẩu |
| Đăng xuất lần nữa khi Keycloak đã chạy lại | lần đăng nhập tới hỏi mật khẩu |
| JWT trong mọi thứ ứng dụng gửi cho trình duyệt | không có |

**Keycloak vừa khởi động có thể chậm hơn giới hạn.** `WALLET_WEB_IDENTITY_TIMEOUT_MS` (2000 ms) tính chung cho mọi lời gọi của một lần đăng nhập. Một lần chạy trước, lần đăng nhập đầu tiên đã vượt nó: người dùng điền đúng mật khẩu mà vẫn thấy "Chưa đăng nhập được", kèm lời báo hệ thống trả lời quá chậm; lần sau thì vào được. Lần chạy cuối không gặp. Không có mã làm nóng trước.

Bộ nhớ của lát sau các bước trên:

| Container | Dùng (MiB) | Giới hạn (MiB) |
| --- | --- | --- |
| `wallet-web` | 75 | 256 |
| `notification` | 65 | 256 |
| `postgres` | 120 | 512 |
| `api-gateway` | 206 | 512 |
| `wallet-ledger` | 218 | 512 |
| `schema-registry` | 313 | 512 |
| `mongodb` | 419 | 768 |
| `kafka` | 477 | 1024 |
| `keycloak` | 802 | 1024 |
| **Cả lát** | **2694** | |

**Chưa kiểm trên lát:** `apiFetch` gọi cổng API thật, vì chưa trang nào dùng nó. Test của nó dùng cổng giả; Task 17 là lần đầu nó gặp cổng thật.

### Proof IT-02

Chromium 159, người dùng mẫu `an`, bắt đầu từ trang tiếng Anh. Lần chạy cuối, có JavaScript; riêng hai dòng về thuộc tính cookie và `document.cookie` là của lần chạy trước vòng soát:

```text
/en, bấm "Sign in"         trang đăng nhập của Keycloak
điền tên và mật khẩu       về /en, trang chào "Hello, Nguyễn An"
cookie của ứng dụng        __Host-Http-wallet-session: Secure, HttpOnly, SameSite=Lax, Path=/
document.cookie            trống; localStorage và sessionStorage cũng trống
bấm "Sign out"             về /en, chưa đăng nhập; cookie không còn
34 câu trả lời của ứng dụng   không có JWT trong header hay thân
mọi địa chỉ đã gọi         không có JWT, id_token hay refresh_token
đăng nhập lại              Keycloak hỏi lại mật khẩu
```

Kết quả: đạt

Kịch bản tự động cho tiêu chí này là việc của Task 16b.

### Proof IT-07

Phần của ứng dụng ví, đọc chữ hiện trên trang trong trình duyệt, ở lần chạy trước vòng soát:

```text
/, /no-such-page           "Đây là môi trường thử nghiệm: không có tiền thật, không phải dịch vụ ví được cấp phép."
/en, /en/no-such-page      "This is a test environment: no real money, not a licensed wallet service."
```

Kết quả: đạt

Sau đó lát được gỡ cùng dữ liệu.

### `check.sh`

```text
$ bash scripts/check.sh        # thoát 0
== all checks passed
```

Lần chạy trước vòng soát bị chặn trên máy này vì Docker hết dải địa chỉ để tạo mạng cho test; lần này không còn.

## Sửa sau vòng soát

| Vòng soát thấy | Đã sửa |
| --- | --- |
| Đăng xuất đưa ID token ra trình duyệt | Server gọi điểm thu hồi token của Keycloak; test tìm mọi token trong mọi header và thân |
| Hai thẻ đăng nhập làm hỏng nhau; lần đăng nhập hết hạn trước trang của Keycloak | Giữ năm lần, mỗi lần 30 phút |
| Proxy không thấy Server Action gửi tới `/_next/static/...` | Bỏ `matcher`; trả 403 `ORIGIN_NOT_ALLOWED` ở mọi địa chỉ |
| Lỗi của Keycloak bị báo là "chưa đăng nhập" | Thành `UPSTREAM_UNAVAILABLE`, có dòng log |
| `GET /%E0%A4%A` trả 500 | Proxy trả 404 |
| Keycloak còn đăng ký một địa chỉ sau đăng xuất mà không ai dùng | `seed-identity.sh` đặt `-`, tức không có; realm đã nạp trước đó được sửa khi chạy lại |
| Câu "không `GET` nào được đổi trạng thái" bỏ sót hai bước đăng nhập | Nêu cả hai, và `state` canh bước mở phiên |
| Thiếu bộ nhớ của cả lát; thiếu kết quả lưu lại của phép bỏ luật | Có ở trên |

## Docs touched

- `docs/architecture/09-decisions/0034-wallet-web-auth-and-i18n-libraries.md`: trang mới.
- `docs/architecture/09-decisions/0025-transfer-rules-stage-1.md`: điểm 19 (`Host`) và điểm 20 (`SameSite`, tiền tố, cookie `Secure`) có kết quả tra.
- `docs/architecture/workspace.dsl`, `c4-views.md`: ứng dụng ví nói chuyện với Keycloak.
- `docs/topics/frontend/nextjs.md`: nội dung đầu tiên của trang.
- `docs/topics/identity-security/keycloak.md`, `docs/how-to/run-the-slice.md`, `docs/how-to/run-checks.md`, `apps/wallet-web/README.md`, `libs/ts/platform-support/README.md`, `CLAUDE.md`.

## Self-check questions

1. Ứng dụng ở `alpha.localhost:13000`, Keycloak ở `alpha.localhost:18080`. Hai địa chỉ này có cùng origin không, có cùng site không? Điều đó ảnh hưởng thế nào tới `SameSite`?
2. Vì sao trình duyệt và server của ứng dụng gọi Keycloak ở hai địa chỉ khác nhau, mà `iss` của token vẫn chỉ có một giá trị?
3. PKCE, `state` và `nonce`: mỗi thứ chặn kiểu tấn công nào?
4. ID token lấy thẳng từ Keycloak. Vì sao vẫn kiểm chữ ký của nó?
5. Chép cookie phiên, rồi người dùng đăng xuất. Cookie đã chép còn dùng được không? Nếu token nằm ngay trong cookie thì sao?
6. Mười yêu cầu cùng tới khi token vừa hết hạn. Keycloak nhận mấy lần làm mới, và vì sao gửi cả mười thì có thể hỏng?
7. Đăng xuất chuẩn của OIDC chuyển trình duyệt tới Keycloak kèm `id_token_hint`. Vì sao ứng dụng này gọi từ server, và khi Keycloak không trả lời thì phiên nào còn sống?
8. Vì sao `redirectUris` là `/*` thì nguy hiểm hơn một địa chỉ chính xác?

## Owner result

Chưa có.

## Review hours

Chưa có.
