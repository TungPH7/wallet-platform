---
title: "Chạy lát trên máy"
---

Lát là phần của nền tảng chạy trên máy bằng container. Lát có hạ tầng (PostgreSQL, Kafka, schema registry, Keycloak, MongoDB) và các service: `api-gateway`, `wallet-ledger`, `notification`, cùng ứng dụng ví `wallet-web`.

Đây là môi trường thử nghiệm: không có tiền thật và không có dữ liệu cá nhân thật.

## Bật lát

Cần Docker đang chạy (Docker Desktop trên Windows) và Git Bash hoặc shell Linux. Ở thư mục gốc của repo:

```bash
bash scripts/slice.sh up
```

Lệnh thoát 0 khi mọi container đã sẵn sàng, topic của Kafka và lược đồ sự kiện đã có, và Keycloak đã có người dùng mẫu. Lần đầu nó tải năm image và sinh mật khẩu. Chạy lại khi lát đang chạy thì không tạo lại gì.

Lệnh trên chỉ bật hạ tầng. Muốn chạy cả các service:

```bash
bash scripts/slice.sh up --all
```

Lệnh này dựng mã của mỗi service (Maven cho service có `pom.xml`, pnpm cho service có `package.json`; không chạy test), dựng image từ Dockerfile của nó, rồi bật và chờ điểm kiểm khoẻ `readiness`. Sửa mã thì chạy lại lệnh này; container nào có image mới thì được tạo lại. Bước dựng hỏng thì chưa container nào được bật hay thay.

## Các lệnh

| Lệnh | Làm gì |
| --- | --- |
| `bash scripts/slice.sh up` | Bật hạ tầng, tạo topic của Kafka, đăng ký lược đồ sự kiện, chờ mọi container sẵn sàng, nạp người dùng mẫu vào Keycloak |
| `bash scripts/slice.sh up --all` | Dựng các service, rồi như trên với cả hạ tầng lẫn service; xoá [bản dựng cũ](#bản-dựng-cũ-của-service) của chính lát |
| `bash scripts/slice.sh status` | Mỗi container một dòng: tên, trạng thái, khoẻ hay không; container chạy một lần thì "đã xong" hoặc "hỏng (mã N)" |
| `bash scripts/slice.sh logs [<tên>]` | Log của mọi container, hoặc của một container, ví dụ `logs keycloak` |
| `bash scripts/slice.sh down` | Dừng và gỡ container, giữ dữ liệu |
| `bash scripts/slice.sh down --volumes` | Như trên, và **xoá dữ liệu của lát** |

`status`, `logs` và `down` luôn gồm cả service. `up` khi service đang chạy thì để yên service.

`down --volumes` chỉ xoá các volume khai trong file Compose của lát, tên bắt đầu bằng `wallet-platform-`. Nó không chạm tới dữ liệu của dự án khác trong cùng Docker: mọi lệnh của `slice.sh` ghim tên project Compose là `wallet-platform` và bỏ qua các biến `COMPOSE_*` của shell. Gọi `docker compose` bằng tay thì không có lớp bảo vệ này: `COMPOSE_PROJECT_NAME` thắng tên ghi trong file Compose.

### Container chạy một lần

Có container làm một việc rồi kết thúc: `create-topics` tạo topic, `register-schemas` đăng ký lược đồ sau khi topic đã có và schema registry đã khoẻ. Container loại này mang nhãn `wallet-platform.one-shot=true` trong file Compose. `up` coi nó là xong khi nó kết thúc với mã 0; mã khác 0 thì `up` hỏng, nêu tên nó và in log của nó. Các container khác xong khi kiểm khoẻ đạt. Mọi container dùng chung một giới hạn thời gian.

Container này chạy lại ở mỗi lần `up`, nên việc của nó phải chạy lại được mà không đổi gì.

## Địa chỉ

Mọi cổng chỉ mở ở `127.0.0.1`. Số cổng nằm trong `deploy/versions.env`; đổi ở đó rồi chạy lại `up`.

| Thành phần | Từ máy | Từ container trong lát | Tài khoản quản trị |
| --- | --- | --- | --- |
| PostgreSQL | `127.0.0.1:<POSTGRES_PORT>` | `postgres:5432` | `postgres`, mật khẩu `POSTGRES_SUPERUSER_PASSWORD` |
| Kafka | `127.0.0.1:<KAFKA_PORT>` | `kafka:9092` | không có xác thực |
| Schema registry | không mở cổng | `http://schema-registry:8081` | không có xác thực |
| Keycloak | `http://alpha.localhost:<KEYCLOAK_PORT>` | `http://keycloak:8080` | `admin`, mật khẩu `KEYCLOAK_ADMIN_PASSWORD` |
| MongoDB | `127.0.0.1:<MONGO_PORT>` | `mongodb:27017` | `root`, mật khẩu `MONGO_ROOT_PASSWORD` |
| `api-gateway` | `http://alpha.localhost:<API_GATEWAY_PORT>` | `http://api-gateway:8080`, kèm header `Host` của tenant | không có |
| `wallet-ledger` | không mở cổng | `wallet-ledger:8080` | không có |
| `wallet-web` | `http://alpha.localhost:<WALLET_WEB_PORT>` | không ai gọi | không có; đăng nhập bằng người dùng mẫu |

Kafka không tự tạo topic: gửi tới một topic chưa có thì nhận lỗi `UNKNOWN_TOPIC_OR_PARTITION`. Topic khai trong [create-topics.sh](../../deploy/kafka/create-topics.sh); thêm topic thì sửa ở đó rồi chạy lại `up`. Script không đổi topic đã có. Xem danh sách:

```bash
docker exec wallet-platform-kafka-1 /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
```

## Lược đồ sự kiện

Lược đồ nằm trong `contracts/events/`. [register-schemas.sh](../../contracts/registry/register-schemas.sh) đặt chế độ `BACKWARD_TRANSITIVE` cho subject của topic rồi đăng ký lược đồ. Service không tự đăng ký. Xem kết quả:

```bash
bash scripts/slice.sh logs register-schemas
docker exec wallet-platform-schema-registry-1 python3 -c "import urllib.request as r; [print(r.urlopen('http://localhost:8081' + p).read().decode()) for p in ('/subjects', '/config/wallet.transfer-completed.v1-value', '/subjects/wallet.transfer-completed.v1-value/versions')]"
```

- **Sửa lược đồ theo cách tương thích** (thêm trường với số mới): chạy lại `up`, subject có thêm một phiên bản.
- **Sửa theo cách không tương thích**: registry từ chối, `register-schemas` hỏng và `up` in lý do. `buf breaking` trong `check.sh` bắt lỗi này sớm hơn.
- **Thêm loại sự kiện**: thêm topic vào `create-topics.sh` và một dòng `register` vào cuối `register-schemas.sh`.

Lược đồ được lưu trong Kafka, topic `_schemas`, nên `down --volumes` xoá chúng và `up` đăng ký lại.

Message gửi trước khi lát có schema registry không có khung, và bên nghe dùng registry không đọc được. Lát có dữ liệu từ lúc đó thì `down --volumes` rồi `up --all`: dữ liệu của lát mất.

## Keycloak: realm và địa chỉ issuer

Lát nạp một realm, `alpha`, từ `deploy/keycloak/realms/alpha-realm.json`. File realm không chứa người dùng, mật khẩu hay bí mật; `up` nạp chúng sau khi Keycloak khoẻ (mục dưới).

- **Sửa file realm** không đổi realm đã nạp, vì Keycloak bỏ qua realm đã có. Muốn nạp lại thì `down --volumes` rồi `up`: dữ liệu của lát mất. Sửa theme thì `down` rồi `up` là đủ.
- **Issuer** luôn là `http://alpha.localhost:<KEYCLOAK_PORT>/realms/alpha`, kể cả khi một service gọi Keycloak qua `http://keycloak:8080`. Tên máy có ở `KC_HOSTNAME` của `deploy/compose/infra.yaml` và ở `deploy/tenants/tenants.local.yaml`; cổng có ở `KEYCLOAK_PORT` và ở `tenants.local.yaml`. Đổi thì sửa cả hai nơi; test của `@wallet-platform/deploy` hỏng khi chúng lệch.
- **Trang quản trị** ở `/admin/`, đăng nhập bằng tài khoản `admin` của realm `master`; trang quản trị riêng của `alpha` đã tắt. Mở bằng `127.0.0.1` thì Keycloak chuyển sang `alpha.localhost`. Trình duyệt và `curl` tự hiểu tên `*.localhost` là máy này; chương trình khác có thể không, khi đó gọi Admin API qua `http://127.0.0.1:<KEYCLOAK_PORT>`.

## Người dùng mẫu

`up` gọi `bash scripts/seed-identity.sh local`. Script đọc `deploy/tenants/sample-data.yaml` và `deploy/tenants/tenants.local.yaml`, rồi với mỗi tenant có ở cả hai file:

- tạo người dùng với đúng `id` trong file, và đặt mật khẩu `SAMPLE_PASSWORD_<TENANT>_<USERNAME>`, ví dụ `SAMPLE_PASSWORD_ALPHA_AN`;
- đặt bí mật của client `wallet-web` từ `WALLET_WEB_CLIENT_SECRET`, và địa chỉ quay lại của nó: sau đăng nhập là đúng `http://alpha.localhost:<WALLET_WEB_PORT>/auth/callback`, sau đăng xuất thì không có địa chỉ nào.

Mọi giá trị nằm trong `deploy/compose/.env.local`; script chỉ in tên. Chạy lại thì người dùng và mật khẩu đã có được giữ nguyên, nên sửa tên hay email trong `sample-data.yaml` cần `down --volumes` rồi `up`. Bí mật và địa chỉ quay lại của `wallet-web` thì luôn được đặt lại cho khớp.

Các biến `SEED_*` để đổi đầu vào ghi ở đầu `scripts/seed-identity.sh`, và chỉ có tác dụng khi gọi thẳng script đó. `slice.sh` bỏ mọi biến `SEED_*` của shell rồi tự đặt đủ, như với `COMPOSE_*`: một `SEED_KEYCLOAK_URL` còn sót lại sẽ nhận mật khẩu quản trị của lát.

Trước lời gọi đầu tiên, script kiểm mọi đầu vào theo khuôn dạng ghi trong `deploy/tenants/tenants.schema.json` và `deploy/tenants/sample-data.schema.json`. Nó gọi Keycloak không qua proxy, kể cả khi shell có `http_proxy`.

## Đăng nhập vào ứng dụng ví

Sau `up --all`, mở `http://alpha.localhost:<WALLET_WEB_PORT>` và đăng nhập bằng một người dùng mẫu, ví dụ `an`, với mật khẩu ở dòng `SAMPLE_PASSWORD_ALPHA_AN` của `deploy/compose/.env.local`. Mở bằng `127.0.0.1` hay `localhost` thì nhận trang 404, vì ứng dụng chọn tenant theo tên máy.

Để thử trọn luồng, chuyển tiền tới số ví của người dùng mẫu kia (số ví ở `deploy/tenants/sample-data.yaml`), rồi đăng nhập người đó trong một cửa sổ ẩn danh và mở trang thông báo.

Phiên đăng nhập nằm trong bộ nhớ của container: container được tạo lại thì phải đăng nhập lại. Trình duyệt dùng cookie `Secure` trên `http`; Chromium chấp nhận điều đó ở tên `*.localhost`, còn Firefox và Safari chưa thử ([0034](../architecture/09-decisions/0034-wallet-web-auth-and-i18n-libraries.md)).

### Khi trang đầu tiên báo quá giờ

Ngay sau `up --all`, trang số dư có thể hiện "Dịch vụ không phản hồi kịp", và log của `wallet-web` có dòng `gateway: UPSTREAM_TIMEOUT: GET /v1/wallets/me after ... ms`. Hai điều xảy ra cùng lúc:

- `up` kết thúc khi mọi điểm kiểm khoẻ đạt, nhưng `api-gateway` và `wallet-ledger` chỉ tải khoá của Keycloak và chuẩn bị kết nối HTTP ở yêu cầu đầu tiên. Máy rảnh thì yêu cầu đầu tiên vẫn xong trong khoảng một giây.
- Docker Desktop có thể đang phân tích các image vừa dựng, nếu mục "Enable background SBOM indexing" trong Settings, thẻ General, đang bật ([tài liệu của Docker](https://docs.docker.com/desktop/settings-and-maintenance/settings/), tra ngày 2026-12-29). Trong hai lần đo, việc này kéo dài khoảng ba phút sau khi `up` trả về. Mọi lần gọi quá 5 giây đều rơi vào lúc vừa dựng image mới xong. Việc phân tích là nguyên nhân có khả năng nhất làm máy bận, chưa được chứng minh riêng.

Cách nhận ra trên Windows: còn tiến trình `docker-scout.exe` nghĩa là việc phân tích chưa xong.

```powershell
Get-Process docker-scout -ErrorAction SilentlyContinue
```

Image được phân tích lần lượt, nên chờ tới khi lệnh này không in gì ở vài lần chạy liền, rồi tải lại trang. Mục cài đặt nói trên là của cả máy, nên tắt hay không do chủ máy quyết. Số đo và phần chưa chứng minh được: [bản ghi đơn vị 17b](../../changes/stage-1/units/17b-first-call-timeout.md).

## Chạy kịch bản đầu cuối

Kịch bản đầu cuối mở trình duyệt thật và dùng lát như một người dùng. Cài trình duyệt một lần theo [Cài máy](setup-machine.md#5-cài-trình-duyệt-cho-kịch-bản-đầu-cuối), rồi:

```bash
bash scripts/slice.sh up --all
E2E_OBSERVABILITY=off mise exec -- pnpm nx e2e e2e --output-style=static
```

`E2E_OBSERVABILITY=off` vì lát chưa có bộ quan sát: kịch bản cần nó được bỏ qua kèm lý do, không bị tính là hỏng. Hiện chưa có kịch bản nào như vậy.

Kịch bản hỏng thì mở báo cáo; lý do bỏ qua cũng nằm trong đó, ở mục "Skipped":

```bash
mise exec -- pnpm --filter e2e exec playwright show-report .playwright/report
```

Các biến `E2E_*`, cách viết thêm kịch bản và cách giữ mật khẩu ngoài báo cáo: [apps/e2e](../../apps/e2e/README.md).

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

## Cơ sở dữ liệu của thông báo

Ở lần bật đầu tiên, `deploy/mongodb/init/01-notification.js` tạo tài khoản `notification_app` (mật khẩu `NOTIFICATION_DB_APP_PASSWORD`), chỉ đọc và ghi được database `notification`. Service `notification` chỉ dùng tài khoản này. Người dùng đọc thông báo của mình qua cổng API, `GET /v1/notifications`, với access token.

Xem các thông báo đã lưu, với tài khoản quản trị (mật khẩu lấy từ biến có sẵn trong container):

```bash
docker exec wallet-platform-mongodb-1 bash -c 'mongosh --quiet -u root -p "$MONGO_INITDB_ROOT_PASSWORD" --eval "db.getSiblingDB(\"notification\").notifications.find()"'
```

Xem nhóm bên nghe đã nhận partition nào và còn bao nhiêu message chưa đọc:

```bash
docker exec wallet-platform-kafka-1 bash -c "/opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --group notification"
```

## Mật khẩu

`up` sinh ngẫu nhiên mật khẩu còn thiếu vào `deploy/compose/.env.local` và giữ nguyên mật khẩu đã có. Git bỏ qua file này; không commit và không dán nội dung của nó vào đâu.

Mật khẩu được ghi vào dữ liệu ở lần bật đầu tiên. Vì vậy file này và dữ liệu đi cùng nhau: đổi hay xoá một mật khẩu trong file thì mật khẩu trong dữ liệu không đổi theo.

Script trong `deploy/postgres/init/` và `deploy/mongodb/init/` cũng chỉ chạy khi dữ liệu còn trống. Khi một thư mục đó có script mới, chạy `down --volumes` rồi `up`. Lát được tạo trước khi có `02-ledger.sh` thì chưa có database `ledger`.

## Khi `up` báo lỗi

| Thông báo | Nghĩa | Cách xử lý |
| --- | --- | --- |
| `Docker is not reachable` | Không gọi được Docker | Bật Docker rồi chạy lại |
| `port <số> (<tên biến> ...) is already in use` | Một chương trình khác giữ cổng; chưa container nào được bật | Dừng chương trình đó, hoặc đổi cổng trong `deploy/versions.env` |
| `the slice has data but deploy/compose/.env.local ... is missing` | Có dữ liệu cũ mà mất file mật khẩu; script không sinh file mới vì mật khẩu mới không mở được dữ liệu cũ | Đưa file cũ về. Không còn file cũ thì `down --volumes` rồi `up`: dữ liệu của lát mất |
| `<tên> failed` | Container đó dừng hoặc báo không khoẻ; danh sách trạng thái in ngay phía trên. Container chạy một lần thì log của nó cũng được in | `bash scripts/slice.sh logs <tên>` |
| `not ready within the time limit: <tên> ...` | Hết thời gian chờ. Xem [Thời gian chờ](#thời-gian-chờ) | `bash scripts/slice.sh logs <tên>`. Máy chậm thì tăng thời gian chờ: `SLICE_WAIT_SECONDS=600 bash scripts/slice.sh up` (mặc định 300 giây) |
| `not every container could be started` | Compose không bật được một container, hoặc PostgreSQL, Kafka hay schema registry không khoẻ nên container chờ nó không được bật | Đọc lỗi của Compose ngay phía trên, rồi `bash scripts/slice.sh logs <tên>` |
| `... has CRLF line endings` | `.env.local` đã bị lưu lại với kiểu xuống dòng của Windows; mật khẩu sẽ dính thêm một ký tự | Đổi file về LF rồi chạy lại |
| `seed-identity: ... has no value for: <tên>` | File bí mật thiếu biến đó; chưa có gì được đổi trong Keycloak | Chạy `bash scripts/slice.sh up`, lệnh này sinh biến còn thiếu |
| `seed-identity: <file>: not allowed by <lược đồ>: <trường>` | Một giá trị sai khuôn dạng, ví dụ `id` không phải UUID; chưa có gì được đổi trong Keycloak | Sửa trường được nêu; số trong đường dẫn đếm từ 0 |
| `could not log in as admin with KEYCLOAK_ADMIN_PASSWORD ...` | Mật khẩu quản trị trong file khác mật khẩu trong dữ liệu | Đưa file cũ về, hoặc `down --volumes` rồi `up` |
| `user <tên> exists with the id ...` | Keycloak đã có người dùng cùng tên nhưng khác `id` trong dữ liệu mẫu | Sửa lại `id` trong file, hoặc `down --volumes` rồi `up` |
| `... has <tên> more than once` | Một mật khẩu có hai dòng trong `.env.local` | Giữ dòng đang dùng, xoá dòng kia |

Khi `register-schemas failed`, log của nó nêu lý do:

| Log | Nghĩa | Cách xử lý |
| --- | --- | --- |
| `status 409` và `incompatible` | Lược đồ mới phá tương thích với một phiên bản đã đăng ký | Sửa lược đồ. Trên máy thử thì có thể `down --volumes`: dữ liệu của lát mất |
| `status 422` | Registry không đọc được file `.proto` | Sửa file; `bash scripts/check-contracts.sh lint` chỉ ra chỗ sai |

Thêm cho `up --all`:

| Thông báo | Nghĩa | Cách xử lý |
| --- | --- | --- |
| `the build of the services failed; nothing was started` | Maven hoặc pnpm báo lỗi; lỗi in ngay phía trên | Sửa mã rồi chạy lại |
| `do not know how to build "<tên>"` | `services.yaml` có mục mà cả `services/<tên>/` lẫn `apps/<tên>/` không có file build | Đặt tên mục trùng tên thư mục trong `services/` hoặc `apps/` |
| `wallet-ledger failed`, log có `Sample data is on, but the database has no wallet` | Bảng của sổ cái được tạo khi chưa bật dữ liệu mẫu, hoặc `sample-data.yaml` đã đổi | `down --volumes` rồi `up --all`: dữ liệu của lát mất |
| Log có `password authentication failed for user "ledger_migration"` | Lát được tạo trước khi có `02-ledger.sh`, nên chưa có hai role và database của sổ cái | Như trên |
| `notification failed` hoặc không sẵn sàng, log của MongoDB có `UserNotFound` | Dữ liệu MongoDB được tạo trước khi có `01-notification.js`, nên chưa có `notification_app` | Như trên |
| Dựng image `notification` hỏng ở `node-pre-gyp install` | Không tải được file nhị phân của client Kafka từ GitHub | Kiểm mạng rồi chạy lại. Vừa đổi phiên bản Node thì xem [0033](../architecture/09-decisions/0033-node-kafka-client.md) |

Container của lần `up` hỏng vẫn còn đó để đọc log; `down` gỡ chúng.

### Thời gian chờ

`SLICE_WAIT_SECONDS` tính từ lúc mọi container đã được bật. Nó không gồm các khoảng trước đó:

- dựng jar và image của `up --all`, không có giới hạn;
- tải image, không có giới hạn;
- giữ container lại tới khi thứ nó cần đã khoẻ: Keycloak và `wallet-ledger` chờ PostgreSQL; `create-topics` và schema registry chờ Kafka; `register-schemas` chờ schema registry và `create-topics`. Kiểm khoẻ trong `deploy/compose/infra.yaml` giới hạn khoảng này: `start_period`, rồi một số lần thử, mỗi lần nhiều nhất `interval` cộng `timeout`.

| Container | `start_period` | Số lần thử | Mỗi lần | Lâu nhất |
| --- | --- | --- | --- | --- |
| PostgreSQL | 60 giây | 12 | 10 giây | khoảng 3 phút |
| Kafka | 60 giây | 8 | 25 giây | khoảng 4 phút rưỡi |
| Schema registry, sau Kafka | 120 giây | 12 | 15 giây | khoảng 5 phút |

Khi đã có image, `up` vì vậy kết thúc sau nhiều nhất khoảng 10 phút cộng `SLICE_WAIT_SECONDS`. Khi không có gì hỏng, nó xong trong một hai phút.

## Bản dựng cũ của service

Mỗi lần mã đổi, `up --all` dựng image mới và image trước đó mất tên. Khi container đã chạy bằng image mới, lệnh này xoá hai thứ, rồi in số lượng ở dòng `slice.sh: removed ...`:

- image không còn tên và mang nhãn `com.docker.compose.project=wallet-platform`;
- bản ghi bộ đệm build dựng trên bước `WORKDIR /opt/wallet-platform/<tên>` của Dockerfile mà không image nào còn dùng. Xoá riêng image thì không được thêm chỗ trống nào, vì các lớp của nó ở lại làm bộ đệm build.

Mỗi thứ được xoá theo đúng mã của nó. Lệnh không chạm tới: image còn tên, image mà một container (kể cả đã dừng) còn dùng, image nền, bản sao thư mục build, volume, và mọi thứ của dự án khác, với một điều kiện: không dự án nào khác dựng image dưới `/opt/wallet-platform/`. Bộ đệm build được nhận ra chỉ nhờ đường dẫn đó. Dự án khác dùng nó, hoặc một bản sao của repo này chạy dưới tên project Compose khác, thì mất phần bộ đệm mà không image nào dùng; phần này dựng lại được, còn image và volume của họ không bị ảnh hưởng. Xoá không được thì `up` báo rồi chạy tiếp, và lần `up --all` sau thử lại. Dòng `found no build step of wallet-platform ...` nghĩa là script không đọc được danh sách bộ đệm, thường vì buildx đổi cách in: bộ đệm cũ ở lại và tăng dần tới khi script được sửa. Build hỏng, hoặc Compose không bật được container, thì chưa xoá gì. `up`, `status`, `logs` và `down` không xoá image hay bộ đệm nào.

Xem image cũ của lát còn lại, và xoá tay từng cái bằng `docker rmi <mã>`:

```bash
docker image ls --filter dangling=true --filter label=com.docker.compose.project=wallet-platform
```

Không dùng `docker image prune`, `docker builder prune` hay `docker system prune` cho việc này: chúng xoá cả thứ của dự án khác. Dockerfile của service mới phải bắt đầu bằng bước `WORKDIR` nói trên và chỉ có một `FROM`; `scripts/test/slice.test.sh` kiểm điều này.

Trên Docker Desktop, file dữ liệu của Docker không tự nhỏ lại khi có chỗ trống bên trong; bản dựng sau dùng lại chỗ đó. Thu nhỏ file, dọn bộ đệm chung và đổi giới hạn bộ đệm là việc của chủ máy, vì chúng chạm tới mọi dự án. Lý do của cách làm: [0038](../architecture/09-decisions/0038-remove-superseded-builds.md).

## Lần chạy thành công gần nhất

| Ngày | Môi trường | Kết quả |
| --- | --- | --- |
| 2026-12-26 | Windows 10 với Git Bash | `up` thoát 0 hai lần liền, lần hai không đổi gì trong Keycloak; `status` in bốn dòng `healthy` |
| 2026-12-26 | Windows 10 với Git Bash | `up --all` thoát 0 trên lát mới; `status` in năm dòng `healthy`; hai ví của `alpha` có số dư mẫu |
| 2026-12-28 | Windows 10 với Git Bash | `up --all` thoát 0 trên lát mới, rồi `up` thoát 0; `status` in năm dòng `healthy` và `create-topics` là "đã xong" |
| 2026-12-28 | Windows 10 với Git Bash | `down --volumes` rồi `up --all` thoát 0 với schema registry, rồi `up` thoát 0; `status` in sáu dòng `healthy`, `create-topics` và `register-schemas` là "đã xong" |
| 2026-12-29 | Windows 10 với Git Bash | `up --all` thoát 0 trên lát mới, có `wallet-web`; đăng nhập và đăng xuất được bằng Chromium với người dùng mẫu |
| 2026-12-29 | Windows 10 với Git Bash | `up --all` thoát 0 trên lát mới; kịch bản đầu cuối đăng nhập đạt ngay ở lần đăng nhập đầu tiên |
| 2026-12-29 | Windows 10 với Git Bash | `up --all` thoát 0 năm lần trên lát mới; ở hai lần, trang số dư mở ngay sau đó báo quá giờ |
| 2026-12-29 | Windows 10 với Git Bash | `up --all` thoát 0 trên lát đang chạy, sau khi đổi mã một service; container được thay, bốn image cũ được xoá |
