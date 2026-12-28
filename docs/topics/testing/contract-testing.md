---
title: "Contract test"
type: topic
group: testing
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Contract Tests"
---

## Câu hỏi tự kiểm

1. `buf breaking` đã chặn việc xoá một trường khỏi lược đồ. Vì sao vẫn cần contract test?
2. Vì sao bên nghe viết hợp đồng, không phải bên phát?
3. Bên nghe không đọc `transfer_id`. Hợp đồng có nên nhắc tới trường đó không?
4. Trong proto3, một trường chuỗi bị bỏ trống trông thế nào trên message? Điều đó ảnh hưởng gì tới cách viết hợp đồng?
5. Vì sao message mẫu phải đi qua hàm xử lý thật của bên nghe, và message của bên phát phải do mapper thật tạo?
6. Thiếu file hợp đồng thì test bên phát nên hỏng hay nên bỏ qua?
7. Vì sao bước contract test đứng trước bước chạy test của các service?
8. Contract test ở đây không chứng minh được điều gì về Kafka và schema registry?

## Contract test là gì

Hai service trao đổi qua một message. Contract test kiểm mỗi bên với cùng một **file hợp đồng**, không cần bật cả hai bên và không cần Kafka:

1. Bên nghe ghi trong test những gì nó cần ở message. Chạy test thì sinh ra file hợp đồng.
2. Bên phát tạo một message bằng mã thật, rồi so message đó với file hợp đồng.

Bên nghe viết hợp đồng, vì chỉ nó biết mình đọc gì. Bên phát được tự do đổi mọi thứ mà không bên nghe nào cần.

## Ba lớp kiểm một sự kiện

| Công cụ | Trả lời câu hỏi | Không thấy |
| --- | --- | --- |
| `buf breaking` | File `.proto` mới có phá lược đồ cũ không | Lược đồ giữ nguyên nhưng mã quên gán một trường |
| Schema registry | Lược đồ sắp đăng ký có tương thích với các bản đã đăng ký không | Như trên |
| Pact | Message mà bên phát **thật sự tạo ra** có đủ thứ bên nghe cần không | Đường đi qua Kafka và registry |

Ví dụ: mapper của bên phát bỏ dòng gán `recipient_subject`. File `.proto` không đổi nên hai công cụ đầu vẫn đạt. Service thông báo thì từ chối mọi sự kiện, vì không biết gửi cho ai. Pact bắt lỗi này và nêu tên trường.

## Contract test ở dự án này

| Thứ | Ở đâu |
| --- | --- |
| Test bên nghe, sinh hợp đồng | [transfer-completed.consumer.pact.spec.ts](../../../services/notification/test/contract/transfer-completed.consumer.pact.spec.ts) |
| Test bên phát, xác minh | [TransferCompletedProviderPactTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/contract/TransferCompletedProviderPactTest.java) |
| Mã thật được kiểm | [TransferEventsConsumer](../../../services/notification/src/transfer-events/transfer-events.consumer.ts), [TransferCompletedMapper](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/TransferCompletedMapper.java) |
| Target Nx | `pact-generate` của `notification`, `pact-verify` của `dev.walletplatform:wallet-ledger` |

File hợp đồng nằm ở `services/notification/pacts/`. Nó là đầu ra của build nên git bỏ qua. `pact-verify` phụ thuộc `pact-generate`, nên hợp đồng luôn được sinh lại từ mã đang có. Pact Broker, nơi giữ hợp đồng giữa nhiều repo, vào từ chặng 3 ([0010](../../architecture/09-decisions/0010-load-and-contract-testing-tools.md)).

### Hợp đồng chỉ nêu thứ bên nghe đọc

Hợp đồng có bảy trường: `event_id`, `tenant_id`, `recipient_subject`, `amount`, `currency`, `from_wallet_number`, `occurred_at`. Ba trường còn lại của sự kiện không có mặt. Nêu cả chúng thì bên phát bị giữ lại vì một điều không ai cần.

Mỗi trường được so theo dạng, không theo giá trị mẫu. Ba mã phải khớp `.+`, tức là không rỗng.

### Trường bị bỏ trống trong proto3

Proto3 không ghi lên message một trường đang mang giá trị mặc định. Người nhận đọc được chuỗi rỗng hoặc số 0, không phân biệt được với "quên gán". Vì vậy "có trường này" không kiểm được gì; hợp đồng phải đòi giá trị khác mặc định:

- Chuỗi: biểu thức `.+`.
- `amount`: `^[1-9][0-9]*$`. Pact tìm biểu thức ở bất kỳ đâu trong giá trị, nên thiếu `^` và `$` thì số âm cũng khớp.
- `occurred_at` là một message lồng: hợp đồng đòi `seconds` lớn hơn 0.

### Mã thật ở cả hai đầu

Test bên nghe giải mã message mẫu, đưa vào `TransferEventsConsumer.handleEvent`, và so thông báo được lưu. Nếu service bắt đầu cần thêm một trường mà hợp đồng chưa có, message mẫu thiếu trường đó và test bên nghe hỏng. Một hàm viết riêng cho test không làm được việc này.

Bên phát lấy message từ `TransferCompletedMapper`. Message dựng tay trong test chỉ chứng minh người viết test biết hợp đồng.

### Khi nào chạy

- Test bên phát mang nhãn JUnit `pact-provider`. `mvn verify` và target `test` loại nhãn này, vì hai lệnh đó phải chạy được khi chưa có file hợp đồng. Profile Maven `pact-provider` chỉ chạy nhãn này.
- Target `test` của `notification` không chạy test sinh hợp đồng, vì test này cần plugin Protobuf mà Pact tải về.
- Thiếu file hợp đồng thì `pact-verify` hỏng. Bỏ qua sẽ biến một lỗi cấu hình thành màu xanh.
- `check.sh` chạy `pact-verify` trước test của các service. Script dừng ở lỗi đầu tiên, nên lỗi hợp đồng được báo bằng tên trường, không phải bằng một test tích hợp hỏng vì nó.

## Điều contract test không chứng minh

- Message tới được Kafka, đúng topic và đúng khoá.
- Phần đầu mà schema registry thêm vào message, và việc bên nghe đọc nó.

Hai điều này do [integration test](integration-testing.md) kiểm, ở `RegistryRelayTest` và `notification-service.spec.ts`.

## Nguồn

Đọc ngày 2026-12-28:

- Pact cho message: <https://docs.pact.io/university/message-pact-async/step2>.
- Plugin Protobuf, message lồng và biểu thức so khớp: <https://github.com/pact-foundation/pact-protobuf-plugin>, <https://github.com/pact-foundation/pact-plugins/blob/main/docs/matching-rule-definition-expressions.md>.
- Trường vắng mặt được so theo giá trị mặc định: mã nguồn plugin 0.8.1, `src/matching.rs`.
- Chọn test theo nhãn: <https://maven.apache.org/surefire/maven-surefire-plugin/examples/junit-platform.html>.
