---
title: "Đơn vị 14: API đọc thông báo"
---

## Unit

- Số và tên: 14, API đọc thông báo và thư viện TypeScript `platform-support`.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 14.
- Nhánh: `stage-1/14-notification-api`, tạo từ `main` ở commit `cc6def2` (merge của pull request #35).
- Commit:
  - `feat: add notification read API`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 14`: liên kết pull request.
  - Vòng sửa 1: `fix: refuse tokens of another header type in the notification service`.
  - Vòng sửa 2, chỉ sửa câu chữ: `docs: state where the token and language checks differ from java`.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/36>. Kết quả CI của commit cuối xem ở pull request #36.

## What changed and why

Người nhận tiền nay đọc được thông báo của mình: `GET /v1/notifications` trả thông báo của người gọi trong tenant của token, mới nhất trước.

- **`services/notification`** có thêm controller, phần kiểm access token (`src/auth/`) và dạng lỗi chung (`src/problem/`). Handler mới tự động cần token; handler nào mở thì phải ghi `@Public()`.
- **`libs/ts/platform-support`** là thư viện mới, để Task 16a và 17 dùng lại: đọc file tenant, tra danh mục mã lỗi, chọn ngôn ngữ từ `Accept-Language`. Script `build` chép `contracts/errors/error-codes.yaml` vào `dist/`, nên câu chữ chỉ có một nguồn.
- **Lát**: container `notification` nhận file tenant qua `WALLETPLATFORM_TENANTS_FILE`.

Bảng luật của token áp cho cả phần Java lẫn service này; vài chỗ hai bên vẫn khác nhau. Lựa chọn thư viện và các chỗ khác đó nằm ở [0031](../../../docs/architecture/09-decisions/0031-access-token-checks.md#service-viết-bằng-nestjs), vẫn là `proposed`.

### Chủ dự án nên xem trước

1. **Dự án chọn `jose`, không dùng gói chính thức mới `@nestjs/authentication`.** Gói đó từ chối địa chỉ khoá không phải `https`, còn trong mạng nội bộ địa chỉ của Keycloak là `http`.
2. **Service này không có khoảng nghỉ 5 giây sau khi tải khoá hỏng như bên Java.** Keycloak khoẻ lại là vào được ngay; đổi lại, khi Keycloak treo, mỗi yêu cầu cần khoá chờ tới hết giới hạn 2 giây.
3. **Có ba mã lỗi ngoài bốn mã của kế hoạch**, xem mục "Khác với kế hoạch".

### Khác với kế hoạch

| Thêm | Lý do |
| --- | --- |
| `NOT_FOUND`, `METHOD_NOT_ALLOWED` | Phiên điều phối quyết: đường dẫn lạ và phương thức sai cũng trả dạng lỗi chung, như sổ cái |
| `UPSTREAM_UNAVAILABLE` | Không nối được Keycloak thì không phải hết giờ. Hợp đồng và 0031 đã có mã này |
| `preferredLocale` trong thư viện | Mọi bên dùng danh mục lỗi đều phải chọn ngôn ngữ, và nên chọn giống Java |
| `ajv` và `@vitest/coverage-v8` vào `catalog` | Hai gói nay cùng dùng |

### Thư viện kiểm token

Tra ngày 2026-12-28. Điều kiện của kế hoạch: tải khoá ở một địa chỉ khác `issuer`.

| Thư viện | Kết quả |
| --- | --- |
| [`jose` 6.3.1](https://github.com/panva/jose/blob/main/docs/jwks/remote/interfaces/RemoteJWKSetOptions.md) | Chọn. Địa chỉ khoá không liên quan tới `iss`; có giới hạn thời gian và bộ đệm; không có phụ thuộc |
| [`@nestjs/authentication` 1.1.0](https://docs.nestjs.com/security/authentication) | Từ chối `http`, dùng tiếp khoá cũ sau khi tải lại hỏng, nhớ lần tải đầu bị hỏng |
| [`jwks-rsa` 4.1.0](https://github.com/auth0/node-jwks-rsa) với `passport-jwt` | Chỉ tải khoá, và tự nó dùng `jose` |

Hành vi của `jose` và `@nestjs/authentication` khi tải khoá hỏng được đọc từ mã của gói; của `jose` còn có test kiểm.

### Lỗi mà service trả nhưng không có dạng chung

Đã gửi từng yêu cầu thô tới bản build. Những câu trả lời sau do máy chủ web của Node viết, trước khi tới NestJS, và không có thân:

| Yêu cầu | Trả |
| --- | --- |
| Dòng đầu sai dạng, phương thức lạ, thiếu `Host`, thân `chunked` hỏng | 400 |
| Dòng đầu và header quá dài | 431 |
| `Expect` khác `100-continue` | 417 |
| `CONNECT` | Đóng kết nối, không trả lời |
| Gửi header quá chậm | 408; theo tài liệu của Node, chưa thử |

Hai trường hợp nữa không phải lỗi nhưng nên biết. `If-None-Match: *` nhận 304 không có thân. `/V1/Notifications/`, khác chữ hoa và có gạch chéo cuối, vẫn được phục vụ, và vẫn cần token.

Đường dẫn lạ, `/%`, `/v1/notifications/%zz`, `OPTIONS *` và chuỗi truy vấn hỏng đều nhận dạng lỗi chung.

## Evidence

Các mục từ đây tới "Vòng sửa 1" ghi kết quả của commit `1cab914`, trước vòng sửa. Kết quả sau đó nằm ở mục "Vòng sửa 1".

### Test

```text
$ bash scripts/nx-maven.sh run-many -t lint typecheck test -p notification @wallet-platform/platform-support      # thoát 0
@wallet-platform/platform-support    Tests   47 passed (47)     dòng 100%, nhánh 96,77%
notification                         Tests  180 passed (180)    dòng 97,79%, nhánh 93,03%
```

Phần mới của `notification`:

- `test/notifications-api.spec.ts`, 37 test, với Keycloak và MongoDB thật: 12 test của kế hoạch (`everyEmittedCodeIsInCatalog` lúc này còn thiếu nửa sau, xem "Vòng sửa 1"), cộng token hết hạn, token sai dạng, hai header `Authorization`, Keycloak không có mặt, đường dẫn lạ, phương thức sai, lỗi không mong đợi.
- `test/access-tokens.spec.ts`, 45 test, với một nơi cấp token giả: phần lớn các trường hợp của `TenantTokensTest` bên Java.
- Mọi câu trả lời của `GET /v1/notifications` trong `notifications-api.spec.ts` được so với `contracts/openapi/notification-v1.yaml`.

Hai test phụ thuộc chậm (trễ 3 giây, giới hạn 1 giây) đều nhận 503 `DEPENDENCY_TIMEOUT` trong 1,5 giây. Sau khi Keycloak hết chậm, yêu cầu kế tiếp nhận 200.

Test của thư viện được viết và chạy hỏng trước khi có mã. Test của service thì viết **sau** mã, khác với bước 2 của kế hoạch, nên được kiểm bằng cách phá mã, ở mục "Test có bắt được lỗi không".

### Test có bắt được lỗi không

23 lần, mỗi lần sửa sai một chỗ, chạy lại file test, rồi hoàn nguyên. Lần nào cũng có test hỏng:

| Sửa sai | Số test hỏng |
| --- | --- |
| Không kiểm `typ`; `cnf`; `sub` trống | 4; 2; 2 |
| Không cố định thuật toán; không kiểm `aud`; không đòi `exp` | 3; 2; 1 |
| Không cho lệch đồng hồ | 1 |
| Luôn chọn tenant đầu; tải khoá ở `issuer` thay vì `issuerInternalUrl` | 4; 30 |
| Bộ đệm khoá theo mặc định của thư viện; không giãn các lần tải vì khoá lạ | 2; 2 |
| Không giới hạn thời gian tải khoá | 3 ở test token, 1 ở test API |
| Nhận hai header `Authorization` | 1 |
| Mọi lỗi tải khoá đều là hết giờ | 1 |
| Bỏ handler của phương thức khác; không chặn `limit` trên 100; mặc định 21 | 1; 1; 1 |
| Truy vấn không lọc tenant; không lọc người nhận; sắp ngược | 1; 2; 2 |
| Bỏ qua `Accept-Language`; sai kiểu nội dung của lỗi | 1; 27 |

### Trên lát

Lát dựng lại từ đầu với mã của commit `1cab914`:

```text
$ bash scripts/slice.sh down --volumes
$ bash scripts/slice.sh up --all        # thoát 0
$ bash scripts/slice.sh status
api-gateway      running    healthy
notification     running    healthy
wallet-ledger    running    healthy
$ docker inspect ... wallet-platform-notification-1
WALLETPLATFORM_TENANTS_FILE=/etc/wallet-platform/tenants.yaml
health=healthy restarts=0
```

(các container khác cũng khoẻ hoặc đã xong). Gọi không có token tại `http://alpha.localhost:<API_GATEWAY_PORT>/v1/notifications`: 401 `UNAUTHENTICATED`. Câu trả lời này do **cổng API** viết, vì cổng kiểm token trước và không chuyển tiếp. Gọi thẳng service từ trong mạng của lát thì chính service trả:

```text
$ docker exec wallet-platform-api-gateway-1 curl --silent --include http://notification:8080/v1/notifications
HTTP/1.1 401 Unauthorized
WWW-Authenticate: Bearer
Content-Type: application/problem+json
{"type":"about:blank","title":"Bạn chưa đăng nhập, hoặc phiên đăng nhập đã hết hạn.","status":401,...,"code":"UNAUTHENTICATED"}
```

### Proof IT-05

Phần API của tiêu chí; phần hiển thị trong ứng dụng ví thuộc task sau. Hai người dùng mẫu đăng nhập qua Keycloak, và mọi lời gọi đi qua cổng:

```text
binh  GET  /v1/notifications   200 {"items":[]}
an    POST /v1/transfers       201 {"transferId":"462dce98-...","amount":1000,...,"createdAt":"2026-12-28T13:28:09.103150Z"}
binh  GET  /v1/notifications   200 {"items":[{"id":"bc102c3a-...","type":"TRANSFER_RECEIVED","amount":1000,"currency":"VND","fromWalletNumber":"0000000001","createdAt":"2026-12-28T13:28:09.103Z"}]}
an    GET  /v1/notifications   200 {"items":[]}
```

Kết quả: đạt

### Proof IT-06

Phần API của tiêu chí, do service trả qua cổng, với `Accept-Language: en` rồi không có header:

```text
binh  GET    /v1/notifications?limit=101   400 {"title":"The number of items to return is not valid.",...,"code":"INVALID_LIMIT"}
binh  DELETE /v1/notifications             405 {"title":"Địa chỉ này không hỗ trợ thao tác đó.",...,"code":"METHOD_NOT_ALLOWED"}
binh  GET    /v1/notifications/1           404 {"title":"Địa chỉ này không tồn tại.",...,"code":"NOT_FOUND"}
```

Kết quả: đạt

Sau đó lát được gỡ cùng dữ liệu.

### `check.sh`

```text
$ bash scripts/check.sh     # thoát 0
check-no-hardcoded-values: ok, 16 values and 9 images not found in the code
== all checks passed
```

### Vòng sửa 1

Vòng soát độc lập nêu hai điểm quan trọng và ba điểm nhỏ. Cả năm đã sửa.

**Service nhận loại token mà bên Java từ chối.** Spring Security còn kiểm header `typ`, service thì không, nên một token `logout+jwt` do realm ký vẫn qua nếu các claim đúng. Hai trang lại viết rằng luật hai bên giống hệt. Service nay kiểm header đó như Java, và bảng luật ở 0031 có thêm dòng này. Để không lặp lại lỗi "nói giống mà chưa so", cùng 118 token được gửi cho cả hai bên; các chỗ còn khác được ghi ở [0031](../../../docs/architecture/09-decisions/0031-access-token-checks.md#service-viết-bằng-nestjs).

**`everyEmittedCodeIsInCatalog` chưa so mã trạng thái.** Test nay cho service trả từng mã trong bảy mã, rồi so trạng thái HTTP và cả thân với danh mục. Mã chạy thật vốn đã đúng. Thử ghi sai `status` trong thân cho năm mã mà các test khác không so: chỉ test này hỏng.

| Điểm nhỏ | Đã làm |
| --- | --- |
| Token chưa ký chèn được dòng giả vào log | Log ghi mã lỗi của `jose`, không ghi câu chữ của nó |
| Token hỏng với phương thức sai nhận 405, còn Java 401 | Thêm vào bảng khác biệt ở 0031 |
| `en,` và `en;q=0.1234` ra tiếng Việt, còn Java ra tiếng Anh | `preferredLocale` nhận cả hai, và thêm vài cách viết khác mà Java nhận |

`preferredLocale` còn khác Java ở ba kiểu header hiếm: số viết kiểu `5e-1`, `0.5f` hoặc `+0.5`; tên header lặp lại trong giá trị; và header tự mâu thuẫn như `en;q=0,en`. Chỉ ngôn ngữ của câu lỗi bị ảnh hưởng.

Test viết trước, chạy trên mã cũ rồi trên mã mới:

```text
                                                              mã cũ                    mã mới
platform-support  test/errors.test.ts                         9 failed | 35 passed     44 passed
notification      access-tokens, notifications-api            9 failed | 88 passed     97 passed
```

`TenantTokensTest` và `ErrorCatalogTest` bên Java có thêm cùng các trường hợp, trừ header `typ` là `null` hoặc không phải chữ, và qua mà không phải sửa mã Java.

```text
$ bash scripts/nx-maven.sh run-many -t lint typecheck test -p notification @wallet-platform/platform-support      # thoát 0
@wallet-platform/platform-support    Tests   62 passed (62)     dòng 100%, nhánh 96,96%
notification                         Tests  195 passed (195)    dòng 97,81%, nhánh 94,54%
$ bash scripts/check.sh     # thoát 0
== all checks passed
```

**Lát không chạy lại.** Bằng chứng ở mục "Trên lát" và hai mục Proof là của commit `1cab914`. Sau đó mã chạy thật chỉ đổi ở ba chỗ, và các test sau kiểm chúng:

| Chỗ đổi | Test |
| --- | --- |
| Phép kiểm header `typ` trong `access-tokens.ts` | `headerTypeOfAJwtIsAccepted`, `otherHeaderTypeIsRefused`; token của Keycloak thật trong `notifications-api.spec.ts` |
| Lý do ghi vào log khi từ chối token | `refusalHoldsNothingOfTheToken`, `refusedTokenWritesNothingOfItselfIntoTheLog` |
| `preferredLocale` | `acceptLanguageChoosesTheLanguage_IT06`, `missingOrMalformedAcceptLanguageGivesVietnamese_IT06`, `errorsAreLocalised_IT06` |

### Vòng sửa 2

Vòng soát lại kết luận vòng 1 đạt và nêu ba câu chưa đúng. Chỉ chú thích và trang tài liệu thay đổi.

| Câu chưa đúng | Đã sửa |
| --- | --- |
| 0031 chỉ tới "dòng cuối" của bảng, và chỉ nhầm dòng | Đoạn đó nay có tên, "Token viết khác thường" |
| 0031 nói dạng khác thường nào cũng cần khoá riêng của realm | Trừ chữ ký viết theo kiểu base64 khác; 0031 nêu vì sao nó vô hại |
| Chú thích của `preferredLocale` nói nó nhận đúng những gì Java nhận | Chú thích và README mới của thư viện nêu ba kiểu header còn khác |

Các câu khác của đơn vị này cũng được đọc lại để tìm hai lỗi đó. Câu "lặp lại các trường hợp của `TenantTokensTest`" nói quá: sáu test của lớp đó không có bản TypeScript. 0031 nay ghi thiếu gì.

## Docs touched

- `docs/architecture/09-decisions/0031-access-token-checks.md`: mục "Service viết bằng NestJS"; tên trang bỏ chữ "Java".
- `docs/architecture/workspace.dsl`, `c4-views.md`: service thông báo tải khoá từ Keycloak.
- `docs/topics/backend-polyglot/nestjs.md`: đường đi của một yêu cầu HTTP, guard, exception filter.
- `docs/topics/architecture/rest-api.md`, `docs/topics/architecture/multi-tenant.md`, `docs/topics/identity-security/oauth2-oidc.md`, `docs/topics/testing/integration-testing.md`: thêm service thông báo.
- `docs/features/notifications/README.md`, `docs/how-to/run-checks.md`, `docs/how-to/run-the-slice.md`, `services/notification/README.md`, `libs/ts/platform-support/README.md`, `CLAUDE.md`.

## Self-check questions

1. Cổng API đã kiểm token. Vì sao service thông báo kiểm lại, và nó không kiểm được điều gì mà cổng kiểm?
2. `iss` được đọc khi chữ ký chưa được kiểm. Vì sao việc đó an toàn?
3. Keycloak treo: vì sao trả 503 mà không trả 401?
4. Bên Java nhớ lần tải khoá hỏng trong 5 giây, bên Node thì không. Khác biệt nào giữa hai cách xử lý yêu cầu làm cho điều đó chấp nhận được?
5. Vì sao guard đọc `headersDistinct` thay cho `headers`?
6. Thêm một trường vào model của thông báo. Vì sao trường đó không tự xuất hiện trong API?
7. Thông báo lỗi của một thư viện kiểm token có an toàn để ghi vào log không? Phần nào của token được đọc trước khi chữ ký được kiểm?

## Owner result

Chưa có.

## Review hours

Chưa có.
