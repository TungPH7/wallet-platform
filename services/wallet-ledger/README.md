# wallet-ledger

Ví và sổ cái: giữ ví của người dùng, bút toán kép và số dư, cho mọi tenant. Viết bằng Java và Spring Boot, dữ liệu trong PostgreSQL.

Đây là môi trường thử nghiệm: không có tiền thật và không có dữ liệu cá nhân thật.

Hiện có: lược đồ của sổ cái, dữ liệu mẫu, phần ghi bút toán kép, API ví và chuyển tiền, kiểm access token, phát sự kiện chuyển tiền ra Kafka, hai điểm kiểm khoẻ.

## Cấu trúc

| Đường dẫn | Nội dung |
| --- | --- |
| `src/main/resources/db/migration/` | Migration SQL của Flyway: `V1` tạo bảng, `V2` chặn sửa và xoá bút toán, `V4` thêm chỉ mục cho sự kiện chưa gửi (`V3` là dữ liệu mẫu, viết bằng Java) |
| `src/main/java/dev/walletplatform/ledger/posting/` | Ghi giao dịch và giao dịch đảo: `LedgerPostingService`. Nơi duy nhất ghi sổ khi service chạy |
| `src/main/java/dev/walletplatform/ledger/transfer/` | Lệnh chuyển tiền và hai thao tác của API: `TransferService`, `TransferController`, `WalletController` |
| `src/main/java/dev/walletplatform/ledger/outbox/` | Sự kiện chuyển tiền: `OutboxWriter` ghi hàng cùng giao dịch với bút toán, `OutboxRelay` gửi hàng lên Kafka mỗi giây, `RegistryTransferEventSerializer` đóng khung message theo schema registry |
| `src/main/java/dev/walletplatform/ledger/web/` | Câu trả lời lỗi: `ProblemAdvice`, `LedgerErrorCode`; `ProblemReportValve` cho yêu cầu mà Tomcat tự từ chối |
| `src/main/java/dev/walletplatform/ledger/security/` | Kiểm access token: `SecurityConfiguration` (đường dẫn nào cần token), `Refusals` (câu trả lời khi từ chối). Luật của token và phần tải khoá nằm ở `libs/java/platform-support`, gói `identity`, dùng chung với cổng API. Kết quả là `CallerContext`: tenant và người gọi |
| `src/main/java/dev/walletplatform/ledger/database/` | Nguồn dữ liệu, giới hạn thời gian, phân loại lỗi của PostgreSQL |
| `src/main/java/dev/walletplatform/ledger/sampledata/` | Migration 3, viết bằng Java: mở ví từ file dữ liệu mẫu |
| `src/main/java/dev/walletplatform/ledger/tenants/` | Đọc file tenant lúc khởi động |
| `src/main/resources/application.yaml` | Mọi thiết lập và giá trị mặc định |
| `Dockerfile` | Image tối thiểu: jar do Maven dựng, trên `JAVA_BASE_IMAGE` của `deploy/versions.env`, chạy không phải root |

Lược đồ, hai lớp chặn và hai tài khoản cơ sở dữ liệu: trang [PostgreSQL](../../docs/topics/data/postgresql.md). Cách Spring Boot nối các phần lại: trang [Java và Spring Boot](../../docs/topics/backend-java/java-spring-boot.md).

Sự kiện đi thế nào, thứ tự nào được bảo đảm: trang [Event-driven design](../../docs/topics/messaging/event-driven-design.md).

Luật của ví và bút toán: trang [Ví điện tử](../../docs/topics/fintech/e-wallet.md). Khoá, mức cô lập, thứ tự ghi: trang [ACID transactions](../../docs/topics/data/acid-transactions.md).

## API

Hợp đồng: [wallet-ledger-v1.yaml](../../contracts/openapi/wallet-ledger-v1.yaml). Giải thích: trang [REST API](../../docs/topics/architecture/rest-api.md).

| Thao tác | Việc |
| --- | --- |
| `GET /v1/wallets/me` | Số ví và số dư của người gọi |
| `POST /v1/transfers` | Chuyển tiền tới một ví cùng tenant. Cần header `Idempotency-Key` |

Mọi thao tác cần header `Authorization: Bearer <access token>`, do realm của tenant ký. Tenant lấy từ issuer của token, người gọi lấy từ `sub`; không header hay tham số nào khác đặt được chúng. Thiếu token hoặc token hỏng thì nhận 401 `UNAUTHENTICATED`. Giải thích: trang [Multi-tenant](../../docs/topics/architecture/multi-tenant.md); luật đầy đủ: [0031](../../docs/architecture/09-decisions/0031-access-token-checks.md).

Mã lỗi và câu chữ lấy từ [error-codes.yaml](../../contracts/errors/error-codes.yaml). Thêm một mã: sửa file đó, `LedgerErrorCode`, và điểm 22 của [0025](../../docs/architecture/09-decisions/0025-transfer-rules-stage-1.md).

## Biến cấu hình

| Biến môi trường | Bắt buộc | Nội dung |
| --- | --- | --- |
| `LEDGER_DB_URL` | có | Địa chỉ JDBC, ví dụ `jdbc:postgresql://127.0.0.1:<POSTGRES_PORT>/ledger` |
| `LEDGER_DB_APP_PASSWORD` | có | Mật khẩu của `ledger_app`, tài khoản mà ứng dụng dùng khi chạy |
| `LEDGER_DB_MIGRATION_PASSWORD` | có | Mật khẩu của `ledger_migration`, chỉ Flyway dùng. Flyway chạy trong service, nên tiến trình của service giữ cả hai mật khẩu |
| `KAFKA_BOOTSTRAP_SERVERS` | có | Địa chỉ Kafka, ví dụ `127.0.0.1:<KAFKA_PORT>`. Kafka không cần chạy lúc service khởi động |
| `WALLETPLATFORM_TENANTS_FILE` | có | File tenant, ví dụ `deploy/tenants/tenants.local.yaml` |
| `WALLETPLATFORM_DATABASE_STATEMENTTIMEOUT` | không, mặc định `2s` | Giới hạn của một câu lệnh, kể cả chờ khoá (`walletplatform.database.statement-timeout`) |
| `WALLETPLATFORM_DATABASE_SOCKETTIMEOUT` | không, mặc định `3s` | Giới hạn chờ PostgreSQL trả lời, số giây nguyên (`walletplatform.database.socket-timeout`). Bể kết nối dùng cùng giá trị |
| `WALLETPLATFORM_IDENTITY_FETCHTIMEOUT` | không, mặc định `2s` | Giới hạn của một lời gọi tới Keycloak để tải khoá (`walletplatform.identity.fetch-timeout`) |
| `WALLETPLATFORM_IDENTITY_KEYCACHETIME` | không, mặc định `5m` | Dùng khoá đã tải bao lâu rồi tải lại (`walletplatform.identity.key-cache-time`) |
| `WALLETPLATFORM_IDENTITY_KEYREFRESHINTERVAL` | không, mặc định `10s` | Khi khoá đã tải: khoảng cách tối thiểu giữa hai lời gọi do token mang khoá lạ gây ra (`walletplatform.identity.key-refresh-interval`) |
| `WALLETPLATFORM_IDENTITY_KEYRETRYPAUSE` | không, mặc định `5s` | Sau một lần tải khoá hỏng: trả 503 ngay trong khoảng này, không gọi Keycloak (`walletplatform.identity.key-retry-pause`) |
| `WALLETPLATFORM_IDENTITY_CLOCKSKEW` | không, mặc định `5s` | Token còn được nhận bao lâu sau khi hết hạn, vì đồng hồ hai máy lệch nhau (`walletplatform.identity.clock-skew`) |
| `WALLETPLATFORM_OUTBOX_POLLINTERVAL` | không, mặc định `1s` | Khoảng nghỉ giữa hai chu kỳ gửi sự kiện (`walletplatform.outbox.poll-interval`) |
| `WALLETPLATFORM_OUTBOX_BATCHSIZE` | không, mặc định `100` | Số sự kiện nhiều nhất của một chu kỳ (`walletplatform.outbox.batch-size`) |
| `WALLETPLATFORM_OUTBOX_SENDTIMEOUT` | không, mặc định `5s` | Giới hạn của một lần gửi, tới khi Kafka xác nhận (`walletplatform.outbox.send-timeout`) |
| `WALLETPLATFORM_OUTBOX_TOPIC` | không, mặc định `wallet.transfer-completed.v1` | Topic nhận sự kiện; tạo bởi `deploy/kafka/create-topics.sh` (`walletplatform.outbox.topic`) |
| `WALLETPLATFORM_OUTBOX_SERIALIZER` | không, mặc định `plain` | Dạng giá trị của message (`walletplatform.outbox.serializer`). `plain`: message Protobuf không có khung. `registry`: thêm khung của Confluent, cần schema registry. Lát dùng `registry` |
| `SCHEMA_REGISTRY_URL` | với `registry` | Địa chỉ schema registry, ví dụ `http://schema-registry:8081` (`walletplatform.schema-registry.url`). Registry không cần chạy lúc service khởi động |
| `WALLETPLATFORM_SCHEMAREGISTRY_REQUESTTIMEOUT` | không, mặc định `2s` | Giới hạn của cả một lời gọi tới schema registry (`walletplatform.schema-registry.request-timeout`) |
| `WALLETPLATFORM_TRANSFER_MAXBODYSIZE` | không, mặc định `16KB` | Cỡ tối đa của thân yêu cầu chuyển tiền (`walletplatform.transfer.max-body-size`) |
| `WALLETPLATFORM_SAMPLEDATA_ENABLED` | không, mặc định `false` | Bật dữ liệu mẫu (`walletplatform.sample-data.enabled`) |
| `WALLETPLATFORM_SAMPLEDATA_TENANTS` | khi bật | `id` các tenant cần nạp, cách nhau bằng dấu phẩy (`walletplatform.sample-data.tenants`) |
| `WALLETPLATFORM_SAMPLE_DATA_FILE` | khi bật | File dữ liệu mẫu, ví dụ `deploy/tenants/sample-data.yaml` |

Các tên như `SAMPLEDATA`, `STATEMENTTIMEOUT` viết liền vì Spring Boot bỏ dấu gạch nối khi đổi tên thuộc tính thành tên biến môi trường.

Bốn khoảng thời gian về khoá phải theo thứ tự `FETCHTIMEOUT` < `KEYRETRYPAUSE` ≤ `KEYREFRESHINTERVAL` < `KEYCACHETIME`; sai thứ tự thì service không khởi động.

Hai giới hạn thời gian của PostgreSQL không áp cho migration. Quá hạn thì trả 503 `DEPENDENCY_TIMEOUT`; lý do ở [0030](../../docs/architecture/09-decisions/0030-database-time-limits.md).

Với `registry`, một lần gửi sự kiện hỏng lâu nhất bằng `REQUESTTIMEOUT` cộng `SENDTIMEOUT`, mặc định 7 giây. Chi tiết: trang [Apache Kafka](../../docs/topics/messaging/kafka.md#giới-hạn-thời-gian-của-một-lần-gửi).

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
  KAFKA_BOOTSTRAP_SERVERS="127.0.0.1:$KAFKA_PORT"
  WALLETPLATFORM_TENANTS_FILE=deploy/tenants/tenants.local.yaml
  WALLETPLATFORM_SAMPLE_DATA_FILE=deploy/tenants/sample-data.yaml
  WALLETPLATFORM_SAMPLEDATA_ENABLED=true
  WALLETPLATFORM_SAMPLEDATA_TENANTS=alpha
  mise exec -- java -jar services/wallet-ledger/target/wallet-ledger-0.1.0-SNAPSHOT.jar
)
```

Ứng dụng nghe ở cổng 8080; đổi bằng `SERVER_PORT`.

Chạy kiểu này thì message không có khung (`plain`), vì lát không mở cổng của schema registry ra máy. Bên nghe dùng schema registry không đọc được các message đó, nên đừng trộn hai cách chạy trên cùng dữ liệu của lát.

| Điểm kiểm khoẻ | Trả 200 khi |
| --- | --- |
| `GET /actuator/health/liveness` | Tiến trình còn chạy |
| `GET /actuator/health/readiness` | Ứng dụng nhận được yêu cầu và gọi được PostgreSQL; không thì 503 |

Hai điểm này không cần token. Mọi đường dẫn khác dưới `/actuator` trả 404. `readiness` không kiểm Keycloak: khoá đã tải thì service vẫn phục vụ được khi Keycloak ngừng. Nó cũng không kiểm Kafka và schema registry: chuyển tiền không cần hai thứ đó, sự kiện chờ trong cơ sở dữ liệu.

## Chạy test

Cần Docker đang chạy:

```bash
mise exec -- mvn -q -pl services/wallet-ledger -am verify
```

Test bật PostgreSQL thật, tạo role bằng chính `deploy/postgres/init/02-ledger.sh`, Keycloak thật với hai realm của `deploy/keycloak/realms/`, Kafka thật với topic do `deploy/kafka/create-topics.sh` tạo, và schema registry thật với lược đồ do `contracts/registry/register-schemas.sh` đăng ký. Cách tổ chức: trang [Integration test](../../docs/topics/testing/integration-testing.md).

Lệnh trên không chạy test mang nhãn `pact-provider`. Test đó so sự kiện của service với hợp đồng của các bên nghe, nên cần file hợp đồng mà Nx sinh trước (trên Windows đặt `MAVEN_HOME` như ở [Chạy Nx với task Maven](../../docs/how-to/run-checks.md#chạy-nx-với-task-maven)):

```bash
bash scripts/nx-maven.sh run dev.walletplatform:wallet-ledger:pact-verify
```

Cách hoạt động: trang [Contract test](../../docs/topics/testing/contract-testing.md).
