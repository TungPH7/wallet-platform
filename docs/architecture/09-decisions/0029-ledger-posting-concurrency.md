---
title: "0029. Ghi sổ đồng thời: READ COMMITTED kèm khoá hàng số dư theo thứ tự"
status: proposed
date: 2026-12-26
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm Task 7 của chặng 1 (`changes/stage-1/plan.md`); chủ dự án chấp nhận hoặc bác. Kế hoạch đã định thứ tự các bước và việc khoá theo mã tài khoản; mức cô lập và cách xử lý khoá trùng do trang này chọn.

## Context and Problem Statement

Nhiều lệnh có thể ghi vào cùng một ví cùng lúc. Sổ cái phải giữ số dư không âm, không trừ tiền hai lần cho một khoá chống trùng, và không để hai lệnh treo vì chờ nhau. Cần chọn mức cô lập của giao dịch, cách khoá, và cách nhận ra khoá đã dùng.

## Decision Drivers

- Ví không bao giờ âm, kể cả khi các lệnh chạy song song (thiết kế mục 6.3).
- Bên gọi đọc lại được giao dịch đã có khi khoá bị trùng (0025 điểm 7).
- Lệnh hợp lệ không hỏng chỉ vì có lệnh khác chạy cùng lúc: chặng 1 không có thử lại ở service (0025 điểm 12).
- Dễ giải thích và dễ kiểm bằng test.

## Considered Options

- `READ COMMITTED`, khoá hàng số dư bằng `FOR UPDATE` theo thứ tự mã tài khoản
- `SERIALIZABLE` hoặc `REPEATABLE READ`, thử lại khi gặp lỗi `40001`
- Cập nhật có điều kiện: `UPDATE ... SET balance = balance - x WHERE balance >= x`

## Decision Outcome

Chosen option: "`READ COMMITTED`, khoá hàng số dư bằng `FOR UPDATE` theo thứ tự mã tài khoản", because lệnh tới sau chờ rồi làm tiếp với số dư mới, nên không cần thử lại.

- **Khoá theo một thứ tự.** Câu lệnh khoá có `ORDER BY account_id`, nên hai lần ghi không chờ chéo nhau.
- **Khoá chống trùng dùng `INSERT ... ON CONFLICT DO NOTHING`.** Vi phạm khoá duy nhất làm hỏng cả giao dịch của bên gọi; cách này thì không.
- **`DuplicateIdempotencyKeyException` không huỷ giao dịch chung** (`noRollbackFor`). Bên gọi bắt nó, đọc giao dịch cũ, rồi commit bình thường.
- **Bên gọi có giao dịch ở mức cao hơn thì mức của bên gọi thắng.** Spring bỏ qua mức khai ở `post` và `reverse` khi chúng tham gia giao dịch có sẵn. Lệnh gặp tranh chấp khi đó hỏng với `40001` và không chuyển tiền; bên gọi phải tự thử lại. Đã chạy ở `REPEATABLE READ` và `SERIALIZABLE`, với cùng ví và với cùng khoá chống trùng: `stricterCallerFailsOnContentionAndMovesNoMoney`.

Loại `SERIALIZABLE` và `REPEATABLE READ`, vì mọi bên gọi phải có vòng thử lại, và ví càng nhiều lệnh thì càng hay phải thử lại.

Loại cập nhật có điều kiện, vì một giao dịch nhiều dòng vẫn phải cập nhật theo thứ tự để tránh khoá chéo, và câu `UPDATE` không khớp hàng nào thì không cho biết lý do.

### Consequences

- Good, because lệnh hợp lệ không hỏng vì tranh chấp, và lỗi nghiệp vụ có tên rõ ràng.
- Good, because bên gọi dùng một giao dịch cho cả hai trường hợp, lệnh mới và lệnh gửi lại.
- Bad, because các lệnh trên cùng một ví chạy lần lượt. Mọi giao dịch với `SYSTEM_TEST_FUNDS` của một tenant cũng vậy.
- Bad, because bên gọi chỉ được ghi một lần trong mỗi giao dịch cơ sở dữ liệu. Ghi hai lần thì thứ tự khoá không còn bảo đảm; mã không chặn điều này, chỉ ghi trong tài liệu của lớp.
- Bad, because lệnh chờ khoá không có giới hạn thời gian cho tới khi Task 8 đặt `statement-timeout`. Từ Task 8, giới hạn đó là 2 giây ([0030](0030-database-time-limits.md)).

### Confirmation

`LedgerPostingConcurrencyTest` và `LedgerPostingServiceTest` của `services/wallet-ledger`. Bỏ khoá hàng, đổi thứ tự khoá, bỏ `ON CONFLICT` hay bỏ `noRollbackFor` đều làm test hỏng; kết quả ở `changes/stage-1/units/07-ledger-posting.md`.

## Pros and Cons of the Options

### `READ COMMITTED` và `FOR UPDATE`

- Good, because không cần thử lại, và là mức mặc định của PostgreSQL.
- Bad, because đúng hay không phụ thuộc việc mọi nơi ghi số dư đều khoá trước. Khi service chạy chỉ có một nơi ghi; lúc tạo cơ sở dữ liệu, migration dữ liệu mẫu cũng ghi số dư.

### `SERIALIZABLE` hoặc `REPEATABLE READ`

- Good, because quên khoá thì cơ sở dữ liệu báo lỗi, không để ví âm.
- Bad, because mọi bên gọi phải chạy lại cả giao dịch khi gặp `40001`.

### Cập nhật có điều kiện

- Good, because ít lượt đi về cơ sở dữ liệu hơn.
- Bad, because không phân biệt được "thiếu tiền", "vượt giới hạn" và "không có tài khoản" nếu không hỏi thêm.

## More Information

- Tài liệu PostgreSQL 18 đã đọc ngày 2026-12-26: [mức cô lập](https://www.postgresql.org/docs/18/transaction-iso.html), [khoá](https://www.postgresql.org/docs/18/explicit-locking.html), [kiểm khoá duy nhất](https://www.postgresql.org/docs/18/index-unique-checks.html).
- Spring Framework, mục `PROPAGATION_REQUIRED`: giao dịch tham gia "silently ignoring the local isolation level", <https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html>, đọc ngày 2026-12-26.
- Giải thích từng bước: [ACID transactions](../../topics/data/acid-transactions.md).
- [0025](0025-transfer-rules-stage-1.md) điểm 1, 2, 7, 12.
