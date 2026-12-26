---
title: "Chạy lát trên máy"
---

Lát là phần của nền tảng chạy trên máy bằng container. Hiện lát có hạ tầng: PostgreSQL, Kafka, Keycloak, MongoDB. Các service vào lát ở những task sau của chặng 1.

Đây là môi trường thử nghiệm: không có tiền thật và không có dữ liệu cá nhân thật.

## Bật lát

Cần Docker đang chạy (Docker Desktop trên Windows) và Git Bash hoặc shell Linux. Ở thư mục gốc của repo:

```bash
bash scripts/slice.sh up
```

Lệnh thoát 0 khi mọi container báo khoẻ. Lần đầu nó tải bốn image và sinh mật khẩu. Chạy lại khi lát đang chạy thì không tạo lại gì.

## Các lệnh

| Lệnh | Làm gì |
| --- | --- |
| `bash scripts/slice.sh up` | Bật lát, chờ mọi container khoẻ |
| `bash scripts/slice.sh status` | Mỗi container một dòng: tên, trạng thái, khoẻ hay không |
| `bash scripts/slice.sh logs [<tên>]` | Log của mọi container, hoặc của một container, ví dụ `logs keycloak` |
| `bash scripts/slice.sh down` | Dừng và gỡ container, giữ dữ liệu |
| `bash scripts/slice.sh down --volumes` | Như trên, và **xoá dữ liệu của lát** |

`down --volumes` chỉ xoá các volume khai trong file Compose của lát, tên bắt đầu bằng `wallet-platform-`. Nó không chạm tới dữ liệu của dự án khác trong cùng Docker.

## Địa chỉ

Mọi cổng chỉ mở ở `127.0.0.1`. Số cổng nằm trong `deploy/versions.env`; đổi ở đó rồi chạy lại `up`.

| Thành phần | Từ máy | Từ container trong lát | Tài khoản quản trị |
| --- | --- | --- | --- |
| PostgreSQL | `127.0.0.1:<POSTGRES_PORT>` | `postgres:5432` | `postgres`, mật khẩu `POSTGRES_SUPERUSER_PASSWORD` |
| Kafka | `127.0.0.1:<KAFKA_PORT>` | `kafka:9092` | không có xác thực |
| Keycloak | `http://127.0.0.1:<KEYCLOAK_PORT>` | `http://keycloak:8080` | `admin`, mật khẩu `KEYCLOAK_ADMIN_PASSWORD` |
| MongoDB | `127.0.0.1:<MONGO_PORT>` | `mongodb:27017` | `root`, mật khẩu `MONGO_ROOT_PASSWORD` |

Kafka không tự tạo topic: gửi tới một topic chưa có thì nhận lỗi `UNKNOWN_TOPIC_OR_PARTITION`.

## Mật khẩu

`up` sinh ngẫu nhiên mật khẩu còn thiếu vào `deploy/compose/.env.local` và giữ nguyên mật khẩu đã có. Git bỏ qua file này; không commit và không dán nội dung của nó vào đâu.

Mật khẩu được ghi vào dữ liệu ở lần bật đầu tiên. Vì vậy file này và dữ liệu đi cùng nhau: đổi hay xoá một mật khẩu trong file thì mật khẩu trong dữ liệu không đổi theo.

Script trong `deploy/postgres/init/` cũng chỉ chạy khi dữ liệu còn trống. Khi thư mục đó có script mới, chạy `down --volumes` rồi `up`.

## Khi `up` báo lỗi

| Thông báo | Nghĩa | Cách xử lý |
| --- | --- | --- |
| `Docker is not reachable` | Không gọi được Docker | Bật Docker rồi chạy lại |
| `port <số> (<tên biến> ...) is already in use` | Một chương trình khác giữ cổng; chưa container nào được bật | Dừng chương trình đó, hoặc đổi cổng trong `deploy/versions.env` |
| `the slice has data but deploy/compose/.env.local ... is missing` | Có dữ liệu cũ mà mất file mật khẩu; script không sinh file mới vì mật khẩu mới không mở được dữ liệu cũ | Đưa file cũ về. Không còn file cũ thì `down --volumes` rồi `up`: dữ liệu của lát mất |
| `not every container became healthy` | Hết thời gian chờ, hoặc một container hỏng; danh sách trạng thái in ngay phía trên | `bash scripts/slice.sh logs <tên>`. Máy chậm thì tăng thời gian chờ: `SLICE_WAIT_SECONDS=600 bash scripts/slice.sh up` (mặc định 300 giây) |

Container của lần `up` hỏng vẫn còn đó để đọc log; `down` gỡ chúng.

## Lần chạy thành công gần nhất

| Ngày | Môi trường | Kết quả |
| --- | --- | --- |
| 2026-12-26 | Windows 10 với Git Bash | `up` thoát 0, `status` in bốn dòng `healthy` |
