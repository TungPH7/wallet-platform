---
title: "0030. Giới hạn thời gian của lời gọi tới PostgreSQL và câu trả lời khi quá hạn"
status: proposed
date: 2026-12-27
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm Task 8 của chặng 1 (`changes/stage-1/plan.md`); chủ dự án chấp nhận hoặc bác. Kế hoạch đã định hai giới hạn, giá trị mặc định và mã lỗi `DEPENDENCY_TIMEOUT`. Cách đặt chúng, giới hạn của bể kết nối và cách phân loại lỗi do trang này chọn.

## Context and Problem Statement

Một lệnh chuyển chờ PostgreSQL ở nhiều chỗ: chờ khoá, chờ mạng, chờ một kết nối rảnh. Chỗ nào không có giới hạn thì chỗ đó treo luồng xử lý. Khi quá hạn, người gọi cần biết đúng loại lỗi, và gửi lại phải an toàn cả khi tiền đã đi.

## Decision Drivers

- Mọi lời gọi ra ngoài tiến trình có giới hạn đặt bằng cấu hình ([0025](0025-transfer-rules-stage-1.md) điểm 12).
- Migration dài không được bị cắt giữa chừng.
- Quá hạn không được hiện ra như lỗi của chính service.
- Chặng 1 không thử lại trong service (0025 điểm 12).

## Considered Options

- Hai giới hạn đặt trên kết nối của ứng dụng, và bể kết nối theo cùng giới hạn của socket
- `lock_timeout` cộng `statement_timeout`
- Giới hạn của Spring: `spring.jdbc.template.query-timeout` hoặc thời hạn của giao dịch

## Decision Outcome

Chosen option: "Hai giới hạn đặt trên kết nối của ứng dụng, và bể kết nối theo cùng giới hạn của socket", because hai giới hạn đó phủ mọi câu lệnh, kể cả `COMMIT`, và không chạm tới migration.

| Cấu hình | Mặc định | Ai áp | Chặn điều gì |
| --- | --- | --- | --- |
| `walletplatform.database.statement-timeout` | 2 giây | Máy chủ PostgreSQL | Câu lệnh chạy lâu, kể cả lúc chờ khoá |
| `walletplatform.database.socket-timeout` | 3 giây, số giây nguyên | Driver trong service | Mạng hay máy chủ không trả lời |

- **Bể kết nối dùng lại `socket-timeout`** cho hai việc: chờ một kết nối rảnh, và hỏi một kết nối đã nghỉ xem còn sống không. Nhờ vậy lời gọi trên kết nối đã nghỉ báo lỗi sớm như trên kết nối đang dùng.
- **Flyway không nhận giới hạn nào.** Spring Boot dựng cho Flyway một nguồn dữ liệu riêng, chỉ lấy địa chỉ của nguồn chính.
- **Giới hạn tính cho từng lời gọi, không cho cả yêu cầu.** Một lệnh chuyển gọi PostgreSQL nhiều lần, nên khi mọi lời gọi đều chậm mà chưa quá hạn, cả yêu cầu lâu hơn giới hạn.

### Trạng thái sau khi quá hạn

| Quá hạn | Kết nối | Giao dịch |
| --- | --- | --- |
| `statement-timeout` (SQLSTATE `57014`) | Còn dùng được, về lại bể | Bị huỷ, chưa ghi gì |
| `socket-timeout` | Driver đóng; bể bỏ nó và mở cái khác | Chưa tới `COMMIT`: PostgreSQL huỷ. Đang ở `COMMIT`: **có thể đã ghi** |

Vì trường hợp cuối, 503 `DEPENDENCY_TIMEOUT` không có nghĩa là tiền chưa đi. Người gọi gửi lại cùng khoá: lệnh đã ghi thì nhận lại kết quả cũ, chưa ghi thì được ghi.

### Phân loại lỗi

| Lỗi | Trả lời |
| --- | --- |
| `57014`; hết giờ đọc socket; bể không có kết nối rảnh; kết nối đã nghỉ không trả lời | 503 `DEPENDENCY_TIMEOUT` |
| Không nối được, kết nối đứt, máy chủ đang tắt hay đang bật, hết chỗ kết nối | 503 `UPSTREAM_UNAVAILABLE` |
| Lỗi khác | 500 `INTERNAL_ERROR` |

Hai chỗ mặc định của thư viện làm mất nguyên nhân thật, và mã phải bù lại:

- **Huỷ giao dịch trên kết nối đã đóng.** Spring huỷ giao dịch sau mỗi lỗi; kết nối đã đóng thì việc huỷ cũng lỗi, và lỗi đó thay chỗ lỗi hết giờ. `LedgerTransactionManager` bỏ qua việc huỷ khi kết nối đã đóng.
- **Bể hỏi kết nối đã nghỉ.** Driver đóng kết nối và không nói là do hết giờ. `DatabaseFailure` nhận ra trường hợp này qua SQLSTATE `08003`.

Loại `lock_timeout`, vì `statement_timeout` đã tính cả thời gian chờ khoá; thêm một con số nữa mà không chặn thêm gì.

Loại giới hạn của Spring, vì nó không phủ `COMMIT` và không giúp khi mạng im lặng.

### Consequences

- Good, because không lời gọi nào tới PostgreSQL chờ mãi, và lệnh chờ khoá có giới hạn.
- Good, because người gọi phân biệt được "chậm" với "không nối được", và gửi lại an toàn trong cả hai.
- Bad, because một ví có nhiều lệnh dồn lại thì lệnh chờ quá 2 giây nhận 503, dù dữ liệu không sai.
- Bad, because ngay sau khi mạng đứt rồi nối lại, vài lời gọi vẫn có thể nhận 503: bể chỉ hỏi lại kết nối đã nghỉ quá nửa giây.
- Bad, because hai chỗ bù ở trên dựa vào cách HikariCP và driver báo lỗi. Bản mới của chúng có thể đổi điều đó; test sẽ hỏng khi ấy.

### Confirmation

`DatabaseLimitsTest` và `DatabaseFailureTest` của `services/wallet-ledger`: có một proxy làm chậm hoặc ngắt mạng giữa service và PostgreSQL thật. Kết quả ở [bản ghi đơn vị 08](../../../changes/stage-1/units/08-transfer-api.md).

## Pros and Cons of the Options

### Hai giới hạn trên kết nối, bể theo giới hạn của socket

- Good, because áp cho mọi câu lệnh mà từng chỗ gọi không phải nhớ.
- Bad, because service phải tự dựng nguồn dữ liệu thay vì chỉ dùng cấu hình có sẵn của Spring Boot.

### `lock_timeout` cộng `statement_timeout`

- Good, because phân biệt được chờ khoá với câu lệnh chậm.
- Bad, because thêm một cấu hình, mà người gọi vẫn nhận cùng một mã.

### Giới hạn của Spring

- Good, because chỉ là một dòng cấu hình.
- Bad, because driver phải gửi được lệnh huỷ tới máy chủ, điều không làm được khi mạng im lặng.

## More Information

Đọc ngày 2026-12-26 và 2026-12-27:

- `statement_timeout`, `lock_timeout`: <https://www.postgresql.org/docs/18/runtime-config-client.html>. Đặt `lock_timeout` bằng hay lớn hơn `statement_timeout` là vô ích.
- `socketTimeout` của driver, tính bằng giây, quá hạn thì kết nối bị đóng: tài liệu của pgjdbc, <https://github.com/pgjdbc/pgjdbc/blob/REL42.7.14/docs/content/documentation/use.md>.
- Bể kết nối: tài liệu không nói rõ lỗi trông thế nào khi hỏi kết nối đã nghỉ; đọc từ mã `HikariPool.getConnection`, `PoolBase.isConnectionDead` của HikariCP 7.1.0 và đã thử.
- Lỗi khi huỷ thay chỗ lỗi đầu: mã `TransactionTemplate.rollbackOnException` của Spring Framework 7.1.0, và đã thử.
- Mức cô lập và khoá: [0029](0029-ledger-posting-concurrency.md).
