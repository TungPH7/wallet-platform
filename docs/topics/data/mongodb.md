---
title: "MongoDB"
type: topic
group: data
also_in: []
tier: thin
level: reference
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "DB: PostgreSQL, MySQL, MongoDB, Oracle."
---

## Câu hỏi tự kiểm

1. Cùng một sự kiện tới hai lần. Điều gì khiến chỉ có một thông báo?
2. Vì sao số tiền phải được ghi bằng `Long`, trong khi đọc ra là `number`?
3. Driver có tuỳ chọn `timeoutMS`. Vì sao đặt nó mà lệnh vẫn không bị giới hạn?
4. MongoDB chưa chạy lúc service khởi động, rồi chạy lại. Vì sao driver có thể vẫn báo lỗi mãi?
5. Script khởi tạo chạy khi nào, và khi nào thì không?

## MongoDB ở dự án này

Service thông báo lưu mỗi thông báo thành một tài liệu trong collection `notifications`, database `notification`.

| Thứ | Ở đâu |
| --- | --- |
| Đọc và ghi | [notification.repository.ts](../../../services/notification/src/notifications/notification.repository.ts) |
| Tài khoản và chỉ mục | [01-notification.js](../../../deploy/mongodb/init/01-notification.js) |
| MongoDB của lát | mục `mongodb` của [infra.yaml](../../../deploy/compose/infra.yaml) |

MongoDB hợp ở đây vì thông báo là dữ liệu chỉ ghi thêm, đọc theo một người dùng, và mỗi loại có tham số riêng. Nó không giữ số dư: sổ cái cần giao dịch và ràng buộc giữa nhiều bảng.

## Khử trùng bằng `_id`

`_id` là `event_id` của sự kiện, và MongoDB luôn giữ `_id` duy nhất. Lần ghi thứ hai nhận lỗi 11000, kho dữ liệu trả `false`, và bên nghe coi như đã xong. Kiểm trước rồi ghi sau thì hai tiến trình có thể cùng thấy "chưa có".

## Số nguyên 64 bit

JavaScript chỉ có một kiểu số, và driver ghi số nguyên vừa 32 bit thành `int`. Vì vậy số tiền được bọc bằng `Long` để luôn lưu là `long`. Khi đọc, driver đổi `long` tới 2^53 thành `number` (tuỳ chọn `promoteLongs`, mặc định bật); bên nghe đã chặn số lớn hơn 2^53 − 1.

## Giới hạn thời gian

Từ driver 8, `timeoutMS` vẫn được nhận nhưng **không còn tác dụng**. Còn lại các giới hạn cho từng chặng: chọn máy chủ, nối, chờ kết nối trong bể, đọc ghi socket. Mỗi cái đặt bằng `NOTIFICATION_MONGO_TIMEOUT_MS`, và `withDeadline` giới hạn tổng của chúng. Hết giờ không có nghĩa là chưa ghi: lần thử lại dựa vào `_id` để không ghi hai lần.

## Kết nối lại

Driver tự nối ở lệnh đầu tiên. Nếu MongoDB không có mặt đúng lúc đó, mọi lệnh sau báo `Topology is closed` dù MongoDB đã chạy lại. Kho dữ liệu gọi `connect()` trước mỗi lệnh: đang nối thì lời gọi này không làm gì, chưa nối được thì nó thử lại. Test `offsetIsCommittedOnlyAfterStore` bắt lỗi này.

## Quyền

Service dùng tài khoản `notification_app`, chỉ có `readWrite` trên database `notification`. Image chạy script trong `/docker-entrypoint-initdb.d` **chỉ khi thư mục dữ liệu trống**. Lát có dữ liệu từ trước khi có script thì không có tài khoản này: chạy `bash scripts/slice.sh down --volumes` rồi bật lại.

## Kernel Linux

`mongod` 9.0 tự thoát trên kernel 6.19 tới 7.0.13. Trên kernel Ubuntu mang tên dạng `7.0.0-XX-generic`, cần 9.0.4 trở lên; bản đang ghim đáp ứng điều đó.

## Nguồn

Đọc ngày 2026-12-28:

- `timeoutMS`: <https://github.com/mongodb/node-mongodb-native/pull/5085>, và chú thích trong `mongodb.d.ts` của driver 8.0.0. Ghi chú phát hành: <https://github.com/mongodb/node-mongodb-native/releases/tag/v8.0.0>.
- Nối lại: hàm `autoConnect` trong `lib/operations/execute_operation.js` và `_connect` trong `lib/mongo_client.js` của driver 8.0.0; hành vi thấy khi chạy test.
- `promoteLongs`: `bson.d.ts` của `bson` 8.
- Script khởi tạo: <https://hub.docker.com/_/mongo>, mục "Initializing a fresh instance".
- Kernel: <https://www.mongodb.com/docs/manual/administration/production-notes/>.
