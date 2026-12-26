# wallet-ledger

Ví và sổ cái: giữ ví của người dùng, bút toán kép và số dư, cho mọi tenant. Viết bằng Java và Spring Boot, dữ liệu trong PostgreSQL.

Đây là môi trường thử nghiệm: không có tiền thật và không có dữ liệu cá nhân thật.

Hiện có: lược đồ của sổ cái, dữ liệu mẫu, phần ghi bút toán kép, API ví và chuyển tiền, hai điểm kiểm khoẻ. API chưa đọc token, nên ngoài test mọi yêu cầu nhận 401.

## Cấu trúc

| Đường dẫn | Nội dung |
| --- | --- |
| `src/main/resources/db/migration/` | Migration SQL của Flyway: `V1` tạo bảng, `V2` chặn sửa và xoá bút toán |
| `src/main/java/dev/walletplatform/ledger/posting/` | Ghi giao dịch và giao dịch đảo: `LedgerPostingService`. Nơi duy nhất ghi sổ khi service chạy |
| `src/main/java/dev/walletplatform/ledger/transfer/` | Lệnh chuyển tiền và hai thao tác của API: `TransferService`, `TransferController`, `WalletController` |
| `src/main/java/dev/walletplatform/ledger/web/` | Câu trả lời lỗi: `ProblemAdvice`, `LedgerErrorCode`; `ProblemReportValve` cho yêu cầu mà Tomcat tự từ chối |
| `src/main/java/dev/walletplatform/ledger/security/` | `CallerContext`: tenant và người gọi của một yêu cầu |
| `src/main/java/dev/walletplatform/ledger/database/` | Nguồn dữ liệu, giới hạn thời gian, phân loại lỗi của PostgreSQL |
| `src/main/java/dev/walletplatform/ledger/sampledata/` | Migration 3, viết bằng Java: mở ví từ file dữ liệu mẫu |
| `src/main/java/dev/walletplatform/ledger/tenants/` | Đọc file tenant lúc khởi động |
| `src/main/resources/application.yaml` | Mọi thiết lập và giá trị mặc định |
| `Dockerfile` | Image tối thiểu: jar do Maven dựng, trên `JAVA_BASE_IMAGE` của `deploy/versions.env`, chạy không phải root |

Lược đồ, hai lớp chặn và hai tài khoản cơ sở dữ liệu: trang [PostgreSQL](../../docs/topics/data/postgresql.md). Cách Spring Boot nối các phần lại: trang [Java và Spring Boot](../../docs/topics/backend-java/java-spring-boot.md).

Luật của ví và bút toán: trang [Ví điện tử](../../docs/topics/fintech/e-wallet.md). Khoá, mức cô lập, thứ tự ghi: trang [ACID transactions](../../docs/topics/data/acid-transactions.md).

## API

Hợp đồng: [wallet-ledger-v1.yaml](../../contracts/openapi/wallet-ledger-v1.yaml). Giải thích: trang [REST API](../../docs/topics/architecture/rest-api.md).

| Thao tác | Việc |
| --- | --- |
| `GET /v1/wallets/me` | Số ví và số dư của người gọi |
| `POST /v1/transfers` | Chuyển tiền tới một ví cùng tenant. Cần header `Idempotency-Key` |

Người gọi là thuộc tính `CallerContext.REQUEST_ATTRIBUTE` của yêu cầu, do mã phía máy chủ đặt. Không header hay tham số nào của người gọi đặt được nó. Hiện chỉ test đặt.

Mã lỗi và câu chữ lấy từ [error-codes.yaml](../../contracts/errors/error-codes.yaml). Thêm một mã: sửa file đó, `LedgerErrorCode`, và điểm 22 của [0025](../../docs/architecture/09-decisions/0025-transfer-rules-stage-1.md).

## Biến cấu hình

| Biến môi trường | Bắt buộc | Nội dung |
| --- | --- | --- |
| `LEDGER_DB_URL` | có | Địa chỉ JDBC, ví dụ `jdbc:postgresql://127.0.0.1:<POSTGRES_PORT>/ledger` |
| `LEDGER_DB_APP_PASSWORD` | có | Mật khẩu của `ledger_app`, tài khoản mà ứng dụng dùng khi chạy |
| `LEDGER_DB_MIGRATION_PASSWORD` | có | Mật khẩu của `ledger_migration`, chỉ Flyway dùng. Flyway chạy trong service, nên tiến trình của service giữ cả hai mật khẩu |
| `WALLETPLATFORM_TENANTS_FILE` | có | File tenant, ví dụ `deploy/tenants/tenants.local.yaml` |
| `WALLETPLATFORM_DATABASE_STATEMENTTIMEOUT` | không, mặc định `2s` | Giới hạn của một câu lệnh, kể cả chờ khoá (`walletplatform.database.statement-timeout`) |
| `WALLETPLATFORM_DATABASE_SOCKETTIMEOUT` | không, mặc định `3s` | Giới hạn chờ PostgreSQL trả lời, số giây nguyên (`walletplatform.database.socket-timeout`). Bể kết nối dùng cùng giá trị |
| `WALLETPLATFORM_TRANSFER_MAXBODYSIZE` | không, mặc định `16KB` | Cỡ tối đa của thân yêu cầu chuyển tiền (`walletplatform.transfer.max-body-size`) |
| `WALLETPLATFORM_SAMPLEDATA_ENABLED` | không, mặc định `false` | Bật dữ liệu mẫu (`walletplatform.sample-data.enabled`) |
| `WALLETPLATFORM_SAMPLEDATA_TENANTS` | khi bật | `id` các tenant cần nạp, cách nhau bằng dấu phẩy (`walletplatform.sample-data.tenants`) |
| `WALLETPLATFORM_SAMPLE_DATA_FILE` | khi bật | File dữ liệu mẫu, ví dụ `deploy/tenants/sample-data.yaml` |

Các tên như `SAMPLEDATA`, `STATEMENTTIMEOUT` viết liền vì Spring Boot bỏ dấu gạch nối khi đổi tên thuộc tính thành tên biến môi trường.

Hai giới hạn thời gian không áp cho migration. Quá hạn thì trả 503 `DEPENDENCY_TIMEOUT`; lý do ở [0030](../../docs/architecture/09-decisions/0030-database-time-limits.md).

Dữ liệu mẫu chỉ nạp được khi cơ sở dữ liệu được tạo. Bật nó trên cơ sở dữ liệu đã có thì ứng dụng dừng và nói cách tạo lại; tắt nó sau khi đã nạp thì dữ liệu ở lại.

## Chạy trong lát

```bash
bash scripts/slice.sh up --all
bash scripts/slice.sh logs wallet-ledger
```

Mục của service ở `deploy/compose/services.yaml`: bật dữ liệu mẫu cho `alpha`, không mở cổng ra máy. Cách xử lý lỗi: [Chạy lát trên máy](../../docs/how-to/run-the-slice.md).

## Chạy ngoài lát

Cần hạ tầng của lát đang chạy (`bash scripts/slice.sh up`). Ở thư mục gốc của repo:

```bash
mise exec -- mvn -q -pl services/wallet-ledger -am package -DskipTests
(
  set -a
  . deploy/versions.env
  . deploy/compose/.env.local
  LEDGER_DB_URL="jdbc:postgresql://127.0.0.1:$POSTGRES_PORT/ledger"
  WALLETPLATFORM_TENANTS_FILE=deploy/tenants/tenants.local.yaml
  WALLETPLATFORM_SAMPLE_DATA_FILE=deploy/tenants/sample-data.yaml
  WALLETPLATFORM_SAMPLEDATA_ENABLED=true
  WALLETPLATFORM_SAMPLEDATA_TENANTS=alpha
  mise exec -- java -jar services/wallet-ledger/target/wallet-ledger-0.1.0-SNAPSHOT.jar
)
```

Ứng dụng nghe ở cổng 8080; đổi bằng `SERVER_PORT`.

| Điểm kiểm khoẻ | Trả 200 khi |
| --- | --- |
| `GET /actuator/health/liveness` | Tiến trình còn chạy |
| `GET /actuator/health/readiness` | Ứng dụng nhận được yêu cầu và gọi được PostgreSQL; không thì 503 |

## Chạy test

Cần Docker đang chạy:

```bash
mise exec -- mvn -q -pl services/wallet-ledger -am verify
```

Test bật PostgreSQL thật, tạo role bằng chính `deploy/postgres/init/02-ledger.sh`. Cách tổ chức: trang [Integration test](../../docs/topics/testing/integration-testing.md).
