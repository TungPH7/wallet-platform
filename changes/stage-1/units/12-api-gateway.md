---
title: "Đơn vị 12: cổng API"
---

## Unit

- Số và tên: 12, cổng API.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 12.
- Nhánh: `stage-1/12-api-gateway`, tạo từ `main` ở commit `81cfa53` (merge của pull request #31).
- Commit:
  - `feat: add api gateway with token and tenant checks`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 12`: liên kết pull request và kết quả CI.
  - `fix: switch off websocket proxying in the api gateway`: vòng sửa 1.
  - `docs: record the fix round of stage 1 unit 12`: kết quả CI của vòng sửa.
  - `test: end the gateway tests when the backend is not reached`: vòng sửa 2.
  - `docs: record the second fix round of stage 1 unit 12`: kết quả CI của vòng sửa 2.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/34>. Kết quả CI của commit cuối xem ở pull request #34.

## What changed and why

Các service nay có một lối vào chung, `services/api-gateway`. Với mỗi yêu cầu, cổng tìm tenant từ `Host`, kiểm access token, so hai tenant, rồi chuyển tiếp tới service phía sau.

- **Phần kiểm token của sổ cái thành thư viện chung**, ở `libs/java/platform-support`, gói `identity`. Có một bộ luật và một bộ nạp khoá, với hai dạng: chờ (sổ cái) và không chờ (cổng). Hành vi của sổ cái không đổi; `LedgerSecurityTest` không sửa dòng nào.
- **Cổng viết bằng Spring Cloud Gateway bản WebFlux.** Route nằm trong `application.yaml`.
- **Lát mở thêm một cổng trên máy**, `API_GATEWAY_PORT`, chỉ ở loopback.
- **`slice.sh up` chỉ kiểm cổng của hạ tầng**; `up --all` kiểm cả cổng của service. Trước đó `up` sẽ từ chối chạy khi `API_GATEWAY_PORT` bận, dù nó không bật cổng API.

Giải thích: trang [API gateway](../../../docs/topics/architecture/api-gateway.md) và [OAuth 2.0 và OpenID Connect](../../../docs/topics/identity-security/oauth2-oidc.md). Trang quyết định [0031](../../../docs/architecture/09-decisions/0031-access-token-checks.md) có thêm mục "Một thư viện cho hai service", vẫn là `proposed`.

### Chủ dự án nên xem trước

1. **504 không có nghĩa là lệnh chuyển tiền chưa chạy.** Sổ cái có thể đã ghi rồi mới trả lời chậm. Bên gọi phải gửi lại với cùng `Idempotency-Key`.
2. **Giới hạn 5 giây tính cả thân câu trả lời.** Đường dẫn nào sau này trả lời lâu hơn, như tải file, sẽ bị cắt.
3. **Sau khi Keycloak khoẻ lại, người dùng còn có thể nhận 503 trong tối đa 5 giây**, như ở sổ cái.

### Lựa chọn khi làm

- **Spring Cloud 2026.0.1.** Ghi chú phát hành của bản 2026.0 nói nó dựa trên Spring Boot 4.2.0, đúng bản repo đang dùng.
- **Cổng có thêm bốn mã lỗi ngoài sáu mã của kế hoạch**: `NOT_FOUND`, `METHOD_NOT_ALLOWED`, `MALFORMED_BODY`, `INTERNAL_ERROR`. Cả bốn đã có trong danh mục.
- **Không có token ở đường dẫn không tồn tại thì trả 404**, không phải 401, giống sổ cái.
- **Yêu cầu có hơn một `Authorization` nhận 401, hơn một `Host` nhận 400.** Cổng có thể kiểm một bản còn service dùng bản kia.
- **Cổng tự đặt giới hạn thời gian cho cả lời gọi.** Cấu hình `response-timeout` của thư viện dừng ở header của câu trả lời.
- **`readiness` không kiểm Keycloak và service phía sau.** Một thứ ngừng thì cổng vẫn phục vụ phần còn lại.

## Evidence

### Sổ cái sau khi chuyển mã

```text
$ mise exec -- mvn -B -pl services/wallet-ledger -am install
platform-support: Tests run: 162, Failures: 0, Errors: 0, Skipped: 0
wallet-ledger:    Tests run: 315, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Lần chạy trước đó hỏng 4 trên 162 test của `platform-support`, đều vì quá giới hạn 1 giây khi tải khoá. Lúc đó một lệnh Maven khác chạy song song trên cùng máy, trái quy tắc một việc nặng một lúc. Lần đạt ở trên chạy lại từ đầu; không giới hạn nào được nới.

### Test viết trước

Chạy với một cổng chỉ có route, chưa có bước kiểm nào:

```text
$ mise exec -- mvn -B -pl services/api-gateway clean test
Tests run: 60, Failures: 45, Errors: 14, Skipped: 0
```

Lần chạy đầu với cổng thật hỏng 34 test. Nguyên nhân ở test: các ứng dụng trong một tiến trình dùng chung luồng mạng, nên đóng cổng này làm cổng kia ngừng. Mỗi cổng của test nay có luồng riêng.

### Cổng

```text
$ mise exec -- mvn -B -pl services/api-gateway -am clean verify
api-gateway: Tests run: 60, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
$ mise exec -- mvn -B -pl services/api-gateway enforcer:enforce@coverage-data jacoco:report@coverage-report jacoco:check@coverage
All coverage checks have been met.
```

Độ phủ của cổng: dòng 0,959, nhánh 0,829; ngưỡng là 0,85 và 0,80.

### Phá mã để kiểm test

Phá từng chỗ, chạy test canh chỗ đó, rồi trả về như cũ:

| Phá | Kết quả |
| --- | --- |
| Bỏ bước so tenant | `tokenOfOtherTenantIsRejected_IT10` hỏng |
| Nhận nhiều `Authorization` | `moreThanOneAuthorizationHeaderIsRejected` hỏng |
| Nhận nhiều `Host` | `moreThanOneHostIs400` hỏng: cổng trả 200 |
| Bỏ `PreserveHostHeader` | `validTokenForMatchingHostIsForwarded` hỏng |
| Đặt `trusted-proxies: '.*'` | `clientSuppliedForwardedHostIsIgnored` hỏng: header của client tới service |
| Thay giới hạn của cổng bằng `response-timeout` | `backendTimeoutBecomes504WithProblemBody` hỏng |
| Bỏ giới hạn của cổng | `backendThatSendsOnlyHeadersIs504`, `backendThatStopsInTheMiddleIsCutOff` hỏng |
| Dạng không chờ gọi Keycloak kiểu chặn | `threadThatAsksDoesNotWaitForKeys` hỏng |
| Huỷ một yêu cầu làm huỷ lời gọi chung | `requestThatGoesAwayDoesNotEndTheCallOfTheOthers` hỏng |
| Dạng không chờ gọi Keycloak khi sai thuật toán | Lúc đầu không test nào hỏng; hai test nay kiểm số lời gọi, và hỏng |
| Bỏ `strategy: none`, hoặc đặt `framework` | Lúc đầu không test nào hỏng; có test từ [vòng sửa 1](#vòng-sửa-1) |
| Cho thư viện HTTP tự gọi lại | Lúc đầu không test nào hỏng; có test từ [vòng sửa 1](#vòng-sửa-1) |

Lần thử đầu của ba dòng về header chuyển tiếp không được tính: Maven còn dùng lớp đã dịch của lần phá trước. Kết quả trong bảng là của lần chạy lại từ bản dịch sạch.

### Lát

```text
$ bash scripts/slice.sh up --all
thoát 0
$ bash scripts/slice.sh status
api-gateway      running    healthy
create-topics    exited     đã xong
kafka            running    healthy
keycloak         running    healthy
mongodb          running    healthy
postgres         running    healthy
register-schemas exited     đã xong
schema-registry  running    healthy
wallet-ledger    running    healthy
$ curl http://alpha.localhost:<API_GATEWAY_PORT>/v1/wallets/me
401 application/problem+json, code UNAUTHENTICATED
$ curl http://strange.localhost:<API_GATEWAY_PORT>/v1/wallets/me
404 application/problem+json, code UNKNOWN_TENANT_HOST
$ curl http://127.0.0.1:<API_GATEWAY_PORT>/actuator/health/readiness
200 {"status":"UP"}
```

Ngoài yêu cầu của kế hoạch, một script đăng nhập bằng người dùng mẫu `an` qua luồng authorization code có PKCE, rồi gọi qua cổng với token thật:

| Yêu cầu | Trả lời |
| --- | --- |
| `GET /v1/wallets/me` | 200, ví `0000000001`, số dư 1000000 |
| `POST /v1/transfers`, 1000 đồng tới `0000000002` | 201 |
| `GET /v1/notifications` | 503 `UPSTREAM_UNAVAILABLE`, vì service thông báo chưa có |
| Tên miền lạ, cùng token | 404 `UNKNOWN_TENANT_HOST` |

Log của cổng trong lần chạy không có token nào. Lát và dữ liệu của lần thử đã xoá bằng `down --volumes`.

### Bộ nhớ

Khi nghỉ, cổng dùng khoảng 325 MiB và cả lát khoảng 2,3 GiB. Mức của thiết kế mục 3 là khoảng 8 GB: đạt.

### Test của `slice.sh`

`scripts/test/slice.test.sh` có thêm hai phép kiểm về cổng. Với `slice.sh` cũ nó báo `slice.sh up: asks for the ports of services that it does not start`; với bản mới nó đạt.

### Kiểm tra toàn repo

```text
$ bash scripts/check.sh
== all checks passed
thoát 0
```

Lần chạy trước đó dừng ở bước ShellCheck vì một dòng mới trong `slice.test.sh` (SC2337); mọi test Java của lần đó đạt. Dòng đó đã sửa, và test vẫn hỏng khi `slice.sh` kiểm cổng theo cách cũ. Ở lần đạt, kết quả của phần lớn test lấy từ bộ đệm Nx của lần trước, vì đầu vào của chúng không đổi. Không có việc nặng nào chạy cùng lúc.

### CI

Trên commit `75b4b30`: `check` đạt sau 10 phút 13 giây, `gitleaks` đạt, `pact-protobuf-spike` đạt (<https://github.com/TungPH7/wallet-platform/actions/runs/52232434109>).

### Vòng sửa 1

Vòng soát độc lập trên commit `5905f1e` nêu ba lỗi phải sửa và vài lỗi nhỏ. Đã đổi:

- **WebSocket bị tắt ở cổng.** Mặc định của thư viện tự trả 101 cho một yêu cầu WebSocket, hoặc 403 với thân rỗng khi `Origin` lạ, dù không service nào dùng nó.
- **Trang 0016, REST API và API gateway nói đúng hiện trạng**: test nào kiểm việc so tenant, và yêu cầu nào nhận 400, 414 hay 431 với thân rỗng.
- **`strategy: none` và việc tắt gọi lại nay có test.** Bản ghi này từng viết là không test được.
- **Câu trả lời của service có header quá dài nay là 503 `UPSTREAM_UNAVAILABLE`**, trước là 500. Câu trả lời không phải HTTP hoặc có cỡ chunk hỏng vẫn là 500: thư viện báo nó bằng `IllegalArgumentException`, không phân biệt được với lỗi lập trình trong cổng.
- **Trang API gateway nói thêm** rằng giới hạn 5 giây tính cả sự chậm của bên gọi.

Test viết trước. Hai cấu hình đã có thì đổi ngược khi chạy (`strategy: web-server`, `disableRetry(false)`):

```text
$ mise exec -- mvn -B -pl services/api-gateway test '-Dtest=<các test của vòng này>'
Tests run: 12, Failures: 5, Errors: 0, Skipped: 0
```

| Test | Hỏng vì |
| --- | --- |
| `webSocketIsNotSpoken`, hai trường hợp | Nhận 101 và 403, chờ 200 |
| `clientSuppliedForwardedHostIsIgnored` | Nhận 400 với thân rỗng, chờ 200 |
| `clientOfTheServicesNeverRepeatsACall` | Việc gọi lại đang bật |
| `answerWithTooLongHeadersIs503` | Nhận 500 `INTERNAL_ERROR` |

Bảy lần chạy còn lại đạt ngay, vì chúng ghi lại hành vi đã có: `requestThatTheWebServerRefusesHasNoBody` (một lần 431, ba lần 400), `answerThatIsNotHttpIs500` và `moreThanOneHostIs400`.

Sau khi sửa, cùng lệnh: `Tests run: 12, Failures: 0, Errors: 0, Skipped: 0`. Bỏ hẳn dòng `strategy: none` thì `clientSuppliedForwardedHostIsIgnored` hỏng.

```text
$ mise exec -- mvn -B -pl services/api-gateway -am clean verify
api-gateway: Tests run: 70, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
$ bash scripts/check.sh
== all checks passed
thoát 0
```

Độ phủ của cổng: dòng 0,965, nhánh 0,865.

CI trên commit `aee0bd5`: `check` đạt (10 phút 8 giây), `gitleaks` và `pact-protobuf-spike` đạt, <https://github.com/TungPH7/wallet-platform/actions/runs/52241066758>.

### Vòng sửa 2

Vòng soát lại chấp nhận vòng sửa 1 và nêu hai lỗi nhỏ. Đã đổi:

- **Thêm mã 414.** Đường dẫn dài 20 kB nhận 414 với thân rỗng; các trang trước đó chỉ nói 400 và 431. `requestThatTheWebServerRefusesHasNoBody` nay có cả yêu cầu này.
- **Hai test có thể treo nay hỏng rồi dừng.** `answerWithTooLongHeadersIs503` và `answerThatIsNotHttpIs500` chờ mãi khi cổng không nối tới service giả. Nay socket đóng trước bộ chạy luồng, nên việc chờ kết thúc.
- **Hai test đó kiểm thêm rằng service giả đã nhận yêu cầu.** Không nối được thì cổng cũng trả 503 `UPSTREAM_UNAVAILABLE`, nên `answerWithTooLongHeadersIs503` đạt dù chưa thử gì.

Để thấy điều đó, route được trỏ tạm sang một cổng không ai nghe, rồi chạy `mvn -B -pl services/api-gateway test '-Dtest=BackendCallTest#answer*' -Dsurefire.timeout=120`. Giới hạn 120 giây chỉ nằm ở dòng lệnh, để cắt lần chạy bị treo.

| Mã của test | Kết quả khi cổng không nối được |
| --- | --- |
| Trước khi sửa | Treo, bị cắt sau 120 giây: `There was a timeout in the fork` |
| Chỉ đổi thứ tự đóng | Dừng sau 35 giây: 3 lần chạy, 2 hỏng, 1 đạt sai |
| Đổi thứ tự và kiểm yêu cầu đã tới | Dừng sau 35 giây: 3 lần chạy, 3 hỏng |

Trỏ route về đúng chỗ:

```text
$ mise exec -- mvn -B -pl services/api-gateway -am clean verify
api-gateway: Tests run: 71, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
$ bash scripts/check.sh
== all checks passed
thoát 0
```

CI trên commit `25229fa`: `check` đạt (12 phút 8 giây), `gitleaks` và `pact-protobuf-spike` đạt, <https://github.com/TungPH7/wallet-platform/actions/runs/52246903296>.

### Chưa có

- Yêu cầu sai tới mức máy chủ web từ chối trước khi mã của cổng chạy thì nhận câu trả lời có thân rỗng: 414 khi đường dẫn quá dài, 431 khi header quá dài, còn lại là 400.
- Giới hạn tần suất và ngắt mạch: không thuộc chặng 1.

## Docs touched

- `docs/topics/architecture/api-gateway.md`, `docs/topics/identity-security/oauth2-oidc.md`: viết mới.
- `docs/architecture/09-decisions/0031-access-token-checks.md`: thêm mục "Một thư viện cho hai service", sửa hệ quả và nơi có test.
- `docs/architecture/09-decisions/0006-two-layer-api-gateway.md`, `0016-tenant-by-subdomain-independent-identities.md`, `0018-keycloak-realm-per-tenant.md`: phần Confirmation nêu test của cổng.
- `docs/topics/architecture/multi-tenant.md`, `rest-api.md`, `docs/topics/testing/integration-testing.md`: cổng đã có, đường dẫn mới của các lớp.
- `docs/how-to/run-the-slice.md`, `run-checks.md`: service mới và địa chỉ của nó; test nào cần Docker.
- `services/api-gateway/README.md`: mới. `services/wallet-ledger/README.md`: nơi mới của phần kiểm token.
- `CLAUDE.md`: bản đồ thư mục, nơi ghi phiên bản Spring Cloud.

## Self-check questions

1. Token của `beta` gửi tới `alpha.localhost`. Vì sao sổ cái không tự phát hiện được, còn cổng thì có?
2. Vì sao cổng không tự gọi lại sổ cái khi kết nối đứt?
3. Keycloak của một tenant treo. Vì sao ở sổ cái tenant khác có thể chậm một lần, còn ở cổng thì không?
4. Trên Kubernetes, điều gì giữ cho `X-Forwarded-Host` của client không đổi được tenant?
5. Vì sao giới hạn thời gian chỉ tính tới header của câu trả lời là chưa đủ?

## Owner result

Chưa có.

## Review hours

Chưa có.
