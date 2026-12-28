# notification

Nghe sự kiện chuyển tiền hoàn tất từ Kafka và lưu một thông báo cho người nhận vào MongoDB. Người nhận đọc thông báo của mình qua `GET /v1/notifications`. Viết bằng NestJS.

Đây là môi trường thử nghiệm: không có tiền thật và không có dữ liệu cá nhân thật.

## Một message đi qua những gì

| Bước                                         | Ở đâu                         | Hỏng thì                                                            |
| -------------------------------------------- | ----------------------------- | ------------------------------------------------------------------- |
| Đọc khung, lấy lược đồ từ registry, giải mã  | `transfer-event.decoder.ts`   | Message hỏng: bỏ qua. Registry không cho lược đồ dùng được: thử lại |
| Kiểm nội dung, dựng thông báo cho người nhận | `transfer-notification.ts`    | Bỏ qua                                                              |
| Lưu vào MongoDB, `_id` là `event_id`         | `notification.repository.ts`  | Thử lại                                                             |
| Commit offset                                | `transfer-events.consumer.ts` | Thử lại                                                             |

**Bỏ qua** là ghi log lỗi kèm topic, partition, offset, và tăng metric `notification.events.skipped` (nhãn `topic`, `reason`), ngay sau khi commit. Nội dung sai gồm: `event_id`, `tenant_id` hay `recipient_subject` rỗng; `amount` ngoài khoảng 1 tới 9007199254740991; thiếu `occurred_at`.

**Thử lại** có giới hạn. Hết số lần thì tiến trình thoát với mã 1 mà không commit, để hệ điều phối bật lại nó; message đó tới lần nữa. Một sự kiện tới nhiều lần vẫn chỉ thành một thông báo.

Service khởi động được khi Kafka, MongoDB hay schema registry chưa chạy, và tự nối khi chúng có mặt. Riêng topic thì phải có trước: client chỉ tìm lại một topic còn thiếu sau vài phút.

**Giới hạn đã biết:** khi client Kafka gặp lỗi không cứu được, nó ghi log và tự thử lại bên trong, và tiến trình không thoát. `/health/live` vẫn trả 200, còn `/health/ready` chỉ chuyển sang 503 nếu service mất chỗ trong nhóm. Docker Compose không bật lại container chỉ vì nó không khoẻ, nên lúc này phải có người xem log. Điều này biết được từ mã nguồn của client, chưa tái hiện; cảnh báo cho nó thuộc các task thêm metric và cảnh báo.

Lựa chọn client Kafka: [0033](../../docs/architecture/09-decisions/0033-node-kafka-client.md). Giải thích: trang [NestJS](../../docs/topics/backend-polyglot/nestjs.md), [Apache Kafka](../../docs/topics/messaging/kafka.md#bên-nghe) và [MongoDB](../../docs/topics/data/mongodb.md).

## Đường dẫn

| Đường dẫn               | Token     | Trả                                                                                               |
| ----------------------- | --------- | ------------------------------------------------------------------------------------------------- |
| `GET /v1/notifications` | có        | Thông báo của người gọi trong tenant của token, mới nhất trước. `limit` từ 1 tới 100, mặc định 20 |
| `GET /health/live`      | không cần | 200 khi tiến trình chạy                                                                           |
| `GET /health/ready`     | không cần | 200 khi MongoDB trả lời và bên nghe đã vào nhóm; không thì 503, kèm thứ nào chưa sẵn sàng         |

Hợp đồng của API: [notification-v1.yaml](../../contracts/openapi/notification-v1.yaml). Handler mới tự động cần token; handler nào mở thì phải ghi `@Public()`.

| Thư mục              | Việc                                                                                                                    |
| -------------------- | ----------------------------------------------------------------------------------------------------------------------- |
| `src/auth/`          | Kiểm access token theo [0031](../../docs/architecture/09-decisions/0031-access-token-checks.md), chọn tenant theo `iss` |
| `src/problem/`       | Dạng lỗi chung và danh sách mã `NOTIFICATION_ERROR_CODES`                                                               |
| `src/notifications/` | Controller và kho dữ liệu                                                                                               |

Câu chữ và mã trạng thái của lỗi đến từ `@wallet-platform/platform-support`; service không có file câu chữ riêng.

| Mã lỗi                     | Khi nào                                                                       |
| -------------------------- | ----------------------------------------------------------------------------- |
| 400 `INVALID_LIMIT`        | `limit` không phải số nguyên từ 1 tới 100, hoặc được gửi hai lần              |
| 401 `UNAUTHENTICATED`      | Không có token, token không được nhận, hoặc có hơn một header `Authorization` |
| 404 `NOT_FOUND`            | Không có đường dẫn này                                                        |
| 405 `METHOD_NOT_ALLOWED`   | Đường dẫn có, phương thức thì không                                           |
| 503 `DEPENDENCY_TIMEOUT`   | MongoDB hoặc Keycloak không trả lời trong giới hạn                            |
| 503 `UPSTREAM_UNAVAILABLE` | Không nối được, hoặc Keycloak trả thứ không phải khoá                         |
| 500 `INTERNAL_ERROR`       | Lỗi khác; chi tiết chỉ có trong log                                           |

Yêu cầu mà máy chủ web của Node từ chối thì nhận câu trả lời **không có thân**: 400 khi dòng đầu hay thân của yêu cầu sai dạng hoặc thiếu `Host`, 408 khi gửi quá chậm, 417 với `Expect` lạ, 431 khi dòng đầu và header quá dài.

## Biến cấu hình

| Biến môi trường                                                | Bắt buộc                | Nội dung                                                                                                                                    |
| -------------------------------------------------------------- | ----------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| `NOTIFICATION_HTTP_PORT`                                       | có                      | Cổng HTTP. Trong lát là 8080, cổng mà `NOTIFICATION_URL` của `api-gateway` gọi tới                                                          |
| `WALLETPLATFORM_TENANTS_FILE`                                  | có                      | File tenant, theo `deploy/tenants/tenants.schema.json`. Thiếu hoặc sai thì service không khởi động                                          |
| `NOTIFICATION_IDENTITY_FETCH_TIMEOUT_MS`                       | không, mặc định `2000`  | Giới hạn của một lần tải khoá công khai từ Keycloak                                                                                         |
| `NOTIFICATION_DB_URL`                                          | có                      | Địa chỉ MongoDB, không kèm tài khoản, ví dụ `mongodb://mongodb:27017`                                                                       |
| `NOTIFICATION_DB_NAME`                                         | có                      | Tên database; tài khoản cũng thuộc database này                                                                                             |
| `NOTIFICATION_DB_APP_USERNAME`, `NOTIFICATION_DB_APP_PASSWORD` | có                      | Tài khoản do `deploy/mongodb/init/01-notification.js` tạo                                                                                   |
| `KAFKA_BOOTSTRAP_SERVERS`                                      | có                      | Địa chỉ Kafka, cách nhau bằng dấu phẩy                                                                                                      |
| `SCHEMA_REGISTRY_URL`                                          | có                      | Địa chỉ schema registry                                                                                                                     |
| `NOTIFICATION_CONSUMER_GROUP`                                  | có                      | Tên nhóm bên nghe. Đổi tên là đọc lại từ đầu topic                                                                                          |
| `NOTIFICATION_CONSUMER_TOPIC`                                  | có                      | Topic của sự kiện                                                                                                                           |
| `NOTIFICATION_CONSUMER_MAX_ATTEMPTS`                           | không, mặc định `5`     | Số lần thử một message                                                                                                                      |
| `NOTIFICATION_CONSUMER_RETRY_BACKOFF_MS`                       | không, mặc định `1000`  | Khoảng chờ giữa hai lần thử, và giữa hai lần nối tới Kafka                                                                                  |
| `NOTIFICATION_MONGO_TIMEOUT_MS`                                | không, mặc định `2000`  | Giới hạn của một thao tác MongoDB, tính cả lúc nối                                                                                          |
| `NOTIFICATION_SCHEMA_REGISTRY_TIMEOUT_MS`                      | không, mặc định `2000`  | Giới hạn của một lời gọi tới schema registry                                                                                                |
| `NOTIFICATION_HTTP_KEEP_ALIVE_MS`                              | không, mặc định `30000` | Giữ kết nối nhàn rỗi bao lâu. Phải dài hơn 3 giây mà `api-gateway` giữ: service đóng trước thì cổng có thể gửi yêu cầu vào kết nối vừa đóng |
| `NOTIFICATION_SHUTDOWN_TIMEOUT_MS`                             | không, mặc định `5000`  | Thời gian để rời nhóm và đóng kết nối khi dừng                                                                                              |

Thời gian tối đa cho một message, `MAX_ATTEMPTS` × (hai giới hạn thời gian + khoảng chờ), phải dưới 5 phút. Quá mức đó Kafka coi bên nghe đã chết và giao partition cho tiến trình khác.

## Chạy trong lát

```bash
bash scripts/slice.sh up --all
bash scripts/slice.sh logs notification
```

Container khởi động lại khi tiến trình thoát với mã khác 0 (`restart: on-failure`); dừng bằng tay thì nó ở trạng thái dừng.

## Chạy test

Cần Docker đang chạy. Test bật Kafka, schema registry và MongoDB thật bằng các script của lát, và Keycloak thật với hai tenant:

```bash
mise exec -- pnpm nx test notification
mise exec -- pnpm nx coverage-check notification --excludeTaskDependencies
```

Lệnh thứ hai so độ phủ của lần chạy test gần nhất với ngưỡng ([0028](../../docs/architecture/09-decisions/0028-test-coverage-gate.md)).

`test/contract/` không nằm trong lệnh thứ nhất. Test ở đó ghi ra những gì service cần ở sự kiện, thành file hợp đồng trong `pacts/`, và không cần Docker:

```bash
mise exec -- pnpm nx run notification:pact-generate
```

`wallet-ledger` được kiểm với file này. Service bắt đầu đọc thêm một trường của sự kiện thì thêm trường đó vào hợp đồng. Cách hoạt động: trang [Contract test](../../docs/topics/testing/contract-testing.md).
