# wallet-ledger

Ví và sổ cái: giữ ví của người dùng, bút toán kép và số dư, cho mọi tenant. Viết bằng Java và Spring Boot, dữ liệu trong PostgreSQL.

Đây là môi trường thử nghiệm: không có tiền thật và không có dữ liệu cá nhân thật.

Hiện có: lược đồ của sổ cái, dữ liệu mẫu, phần ghi bút toán kép, hai điểm kiểm khoẻ. Chưa có API ví và chuyển tiền, nên chỉ test gọi phần ghi bút toán.

## Cấu trúc

| Đường dẫn | Nội dung |
| --- | --- |
| `src/main/resources/db/migration/` | Migration SQL của Flyway: `V1` tạo bảng, `V2` chặn sửa và xoá bút toán |
| `src/main/java/dev/walletplatform/ledger/posting/` | Ghi giao dịch và giao dịch đảo: `LedgerPostingService`. Nơi duy nhất ghi sổ khi service chạy |
| `src/main/java/dev/walletplatform/ledger/sampledata/` | Migration 3, viết bằng Java: mở ví từ file dữ liệu mẫu |
| `src/main/java/dev/walletplatform/ledger/tenants/` | Đọc file tenant lúc khởi động |
| `src/main/resources/application.yaml` | Mọi thiết lập và giá trị mặc định |
| `Dockerfile` | Image tối thiểu: jar do Maven dựng, trên `JAVA_BASE_IMAGE` của `deploy/versions.env`, chạy không phải root |

Lược đồ, hai lớp chặn và hai tài khoản cơ sở dữ liệu: trang [PostgreSQL](../../docs/topics/data/postgresql.md). Cách Spring Boot nối các phần lại: trang [Java và Spring Boot](../../docs/topics/backend-java/java-spring-boot.md).

Luật của ví và bút toán: trang [Ví điện tử](../../docs/topics/fintech/e-wallet.md). Khoá, mức cô lập, thứ tự ghi: trang [ACID transactions](../../docs/topics/data/acid-transactions.md).

## Biến cấu hình

| Biến môi trường | Bắt buộc | Nội dung |
| --- | --- | --- |
| `LEDGER_DB_URL` | có | Địa chỉ JDBC, ví dụ `jdbc:postgresql://127.0.0.1:<POSTGRES_PORT>/ledger` |
| `LEDGER_DB_APP_PASSWORD` | có | Mật khẩu của `ledger_app`, tài khoản mà ứng dụng dùng khi chạy |
| `LEDGER_DB_MIGRATION_PASSWORD` | có | Mật khẩu của `ledger_migration`, chỉ Flyway dùng. Flyway chạy trong service, nên tiến trình của service giữ cả hai mật khẩu |
| `WALLETPLATFORM_TENANTS_FILE` | có | File tenant, ví dụ `deploy/tenants/tenants.local.yaml` |
| `WALLETPLATFORM_SAMPLEDATA_ENABLED` | không, mặc định `false` | Bật dữ liệu mẫu (`walletplatform.sample-data.enabled`) |
| `WALLETPLATFORM_SAMPLEDATA_TENANTS` | khi bật | `id` các tenant cần nạp, cách nhau bằng dấu phẩy (`walletplatform.sample-data.tenants`) |
| `WALLETPLATFORM_SAMPLE_DATA_FILE` | khi bật | File dữ liệu mẫu, ví dụ `deploy/tenants/sample-data.yaml` |

Hai biến `SAMPLEDATA` viết liền vì Spring Boot bỏ dấu gạch nối khi đổi tên thuộc tính thành tên biến môi trường.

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
