---
title: "NestJS"
type: topic
group: backend-polyglot
also_in: []
tier: thin
level: reference
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Nest.js"
---

## Câu hỏi tự kiểm

1. Service có cả HTTP lẫn bên nghe Kafka. Vì sao HTTP không được chờ Kafka?
2. NestJS có sẵn Kafka transporter. Vì sao ở đây không dùng?
3. Tiến trình nhận `SIGTERM`. Bên nghe và kết nối MongoDB đóng theo thứ tự nào, và vì sao?
4. `/health/live` và `/health/ready` trả lời hai câu hỏi khác nhau nào?
5. Thêm một controller mới mà quên nghĩ tới token. Người lạ gọi được không, và vì sao?
6. Guard ném lỗi, handler ném lỗi, và không có đường dẫn: làm sao cả ba ra cùng một dạng lỗi?

## NestJS ở dự án này

NestJS là framework cho backend Node, dựng ứng dụng từ các module, provider và controller. Service `notification` là service NestJS đầu tiên của dự án.

| Thứ | Ở đâu |
| --- | --- |
| Khởi động | [main.ts](../../../services/notification/src/main.ts), [application.ts](../../../services/notification/src/application.ts) |
| Module, thứ tự bật và tắt | [app.module.ts](../../../services/notification/src/app.module.ts) |
| Bên nghe Kafka | [transfer-events.consumer.ts](../../../services/notification/src/transfer-events/transfer-events.consumer.ts) |
| API đọc thông báo | [notifications.controller.ts](../../../services/notification/src/notifications/notifications.controller.ts) |
| Kiểm token | [access-token.guard.ts](../../../services/notification/src/auth/access-token.guard.ts), [access-tokens.ts](../../../services/notification/src/auth/access-tokens.ts) |
| Dạng lỗi chung | [problem.filter.ts](../../../services/notification/src/problem/problem.filter.ts) |
| Kiểm khoẻ | [health.controller.ts](../../../services/notification/src/health/health.controller.ts) |

## HTTP và bên nghe trong một ứng dụng

Cách NestJS mô tả cho ứng dụng vừa có HTTP vừa nghe message là "hybrid application": gọi `connectMicroservice` với một transporter. Transporter Kafka của NestJS đòi `kafkajs`, client mà dự án không chọn ([0033](../../architecture/09-decisions/0033-node-kafka-client.md)). Vì vậy bên nghe là một provider thường, bật và tắt theo vòng đời của ứng dụng:

| Lúc | Hàm | Làm gì |
| --- | --- | --- |
| Ứng dụng đã dựng xong | `onApplicationBootstrap` | Bật bên nghe ở nền, không chờ |
| Nhận tín hiệu dừng | `onApplicationShutdown` | Rời nhóm bên nghe trước, đóng MongoDB sau |

Đóng MongoDB trước thì message đang xử lý hỏng vô ích. `enableShutdownHooks()` phải được gọi, không có nó NestJS bỏ qua tín hiệu.

Vì không chờ Kafka và MongoDB, hai điểm kiểm khoẻ trả lời ngay từ đầu: `live` nói tiến trình đang chạy, `ready` nói nó làm được việc. Gộp hai câu hỏi thì MongoDB ngừng một lúc sẽ khiến hệ điều phối bật lại một tiến trình không có lỗi gì.

## Một yêu cầu HTTP đi qua những gì

1. **Router** tìm handler theo đường dẫn và phương thức. Không có thì NestJS ném `NotFoundException`.
2. **Guard** quyết định có cho vào không. `AccessTokenGuard` kiểm token và gắn người gọi vào yêu cầu.
3. **Handler** nhận người gọi qua `@CurrentCaller()` và trả một đối tượng; NestJS viết nó thành JSON.
4. **Exception filter** nhận mọi thứ bị ném ở ba bước trên. `ProblemFilter` đổi nó thành `application/problem+json`.

Guard và filter đăng ký bằng `APP_GUARD` và `APP_FILTER`, nên áp cho mọi handler, kể cả handler thêm sau. Mặc định là đóng: handler không cần token phải ghi `@Public()`.

Hai điểm dễ sai:

- **Sai phương thức thì NestJS trả 404**, vì với nó đó là không có route. Mỗi controller có thêm một handler `@All()` đứng sau `@Get()` để trả 405 kèm `Allow`.
- **`headers.authorization` của Node chỉ giữ giá trị đầu** khi header được gửi hai lần. Guard đọc `headersDistinct` để thấy đủ và từ chối.

Yêu cầu hỏng tới mức máy chủ web của Node không đọc được thì không tới NestJS, nên câu trả lời không có thân. Danh sách ở [README của service](../../../services/notification/README.md#đường-dẫn).

## Khai provider bằng hàm tạo

NestJS thường đoán phụ thuộc từ kiểu của tham số constructor, nhờ thông tin mà trình biên dịch ghi thêm (`emitDecoratorMetadata`). Ở đây mỗi chỗ ghi rõ `@Inject(...)` hoặc `useFactory`. Các lớp nghiệp vụ nhờ vậy là lớp thường: test tạo chúng bằng `new`, không cần NestJS.

## Nguồn

Đọc ngày 2026-12-28, từ bản nguồn của tài liệu tại <https://github.com/nestjs/docs.nestjs.com>:

- Ứng dụng hybrid: <https://docs.nestjs.com/faq/hybrid-application>.
- Vòng đời: <https://docs.nestjs.com/fundamentals/lifecycle-events>.
- Kafka: <https://docs.nestjs.com/microservices/kafka>.
- Guard, exception filter: <https://docs.nestjs.com/guards>, <https://docs.nestjs.com/exception-filters>.
- `headersDistinct`: <https://nodejs.org/api/http.html#messageheadersdistinct>.
