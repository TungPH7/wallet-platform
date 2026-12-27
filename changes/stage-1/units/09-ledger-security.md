---
title: "Đơn vị 09: xác thực token và tenant từ issuer"
---

## Unit

- Số và tên: 09, xác thực token và tenant từ issuer.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 9.
- Nhánh: `stage-1/09-ledger-security`, tạo từ `main` ở commit `abb6f52` (merge của pull request #28).
- Commit:
  - `feat: resolve tenant from token issuer in the ledger`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 09`: liên kết pull request.
  - `fix: close unknown handlers and rest after a failed key load`: vòng sửa sau soát.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/29>. Kết quả CI của commit cuối xem ở pull request #29.

## What changed and why

Sổ cái nay tự kiểm access token và lấy tenant từ issuer của nó:

- **Token đúng** của realm một tenant thì API trả lời cho đúng người dùng của tenant đó. Mọi token khác nhận 401 `UNAUTHENTICATED`, cùng dạng lỗi và hai ngôn ngữ như lỗi khác.
- **Keycloak chậm hoặc ngừng** thì yêu cầu cần tải khoá nhận 503, không phải 500 hay 401. Khoá đã tải thì vẫn phục vụ. Sau một lần hỏng, service để yên Keycloak 5 giây.
- **Mọi yêu cầu cần token**, kể cả tới mã được thêm sau này, trừ hai điểm kiểm khoẻ.
- **Test Java có `TwoTenantKeycloak`**, Keycloak thật với hai tenant, để Task 12 dùng lại.

Giải thích: [Multi-tenant](../../../docs/topics/architecture/multi-tenant.md), [Java và Spring Boot](../../../docs/topics/backend-java/java-spring-boot.md), [Integration test](../../../docs/topics/testing/integration-testing.md). Lựa chọn đáng kể: [0031](../../../docs/architecture/09-decisions/0031-access-token-checks.md).

### Chủ dự án nên xem trước

1. **Nối Spring Security bằng tay và tự viết phần tải khoá, thay cho `oauth2ResourceServer()`.** Cách có sẵn làm được gần hết: chỉ còn một trang mô tả luôn mở, và một trong 20 yêu cầu cùng chờ mất gấp đôi giới hạn. Cách đã chọn phải bảo trì một lớp đồng thời tự viết (`TenantKeys`). Chủ dự án có thể đảo lại; so sánh và việc phải làm ở 0031.
2. **Sau một lần tải khoá hỏng, người dùng của tenant đó nhận 503 ngay trong 5 giây**, kể cả khi Keycloak đã khoẻ lại. Đổi lại, token bịa không dồn lời gọi vào Keycloak và không chiếm hết luồng xử lý.
3. **Đường dẫn không tồn tại trả 404 cả khi không có token.** Hợp đồng là công khai nên câu trả lời không lộ gì (0031).
4. **Khoá người dùng trong Keycloak chưa có tác dụng ngay**: token đã cấp còn dùng được tới khi hết hạn.

### Quyết định của phiên điều phối

| Quyết định | Lý do | Cái giá nếu sai |
| --- | --- | --- |
| Nhớ lần tải khoá hỏng trong một khoảng nghỉ có cấu hình | Token bịa gây một lời gọi mỗi lần, và chiếm luồng của mọi tenant | 503 thêm tối đa 5 giây và thời gian một lời gọi sau khi Keycloak khoẻ lại |
| Giữ cách nối bằng tay và `TenantKeys`, ghi rõ phương án có sẵn để chủ dự án chọn | Vòng soát thấy mã đúng | Đổi `SecurityConfiguration` và `TenantKeys` ở một service |

### Trường hợp kế hoạch để mở

| Trường hợp | Đã chọn |
| --- | --- |
| Thuật toán ký | Chỉ RS256 |
| ID token, refresh token gửi thay access token | 401 |
| Token thiếu `exp` hoặc `sub`, hay gắn với khoá của client (`cnf`) | 401 |
| Lệch đồng hồ | 5 giây, là cấu hình. Mặc định của thư viện là 60 giây |
| Khoá lạ trong token | Khi khoá đã tải: tải lại, nhiều nhất một lần trong 10 giây cho mỗi tenant |
| Tải khoá hỏng | Nghỉ 5 giây, rồi một yêu cầu gọi lại; các yêu cầu khác nhận ngay câu trả lời cũ |
| Không nối được Keycloak | 503 `UPSTREAM_UNAVAILABLE`; hết giờ thì `DEPENDENCY_TIMEOUT` như kế hoạch định |
| `TENANT_MISMATCH` | Sổ cái không trả mã này: nó không thấy tên miền để so. Việc của cổng API |
| Actuator ngoài hai điểm kiểm khoẻ | 404 `NOT_FOUND`, cả khi có token |
| `WWW-Authenticate` | `Bearer` khi không gửi token; thêm `error="invalid_token"` khi token bị từ chối. Không nói sai ở đâu |

### Lựa chọn khi làm

- **Test của Task 8 đổi cách đặt người gọi.** Thuộc tính `CallerContext.REQUEST_ATTRIBUTE` đã bỏ; mã chạy thật chỉ lấy người gọi từ token đã kiểm. Filter của test đặt người gọi vào nơi Spring Security giữ danh tính, trước các filter bảo mật. Các test về lỗi gọi một controller của test nay gửi kèm người gọi. Không khẳng định nào của chúng bị đổi.
- **`LedgerErrorCode` và `ProblemAdvice` không phải sửa**: ba mã cần dùng đã có từ Task 8.
- **C4 có thêm quan hệ** từ sổ cái tới Keycloak.
- **`loadedKeysOutliveKeycloakUntilTheCacheEnds` đổi một khẳng định có chủ ý** ở vòng sửa: trước đó nó đòi lần hỏng không được nhớ, nay đòi lần hỏng được nhớ tới hết khoảng nghỉ.

## Evidence

### Thứ tự viết

Trái với kế hoạch, mã bảo mật và test được viết cùng một lượt, nên không có lần hỏng đầy đủ trước khi có mã. Bằng chứng rằng test bắt được lỗi là phần "Phá mã để kiểm test" bên dưới.

Lần chạy đầu của test tìm ra hai lỗi thật và một lỗi của chính test:

| Lỗi | Sửa |
| --- | --- |
| Mọi token bị từ chối: `JwtClaimValidator` của thư viện coi claim vắng mặt là sai, nên luật "không có `cnf`" không bao giờ đạt | Viết luật đó riêng |
| Ứng dụng không khởi động khi không có lớp web, là cách test sổ cái chạy | Cấu hình bảo mật chỉ có trong ứng dụng web |
| Token "đã hết hạn" của test có `iat` sau `exp`, nên bị từ chối vì lý do khác | `iat` lùi 10 phút |

### Test sau khi xong

```text
Báo cáo surefire sau target `test` của Nx; module không đổi thì lấy từ bộ đệm
Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.contracts.wallet.v1.TransferCompletedTest
Tests run: 27, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.support.errors.ErrorCatalogTest
Tests run: 13, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.support.tenants.TenantDirectoryTest
Tests run: 19, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.support.yaml.YamlNodeTest
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.testsupport.ContainerImagesTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.testsupport.LatencyProxyTest
Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.testsupport.TwoTenantKeycloakTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.database.DatabaseFailureTest
Tests run: 9, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.database.DatabaseLimitsTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.database.DatabasePropertiesTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.health.HealthEndpointsTest
Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.LedgerPostingConcurrencyTest
Tests run: 28, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.LedgerPostingServiceTest
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.PostingRequestTest
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.schema.LedgerSchemaTest
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.schema.SampleDataTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.security.AddedHandlerTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.security.HangingKeycloakTest
Tests run: 7, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.security.IdentityPropertiesTest
Tests run: 26, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.security.LedgerSecurityTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.security.TenantIsolationTest
Tests run: 47, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.security.TenantTokensTest
Tests run: 73, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.transfer.TransferApiTest
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.transfer.TransferCommandTest
Tests run: 18, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.transfer.TransferServiceTest
Tests run: 73, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.web.ProblemAnswersTest
```

### Phá mã để kiểm test

Phá từng chỗ, chạy các lớp test của phần đó, rồi trả về như cũ:

| Phá | Test hỏng |
| --- | --- |
| Bỏ kiểm `aud` | `logTellsNothingAboutTokens`, `tokenWithoutExpectedAudienceIs401`, `tokenWithAWrongClaimIsRefused` |
| Bỏ kiểm loại token | `tokenWithAWrongClaimIsRefused` |
| Bỏ kiểm `sub` | `tokenWithAWrongClaimIsRefused` |
| Nhận token gắn với khoá của client | `tokenWithAWrongClaimIsRefused` |
| Nhận token không có `exp` | `tokenWithAWrongClaimIsRefused` |
| Dùng độ lệch đồng hồ mặc định của thư viện | `expiredTokenIs401`, `clockSkewIsAllowedAfterTheEndAndCanBeZero`, `tokenWithAWrongClaimIsRefused` |
| Nhận thêm RS512 | `otherAlgorithmIsRefusedEvenWithTheRightKey` |
| Đi theo chuyển hướng khi tải khoá | `redirectOfTheKeysIsNotFollowed` |
| Bỏ qua mã trạng thái của Keycloak | `answerWithoutKeysIsUnavailable` |
| Không tải được khoá thì coi là token hỏng | `slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime` |
| Mọi 401 đều ghi `invalid_token` | `noTokenIs401_IT09`, `tokenOutsideTheHeaderIsIgnored` |
| Bật chống CSRF | `everyOperationNeedsAToken`, `requestThatNothingHandlesSaysSoWithAndWithoutAToken`, `tokenFromAlphaResolvesTenantAlpha`, `noTokenIs401_IT09` |
| Bật `/logout` | `requestThatNothingHandlesSaysSoWithAndWithoutAToken` |
| Bật phiên | `thereIsNoSession` |
| Mở cả `/actuator/health/**` | `healthEndpointsNeedNoToken` |
| Mở cả Actuator | `healthEndpointsNeedNoToken` |
| Đóng một điểm kiểm khoẻ | `healthEndpointsNeedNoToken` |
| Actuator trả 401 thay vì 404 | `healthEndpointsNeedNoToken` |
| Bỏ lọc tenant khi đọc ví | `everyRepositoryQueryFiltersByTenant` |
| Bỏ lọc tenant khi tìm lệnh theo khoá | `everyRepositoryQueryFiltersByTenant` |

Vòng sửa phá thêm các chỗ dưới đây trên mã cuối. Vài dòng của lần trước được chạy lại vì mã ở đó đã đổi:

| Phá | Test hỏng |
| --- | --- |
| Mở mọi yêu cầu không có luật riêng | `handlerOfAnyKindNeedsAToken`, `everyOperationNeedsAToken`, `noTokenIs401_IT09`, `tokenOutsideTheHeaderIsIgnored` |
| `/error` cần token | `requestThatNothingHandlesSaysSoWithAndWithoutAToken`, `unknownPathIs404_IT06`, `requestThatTomcatRefusesIsAProblemToo_IT06` |
| Không token thì luôn 401, không phân biệt 404 và 405 | `handlerOfAnyKindNeedsAToken`, `requestThatNothingHandlesSaysSoWithAndWithoutAToken` |
| Hỏi các bảng ánh xạ của Spring sai thứ tự | `handlerOfAnyKindNeedsAToken` |
| Mở phần còn lại của `/actuator` | `handlerOfAnyKindNeedsAToken` |
| Không nhớ lần tải khoá hỏng | `hangingKeysOfOneTenantDoNotSlowTheOthers`, `requestsThatWaitShareOneCallAndItsLimit`, `failedLoadCausesOneCallInEachPauseWithoutKeys`, `failedLoadCausesOneCallInEachPauseWithKeys`, `afterATimeoutOnlyOneRequestAtATimeWaits`, `loadedKeysOutliveKeycloakUntilTheCacheEnds` |
| Mọi yêu cầu cùng chờ lần gọi lại | `hangingKeysOfOneTenantDoNotSlowTheOthers`, `afterATimeoutOnlyOneRequestAtATimeWaits` |
| Khoảng nghỉ không bao giờ hết | `failedLoadCausesOneCallInEachPauseWithoutKeys`, `failedLoadCausesOneCallInEachPauseWithKeys`, `noTokenIsMisjudgedWhileCallsFail`, `afterATimeoutOnlyOneRequestAtATimeWaits`, `loadedKeysOutliveKeycloakUntilTheCacheEnds` |
| Dùng nhầm `key-refresh-interval` làm khoảng nghỉ | `failedLoadCausesOneCallInEachPauseWithoutKeys`, `failedLoadCausesOneCallInEachPauseWithKeys`, `afterATimeoutOnlyOneRequestAtATimeWaits`, `loadedKeysOutliveKeycloakUntilTheCacheEnds` |
| Tải được khoá mà không quên lần hỏng | `inventedKeysWaitForTheIntervalAgainAfterAFailure` |
| Mọi tenant dùng chung một bộ khoá và khoảng nghỉ | `requestsThatWaitShareOneCallAndItsLimit`, `callerIsTheSubjectInTheTenantOfTheIssuer`, `failedLoadCausesOneCallInEachPauseWithoutKeys`, `failedLoadCausesOneCallInEachPauseWithKeys`, `noTokenIsMisjudgedWhileCallsFail`, `afterATimeoutOnlyOneRequestAtATimeWaits`, `slowAnswerEndsAtTheLimit` |
| Không huỷ lời gọi khi hết giới hạn | `callIsCancelledAtTheLimit` |
| Log không ghi lý do | `slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime` |
| Cho `key-retry-pause` bằng `fetch-timeout` | `settingsOutOfOrderStopTheApplication` |
| Cho `key-retry-pause` lớn hơn `key-refresh-interval` | `settingsOutOfOrderStopTheApplication` |
| Cho `key-refresh-interval` bằng `key-cache-time` | `settingsOutOfOrderStopTheApplication` |
| Cho `fetch-timeout` bằng 0 | `settingsOutOfOrderStopTheApplication` |
| Thêm hàm đọc package-private không lọc tenant | `everyRepositoryQueryFiltersByTenant` |
| Thêm một `@Component` đọc không lọc tenant | `everyRepositoryQueryFiltersByTenant` |
| Hết giờ báo thành không nối được | `callIsCancelledAtTheLimit`, `requestsThatWaitShareOneCallAndItsLimit`, `noTokenIsMisjudgedWhileCallsFail`, `afterATimeoutOnlyOneRequestAtATimeWaits`, `slowAnswerEndsAtTheLimit` |
| Bỏ giới hạn thời gian | `requestsThatWaitShareOneCallAndItsLimit`, `noTokenIsMisjudgedWhileCallsFail`, `slowAnswerEndsAtTheLimit` |
| Khoá lạ luôn gây một lời gọi | `inventedKeysWaitForTheIntervalAgainAfterAFailure`, `inventedKeysCauseOneCallInEachInterval`, `addressInATokenIsNotCalled` |
| Mỗi yêu cầu tự gọi Keycloak | `requestsThatWaitShareOneCallAndItsLimit` |
| Khoá lạ không bao giờ tải lại | `newKeyIsFoundWithoutWaitingForTheCacheToEnd`, `inventedKeysCauseOneCallInEachInterval`, `failedLoadCausesOneCallInEachPauseWithKeys`, `loadedKeysOutliveKeycloakUntilTheCacheEnds` |
| Giữ khoá mãi | `keysAreLoadedOnceForTheCacheTime`, `loadedKeysOutliveKeycloakUntilTheCacheEnds` |

Lần đầu, không test nào hỏng khi service đi theo chuyển hướng: test dùng một `HttpClient` của riêng nó. `TenantTokens` nay tự tạo client, nên test kiểm đúng client được dùng thật. Trường hợp kiểu nội dung sai cũng được thêm vào `everyOperationNeedsAToken` ở vòng này.

ID token của Keycloak thật bị từ chối trước hết vì `aud` của nó. Luật về loại token được chứng minh bằng token tự ký.

### Token nào thử với Keycloak thật

| Nguồn | Trường hợp |
| --- | --- |
| Keycloak thật | Token đúng, hết hạn, thiếu audience, issuer lạ, ID token, refresh token |
| Token tự ký (`FakeIssuer`), vì Keycloak không cấp được | Không chữ ký; HS256 ký bằng khoá công khai; RS512; claim bị sửa; khoá của tenant khác; thiếu `sub`, `exp`, `typ`; `nbf` ở tương lai; `cnf`; `jku`, `x5u`, `jwk`; khoá bịa |

### Test mới hỏng trước khi sửa

Test của vòng sửa được viết trước. Chạy trên mã cũ, các test này hỏng đúng lý do của chúng: `handlerOfAnyKindNeedsAToken`, `failedLoadCausesOneCallInEachPauseWithoutKeys`, `failedLoadCausesOneCallInEachPauseWithKeys`, `afterATimeoutOnlyOneRequestAtATimeWaits`, `hangingKeysOfOneTenantDoNotSlowTheOthers`, bốn trường hợp của `IdentityPropertiesTest`, và phần thêm vào `slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime`. `callIsCancelledAtTheLimit` và phần mở rộng của `TenantIsolationTest` không hỏng vì mã đã đúng; chúng được kiểm bằng cách phá mã.

### Thời gian trả lời khi Keycloak chậm

| Đo | Số lần chạy, đều đạt | Thời gian | Mức cho phép |
| --- | --- | --- | --- |
| Yêu cầu đầu tiên tới lúc có 503, giới hạn đặt 1 giây | 10 | 1033 tới 1058 ms | 1.500 ms |
| 600 client gửi khoá bịa của một tenant, Keycloak treo: câu trả lời chậm nhất của tenant kia và điểm kiểm khoẻ, trong 10 giây | 15 | 57 tới 520 ms | 1.000 ms |
| Như trên, đợt chờ đầu tiên, giới hạn đặt 2 giây | 15 | 2274 tới 3704 ms | 5.000 ms, lúc sớm nhất có lời gọi thứ hai |

Đợt chờ đầu tiên dài hơn giới hạn vì các yêu cầu đã dồn lại còn phải được trả lời. `TenantTokensTest` chạy lặp 15 lần, đều đạt. Sau các vòng lặp, mã chính không đổi; test có thêm `inventedKeysWaitForTheIntervalAgainAfterAFailure`, và mức cho phép của đợt chờ đầu tiên đổi từ 4 giây thành 5 giây kèm điều kiện chỉ có một lời gọi.

Bản đầu của `hangingKeysOfOneTenantDoNotSlowTheOthers` có lúc vượt mức 1 giây. Lấy mẫu ngăn xếp của luồng chậm thì thấy nó chờ PostgreSQL, không chờ khoá. Lần chờ lấy mẫu được dài 629 ms; với các lần dài hơn 1 giây, nguyên nhân này là suy ra. Test nay dùng một yêu cầu cần token mà không cần cơ sở dữ liệu, và các client không tới cùng một lúc. Mức 1 giây giữ nguyên.

### Chạy trong lát

`bash scripts/slice.sh up --all` thoát 0, năm container đều `healthy`. Gọi `wallet-ledger:8080` từ một container trong mạng của lát:

```text
GET /v1/wallets/me                                  401 UNAUTHENTICATED, WWW-Authenticate: Bearer, câu tiếng Việt
GET /v1/wallets/me, Accept-Language: en,
    kèm header Test-Caller mà chỉ test hiểu         401 UNAUTHENTICATED, câu tiếng Anh
GET /v1/wallets/me, Authorization: Bearer x         401 UNAUTHENTICATED, WWW-Authenticate: Bearer error="invalid_token"
POST /v1/transfers                                  401 UNAUTHENTICATED
GET /v1/unknown                                     404 NOT_FOUND
GET /actuator/health/readiness                      200 {"status":"UP"}
GET /actuator/env                                   404 NOT_FOUND
```

Lát và dữ liệu của nó đã được dừng và xoá bằng `down --volumes`. Chưa gọi lát bằng một token đúng: lát không có client nào cấp token bằng mật khẩu. Token đúng được thử ở `LedgerSecurityTest`.

### Độ phủ

Ngưỡng: 85% dòng, 80% nhánh. `wallet-ledger`: 779/792 dòng (98,4%), 256/266 nhánh (96,2%). Số này lấy từ target `coverage` của Nx; `mvn verify` không kiểm độ phủ.

### Toàn bộ kiểm tra

Ở vòng sửa, `bash scripts/check.sh` chạy ba lần trên máy:

| Lần | Kết quả |
| --- | --- |
| 1, 2 | Thoát 1. Trong 124 task của Nx, 122 đạt; test của `@wallet-platform/test-support` và `@wallet-platform/deploy` hỏng vì Keycloak không khởi động xong trong 180 giây khi máy quá tải |
| 3 | Thoát 0, 124 task đều đạt. Hai bộ test đó chạy lại trong lần này và đạt; trước đó chúng đã đạt khi chạy riêng từng bộ, đủ 7 và 29 test |

Ở lần 3, 109 task lấy từ bộ đệm của Nx, trong đó có mọi test Java; test của sổ cái chạy thật ở lần 1. Test của các gói Node chạy thật ở cả ba lần, vì Nx không giữ kết quả của chúng: ở lần 3, `@wallet-platform/test-support` mất 114 giây và `@wallet-platform/deploy` mất 155 giây.

Commit sửa câu chữ sau vòng soát lại chạy `check.sh` hai lần: lần đầu thoát 1 vì Keycloak lại quá 180 giây ở hai bộ test đó, lần hai thoát 0.

CI không chạy lại hai bộ đó: Nx không coi chúng bị ảnh hưởng bởi thay đổi này.

### Chưa chạy, chưa xác nhận

- Đổi khoá ký trong Keycloak thật: chỉ thử với nơi cấp token giả.
- Mã 403 do Spring tự trả vẫn thành 400 `MALFORMED_BODY` như đơn vị 08 đã ghi. Sổ cái chưa có luật nào sinh ra 403.

## Docs touched

- `docs/topics/architecture/multi-tenant.md`: viết trang.
- `docs/architecture/09-decisions/0031-access-token-checks.md`: trang mới, `proposed`.
- `docs/architecture/09-decisions/0018-keycloak-realm-per-tenant.md`: điểm nào của mục Confirmation đã có test.
- `docs/topics/backend-java/java-spring-boot.md`: Spring Security.
- `docs/topics/testing/integration-testing.md`: token trong test.
- `docs/topics/identity-security/keycloak.md`, `docs/topics/architecture/rest-api.md`: sổ cái đã đọc token.
- `docs/how-to/run-checks.md`: test Java cũng bật Keycloak.
- `docs/architecture/workspace.dsl`: sổ cái gọi Keycloak.
- `services/wallet-ledger/README.md`, `CLAUDE.md`: API, cấu hình, bản đồ.
- `docs/STATUS.md`, `docs/architecture/09-decisions/README.md`, `docs/architecture/c4-views.md`: sinh lại.

## Self-check questions

1. Service đọc `iss` trước khi kiểm chữ ký. Vì sao làm vậy vẫn an toàn?
2. Kẻ tấn công lấy khoá công khai của `alpha` làm bí mật để ký HS256. Dòng nào từ chối token đó?
3. Hai mươi yêu cầu tới cùng lúc khi chưa có khoá và Keycloak treo. Mỗi yêu cầu chờ bao lâu, và vì sao không phải hai mươi lần giới hạn?
4. Kẻ tấn công gửi hàng nghìn token mang khoá bịa. Keycloak nhận bao nhiêu lời gọi?
5. Vì sao Keycloak ngừng thì trả 503 chứ không phải 401?
6. Vì sao tắt chống CSRF ở đây là an toàn? Khi nào thì không còn an toàn?
7. ID token cũng do Keycloak ký, đúng issuer, còn hạn. Vì sao không được nhận?

## Owner result

Chưa có.

## Review hours

Chưa có.
