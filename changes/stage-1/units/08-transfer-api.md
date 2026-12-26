---
title: "Đơn vị 08: lệnh chuyển tiền và khoá chống trùng"
---

## Unit

- Số và tên: 08, lệnh chuyển tiền và khoá chống trùng.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 8.
- Nhánh: `stage-1/08-transfer-api`, tạo từ `main` ở commit `d0c93b1` (merge của pull request #27).
- Commit:
  - `feat: add transfer command with idempotency key and error catalog`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 08`: liên kết pull request.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/28>. Kết quả CI của commit cuối xem ở pull request #28.

## What changed and why

Sổ cái trả lời `POST /v1/transfers` và `GET /v1/wallets/me` đúng hợp đồng:

- **Một khoá, một lệnh.** Gửi lại một lệnh đã ghi thì nhận lại kết quả cũ, kể cả khi ví đã hết tiền hay khi lần đầu hết giờ. Lệnh bị từ chối không giữ khoá.
- **Danh mục lỗi chung.** Mã, mã trạng thái và câu chữ hai ngôn ngữ nằm ở `contracts/errors/error-codes.yaml`. Service đọc nó qua `ErrorCatalog`.
- **Giới hạn thời gian với PostgreSQL.** Quá hạn thì trả 503 `DEPENDENCY_TIMEOUT`. Lệnh chờ khoá không còn chờ mãi như ở đơn vị 07.

Giải thích: [REST API](../../../docs/topics/architecture/rest-api.md), [ACID transactions](../../../docs/topics/data/acid-transactions.md), [Integration test](../../../docs/topics/testing/integration-testing.md). Lựa chọn đáng kể: [0030](../../../docs/architecture/09-decisions/0030-database-time-limits.md).

### Chủ dự án nên xem trước

1. **Danh mục lỗi có thêm hai mã:** `NOT_FOUND` (404) cho đường dẫn không tồn tại và `METHOD_NOT_ALLOWED` (405). Bản đầu ở 0025 điểm 22 không có mã cho hai trường hợp này, trong khi kế hoạch đòi mọi lỗi có `code`. Phiên điều phối quyết ngày 2026-12-27; đã sửa ở 0025, kế hoạch và danh mục.
2. **503 không có nghĩa là tiền chưa đi.** Hết giờ đúng lúc `COMMIT` thì lệnh có thể đã ghi. Gửi lại cùng khoá là an toàn (0030).
3. **Ngoài test, mọi yêu cầu nhận 401** cho tới khi Task 9 nối token.

### Quyết định của phiên điều phối

| Quyết định | Lý do | Cái giá nếu sai |
| --- | --- | --- |
| Thêm `NOT_FOUND` và `METHOD_NOT_ALLOWED` vào danh mục | Kế hoạch đòi mọi lỗi có `code` và hai ngôn ngữ | Đổi hai mã ở 0025, kế hoạch, danh mục và nơi dùng chúng |
| Ở vòng sửa này, thay lần chạy đủ `check.sh` trên máy bằng chạy từng bước trên máy cộng với CI trên commit cuối | Máy không bật được Keycloak trong giới hạn thời gian khi đang tải việc khác | Một commit hỏng trên nhánh của task, CI bắt được trước khi merge |

### Trường hợp kế hoạch để mở

| Trường hợp | Đã chọn |
| --- | --- |
| Người gọi được đặt bằng gì | Thuộc tính của yêu cầu, do mã phía máy chủ đặt. Test đặt bằng một filter chỉ có trong test |
| Lệnh gửi lại được tìm khi nào | Trước mọi kiểm tra khác, trong cùng giao dịch cơ sở dữ liệu |
| Độ dài `note` | Đếm theo ký tự như PostgreSQL và OpenAPI: một biểu tượng cảm xúc là một |
| `note` là `null`, là số, có U+0000 hay nửa cặp surrogate | `INVALID_NOTE`. PostgreSQL không lưu được U+0000 |
| `note` là chuỗi rỗng | Hợp lệ, khác với không có `note` |
| Số tiền `1.0`, `1e3`, `"150"` | `INVALID_AMOUNT` |
| Trường lạ; trường lặp | Bỏ qua; `MALFORMED_BODY` |
| Thân quá 16 KB | 413 `PAYLOAD_TOO_LARGE`; cỡ là cấu hình |
| Hai header `Idempotency-Key` | `IDEMPOTENCY_KEY_INVALID` |
| `Accept` không phải JSON | Vẫn trả JSON. 406 sau khi đã ghi sẽ báo lỗi cho một lệnh thành công |
| `Accept-Language` lạ hoặc sai cú pháp | Tiếng Việt |
| Lỗi 4xx mà danh mục không có mã, như 406, 417, 431 | 400 `MALFORMED_BODY`, theo cách RFC 9110 mục 15 cho đọc mã lạ |
| Tomcat tự trả 501, 505 | 400 `MALFORMED_BODY`: lỗi ở yêu cầu, gửi lại không giúp được |
| `title` và `detail` | Cùng một câu: danh mục có một câu cho mỗi mã |

### Lựa chọn khi làm

- **Thân yêu cầu được đọc bằng tay**, không gắn vào một lớp: mỗi trường có mã lỗi riêng, và số tiền không đi qua số thực.
- **Bể kết nối dùng lại `socket-timeout`.** Để mặc định thì lời gọi trên kết nối đã nghỉ chờ lâu hơn giới hạn đã đặt.
- **Log không có chi tiết lỗi của máy chủ** (`logServerErrorDetail=false`), vì chi tiết đó trích cả hàng dữ liệu.
- **Yêu cầu Tomcat tự từ chối cũng trả dạng lỗi chung.** Tomcat cho thay lớp viết trang lỗi bằng thuộc tính `errorReportValveClass`; `ProblemReportValve` dùng nó.
- **Tắt phần đọc biểu mẫu của Spring** (`multipart`, `formcontent`). Để bật thì biểu mẫu sai dạng thành 500 thay vì 415 hay 405.
- **Không cần thêm quyền cho `ledger_app`**, nên không có migration mới.
- **Không đổi hợp đồng** `wallet-ledger-v1.yaml`.

## Evidence

### Test hỏng trước

Test của service viết trước, khi `TransferService` chỉ ném `UnsupportedOperationException`:

```text
Tests run: 18, Failures: 7, Errors: 11, Skipped: 0 -- in dev.walletplatform.ledger.transfer.TransferServiceTest
```

Test của lớp HTTP viết khi controller và phần lỗi đã có, nên chúng không có lần hỏng đầy đủ như trên. Lần chạy đầu của chúng tìm ra ba lỗi thật:

| Lỗi | Sửa |
| --- | --- |
| Hết giờ ở `COMMIT` trả 500 thay vì 503: lỗi khi huỷ giao dịch thay chỗ lỗi hết giờ | `LedgerTransactionManager` |
| Kết nối đã nghỉ mà PostgreSQL chậm: trả `UPSTREAM_UNAVAILABLE` thay vì `DEPENDENCY_TIMEOUT` | `DatabaseFailure` |
| Mã trạng thái không chuẩn (499) từ một filter thành 500 | `ProblemErrorController` |

Test của danh mục lỗi viết cùng lúc với mã, không có lần hỏng trước.

### Test sau khi xong

```text
$ mise exec -- mvn -pl services/wallet-ledger,libs/java/platform-support -am verify   (thoát 0)
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.testsupport.ContainerImagesTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.testsupport.LatencyProxyTest
Tests run: 27, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.support.errors.ErrorCatalogTest
Tests run: 13, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.support.tenants.TenantDirectoryTest
Tests run: 19, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.support.yaml.YamlNodeTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.database.DatabaseFailureTest
Tests run: 9, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.database.DatabaseLimitsTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.database.DatabasePropertiesTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.health.HealthEndpointsTest
Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.LedgerPostingConcurrencyTest
Tests run: 28, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.LedgerPostingServiceTest
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.PostingRequestTest
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.schema.LedgerSchemaTest
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.schema.SampleDataTest
Tests run: 73, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.transfer.TransferApiTest
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.transfer.TransferCommandTest
Tests run: 18, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.transfer.TransferServiceTest
Tests run: 73, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.web.ProblemAnswersTest
```

Mọi câu trả lời của hai thao tác trong các test đều được so với `wallet-ledger-v1.yaml`.

### Phá mã để kiểm test

Phá từng chỗ, chạy các lớp test của phần đó, rồi trả về như cũ:

| Phá | Test hỏng |
| --- | --- |
| Bỏ phép so mã băm | `noteIsReturnedAndReplayed_IT16`, `sameKeyDifferentBodyIsRejected`, `waitingCallWithAnotherContentIsRejected` |
| Không tìm lệnh cũ trước các kiểm tra | `sameKeyDifferentBodyIsRejected` |
| Không bắt `DuplicateIdempotencyKeyException` | `waitingCallWithAnotherContentIsRejected`, `concurrentSameKeyWritesOnce`, `concurrentSameKeyWritesOnceWhenBalanceEqualsAmount_IT16`, `waitingCallReplaysTheFirst_IT16` |
| Bỏ kiểm chuyển cho chính mình | `businessRulesAnswer422`, `responsesMatchOpenApi`, `transferToOwnWalletIsRejected` |
| Bỏ kiểm đơn vị tiền | `wrongFieldIsRefusedWithItsOwnCode`, `otherCurrencyIsRejected` |
| Vẫn huỷ giao dịch trên kết nối đã đóng | `transferThatCommittedBeforeTheTimeoutIsReplayed_IT16` |
| Không coi `57014` là quá hạn | `eachFailureHasItsKind`, `lockWaitBeyondStatementTimeoutReturnsDependencyTimeout`, `waitForTheKeyIsLimitedToo` |
| Không nhận ra hết giờ đọc socket | `eachFailureHasItsKind`, `slowDatabaseReturnsDependencyTimeoutWithinConfiguredTime`, `transferThatCommittedBeforeTheTimeoutIsReplayed_IT16` |
| Không nhận ra kết nối đã nghỉ mà chậm | `eachFailureHasItsKind`, `slowDatabaseIsNoticedOnIdleConnectionsInTheSameTime` |
| Bỏ giới hạn câu lệnh | `lockWaitBeyondStatementTimeoutReturnsDependencyTimeout`, `migrationsHaveNoTimeLimit`, `waitForTheKeyIsLimitedToo` |
| Bỏ giới hạn socket | `slowDatabaseReturnsDependencyTimeoutWithinConfiguredTime`, `transferThatCommittedBeforeTheTimeoutIsReplayed_IT16` |
| Để mặc định thời gian hỏi kết nối đã nghỉ | `slowDatabaseIsNoticedOnIdleConnectionsInTheSameTime` |
| Cho chi tiết lỗi của máy chủ vào lỗi | `errorOfTheDatabaseDoesNotQuoteTheRow` |
| Bỏ lọc tenant khi tìm ví | 25 test, có `walletOfAnotherTenantLooksLikeNoWallet_IT11`, `recipientInOtherTenantIsNotFound_IT11`, `sameKeyInTwoTenantsIsTwoTransfers_IT17` |
| Bỏ lọc tenant khi tìm khoá | 19 test, có `walletOfAnotherTenantLooksLikeNoWallet_IT11`, `recipientInOtherTenantIsNotFound_IT11`, `sameKeyInTwoTenantsIsTwoTransfers_IT17` |
| Bỏ lọc người gọi khi tìm khoá | `rejectedTransferReleasesTheKey_IT16`, `sameKeyOfTwoCallersIsTwoTransfers` |
| Cắt số tiền còn 64 bit | `amountOutsideTheRulesIsRefused` |
| Nhận số có phần thập phân | `amountOutsideTheRulesIsRefused` |
| Nhận trường lặp | `wrongFieldIsRefusedWithItsOwnCode` |
| Không tính `note` vào mã băm | `noteIsReturnedAndReplayed_IT16`, `anyDifferenceInTheContentChangesTheHash`, `hashIsTheOneThatIsDocumented`, `sameKeyDifferentBodyIsRejected` |
| Lệch một ở giới hạn trên của số tiền | `amountOutsideTheRulesIsRefused` |
| Bỏ mã riêng của 404 | `unknownPathIs404_IT06` |
| Bỏ mã riêng của 405 | `otherMethodIs405_IT06`, `otherMethodWithABrokenFormIs405`, `requestThatTomcatRefusesIsAProblemToo_IT06` |
| Coi 501, 505 của Tomcat là lỗi máy chủ | `requestThatTomcatRefusesIsAProblemToo_IT06` |
| Coi các mã 4xx khác là lỗi máy chủ | `clientErrorWithoutACodeOfItsOwnIs400`, `requestThatTomcatRefusesIsAProblemToo_IT06` |
| Bật lại `multipart` | `otherMediaTypeIs415` |
| Bật lại `formcontent` | `otherMethodWithABrokenFormIs405` |
| Dùng lại trang lỗi của Tomcat | `requestThatTomcatRefusesIsAProblemToo_IT06`, `brokenRequestLineIsAnsweredInVietnamese` |
| Bỏ qua ngôn ngữ khi Tomcat từ chối | `requestThatTomcatRefusesIsAProblemToo_IT06` |
| Đổi mã trạng thái của `METHOD_NOT_ALLOWED` trong danh mục | `catalogEntriesHaveStatusAndBothLanguages_IT06` |
| Từ chối chuyển cho chính mình nhưng vẫn ghi | `businessRulesAnswer422` |
| Ghi xong trước khi gửi `COMMIT` | `transferCutOffBeforeItsCommitIsWrittenByTheRetry_IT16`, `transferThatCommittedBeforeTheTimeoutIsReplayed_IT16` |
| Đổi mã của lỗi mất kết nối | `databaseThatIsGoneReturnsUpstreamUnavailable`, `transferCutOffBeforeItsCommitIsWrittenByTheRetry_IT16` |

Lần đầu, không test nào hỏng khi chi tiết lỗi của máy chủ được đưa vào lỗi. `errorOfTheDatabaseDoesNotQuoteTheRow` được thêm và bắt được.

Chỗ "từ chối nhưng vẫn ghi" lọt qua phép so cũ, vốn chỉ đòi số bút toán là 2 hoặc 4. Test nay so toàn bộ số giao dịch, số bút toán và số dư trước và sau lời gọi.

### Kết nối đứt trước khi PostgreSQL nhận `COMMIT`

`transferCutOffBeforeItsCommitIsWrittenByTheRetry_IT16` cắt kết nối sau câu lệnh cuối, ngay trước `COMMIT`. Kết quả: 503 `UPSTREAM_UNAVAILABLE`, sổ không đổi. Gửi lại cùng khoá thì nhận 201 và tiền chuyển đúng một lần.

### Lỗi do Spring hoặc Tomcat tự trả

Mọi câu trả lời lỗi có `code`. Vòng soát độc lập tìm ra các trường hợp chưa đúng; test của chúng được viết trước và hỏng trước khi sửa (28 hỏng, 1 lỗi trong `ProblemAnswersTest`).

| Yêu cầu | Trước | Nay |
| --- | --- | --- |
| Đường dẫn không có | 404 không `code` | 404 `NOT_FOUND` |
| Phương thức không có, kể cả `TRACE` | 405 không `code` | 405 `METHOD_NOT_ALLOWED` |
| `multipart/form-data` thiếu boundary, `multipart/mixed` | 500 | 415 `UNSUPPORTED_MEDIA_TYPE` |
| `PUT` với biểu mẫu sai dạng | 500 | 405 `METHOD_NOT_ALLOWED` |
| `%zz`, `%2F`, `%00` trong đường dẫn; header quá dài; `Content-Length`, `Expect`, `Transfer-Encoding` hay phiên bản HTTP sai | Trang HTML của Tomcat | 400 `MALFORMED_BODY` |

Dòng đầu của yêu cầu hỏng, như có `{` trong đường dẫn, thì Tomcat chưa đọc header: câu trả lời luôn bằng tiếng Việt.

### Proof IT-15

```text
$ mise exec -- mvn -pl services/wallet-ledger -am verify
Tests run: 73, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.transfer.TransferApiTest
```

`missingIdempotencyKeyIs400_IT15`: 400 `IDEMPOTENCY_KEY_REQUIRED`, không ghi gì. `returns201ThenReplays200WithHeader_IT15_IT16`: 201 khi có khoá.

Kết quả: đạt

### Proof IT-16

Hai test đồng thời của kế hoạch, 20 lần liên tiếp:

```text
$ for i in $(seq 1 20); do
    mise exec -- mvn -pl services/wallet-ledger -am test '-Dtest=TransferServiceTest#concurrentSameKeyWritesOnce+concurrentSameKeyWritesOnceWhenBalanceEqualsAmount_IT16' -Dsurefire.failIfNoSpecifiedTests=false
  done
run 1: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 2: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 3: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 4: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 5: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 6: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 7: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 8: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 9: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 10: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 11: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 12: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 13: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 14: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 15: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 16: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 17: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 18: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 19: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
run 20: exit 0; Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
```

Kết quả: đạt

Đây là vòng thứ hai. Vòng thứ nhất dừng sau 8 lần: lần 6 thoát 1 với `Tests run: 1, Errors: 1`, bảy lần kia qua. Log của lần 6 bị lần sau ghi đè, nên nguyên nhân chỉ là **khả năng cao, chưa chứng minh**: test không gọi được Docker. Người soát độc lập chạy lại 25 lần và giữ mọi log. Hai lần hỏng (11 và 18) có cùng dấu hiệu `Tests run: 1, Errors: 1`, và cả hai đều là `Could not find a valid Docker environment` ở bước chuẩn bị của lớp, trước khi test nào chạy. Vòng thứ hai giữ log của từng lần.

### Thời gian trả lời khi quá hạn

Giới hạn đặt 1 giây, chạy `DatabaseLimitsTest` 10 lần, cả 10 lần thoát 0:

| Test | Thời gian | Mức cho phép |
| --- | --- | --- |
| `slowDatabaseReturnsDependencyTimeoutWithinConfiguredTime` | 1024 tới 1083 ms | 1.500 ms |
| `lockWaitBeyondStatementTimeoutReturnsDependencyTimeout` | 1039 tới 1168 ms | 1.500 ms |
| `slowDatabaseIsNoticedOnIdleConnectionsInTheSameTime`, hai lời gọi | 1012 tới 1019 ms; 1011 tới 1037 ms | 3.000 ms |
| `transferThatCommittedBeforeTheTimeoutIsReplayed_IT16` | 1078 tới 1204 ms | 3.000 ms |
| `waitForTheKeyIsLimitedToo` | 1030 tới 1498 ms | 3.000 ms |

Hai dòng đầu là test của kế hoạch, giữ mức 1,5 giây. Ba dòng sau là test thêm. Lúc đo chúng cũng dùng mức 1,5 giây; một lần chạm 1.498 ms khi máy bận, nên mức của chúng đổi thành 3 giây, là lúc câu trả lời bị làm chậm mới tới. Chúng canh mã lỗi và dữ liệu, không canh con số 1,5 giây.

### Container của proxy không bật kịp

Hai lần chạy hỏng vì container Toxiproxy "không bật được", dù log của nó cho thấy nó đang chạy. Testcontainers cho Docker 5 giây để mở mọi cổng, và lớp Toxiproxy có sẵn mở 33 cổng. `LatencyProxy` nay chỉ mở 2 cổng cần dùng. Không thêm thử lại. Các lần chạy sau đó không gặp lại lỗi này.

### Bộ đệm của Nx thấy danh mục lỗi

```text
$ mise exec -- pnpm nx run dev.walletplatform:platform-support:test
chạy lại, không đổi gì:                     59 tasks: 59 succeeded, 57 cached
sau khi sửa một câu trong error-codes.yaml: 59 tasks: 59 succeeded, 47 cached
```

Lần thứ hai, `platform-support:test` chạy thật. Trả câu đó về như cũ thì lại là 57 cached.

### Chạy trong lát

`bash scripts/slice.sh up --all`, rồi gọi `wallet-ledger:8080` từ container PostgreSQL của lát:

```text
GET /v1/wallets/me                                  401 UNAUTHENTICATED, câu tiếng Việt
GET /v1/wallets/me, Accept-Language: en,
    kèm header Test-Caller mà chỉ test hiểu         401 UNAUTHENTICATED, câu tiếng Anh
GET /v1/wallets/me?<tên thuộc tính>=alpha           401 UNAUTHENTICATED
GET /actuator/health/readiness                      200 {"status":"UP"}
```

Lát và dữ liệu của nó đã được dừng và xoá sau khi thử. Lần chạy này có trước vòng sửa bên dưới; câu trả lời 404 và 405 sau khi sửa chỉ kiểm bằng test.

### Độ phủ

Ngưỡng: 85% dòng, 80% nhánh cho mỗi module.

| Module | Dòng | Nhánh |
| --- | --- | --- |
| `wallet-ledger` | 602/612 (98,4%) | 190/196 (96,9%) |
| `platform-support` | 98/101 (97,0%) | 47/48 (97,9%) |

### Toàn bộ kiểm tra

**Vòng sửa sau soát: `bash scripts/check.sh` chưa thoát 0 trên máy.** Hai lần chạy đều thoát 1 ở bước Nx: 122 trên 124 việc qua, hỏng `@wallet-platform/test-support:test` và `@wallet-platform/deploy:test` với cùng thông điệp:

```text
Error: Keycloak did not start: URL /health/ready not accessible after 180000ms
```

Nguyên nhân: máy quá tải vì việc khác. Log của container cho thấy Keycloak vẫn khởi động bình thường, không có lỗi, nhưng quá chậm so với giới hạn. Vòng này không sửa hai gói đó, và không đổi kiểm tra hay giới hạn nào.

Các bước còn lại của `check.sh` được chạy tay từng lệnh, đều thoát 0:

| Bước | Lệnh |
| --- | --- |
| Lint, typecheck, mọi project | `mise exec -- pnpm nx run-many -t lint typecheck` |
| Test, trừ hai project trên | `mise exec -- pnpm nx run-many -t test --exclude=@wallet-platform/test-support,@wallet-platform/deploy` |
| Định dạng Java | `mise exec -- mvn -q spotless:check` |
| Tài liệu | `mise exec -- pnpm docs:check` |
| Sơ đồ C4 | `bash scripts/c4.sh check` |
| Trang web tài liệu | `mise exec -- pnpm nx build docs-site` |
| ShellCheck | `git ls-files -z -- '*.sh' \| xargs -0 mise exec -- shellcheck --format=gcc` |
| Test của script | từng file `scripts/test/*.test.sh` |
| Độ phủ | `mise exec -- pnpm nx run-many -t coverage --excludeTaskDependencies` |
| Giá trị viết cứng | `bash scripts/check-no-hardcoded-values.sh` |

Lệnh test lấy phần lớn kết quả từ bộ đệm của Nx: các test đó đã chạy và qua trong hai lần `check.sh` ở trên, trên cùng mã.

Kết quả của cả script cho commit cuối là kết quả CI của pull request #28.

**Lần giao đầu**, trước vòng sửa, `bash scripts/check.sh` thoát 0 ở lần thứ tư, trên cây mã đã commit:

```text
NX   124 tasks: 124 succeeded, 100 cached
== coverage: java
== source: no hard-coded tenant or image
check-no-hardcoded-values: ok, 16 values and 7 images not found in the code
== all checks passed
```

Ba lần trước thoát 1 khi máy đang chạy nặng việc khác. Không kiểm tra nào được nới; giữa lần một và lần hai chỉ thêm mã `UNAUTHENTICATED` cho 401 xảy ra trước controller, ba lần sau chạy trên cùng mã.

| Lần | Hỏng |
| --- | --- |
| 1 | Test Java không gọi được Docker; Keycloak không sẵn sàng sau 180 giây |
| 2 | `missingSecretStopsTheScript` (đơn vị 05b) quá mức mặc định 5 giây của Vitest |
| 3 | `twoTenantKeycloakIssuesTokens` (đơn vị 05a) quá cùng mức đó: 5.080 ms |

Hai test cuối có từ trước đơn vị này. Mức 5 giây của chúng quá sát khi máy bận.

### Chưa chạy, chưa xác nhận

- Mã 403 do Spring hay một filter tự trả sẽ thành 400 `MALFORMED_BODY`: danh mục chỉ có hai mã 403 với nghĩa riêng. Hiện không có gì trả 403; Task 9 phải tự ném `TENANT_MISMATCH`.
- Tổng thời gian của một yêu cầu không có giới hạn riêng; chỉ từng lời gọi tới PostgreSQL có (0030).

## Docs touched

- `docs/architecture/09-decisions/0030-database-time-limits.md`: trang mới, `proposed`.
- `docs/architecture/09-decisions/0025-transfer-rules-stage-1.md`, `changes/stage-1/plan.md`: hai mã lỗi mới.
- `docs/architecture/09-decisions/0029-ledger-posting-concurrency.md`: thêm giới hạn chờ khoá đã có từ Task 8.
- `docs/topics/architecture/rest-api.md`: service đã trả lời, cách so nội dung, các điểm về lỗi.
- `docs/topics/data/acid-transactions.md`: giới hạn chờ khoá, hết giờ ở `COMMIT`.
- `docs/topics/testing/integration-testing.md`: cách thử phụ thuộc chậm.
- `docs/topics/backend-java/java-spring-boot.md`: nguồn dữ liệu, lỗi của API.
- `docs/topics/fintech/e-wallet.md`: lệnh chuyển.
- `services/wallet-ledger/README.md`, `CLAUDE.md`: API, cấu hình, thư mục mới.
- `docs/STATUS.md`, `docs/architecture/09-decisions/README.md`: sinh lại.

## Self-check questions

1. Hai lệnh cùng khoá tới cùng lúc, ví có đúng số tiền của một lệnh. Vì sao lệnh thứ hai không nhận "không đủ tiền"?
2. Người gọi nhận 503. Tiền đã đi chưa? Người gọi nên làm gì, và vì sao an toàn?
3. `statement-timeout` và `socket-timeout` chặn hai thứ khác nhau. Nêu một tình huống mà chỉ một trong hai có tác dụng.
4. Vì sao đọc số tiền thành số thực rồi kiểm "có phải số nguyên không" là sai?
5. Vì sao ví của tenant khác và ví không tồn tại phải trả lời giống hệt nhau?
6. Lệnh bị từ chối vì thiếu tiền. Vì sao khoá của nó không được giữ lại?

## Owner result

Chưa có.

## Review hours

Chưa có.
