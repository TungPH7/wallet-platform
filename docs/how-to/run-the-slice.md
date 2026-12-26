---
title: "Chạy lát trên máy"
---

Lát là phần của nền tảng chạy trên máy bằng container. Lát có hạ tầng (PostgreSQL, Kafka, Keycloak, MongoDB) và các service; hiện có một service, `wallet-ledger`. Các service khác vào lát ở những task sau của chặng 1.

Đây là môi trường thử nghiệm: không có tiền thật và không có dữ liệu cá nhân thật.

## Bật lát

Cần Docker đang chạy (Docker Desktop trên Windows) và Git Bash hoặc shell Linux. Ở thư mục gốc của repo:

```bash
bash scripts/slice.sh up
```

Lệnh thoát 0 khi mọi container báo khoẻ và Keycloak đã có người dùng mẫu. Lần đầu nó tải bốn image và sinh mật khẩu. Chạy lại khi lát đang chạy thì không tạo lại gì.

Lệnh trên chỉ bật hạ tầng. Muốn chạy cả các service:

```bash
bash scripts/slice.sh up --all
```

Lệnh này dựng jar của mỗi service bằng Maven (không chạy test), dựng image từ Dockerfile của nó, rồi bật và chờ điểm kiểm khoẻ `readiness`. Sửa mã thì chạy lại lệnh này; container nào có image mới thì được tạo lại. Bước dựng hỏng thì chưa container nào được bật hay thay.

## Các lệnh

| Lệnh | Làm gì |
| --- | --- |
| `bash scripts/slice.sh up` | Bật hạ tầng, chờ mọi container khoẻ, nạp người dùng mẫu vào Keycloak |
| `bash scripts/slice.sh up --all` | Dựng các service, rồi như trên với cả hạ tầng lẫn service |
| `bash scripts/slice.sh status` | Mỗi container một dòng: tên, trạng thái, khoẻ hay không |
| `bash scripts/slice.sh logs [<tên>]` | Log của mọi container, hoặc của một container, ví dụ `logs keycloak` |
| `bash scripts/slice.sh down` | Dừng và gỡ container, giữ dữ liệu |
| `bash scripts/slice.sh down --volumes` | Như trên, và **xoá dữ liệu của lát** |

`status`, `logs` và `down` luôn gồm cả service. `up` khi service đang chạy thì để yên service.

`down --volumes` chỉ xoá các volume khai trong file Compose của lát, tên bắt đầu bằng `wallet-platform-`. Nó không chạm tới dữ liệu của dự án khác trong cùng Docker: mọi lệnh của `slice.sh` ghim tên project Compose là `wallet-platform` và bỏ qua các biến `COMPOSE_*` của shell. Gọi `docker compose` bằng tay thì không có lớp bảo vệ này: `COMPOSE_PROJECT_NAME` thắng tên ghi trong file Compose.

## Địa chỉ

Mọi cổng chỉ mở ở `127.0.0.1`. Số cổng nằm trong `deploy/versions.env`; đổi ở đó rồi chạy lại `up`.

| Thành phần | Từ máy | Từ container trong lát | Tài khoản quản trị |
| --- | --- | --- | --- |
| PostgreSQL | `127.0.0.1:<POSTGRES_PORT>` | `postgres:5432` | `postgres`, mật khẩu `POSTGRES_SUPERUSER_PASSWORD` |
| Kafka | `127.0.0.1:<KAFKA_PORT>` | `kafka:9092` | không có xác thực |
| Keycloak | `http://alpha.localhost:<KEYCLOAK_PORT>` | `http://keycloak:8080` | `admin`, mật khẩu `KEYCLOAK_ADMIN_PASSWORD` |
| MongoDB | `127.0.0.1:<MONGO_PORT>` | `mongodb:27017` | `root`, mật khẩu `MONGO_ROOT_PASSWORD` |
| `wallet-ledger` | không mở cổng | `wallet-ledger:8080` | không có |

Kafka không tự tạo topic: gửi tới một topic chưa có thì nhận lỗi `UNKNOWN_TOPIC_OR_PARTITION`.

## Keycloak: realm và địa chỉ issuer

Lát nạp một realm, `alpha`, từ `deploy/keycloak/realms/alpha-realm.json`. File realm không chứa người dùng, mật khẩu hay bí mật; `up` nạp chúng sau khi Keycloak khoẻ (mục dưới).

- **Sửa file realm** không đổi realm đã nạp, vì Keycloak bỏ qua realm đã có. Muốn nạp lại thì `down --volumes` rồi `up`: dữ liệu của lát mất. Sửa theme thì `down` rồi `up` là đủ.
- **Issuer** luôn là `http://alpha.localhost:<KEYCLOAK_PORT>/realms/alpha`, kể cả khi một service gọi Keycloak qua `http://keycloak:8080`. Tên máy có ở `KC_HOSTNAME` của `deploy/compose/infra.yaml` và ở `deploy/tenants/tenants.local.yaml`; cổng có ở `KEYCLOAK_PORT` và ở `tenants.local.yaml`. Đổi thì sửa cả hai nơi; test của `@wallet-platform/deploy` hỏng khi chúng lệch.
- **Trang quản trị** ở `/admin/`, đăng nhập bằng tài khoản `admin` của realm `master`; trang quản trị riêng của `alpha` đã tắt. Mở bằng `127.0.0.1` thì Keycloak chuyển sang `alpha.localhost`. Trình duyệt và `curl` tự hiểu tên `*.localhost` là máy này; chương trình khác có thể không, khi đó gọi Admin API qua `http://127.0.0.1:<KEYCLOAK_PORT>`.

## Người dùng mẫu

`up` gọi `bash scripts/seed-identity.sh local`. Script đọc `deploy/tenants/sample-data.yaml` và `deploy/tenants/tenants.local.yaml`, rồi với mỗi tenant có ở cả hai file:

- tạo người dùng với đúng `id` trong file, và đặt mật khẩu `SAMPLE_PASSWORD_<TENANT>_<USERNAME>`, ví dụ `SAMPLE_PASSWORD_ALPHA_AN`;
- đặt bí mật của client `wallet-web` từ `WALLET_WEB_CLIENT_SECRET`, và địa chỉ quay lại của nó: sau đăng nhập là mọi trang dưới `http://alpha.localhost:<WALLET_WEB_PORT>/`, sau đăng xuất chỉ là trang chủ.

Mọi giá trị nằm trong `deploy/compose/.env.local`; script chỉ in tên. Chạy lại thì người dùng và mật khẩu đã có được giữ nguyên, nên sửa tên hay email trong `sample-data.yaml` cần `down --volumes` rồi `up`. Bí mật và địa chỉ quay lại của `wallet-web` thì luôn được đặt lại cho khớp.

Các biến `SEED_*` để đổi đầu vào ghi ở đầu `scripts/seed-identity.sh`, và chỉ có tác dụng khi gọi thẳng script đó. `slice.sh` bỏ mọi biến `SEED_*` của shell rồi tự đặt đủ, như với `COMPOSE_*`: một `SEED_KEYCLOAK_URL` còn sót lại sẽ nhận mật khẩu quản trị của lát.

Trước lời gọi đầu tiên, script kiểm mọi đầu vào theo khuôn dạng ghi trong `deploy/tenants/tenants.schema.json` và `deploy/tenants/sample-data.schema.json`. Nó gọi Keycloak không qua proxy, kể cả khi shell có `http_proxy`.

## Cơ sở dữ liệu của sổ cái

Ở lần bật đầu tiên, `deploy/postgres/init/02-ledger.sh` tạo database `ledger` và hai role: `ledger_migration` (chủ của database, chỉ Flyway trong service dùng, mật khẩu `LEDGER_DB_MIGRATION_PASSWORD`) và `ledger_app` (tài khoản chạy của service, mật khẩu `LEDGER_DB_APP_PASSWORD`). Bảng do service `wallet-ledger` tạo khi nó khởi động; `up --all` chạy nó trong lát, chạy riêng ngoài lát thì xem [README của nó](../../services/wallet-ledger/README.md).

Container `wallet-ledger` giữ cả hai mật khẩu, vì Flyway chạy trong service. Ai chiếm được container thì có quyền của chủ database; giới hạn này nói ở trang [PostgreSQL](../topics/data/postgresql.md).

Service nạp ví mẫu từ `deploy/tenants/sample-data.yaml` khi bật `walletplatform.sample-data.enabled`; trong lát cờ này luôn bật, cho tenant `alpha`. Việc nạp chỉ xảy ra một lần, lúc bảng được tạo:

- **Bật cờ trên cơ sở dữ liệu đã có bảng**, hoặc thêm một tenant vào danh sách nạp: service dừng với thông báo `Sample data is on, but the database has no wallet ...`.
- **Sửa `sample-data.yaml`**: thêm người dùng hay đổi số ví thì service dừng như trên; đổi số dư mở đầu hay bỏ một người dùng khỏi file thì không có tác dụng và **không có thông báo nào** (ví của người bị bỏ vẫn còn, vì service chỉ tìm ví của những người có trong file).
- **Tắt cờ**: ví đã nạp ở lại.

Vì vậy `up --all` chạy được trên lát mới, và trên lát đã bật bằng `up` nhưng chưa có service nào tạo bảng. Nó hỏng trên lát có bảng được tạo khi cờ tắt.

Muốn nạp lại thì `bash scripts/slice.sh down --volumes` rồi `up --all`: dữ liệu của lát mất.

Xem số dư các ví:

```bash
docker exec -u postgres wallet-platform-postgres-1 psql -d ledger -c "SELECT a.tenant_id, a.type, a.wallet_number, b.balance FROM account a JOIN account_balance b ON b.account_id = a.id ORDER BY a.type, a.wallet_number"
```

Xem role và database (`docker` gọi thẳng, chỉ đọc):

```bash
docker exec -u postgres wallet-platform-postgres-1 psql -c '\du' -c '\l'
```

## Mật khẩu

`up` sinh ngẫu nhiên mật khẩu còn thiếu vào `deploy/compose/.env.local` và giữ nguyên mật khẩu đã có. Git bỏ qua file này; không commit và không dán nội dung của nó vào đâu.

Mật khẩu được ghi vào dữ liệu ở lần bật đầu tiên. Vì vậy file này và dữ liệu đi cùng nhau: đổi hay xoá một mật khẩu trong file thì mật khẩu trong dữ liệu không đổi theo.

Script trong `deploy/postgres/init/` cũng chỉ chạy khi dữ liệu còn trống. Khi thư mục đó có script mới, chạy `down --volumes` rồi `up`. Lát được tạo trước khi có `02-ledger.sh` thì chưa có database `ledger`.

## Khi `up` báo lỗi

| Thông báo | Nghĩa | Cách xử lý |
| --- | --- | --- |
| `Docker is not reachable` | Không gọi được Docker | Bật Docker rồi chạy lại |
| `port <số> (<tên biến> ...) is already in use` | Một chương trình khác giữ cổng; chưa container nào được bật | Dừng chương trình đó, hoặc đổi cổng trong `deploy/versions.env` |
| `the slice has data but deploy/compose/.env.local ... is missing` | Có dữ liệu cũ mà mất file mật khẩu; script không sinh file mới vì mật khẩu mới không mở được dữ liệu cũ | Đưa file cũ về. Không còn file cũ thì `down --volumes` rồi `up`: dữ liệu của lát mất |
| `not every container became healthy` | Hết thời gian chờ, hoặc một container hỏng; danh sách trạng thái in ngay phía trên. Xem [Thời gian chờ](#thời-gian-chờ) | `bash scripts/slice.sh logs <tên>`. Máy chậm thì tăng thời gian chờ: `SLICE_WAIT_SECONDS=600 bash scripts/slice.sh up` (mặc định 300 giây) |
| `... has CRLF line endings` | `.env.local` đã bị lưu lại với kiểu xuống dòng của Windows; mật khẩu sẽ dính thêm một ký tự | Đổi file về LF rồi chạy lại |
| `seed-identity: ... has no value for: <tên>` | File bí mật thiếu biến đó; chưa có gì được đổi trong Keycloak | Chạy `bash scripts/slice.sh up`, lệnh này sinh biến còn thiếu |
| `seed-identity: <file>: not allowed by <lược đồ>: <trường>` | Một giá trị sai khuôn dạng, ví dụ `id` không phải UUID; chưa có gì được đổi trong Keycloak | Sửa trường được nêu; số trong đường dẫn đếm từ 0 |
| `could not log in as admin with KEYCLOAK_ADMIN_PASSWORD ...` | Mật khẩu quản trị trong file khác mật khẩu trong dữ liệu | Đưa file cũ về, hoặc `down --volumes` rồi `up` |
| `user <tên> exists with the id ...` | Keycloak đã có người dùng cùng tên nhưng khác `id` trong dữ liệu mẫu | Sửa lại `id` trong file, hoặc `down --volumes` rồi `up` |
| `... has <tên> more than once` | Một mật khẩu có hai dòng trong `.env.local` | Giữ dòng đang dùng, xoá dòng kia |

Thêm cho `up --all`:

| Thông báo | Nghĩa | Cách xử lý |
| --- | --- | --- |
| `the build of the services failed; nothing was started` | Maven báo lỗi; lỗi in ngay phía trên | Sửa mã rồi chạy lại |
| `do not know how to build "<tên>"` | `services.yaml` có mục mà `services/<tên>/` không có file build | Đặt tên mục trùng tên thư mục trong `services/` |
| `wallet-ledger-1 exited (1)`, log có `Sample data is on, but the database has no wallet` | Bảng của sổ cái được tạo khi chưa bật dữ liệu mẫu, hoặc `sample-data.yaml` đã đổi | `down --volumes` rồi `up --all`: dữ liệu của lát mất |
| Log có `password authentication failed for user "ledger_migration"` | Lát được tạo trước khi có `02-ledger.sh`, nên chưa có hai role và database của sổ cái | Như trên |

Container của lần `up` hỏng vẫn còn đó để đọc log; `down` gỡ chúng.

### Thời gian chờ

`SLICE_WAIT_SECONDS` tính từ lúc mọi container đã được bật. Nó không gồm các khoảng trước đó:

- dựng jar và image của `up --all`, không có giới hạn;
- tải image, không có giới hạn;
- giữ Keycloak và `wallet-ledger` lại tới khi PostgreSQL khoẻ. Kiểm khoẻ của PostgreSQL trong `deploy/compose/infra.yaml` giới hạn khoảng này ở khoảng 3 phút: 60 giây `start_period`, rồi 12 lần thử, mỗi lần nhiều nhất 10 giây (`interval` cộng `timeout`).

Khi đã có image, `up` vì vậy kết thúc sau nhiều nhất khoảng 3 phút cộng `SLICE_WAIT_SECONDS`.

## Image cũ của service

Mỗi lần mã đổi, `up --all` dựng một image mới và image trước đó còn lại, không tên. Liệt kê riêng image của lát này:

```bash
docker image ls --filter dangling=true --filter label=com.docker.compose.project=wallet-platform
```

Xoá bằng `docker image rm <mã>` theo đúng danh sách đó. Không dùng `docker image prune`: nó xoá cả image của dự án khác.

## Lần chạy thành công gần nhất

| Ngày | Môi trường | Kết quả |
| --- | --- | --- |
| 2026-12-26 | Windows 10 với Git Bash | `up` thoát 0 hai lần liền, lần hai không đổi gì trong Keycloak; `status` in bốn dòng `healthy` |
| 2026-12-26 | Windows 10 với Git Bash | `up --all` thoát 0 trên lát mới; `status` in năm dòng `healthy`; hai ví của `alpha` có số dư mẫu |
