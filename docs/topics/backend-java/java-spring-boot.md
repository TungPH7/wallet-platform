---
title: "Java và Spring Boot"
type: topic
group: backend-java
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Java springboot"
---

## Câu hỏi tự kiểm

1. Ứng dụng kết nối bằng một tài khoản, Flyway bằng tài khoản khác. Spring Boot cần những thuộc tính nào?
2. Migration dữ liệu mẫu luôn được đăng ký, kể cả khi dữ liệu mẫu tắt. Vì sao không chỉ đăng ký khi bật?
3. Bật dữ liệu mẫu trên cơ sở dữ liệu đã có thì điều gì xảy ra? Vì sao ứng dụng phải tự kiểm?
4. Sửa file dữ liệu mẫu có làm Flyway chạy lại migration không?
5. Vì sao `liveness` không kiểm cơ sở dữ liệu, còn `readiness` thì có?
6. Vì sao cần đặt giới hạn chờ kết nối của HikariCP để `readiness` có ích?
7. Kết nối đã đóng giữa giao dịch. Vì sao lỗi mà controller nhận có thể không phải lỗi đầu tiên?
8. Có hai `SecurityFilterChain`. Một yêu cầu đi qua cái nào?
9. Vì sao 401 không tự đi qua lớp `@RestControllerAdvice`?

## Spring Boot ở dự án này

Service Java đầu tiên là [wallet-ledger](../../../services/wallet-ledger/README.md). Phiên bản Java, Spring Boot và mọi thư viện mà Spring Boot quản lý đi theo một dòng trong [POM cha](../../../libs/java/platform-parent/pom.xml); `pom.xml` của service khai thư viện mà không ghi phiên bản.

Hai thư viện dùng chung:

| Artifact | Nội dung |
| --- | --- |
| [platform-support](../../../libs/java/platform-support/pom.xml) | `TenantDirectory` đọc file tenant; `ErrorCatalog` đọc danh mục mã lỗi; `YamlNode` đọc YAML và báo lỗi kèm đường dẫn file, tên trường |
| [test-support](../../../libs/java/test-support/pom.xml) | Image container, đường dẫn file trong repo, proxy làm chậm một phụ thuộc, Keycloak với hai tenant; chỉ cho test |

## Cấu hình

Mọi thiết lập nằm trong [application.yaml](../../../services/wallet-ledger/src/main/resources/application.yaml). Giá trị `${TÊN}` không có mặc định thì thiếu biến môi trường đó là ứng dụng không khởi động được.

Tên thuộc tính đổi thành tên biến môi trường bằng cách thay dấu chấm bằng `_`, bỏ dấu gạch nối, viết hoa: `walletplatform.sample-data.enabled` thành `WALLETPLATFORM_SAMPLEDATA_ENABLED`.

File tenant được đọc lúc khởi động. Thiếu file hay thiếu một trường thì ứng dụng dừng ngay, thay vì hỏng ở yêu cầu đầu tiên.

## Flyway

Spring Boot chạy Flyway trước khi các bean dùng cơ sở dữ liệu được tạo.

- **Tài khoản riêng**: đặt `spring.flyway.user` và `spring.flyway.password` là đủ để Flyway dùng kết nối của nó; địa chỉ không đặt thì lấy từ `spring.datasource.url`.
- **Migration SQL**: file `V<số>__<mô tả>.sql` trong `db/migration`.
- **Migration Java**: một bean cài `JavaMigration`. Kế thừa `BaseJavaMigration` thì số và mô tả lấy từ tên lớp, nên lớp tên [V3__sample_data](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/sampledata/V3__sample_data.java).

Flyway ghi mỗi migration đã chạy vào bảng `flyway_schema_history` và so bảng đó với danh sách migration của ứng dụng ở mỗi lần khởi động.

### Dữ liệu mẫu và cờ bật

Nếu migration dữ liệu mẫu chỉ được đăng ký khi cờ bật, Flyway phản ứng như sau (đã thử với bản đang khoá):

| Tình huống | Flyway làm gì |
| --- | --- |
| Đã chạy số 3, sau đó không còn đăng ký, chưa có số cao hơn | Bỏ qua |
| Như trên, và ứng dụng có thêm số 4 | Dừng: `Detected applied migration not resolved locally: 3` |
| Lịch sử có 2 và 4, sau đó đăng ký thêm số 3 | Dừng: `Detected resolved migration not applied to database: 3` |

Hai dòng cuối làm mọi lần đổi cờ hỏng khi có migration thứ tư. Vì vậy migration 3 **luôn được đăng ký, và không làm gì khi cờ tắt**. Kết quả của mỗi lần đổi cờ:

| Đổi | Kết quả |
| --- | --- |
| Bật rồi tắt | Khởi động bình thường, dữ liệu đã nạp ở lại |
| Bật, tắt, rồi bật lại | Khởi động bình thường, không nạp lần hai |
| Tắt rồi bật | Migration 3 đã được ghi là chạy xong nên không chạy nữa. [SampleDataCheck](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/sampledata/SampleDataCheck.java) thấy thiếu ví và dừng ứng dụng, kèm cách tạo lại cơ sở dữ liệu |

Migration Java mặc định không có checksum, nên sửa `sample-data.yaml` không làm Flyway báo lỗi hay chạy lại. Đổi dữ liệu mẫu cần cơ sở dữ liệu mới.

Migration chạy trong một giao dịch: hỏng giữa chừng thì không để lại ví nào.

## Kiểm khoẻ

Actuator có sẵn hai nhóm `liveness` và `readiness`, bật mặc định cả ngoài Kubernetes. Hai nhóm trả lời hai câu hỏi khác nhau:

- **`liveness`**: tiến trình có cần khởi động lại không? Nó không kiểm cơ sở dữ liệu, vì khởi động lại service không làm cơ sở dữ liệu sống lại.
- **`readiness`**: có gửi yêu cầu tới đây được không? Spring Boot không thêm kiểm nào của hệ thống ngoài vào nhóm này; dự án thêm `db`, vì sổ cái không có PostgreSQL thì không trả lời được gì.

HikariCP mặc định chờ một kết nối 30 giây. Với mặc định đó, `readiness` treo 30 giây rồi mới báo hỏng, lâu hơn giới hạn của nơi hỏi. Sổ cái dùng `walletplatform.database.socket-timeout`, mặc định 3 giây, cho cả việc này.

## Giới hạn thời gian của nguồn dữ liệu

[DatabaseConfiguration](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/database/DatabaseConfiguration.java) tự dựng nguồn dữ liệu thay cho Spring Boot, để đặt hai giới hạn trên mỗi kết nối: `statement_timeout` ở máy chủ và `socketTimeout` ở driver. Flyway không nhận chúng, vì Spring Boot dựng cho nó một nguồn dữ liệu riêng.

Khi kết nối đã đóng, Spring vẫn thử huỷ giao dịch và lỗi của việc huỷ thay chỗ lỗi đầu. Vì vậy sổ cái có `LedgerTransactionManager`. Lý do đầy đủ: [0030](../../architecture/09-decisions/0030-database-time-limits.md).

## Spring Security

Spring Security là một chuỗi filter chạy trước controller. [SecurityConfiguration](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/security/SecurityConfiguration.java) khai hai chuỗi; một yêu cầu chỉ đi qua chuỗi đầu tiên khớp với đường dẫn của nó:

| Chuỗi | Đường dẫn | Luật |
| --- | --- | --- |
| `actuator` | `/actuator/**` | Hai điểm kiểm khoẻ mở, còn lại trả 404 |
| `operations` | Mọi đường dẫn khác | Cần token |

Những chỗ mặc định không hợp với sổ cái:

- **Filter đọc token được thêm bằng tay**, không qua `oauth2ResourceServer()`. Cách đó luôn mở thêm trang `/.well-known/oauth-protected-resource`. Mặc định nó cũng biến lỗi khi gọi Keycloak thành 500, nhưng điều này sửa được. So sánh hai cách ở [0031](../../architecture/09-decisions/0031-access-token-checks.md).
- **404 và 405 cho người không có token** do `OperationFinder` chọn, bằng cách hỏi các `HandlerMapping` của Spring MVC. Nó chỉ chọn mã lỗi. Nếu dùng nó để quyết định cho qua hay không, một servlet hay một route mà nó không thấy sẽ mở cho mọi người.
- **`/error` phải được mở.** Spring Security kiểm cả lần chuyển tới `/error`; đóng nó thì lỗi của máy chủ web thành 401.
- **Chống CSRF, phiên và `/logout` đều tắt.** Mỗi yêu cầu tự mang token, không có cookie.
- **Lỗi trong filter không tới controller advice.** `Refusals` tự đưa lỗi cho `HandlerExceptionResolver`, nên 401 có cùng dạng với lỗi khác.

Token nào được nhận: [0031](../../architecture/09-decisions/0031-access-token-checks.md).

## Lỗi của API

Mọi ngoại lệ đi qua một lớp `@RestControllerAdvice`, [ProblemAdvice](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/web/ProblemAdvice.java). Lỗi xảy ra trước controller, ví dụ trong một filter, thì không qua đó: máy chủ web chuyển nó tới `/error`, và `ProblemErrorController` trả lời cùng một dạng.

Có yêu cầu sai tới mức Tomcat từ chối trước khi chọn được ứng dụng, ví dụ đường dẫn có `%zz` hay header quá dài. Chúng không tới `/error`; mặc định Tomcat trả một trang HTML. Tomcat cho thay lớp viết trang đó bằng thuộc tính `errorReportValveClass` của Host, và [ProblemReportValve](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/web/ProblemReportValve.java) dùng nó để trả cùng dạng lỗi.

Spring Boot bật sẵn hai phần đọc thân yêu cầu trước khi tìm controller: biểu mẫu nhiều phần (`multipart`) và biểu mẫu của `PUT`, `PATCH`, `DELETE`. Thân sai dạng khi đó thành lỗi 500. Sổ cái không nhận biểu mẫu nào nên tắt cả hai.

Dạng của lỗi: [REST API](../architecture/rest-api.md).

## Nguồn

Đọc ngày 2026-12-26:

- Spring Security 7.2.0, đọc ngày 2026-12-27: chuỗi filter, <https://docs.spring.io/spring-security/reference/servlet/architecture.html>; luật theo đường dẫn và lần chuyển `ERROR`, <https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html>; CSRF, <https://docs.spring.io/spring-security/reference/features/exploits/csrf.html>. Trang `oauth-protected-resource` và lỗi 500 đọc từ mã `OAuth2ResourceServerConfigurer`, `BearerTokenAuthenticationFilter`.
- Thuộc tính `errorReportValveClass`: <https://tomcat.apache.org/tomcat-11.0-doc/config/host.html>, đọc ngày 2026-12-27.
- `spring.servlet.multipart.enabled`, `spring.mvc.formcontent.filter.enabled`, mặc định đều bật: <https://docs.spring.io/spring-boot/appendix/application-properties/index.html>, đọc ngày 2026-12-27.
- Problem Details và `ResponseEntityExceptionHandler`: <https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html>.
- Flyway trong Spring Boot 4.2.0: <https://docs.spring.io/spring-boot/how-to/data-initialization.html>.
- Kiểm khoẻ: <https://docs.spring.io/spring-boot/reference/actuator/endpoints.html>, mục "Kubernetes Probes".
- Migration Java, checksum: <https://documentation.red-gate.com/fd/java-based-migrations-273973387.html>.
- Việc so lịch sử khi đổi cờ: tài liệu đã đọc không nói đủ; đọc từ mã `MigrationInfoImpl.validate` của `flyway-core` 12.11.0 và đã thử với PostgreSQL thật.
