---
title: "PostgreSQL"
type: topic
group: data
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "DB: PostgreSQL, MySQL, MongoDB, Oracle."
---

## Câu hỏi tự kiểm

1. Tài khoản của ứng dụng đã không có quyền `UPDATE`, `DELETE` trên bút toán. Vì sao vẫn cần trigger?
2. Trigger theo câu lệnh khác trigger theo hàng ở chỗ nào, và vì sao ở đây chọn theo câu lệnh?
3. Khoá ngoại gồm cả `tenant_id` chặn được lỗi nào mà khoá ngoại chỉ theo `id` không chặn?
4. Nhiều hàng có `reverses_transaction_id` trống vẫn chèn được dù cột nằm trong khoá duy nhất. Vì sao?
5. Vì sao migration và ứng dụng dùng hai tài khoản khác nhau?
6. `seq` của outbox tăng theo thứ tự chèn. Điều đó có nghĩa hàng `seq` nhỏ luôn thấy được trước hàng `seq` lớn không?

## PostgreSQL ở dự án này

Mỗi service sở hữu database của mình. Sổ cái dùng database `ledger`; Keycloak dùng database `keycloak` trên cùng máy chủ.

| Thứ | Ở đâu |
| --- | --- |
| Tạo role và database | [01-keycloak.sh](../../../deploy/postgres/init/01-keycloak.sh), [02-ledger.sh](../../../deploy/postgres/init/02-ledger.sh) |
| Bảng của sổ cái | [V1__ledger_schema.sql](../../../services/wallet-ledger/src/main/resources/db/migration/V1__ledger_schema.sql) |
| Quyền và trigger | [V2__append_only_guards.sql](../../../services/wallet-ledger/src/main/resources/db/migration/V2__append_only_guards.sql) |
| Chỉ mục cho sự kiện chưa gửi | [V4__outbox_unpublished_index.sql](../../../services/wallet-ledger/src/main/resources/db/migration/V4__outbox_unpublished_index.sql) |
| Test với PostgreSQL thật | [LedgerSchemaTest.java](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/schema/LedgerSchemaTest.java) |

## Hai tài khoản

| Role | Ai dùng | Được làm gì |
| --- | --- | --- |
| `ledger_migration` | Chỉ Flyway, chạy bên trong tiến trình của ứng dụng | Sở hữu database `ledger`, nên tạo được bảng |
| `ledger_app` | Ứng dụng khi chạy | Kết nối, và đúng các quyền mà migration cấp trên từng bảng |

Việc tách này giới hạn thiệt hại khi kẻ tấn công chỉ dùng được **kết nối của `ledger_app`**, ví dụ qua lỗi chèn SQL: từ kết nối đó không xoá được bảng, không tắt được trigger.

Nó **không** bảo vệ khi cả tiến trình của ứng dụng bị chiếm. Flyway chạy trong tiến trình đó, nên tiến trình cũng giữ mật khẩu của `ledger_migration`, và tài khoản này tắt được trigger, xoá được bút toán và bảng. Muốn bỏ điểm yếu này thì chạy migration thành một bước riêng, để ứng dụng không nhận mật khẩu đó.

Mặc định PostgreSQL cho mọi role kết nối vào mọi database; script thu quyền đó lại (`REVOKE ALL ... FROM PUBLIC`), nên `keycloak` không vào được `ledger` và ngược lại.

| Bảng | Quyền của `ledger_app` |
| --- | --- |
| `account`, `ledger_transaction`, `ledger_entry` | Đọc, chèn |
| `account_balance` | Đọc, chèn, sửa hai cột `balance`, `updated_at` |
| `outbox_event` | Đọc, chèn, sửa cột `published_at` |

`SELECT ... FOR UPDATE` cũng cần quyền `UPDATE` trên ít nhất một cột. Vì vậy `ledger_app` chỉ khoá được hàng của hai bảng cuối.

## Bút toán chỉ được ghi thêm

Bút toán sai thì sửa bằng giao dịch đảo, không sửa hay xoá hàng cũ. Cơ sở dữ liệu giữ quy tắc này bằng hai lớp:

1. **Quyền**: `ledger_app` không có `UPDATE`, `DELETE`, `TRUNCATE` trên `ledger_transaction` và `ledger_entry`.
2. **Trigger**: từ chối ba lệnh đó với mọi tài khoản, kể cả chủ của bảng. Lỗi nêu tên bảng, mã SQLSTATE `23001`.

Lớp thứ hai cần vì chủ bảng luôn có đủ quyền trên bảng của mình: một migration viết nhầm `UPDATE ledger_entry` vẫn chạy nếu chỉ có lớp thứ nhất.

Trigger không chặn được mọi thứ:

- **Người cố ý**: chủ bảng tắt được trigger hay xoá được bảng, và tài khoản quản trị bỏ qua được mọi thứ.
- **Lệnh `ALTER TABLE` viết lại bảng**: nó đổi giá trị của các hàng mà không chạy trigger nào. Ví dụ, chủ bảng chạy `ALTER TABLE ledger_transaction ALTER COLUMN note TYPE text USING 'rewritten'` là đổi `note` của mọi giao dịch. Một migration có thể làm vậy do vô ý, nên lệnh đổi kiểu cột trên hai bảng này phải được soát kỹ.

Trigger chạy theo câu lệnh (`FOR EACH STATEMENT`), không theo hàng. Nó từ chối cả câu lệnh không khớp hàng nào, và `TRUNCATE` chỉ có loại trigger này.

## Khoá và ràng buộc

- **Tiền** là `bigint`, đơn vị nhỏ nhất của đồng tiền. Không dùng số dấu phẩy động, vì nó làm tròn.
- **Khoá duy nhất gồm `tenant_id`**: hai tenant có thể có cùng số ví hay cùng khoá chống trùng. Ngoại lệ là các UUID sinh ngẫu nhiên: khoá chính và `outbox_event.event_id`.
- **Khoá ngoại cũng gồm `tenant_id`**: bút toán của tenant này không trỏ được tới ví hay giao dịch của tenant khác. Vì khoá ngoại cần một khoá duy nhất ở bảng đích, `account` và `ledger_transaction` có thêm khoá `(tenant_id, id)`.
- **Giá trị trống không bằng nhau** trong khoá duy nhất. Nhờ vậy `(tenant_id, reverses_transaction_id)` cho nhiều giao dịch thường (cột trống) mà mỗi giao dịch chỉ bị đảo một lần.
- **`CHECK`** giữ các luật của một hàng: `amount > 0`, loại giao dịch, `note` tối đa 140 ký tự, chỉ tài khoản `SYSTEM_TEST_FUNDS` được âm.

`CHECK` chỉ nhìn một hàng. Tổng nợ bằng tổng có, và số dư không âm, là luật giữa nhiều hàng; mã của service giữ chúng (trang [ACID transactions](acid-transactions.md)).

## Cột thời gian của sổ cái

`ledger_transaction.created_at`, `ledger_entry.created_at` và `account_balance.updated_at` lấy giá trị của `now()`, tức là lúc giao dịch cơ sở dữ liệu **bắt đầu**. Giao dịch mở trước mà ghi sau sẽ mang thời gian cũ hơn, nên `updated_at` của một ví có thể lùi lại. Không cột nào trong ba cột cho biết thứ tự các lần đổi số dư.

## Số thứ tự của outbox

`outbox_event.seq` là cột `GENERATED ALWAYS AS IDENTITY`: cơ sở dữ liệu gán lúc chèn, ứng dụng không tự đặt. Số được gán lúc chèn chứ không phải lúc commit. Hai giao dịch chạy song song vì vậy có thể commit ngược thứ tự: hàng `seq` 8 hiện ra trước hàng `seq` 7. Điều này ảnh hưởng gì tới thứ tự gửi: trang [Event-driven design](../messaging/event-driven-design.md).

Hàng đã gửi ở lại trong bảng. Chỉ mục `outbox_event_unpublished_idx` chỉ gồm các hàng có `published_at` trống (`WHERE published_at IS NULL`), nên việc tìm hàng tiếp theo không chậm đi khi bảng lớn dần.

## Khoá tư vấn

Khoá tư vấn là một con số mà các phiên thoả thuận dùng làm khoá; PostgreSQL không gắn nó với hàng hay bảng nào. Sổ cái dùng nó để mỗi lúc chỉ một bản của service gửi sự kiện:

| Loại | Được nhả khi |
| --- | --- |
| Theo giao dịch, `pg_try_advisory_xact_lock` | Giao dịch kết thúc, dù commit hay huỷ |
| Theo phiên, `pg_try_advisory_lock` | Gọi nhả, hoặc phiên kết thúc; huỷ giao dịch thì khoá vẫn còn |

Sổ cái dùng loại thứ nhất. Với bể kết nối, phiên sống lâu hơn một lượt dùng, nên khoá theo phiên bị quên sẽ ở lại trong bể. So sánh đầy đủ: [0032](../../architecture/09-decisions/0032-outbox-relay-lock-and-order.md).

## Script khởi tạo

Image PostgreSQL chạy các file trong `/docker-entrypoint-initdb.d` một lần, khi thư mục dữ liệu trống. Script đọc mật khẩu từ biến môi trường bằng `\getenv` của `psql`, nên mật khẩu không nằm trên dòng lệnh nào. Có script mới thì phải tạo lại dữ liệu; xem [Chạy lát trên máy](../../how-to/run-the-slice.md).

## Nguồn

Tài liệu PostgreSQL 18, đọc ngày 2026-12-26:

- Trigger theo câu lệnh, `TRUNCATE`: <https://www.postgresql.org/docs/18/sql-createtrigger.html>.
- Cột identity, giá trị trống trong khoá duy nhất: <https://www.postgresql.org/docs/18/sql-createtable.html>.
- `now()` là lúc giao dịch bắt đầu: <https://www.postgresql.org/docs/18/functions-datetime.html>.
- Khoá tư vấn, đọc ngày 2026-12-28: <https://www.postgresql.org/docs/18/explicit-locking.html>.
- Quyền trên lược đồ `public`: <https://www.postgresql.org/docs/18/ddl-schemas.html>.
