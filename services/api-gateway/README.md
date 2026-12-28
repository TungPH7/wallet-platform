# api-gateway

Cổng API: lối vào duy nhất của các service. Tìm tenant từ tên miền, kiểm access token, chuyển yêu cầu tới service phía sau. Viết bằng Java, Spring Cloud Gateway bản WebFlux.

Đây là môi trường thử nghiệm: không có tiền thật và không có dữ liệu cá nhân thật.

## Một yêu cầu đi qua những gì

| Bước | Lớp | Hỏng thì trả |
| --- | --- | --- |
| Tìm tenant từ header `Host` | `TenantResolver` | 404 `UNKNOWN_TENANT_HOST` |
| Kiểm access token | `ReactiveTenantTokens` của `libs/java/platform-support` | 401 `UNAUTHENTICATED`; 503 khi không tải được khoá |
| So tenant của token với tenant của tên miền | `TenantIssuerFilter` | 403 `TENANT_MISMATCH` |
| Gọi service, giữ nguyên `Authorization` và `Host` | `BackendCall` và route trong `application.yaml` | 504 `UPSTREAM_TIMEOUT`, 503 `UPSTREAM_UNAVAILABLE` |

`SecurityConfiguration` xếp ba bước đầu theo thứ tự. `Problems` viết câu trả lời lỗi của cổng, `GatewayErrorCode` liệt kê các mã. Riêng yêu cầu mà máy chủ web từ chối trước khi mã của cổng chạy thì [nhận 400, 414 hoặc 431 với thân rỗng](../../docs/topics/architecture/api-gateway.md#yêu-cầu-mà-máy-chủ-web-từ-chối). Lỗi do service phía sau trả thì đi qua nguyên vẹn.

Cổng không giới hạn tần suất, không ngắt mạch và không gọi lại service. Giải thích từng lựa chọn: trang [API gateway](../../docs/topics/architecture/api-gateway.md). Luật của token: [0031](../../docs/architecture/09-decisions/0031-access-token-checks.md).

## Đường dẫn

| Đường dẫn | Đi tới | Cần token |
| --- | --- | --- |
| `/v1/wallets/**`, `/v1/transfers/**` | `wallet-ledger` | có |
| `/v1/notifications/**` | `notification` | có |
| `GET /internal/diagnostics/host` | cổng tự trả `{"host": "<Host nhận được>"}` | không; chỉ có khi bật, không bật thì 404 |
| `GET /actuator/health/liveness`, `GET /actuator/health/readiness` | cổng tự trả | không, và không cần tên miền của tenant |

Mọi đường dẫn khác trả 404. `readiness` không kiểm Keycloak hay service phía sau: một thứ ngừng thì cổng vẫn phục vụ phần còn lại.

## Biến cấu hình

| Biến môi trường | Bắt buộc | Nội dung |
| --- | --- | --- |
| `WALLET_LEDGER_URL` | có | Địa chỉ của `wallet-ledger`, ví dụ `http://wallet-ledger:8080` |
| `NOTIFICATION_URL` | có | Địa chỉ của `notification`. Service không cần chạy lúc cổng khởi động |
| `WALLETPLATFORM_TENANTS_FILE` | có | File tenant, ví dụ `deploy/tenants/tenants.local.yaml` |
| `WALLETPLATFORM_GATEWAY_BACKENDTIMEOUT` | không, mặc định `5s` | Giới hạn của cả một lời gọi tới service, tới byte cuối của câu trả lời (`walletplatform.gateway.backend-timeout`) |
| `WALLETPLATFORM_DIAGNOSTICS_ENABLED` | không, mặc định `false` | Bật `/internal/diagnostics/host` (`walletplatform.diagnostics.enabled`) |
| `WALLETPLATFORM_IDENTITY_FETCHTIMEOUT` | không, mặc định `2s` | Giới hạn của một lời gọi tới Keycloak để tải khoá |
| `WALLETPLATFORM_IDENTITY_KEYRETRYPAUSE` | không, mặc định `5s` | Sau một lần tải khoá hỏng: trả 503 ngay trong khoảng này, không gọi Keycloak |
| `WALLETPLATFORM_IDENTITY_KEYREFRESHINTERVAL` | không, mặc định `10s` | Khoảng cách tối thiểu giữa hai lời gọi do token mang khoá lạ gây ra |
| `WALLETPLATFORM_IDENTITY_KEYCACHETIME` | không, mặc định `5m` | Dùng khoá đã tải bao lâu rồi tải lại |
| `WALLETPLATFORM_IDENTITY_CLOCKSKEW` | không, mặc định `5s` | Token còn được nhận bao lâu sau khi hết hạn |

Các tên như `BACKENDTIMEOUT` viết liền vì Spring Boot bỏ dấu gạch nối khi đổi tên thuộc tính thành tên biến môi trường. Bốn khoảng thời gian về khoá phải theo thứ tự `FETCHTIMEOUT` < `KEYRETRYPAUSE` ≤ `KEYREFRESHINTERVAL` < `KEYCACHETIME`, như ở sổ cái; sai thứ tự thì cổng không khởi động.

## Chạy trong lát

```bash
bash scripts/slice.sh up --all
bash scripts/slice.sh logs api-gateway
```

Cổng nghe ở `API_GATEWAY_PORT` của `deploy/versions.env`, chỉ trên địa chỉ loopback. Gọi bằng tên miền của tenant:

```bash
. deploy/versions.env
curl -i "http://alpha.localhost:$API_GATEWAY_PORT/v1/wallets/me"
```

Không có token nên câu trả lời là 401 `UNAUTHENTICATED`. Máy không tự phân giải được `alpha.localhost` thì thêm `--resolve "alpha.localhost:$API_GATEWAY_PORT:127.0.0.1"`.

## Chạy test

Cần Docker đang chạy:

```bash
mise exec -- mvn -q -pl services/api-gateway -am verify
```

Test bật Keycloak thật với hai realm của `deploy/keycloak/realms/`; service phía sau là máy chủ giả trong tiến trình test. `BackendCallTest` không cần Docker.
