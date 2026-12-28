---
title: "Integration test"
type: topic
group: testing
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Integration Tests"
---

## Câu hỏi tự kiểm

1. Vì sao test lược đồ dùng PostgreSQL thật, không dùng cơ sở dữ liệu trong bộ nhớ?
2. Vì sao test dùng chính script tạo role của lát thay vì tự tạo role?
3. Các test dùng chung một container. Làm sao test này không làm sai kết quả của test kia?
4. `@ServiceConnection` tự nối container vào Spring Boot. Vì sao ở sổ cái không dùng được?
5. Test bị ngắt giữa chừng thì ai xoá container?
6. Một test qua chưa chứng minh nó bắt được lỗi. Kiểm điều đó bằng cách nào?
7. Token hỏng của Keycloak thật và token tự ký trong test: mỗi loại chứng minh được điều gì mà loại kia không?
8. Làm chậm câu trả lời thay vì chặn yêu cầu cho phép thử tình huống nào của `COMMIT`?

## Integration test ở dự án này

Integration test chạy mã cùng phụ thuộc thật của nó. Dự án dùng Testcontainers để bật phụ thuộc trong container cho từng lần chạy test, bằng Java và TypeScript.

| Thứ | Ở đâu |
| --- | --- |
| Test của sổ cái | [LedgerSchemaTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/schema/LedgerSchemaTest.java), [SampleDataTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/schema/SampleDataTest.java), [LedgerPostingServiceTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/posting/LedgerPostingServiceTest.java), [HealthEndpointsTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/health/HealthEndpointsTest.java) |
| Bật PostgreSQL và ứng dụng | [LedgerPostgres](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/LedgerPostgres.java), [LedgerDatabase](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/LedgerDatabase.java) |
| Image cho test Java | [ContainerImages](../../../libs/java/test-support/src/main/java/dev/walletplatform/testsupport/ContainerImages.java) |
| Kafka với topic của lát | [LedgerKafka](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/LedgerKafka.java); dùng ở [OutboxRelayTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/OutboxRelayTest.java), [EventDeliveryTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/EventDeliveryTest.java) |
| Schema registry, dùng Kafka ở trên | [LedgerSchemaRegistry](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/LedgerSchemaRegistry.java); dùng ở [SchemaCompatibilityTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/registry/SchemaCompatibilityTest.java), [RegistryRelayTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/registry/RegistryRelayTest.java) |
| Keycloak với hai tenant, cho test Java | [TwoTenantKeycloak](../../../libs/java/test-support/src/main/java/dev/walletplatform/testsupport/TwoTenantKeycloak.java); dùng ở [LedgerSecurityTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/security/LedgerSecurityTest.java) |
| Test của service thông báo, bằng TypeScript | [notification-service.spec.ts](../../../services/notification/test/notification-service.spec.ts), môi trường ở [environment.ts](../../../services/notification/test/environment.ts) |
| Test Keycloak bằng TypeScript | [two-tenant-keycloak.ts](../../../libs/ts/test-support/src/two-tenant-keycloak.ts); dùng ở [notifications-api.spec.ts](../../../services/notification/test/notifications-api.spec.ts) |

## Giống môi trường thật tới đâu

Test chỉ có giá trị khi thứ nó chạy giống thứ được triển khai:

- **Cùng image**: tên image kèm digest đọc từ `deploy/versions.env`. Không test nào tự ghi nhãn.
- **Cùng script tạo role**: `02-ledger.sh` được chép vào container. Test tự tạo role thì có thể cấp thừa quyền mà không ai biết.
- **Cùng script tạo topic**: `create-topics.sh` chạy trong container Kafka của test.
- **Cùng script đăng ký lược đồ**: `register-schemas.sh` chạy trong container schema registry của test.
- **Cùng đường khởi động**: test bật chính `LedgerApplication`, nên Flyway chạy qua cấu hình thật với hai tài khoản.

Lỗi về quyền, trigger, khoá duy nhất là hành vi của PostgreSQL. Test trên một cơ sở dữ liệu khác không chứng minh được PostgreSQL xử như vậy.

## Cô lập giữa các test

Bật một container cho mỗi test thì tốn thời gian và bộ nhớ. Vì vậy các lớp test về dữ liệu dùng chung một container:

- Test cần lịch sử Flyway riêng thì gọi `newDatabase()`: một bản sao của database `ledger` còn trống.
- Test lược đồ và test ghi bút toán: mỗi lớp một database, mỗi test có mã tenant ngẫu nhiên của mình.
- Test kiểm khoẻ phải dừng PostgreSQL, nên có container riêng.

`@ServiceConnection` của Spring Boot lấy một tài khoản từ container cho cả ứng dụng lẫn Flyway. Sổ cái cần hai tài khoản, nên `LedgerDatabase` truyền địa chỉ và mật khẩu bằng tham số khởi động.

## Test chạy đồng thời

[LedgerPostingConcurrencyTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/posting/LedgerPostingConcurrencyTest.java) kiểm nhiều lệnh ghi cùng một ví. Test loại này dễ kiểm ít hơn vẻ ngoài của nó: với bể 10 kết nối, nhiều nhất 10 lệnh tranh chấp cùng lúc, dù test có 20 hay 100 luồng.

- **Mọi lệnh có kết nối trước khi bắt đầu.** Mỗi luồng mở giao dịch, việc này lấy một kết nối, rồi chờ ở một `CyclicBarrier`. Thiếu một kết nối thì rào không mở và test hỏng.
- **Bể kết nối của test lớn hơn mặc định**, và container cho phép 200 kết nối. Cấu hình của ứng dụng không đổi.
- **Không dùng khoảng nghỉ để canh thời điểm.** Test cần "lệnh hai đang chờ khoá" thì hỏi `pg_stat_activity` tới khi thấy điều đó.
- **Mọi lần chờ có giới hạn.** Quá giới hạn là test hỏng, không phải một kết quả.

## Phụ thuộc chậm

Container chạy trên cùng máy nên luôn trả lời nhanh. Để thử lúc chậm, [LatencyProxy](../../../libs/java/test-support/src/main/java/dev/walletplatform/testsupport/LatencyProxy.java) bật Toxiproxy giữa service và phụ thuộc:

| Lệnh | Tác dụng |
| --- | --- |
| `delayAnswers` | Mọi câu trả lời tới muộn, kể cả trên kết nối đang mở. Yêu cầu vẫn tới phụ thuộc ngay |
| `disconnect` | Đóng mọi kết nối, không nhận kết nối mới |
| `reset` | Trở lại bình thường |

[DatabaseLimitsTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/database/DatabaseLimitsTest.java) dùng nó ở ba tình huống: kết nối vừa dùng xong, kết nối đã nghỉ, và đúng lúc `COMMIT`. Mỗi tình huống báo lỗi bằng một đường khác nhau trong driver và bể kết nối, nên thử một tình huống không chứng minh được hai cái còn lại.

Test đo thời gian gọi trước vài yêu cầu để nạp lớp, rồi mới đo.

Kafka còn được thử bằng cách dừng và tạm dừng chính container của nó; hai cách cho hai lỗi khác nhau, xem trang [Apache Kafka](../messaging/kafka.md).

Test của `services/notification` làm như vậy bằng TypeScript, điều khiển Toxiproxy qua HTTP. Proxy còn giải quyết một việc khác: container bật lại nhận cổng mới trên máy, còn cổng của proxy giữ nguyên.

## Mã thoát của tiến trình

Khi hết số lần thử, bên nghe phải kết thúc tiến trình với mã khác 0. Mã thoát thuộc về tiến trình, nên `consumerStopsWithoutCommitWhenRetriesAreExhausted` chạy bản đã build (`dist/main.js`) như container chạy nó. Độ phủ không thấy tiến trình con, nên `main.ts` bị tính là chưa có test; vì vậy nó chỉ có vài dòng.

## Token trong test

Test về đăng nhập dùng token của Keycloak thật, từ chính hai file realm của lát. Realm khai thiếu audience hay sai issuer thì test hỏng.

Keycloak không cấp được mọi loại token hỏng: không có token thiếu `sub`, ký bằng thuật toán khác, hay mang khoá bịa. [FakeIssuer](../../../libs/java/test-support/src/main/java/dev/walletplatform/testsupport/FakeIssuer.java) là một nơi cấp token giả trong tiến trình test: nó ký bất cứ thứ gì, và đếm mọi lời gọi tới nó. Nhờ bộ đếm, test chứng minh được cả điều **không** xảy ra, ví dụ issuer lạ không gây lời gọi nào. Bản TypeScript là [fake-issuer.ts](../../../services/notification/test/fake-issuer.ts), và chạy cùng các trường hợp.

Các test khác của API không cần Keycloak. Chúng đặt người gọi bằng một filter chỉ có trong mã test.

## Container dọn dẹp

Testcontainers bật thêm container Ryuk. Nó giữ một kết nối tới tiến trình test và xoá mọi container của lần chạy khi kết nối đó đứt, kể cả khi tiến trình bị ngắt.

Thư viện Java ghi sẵn nhãn của Ryuk, không kèm digest. Lớp [PinnedCleanupImage](../../../libs/java/test-support/src/main/java/dev/walletplatform/testsupport/PinnedCleanupImage.java) thay nó bằng `RYUK_IMAGE` của `deploy/versions.env`; Testcontainers tự tìm lớp này khi `test-support` có trong classpath của test.

## Kiểm chính test

Phá mã một chỗ rồi chạy lại: test canh chỗ đó phải hỏng. Đơn vị 06a làm vậy với bốn chỗ: quyền của `ledger_app`, trigger, phép kiểm dữ liệu mẫu lúc khởi động, và `db` trong nhóm `readiness`.

## Nguồn

Đọc ngày 2026-12-26:

- Testcontainers với Spring Boot 4.2.0: <https://docs.spring.io/spring-boot/reference/testing/testcontainers.html>.
- Thay tên image: <https://java.testcontainers.org/features/image_name_substitution/>.
- Toxiproxy với Testcontainers: <https://java.testcontainers.org/modules/toxiproxy/>.
- Thiết lập và Ryuk: <https://java.testcontainers.org/features/configuration/>. Tên image ghi sẵn và thứ tự áp dụng đọc từ mã `RyukContainer`, `ImageNameSubstitutor` của Testcontainers 2.0.5.
