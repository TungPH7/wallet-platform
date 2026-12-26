---
title: "Đơn vị 04: lát hạ tầng trên máy bằng một lệnh"
---

## Unit

- Số và tên: 04, lát hạ tầng trên máy bằng một lệnh.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 4.
- Nhánh: `stage-1/04-local-slice`, tạo từ `main` ở commit `3a3203e` (merge của pull request #20).
- Commit:
  - `feat: add local infrastructure slice started by one command`: lát, bước shellcheck, tài liệu và bản ghi này.
  - `docs: record pull request and contract checks for stage 1 task 4`: liên kết pull request và bằng chứng từ CI.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/21>. Kết quả CI của commit cuối xem ở pull request #21.

## What changed and why

`bash scripts/slice.sh up` bật PostgreSQL, Kafka, Keycloak và MongoDB, sinh mật khẩu, và chỉ thoát 0 khi cả bốn báo khoẻ. Mỗi service của các task sau thêm container của mình vào lát này. `check.sh` có thêm bước cuối "shell: shellcheck" cho mọi file `.sh` mà git theo dõi.

Cách dùng: [Chạy lát trên máy](../../../docs/how-to/run-the-slice.md).

### Chủ dự án nên xem trước

1. **Phiên bản image.** PostgreSQL dùng 18, không phải 19 mới nhất: trang cơ sở dữ liệu của Keycloak chỉ liệt kê tới 18.x. Kafka dùng 4.3.2, đã có hai bản vá, thay vì 4.4.0 là bản đầu của nhánh 4.4. Keycloak 26.8.4 và MongoDB 9.0.9 là bản mới nhất.
2. **Keycloak chạy lệnh `start`** (chế độ production), không phải `start-dev`, để lát gần với cụm. Ba thiết lập nới ra vì lát không có TLS và chỉ có một node: `KC_HTTP_ENABLED=true`, `KC_HOSTNAME_STRICT=false`, `KC_CACHE=local`. Keycloak in cảnh báo "insecure context" vì không có HTTPS. Tên máy của issuer là việc của Task 5a.
3. **Kafka không có xác thực** và chỉ mở ở loopback. Kafka không tự tạo topic, để một tên topic viết sai gây lỗi ngay.

### Lựa chọn khi làm

- **Cổng trên máy** khác cổng mặc định của từng sản phẩm (15432, 19092, 18080, 17017), để lát chạy được cạnh một bản cài khác.
- **`up` tự kiểm cổng trước khi bật.** Đã thử trên Windows với một container riêng: chương trình khác nghe ở `127.0.0.1` thì Docker báo lỗi sau khi đã tạo container; chương trình đó nghe ở `0.0.0.0` thì Docker vẫn bật container và không báo gì.
- **Không để lại volume vô danh.** Image của Kafka và MongoDB khai thêm vài thư mục là volume; file Compose gắn chúng vào `tmpfs`. Nếu không, mỗi lần `down` rồi `up` để lại vài volume không tên.
- **Kiểm khoẻ không báo sớm.** Lúc khởi tạo lần đầu, máy chủ tạm của PostgreSQL chỉ nghe ở Unix socket và của MongoDB chỉ nghe ở `127.0.0.1`. Kiểm khoẻ vì thế đi qua TCP với PostgreSQL và qua tên máy của container với MongoDB.
- **Giới hạn bộ nhớ từng container** đặt trong file Compose. Không có giới hạn thì JVM của Keycloak và bộ đệm của MongoDB tính theo toàn bộ bộ nhớ nhìn thấy.
- **Script khởi tạo của PostgreSQL** chạy đúng ở cả hai cách image gọi nó: như chương trình khi có quyền thực thi, hoặc nạp vào shell của entrypoint khi không có. Nó không đổi tuỳ chọn nào của shell.
- **shellcheck in theo `--format=gcc`.** Trên Windows định dạng mặc định dừng với `commitBuffer: invalid argument` khi in dòng mã có chữ tiếng Việt. Mã thoát và danh sách luật không đổi.

### Script đang có được sửa theo shellcheck

| File | Mã | Sửa |
| --- | --- | --- |
| `scripts/c4.sh` | SC2012 | `ls` thay bằng `find`, cùng thứ tự sắp xếp |
| `scripts/c4.sh`, `scripts/check-nx-projects.sh` | SC2016 | Bỏ qua tại đúng một lệnh, kèm lý do: dấu nháy ngược là Markdown, `${...}` là JavaScript |
| `scripts/check-public-safety.sh` | SC1003 | `'\'` viết thành `"\\"`, cùng giá trị |
| `scripts/check.sh` | SC2016 | Hai thông báo lỗi dùng dấu ngoặc kép thay dấu nháy ngược |

`scripts/check-contracts.sh` và `spikes/pact-protobuf/run.sh` không có lỗi. Móc git nằm trong `lefthook.yml`, không có file `.sh` riêng.

### Sửa ngoài file của task, theo phiên điều phối

- `CLAUDE.md` và mục "Global Constraints" của kế hoạch: câu về `pnpm add -D <gói>@catalog:` thêm "(thư viện chạy thật thì bỏ `-D`)", để thư viện chạy thật dùng chung qua `catalog` không bị thêm nhầm vào phụ thuộc phát triển.

### Khác với câu chữ của kế hoạch

- **Step 5, "Tắt Docker rồi chạy `up`":** không tắt Docker Desktop, theo quyết định của phiên điều phối. Docker trên máy dùng chung với dự án khác, tắt nó là dừng container của họ. Thay vào đó, riêng lệnh thử có `DOCKER_HOST` trỏ tới một địa chỉ không có gì nghe, nên `docker info` hỏng ở cùng nhánh mã. **Trường hợp Docker Desktop tắt thật chưa chạy.**

## Evidence

Ngày chạy và ngày tra: 2026-12-26. Windows, Git Bash, trừ khi ghi khác.

### Tra tài liệu (Step 1)

- Phiên bản được hỗ trợ: PostgreSQL <https://www.postgresql.org/support/versioning/>; Kafka <https://kafka.apache.org/community/downloads/>; Keycloak, bản phát hành mới nhất của `keycloak/keycloak` trên GitHub; MongoDB <https://www.mongodb.com/legal/support-policy/lifecycles>.
- Keycloak: <https://www.keycloak.org/server/containers>, <https://www.keycloak.org/server/db> (PostgreSQL 14.x tới 18.x), <https://www.keycloak.org/server/hostname>, <https://www.keycloak.org/server/all-config>, <https://www.keycloak.org/observability/health> (lệnh kiểm khoẻ không cần curl). Nhập realm lúc khởi động: thư mục `/opt/keycloak/data/import` và cờ `--import-realm`; Task 5a dùng.
- Image PostgreSQL: README của `docker-library/docs`, mục "Initialization scripts" và `PGDATA`. Từ bản 18, volume gắn ở `/var/lib/postgresql`.
- Image MongoDB: README của `docker-library/docs`. Bộ đệm WiredTiger trong container: <https://www.mongodb.com/docs/manual/administration/production-notes/>.
- Kafka: `docker/examples/README.md`, `docker/server.properties` và ví dụ `single-node/plaintext` của `apache/kafka`, nhãn `4.4.0`. `server.properties` và ví dụ giống từng byte ở nhãn `4.3.2`, là phiên bản đang dùng; README khác từ dòng 76, sau phần quy tắc tên biến.
- Digest: `docker buildx imagetools inspect <tên>:<nhãn>`, dòng `Digest` của chỉ mục nhiều nền tảng.
- Docker: `DOCKER_HOST` <https://docs.docker.com/reference/cli/docker/>; `up --wait`, `--wait-timeout` <https://docs.docker.com/reference/cli/docker/compose/up/>; `down --volumes` <https://docs.docker.com/reference/cli/docker/compose/down/>.
- shellcheck 0.12.0: có trong registry của mise (`aqua:koalaman/shellcheck`), `mise lock` ghi checksum cho bảy nền tảng. Cờ và `.shellcheckrc`: `shellcheck --help`, `shellcheck.1.md` ở nhãn `v0.12.0`.

### Ổ đĩa (Step 2, Step 6)

Lệnh đo như [đơn vị 01 của chặng 0](../../stage-0/units/01-disk-gate.md). Trước khi tải: trên cả hai ngưỡng của thiết kế mục 3. Sau khi tải bốn image và chạy lát: vẫn trên cả hai ngưỡng.

### Bật lát, chạy lại, xoá (Step 4)

```text
$ bash scripts/slice.sh up; echo exit=$?
exit=0
$ bash scripts/slice.sh status
kafka            running    healthy
keycloak         running    healthy
mongodb          running    healthy
postgres         running    healthy
```

Chạy lại `up`: thoát 0 sau 4 giây; mã và giờ tạo của bốn container giống hệt trước đó. Bật từ dữ liệu trống khi đã có image: 47 giây.

`docker ps` cho thấy cả bốn cổng đều gắn vào `127.0.0.1`.

`down --volumes`, đếm volume của cả Docker trước và sau:

```text
$ docker volume ls -q | wc -l                         (trước khi có lát)
23
$ docker volume ls -q | wc -l                         (lát đang chạy)
26
$ bash scripts/slice.sh down --volumes
 Volume wallet-platform-postgres-data  Removed
 Volume wallet-platform-mongodb-data  Removed
 Volume wallet-platform-kafka-data  Removed
$ docker volume ls -q | grep -c '^wallet-platform-'
0
$ docker volume ls -q | wc -l
23
```

Danh sách 23 volume không thuộc lát giống từng dòng trước và sau (`cmp`). Danh sách mạng và container cũng vậy.

### Lát dùng được thật

| Kiểm | Kết quả |
| --- | --- |
| Role `keycloak` với mật khẩu sinh ra, qua mạng của lát | Vào được database `keycloak`, có 1 realm |
| Cùng role, mật khẩu sai | `FATAL: password authentication failed` |
| Tài khoản `admin` của Keycloak lấy token quản trị | 200 |
| MongoDB có và không có mật khẩu | Ghi được; `requires authentication` |
| Kafka: tạo topic, gửi, đọc trong lát | Đọc lại đúng message |
| Kafka: gửi tới topic chưa có | `UNKNOWN_TOPIC_OR_PARTITION` |
| `down` rồi `up` | Topic của Kafka và bản ghi của MongoDB vẫn còn |
| Script khởi tạo của PostgreSQL ở quyền `0644` | Entrypoint in `sourcing`; database `keycloak` được tạo |

### Các trường hợp lỗi (Step 5)

Không gọi được Docker:

```text
$ DOCKER_HOST=tcp://127.0.0.1:1 bash scripts/slice.sh up; echo exit=$?
slice.sh: Docker is not reachable: start Docker (Docker Desktop on Windows) and run again
exit=1
```

Cổng của PostgreSQL bị một chương trình Node nhỏ chiếm; sau đó lát không có container nào:

```text
$ bash scripts/slice.sh up; echo exit=$?
slice.sh: port 15432 (POSTGRES_PORT in deploy/versions.env) is already in use on 127.0.0.1
slice.sh: stop the program that uses the port and run again; nothing was started
exit=1
```

Có dữ liệu mà thiếu `.env.local`:

```text
$ bash scripts/slice.sh up; echo exit=$?
slice.sh: the slice has data but deploy/compose/.env.local, which holds its passwords, is missing.
slice.sh: volumes found:
  wallet-platform-kafka-data
  wallet-platform-mongodb-data
  wallet-platform-postgres-data
slice.sh: put the file back, or delete the data with "bash scripts/slice.sh down --volumes" and run "up" again.
exit=1
$ ls deploy/compose/.env.local
ls: cannot access 'deploy/compose/.env.local': No such file or directory
$ bash scripts/slice.sh down --volumes; echo exit=$?
exit=0
$ bash scripts/slice.sh up; echo exit=$?
exit=0
```

Hết thời gian chờ:

```text
$ SLICE_WAIT_SECONDS=1 bash scripts/slice.sh up; echo exit=$?
application not healthy after 1s
slice.sh: not every container became healthy (limit: 1 seconds); see "bash scripts/slice.sh logs <service>"
exit=1
```

Thêm tạm `ls $1` vào `scripts/c4.sh`, rồi hoàn nguyên:

```text
$ bash scripts/check.sh; echo exit=$?
== shell: shellcheck
scripts/c4.sh:18:6: note: Double quote to prevent globbing and word splitting. [SC2086]
exit=123
```

### Bộ nhớ khi lát rỗi (Step 6)

Cột mức dùng của `docker stats --no-stream`:

| Container | Mức dùng |
| --- | --- |
| `kafka` | 399 MiB |
| `keycloak` | 582 MiB |
| `mongodb` | 202 MiB |
| `postgres` | 41 MiB |
| Tổng của lát | 1.223 MiB |

Ngân sách của một lát là khoảng 8 GB (Global Constraints): đạt, dùng khoảng 15%.

### Toàn bộ kiểm tra

```text
$ bash scripts/check.sh; echo exit=$?
== shell: shellcheck
== all checks passed
exit=0
```

### Kiểm hợp đồng với nhánh gốc trong CI

Đây là pull request đầu tiên mà nhánh gốc đã có `contracts/`. Log của job `check`, [lần chạy 51887657925](https://github.com/TungPH7/wallet-platform/actions/runs/51887657925/job/160421456690), commit `51068ed`. Cả hai bước so với commit gốc `3a3203e`; log không có dòng `SKIPPED` nào:

```text
== contracts: buf breaking
check-contracts: ok, event contracts are compatible with 3a3203e1d45be3fd9becdfacb390265a2e8b30ac
== contracts: oasdiff breaking
No changes detected
check-contracts: ok, contracts/openapi/notification-v1.yaml has no ERR-level change against 3a3203e1d45be3fd9becdfacb390265a2e8b30ac
No changes detected
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no ERR-level change against 3a3203e1d45be3fd9becdfacb390265a2e8b30ac
```

### Chưa chạy, chưa xác nhận

- Docker Desktop tắt thật (xem "Khác với câu chữ của kế hoạch").
- Lát trên Linux: CI chỉ chạy shellcheck trên script của lát, chưa bật lát.
- Một client Kafka chạy trên máy, ngoài container. Đã thấy cổng mở và địa chỉ được quảng bá là `127.0.0.1:19092`; lần gửi và đọc message chạy bên trong container.

## Docs touched

- `docs/how-to/run-the-slice.md`: trang mới.
- `docs/how-to/run-checks.md`: bước `shell: shellcheck` và mục "Script shell".
- `docs/how-to/README.md`: sinh lại.
- `CLAUDE.md`: lệnh của lát, bản đồ thư mục, câu về `catalog`.
- `changes/stage-1/plan.md`: câu về `catalog`.

## Self-check questions

1. Vì sao `up` dừng khi có volume mà thiếu `.env.local`, thay vì sinh mật khẩu mới?
2. Vì sao Kafka cần hai listener, và chuyện gì xảy ra với client trên máy nếu chỉ có `kafka:9092`?
3. Vì sao ghim image bằng digest khi đã có nhãn phiên bản?
4. Kiểm khoẻ của PostgreSQL qua Unix socket thì sai ở lúc nào?
5. Script trong `deploy/postgres/init/` chạy khi nào, và sửa nó thì phải làm gì để có tác dụng?
6. `down --volumes` giới hạn việc xoá trong phạm vi của lát bằng cách nào?

## Owner result

Chưa có.

## Review hours

Chưa có.
