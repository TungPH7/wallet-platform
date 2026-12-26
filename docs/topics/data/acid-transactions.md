---
title: "ACID transactions"
type: topic
group: data
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "ACID transactions"
---

## Câu hỏi tự kiểm

1. Hai lệnh cùng ghi nợ một ví ở mức `READ COMMITTED`. Bỏ `FOR UPDATE` thì ví âm bằng cách nào?
2. Vì sao khoá các số dư theo thứ tự mã tài khoản, không theo thứ tự các dòng của lệnh?
3. Hai giao dịch cùng chèn một khoá chống trùng. Giao dịch sau biết kết quả lúc nào?
4. Sau lỗi vi phạm khoá duy nhất, câu lệnh tiếp theo trong cùng giao dịch nhận lỗi gì? Nêu ba cách tránh.
5. Vì sao chèn hàng giữ khoá chống trùng trước khi kiểm số dư?
6. `SERIALIZABLE` cũng ngăn được ví âm. Đổi lại phải làm gì?
7. Service gửi `COMMIT` rồi hết giờ chờ. Giao dịch đã ghi hay chưa, và người gọi nên làm gì?

## Transaction ở sổ cái

ACID là bốn bảo đảm của một giao dịch cơ sở dữ liệu. Một lần ghi bút toán, do [LedgerPostingService](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/posting/LedgerPostingService.java) làm, cần cả bốn:

| Bảo đảm | Nghĩa ở đây |
| --- | --- |
| Atomicity (trọn vẹn) | Hàng giao dịch, các bút toán và các số dư cùng được ghi, hoặc không gì được ghi |
| Consistency (nhất quán) | Tổng nợ bằng tổng có, ví không âm. `CHECK` và khoá ngoại giữ một phần, mã của service giữ phần còn lại |
| Isolation (cô lập) | Hai lệnh cùng lúc trên một ví không cùng tiêu một khoản tiền |
| Durability (bền vững) | Lệnh đã commit thì còn sau khi PostgreSQL khởi động lại. Dự án dùng mặc định của PostgreSQL và chưa có test cho điều này |

## Thứ tự các bước

Mọi bước nằm trong một giao dịch, do `post` tự mở hoặc do bên gọi mở:

1. Chèn hàng `ledger_transaction`. Khoá chống trùng được giữ từ đây.
2. Khoá các hàng `account_balance` liên quan, theo thứ tự mã tài khoản.
3. Tính số dư mới; từ chối nếu ví âm hoặc vượt giới hạn.
4. Chèn các bút toán.
5. Cập nhật số dư.

Bước 1 đứng trước bước 3 vì lệnh gửi lại thường tới khi tiền đã đi. Kiểm số dư trước thì người dùng nhận "không đủ tiền" cho một lệnh đã thành công.

## Mức cô lập và khoá hàng

PostgreSQL mặc định dùng `READ COMMITTED`: mỗi câu lệnh thấy dữ liệu đã commit lúc câu lệnh đó bắt đầu. Chỉ đọc số dư rồi ghi thì không an toàn:

| Lệnh 1 | Lệnh 2 |
| --- | --- |
| Đọc số dư: 100 | |
| | Đọc số dư: 100 |
| Ghi nợ 100, ghi số dư 0, commit | |
| | Ghi nợ 100, ghi số dư 0, commit |

Hai lệnh đã tiêu 200 từ ví có 100. `SELECT ... FOR UPDATE` ngăn điều đó: lệnh 2 chờ ở bước đọc, và khi lệnh 1 commit thì nhận **giá trị mới** của hàng, là 0.

Ở `REPEATABLE READ`, cùng tình huống đó làm lệnh 2 hỏng với SQLSTATE `40001`, và cả giao dịch phải chạy lại (đã thử). Lý do chọn `READ COMMITTED` kèm khoá hàng: [0029](../../architecture/09-decisions/0029-ledger-posting-concurrency.md).

`FOR UPDATE` cần quyền `UPDATE` trên ít nhất một cột của bảng. Vì vậy `ledger_app` khoá được hàng của `account_balance`, không khoá được hàng của `account` hay hai bảng sổ cái.

## Khoá chéo

A chuyển cho B cùng lúc B chuyển cho A. Nếu mỗi lệnh khoá ví gửi trước, mỗi bên giữ một hàng và chờ hàng của bên kia.

PostgreSQL phát hiện tình huống này sau khi một bên đã chờ quá `deadlock_timeout` (mặc định 1 giây), rồi huỷ một trong hai giao dịch với SQLSTATE `40P01`. Không đoán được giao dịch nào bị huỷ.

Cách tránh là mọi giao dịch lấy khoá theo cùng một thứ tự. Ở đây là `ORDER BY account_id` ngay trong câu lệnh khoá.

Thứ tự này chỉ đúng **trong một lần ghi**. Bên gọi ghi hai lần trong cùng một giao dịch thì vẫn có thể gặp khoá chéo.

## Chờ khoá có giới hạn

Một giao dịch giữ khoá lâu thì các giao dịch sau chờ theo. `statement_timeout` của PostgreSQL chặn điều đó: câu lệnh quá hạn, kể cả khi chỉ đang chờ khoá, bị huỷ với SQLSTATE `57014`. Sổ cái đặt 2 giây; người gọi nhận 503 và gửi lại cùng khoá chống trùng.

Khó hơn là lúc `COMMIT`. Mạng đứt sau khi PostgreSQL nhận `COMMIT` thì service không biết giao dịch đã ghi hay chưa. Khoá chống trùng giải quyết điều đó: gửi lại thì nhận kết quả cũ nếu đã ghi. Chi tiết: [0030](../../architecture/09-decisions/0030-database-time-limits.md).

## Hai giao dịch cùng một khoá duy nhất

Giao dịch thứ hai không báo lỗi ngay. Nó chờ giao dịch thứ nhất kết thúc:

- thứ nhất commit: thứ hai gặp trùng khoá;
- thứ nhất bị huỷ: thứ hai chèn được, như thể chưa có ai chèn.

Nhờ vậy khoá chống trùng đúng cả khi hai lệnh tới cùng lúc, mà service không cần khoá riêng.

### Sau khi gặp trùng

Lỗi vi phạm khoá duy nhất (`23505`) làm hỏng cả giao dịch: mọi câu lệnh sau nhận `25P02` cho tới khi huỷ. Ba cách để đọc được hàng đã có:

| Cách | Cái giá |
| --- | --- |
| Huỷ, đọc trong giao dịch mới | Bên gọi phải tự quản hai giao dịch |
| `SAVEPOINT` trước khi chèn, quay lại nó khi lỗi | Thêm lệnh cho mọi lần ghi, kể cả lần không trùng |
| `INSERT ... ON CONFLICT DO NOTHING` | Không có lỗi: câu lệnh chèn 0 hàng, và service phải tự hỏi khoá nào bị trùng |

Service dùng cách thứ ba. `ledger_transaction` có hai khoá duy nhất có thể trùng: khoá chống trùng, và khoá chỉ cho đảo một giao dịch một lần. Khi chèn được 0 hàng, service hỏi khoá chống trùng trước, nên gửi lại một lệnh đảo là "trùng khoá" chứ không phải "đã đảo".

Spring còn một lớp nữa: ngoại lệ đi qua `@Transactional` đánh dấu giao dịch chung là phải huỷ, kể cả khi bên gọi đã bắt ngoại lệ. `noRollbackFor` bỏ điều đó cho riêng `DuplicateIdempotencyKeyException`, vì khi ấy chưa ghi gì.

## Test canh các điều trên

| Điều | Test |
| --- | --- |
| Lỗi giữa chừng không để lại gì | `failureAfterEntriesRollsEverythingBack_IT14` |
| 20 lệnh cùng lúc không làm ví âm | `concurrentDebitsNeverOverdraw` |
| 100 lệnh ngược chiều không gặp `40P01` | `oppositeTransfersDoNotDeadlock` |
| Thứ tự khoá | `balancesAreLockedInTheOrderOfTheAccountIds` |
| Lệnh trùng chờ lệnh đầu | `repeatedKeyWaitsAndIsADuplicateWhenTheFirstCommits_IT16`, `repeatedKeyWaitsAndIsPostedWhenTheFirstRollsBack` |
| Đọc được giao dịch cũ sau khi trùng | `callerCanReadTheFirstTransactionAfterADuplicateKey_IT16` |
| Chờ khoá có giới hạn | `lockWaitBeyondStatementTimeoutReturnsDependencyTimeout` |
| Đã ghi mà hết giờ ở `COMMIT` | `transferThatCommittedBeforeTheTimeoutIsReplayed_IT16` |

Chúng nằm trong [LedgerPostingServiceTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/posting/LedgerPostingServiceTest.java) và [LedgerPostingConcurrencyTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/posting/LedgerPostingConcurrencyTest.java), hai test cuối trong [DatabaseLimitsTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/database/DatabaseLimitsTest.java).

## Nguồn

Tài liệu PostgreSQL 18, đọc ngày 2026-12-26:

- Mức cô lập: <https://www.postgresql.org/docs/18/transaction-iso.html>.
- Khoá hàng, khoá chéo: <https://www.postgresql.org/docs/18/explicit-locking.html>. `deadlock_timeout`: <https://www.postgresql.org/docs/18/runtime-config-locks.html>.
- `statement_timeout`: <https://www.postgresql.org/docs/18/runtime-config-client.html>.
- Quyền cần cho `FOR UPDATE`: <https://www.postgresql.org/docs/18/sql-select.html>.
- Chờ ở khoá duy nhất: <https://www.postgresql.org/docs/18/index-unique-checks.html>. `ON CONFLICT`: <https://www.postgresql.org/docs/18/sql-insert.html>.
- Giao dịch hỏng và `ROLLBACK TO`: <https://www.postgresql.org/docs/18/tutorial-transactions.html>. Mã lỗi: <https://www.postgresql.org/docs/18/errcodes-appendix.html>.

Spring Framework, `PROPAGATION_REQUIRED` và dấu "phải huỷ": <https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html>, đọc cùng ngày.

Đã tự chạy trên PostgreSQL của dự án: `23505` rồi `25P02`, `ON CONFLICT DO NOTHING`, `SAVEPOINT`, `40001` (bằng `psql`); chờ ở khoá duy nhất và quyền khoá hàng (bằng test); `40P01` (bằng cách cho service khoá theo thứ tự dòng). Kết quả ở [bản ghi đơn vị 07](../../../changes/stage-1/units/07-ledger-posting.md).
