---
title: "API gateway"
type: topic
group: architecture
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "API Gateway"
---

## Câu hỏi tự kiểm

1. Cổng API làm giúp các service việc gì? Việc gì không nên đặt ở cổng?
2. Cổng tìm tenant từ `Host`. Vì sao không đọc `X-Forwarded-Host`, và điều gì giữ việc đó?
3. Token của `beta` gửi tới `alpha.localhost` thì hỏng ở bước nào? Sổ cái có phát hiện được không?
4. Yêu cầu có hai header `Authorization`. Vì sao cổng từ chối, dù cả hai token đều tốt?
5. Khi nào cổng trả 503, khi nào trả 504? Nhận 504 cho một lệnh chuyển tiền thì tiền đã trừ chưa?
6. Vì sao cổng không tự gọi lại khi kết nối tới sổ cái đứt giữa chừng?
7. Cổng chỉ có vài luồng mà phục vụ hàng trăm yêu cầu. Một lời gọi chờ Keycloak kiểu chặn sẽ gây chuyện gì?
8. Giới hạn 5 giây có tính cả thân câu trả lời không? Chỉ tính tới header thì hở chỗ nào?

## Cổng API là gì

Cổng API là lối vào duy nhất của các service. Bên gọi chỉ biết một địa chỉ; cổng xem đường dẫn rồi chuyển yêu cầu tới đúng service.

Lợi ích là việc chung làm ở một nơi: kiểm token, nhận diện tenant, về sau là giới hạn tần suất và ngắt mạch. Cái giá:

- thêm một chặng trên đường đi của mọi yêu cầu;
- cổng hỏng thì mọi thứ hỏng;
- cổng dễ phình ra khi luật nghiệp vụ bị đặt nhầm vào đó.

Dự án có hai lớp cổng ([0006](../../architecture/09-decisions/0006-two-layer-api-gateway.md)). Lớp biên của cụm K8s lo TLS và đưa yêu cầu vào cụm. Cổng ứng dụng, [api-gateway](../../../services/api-gateway/README.md), viết bằng Spring Cloud Gateway, lo phần cần biết về tenant. Trang này nói về lớp thứ hai.

## Một yêu cầu đi qua những gì

1. **Tìm tenant** từ header `Host`. Không có tenant nào thì 404 `UNKNOWN_TENANT_HOST`.
2. **Kiểm token** bằng khoá của realm đã cấp nó. Thiếu hoặc hỏng thì 401 `UNAUTHENTICATED`.
3. **So hai tenant.** Khác nhau thì 403 `TENANT_MISMATCH`.
4. **Chuyển tiếp**, giữ nguyên `Authorization` và `Host`. Lỗi do service trả thì đi qua nguyên vẹn.

Bước 3 là việc chỉ cổng làm được. Sổ cái cũng kiểm token, nhưng không so token với tên miền, nên với nó token của `beta` là một token tốt của `beta`.

| Thứ | Ở đâu |
| --- | --- |
| Tenant từ `Host` | [TenantResolver](../../../services/api-gateway/src/main/java/dev/walletplatform/gateway/TenantResolver.java) |
| Thứ tự các bước | [SecurityConfiguration](../../../services/api-gateway/src/main/java/dev/walletplatform/gateway/SecurityConfiguration.java) |
| So hai tenant | [TenantIssuerFilter](../../../services/api-gateway/src/main/java/dev/walletplatform/gateway/TenantIssuerFilter.java) |
| Giới hạn thời gian, lỗi của lời gọi | [BackendCall](../../../services/api-gateway/src/main/java/dev/walletplatform/gateway/BackendCall.java) |
| Đường dẫn nào tới service nào | [application.yaml](../../../services/api-gateway/src/main/resources/application.yaml) |

Hai điểm kiểm khoẻ đi một chuỗi riêng, không qua bước nào ở trên: bên kiểm khoẻ gọi bằng địa chỉ của container, không có tên miền của tenant.

## Chỉ tin `Host`

`X-Forwarded-Host` do một proxy thêm vào để nói tên miền gốc. Nhưng ai cũng tự viết được header đó. Tin nó thì kẻ có token của `beta` chỉ cần ghi `X-Forwarded-Host: beta.localhost` là qua được bước so tenant ở tên miền `alpha`.

Lớp biên giữ nguyên `Host` ([0022](../../architecture/09-decisions/0022-gateway-api-traefik-bundled-with-k3s.md)), nên cổng không cần header nào khác. Ba điều giữ việc này:

| Ở đâu | Tác dụng |
| --- | --- |
| `TenantResolver` đọc thẳng header `Host` | Tenant không phụ thuộc cấu hình nào. Mã đọc tên máy từ địa chỉ của yêu cầu (`getURI()`) thì không chắc được vậy |
| Không đặt `spring.cloud.gateway.server.webflux.trusted-proxies` | Spring Cloud Gateway gỡ `X-Forwarded-*` và `Forwarded` của client khỏi yêu cầu chuyển tiếp, nên service phía sau không thấy chúng |
| `server.request.header.forwarded.strategy: none` | Máy chủ web không đọc các header đó. Phải ghi rõ, vì trên Kubernetes Spring Boot mặc định cho nó đọc; khi đó tenant vẫn đúng, nhờ dòng đầu, nhưng một `X-Forwarded-Port: bad` làm yêu cầu tốt nhận 400 với thân rỗng |

Test `clientSuppliedForwardedHostIsIgnored` canh cả ba dòng, và chạy cả với nền tảng đặt là Kubernetes.

Mặc định Spring Cloud Gateway đổi `Host` thành địa chỉ của service phía sau. Filter `PreserveHostHeader` giữ `Host` của client.

## Hai header cùng tên

HTTP cho gửi lặp một header. Khi cổng đọc bản thứ nhất còn service đọc bản thứ hai, thứ được kiểm không phải thứ được dùng. Vì vậy cổng từ chối yêu cầu có hai `Authorization` (401) hay hai `Host` (400).

## Lỗi của service phía sau

| Tình huống | Trả lời |
| --- | --- |
| Service không trả lời xong trong `backend-timeout`, mặc định 5 giây | 504 `UPSTREAM_TIMEOUT` |
| Không nối được, không tìm ra tên máy, kết nối đứt trước khi có câu trả lời | 503 `UPSTREAM_UNAVAILABLE` |
| Câu trả lời có header quá dài, trên 8 kB | 503 `UPSTREAM_UNAVAILABLE` |
| Câu trả lời không phải HTTP, hoặc có cỡ chunk hỏng | 500 `INTERNAL_ERROR` |
| Service trả lỗi của nó | Nguyên vẹn |
| Câu trả lời đã gửi một phần thì đứt | Cổng cắt kết nối; bên gọi thấy câu trả lời dở |

Dòng 500 cũng là lỗi của service, nhưng thư viện báo nó bằng `IllegalArgumentException`, kiểu mà một lỗi lập trình trong cổng cũng dùng. Cổng không đoán: nó trả 500 và ghi cả lỗi vào log.

**504 không có nghĩa là lệnh chưa chạy.** Sổ cái có thể đã ghi lệnh và chỉ trả lời chậm. Bên gọi gửi lại với cùng `Idempotency-Key` thì an toàn ([REST API](rest-api.md)).

**Giới hạn tính tới byte cuối.** Cấu hình có sẵn `response-timeout` chỉ tính tới header của câu trả lời; service treo sau đó thì yêu cầu bị giữ mãi. `BackendCall` đặt giới hạn cho cả lời gọi. Hệ quả: đường dẫn nào trả lời lâu hơn 5 giây, như tải file lớn, sẽ bị cắt. Giới hạn cũng tính cả sự chậm của bên gọi: gửi thân yêu cầu quá lâu thì nhận 504 `UPSTREAM_TIMEOUT`, dù service chưa nhận đủ yêu cầu; đọc một câu trả lời lớn quá chậm thì bị cắt giữa chừng.

**Cổng không gọi lại.** RFC 9110 mục 9.2.2 cấm proxy tự gọi lại yêu cầu không idempotent, và [0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 12 không cho cổng gọi lại. Thư viện HTTP bên dưới (Reactor Netty) mặc định gọi lại một lần khi kết nối đứt trước lúc gửi header; `BackendConfiguration` tắt cả việc đó. `callThatBreaksOffIs503AndNotRepeated` cho kết nối đứt sau khi service đã nhận yêu cầu, và đếm đúng một lời gọi; `clientOfTheServicesNeverRepeatsACall` kiểm chính cấu hình đó.

Cái giá là kết nối giữ sẵn thành điểm yếu: service vừa đóng một kết nối rảnh, cổng lại gửi yêu cầu vào đó. Vì vậy cổng bỏ kết nối rảnh sau 3 giây, sớm hơn mốc 5 giây của Node.js. Cách này giảm chứ không loại hết trường hợp đó.

## Không có WebSocket

Spring Cloud Gateway mặc định nhận mọi yêu cầu có `Upgrade: websocket`: nó tự trả 101, hoặc 403 với thân rỗng khi `Origin` lạ. Chưa service nào dùng WebSocket, nên `spring.cloud.gateway.server.webflux.global-filter.websocket-routing.enabled: false` tắt phần này. Yêu cầu như vậy được chuyển tiếp như một yêu cầu thường. Service sau này cần WebSocket thì phải bật lại, và tính lại giới hạn thời gian ở trên.

## Yêu cầu mà máy chủ web từ chối

Yêu cầu sai tới mức máy chủ web (Reactor Netty) từ chối trước khi mã của cổng chạy thì nhận câu trả lời có thân rỗng, không theo định dạng lỗi chung:

| Yêu cầu | Trả lời |
| --- | --- |
| Đường dẫn quá dài, ví dụ 20 kB | 414 |
| Header quá dài, ví dụ 20 kB | 431 |
| `%zz` trong đường dẫn | 400 |
| Cổng trong `Host` không phải số | 400 |
| Có cả `Content-Length` và `Transfer-Encoding` | 400 |

`requestThatTheWebServerRefusesHasNoBody` canh năm dòng này.

## Ít luồng, nhiều yêu cầu

Sổ cái dùng một luồng cho mỗi yêu cầu, chờ thì luồng đứng yên. Cổng dùng vài luồng cho mọi yêu cầu: khi một yêu cầu chờ mạng, luồng quay sang việc khác. Cổng phần lớn thời gian là chờ, nên cách này hợp.

Luật đổi lại: **không gì trên các luồng đó được chặn.** Một lời gọi chặn chờ Keycloak 2 giây sẽ dừng luôn mọi yêu cầu khác cùng luồng, của mọi tenant.

Phần kiểm token vì vậy có hai dạng, dùng chung một bộ luật và một bộ nạp khoá ([0031](../../architecture/09-decisions/0031-access-token-checks.md)): `TenantTokens` chờ, cho sổ cái; `ReactiveTenantTokens` không chờ, cho cổng. `hangingKeysOfOneTenantDoNotSlowTheOthers` gửi 100 yêu cầu của một tenant có Keycloak treo, rồi kiểm tenant kia vẫn được trả lời ngay.

## Chưa có

Giới hạn tần suất và ngắt mạch: các chặng sau.

## Nguồn

Đọc ngày 2026-12-28, Spring Cloud Gateway 5.1.1, Spring Boot 4.2.0:

- `X-Forwarded-*` và `trusted-proxies`: <https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/httpheadersfilters.html>.
- `response-timeout`: <https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/http-timeouts-configuration.html>. Giới hạn dừng ở header: mã `NettyRoutingFilter`.
- `websocket-routing`: <https://docs.spring.io/spring-cloud-gateway/reference/configprops.html>, và mã `OnEnabledComponent`.
- `PreserveHostHeader`: <https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/gatewayfilter-factories/preservehostheader-factory.html>.
- Mặc định tin header chuyển tiếp trên nền tảng đám mây: <https://docs.spring.io/spring-boot/how-to/webserver.html>.
- Tự gọi lại một lần: <https://projectreactor.io/docs/netty/release/reference/http-client.html>. Chỉ khi chưa gửi header: mã `HttpClientConnect` của Reactor Netty 1.4.0.
- Node.js đóng kết nối rảnh sau 5 giây: <https://nodejs.org/api/http.html#serverkeepalivetimeout>.
- [RFC 9110](https://www.rfc-editor.org/rfc/rfc9110), mục 9.2.2 (gọi lại), 15.6.4 và 15.6.5 (503, 504); [RFC 9112](https://www.rfc-editor.org/rfc/rfc9112), mục 3.2 (nhiều hơn một `Host` thì trả 400).
