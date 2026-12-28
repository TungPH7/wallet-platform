---
title: "0033. Client Kafka cho Node: @confluentinc/kafka-javascript, bên nghe tự viết trong NestJS"
status: proposed
date: 2026-12-28
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm Task 13 của chặng 1 (`changes/stage-1/plan.md`); chủ dự án chấp nhận hoặc bác.

## Context and Problem Statement

Service thông báo viết bằng NestJS và nghe topic `wallet.transfer-completed.v1`. Yêu cầu gốc nêu `kafkajs`. Client này không có bản phát hành nào từ tháng 2 năm 2023. Cần chọn client Kafka cho Node, và cách đọc message mang khung của schema registry ([0020](0020-event-schema-protobuf-confluent-registry.md)).

## Decision Drivers

1. Còn được bảo trì.
2. Commit offset bằng tay, sau khi đã lưu.
3. Đọc được header của message.
4. Chọn được nơi bắt đầu đọc khi nhóm chưa có offset.
5. Dùng được với deserializer của registry, và phân biệt được "không giải mã được" với "registry không trả lời" ([0025](0025-transfer-rules-stage-1.md), điểm 12).
6. Giấy phép cho dùng tự do.

## Considered Options

- `@confluentinc/kafka-javascript` 1.11.1, với `@confluentinc/schemaregistry` 1.11.0
- `kafkajs` 2.2.4, với `@kafkajs/confluent-schema-registry` 4.1.0
- `@platformatic/kafka` 2.24.0

## Decision Outcome

Chọn "`@confluentinc/kafka-javascript`, với `@confluentinc/schemaregistry`", vì đây là phương án duy nhất vừa còn được bảo trì vừa có client registry ổn định của cùng một nhà phát hành.

| Yếu tố | Confluent | KafkaJS | Platformatic |
| --- | --- | --- | --- |
| Bản mới nhất | 2026-12-03 | 2023-02-27 | 2026-12-22 |
| Commit bằng tay | có, `commitOffsets` | có | có |
| Header | có | có | có |
| Nơi bắt đầu | `fromBeginning` | `fromBeginning` | có |
| Registry | gói riêng, ổn định | gói riêng của cộng đồng | có, tài liệu ghi là thử nghiệm |
| Giấy phép | MIT | MIT | Apache-2.0 |
| Bản chất | module native, bọc librdkafka | thuần JavaScript | thuần JavaScript |

### Cách dùng

- **Bên nghe tự viết, không dùng Kafka transporter của NestJS.** Transporter đó đòi `kafkajs`. Bên nghe là một provider thường, bật từ `onApplicationBootstrap` và tắt từ `onApplicationShutdown`; phần HTTP không chờ nó.
- **`fromBeginning: true`** là tên của `auto.offset.reset=earliest` trong client này. **`autoCommit: false`**, và commit offset cộng một sau khi lưu. **`allowAutoTopicCreation: false`**, vì mặc định của client là bật.
- **Subject đặt là `TopicNameStrategy`**, như sổ cái. Mặc định của `@confluentinc/schemaregistry` 1.11.0 là chiến lược `ASSOCIATED`: hỏi registry xem topic gắn với subject nào, không có thì mới dùng tên topic. Nó thêm một lời gọi có thể hỏng, và hai bên có thể chọn hai subject khác nhau.
- **Message được giải mã bằng lược đồ của bên ghi**, lấy từ registry. Kết quả được đưa về kiểu `TransferCompleted` của `@wallet-platform/contracts-events`: trường mà bên ghi không có nhận giá trị mặc định. Không có bản chép nào của lược đồ.
- **Phân loại lỗi:** chỉ bỏ qua message khi biết chắc chính nó hỏng. Bộ giải mã vì vậy tách ba việc: đọc khung, lấy lược đồ, giải mã byte.

| Chuyện xảy ra | Bên nghe làm |
| --- | --- |
| Khung sai, biết được mà không cần hỏi registry | bỏ qua, đếm `undecodable` |
| Registry trả lời bằng mã 40401, 40402, 40403: không có subject, phiên bản hay lược đồ này | như trên |
| Lấy được lược đồ hợp lệ, nhưng byte không khớp, hoặc đó là lược đồ Avro hay JSON | như trên |
| **Mọi lỗi khác**: không nối được, hết giờ, 5xx, 401, 429, và cả câu trả lời 200 không phải lược đồ (trang bảo trì, trang đăng nhập, sai địa chỉ, JSON bị cắt) | thử lại; hết số lần thì tiến trình thoát, không commit |

- **Câu trả lời xấu không ở lại trong bộ nhớ đệm.** `getBySubjectAndId` và `getByGuid` của client giữ mọi câu trả lời không rỗng mà không xem nội dung. Client không có cách công khai để xoá riêng một mục theo `id`, nên bộ giải mã gọi `clearCaches()`. Giá phải trả là hỏi lại các lược đồ tốt, mỗi lược đồ một lần.
- **Không dùng `deserialize()` của thư viện**, vì nó làm cả ba việc trong một lời gọi và lỗi của chúng trông giống nhau. Bộ giải mã gọi từng phần công khai của thư viện: `SchemaId`, `SchemaRegistryClient`, `toFileDesc`, `toMessageDescFromIndexes`. Lược đồ có luật dành cho bên đọc (ví dụ mã hoá) bị coi là không dùng được, vì service không có luật nào.

- **Nạp `@confluentinc/schemaregistry/dist/...`, không nạp lối vào chính.** Lối vào chính nạp cả driver mã hoá của AWS, Azure, Google Cloud: 1464 module và 79 MiB, so với 307 module và 25 MiB khi chỉ nạp phần Protobuf. Đường dẫn này không phải API công bố, nên phiên bản ghim chính xác và test dùng registry thật.

### File nhị phân của client Kafka

- **Tải gì, từ đâu:** một file nén chứa module native và librdkafka, từ trang phát hành của client trên GitHub: `https://github.com/confluentinc/confluent-kafka-javascript/releases/download/v<phiên bản>/confluent-kafka-javascript-v<phiên bản>-node-v<ABI>-<hệ điều hành>-<thư viện C>-<kiến trúc>.tar.gz`. Với Node 24 (ABI 137), Linux dùng file `linux-glibc-x64`, khoảng 5 MB; Windows dùng `win32-unknown-x64`, khoảng 17 MB.
- **Bằng cách nào:** script `install` của gói gọi `node-pre-gyp install --fallback-to-build`. Không tải được thì nó thử biên dịch từ mã nguồn, việc này cần trình biên dịch C++.
- **Không có gì kiểm file tải về.** `@mapbox/node-pre-gyp` 2.0.3 chỉ dựa vào HTTPS. `pnpm-lock.yaml` có mã băm của gói npm, không có mã băm của file này. GitHub có công bố SHA-256 của từng file phát hành, nhưng không bước nào so với nó.
- **Quyền chạy script:** mục `allowBuilds` của `pnpm-workspace.yaml` cho riêng gói này. pnpm không chạy script cài của gói chưa được cho phép.
- **Trên CI:** `pnpm install --frozen-lockfile` chạy script đó trên máy Linux, tải file `linux-glibc-x64`.
- **Khi dựng image:** `slice.sh` lấy phụ thuộc bằng `pnpm deploy --ignore-scripts`, nên `image/node_modules` không có file nhị phân nào của máy dựng. Dockerfile chạy lại `node-pre-gyp install`, lần này không có `--fallback-to-build`: file được tải **lần nữa**, bên trong image nền, đúng hệ điều hành, thư viện C (glibc của Debian 12), kiến trúc và phiên bản Node của nó. Bước đó nạp thử module, nên dựng image hỏng nếu file không có hoặc không chạy được.

### Giấy phép

Đọc file giấy phép trong từng gói đã cài, ngày 2026-12-28. Cả hai gói của Confluent là MIT (`LICENSE.txt`: "Copyright (c) 2023 Confluent, Inc." và "Copyright (c) 2024 Confluent, Inc."). `kafka-javascript` kèm giấy phép của KafkaJS và node-rdkafka (đều MIT) và của librdkafka (BSD 2 điều khoản). `pnpm licenses list --prod` không kể giấy phép nào đòi mở mã nguồn: MIT, Apache-2.0, BSD, ISC, 0BSD, BlueOak-1.0.0, Python-2.0, CC0-1.0, và một gói ghi "Public Domain OR MIT".

### Consequences

- Good, because lỗi và bản vá của librdkafka tới cùng lúc với các client khác của Confluent.
- Good, because API gần giống KafkaJS, nên kiến thức về KafkaJS dùng lại được.
- Bad, because đây là module native. Lúc cài, nó tải một file nhị phân mà không có gì kiểm mã băm; ai thay được file trên trang phát hành thì chạy được mã của mình trên máy cài và trong service. Đổi phiên bản Node lớn thì phải chờ có file cho phiên bản đó.
- Bad, because file nhị phân của máy dựng không chạy trong container. Dockerfile tải file cho Linux, nên dựng image cần mạng, và image dựng lại không chắc giống hệt.
- Bad, because registry mất dữ liệu, hoặc địa chỉ trỏ nhầm sang một registry khác, cũng trả lời 40403. Message hợp lệ khi đó bị bỏ qua, và chỉ còn dấu vết trong log và metric. Thử lại thì không phân biệt được với message mang `id` bịa, và một message như vậy sẽ chặn cả partition.
- Bad, because một message có lược đồ mang luật dành cho bên đọc chặn partition của nó: tiến trình thử lại, thoát, được bật lại, rồi gặp đúng message đó. Không mất thông báo nào, nhưng phải có người xử lý: thêm luật đó vào service rồi triển khai lại, hoặc dời offset của nhóm qua các message đó và chấp nhận mất thông báo của chúng.
- Bad, because README của client ghi việc hỗ trợ pnpm là "experimental". Cài và chạy bằng pnpm 11.8.0 đạt trên Windows và trong image Debian.
- Bad, because `pnpm deploy` với `--legacy` không theo `pnpm-lock.yaml`: lần thử cho ba gói khác phiên bản. `slice.sh` vì vậy dùng cách mới, với `inject-workspace-packages` đặt riêng cho lệnh đó.
- Bad, because chưa có gói instrumentation nào của OpenTelemetry cho client này (`@opentelemetry/instrumentation-confluent-kafka-javascript` không tồn tại trên npm; `instrumentation-kafkajs` chỉ dành cho `kafkajs`). Task 20 phải tự đọc `traceparent` từ header và tự tạo span.

### Confirmation

`services/notification/test/notification-service.spec.ts` chạy với Kafka, schema registry và MongoDB thật. `newConsumerGroupStartsFromEarliest_IT22`, `offsetIsCommittedOnlyAfterStore`, `slowSchemaRegistryIsRetriedNotSkipped`, `unusableRegistryAnswerIsRetriedNotSkipped` và `malformedMessageDoesNotBlockThePartition` kiểm từng yếu tố ở trên. Kết quả ở `changes/stage-1/units/13-notification-consumer.md`.

## Pros and Cons of the Options

### KafkaJS

- Good, because thuần JavaScript: không file nhị phân, chạy được trên mọi hệ điều hành.
- Good, because NestJS có sẵn transporter, và OpenTelemetry có sẵn instrumentation.
- Bad, because không có bản phát hành từ 2023-02-27, commit cuối ở năm 2024, và ngày 2026-12-28 có 358 issue và 66 pull request đang mở. Một lỗi bảo mật hay một thay đổi giao thức của broker sẽ không có ai sửa.

### `@platformatic/kafka`

- Good, because thuần JavaScript và phát hành đều.
- Bad, because phần registry được tài liệu ghi là thử nghiệm, không theo semver.
- Bad, because tài liệu nêu kiểm tới Kafka 4.2.0, còn broker ở đây mới hơn.

## More Information

Đọc ngày 2026-12-28:

- Ngày phát hành: trang npm của từng gói; hoạt động của KafkaJS: <https://github.com/tulios/kafkajs>.
- Client của Confluent: <https://github.com/confluentinc/confluent-kafka-javascript>, các file `README.md`, `INTRODUCTION.md`, `MIGRATION.md` của bản 1.11.1.
- Chiến lược subject mặc định: hàm `configureSubjectNameStrategy` trong `dist/serde/serde.js` của `@confluentinc/schemaregistry` 1.11.0. Phân loại lỗi: `handleRequest` trong `dist/rest-service.js` và `dist/rest-error.js` của cùng gói. Bộ nhớ đệm: `getBySubjectAndId`, `getByGuid`, `clearCaches` trong `dist/schemaregistry-client.js`; README của gói không nói tới nó.
- Mã lỗi của registry: <https://docs.confluent.io/platform/current/schema-registry/develop/api.html>.
- Kafka trong NestJS: <https://docs.nestjs.com/microservices/kafka>, đọc bản nguồn `content/microservices/kafka.md` trong <https://github.com/nestjs/docs.nestjs.com>.
- `@platformatic/kafka`: <https://github.com/platformatic/kafka>.
- File nhị phân: `package.json` (mục `binary`, script `install`) của client 1.11.1; `lib/install.js` của `@mapbox/node-pre-gyp` 2.0.3; trang phát hành <https://github.com/confluentinc/confluent-kafka-javascript/releases/tag/v1.11.1>. `allowBuilds`: <https://pnpm.io/settings/build#allowbuilds>.
- `pnpm deploy`: <https://pnpm.io/cli/deploy> và `pnpm deploy --help`.
