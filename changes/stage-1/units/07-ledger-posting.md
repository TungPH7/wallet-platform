---
title: "Đơn vị 07: ghi bút toán kép và các bất biến"
---

## Unit

- Số và tên: 07, ghi bút toán kép và các bất biến.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 7.
- Nhánh: `stage-1/07-ledger-posting`, tạo từ `main` ở commit `11e2a24` (merge của pull request #26).
- Commit:
  - `feat: add double-entry posting with balance and append-only invariants`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 07`: liên kết pull request.
  - `fix: test the key lookup filters and correct two pages`: vòng sửa sau soát.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/27>. Kết quả CI của commit cuối xem ở pull request #27.

## What changed and why

Sổ cái ghi được giao dịch. `LedgerPostingService` có hai lệnh: `post` ghi một giao dịch với các bút toán và số dư của nó, `reverse` ghi giao dịch đảo. Hai lệnh giữ các luật sau, kể cả khi nhiều lệnh chạy cùng lúc:

- tổng nợ bằng tổng có;
- ví không âm và không vượt `Money.MAX_AMOUNT`;
- một khoá chống trùng có nhiều nhất một giao dịch;
- lỗi giữa chừng thì không còn gì của giao dịch đó.

Chưa có API nào gọi chúng; Task 8 thêm lệnh chuyển tiền.

Giải thích: [ACID transactions](../../../docs/topics/data/acid-transactions.md), [Ví điện tử](../../../docs/topics/fintech/e-wallet.md), [Unit test](../../../docs/topics/testing/unit-testing.md). Lựa chọn đáng kể: [0029](../../../docs/architecture/09-decisions/0029-ledger-posting-concurrency.md).

### Chủ dự án nên xem trước

1. **Các lệnh trên cùng một ví chạy lần lượt** (0029). Lệnh sau chờ lệnh trước, không báo lỗi và không cần thử lại. Hiện chưa có giới hạn thời gian chờ; Task 8 đặt nó.
2. **Đảo giao dịch cũng phải giữ luật số dư.** Người nhận đã tiêu tiền thì `reverse` bị từ chối, không làm ví âm.
3. **Không đảo được một giao dịch đảo.** Tài liệu nguồn không nói trường hợp này; đây là lựa chọn của người viết.

### Trường hợp kế hoạch để mở

| Trường hợp | Đã chọn | Căn cứ |
| --- | --- | --- |
| Đảo giao dịch không có, hoặc của tenant khác | `TransactionNotFoundException`, cùng một câu trả lời | 0025 điểm 9, cùng lý lẽ: không để lộ thứ của tenant khác |
| Đảo một `REVERSAL` | `TransactionNotReversibleException` | Lựa chọn của người viết: một chuỗi đảo qua lại làm khó biết giao dịch gốc còn hiệu lực hay không |
| Đảo một `OPENING` | Được | IT-18: sai thì sửa bằng bút toán đảo, không trừ loại nào |
| `reverse` lại với cùng khoá, dù cùng hay khác giao dịch gốc | `DuplicateIdempotencyKeyException` | 0025 điểm 7. Bên gọi phân biệt bằng `request_hash`, ở lệnh đảo là `reversal:<mã giao dịch gốc>` |
| `post` với loại `REVERSAL` | Từ chối | Các dòng do bên gọi tự chọn có thể không phải bản đảo của giao dịch gốc |
| Một tài khoản ở nhiều dòng | Được; luật số dư áp cho tổng của tài khoản đó | Thiết kế mục 6.3 nói về số dư, không về từng dòng |
| Các dòng của một tài khoản triệt tiêu nhau | Được. Chặn chuyển cho chính mình là việc của lệnh chuyển | 0025 điểm 8, Task 8 |
| Tài khoản của tenant khác trong một dòng | `AccountNotFoundException`. Khoá ngoại của cơ sở dữ liệu cũng từ chối (`rowsOfTwoTenantsCannotBeLinked`) | 0025 điểm 9 |
| Tổng vượt 64 bit | `ArithmeticException`, không ghi gì | 0025 điểm 1 |
| `note` dài hơn 140 ký tự; khoá, hash, tenant hay người gọi trống | `IllegalArgumentException` khi tạo yêu cầu | Lược đồ của Task 6a |

`TransactionNotFoundException` và `TransactionNotReversibleException` là hai ngoại lệ thêm so với kế hoạch.

### Lựa chọn khi làm

- **Luật không cần cơ sở dữ liệu nằm trong constructor** của `PostingRequest` và `PostingLine`, nên không tạo được một yêu cầu sai.
- **`rejectsLinesAcrossTenants` là integration test.** Kế hoạch xếp nó vào unit test, nhưng một dòng chỉ có mã tài khoản, và tenant của tài khoản chỉ cơ sở dữ liệu biết.
- **Lỗi giả của IT-14 chỉ nằm trong test.** Test dựng service với một `JdbcClient` ném lỗi ở câu `UPDATE account_balance`. Mã chạy thật không có công tắc nào.
- **Không cần thêm quyền cho `ledger_app`**, nên không có migration mới. Đã thử: tài khoản này khoá được hàng của `account_balance` và `outbox_event`, không khoá được ba bảng còn lại.
- **Dữ liệu mẫu**: số dư mở đầu vượt `Money.MAX_AMOUNT` bị từ chối trước khi migration đầu tiên chạy (việc để lại từ vòng soát của Task 6a).

### Kết nối trong test đồng thời

Mỗi lệnh mở giao dịch, tức là lấy một kết nối, rồi chờ tới khi mọi lệnh đều có kết nối mới bắt đầu. Để đủ kết nối, test đặt cho riêng mình bể 101 kết nối và thời gian chờ 60 giây, và container của test cho phép 200 kết nối. `application.yaml` không đổi.

Thử lại với bể 10 kết nối: hai test nhiều lệnh nhất hỏng với `not every command got a database connection in time`, không qua nhầm.

## Evidence

### Test hỏng trước

Mọi test viết trước, khi service mới chỉ ném `UnsupportedOperationException` và các record chưa kiểm gì:

```text
Tests run: 6, Failures: 0, Errors: 6, Skipped: 0 -- in dev.walletplatform.ledger.posting.LedgerPostingConcurrencyTest
Tests run: 24, Failures: 1, Errors: 23, Skipped: 0 -- in dev.walletplatform.ledger.posting.LedgerPostingServiceTest
Tests run: 12, Failures: 12, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.PostingRequestTest
SampleDataTest.openingBalanceAboveTheWalletLimitIsRefused:207
```

### PostgreSQL xử lý khoá trùng thế nào

Chạy bằng `psql` trong một container riêng với `POSTGRES_IMAGE`:

```text
BEGIN; INSERT INTO t VALUES ('K',1); SELECT * FROM t;
ERROR:  23505: duplicate key value violates unique constraint "t_pkey"
ERROR:  25P02: current transaction is aborted, commands ignored until end of transaction block

BEGIN; INSERT INTO t VALUES ('K',1) ON CONFLICT DO NOTHING; SELECT * FROM t; COMMIT;
INSERT 0 0
 K | 0
COMMIT

REPEATABLE READ, một phiên khác commit thay đổi sau lần đọc đầu, rồi SELECT ... FOR UPDATE:
ERROR:  40001: could not serialize access due to concurrent update
```

### Phá mã để kiểm test

Phá từng chỗ, chạy ba lớp test ghi sổ, rồi trả về như cũ:

| Phá | Test hỏng |
| --- | --- |
| Bỏ `FOR UPDATE` | `concurrentDebitsNeverOverdraw`, `oppositeTransfersDoNotDeadlock` |
| Khoá theo thứ tự giảm dần; bỏ `ORDER BY` | `balancesAreLockedInTheOrderOfTheAccountIds`, cả hai lần |
| Khoá từng hàng theo thứ tự dòng | `oppositeTransfersDoNotDeadlock` (PostgreSQL báo `deadlock detected`), `balancesAreLockedInTheOrderOfTheAccountIds` |
| Bỏ `@Transactional` của `post` | 7 test, có `failureAfterEntriesRollsEverythingBack_IT14` |
| Commit kể cả khi có ngoại lệ | 7 test, có `failureAfterEntriesRollsEverythingBack_IT14` |
| Bỏ `noRollbackFor` | `callerCanReadTheFirstTransactionAfterADuplicateKey_IT16` |
| Chèn khoá sau khi kiểm số dư | `duplicateKeyIsDetectedBeforeBalanceCheck`, `repeatedKeyWaitsAndIsADuplicateWhenTheFirstCommits_IT16` |
| Bỏ `ON CONFLICT` | 6 test |
| Coi mọi khoá trùng là khoá chống trùng | `secondReversalIsRejected_IT18`, `concurrentReversalsReverseOnce_IT18` |
| Cộng không kiểm tràn, ở số dư và ở tổng | `balanceBeyond64BitsIsRefused`, `totalBeyond64BitsIsRefused` |
| Lệch một ở giới hạn dưới và giới hạn trên | `overdraftIsRejectedAndNothingIsWritten_IT12`, `creditAboveBalanceLimitIsRejected` |
| Áp giới hạn trên cho cả `SYSTEM_TEST_FUNDS` | `testFundsHaveNoBalanceLimit` |
| Bỏ lọc tenant ở câu khoá, ở câu đọc giao dịch gốc | `rejectsLinesAcrossTenants`, `reversalOfAnUnknownOrForeignTransactionIsRejected` |
| Không đổi chiều các dòng khi đảo | 4 test |
| Bỏ lọc tenant, rồi bỏ lọc người gọi, ở câu tìm khoá chống trùng | `secondReversalWithAKeyOfAnotherTenantOrCallerIsNotADuplicate_IT17`, cả hai lần |
| Bỏ `noRollbackFor` chỉ ở `reverse` | `callerCanGoOnAfterADuplicateKeyOfAReversal_IT16` |
| Không ghi `updated_at` | `postWritesEntriesAndBalancesInOneTransaction_IT13` |

Lần đầu, `testFundsHaveNoBalanceLimit` vẫn qua khi luật của nó bị phá, vì test không đưa số dư vượt giới hạn. Test đã được sửa và bắt được lỗi.

### Test sau khi xong

```text
$ mise exec -- mvn -pl services/wallet-ledger -am verify   (thoát 0)
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.testsupport.ContainerImagesTest
Tests run: 13, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.support.tenants.TenantDirectoryTest
Tests run: 19, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.support.yaml.YamlNodeTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.health.HealthEndpointsTest
Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.LedgerPostingConcurrencyTest
Tests run: 24, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.LedgerPostingServiceTest
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.PostingRequestTest
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.schema.LedgerSchemaTest
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.schema.SampleDataTest
```

### Test đồng thời, 20 lần liên tiếp

```text
$ for i in $(seq 1 20); do
    mise exec -- mvn -pl services/wallet-ledger -am test -Dtest=LedgerPostingConcurrencyTest -Dsurefire.failIfNoSpecifiedTests=false
  done
run 1: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 2: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 3: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 4: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 5: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 6: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 7: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 8: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 9: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 10: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 11: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 12: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 13: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 14: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 15: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 16: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 17: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 18: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 19: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
run 20: exit 0; Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
```

### Độ phủ

Ngưỡng: 85% dòng, 80% nhánh cho mỗi module.

| Module | Dòng | Nhánh |
| --- | --- | --- |
| `wallet-ledger` | 271/275 (98,5%) | 74/74 (100,0%) |
| `platform-support` | 57/57 (100,0%) | 28/28 (100,0%) |

### Toàn bộ kiểm tra

`bash scripts/check.sh` thoát 0, mọi bước qua. Dòng cuối:

```text
== coverage: java
== source: no hard-coded tenant or image
check-no-hardcoded-values: ok, 16 values and 6 images not found in the code
== all checks passed
```

### Vòng sửa sau soát

Vòng soát độc lập kết luận: đúng yêu cầu, chất lượng cần sửa (2 lỗi quan trọng, 5 lỗi nhỏ). Không có lỗi về tiền, và cách service chạy không đổi.

| Phát hiện | Sửa |
| --- | --- |
| Hai điều kiện lọc của câu tìm khoá chống trùng không có test | `secondReversalWithAKeyOfAnotherTenantOrCallerIsNotADuplicate_IT17` |
| Trang Integration test nói bể 10 kết nối thì không có tranh chấp. Sai: người soát bỏ `FOR UPDATE`, chạy với bể 10, và số lệnh ghi nợ được nhận vượt mức ở cả 10 lần | Nói đúng: nhiều nhất 10 lệnh tranh chấp cùng lúc. Sửa cả chú thích của lớp test |
| `noRollbackFor` của `reverse` không có test | `callerCanGoOnAfterADuplicateKeyOfAReversal_IT16` |
| Không nói điều gì xảy ra khi bên gọi dùng mức cô lập khác | Ghi trong 0029 và tài liệu của lớp; thêm test `stricterCallerFailsOnContentionAndMovesNoMoney` ở hai mức |
| 0029 nói chỉ có một nơi ghi số dư | Thêm "khi service chạy", và nêu migration dữ liệu mẫu |
| Trang Ví điện tử nói lệch thì "biết ngay" | Sửa thành "kiểm được" |
| `updated_at` không có test | Thêm phép so. Trang PostgreSQL nói các cột thời gian không cho biết thứ tự đổi số dư |

```text
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.PostingRequestTest
Tests run: 28, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.LedgerPostingServiceTest
Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.posting.LedgerPostingConcurrencyTest
```

`bash scripts/check.sh` thoát 0 sau khi sửa. Độ phủ không đổi.

### Chưa chạy, chưa xác nhận

- Lệnh chờ khoá quá lâu: chưa có giới hạn, chưa có test. Task 8.
- Hai lần ghi trong cùng một giao dịch cơ sở dữ liệu có thể gặp khoá chéo với một giao dịch khác. Mã không chặn; tài liệu của lớp cấm. Chưa dựng lại bằng test.
- Không kiểm hai tài khoản của một giao dịch có cùng đơn vị tiền: chặng 1 chỉ có VND (0025 điểm 1).

## Docs touched

- `docs/topics/data/acid-transactions.md`, `docs/topics/testing/unit-testing.md`, `docs/topics/fintech/e-wallet.md`: viết nội dung, `build_status: in-progress`.
- `docs/architecture/09-decisions/0029-ledger-posting-concurrency.md`: trang mới, `proposed`.
- `docs/topics/data/postgresql.md`: quyền cần cho `FOR UPDATE`, cột thời gian.
- `docs/topics/testing/integration-testing.md`: cách viết test đồng thời.
- `services/wallet-ledger/README.md`, `CLAUDE.md`: phần ghi bút toán.
- `docs/STATUS.md`, `docs/architecture/09-decisions/README.md`: sinh lại.

## Self-check questions

1. Hai lệnh cùng ghi nợ một ví có 100 đồng, mỗi lệnh 100. Kể từng bước điều xảy ra, có và không có `FOR UPDATE`.
2. A chuyển cho B cùng lúc B chuyển cho A. Vì sao thứ tự khoá theo mã tài khoản làm khoá chéo không xảy ra?
3. Lệnh gửi lại tới khi ví đã hết tiền. Điều gì khiến nó không nhận "không đủ tiền"?
4. Vì sao service dùng `ON CONFLICT DO NOTHING` thay vì bắt lỗi vi phạm khoá duy nhất?
5. Test với 20 luồng vẫn có thể không kiểm được tranh chấp nào. Khi nào, và test ở đây tránh điều đó ra sao?
6. Người nhận đã tiêu tiền, rồi có yêu cầu đảo lệnh chuyển. Hệ thống làm gì, và vì sao không cho ví âm?

## Owner result

Chưa có.

## Review hours

Chưa có.
