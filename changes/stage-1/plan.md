# Chặng 1 (một luồng xuyên suốt) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Một người dùng ví của một tenant đăng nhập, chuyển tiền cho người dùng khác cùng tenant, và người nhận thấy thông báo; luồng đó chạy trên máy bằng một lệnh, chạy trên K8s trên máy bằng Helm, chạy một lần trên AWS rồi được huỷ sạch, có test ở mọi tầng và một trace liền từ trình duyệt tới service thông báo.

**Architecture:** Ứng dụng ví Next.js giữ phiên đăng nhập ở phía server và gọi cổng API (Spring Cloud Gateway); cổng xác thực token, đối chiếu tenant của tên miền con với issuer của token, rồi chuyển REST tới service ví và sổ cái (Spring Boot, PostgreSQL) và service thông báo (NestJS, MongoDB). Sổ cái ghi bút toán kép và sự kiện vào bảng outbox trong cùng một giao dịch; một tiến trình chuyển tiếp đưa sự kiện Protobuf ra Kafka; service thông báo nghe, khử trùng và lưu. Mọi thành phần phát trace, metric, log qua OpenTelemetry về Tempo, Prometheus, Loki.

**Tech Stack:** Java (Amazon Corretto 25), Spring Boot, Spring Cloud Gateway, Spring Security, PostgreSQL, Flyway, Testcontainers, Kafka, Protobuf và buf, Confluent Schema Registry, Pact, NestJS, MongoDB, Next.js, Playwright, Keycloak, OpenTelemetry, Grafana Alloy, Tempo, Loki, Prometheus, Grafana, Docker Compose, Helm, k3d và k3s, Traefik (Gateway API), Trivy, Terraform, AWS (EC2, EBS, Elastic IP, VPC, Route 53, ECR, Systems Manager, Lambda, Budgets). Phiên bản của từng thứ được tra và khoá ở task đầu tiên dùng nó; các phiên bản đã tra ngày 2026-12-12 nằm trong các trang quyết định 0018 đến 0024.

**Spec:** `changes/00-overall/design.md` (mục 12.2 là phạm vi; mục 6, 7, 10, 11.3 là ràng buộc), `docs/features/prd.md` (tiêu chí IT-01 đến IT-28), và các trang quyết định `docs/architecture/09-decisions/0018` đến `0024`.

## Trạng thái của kế hoạch này

Kế hoạch này đã được soát độc lập ở đơn vị 12 và 13 của chặng 0. Nó được thực hiện theo trang quyết định `docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md` (chủ dự án quyết ngày 2026-12-26): không chờ chủ dự án duyệt kế hoạch, review chặng 0 hay nhận các trang quyết định. Các task làm lần lượt theo số, không song song; task đã tách mang hậu tố chữ (`5a` rồi `5b`) và là hai đơn vị review riêng. Khi chặng 1 đã xây thì agent dừng, và chặng 2 chỉ bắt đầu khi chủ dự án nói làm tiếp (Task 30, Task 31).

Cổng còn lại là chỗ trống ổ đĩa của thiết kế mục 3. Lần đo ngày 2026-12-26 đạt cả hai ngưỡng (`changes/stage-0/stage-record.md`, mục "Chỗ trống ổ đĩa"); Task 1 Step 2 đo lại.

Đơn vị 00 (`changes/stage-1/units/00-plan-preflight.md`) đã quét kế hoạch trước khi giao Task 1 và sửa các chỗ mâu thuẫn giữa task. Thứ tự làm: 1, 2, 3, 4, 5a, 5b, 6a, 6b, 7 đến 15, 16a, 16b, 17 đến 22, 23a, 23b, 24, 25, 26, 27a, 27b, 28, 29, 30, 31.

**Khi đầu vào của chủ dự án tới muộn.** Task 26, 27a, 27b, 28 cần người dùng IAM (yêu cầu thứ nhất, gửi ngay khi Task 18 đã merge) và bản ghi NS (yêu cầu thứ hai, gửi khi Task 27a đã áp vùng Route 53). Nếu lúc Task 25 đã merge mà đầu vào còn thiếu, phiên điều phối cho làm trước các phần của Task 29 không cần bằng chứng AWS (Step 1, 2, 3, 5 của nó) và ghi thứ tự đã đổi vào bản ghi chặng; Step 4 của Task 29 luôn làm sau Task 28. Không task nào nhận một bằng chứng AWS chưa chạy. Bản ghi chặng do Task 30 tạo; điều phải ghi vào đó trước lúc ấy thì ghi ở bản ghi của đơn vị đang làm, và Task 30 Step 2 gom lại.

Các tiêu đề "Tuần 2" đến "Tuần 5" dưới đây chỉ cho biết thứ tự và nhóm task, không phải lịch (thiết kế mục 11.1).

Kế hoạch viết theo phương án đề xuất của các trang 0018 đến 0024, là các trang còn ở trạng thái `proposed`. Bảng dưới là cái giá khi chủ dự án bác một trang về sau: những task phải làm lại.

| Trang | Kế hoạch giả định | Nếu chủ dự án bác |
| --- | --- | --- |
| 0018 | Mỗi tenant một realm Keycloak; tenant của token suy ra từ issuer | Viết lại Task 5a, 5b, 9, 12, phần `TenantDirectory.byIssuer` của Task 6a, phần xác thực của Task 14, và phần issuer cùng route `/realms/<id>` của Task 23a |
| 0019 | Phía server của Next.js làm OAuth client | Viết lại Task 16a, 16b, 17, phần trình duyệt của Task 20 và các kiểm tra phiên ở Task 19 |
| 0020 | Sự kiện Protobuf; Confluent Schema Registry chạy từ chặng 1 | Định dạng: viết lại Task 2, 3, 10, 13, 15. Registry lùi sang chặng 3: bỏ Task 11, deserializer có registry cùng test `slowSchemaRegistryIsRetriedNotSkipped` của Task 13, và phần registry của Task 23b; Task 10 dùng `PlainProtobufTransferEventSerializer` |
| 0021 | k3d trên máy, k3s trên EC2 | Viết lại Task 24, 27b |
| 0022 | Traefik có sẵn trong k3s làm lớp biên Gateway API | Viết lại phần lớp biên của Task 23a, 24, 28 và phần TLS của Task 27b |
| 0023 | Terraform | Đổi công cụ ở Task 26, 27a, 27b, 28 |
| 0024 | Máy t3a.xlarge ở Singapore, chế độ tín dụng CPU `standard`; địa chỉ IPv4 công khai trả lại cuối mỗi buổi. Điều sau là đề xuất khác thiết kế mục 7.2; kế hoạch xây theo đề xuất, chủ dự án nhận hoặc bác khi review | Bác loại máy: đổi biến loại máy ở Task 27b và bảng chi phí ở Task 18. Chủ dự án chọn giữ một địa chỉ cả tháng như thiết kế mục 7.2: Task 27a đặt Elastic IP vào `infra/aws/permanent/` với nhãn `lifecycle = permanent`, `leftovers` chấp nhận đúng một địa chỉ, Task 18 tính lại bảng chi phí với khoản 3,60 USD mỗi tháng, và Task 28 bỏ bước đo thời gian trỏ lại bản ghi DNS |

## Lựa chọn của người viết kế hoạch, cần chủ dự án soát

Thiết kế và PRD để mở các điều dưới đây (PRD mục "Thiết kế chưa quyết"). Kế hoạch chọn một phương án cho mỗi điều để viết được test. Task 1 ghi cả 22 điều thành trang quyết định 0025, trạng thái `proposed`. Các task sau xây theo trang đó mà không chờ chủ dự án nhận (0027); chủ dự án bác hay sửa một điểm về sau thì các task dùng điểm đó được làm lại.

1. **Tiền:** chặng 1 chỉ có một đơn vị tiền, VND, không có phần thập phân. Số tiền là số nguyên đồng. Một lệnh chuyển hợp lệ khi số tiền từ 1 tới 9.007.199.254.740.991 (2^53 − 1), là số nguyên lớn nhất mà bên dùng JavaScript (service thông báo, giao diện) đọc từ JSON không mất chính xác. Số dư của một ví người dùng cũng không vượt mức đó; lệnh làm ví nhận vượt mức bị từ chối với mã lỗi `BALANCE_LIMIT_EXCEEDED`. Cơ sở dữ liệu và message Protobuf dùng số nguyên 64 bit. Không có phí. Không có hạn mức nghiệp vụ ở chặng 1 (thiết kế mục 12.2 xếp hạn mức vào "chưa làm"); giới hạn trên đây là giới hạn kỹ thuật của kiểu số.
2. **Tài khoản sổ cái:** mỗi tenant có một tài khoản hệ thống loại `SYSTEM_TEST_FUNDS`, là loại duy nhất được phép âm; ví người dùng (`USER_WALLET`) không được âm.
3. **Ví và số dư mở đầu:** mỗi người dùng nạp sẵn có một ví. Số dư mở đầu được ghi bằng một giao dịch loại `OPENING`: ghi nợ `SYSTEM_TEST_FUNDS`, ghi có ví người dùng. Số tiền mở đầu là giá trị của file dữ liệu mẫu (1.000.000 đồng và 200.000 đồng), không nằm trong mã.
4. **Tenant và người dùng mẫu:** tenant `alpha`, hai người dùng `an` và `binh`, email dưới tên miền `.test`. Tên không trùng ngân hàng hay ví thật nào (thiết kế mục 2.3 điểm 3). Mật khẩu của người dùng mẫu và mọi bí mật khác không nằm trong repo: script bật lát sinh ngẫu nhiên ở lần chạy đầu và lưu vào một file bị git bỏ qua (mục "Bí mật" của "Hợp đồng dùng chung giữa các task").
5. **Tenant thứ hai** (`beta`) chỉ là dữ liệu của test tích hợp và E2E; lát hằng ngày nạp một tenant.
6. **Người nhận** được chỉ định bằng số ví (`walletNumber`), một chuỗi 10 chữ số duy nhất trong tenant.
7. **Khoá chống trùng:** header `Idempotency-Key`, bắt buộc, 1 đến 64 ký tự thuộc `[A-Za-z0-9_-]`. Duy nhất theo bộ (tenant, người gọi, khoá). Chỉ lệnh đã ghi mới giữ khoá. Lệnh bị từ chối, hoặc gặp lỗi mà chưa được ghi, thì không giữ khoá: gửi lại cùng khoá thì lệnh được xét lại từ đầu, kể cả khi nội dung đã đổi. Lỗi đúng lúc commit có thể để lại một lệnh đã ghi: khi đó khoá được giữ, và lần gửi lại nhận kết quả đã lưu. Lần gửi đồng thời đang chờ một lần đầu bị từ chối cũng được xét lại như vậy. Khi lần đầu đã được ghi, gửi lại cùng khoá và cùng nội dung: trả lại kết quả của lần đầu với mã 200 và header `Idempotent-Replayed: true` (lần đầu trả 201). Cùng khoá với một lệnh đã ghi mà khác nội dung: 422, mã lỗi `IDEMPOTENCY_KEY_REUSED`. Thiếu khoá: 400, mã lỗi `IDEMPOTENCY_KEY_REQUIRED`.
8. **Chuyển tới chính ví của mình** bị từ chối: 422, mã lỗi `SAME_WALLET`.
9. **Ví nhận ở tenant khác hoặc không tồn tại** cho cùng một câu trả lời: 404, mã lỗi `WALLET_NOT_FOUND`, để không lộ ví của tenant khác có tồn tại hay không.
10. **Thông báo:** chỉ người nhận có thông báo. Service thông báo lưu loại thông báo và tham số (số tiền, số ví gửi), không lưu câu chữ; giao diện dựng câu theo ngôn ngữ đang chọn.
11. **Cô lập tenant trong cơ sở dữ liệu:** ở chặng 1 mọi bảng có cột `tenant_id`, mọi khoá duy nhất gồm `tenant_id` (trừ khoá chính và `outbox_event.event_id`, là UUID sinh ngẫu nhiên, không mang giá trị nghiệp vụ nào), mọi truy vấn lọc theo tenant và có test. Row-Level Security vào ở chặng 2, nơi thiết kế mục 11.1 ghi "cô lập tenant".
12. **Giới hạn thời gian và thử lại (thiết kế mục 6.6):** ở chặng 1 mọi lời gọi ra ngoài tiến trình (cổng tới service; service tới cơ sở dữ liệu, Kafka, Keycloak, schema registry; phía server của giao diện tới cổng, Keycloak và bộ thu trace) có giới hạn thời gian đặt bằng cấu hình, và mỗi chặng gọi có một test "phụ thuộc chậm thì trả lỗi có mã trong thời gian đã cấu hình". Thử lại chỉ có ở tiến trình chuyển tiếp outbox và ở bên nghe Kafka: tiến trình chuyển tiếp thử lại ở chu kỳ sau, chu kỳ là cấu hình và không có số lần tối đa; bên nghe có số lần thử và khoảng chờ là cấu hình, hết số lần thử thì dừng tiến trình mà không ghi nhận offset, để hệ điều phối bật lại nó. Hai giới hạn của điểm này, nêu rõ để chủ dự án xem:
    - **Message hỏng thì bỏ qua, phụ thuộc hỏng thì không.** Một message không giải mã được hoặc không qua kiểm tra nội dung sẽ không bao giờ thành công khi thử lại, nên bên nghe ghi log topic, partition và offset của nó, đếm nó trong một metric, rồi bỏ qua. Một message hỏng vì phụ thuộc không chạy (MongoDB, schema registry) thì không bao giờ bị bỏ qua. Topic chứa message hỏng (dead-letter) vào ở chặng 3.
    - **Hai chỗ khác thiết kế mục 6.6**, chủ dự án cần biết. Thứ nhất, ngắt mạch, và thử lại có giới hạn cho các lời gọi ngoài tiến trình chuyển tiếp và bên nghe, lùi sang chặng 3 cùng trang `circuit-breaker-retry-timeout`; ở chặng 1 các lời gọi đó chỉ có giới hạn thời gian. Thứ hai, tiến trình chuyển tiếp thử lại ở mọi chu kỳ mà không có số lần tối đa, vì một outbox phải giao được sự kiện sớm hay muộn: bỏ cuộc nghĩa là mất sự kiện của một lệnh chuyển đã ghi.
13. **Outbox:** tiến trình chuyển tiếp là một tác vụ định kỳ trong service ví và sổ cái. Mỗi lúc chỉ một tiến trình chuyển tiếp hoạt động (giữ một khoá của cơ sở dữ liệu); hàng được gửi theo một số thứ tự tăng dần; một lần gửi hỏng làm dừng cả lô, không gửi vượt lên trước. Công cụ đọc log thay đổi của cơ sở dữ liệu không dùng ở chặng 1.
14. **Contract test của sự kiện** trao file hợp đồng giữa bên nghe và bên phát qua bước build trong repo. Pact Broker vào khi có hợp đồng REST đầu tiên giữa hai service (chặng 3).
15. **Trang kiến thức `nginx`** (mỏng, đăng ký ở chặng 1): với lớp biên là Traefik (0022), chặng 1 không có chỗ nào dùng Nginx thật. Đề xuất: đổi `stage` của trang sang 4, nơi giao diện tĩnh được phát qua S3 và CloudFront và có thể so với Nginx trong cụm. Kế hoạch làm theo đề xuất. Nếu chủ dự án bác nó trước Task 30, Task 30 viết trang đó ở mức mỏng và ghi rõ chặng 1 không dùng Nginx ở đâu.
16. **Nhịp làm:** các task làm lần lượt, mỗi task một nhánh và một pull request, có test, vòng soát độc lập, CI và bản ghi đơn vị trước khi merge; task sau bắt đầu khi task trước đã merge, không chờ chủ dự án review. Không có giới hạn số đơn vị mỗi tuần. Một điểm dừng duy nhất: khi chặng 1 đã xây. Điểm này viết lại ngày 2026-12-26 theo 0027; giới hạn số đơn vị mỗi tuần và các điểm dừng theo nhóm task của bản trước đã rút. Mỗi đơn vị vẫn đủ nhỏ để review trong không quá 2 giờ (thiết kế mục 10.1).
17. **Trace "từ trình duyệt" (IT-23):** trình duyệt tự tạo span đầu tiên của lệnh chuyển và gửi nó về bộ thu qua một đường cùng tên miền của ứng dụng ví, để không mở bộ thu ra ngoài. Nếu bước tra ở Task 20 cho thấy cách này không làm được với phiên bản Next.js đang dùng: dừng và báo phiên điều phối, phiên điều phối quyết và ghi lại theo 0027 (mục "Dừng và báo" của Global Constraints); phương án khác là trace bắt đầu ở phía server của ứng dụng ví, một cách hiểu hẹp hơn của IT-23, nên quyết định đó cần một trang `proposed`.
18. **Registry cho image ở chặng 1:** CI đẩy image lên registry của GitHub. ECR chỉ nhận image bên trong một buổi dựng AWS, sau khi hàng rào chi phí của Task 26 đã có, và kho ECR có quy tắc vòng đời giới hạn số image giữ lại. Buổi dựng dùng lại đúng image mà CI đã dựng và quét, chép sang ECR; máy của agent không dựng image cho AWS. Lý do: không hành động nào trên AWS được xảy ra trước hàng rào chi phí (thiết kế mục 7.2), và mỗi lần merge đẩy bốn image thì tiền lưu trữ thường trực tăng dần.
19. **Lời gọi bên trong một môi trường:** không container hay pod nào phân giải tên máy của tenant. Phía server của ứng dụng ví gọi cổng ở một địa chỉ nội bộ là cấu hình (`WALLET_WEB_GATEWAY_URL`) và đặt header `Host` bằng `host` của tenant; cổng luôn nhận diện tenant từ `Host` (lớp biên giữ nguyên `Host` khi chuyển tiếp). Service tới Keycloak đi qua `issuerInternalUrl` của tenant, còn `iss` của token được so với `issuer` công khai. Chỉ trình duyệt và bộ chạy E2E dùng tên máy của tenant. Phương án khác là gọi cổng qua lớp biên bằng tên máy công khai; nó cần mọi container phân giải được tên máy công khai, điều khác nhau giữa Compose, k3d và AWS.
20. **Cookie phiên và chống CSRF (0019, RFC 10017 mục 6.1.3.3):** cookie phiên của ứng dụng ví có `HttpOnly`, `Secure`, `SameSite=Lax`; mọi Server Action và Route Handler đổi trạng thái chỉ nhận yêu cầu có `Origin` bằng đúng gốc của tenant (scheme, `host`, cổng), khác thì trả 403 và không gọi cổng. `Lax` là giá trị khởi đầu, chưa phải kết luận: lần quay lại từ trang đăng nhập của Keycloak là một điều hướng từ gốc khác, và Task 16a Step 1 tra xem `Lax` hay `Strict` giữ được phiên trong lần quay lại đó rồi quyết; kết quả tra khác thì sửa điểm này và test của nó. Gốc của tenant ghép từ ba phần: `host` lấy từ file tenant; scheme lấy từ `WALLET_WEB_PUBLIC_SCHEME` và cổng từ `WALLET_WEB_PUBLIC_PORT` (trống nghĩa là cổng mặc định của scheme), cả hai là cấu hình của ứng dụng ví. Lát Compose đặt hai biến trong mục `wallet-web` của `deploy/compose/services.yaml` (`http`, và `WALLET_WEB_PORT` của `deploy/versions.env`, vì lát Compose không có lớp biên: mỗi thành phần mở cổng riêng trên loopback); k3d và AWS nhận chúng từ giá trị Helm `global.publicScheme`, `global.publicPort` (`values-local.yaml`: `http` và cổng k3d mở ra máy; `values-aws.yaml`: `https`, cổng trống).
21. **Cấu hình tenant và dữ liệu mẫu, mỗi thứ một nguồn:** cấu hình tenant là một file YAML có một hình dạng (lược đồ `deploy/tenants/tenants.schema.json`), mỗi môi trường một file: `deploy/tenants/tenants.local.yaml` cho lát Compose, còn Helm dựng file cùng hình dạng từ `global.tenants[]` cho k3d và AWS; mọi tiến trình đọc file ở đường dẫn trong biến `WALLETPLATFORM_TENANTS_FILE`. Người dùng mẫu của lát (kể cả `id`, là `sub` của token) chỉ ghi ở `deploy/tenants/sample-data.yaml`, và chỉ có tenant `alpha`; dữ liệu hai tenant `alpha` và `beta` cho test nằm ở `test-fixtures/two-tenants/`; file realm không chứa người dùng, và `scripts/seed-identity.sh` tạo người dùng trong Keycloak từ file đó. Số dư mở đầu được nạp bằng một migration viết bằng Java của Flyway, đọc cùng file đó, chỉ chạy khi bật bằng cấu hình (thiết kế mục 6.1 ghi dữ liệu mẫu nạp "qua migration"). Nếu Task 6a tra thấy Flyway không chạy được migration như vậy: dừng và báo phiên điều phối, phiên điều phối quyết và ghi lại theo 0027 (mục "Dừng và báo" của Global Constraints); phương án khác là một bộ nạp chạy lúc khởi động ứng dụng, khác câu chữ của thiết kế mục 6.1, nên quyết định đó cần một trang `proposed`.
22. **Danh mục mã lỗi:** mọi mã lỗi của sổ cái, cổng, thông báo và giao diện nằm trong một file `contracts/errors/error-codes.yaml` (mã, mã trạng thái HTTP, câu chữ tiếng Việt và tiếng Anh); không service nào chép câu chữ của lỗi. Danh mục đầy đủ, cùng tập mã với dòng "Danh mục mã lỗi" của mục "Hợp đồng dùng chung giữa các task": 400 `INVALID_AMOUNT`, `INVALID_CURRENCY`, `UNSUPPORTED_CURRENCY`, `INVALID_WALLET_NUMBER`, `INVALID_NOTE`, `MALFORMED_BODY`, `INVALID_LIMIT`, `IDEMPOTENCY_KEY_REQUIRED`, `IDEMPOTENCY_KEY_INVALID`; 401 `UNAUTHENTICATED`; 403 `TENANT_MISMATCH`, `ORIGIN_NOT_ALLOWED`; 404 `NOT_FOUND`, `WALLET_NOT_FOUND`, `UNKNOWN_TENANT_HOST`; 405 `METHOD_NOT_ALLOWED`; 413 `PAYLOAD_TOO_LARGE`; 415 `UNSUPPORTED_MEDIA_TYPE`; 422 `INSUFFICIENT_FUNDS`, `SAME_WALLET`, `IDEMPOTENCY_KEY_REUSED`, `BALANCE_LIMIT_EXCEEDED`; 500 `INTERNAL_ERROR`; 503 `UPSTREAM_UNAVAILABLE`, `DEPENDENCY_TIMEOUT`; 504 `UPSTREAM_TIMEOUT`. Mã nào sinh ra ở điểm nào thì xem điểm 1, 7, 8, 9 và task tương ứng; thêm mã mới thì sửa cả điểm này lẫn bảng đó.

## Global Constraints

- Tài liệu và trao đổi bằng tiếng Việt có dấu; code, comment, tên file, tên thư mục, thông điệp commit bằng tiếng Anh.
- Mọi script chạy được cả trong Git Bash trên Windows 10 lẫn trên Linux của CI. Mọi lệnh công cụ chạy qua `mise exec -- <lệnh>`. `docker`, `git` và `gh` không do mise quản lý nên gọi thẳng.
- Tên project của Nx trong các lệnh của kế hoạch này là tên gợi nhớ. Tên thật lấy từ `mise exec -- pnpm nx show projects` (project Maven có dạng `dev.walletplatform:<artifactId>`, project Node lấy tên trong `package.json`); bản ghi đơn vị dán lệnh với tên thật. So sánh với nhánh chính dùng `origin/main` hoặc `NX_BASE`, không dùng `main` trần, vì bản checkout của CI không có nhánh đó.
- Chạy task Maven qua `pnpm nx` bằng tay trên Windows thì đặt `MAVEN_HOME` như dòng `MAVEN_HOME=` trong `scripts/check.sh` (CLAUDE.md, mục Lệnh); `check.sh` tự đặt biến này và dừng khi nó trống.
- Phiên bản chỉ ghi ở một nơi cho mỗi loại: công cụ dòng lệnh trong `mise.toml` và `mise.lock`; gói npm trong `package.json`, cài bằng `pnpm add -E <gói>@latest`, riêng công cụ npm mà cả gốc lẫn một gói workspace cùng khai thì trong mục `catalog` của `pnpm-workspace.yaml` (`package.json` ghi `catalog:`); công cụ đã có trong `catalog` thì thêm bằng `pnpm add -D <gói>@catalog:` (thư viện chạy thật thì bỏ `-D`), vì `@latest` bỏ qua `catalog` mà không báo; thư viện mà từ hai gói workspace trở lên cùng dùng cũng nằm trong `catalog`, để phiên bản chỉ ghi một lần; gói workspace có phụ thuộc npm riêng thì khai mọi công cụ npm mà script của nó gọi; thư viện Java và plugin Maven trong `libs/java/platform-parent/pom.xml`; image container trong `deploy/versions.env` kèm digest; provider Terraform trong file khoá của Terraform.
- Không mã nguồn, test hay chart nào ghi tên hoặc nhãn image container: test đọc tham chiếu image từ `deploy/versions.env` qua hàm dùng chung (dòng "Hàm hỗ trợ test" của "Hợp đồng dùng chung giữa các task"), và `scripts/check-no-hardcoded-values.sh` của Task 6b kiểm điều đó.
- Trước khi dùng một công cụ, thư viện, cờ lệnh hay giá: tra tài liệu chính thức hoặc chạy `--help`, ghi nguồn và ngày tra vào trang quyết định hoặc bản ghi đơn vị. Không viết theo trí nhớ. Điều chưa xác nhận được thì ghi là chưa xác nhận.
- Nói một bước là đạt thì dán lệnh đã chạy và kết quả vào bản ghi đơn vị; đầu ra có số đo của máy thì tóm thành kết quả so với ngưỡng (mục "Số đo của máy" dưới đây). Chưa chạy thì ghi là chưa chạy.
- Dừng và báo (0027): bước kiểm tra không cho kết quả mong đợi, hoặc một bước của kế hoạch ghi "dừng và báo", thì agent làm task dừng, ghi kết quả thật và báo phiên điều phối. Phiên điều phối quyết trong phạm vi thiết kế, ghi quyết định, lý do và cái giá nếu sai vào bản ghi đơn vị (lựa chọn đáng kể thì thêm một trang quyết định `proposed`), rồi cho làm tiếp; bản ghi chặng liệt kê các quyết định này. Không nới hay bỏ một kiểm tra, không lặng lẽ đổi công cụ. Các việc mà thiết kế mục 10.3 buộc hỏi chủ dự án (chi vượt trần, bốn điều cấm của sản phẩm, tài khoản đứng tên chủ dự án, thứ ngoài dự án, viết lại lịch sử git, đổi bảo vệ nhánh) thì vẫn dừng và hỏi chủ dự án.
- Không giá trị nào viết cứng trong mã: tên miền, địa chỉ issuer, cổng, tên topic, giới hạn thời gian, số tiền mẫu đều là cấu hình hoặc dữ liệu mẫu.
- Mọi chuỗi người dùng nhìn thấy (giao diện, lỗi của API) có tiếng Việt và tiếng Anh. Lỗi của API theo một định dạng chung, có trường `code` ổn định; test trích mã lỗi, không trích câu chữ.
- Mọi thay đổi mã có test viết trước (test hỏng, rồi mới viết mã). Test tích hợp dùng PostgreSQL, Kafka, MongoDB, Keycloak thật trong container.
- Độ phủ test là một cổng chất lượng (thiết kế mục 10.1): mỗi project có mã chạy thật đo độ phủ trong `check.sh` và hỏng khi dưới ngưỡng. Công cụ đo và ngưỡng chọn bằng một trang quyết định ở Task 6b (Java) và áp cho TypeScript ở Task 13; ngưỡng không được hạ để qua kiểm tra.
- Test trích số tiêu chí của PRD trong tên, dạng `_IT16`.
- Bằng chứng trong bản ghi đơn vị: tiêu đề `### Proof IT-NN` (có thể kèm môi trường trong ngoặc, ví dụ `### Proof IT-27 (AWS)`), theo sau là lệnh, kết quả và một dòng riêng đúng chữ `Kết quả: đạt`. Thiếu dòng đó thì tiêu đề không được tính là bằng chứng. Tiêu chí không chứng minh được ở một môi trường ghi dưới tiêu đề khác, `### Unproven IT-NN (<môi trường>)`, kèm lý do đã đo, được liệt kê trong bản ghi chặng và không tính là bằng chứng. `scripts/check-it-coverage.sh` của Task 29 đọc đúng các dạng này.
- Script điều phối viết bằng shell không có unit test, trừ các phần bảo vệ dữ liệu hoặc bảo vệ thứ của dự án khác: shellcheck (Task 4), lần chạy ghi trong bản ghi đơn vị và E2E trong CI kiểm chúng. Hiện có hai phần được test: `ensure_secrets`, và việc `slice.sh` ghim project Compose. Test nằm ở `scripts/test/`, chạy ở bước "shell: tests" của `check.sh`.
- Mọi lời gọi `docker compose` trong repo (script, mã test, bước CI) hoặc đi qua hàm chung của `scripts/slice.sh`, hoặc tự có cùng lớp bảo vệ: tên project của lát qua `--project-name`, một `--env-file` ghi rõ, và không thừa hưởng biến `COMPOSE_*` nào. Lý do: thiếu nó, lời gọi có thể tác động lên project Compose khác trên máy (vòng soát của Task 4). `scripts/test/slice.test.sh` chặn lời gọi ở file chưa có trong danh sách cho phép của nó; file được thêm vào đó phải kèm lý do.
- Task nào tạo một service hay ứng dụng thì tạo luôn `README.md` cạnh mã của nó (thiết kế mục 9.1): nó làm gì, cách chạy và chạy test, cấu trúc bên trong, biến cấu hình.
- Task nào sửa một file trong `contracts/openapi/` thì dán toàn bộ đầu ra của bước `oasdiff breaking` vào bản ghi đơn vị, kể cả các dòng `warning`. Bước này chặn cả mức `error` lẫn `warning` (chủ dự án quyết ngày 2026-12-26, đơn vị 03b). Cảnh báo có chủ ý thì thêm một dòng kèm lý do vào `contracts/openapi/oasdiff-warn-ignore.txt`, sau khi đã dán đầu ra; cách ghi ở `docs/how-to/run-checks.md`, mục "Cho qua một cảnh báo của oasdiff". Mức `error` không có cách cho qua.
- Bốn điều cấm của thiết kế mục 2.3: không tiền thật, không dữ liệu cá nhân thật, không mạo danh ngân hàng hay mạng chuyển mạch thật, mọi giao diện công khai ghi rõ là môi trường thử nghiệm.
- Không có bí mật trong repo. Mật khẩu, bí mật của client, khoá AWS nằm trong file bị git bỏ qua hoặc trong kho bí mật của cụm, sinh lúc chạy, theo mục "Bí mật" của "Hợp đồng dùng chung giữa các task". Không client nào trong một realm của `deploy/keycloak/realms/`, khi realm đó đang chạy, có cấp token bằng mật khẩu (direct access grant) bật, kể cả client mà Keycloak tự thêm lúc nhập; Task 5a kiểm điều này qua Admin API trên realm đang chạy, không chỉ trên file. Chỉ các client thử của `test-fixtures/two-tenants/`, nạp trong container của test, có nó. Realm `master` do Keycloak tự tạo, không thuộc `deploy/`: `seed-identity.sh` dùng tài khoản quản trị ở đó, và lớp biên không mở nó ra ngoài. Không bước nào của kế hoạch lấy token của người dùng ví bằng tay trên lát đang chạy.
- Không file nào chứa thông tin về chủ dự án: tên, kinh nghiệm, mục tiêu cá nhân, lịch làm việc, cấu hình máy, tài khoản. Tên miền của dự án, mã tài khoản AWS và địa chỉ email nhận cảnh báo là giá trị cấu hình nằm ngoài repo.
- Một lát chạy trong khoảng 8 GB bộ nhớ (thiết kế mục 3). Task nào thêm container vào lát thì đo bằng `docker stats` và ghi mức dùng của từng container cùng tổng của lát.
- Ổ đĩa: task nào tải image mới thì đo chỗ trống của ổ chứa dữ liệu Docker trước và sau, và dừng nếu dưới ngưỡng của thiết kế mục 3. Agent không dọn, không chuyển dữ liệu Docker.
- Số đo của máy trong file được theo dõi (chủ dự án quyết ngày 2026-12-12, điều 9 của mục "Chủ dự án cần quyết" trong `changes/stage-0/stage-record.md`): bản ghi đơn vị ghi mức dùng của chính lát và kết quả so với ngưỡng (đạt hay không đạt, kèm hướng khi điều đó quan trọng cho một quyết định, ví dụ dưới ngưỡng). Không bao giờ ghi vào file được theo dõi: tổng bộ nhớ của máy, cột giới hạn bộ nhớ của `docker stats`, dung lượng hay chỗ trống của ổ đĩa, và đường dẫn thật của thư mục công cụ (dùng chỗ giữ như `<tools-dir>`). Số giờ mỗi tuần của chủ dự án chỉ được viết là quỹ giờ mỗi tuần có hạn, giữ ngoài repo. Số đo mà chủ dự án có thể cần thì báo cho chủ dự án ngoài repo. Bước nào trong kế hoạch ghi "đo bộ nhớ" hay "đo ổ đĩa" là ghi theo đúng điều này: bộ nhớ là cột mức dùng của `docker stats --no-stream` (hoặc `kubectl top`) cho từng container và tổng của lát; ổ đĩa là kết quả so với ngưỡng của thiết kế mục 3.
- Mọi đầu ra dán vào file được theo dõi phải được che trước: mã tài khoản AWS, ARN, tên miền của dự án, địa chỉ email, địa chỉ IP công khai, đường dẫn thư mục người dùng. Thay bằng chỗ giữ như `<account-id>`.
- AWS: chỉ dùng tài khoản IAM quyền hẹp do chủ dự án tạo; vùng `ap-southeast-1`; toàn bộ hoá đơn tháng không quá 20 USD, vượt thì dừng và hỏi chủ dự án; không tài nguyên nào chạy sau khi buổi dựng kết thúc ngoài các khoản thường trực đã liệt kê ở 0024; phiên điều phối báo chủ dự án trước khi buổi dựng đầu tiên bắt đầu, và báo thời gian cùng chi phí thực tế sau mỗi buổi, không chờ duyệt. Không hành động nào tạo tài nguyên trên AWS xảy ra trước khi hàng rào chi phí của Task 26 đã được áp.
- Thông điệp commit theo Conventional Commits, không có dòng `Co-Authored-By` hay `Claude-Session`; mô tả pull request không nhắc tới công cụ AI nào.
- Mỗi task là một đơn vị review (`<NN>` của task đã tách có chữ, ví dụ `05a`): nhánh `stage-1/<NN>-<tên-ngắn>`, một pull request, một bản ghi `changes/stage-1/units/<NN>-<tên-ngắn>.md` từ mẫu. Agent làm task không tự merge. Phiên điều phối merge bằng merge commit khi vòng soát độc lập đạt và `check`, `gitleaks` qua trên commit mới nhất; khi đó task ở trạng thái "Đã xây và kiểm chứng" và task sau bắt đầu. `Owner result` và `Review hours` ghi "Chưa có" cho tới khi chủ dự án review chặng.
- Mỗi task cập nhật các trang tài liệu nó chạm tới, viết các trang kiến thức ghi ở dòng **Topics** của nó theo quy tắc ở thiết kế mục 9.2, chạy `mise exec -- pnpm docs:gen`, và `bash scripts/check.sh` thoát 0 trước khi commit.
- Lựa chọn đáng kể trong một task ghi thành trang quyết định theo mẫu MADR, lấy số tiếp theo chưa dùng, trạng thái `proposed`. Số 0025 dành cho trang của Task 1; số 0026 và 0027 đã dùng ở đơn vị 13 và 15 của chặng 0, nên trang mới tiếp theo bắt đầu từ 0028. Trang giữ `proposed` và việc xây đi theo nó; chỉ chủ dự án đổi trạng thái đó.

## Review Focus

Năm tình huống thiết kế không nêu rõ, dễ gây lỗi nhất khi dùng thật. Mỗi dòng có test ở task ghi trong ngoặc.

1. Hai lệnh chuyển chạy đồng thời trên cùng một ví, hoặc hai lệnh ngược chiều nhau (A sang B và B sang A cùng lúc). Mong đợi: không ví nào âm, tổng tiền của tenant không đổi, không lệnh nào treo vì khoá chéo. (Task 7)
2. Cùng một khoá chống trùng tới hai lần gần như đồng thời, trước khi lần đầu kịp ghi xong, kể cả khi số dư bằng đúng số tiền chuyển. Mong đợi: khi lần đầu được ghi thì có đúng một bộ bút toán, và lần còn lại nhận kết quả của lần đầu, không nhận lỗi 500 hay 422; khi lần đầu bị từ chối thì lần còn lại được xét lại từ đầu (0025 điểm 7). (Task 7, Task 8)
3. Sự kiện tới bên nghe hai lần, hoặc tiến trình chuyển tiếp outbox chết sau khi gửi mà chưa kịp đánh dấu đã gửi; Kafka không chạy lúc người dùng chuyển tiền. Mong đợi: lệnh chuyển vẫn thành công, sự kiện tới sau, người nhận thấy đúng một thông báo. (Task 10, Task 13)
4. Token hợp lệ của tenant khác, token của một issuer lạ, tên máy viết hoa hoặc kèm cổng, header `X-Forwarded-Host` do bên gọi tự đặt. Mong đợi: cổng chỉ tin tên máy do lớp biên đưa vào, so khớp không phân biệt hoa thường, và từ chối khi không khớp. (Task 12)
5. Số tiền ở biên: 0, số âm, số có phần thập phân, số vượt 2^53 − 1, số vượt 64 bit, chuỗi chữ, đơn vị tiền khác VND, thiếu trường; lệnh làm ví nhận vượt 2^53 − 1. Mong đợi: lỗi 400 (hoặc 422 `BALANCE_LIMIT_EXCEEDED` với ví nhận) với mã lỗi rõ, không có bút toán nào được ghi. (Task 7, Task 8)

Hai tình huống nữa có test nhưng không nằm trong năm dòng trên: token hết hạn giữa phiên làm việc trên giao diện (Task 16a), và địa chỉ issuer nhìn từ trình duyệt khác địa chỉ nhìn từ container (Task 5a).

---

## Cấu trúc file

```text
contracts/
  buf.yaml, buf.gen.yaml                    lint, breaking and code generation settings
  registry/register-schemas.sh              registers the event schemas and sets the compatibility mode
  events/walletplatform/wallet/v1/transfer_completed.proto
  openapi/wallet-ledger-v1.yaml             public REST contract of the ledger
  openapi/notification-v1.yaml              public REST contract of notifications
  errors/error-codes.yaml                   error catalog: code, HTTP status, Vietnamese and English text
libs/java/contracts-events/                 Java classes generated from contracts/events
libs/ts/contracts-events/                   TypeScript generated from contracts/events
libs/java/platform-support/                 Java: tenant file loader, error catalog reader
libs/ts/platform-support/                   TypeScript: tenant file loader, error catalog reader
libs/java/test-support/                     Java test helpers: image references, two-tenant Keycloak
libs/ts/test-support/                       TypeScript test helpers: image references, two-tenant Keycloak
test-fixtures/two-tenants/                  shared fixture for tenants alpha and beta, tests only
services/wallet-ledger/                     Spring Boot: accounts, postings, transfers, outbox
services/api-gateway/                       Spring Cloud Gateway: token check, tenant check, routes
services/notification/                      NestJS: Kafka listener, MongoDB store, REST read API
apps/wallet-web/                            Next.js: login, balance, transfer, notifications
apps/e2e/                                   Playwright scenarios against a running slice
deploy/package.json, deploy/test/           workspace package: realm, tenant file and chart tests
deploy/versions.env                         image tags and digests, one place
deploy/tenants/                             tenant file schema, tenants.local.yaml, sample-data.yaml (alpha only)
deploy/postgres/init/                       databases and roles, run on an empty data directory
deploy/mongodb/init/                        application user of the notification database
deploy/kafka/create-topics.sh               topics, used by the Compose slice and by the cluster job
deploy/tls/                                 certificate mechanism of the AWS session
deploy/keycloak/realms/                     realm files without users: alpha (seeded), beta (tests only)
deploy/keycloak/themes/                     login theme with the test-environment notice
deploy/compose/                             Docker Compose files: infra, services, observability
deploy/observability/                       Alloy, Tempo, Loki, Prometheus, Grafana configuration and dashboards
deploy/helm/                                application charts, dependencies, observability, one chart for the slice, check-rendered.sh
deploy/k3d/                                 local cluster definition
deploy/.secrets/                            generated credentials per environment, ignored by git
infra/aws/iam/                              permission list, permissions boundary, exception list, check-policy.sh
infra/aws/guardrails/                       Terraform: budget, alerts, stop function (function/ is a workspace project)
infra/aws/permanent/                        Terraform: state store, Route 53 zone, ECR repositories with lifecycle rules
infra/aws/session/                          Terraform: network, EC2 with k3s, DNS record
infra/aws/check-plan.sh                     static checks on the Terraform plan output
scripts/slice.sh                            up, down, status, logs, disk-usage, prune for the daily slice
scripts/images.sh                           build and scan the four application images
scripts/seed-identity.sh                    sample users, passwords, client secret and redirect address in Keycloak
scripts/lib/secrets.sh                      list and generator of credentials, cluster Secret from one environment file
scripts/lib/deploy-slice.sh                 installs the slice chart; shared by cluster.sh and aws-session.sh
scripts/lib/helm-inputs.sh                  chart arguments: third-party images and files kept outside the chart
scripts/lib/port-forward.sh                 opens and closes port-forwards to services in a cluster
scripts/smoke.sh                            smoke check, one script for k3d and AWS
scripts/cluster.sh                          create, deploy, smoke, e2e, status, delete for the local k3d cluster
scripts/aws-session.sh                      up, status, tls, push-images, deploy, smoke, e2e, down, leftovers
scripts/db-docs.sh                          ER diagram of the ledger schema with tbls, into docs/reference/
scripts/check-no-hardcoded-values.sh        fails when a tenant id, host, sample user id or container image is in source
scripts/check-it-coverage.sh                fails when an IT number has no test or proof
changes/stage-1/units/                      one review-unit record per task
changes/stage-1/aws-sessions.md             one row per AWS session: date, duration, cost
```

`libs/java/build-smoke` bị xoá ở Task 6a, khi service Java đầu tiên vào repo. `pnpm-workspace.yaml` thêm `services/*` và `libs/ts/*` ở Task 3 và `deploy` ở Task 5a.

## Hợp đồng dùng chung giữa các task

Các tên dưới đây cố định cho cả chặng. Task nào tạo ra chúng thì ghi ở cột cuối.

| Thứ | Giá trị | Tạo ở |
| --- | --- | --- |
| Gói Java gốc | `dev.walletplatform.<service>`, ví dụ `dev.walletplatform.ledger` | Task 6a |
| Cấu hình tenant | file YAML, khoá gốc `walletplatform.tenants[]`; mỗi phần tử có `id`, `host`, `displayName`, `issuer` (so với `iss`, dùng cho trình duyệt), `issuerInternalUrl` (địa chỉ của cùng realm nhìn từ bên trong môi trường), `audience` (giá trị `aud` mà resource server đòi), `webClientId`. Lược đồ `deploy/tenants/tenants.schema.json`. Lát Compose dùng `deploy/tenants/tenants.local.yaml`; Helm dựng file cùng hình dạng từ `global.tenants[]`. Mọi tiến trình đọc file ở đường dẫn trong biến `WALLETPLATFORM_TENANTS_FILE` | Task 5a (file, lược đồ), Task 6a (trình đọc Java), Task 14 (trình đọc TypeScript), Task 23a (Helm) |
| Địa chỉ issuer | `<scheme>://<host>[:<cổng công khai>]/realms/<id>`; bỏ phần cổng khi nó là cổng mặc định của scheme. Ở lát Compose cổng đó là `KEYCLOAK_PORT`; trong cụm là `global.publicPort`, và một hàm mẫu duy nhất của chart, `slice.publicOrigin`, dựng `<scheme>://<host>[:<cổng>]` cho mọi nơi cần | Task 5a (Compose), Task 23a (Helm) |
| Dữ liệu mẫu | `deploy/tenants/sample-data.yaml` (chỉ `alpha`): mỗi tenant có `tenantId` và `users[]` với `id` (UUID, nguồn duy nhất của `sub`), `username`, `email` (dưới `.test`), `displayName`, `walletNumber`, `openingBalance`; lược đồ `deploy/tenants/sample-data.schema.json` (Task 5b), `seed-identity.sh` đọc khuôn dạng từ đó. Trong Keycloak, `displayName` nằm ở `firstName` và không có `lastName`, nên claim `name` của token bằng `displayName`. Sổ cái đọc file ở `WALLETPLATFORM_SAMPLE_DATA_FILE` và chỉ nạp các tenant ở `walletplatform.sample-data.tenants` khi `walletplatform.sample-data.enabled` là `true` | Task 5a, Task 6a |
| Tenant mẫu | `alpha`; tên máy trên máy là `alpha.localhost` | Task 5a |
| Dữ liệu hai tenant cho test | `test-fixtures/two-tenants/`: `tenants.yaml` (`alpha`, `beta`, cùng lược đồ), `sample-data.yaml` (`alpha` có `an`, `binh`; `beta` có một người dùng cũng tên `an`, cùng địa chỉ email và cùng `walletNumber` với `an` của `alpha`, khác `id`), `test-token-clients.json` (ba client, đều có direct access grant: `test-token` có cùng audience với `wallet-web`; `test-token-no-audience` không có audience của tenant; `test-token-short-lived` như `test-token` nhưng token truy cập sống 1 giây), `untrusted-realm.json` (realm `untrusted` có client `test-token` và một người dùng, không có trong `tenants.yaml`). Mọi test cần hai tenant, token hết hạn, token thiếu audience hay token của issuer lạ dùng thư mục này; không test nào tự viết file tenant, realm hay người dùng riêng. Hàm hỗ trợ test chỉ thay địa chỉ Keycloak trong `issuer`, `issuerInternalUrl` bằng địa chỉ của container đang chạy | Task 5a; dùng ở Task 5b, 6a, 9, 12, 14 |
| Hàm hỗ trợ test | TypeScript, gói `@wallet-platform/test-support`: `containerImage(name: string): string` đọc `deploy/versions.env`; `startTwoTenantKeycloak(options: { withUsers: boolean }): Promise<TwoTenantKeycloak>` với `TwoTenantKeycloak { baseUrl, adminPassword, tenantsFile, tokenFor(tenantId, username, variant?: 'valid' \| 'expired' \| 'no-audience'): Promise<string>, untrustedIssuerToken(): Promise<string>, stop(): Promise<void> }`; `variant` mặc định `valid`, còn `expired` lấy token sống 1 giây rồi chỉ trả nó khi đã quá `exp`. Java, artifact `dev.walletplatform:test-support`: `String ContainerImages.get(String name)`; lớp `TwoTenantKeycloak` cùng khả năng (`tenantsFile()`, `tokenFor(String tenantId, String username)`, `tokenFor(String tenantId, String username, TokenVariant variant)` với enum `TokenVariant { VALID, EXPIRED, NO_AUDIENCE }`, `untrustedIssuerToken()`). Hai project này chỉ được khai là phụ thuộc của test, và không tính vào cổng độ phủ | Task 5a (TypeScript); Task 6a (`ContainerImages`), Task 9 (`TwoTenantKeycloak` của Java) |
| Biến image | `deploy/versions.env`, mỗi biến là `<tên>:<nhãn>@<digest>`: `POSTGRES_IMAGE`, `KAFKA_IMAGE`, `KEYCLOAK_IMAGE`, `MONGO_IMAGE` (Task 4); `RYUK_IMAGE` (Task 5a, container dọn dẹp của Testcontainers, chỉ dùng trong test); `LATENCY_PROXY_IMAGE` (Task 8, công cụ chèn độ trễ của test); `JAVA_BASE_IMAGE` (Task 6b); `SCHEMA_REGISTRY_IMAGE` (Task 11); `NODE_BASE_IMAGE` (Task 13); `ALLOY_IMAGE`, `TEMPO_IMAGE` (Task 20); `LOKI_IMAGE`, `PROMETHEUS_IMAGE`, `GRAFANA_IMAGE` (Task 21). Cùng file có phiên bản `K3S_VERSION` (Task 24) và cổng trên máy, đều chỉ mở ở loopback: `POSTGRES_PORT`, `KAFKA_PORT`, `KEYCLOAK_PORT`, `MONGO_PORT` (Task 4), `WALLET_WEB_PORT` (Task 5a), `API_GATEWAY_PORT` (Task 12), `TEMPO_PORT` (Task 20), `LOKI_PORT`, `PROMETHEUS_PORT`, `GRAFANA_PORT` (Task 21) | như ghi trong ô |
| Bí mật sinh lúc chạy | xem mục "Bí mật" dưới bảng này | Task 4 và các task ghi ở đó |
| Đầu vào của `seed-identity.sh` | `bash scripts/seed-identity.sh local\|k3d\|aws`; mỗi biến sau có mặc định theo đích và ghi đè được: `SEED_KEYCLOAK_URL` (địa chỉ Admin API; `local`: `http://127.0.0.1:<KEYCLOAK_PORT>`; `k3d`, `aws`: port-forward do script mở), `SEED_SECRETS_FILE` (file bí mật của đích), `SEED_SAMPLE_DATA_FILE` (`deploy/tenants/sample-data.yaml`), `SEED_TENANTS_FILE` (`local`: `deploy/tenants/tenants.local.yaml`; `k3d`, `aws`: file tenant đọc từ ConfigMap `tenants` của cụm), `SEED_PUBLIC_SCHEME` và `SEED_PUBLIC_PORT` (gốc công khai của ứng dụng ví; `local`: `http` và `WALLET_WEB_PORT`; `k3d`, `aws`: `global.publicScheme`, `global.publicPort` của file values), `SEED_HTTP_TIMEOUT_SECONDS` (giới hạn của một lời gọi Admin API, mặc định 30). Script xử lý các tenant có mặt ở cả file tenant lẫn file dữ liệu mẫu | Task 5b; đích `k3d` ở Task 24, `aws` ở Task 28 |
| Điểm kiểm khoẻ | `wallet-ledger` và `api-gateway`: `GET /actuator/health/liveness`, `GET /actuator/health/readiness` (Spring Boot Actuator); `notification` và `wallet-web`: `GET /health/live`, `GET /health/ready`. Không điểm nào cần token hay tên máy của tenant. Kiểm khoẻ của Compose, `images.sh` và probe của chart dùng đúng các đường dẫn này | Task 6a, 12, 13, 16a |
| Cổng nhìn từ phía server của giao diện | địa chỉ nội bộ `WALLET_WEB_GATEWAY_URL`, header `Host` bằng `host` của tenant (điểm 19) | Task 16a |
| Biến của bộ E2E | `E2E_ENVIRONMENT` (`compose` mặc định, `k8s`), `E2E_BASE_HOST` (mặc định `alpha.localhost`), `E2E_SCHEME` (mặc định `http`), `E2E_PORT` (mặc định `WALLET_WEB_PORT`; đặt chuỗi rỗng nghĩa là cổng mặc định của scheme), `E2E_GATEWAY_URL` (địa chỉ công khai của cổng với tên máy của tenant; mặc định `http://alpha.localhost:<API_GATEWAY_PORT>`), `E2E_CREDENTIALS_FILE` (mặc định `deploy/compose/.env.local`), `E2E_OBSERVABILITY` (`on` mặc định, `off`), `E2E_TEMPO_URL`, `E2E_LOKI_URL`, `E2E_PROMETHEUS_URL`, `E2E_GRAFANA_URL` (mặc định loopback với cổng tương ứng của `deploy/versions.env`). `E2E_CREDENTIALS_FILE` cũng cho mật khẩu của Grafana | Task 16b; `E2E_ENVIRONMENT` ở Task 19; bốn địa chỉ quan sát ở Task 20 (Tempo), Task 21 (ba địa chỉ còn lại) |
| Kịch bản cần bộ quan sát | mang nhãn Playwright `@observability`. Với `E2E_OBSERVABILITY=off`, chúng hiện trong báo cáo là "skipped" với lý do `observability is off in this run (E2E_OBSERVABILITY=off)`; với `on` mà không gọi được địa chỉ quan sát thì chúng hỏng. Task nào chạy E2E ghi rõ dùng `on` hay `off` và số kịch bản bị bỏ qua mong đợi | Task 16b (cơ chế), Task 20, 21 (kịch bản) |
| Điểm cuối chẩn đoán của cổng | `GET /internal/diagnostics/host` trả `{"host": "<Host cổng nhận>"}`; chỉ có khi `walletplatform.diagnostics.enabled` là `true` | Task 12 |
| Kiểm tra khói | `scripts/smoke.sh`, một script cho cả k3d và AWS; đọc `KUBECONFIG`, `SMOKE_DOMAIN` (`global.domain`), `SMOKE_SCHEME`, `SMOKE_PORT` (rỗng là cổng mặc định), `SMOKE_EDGE_CHECK` (`on` khi cài với `values-edge-check.yaml`, `off` khi không); in mỗi kiểm tra một dòng, thoát khác 0 kèm tên các kiểm tra hỏng. `cluster.sh smoke` và `aws-session.sh smoke` đặt các biến rồi gọi nó | Task 24; phần chứng chỉ TLS (khi `SMOKE_SCHEME=https`) ở Task 28 |
| Bộ quan sát trong cụm | giá trị Helm `global.observability.mode`: `in-cluster` (chart `observability`), `external` (gửi OTLP tới `global.observability.otlpEndpoint`, bộ quan sát chạy bằng Compose ngoài cụm), `off` | Task 23a (giá trị và cấu hình OTLP của bốn ứng dụng), Task 23b (chart `observability`); `external` dùng ở Task 24 |
| Namespace của cụm | `wallet-platform`, cho cả k3d và AWS: bản cài Helm, Secret `slice-secrets`, Secret TLS, `Gateway`, `HTTPRoute`, port-forward, `smoke.sh` và `EnvironmentControl` bản `k8s` đều dùng nó. `deploy_slice` và `aws-session.sh tls` tạo nó khi chưa có. Template của chart dùng `.Release.Namespace`, không ghi tên | Task 24 (`deploy_slice`); Task 27b (`tls`) |
| File values sinh lúc chạy | `deploy/.secrets/k3d-values.yaml`, `deploy/.secrets/aws-values.yaml` (git bỏ qua): giá trị chỉ biết lúc chạy hoặc không được commit, gồm `global.image.tag`, `global.image.registry`, và với AWS thêm `global.domain`. `cluster.sh deploy` và `aws-session.sh deploy` ghi lại file ở mỗi lần chạy và đưa nó vào `deploy_slice` ở vị trí cuối, nên nó thắng các file trước | Task 24, Task 28 |
| Thứ tự bước của `check.sh` | (1) chuẩn bị và kiểm nhanh: công cụ, gói, an toàn công khai, markdown; (2) kiểm hợp đồng: `buf lint`, `buf breaking`, `oasdiff`; rồi, sau khi `MAVEN_HOME` được đặt và target Nx được kiểm, "contract: provider verifies the consumer pact"; (3) bước Nx `lint typecheck test`; (4) mọi bước khác, nối vào cuối theo thứ tự task thêm chúng. Lý do: `check.sh` dừng ở lỗi đầu tiên, nên một thay đổi phá hợp đồng phải được kiểm hợp đồng báo, không phải lỗi biên dịch hay một test khác | Task 3 (quy tắc, ba bước đầu của nhóm 2), Task 15 (bước Pact) |
| Topic Kafka | `wallet.transfer-completed.v1` | Task 3 |
| Message | `walletplatform.wallet.v1.TransferCompleted` | Task 3 |
| Header của message | `event-type` (giá trị là tên đầy đủ của message, `walletplatform.wallet.v1.TransferCompleted`), `event-id` (cột `outbox_event.event_id`, bằng `event_id` trong message); `traceparent` (đúng một header, do instrumentation của bên phát đặt) | Task 10; `traceparent` ở Task 20 |
| Bên nghe Kafka của thông báo | nhóm bên nghe là cấu hình; đọc từ đầu topic khi nhóm chưa có offset (`earliest`); ghi nhận offset bằng tay sau khi lưu; số lần thử `NOTIFICATION_CONSUMER_MAX_ATTEMPTS` (mặc định 5), khoảng chờ `NOTIFICATION_CONSUMER_RETRY_BACKOFF_MS` (mặc định 1000); message hỏng thì ghi log topic, partition, offset, đếm vào metric `notification_events_skipped_total` rồi bỏ qua; phụ thuộc hỏng thì thử lại rồi dừng tiến trình, không bao giờ bỏ qua (0025 điểm 12) | Task 13 |
| REST của sổ cái | `GET /v1/wallets/me`, `POST /v1/transfers` | Task 3, Task 8 |
| REST của thông báo | `GET /v1/notifications`; `createdAt` là `occurred_at` của sự kiện (lúc lệnh chuyển được ghi), không phải lúc service thông báo lưu | Task 3, Task 14 |
| Định dạng lỗi | `application/problem+json`, có trường `code`; ngôn ngữ theo `Accept-Language`, mặc định `vi` | Task 8 |
| Danh mục mã lỗi | `contracts/errors/error-codes.yaml`, mỗi mục có `code`, `status`, `messages.vi`, `messages.en`; nguồn duy nhất cho sổ cái, cổng, thông báo và giao diện. Mã và mã trạng thái: `INVALID_AMOUNT` 400, `INVALID_CURRENCY` 400, `UNSUPPORTED_CURRENCY` 400, `INVALID_WALLET_NUMBER` 400, `INVALID_NOTE` 400, `MALFORMED_BODY` 400, `INVALID_LIMIT` 400, `IDEMPOTENCY_KEY_REQUIRED` 400, `IDEMPOTENCY_KEY_INVALID` 400, `UNAUTHENTICATED` 401, `TENANT_MISMATCH` 403, `ORIGIN_NOT_ALLOWED` 403, `NOT_FOUND` 404, `WALLET_NOT_FOUND` 404, `UNKNOWN_TENANT_HOST` 404, `METHOD_NOT_ALLOWED` 405, `PAYLOAD_TOO_LARGE` 413, `UNSUPPORTED_MEDIA_TYPE` 415, `INSUFFICIENT_FUNDS` 422, `SAME_WALLET` 422, `IDEMPOTENCY_KEY_REUSED` 422, `BALANCE_LIMIT_EXCEEDED` 422, `INTERNAL_ERROR` 500, `UPSTREAM_UNAVAILABLE` 503, `DEPENDENCY_TIMEOUT` 503, `UPSTREAM_TIMEOUT` 504 | Task 8 (file đủ mọi mã, trình đọc Java), Task 14 (trình đọc TypeScript) |
| Giới hạn số tiền | `9007199254740991` (2^53 − 1) cho một lệnh và cho số dư của ví người dùng (0025 điểm 1); là giới hạn của kiểu số nên là hằng số trong mã, không phải cấu hình | Task 7 |
| Giá trị chủ dự án đưa cho AWS | file `deploy/.secrets/aws-owner.env` (git bỏ qua, điền tay từ câu trả lời của chủ dự án): `AWS_PROFILE` (tên hồ sơ AWS CLI giữ khoá của người dùng IAM), `TF_VAR_alert_email`, `TF_VAR_project_domain`, `WALLET_PLATFORM_TF_STATE_DIR` (thư mục ngoài repo giữ trạng thái Terraform cục bộ). Mọi lệnh AWS và Terraform nạp file này trước | Task 26 |

Message `TransferCompleted` có các trường, theo thứ tự số trường từ 1: `event_id` (string), `tenant_id` (string), `transfer_id` (string), `from_wallet_number` (string), `to_wallet_number` (string), `sender_subject` (string), `recipient_subject` (string), `amount` (int64), `currency` (string), `occurred_at` (`google.protobuf.Timestamp`). Khoá của message trên Kafka là `<tenant_id>:<to_wallet_number>`.

### Bí mật

Mỗi môi trường có một file bí mật, đều bị git bỏ qua, và mỗi file có đúng một script sinh ra nó. Script đó gọi hàm `ensure_secrets <file>` của `scripts/lib/secrets.sh` ở mỗi lần chạy: hàm sinh ngẫu nhiên các giá trị còn thiếu, giữ nguyên giá trị đã có, không in giá trị nào.

| Môi trường | File | Script sinh, lúc nào | Đưa vào nơi dùng bằng |
| --- | --- | --- | --- |
| Lát Compose | `deploy/compose/.env.local` | `slice.sh up`, trước khi bật container (Task 4) | biến môi trường trong các file Compose |
| k3d | `deploy/.secrets/k3d.env` | `cluster.sh deploy`, trước khi cài chart (Task 24) | Secret `slice-secrets` của cụm, tạo bằng `apply_cluster_secret <file>` của `scripts/lib/secrets.sh` |
| AWS | `deploy/.secrets/aws.env` | `aws-session.sh deploy`, trước khi cài chart (Task 28) | như k3d |

Danh sách đầy đủ, ghi một lần trong `scripts/lib/secrets.sh`; cả ba file có cùng các tên này. Task ở cột "Thêm ở" thêm tên vào danh sách và nối nó vào container của lát Compose; Task 23a (bốn ứng dụng) và Task 23b (phụ thuộc, bộ quan sát) nối nó từ Secret `slice-secrets` vào pod.

| Biến | Là gì | Dùng ở | Thêm ở |
| --- | --- | --- | --- |
| `POSTGRES_SUPERUSER_PASSWORD` | tài khoản quản trị của PostgreSQL | container PostgreSQL | Task 4 |
| `KEYCLOAK_DB_PASSWORD` | role `keycloak`, chủ database `keycloak`; role và database tạo bởi `deploy/postgres/init/01-keycloak.sh` | PostgreSQL, Keycloak | Task 4 |
| `KEYCLOAK_ADMIN_PASSWORD` | tài khoản quản trị `admin` của Keycloak | Keycloak, `seed-identity.sh` | Task 4 |
| `MONGO_ROOT_PASSWORD` | tài khoản quản trị của MongoDB | container MongoDB | Task 4 |
| `WALLET_WEB_CLIENT_SECRET` | bí mật của client `wallet-web` | `seed-identity.sh` đặt vào Keycloak (Task 5b); `wallet-web` (Task 16a) | Task 5b |
| `SAMPLE_PASSWORD_<TENANT>_<USERNAME>` | mật khẩu của từng người dùng mẫu, viết hoa, ví dụ `SAMPLE_PASSWORD_ALPHA_AN` | `seed-identity.sh`, bộ E2E | Task 5b |
| `LEDGER_DB_MIGRATION_PASSWORD` | role `ledger_migration`, chủ database `ledger`, chỉ Flyway dùng | PostgreSQL, `wallet-ledger` | Task 6a |
| `LEDGER_DB_APP_PASSWORD` | role `ledger_app`, tài khoản chạy của ứng dụng; hai role và database tạo bởi `deploy/postgres/init/02-ledger.sh` | PostgreSQL, `wallet-ledger` | Task 6a |
| `NOTIFICATION_DB_APP_PASSWORD` | người dùng `notification_app`, chỉ có quyền trên database `notification`; tạo bởi `deploy/mongodb/init/01-notification.js` | MongoDB, `notification` | Task 13 |
| `WALLET_WEB_SESSION_SECRET` | khoá bảo vệ phiên của ứng dụng ví | `wallet-web` | Task 16a |
| `GRAFANA_ADMIN_PASSWORD` | tài khoản quản trị `admin` của Grafana | Grafana, bộ E2E | Task 21 |

Script trong `deploy/postgres/init/` và `deploy/mongodb/init/` chạy khi thư mục dữ liệu còn trống. Vì vậy task thêm một script như vậy phải tạo lại dữ liệu của lát (`bash scripts/slice.sh down --volumes`), và cùng script đó được test tích hợp và cụm K8s dùng lại. Test tích hợp tự sinh mật khẩu cho container của mình, không đọc ba file trên. `seed-identity.sh` và bộ E2E chỉ đọc file bí mật, không ghi.

---

## Tuần 2: nền của lát và lõi sổ cái

### Task 1: Cổng vào chặng 1 và quy ước của lệnh chuyển

**Files:**

- Create: `docs/architecture/09-decisions/0025-transfer-rules-stage-1.md`, `spikes/localhost-names/` (script thử phân giải tên máy bằng `curl`, Node và Java; xoá trước khi xin soát), `changes/stage-1/units/01-stage-gate.md`
- Modify: `docs/features/prd.md` (mục "Thiết kế chưa quyết"), `docs/features/internal-transfer/README.md`, trạng thái của các trang 0009, 0012, 0014, 0017 đến 0024 và 0026 nếu chủ dự án đã quyết trang nào, `.github/workflows/ci.yml` (job tạm `localhost-names` của Step 3, gỡ trước khi xin soát)

**Interfaces:**

- Consumes: `changes/stage-0/stage-record.md`; mục "Chủ dự án cần quyết" của nó cho biết trang nào chủ dự án đã quyết, nếu có.
- Produces: trang 0025 là nguồn cho mọi giá trị ở mục "Lựa chọn của người viết kế hoạch" điểm 1 đến 22; các task sau trích số điểm của trang đó. Task 3 và mọi task sau xây theo 0025 ở trạng thái `proposed`, sau khi pull request của Task 1 đã merge.

- [ ] **Step 1: Đọc bản ghi chặng 0**

Đọc `changes/stage-0/stage-record.md`. Ghi vào bản ghi: việc còn mở của chặng 0, và trang quyết định nào chủ dự án đã quyết (cho Step 4). Bước này không có điều kiện dừng: cổng duy nhất vào chặng 1 là chỗ trống ổ đĩa ở Step 2.

- [ ] **Step 2: Đo ổ đĩa**

Chạy lệnh đo ở `changes/stage-0/units/01-disk-gate.md`. Expected: ổ chứa dữ liệu Docker và ổ hệ thống đều trên ngưỡng của thiết kế mục 3. Bản ghi ghi kết quả so với ngưỡng (mục "Số đo của máy" của Global Constraints). Dưới ngưỡng: dừng, ghi ổ nào dưới ngưỡng nào, báo số đo cho chủ dự án ngoài repo.

- [ ] **Step 3: Kiểm tên máy `alpha.localhost` trên Windows và Linux**

Script trong `spikes/localhost-names/` chạy một máy chủ HTTP thử ở một cổng trống rồi gọi `http://alpha.localhost:<cổng>/` bằng `curl` trong Git Bash, bằng Node (`fetch`) và bằng Java (`HttpClient`), in mỗi cách một dòng `ok` hoặc `fail`. Chạy nó trong Git Bash trên Windows, và trên Linux của CI bằng job tạm `localhost-names` thêm vào `.github/workflows/ci.yml` trên nhánh của task. Expected: sáu dòng `ok`; dán đầu ra của máy và liên kết lần chạy CI vào bản ghi. Nếu một cách in `fail`: dừng, ghi kết quả thật và báo phiên điều phối, kèm cách mà tài liệu của công cụ đó nêu để trỏ tên máy về địa chỉ loopback; phiên điều phối quyết và ghi lại. Không sửa file hosts của máy. Sau khi có kết quả, gỡ job tạm và xoá `spikes/localhost-names/` trong cùng nhánh.

- [ ] **Step 4: Ghi quyết định của chủ dự án vào các trang đang `proposed`, nếu có**

Bước này không chờ chủ dự án. Trong các trang 0009, 0012, 0014, 0017 đến 0024 và 0026, trang nào chủ dự án đã quyết thì đổi `status` thành `accepted` hoặc `rejected` đúng như chủ dự án đã quyết, kèm ngày. Trang nào chủ dự án chưa quyết thì giữ `proposed`, liệt kê trong bản ghi, và việc xây đi theo nó. Trang đã bị bác: báo phiên điều phối để sửa các task ở bảng "Nếu chủ dự án bác" trước khi làm chúng.

- [ ] **Step 5: Viết trang 0025**

Mỗi điểm 1 đến 22 của mục "Lựa chọn của người viết kế hoạch" là một quyết định con, có ít nhất một phương án khác và lý do. Điểm 12 ghi đủ hai giới hạn của nó và gọi đích danh hai chỗ khác thiết kế mục 6.6 là "khác thiết kế, chủ dự án cần biết". Nguồn cho mỗi điểm là câu của thiết kế hoặc PRD mà nó lấp. Trạng thái `proposed`; chỉ chủ dự án đổi nó.

- [ ] **Step 6: Cập nhật PRD và trang tính năng, chỉ trỏ tới đề xuất**

Mỗi dòng của "Thiết kế chưa quyết" đã có đề xuất ở 0025 thì thêm câu "đề xuất ở 0025 điểm N (`proposed`; việc xây đi theo nó, trang quyết định 0027)"; dòng đó chưa bị xoá. Trong PRD hiện nay, dòng của IT-03, IT-04, IT-11 có câu "thuộc mục Thiết kế chưa quyết", dòng của IT-01 trỏ tới "(mục Thiết kế chưa quyết)", dòng của IT-17 lấy điều kiện trước "như ở IT-11"; dòng của IT-15 và IT-16 không có câu nào như vậy, điểm chưa quyết của chúng chỉ nằm ở dòng "Lệnh gửi lại lần hai (IT-16) nhận lại kết quả gì; lệnh thiếu khoá chống trùng (IT-15) được xử lý thế nào" của mục "Thiết kế chưa quyết". IT-01, IT-03, IT-04, IT-11 giữ chỗ trỏ đó và thêm trỏ tới điểm tương ứng của 0025; dòng của IT-15, IT-16, IT-17 không đổi, vì dòng "Thiết kế chưa quyết" của chúng đã nhận câu trỏ ở trên; giá trị chưa được chép vào tiêu chí. Task 3 Step 1 chép giá trị đề xuất của 0025. Danh sách ô đánh dấu ở `internal-transfer/README.md` khớp PRD.

- [ ] **Step 7: Kiểm và commit**

Run: `mise exec -- pnpm docs:gen && bash scripts/check.sh`
Expected: thoát mã 0. `git diff --stat origin/main` không còn `spikes/localhost-names/` và không đổi `.github/workflows/ci.yml`.

```bash
git commit -m "docs: record stage 1 gate and transfer rules"
```

- [ ] **Step 8: Danh sách 22 điểm cho lần review về sau**

Bản ghi đơn vị liệt kê 22 điểm, mỗi điểm một dòng gồm các task dùng nó, để chủ dự án đánh dấu nhận hay sửa khi review. Task 2 và Task 3 không chờ việc này.

### Task 2: Thử contract test cho message Protobuf

**Files:**

- Create: `spikes/pact-protobuf/` (bên nghe TypeScript, bên phát Java, một file `.proto` thử), `changes/stage-1/units/02-pact-protobuf-spike.md`
- Modify: `docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md` (mục Confirmation, kết quả điểm 1), `.github/workflows/ci.yml` (job `pact-protobuf-spike` của Step 5; Task 15 gỡ nó cùng thư mục thử)

**Interfaces:**

- Produces: câu trả lời "Pact kiểm được message Protobuf giữa bên nghe viết bằng TypeScript và bên phát viết bằng Java hay không", kèm phiên bản các gói đã dùng. Task 15 dùng đúng các gói và cách cấu hình này.

- [ ] **Step 1: Tra tài liệu**

Tra tài liệu của `pact-js` về plugin, tài liệu của plugin Protobuf của Pact, và tài liệu Pact-JVM về kiểm message bằng plugin. Ghi phiên bản mới nhất của từng gói, nguồn và ngày tra.

- [ ] **Step 2: Viết test của bên nghe**

Test TypeScript khai báo bên nghe mong một message có `transfer_id` là chuỗi và `amount` là số nguyên lớn hơn 0, theo file `.proto` thử. Chạy test. Expected: sinh ra một file hợp đồng.

- [ ] **Step 3: Viết bước xác minh của bên phát**

Test Java dùng Pact-JVM đọc file hợp đồng ở Step 2 và xác minh với một message do mã Java tạo. Expected: đạt.

- [ ] **Step 4: Chứng minh nó bắt được lỗi**

Đổi kiểu của `amount` ở bên phát thành chuỗi. Expected: bước xác minh hỏng và nêu trường `amount`. Hoàn nguyên.

- [ ] **Step 5: Chạy trên cả hai hệ**

Chạy Step 2 đến 4 trong Git Bash trên Windows và trong job `pact-protobuf-spike` thêm vào `.github/workflows/ci.yml` trên Linux. Ghi kết quả từng hệ và liên kết lần chạy CI, kể cả plugin được tải về đâu và nặng bao nhiêu.

- [ ] **Step 6: Kết luận**

Cả hai hệ đạt: ghi vào 0020 và giữ Protobuf. Một hệ không đạt: dừng, ghi kết quả thật vào 0020 và bản ghi, báo phiên điều phối; phương án dự phòng là JSON Schema, và phiên điều phối quyết rồi ghi lại theo 0027 bằng một trang `proposed`. Agent làm task không tự chuyển.

- [ ] **Step 7: Dọn và commit**

Thư mục `spikes/pact-protobuf/` và job `pact-protobuf-spike` được giữ tới Task 15 rồi xoá ở đó.

```bash
git commit -m "test: try pact message contracts with protobuf"
```

### Task 3: Hợp đồng trong repo và kiểm phá tương thích

**Topics:** `architecture/rest-api`

**Files:**

- Create: `contracts/buf.yaml`, `contracts/buf.gen.yaml`, `contracts/events/walletplatform/wallet/v1/transfer_completed.proto`, `contracts/openapi/wallet-ledger-v1.yaml`, `contracts/openapi/notification-v1.yaml`, `libs/java/contracts-events/pom.xml`, `libs/ts/contracts-events/package.json`, `changes/stage-1/units/03-contracts.md`
- Modify: `pom.xml` (thêm module), `pnpm-workspace.yaml` (thêm `libs/ts/*`, `services/*`), `mise.toml` và `mise.lock`, `scripts/check.sh`, `docs/how-to/run-checks.md`, `CLAUDE.md`, `nx.json` (`targetDefaults`), `.gitignore` (mã sinh), `docs/features/prd.md` và `docs/features/internal-transfer/README.md` (giá trị đề xuất của 0025)

**Interfaces:**

- Consumes: trang 0025 đã merge ở Task 1 (trạng thái `proposed` là đủ, 0027).
- Produces: lớp Java `dev.walletplatform.contracts.wallet.v1.TransferCompleted` trong artifact `dev.walletplatform:contracts-events` (project Nx `dev.walletplatform:contracts-events`); gói TypeScript `@wallet-platform/contracts-events` (project Nx cùng tên) xuất kiểu `TransferCompleted` và lược đồ của nó; hai file OpenAPI là nguồn cho test khớp hợp đồng ở Task 8 và Task 14.
- Produces: thứ tự build cho mã sinh, khai một lần trong `nx.json`: target `lint`, `typecheck`, `test` của một project chạy sau target sinh mã hoặc `build` của mọi project mà nó phụ thuộc. Các task sau (13, 14, 16a, 17) dựa vào điều này và không tự khai lại; project tự sinh mã cho chính mình thì khai thêm `dependsOn` tới target sinh mã của nó.

- [ ] **Step 1: Chép giá trị của 0025 vào PRD, tra và khoá công cụ**

0025 phải có trên `main`. Đọc lại các dòng IT-01, IT-03, IT-04, IT-11, IT-15, IT-16, IT-17 của PRD trước khi sửa (Task 1 Step 6 ghi dòng nào có chỗ trỏ tới "Thiết kế chưa quyết"). IT-01, IT-03, IT-04, IT-11 bỏ chỗ trỏ đó và ghi giá trị của 0025 (kể cả chỗ chủ dự án đã sửa, nếu có), kèm "theo 0025 điểm N"; IT-17 chỉ sửa khi điều kiện trước của IT-11 đổi nghĩa; IT-15 và IT-16 không có câu để bỏ, nên thêm vào dòng của chúng một câu nêu cách xử lý của 0025 (lệnh thiếu khoá với IT-15, kết quả của lần gửi lại với IT-16); dòng tương ứng của "Thiết kế chưa quyết" trỏ tới 0025; `internal-transfer/README.md` khớp PRD.

Tra tài liệu buf (`buf lint`, `buf breaking`, `buf generate`, cách so với một nhánh git ở xa như `origin/main`), plugin sinh mã Java và TypeScript mà 0020 nêu (`@bufbuild/protobuf`), oasdiff (`breaking`, `--fail-on`, cách đọc bản gốc từ một commit), và lệnh của Nx liệt kê project bị ảnh hưởng so với một nhánh gốc. Thêm `buf` và `oasdiff` vào `mise.toml` nếu registry của mise có; không có thì ghi lại và dùng cách cài mà tài liệu công cụ nêu, khoá phiên bản.

- [ ] **Step 2: Viết file `.proto`**

Theo bảng "Hợp đồng dùng chung": gói `walletplatform.wallet.v1`, message `TransferCompleted`, mười trường với số trường 1 đến 10, `java_package` là `dev.walletplatform.contracts.wallet.v1` và `java_multiple_files` bật để lớp Java có đúng tên ở Interfaces. Run: `mise exec -- buf lint contracts`. Expected: không có lỗi.

- [ ] **Step 3: Viết hai file OpenAPI**

`wallet-ledger-v1.yaml`: `GET /v1/wallets/me` trả `walletNumber`, `currency`, `balance`; `POST /v1/transfers` nhận header `Idempotency-Key` và thân gồm `toWalletNumber` (10 chữ số), `amount` (số nguyên từ 1 tới 9007199254740991), `currency`, `note` (tuỳ chọn, tối đa 140 ký tự), trả `transferId`, `amount`, `currency`, `fromWalletNumber`, `toWalletNumber`, `note` (vắng khi lệnh không có), `createdAt`. Không có trường `status`: PRD không đòi nó, một lệnh chuyển ở chặng 1 chỉ có một kết quả thành công (201 hoặc 200 khi gửi lại), và thêm một trường vào câu trả lời về sau là thay đổi tương thích. Mọi câu trả lời lỗi theo lược đồ `Problem` có `type`, `title`, `status`, `detail`, `code`. Mã trạng thái theo dòng "Danh mục mã lỗi" của mục "Hợp đồng dùng chung giữa các task". `notification-v1.yaml`: `GET /v1/notifications?limit=` (1 tới 100, mặc định 20) trả `items[]` với `id`, `type`, `amount`, `currency`, `fromWalletNumber`, `createdAt` (mô tả trong file: lúc lệnh chuyển được ghi, `occurred_at` của sự kiện). `balance` và `amount` khai `type: integer`, `format: int64`, `maximum: 9007199254740991`.

- [ ] **Step 4: Sinh mã**

Module Maven `libs/java/contracts-events` sinh lớp Java từ `contracts/events` trong pha build. Gói `libs/ts/contracts-events` sinh TypeScript bằng script `build`. Mã sinh không commit; thư mục sinh nằm trong `.gitignore`. Run: `mise exec -- mvn -q -pl libs/java/contracts-events -am verify` và `mise exec -- pnpm nx build @wallet-platform/contracts-events`. Expected: cả hai thoát 0. `mise exec -- pnpm nx show projects` liệt kê cả `dev.walletplatform:contracts-events` và `@wallet-platform/contracts-events`, hai tên khác nhau.

Thêm thứ tự build vào `nx.json`. Tra tài liệu của Nx: `dependsOn` với `^build`, tên target sinh mã mà plugin `@nx/maven` đặt cho pha build, và khi `targetDefaults` có cả khoá theo executor (`nx:run-script`, `@nx/maven:maven` đang có) lẫn khoá theo tên target thì khoá nào thắng hay chúng gộp thế nào. Kiểm bằng `mise exec -- pnpm nx show project <tên> --json`: `lint`, `typecheck`, `test` có `dependsOn` mong muốn và vẫn giữ `inputs` đang có. Target `typecheck` của `@wallet-platform/contracts-events` phụ thuộc `build` của chính nó.

Chứng minh trên bản checkout sạch: clone nhánh vào một thư mục tạm ở ổ không phải ổ hệ thống, rồi Run: `NX_SKIP_NX_CACHE=true bash scripts/check.sh`. Expected: thoát 0, và đầu ra cho thấy `build` của `contracts-events` chạy trước `typecheck` và `test` của nó. Thêm một project thử chỉ import `TransferCompleted` từ `@wallet-platform/contracts-events` (không commit vào nhánh của task) và chạy `typecheck` của nó sau khi xoá đầu ra sinh: đạt; gỡ `dependsOn` khỏi `nx.json` rồi chạy lại: hỏng vì thiếu mã sinh. Hoàn nguyên, dán cả ba kết quả. CI của chính pull request này chứng minh lần nữa trên máy sạch. Các lần chạy cả `check.sh` của step này làm sau Step 5 thì cũng được.

- [ ] **Step 5: Thêm ba bước vào `check.sh`**

Ba bước đứng sau bước markdown và trước đoạn đặt `MAVEN_HOME`, tức trước mọi bước Nx, theo dòng "Thứ tự bước của `check.sh`" của mục "Hợp đồng dùng chung giữa các task". Sửa luôn comment đầu file `scripts/check.sh` ("Later tasks append their steps at the end") thành quy tắc đó: kiểm hợp đồng trước, rồi Nx, rồi phần còn lại nối vào cuối.

`buf lint`; `buf breaking` so với bản ở nhánh gốc; `oasdiff breaking` giữa bản ở nhánh gốc và bản đang làm với `--fail-on ERR` như 0010 ghi lúc đó (đơn vị 03b sau đó đổi thành `--fail-on WARN`). Nhánh gốc là `$NX_BASE` khi biến này có (CI), không thì `origin/main`; không dùng `main` trần. Khi file chưa có ở nhánh gốc (lần đầu), bước so sánh in rõ là bỏ qua vì chưa có bản gốc, không báo đạt im lặng.

- [ ] **Step 6: Chứng minh kiểm tra bắt được thay đổi phá vỡ (Proof IT-20)**

Trên một nhánh thử, sau khi Step 2 đã ở `origin/main` của nhánh thử (đẩy nhánh thử lên rồi so với nó bằng `NX_BASE`): xoá trường `amount` mà không thêm `reserved`. Expected: `buf breaking` thoát khác 0 và nêu trường. Chạy cả `bash scripts/check.sh` với thay đổi đó. Expected: thoát khác 0 ở bước `buf breaking`, trước mọi bước Nx. Rồi thêm `reserved` cho số trường và tên của `amount`, chạy lại riêng `buf breaking`, và ghi đúng điều nó báo với nhóm luật `FILE` của 0010 (thoát 0 hay khác 0, nêu luật nào); bước này không kết luận trước. Với oasdiff, thử từng thay đổi mức `ERR`: xoá `balance` khỏi câu trả lời của `GET /v1/wallets/me`; cho `note` thành trường bắt buộc trong thân của `POST /v1/transfers`. Expected: `oasdiff breaking --fail-on ERR` thoát khác 0 ở cả hai. Rồi xoá `toWalletNumber` khỏi thân của `POST /v1/transfers`. Expected: thoát 0 và in một cảnh báo, vì phiên bản khoá trong `mise.toml` xếp thay đổi này vào mức `WARN` (từ đơn vị 03b, cùng thay đổi này làm bước thoát khác 0). Dán kết quả vào bản ghi dưới tiêu đề `### Proof IT-20`, kèm dòng `Kết quả: đạt`; không merge nhánh thử.

- [ ] **Step 7: Khai báo đầu vào cho Nx**

File dưới `contracts/` là đầu vào của các project dùng chúng, để sửa hợp đồng làm build và test lại mọi bên dùng (thiết kế mục 7.3.1). Chứng minh: commit chỉ sửa `.proto` thì lệnh liệt kê project bị ảnh hưởng của Nx, so với `origin/main` (lệnh và cờ tra ở Step 1), liệt kê cả `dev.walletplatform:contracts-events` và `@wallet-platform/contracts-events`.

- [ ] **Step 8: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add event and REST contracts with compatibility checks"
```

### Task 4: Lát hạ tầng trên máy bằng một lệnh

**Files:**

- Create: `deploy/versions.env`, `deploy/compose/infra.yaml`, `deploy/postgres/init/01-keycloak.sh`, `scripts/slice.sh`, `scripts/lib/secrets.sh`, `docs/how-to/run-the-slice.md`, `changes/stage-1/units/04-local-slice.md`
- Modify: `.gitignore` (`deploy/compose/.env.local`, `deploy/.secrets/`), `mise.toml` và `mise.lock` (shellcheck), `scripts/check.sh` (bước shellcheck), các script đang có trong `scripts/` mà shellcheck báo lỗi, `CLAUDE.md`, `docs/how-to/run-checks.md`

**Interfaces:**

- Produces: `bash scripts/slice.sh up|down|status|logs [<tên>]` (Task 6b thêm `up --all`, Task 10 thêm cách xử lý container chạy một lần, Task 20 thêm `--obs`, Task 24 thêm `up --obs-only`, `disk-usage` và `prune`). `up` thoát 0 khi mọi container báo khoẻ; `status` in mỗi container một dòng kèm trạng thái khoẻ; `down` dừng và giữ dữ liệu; `down --volumes` xoá dữ liệu của lát, chạy được cả khi không có `.env.local`. `up` dừng với mã khác 0 khi volume của lát đã có mà `deploy/compose/.env.local` thì không: mật khẩu mới sinh sẽ không khớp dữ liệu cũ; thông báo nêu cách xử lý (đưa file cũ về, hoặc `down --volumes`).
- Produces: `deploy/versions.env` với `POSTGRES_IMAGE`, `KAFKA_IMAGE`, `KEYCLOAK_IMAGE`, `MONGO_IMAGE` và bốn cổng của dòng "Biến image"; đây là nơi duy nhất ghi tham chiếu image.
- Produces: `scripts/lib/secrets.sh` với hàm `ensure_secrets <file>` và danh sách bí mật của mục "Bí mật"; task này thêm `POSTGRES_SUPERUSER_PASSWORD`, `KEYCLOAK_DB_PASSWORD`, `KEYCLOAK_ADMIN_PASSWORD`, `MONGO_ROOT_PASSWORD`. Keycloak lưu dữ liệu ở database `keycloak` của PostgreSQL trong lát.
- Produces: bước "shell: shellcheck" trong `check.sh`, áp cho mọi file `.sh` được git theo dõi (gồm mọi script dưới `scripts/`), nên script của các task sau được kiểm mà không phải thêm gì.

- [ ] **Step 1: Tra image và cách chạy**

Tra trang chính thức của PostgreSQL, Apache Kafka (chế độ không cần ZooKeeper), Keycloak (chạy bằng container, biến môi trường về tên máy, cách nhập realm khi khởi động), MongoDB: tên image chính thức, phiên bản đang được hỗ trợ, cách kiểm khoẻ, cách image của PostgreSQL chạy script khởi tạo khi thư mục dữ liệu trống, cách Keycloak nối PostgreSQL. Ghi tag và digest vào `deploy/versions.env`. Tra shellcheck: có trong registry của mise và khoá được trong `mise.lock` không, các cờ và file cấu hình; không có trong registry thì dừng và báo.

- [ ] **Step 2: Đo ổ đĩa trước khi tải**

Ghi kết quả so với ngưỡng. Dưới ngưỡng thì dừng.

- [ ] **Step 3: Viết `infra.yaml` và `slice.sh`**

Bốn dịch vụ với kiểm khoẻ; dữ liệu ở volume có tên bắt đầu bằng `wallet-platform-`; không dịch vụ nào mở cổng ra ngoài địa chỉ loopback. `slice.sh` kiểm Docker chạy được, kiểm cặp volume và `.env.local` như Interfaces ghi, gọi `ensure_secrets deploy/compose/.env.local`, và chờ khoẻ có giới hạn thời gian. Thêm bước "shell: shellcheck" vào `check.sh`; lỗi ở script đang có thì sửa script, không tắt luật cho cả file; một chỗ phải bỏ qua thì ghi lý do ngay cạnh.

- [ ] **Step 4: Kiểm**

Run: `bash scripts/slice.sh up && bash scripts/slice.sh status`
Expected: bốn dòng, đều khoẻ. Run lại `up`. Expected: không tạo lại gì, thoát 0. Run: `bash scripts/slice.sh down --volumes` rồi `docker volume ls`. Expected: không còn volume nào có tiền tố `wallet-platform-`.

- [ ] **Step 5: Kiểm lỗi**

Tắt Docker rồi chạy `up`. Expected: thoát 1 với thông báo rõ. Chiếm sẵn cổng của PostgreSQL rồi chạy `up`. Expected: thoát khác 0 và nêu cổng. Với lát đã có dữ liệu, chuyển `.env.local` ra chỗ khác rồi chạy `up`. Expected: thoát khác 0, nêu volume đang có và file thiếu, và không sinh file mới. Chạy `down --volumes` khi vẫn thiếu file. Expected: thoát 0; `up` sau đó chạy được. Thêm một biến không đặt trong ngoặc kép vào một script trên bản làm việc rồi chạy `bash scripts/check.sh`. Expected: thoát khác 0 ở bước "shell: shellcheck" và nêu file; hoàn nguyên.

- [ ] **Step 6: Đo bộ nhớ và ổ đĩa**

Khi lát rỗi, ghi cột mức dùng bộ nhớ của `docker stats --no-stream` cho từng container và tổng của lát; ghi kết quả so với ngưỡng ổ đĩa sau khi tải (mục "Số đo của máy" của Global Constraints).

- [ ] **Step 7: Tài liệu, kiểm, commit**

`run-the-slice.md` ghi ngày gần nhất lệnh chạy thành công (thiết kế mục 7.1).

```bash
git commit -m "feat: add local infrastructure slice started by one command"
```

### Task 5a: Realm Keycloak, theme và file tenant

**Topics:** `identity-security/keycloak`

**Files:**

- Create: `deploy/keycloak/realms/alpha-realm.json`, `deploy/keycloak/realms/beta-realm.json` (không chứa người dùng, mật khẩu hay bí mật; `beta` chỉ nạp trong test), `deploy/keycloak/themes/wallet-platform/` (theme trang đăng nhập có dòng môi trường thử nghiệm ở hai ngôn ngữ), `deploy/tenants/tenants.schema.json`, `deploy/tenants/tenants.local.yaml`, `deploy/tenants/sample-data.yaml`, `test-fixtures/two-tenants/` (`tenants.yaml`, `sample-data.yaml`, `test-token-clients.json`, `untrusted-realm.json`), `libs/ts/test-support/` (gói `@wallet-platform/test-support`: `package.json`, `src/`, test), `deploy/package.json` (gói workspace `@wallet-platform/deploy` có target `lint`, `typecheck`, `test`), `deploy/test/realms.test.ts`, `deploy/test/tenants-files.test.ts`, `changes/stage-1/units/05a-keycloak-realms.md`
- Modify: `pnpm-workspace.yaml` (thêm `deploy`), `deploy/compose/infra.yaml` (nạp realm `alpha` và theme), `deploy/versions.env` (`WALLET_WEB_PORT`), `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: `deploy/versions.env`, `slice.sh` của Task 4.
- Produces: realm `alpha` với client bảo mật `wallet-web` (chỉ authorization code, không direct access grant), không client nào khác có direct access grant khi realm chạy (kể cả client Keycloak tự thêm, xem Step 1), tự đăng ký tắt, theme `wallet-platform` cho trang đăng nhập; realm `beta` cùng cấu hình. Bí mật và địa chỉ quay lại của client `wallet-web` không nằm trong file realm; Task 5b đặt chúng.
- Produces: `deploy/tenants/tenants.schema.json`, `deploy/tenants/tenants.local.yaml`, `deploy/tenants/sample-data.yaml` theo các dòng "Cấu hình tenant", "Địa chỉ issuer" và "Dữ liệu mẫu" của bảng "Hợp đồng dùng chung" (người dùng `an`, `binh` của `alpha`).
- Produces: `test-fixtures/two-tenants/` và gói `@wallet-platform/test-support` (`containerImage`, `startTwoTenantKeycloak`) đúng như hai dòng "Dữ liệu hai tenant cho test" và "Hàm hỗ trợ test". `startTwoTenantKeycloak` nạp hai file realm của `deploy/keycloak/realms/` và realm `untrusted` của fixture, thêm ba client của `test-token-clients.json` vào `alpha` và `beta`, và ghi một bản `tenants.yaml` tạm có địa chỉ của container; với `withUsers: true` nó nạp thêm người dùng của `sample-data.yaml` với đúng `id` và mật khẩu sinh ngẫu nhiên.
- Produces: token truy cập có `iss` bằng `issuer`, `aud` chứa `audience` của tenant. Project Nx `@wallet-platform/deploy` và `@wallet-platform/test-support` mà `check.sh` chạy test; `deploy/`, `test-fixtures/` là đầu vào Nx của các project dùng chúng.

- [ ] **Step 1: Tra tài liệu Keycloak**

Tra và ghi nguồn cho từng câu:

- Định dạng file realm và cách nhập lúc khởi động; người dùng trong file nhập có giữ `id` không (cho `withUsers: true`). Không giữ: dừng và báo.
- Cấu hình tên máy để `issuer` trong cấu hình OIDC và trong token là địa chỉ công khai, kể cả khi service gọi Keycloak qua `issuerInternalUrl`.
- Client mà Keycloak tự thêm khi nhập một file realm không khai chúng (ứng viên: `admin-cli`), và direct access grant của chúng bật hay tắt. Tra tài liệu chính thức, rồi chạy container của phiên bản đang khoá, nhập một file realm thử và liệt kê mọi client cùng thuộc tính đó qua Admin API; dán kết quả vào bản ghi. Client nào được thêm với direct access grant bật thì khai nó trong cả hai file realm với thuộc tính đó tắt.
- Cách thêm audience vào token, và cách đặt thời gian sống của token truy cập cho riêng một client.
- Thuộc tính realm tắt tự đăng ký, và đường dẫn trang đăng ký mà trang đăng nhập trỏ tới khi tự đăng ký bật.
- Cách viết theme trang đăng nhập kế thừa theme mặc định để thêm một dòng thông báo, và cách theme có câu chữ theo hai ngôn ngữ (chọn ngôn ngữ bằng tham số nào của trang đăng nhập).
- Đường dẫn của trang quản trị và của realm `master`; cách tách trang quản trị sang tên máy hoặc cổng khác (Task 23a, 28 dùng câu trả lời này để không mở chúng ra Internet).
- Testcontainers cho Node với Keycloak, và cách bộ chạy test của workspace (Vitest, như `tools/docs-tools`) chạy test dài.

- [ ] **Step 2: Viết test (hỏng trước)**

Trước tiên, kiểm tra an toàn công khai: task này viết những lời gọi Admin API đầu tiên của repo, và luật `unix-home-path` có thể khớp đường dẫn tài nguyên người dùng của API đó. `git add` bản nháp đầu tiên của `startTwoTenantKeycloak` và `realms.test.ts`, rồi Run: `bash scripts/check-public-safety.sh`. Expected: không có vi phạm. Có vi phạm: dừng và báo phiên điều phối kèm dòng bị bắt (trang 0026 để mở chính sách cho qua); không đổi cách viết chuỗi để tránh kiểm tra.

`libs/ts/test-support`:

- `containerImageReadsVersionsFile`: `containerImage('KEYCLOAK_IMAGE')` bằng giá trị trong `deploy/versions.env`; tên không có trong file thì ném lỗi nêu tên.
- `twoTenantKeycloakIssuesTokens`: với `withUsers: true`, `tokenFor('alpha', 'an')` và `tokenFor('beta', 'an')` trả hai token có `iss` bằng `issuer` của đúng tenant trong `tenantsFile`, `sub` bằng `id` trong `test-fixtures/two-tenants/sample-data.yaml`, `aud` chứa `audience` của tenant.
- `twoTenantKeycloakIssuesInvalidVariants`: biến thể `expired` có `exp` đã qua; biến thể `no-audience` có `aud` không chứa `audience` của tenant; `untrustedIssuerToken()` có `iss` không thuộc tenant nào trong `tenantsFile`.

`deploy/test/realms.test.ts`, Keycloak thật trong container (`startTwoTenantKeycloak({ withUsers: false })`):

- `realmsDoNotAllowSelfRegistration_IT08`: biểu diễn realm của `alpha` và `beta` qua Admin API có thuộc tính tắt tự đăng ký (tên tra ở Step 1) bằng `false`; HTML trang đăng nhập của `alpha` không chứa đường dẫn trang đăng ký.
- `loginPageShowsTestEnvironmentNotice_IT07`: HTML trang đăng nhập của `alpha` chứa câu thông báo môi trường thử nghiệm tiếng Việt khi chọn `vi` và câu tiếng Anh khi chọn `en`; câu lấy từ file thông điệp của theme, test không chép câu.
- `noRunningDeployedRealmAllowsPasswordGrant`: với realm `alpha` và `beta` đang chạy, liệt kê mọi client qua Admin API: danh sách khác rỗng, và không client nào có direct access grant bật, trừ đúng ba client của `test-token-clients.json` mà hàm hỗ trợ test thêm vào. Chứng minh test bắt được: bỏ một client khai ở Step 1 khỏi file realm (hoặc, khi Keycloak không tự thêm client nào có grant bật, bật grant của `wallet-web`), chạy lại, test hỏng và nêu client; hoàn nguyên.
- `realmFilesHoldNoUserOrSecret`: không file nào của `deploy/keycloak/realms/` có người dùng, mật khẩu hay bí mật của client.

`deploy/test/tenants-files.test.ts`:

- `everyTenantsFileMatchesSchema`: mọi file `deploy/tenants/tenants*.yaml` và `test-fixtures/two-tenants/tenants.yaml` hợp lệ theo `tenants.schema.json`; một file thiếu `issuerInternalUrl` bị lược đồ từ chối.
- `sampleDataTenantsExistInTenantsFile`: mỗi `tenantId` trong `deploy/tenants/sample-data.yaml` có trong `tenants.local.yaml`; tương tự cho cặp file của `test-fixtures/two-tenants/`.
- `localIssuerUsesConfiguredKeycloakPort`: cổng trong `issuer` của `tenants.local.yaml` bằng `KEYCLOAK_PORT` của `deploy/versions.env`.

- [ ] **Step 3: Viết file realm, theme, file tenant, dữ liệu mẫu và gói hỗ trợ test**

Thêm `deploy` vào `pnpm-workspace.yaml`. Lát nạp realm `alpha` và theme khi Keycloak khởi động.

- [ ] **Step 4: Kiểm issuer từ hai phía**

Run: `bash scripts/slice.sh down --volumes && bash scripts/slice.sh up`. Lấy cấu hình OIDC của realm `alpha` ở `issuer` từ máy chủ (ngoài container) và ở `issuerInternalUrl` từ một container trong mạng của lát. Expected: giá trị `issuer` của hai lần giống nhau từng ký tự và bằng `issuer` trong `tenants.local.yaml`. Khác nhau: sửa cấu hình tên máy theo tài liệu, không nới kiểm tra issuer ở resource server. Trên cùng lát, liệt kê client của realm `alpha` qua Admin API. Expected: không client nào có direct access grant bật (ở đây không có client thử nào).

- [ ] **Step 5: Chạy test trong `check.sh`, tài liệu, commit**

Run: `mise exec -- pnpm nx show projects` rồi `bash scripts/check.sh`. Expected: danh sách project có `@wallet-platform/deploy` và `@wallet-platform/test-support`; các test ở Step 2 chạy trong target `test` của hai project và đạt; thoát 0.

```bash
git commit -m "feat: add keycloak realms, login theme and tenant files"
```

### Task 5b: Nạp người dùng mẫu và bí mật vào Keycloak

**Files:**

- Create: `scripts/seed-identity.sh`, `deploy/test/seed-identity.test.ts`, `changes/stage-1/units/05b-seed-identity.md`
- Modify: `scripts/lib/secrets.sh` (thêm `WALLET_WEB_CLIENT_SECRET` và `SAMPLE_PASSWORD_<TENANT>_<USERNAME>`), `scripts/slice.sh`, `mise.toml` và `mise.lock` (công cụ đọc YAML cho script), `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: realm, file tenant, dữ liệu mẫu, `test-fixtures/two-tenants/` và `startTwoTenantKeycloak` của Task 5a; `ensure_secrets` và `KEYCLOAK_ADMIN_PASSWORD` của Task 4.
- Produces: `bash scripts/seed-identity.sh local` với các biến đầu vào ở dòng "Đầu vào của `seed-identity.sh`" của bảng "Hợp đồng dùng chung" (Task 24 thêm đích `k3d`, Task 28 thêm đích `aws`). Script tạo người dùng của mọi tenant có ở cả file tenant lẫn file dữ liệu mẫu với đúng `id`; đặt mật khẩu từ `SAMPLE_PASSWORD_<TENANT>_<USERNAME>`; đặt bí mật của client `wallet-web` từ `WALLET_WEB_CLIENT_SECRET` và địa chỉ quay lại (sau đăng nhập và sau đăng xuất) của nó theo gốc công khai của tenant (Phiên điều phối quyết ngày 2026-12-29, đơn vị 16a: đăng xuất kết thúc phiên Keycloak từ phía server, theo trang quyết định 0034, nên client `wallet-web` không có địa chỉ quay lại sau đăng xuất; `seed-identity.sh` đặt giá trị "không có".); in nơi đọc các giá trị mà không in giá trị; không ghi file bí mật; chạy lại không đổi gì; thiếu một giá trị thì dừng và nêu tên biến.
- Produces: `ensure_secrets` sinh một `SAMPLE_PASSWORD_<TENANT>_<USERNAME>` cho từng người dùng của file ở `SEED_SAMPLE_DATA_FILE` (mặc định `deploy/tenants/sample-data.yaml`).

- [ ] **Step 1: Tra tài liệu**

Tra và ghi nguồn cho từng câu:

- Giao diện quản trị của Keycloak (Admin REST API hoặc công cụ dòng lệnh quản trị) có nhận `id` cho trước khi tạo người dùng không. Nhận: `seed-identity.sh` tạo người dùng với `id` đó. Không nhận: tra cách nhập từng phần (partial import) có giữ `id` không; giữ thì `seed-identity.sh` dựng file nhập từng phần từ dữ liệu mẫu vào thư mục bị git bỏ qua rồi nhập. Không cách nào giữ `id`: dừng và báo.
- Cách đặt mật khẩu, bí mật của client và địa chỉ quay lại của client sau khi nhập realm.
- Công cụ dòng lệnh đọc YAML cho `seed-identity.sh` (ví dụ `yq`): có trong registry của mise không; không có thì ghi lại và dùng cách cài mà tài liệu công cụ nêu, khoá phiên bản.

- [ ] **Step 2: Viết đoạn gọi Admin API đầu tiên, chạy kiểm tra an toàn công khai ngay**

Như Task 5a Step 2, lần này cho script shell: luật `unix-home-path` của `scripts/check-public-safety.sh` có thể khớp đường dẫn tài nguyên người dùng của Admin API. `git add` bản nháp đầu tiên của `seed-identity.sh` và test của nó, rồi Run: `bash scripts/check-public-safety.sh`. Expected: không có vi phạm. Có vi phạm: dừng và báo phiên điều phối kèm dòng bị bắt (trang 0026 để mở chính sách cho qua); không đổi cách viết chuỗi để tránh kiểm tra.

- [ ] **Step 3: Viết test (hỏng trước)**

`deploy/test/seed-identity.test.ts`, Keycloak thật từ `startTwoTenantKeycloak({ withUsers: false })`; test chạy `seed-identity.sh local` với `SEED_KEYCLOAK_URL`, `SEED_SECRETS_FILE` (file tạm do `ensure_secrets` sinh, thêm `KEYCLOAK_ADMIN_PASSWORD` của container), `SEED_SAMPLE_DATA_FILE` và `SEED_TENANTS_FILE` trỏ tới dữ liệu hai tenant:

- `realmsIsolateUsersWithTheSameEmail`: ba khẳng định của 0018 mục Confirmation, điểm đầu: mỗi realm một người dùng tên `an` cùng địa chỉ email; Admin API trả hai người dùng khác `id`; `SAMPLE_PASSWORD_ALPHA_AN` khác `SAMPLE_PASSWORD_BETA_AN`, và đăng nhập ở `alpha` bằng mật khẩu của `beta` thất bại trong khi bằng mật khẩu của `alpha` thành công.
- `sampleUsersComeFromSampleDataFile_IT01`: token của `an` ở `alpha` (qua client `test-token`) có `iss` bằng `issuer` của `alpha` trong file tenant, `sub` bằng `id` của `an` trong file dữ liệu mẫu, `aud` chứa `audience` của `alpha`.
- `seedIdentityIsIdempotent`: chạy hai lần; lần hai thoát 0, số người dùng và `id` không đổi.
- `clientSecretAndRedirectComeFromInputs`: sau khi chạy với `SEED_PUBLIC_SCHEME=https` và `SEED_PUBLIC_PORT` rỗng, client `wallet-web` của `alpha` chỉ nhận địa chỉ quay lại dưới `https://<host của alpha>/`, và bí mật của nó bằng giá trị trong file bí mật.
- `missingSecretStopsTheScript`: file bí mật thiếu `SAMPLE_PASSWORD_ALPHA_BINH`: thoát khác 0, nêu tên biến, không in giá trị nào khác.

- [ ] **Step 4: Viết `seed-identity.sh` và nối vào lát**

`slice.sh up` gọi `ensure_secrets` cho `.env.local` trước khi bật container, rồi chạy `seed-identity.sh local` sau khi Keycloak khoẻ.

- [ ] **Step 5: Kiểm trên lát, quét bí mật, commit**

Run: `bash scripts/slice.sh up` hai lần. Expected: cả hai thoát 0; lần hai không tạo người dùng mới. Run: `bash scripts/check.sh`. Expected: các test ở Step 3 chạy trong target `test` của `@wallet-platform/deploy`, đạt, và thoát 0 (0018 mục Confirmation: test nằm trong CI). Run: `mise exec -- gitleaks dir deploy` (tra lệnh con đúng của phiên bản đang khoá trước khi chạy). Expected: không có phát hiện ngoài file bị git bỏ qua; phát hiện trong `.env.local` là mong đợi, ghi tên luật mà không dán giá trị.

```bash
git commit -m "feat: seed sample users and client secret into keycloak"
```

### Task 6a: Service ví và sổ cái: khung, lược đồ, dữ liệu mẫu

**Topics:** `data/postgresql`, `backend-java/java-spring-boot`, `testing/integration-testing`

**Files:**

- Create: `services/wallet-ledger/pom.xml`, `services/wallet-ledger/README.md`, `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/LedgerApplication.java`, `services/wallet-ledger/src/main/resources/db/migration/V1__ledger_schema.sql`, `V2__append_only_guards.sql`, `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/sampledata/` (migration dữ liệu mẫu viết bằng Java, chỉ chạy khi bật bằng cấu hình), `libs/java/platform-support/` (`pom.xml`, `dev.walletplatform.support.tenants.TenantDirectory`, `TenantConfig`, test), `libs/java/test-support/` (`pom.xml`, `dev.walletplatform.testsupport.ContainerImages`, test), `deploy/postgres/init/02-ledger.sh`, các lớp test dưới `services/wallet-ledger/src/test/java/dev/walletplatform/ledger/schema/` và `.../ledger/health/`, `changes/stage-1/units/06a-ledger-schema.md`
- Delete: `libs/java/build-smoke/`
- Modify: `pom.xml`, `libs/java/platform-parent/pom.xml` (phiên bản thư viện mới), `scripts/lib/secrets.sh` (`LEDGER_DB_MIGRATION_PASSWORD`, `LEDGER_DB_APP_PASSWORD`), `deploy/compose/infra.yaml` (hai mật khẩu đó cho script khởi tạo của PostgreSQL), `docs/how-to/run-checks.md`, `docs/how-to/run-the-slice.md`, `docs/features/wallet-ledger/feature.yaml` (`status: in-progress`), `CLAUDE.md` (bản đồ thư mục)

**Interfaces:**

- Consumes: `tenants.local.yaml`, `sample-data.yaml`, `test-fixtures/two-tenants/` của Task 5a; `ensure_secrets` của Task 4.
- Produces: database `ledger`, role `ledger_migration` (chủ của database, chỉ Flyway dùng) và role `ledger_app` (tài khoản chạy của ứng dụng), tạo bởi `deploy/postgres/init/02-ledger.sh` từ hai mật khẩu ở mục "Bí mật". Test tích hợp gắn đúng script này vào container PostgreSQL của mình.
- Produces: các bảng, mọi bảng có `tenant_id`:
  - `account(id, tenant_id, type, owner_subject, wallet_number, currency, allow_negative, created_at)`, duy nhất `(tenant_id, wallet_number)` và `(tenant_id, owner_subject)` cho ví người dùng;
  - `ledger_transaction(id, tenant_id, kind, initiator_subject, idempotency_key, request_hash, reverses_transaction_id, note, created_at)`, `kind` thuộc `OPENING`, `TRANSFER`, `REVERSAL`, duy nhất `(tenant_id, initiator_subject, idempotency_key)` và duy nhất `(tenant_id, reverses_transaction_id)` (một giao dịch bị đảo nhiều nhất một lần; nhiều hàng để trống được); `note` để trống được, tối đa 140 ký tự;
  - `ledger_entry(id, tenant_id, transaction_id, account_id, direction, amount, created_at)`, `direction` thuộc `DEBIT`, `CREDIT`, `amount > 0`, `amount` kiểu số nguyên 64 bit;
  - `account_balance(account_id, tenant_id, balance, updated_at)`, `balance` kiểu số nguyên 64 bit;
  - `outbox_event(id, seq, event_id, tenant_id, event_type, message_key, payload, trace_parent, created_at, published_at)`; `seq` là số nguyên 64 bit tăng dần gán lúc chèn, `event_id` là UUID duy nhất, `trace_parent` để trống được.
- Produces: `TenantDirectory.load(Path file)`; `Optional<TenantConfig> TenantDirectory.byHost(String host)` (so không phân biệt hoa thường, bỏ phần cổng); `Optional<TenantConfig> TenantDirectory.byIssuer(String issuer)`; `TenantConfig(String id, String host, String displayName, String issuer, String issuerInternalUrl, String audience, String webClientId)`; tất cả trong artifact `dev.walletplatform:platform-support`. Sổ cái đọc file ở `WALLETPLATFORM_TENANTS_FILE`.
- Produces: `String ContainerImages.get(String name)` trong artifact `dev.walletplatform:test-support` (dòng "Hàm hỗ trợ test"); `deploy/versions.env` là đầu vào Nx của project này.
- Produces: hai điểm kiểm khoẻ `GET /actuator/health/liveness` và `GET /actuator/health/readiness` của `wallet-ledger`; `readiness` gồm kết nối PostgreSQL.

- [ ] **Step 1: Tra và khoá thư viện**

Tra phiên bản và cách dùng với Spring Boot đang khoá ở POM cha, ghi nguồn, khoá phiên bản ở POM cha:

- Flyway, driver PostgreSQL, Testcontainers (PostgreSQL), cách Spring Boot nối container test vào cấu hình, và cách cho Flyway dùng tài khoản khác nguồn dữ liệu của ứng dụng.
- Flyway có chạy migration viết bằng Java không, quy ước tên lớp, và cách chỉ chạy nó khi một cấu hình bật. Chạy được: dữ liệu mẫu nạp bằng migration Java đọc `sample-data.yaml` ở `WALLETPLATFORM_SAMPLE_DATA_FILE`. Không chạy được: dừng và báo (lựa chọn 21).
- Lịch sử migration của Flyway làm gì khi cờ đổi trên một cơ sở dữ liệu đã có, mỗi câu trả lời kèm hành động:
  - Cờ tắt sau khi migration dữ liệu mẫu đã chạy: Flyway có báo lỗi kiểm (validate) vì một migration đã áp không còn được tìm thấy không. Có: migration dữ liệu mẫu luôn được nạp và tự không làm gì khi cờ tắt, thay vì bị loại khỏi danh sách migration; ghi cách đã chọn. Không: ghi lại, dữ liệu đã nạp ở lại.
  - Cờ bật khi lịch sử đã có migration số cao hơn: Flyway báo lỗi, lặng lẽ bỏ qua, hay chạy migration số thấp hơn. Báo lỗi: giữ lỗi đó và ghi cách tạo lại cơ sở dữ liệu (`slice.sh down --volumes`) vào `docs/how-to/run-the-slice.md`. Lặng lẽ bỏ qua: ứng dụng tự kiểm lúc khởi động (cờ bật mà lịch sử không có migration dữ liệu mẫu) và dừng với thông báo nêu cách tạo lại. Chạy: ghi lại, test ở Step 2 khẳng định kết quả.
  - Sửa `sample-data.yaml` sau khi đã nạp: Flyway có chạy lại migration Java không (migration Java có checksum không). Không: ghi vào `run-the-slice.md` rằng đổi dữ liệu mẫu cần cơ sở dữ liệu mới. Có: dừng và báo, vì nạp lần hai mở thêm giao dịch `OPENING`.
- Thư viện đọc YAML đã có trong Spring Boot, để `TenantDirectory` và migration dữ liệu mẫu đọc file theo đường dẫn.
- Nhóm `liveness` và `readiness` của Spring Boot Actuator: cách bật ngoài K8s và cách thêm kiểm cơ sở dữ liệu vào `readiness`.

- [ ] **Step 2: Viết test (hỏng trước)**

Lược đồ, PostgreSQL thật trong container (`ContainerImages.get("POSTGRES_IMAGE")`, khởi tạo bằng `02-ledger.sh`):

- `migrationsApplyOnEmptyDatabase`: Flyway chạy hết trên PostgreSQL trong container.
- `ledgerEntryCannotBeUpdatedOrDeleted_IT18`: `UPDATE` và `DELETE` trên `ledger_entry` và `ledger_transaction` bằng `ledger_app` đều bị cơ sở dữ liệu từ chối.
- `ledgerTriggersRejectChangesForMigrationAccount_IT18`: lớp trigger kiểm riêng: kết nối bằng `ledger_migration` (có quyền `UPDATE`, `DELETE` trên bảng); `UPDATE` và `DELETE` trên hai bảng vẫn bị từ chối, và lỗi là lỗi do trigger nêu (thông điệp của trigger có tên bảng).
- `entryAmountMustBePositive`: chèn `amount` bằng 0 hoặc âm bị từ chối.
- `uniqueKeysIncludeTenant_IT17`: cùng `wallet_number` và cùng `idempotency_key` ở hai tenant chèn được; trùng trong một tenant bị từ chối.
- `transactionCanBeReversedOnlyOnce_IT18`: hai hàng `REVERSAL` cùng `tenant_id` và `reverses_transaction_id`: hàng thứ hai bị từ chối; nhiều hàng có `reverses_transaction_id` trống chèn được.
- `outboxSeqIncreasesWithInsertOrder`: ba hàng chèn lần lượt có `seq` tăng ngặt.
- `outboxEventIdIsUnique`: hai hàng cùng `event_id` bị từ chối.
- `sampleDataOpensWalletsByDoubleEntry_IT01`: chạy migration dữ liệu mẫu với file của `test-fixtures/two-tenants/` và `walletplatform.sample-data.tenants=alpha`; tenant `alpha` có hai ví với `owner_subject` bằng `id` trong file; mỗi ví có một giao dịch `OPENING`; tổng nợ bằng tổng có; số dư bằng `openingBalance` trong file; tài khoản `SYSTEM_TEST_FUNDS` âm đúng bằng tổng hai số dư; không có hàng nào của `beta`.
- `sampleDataIsOffByDefault`: không bật cấu hình thì không có hàng nào trong `account`.
- `sampleDataFlagChangeOnExistingDatabase`: trên cùng một cơ sở dữ liệu, migrate với cờ tắt, rồi khởi động lại với cờ bật, rồi tắt lại. Khẳng định đúng hành động đã chọn ở Step 1 cho từng lần đổi; không lần nào để lại một nửa dữ liệu mẫu hay nạp dữ liệu mẫu hai lần.
- `healthEndpointsReportReadiness`: hai điểm kiểm khoẻ trả 200 khi PostgreSQL chạy; khi PostgreSQL dừng, `readiness` trả 503 và `liveness` vẫn 200.

`sampleDataIsOffByDefault` và `sampleDataOpensWalletsByDoubleEntry_IT01` mỗi test dùng một cơ sở dữ liệu mới (container hoặc database riêng), vì lịch sử Flyway của test này đổi kết quả của test kia.

`platform-support`:

- `loadsEveryFieldOfTheTenantsFile`: đọc `deploy/tenants/tenants.local.yaml`, mọi trường của dòng "Cấu hình tenant" có giá trị.
- `byHostIgnoresCaseAndPort`: `ALPHA.localhost:8080` ra `alpha`; `unknown.localhost` ra rỗng.
- `startupFailsOnMissingOrInvalidTenantsFile`: thiếu file hoặc thiếu `issuer` thì `load` ném lỗi nêu đường dẫn và trường.

`test-support`:

- `containerImagesReadVersionsFile`: `ContainerImages.get("POSTGRES_IMAGE")` bằng giá trị trong `deploy/versions.env`; tên lạ thì ném lỗi nêu tên.

- [ ] **Step 3: Viết script tạo role, migration, `TenantDirectory` và khung ứng dụng**

Chặn sửa, xoá bằng hai lớp: quyền của `ledger_app` (không có `UPDATE`, `DELETE` trên hai bảng sổ cái) và trigger từ chối. Migration chạy bằng `ledger_migration`. Giá trị dữ liệu mẫu chỉ đọc từ `sample-data.yaml`, không lặp lại trong mã hay SQL.

- [ ] **Step 4: Chạy test, kiểm role trên lát**

Run: `mise exec -- mvn -q -pl services/wallet-ledger,libs/java/platform-support,libs/java/test-support -am verify`
Expected: mọi test ở Step 2 đạt. Run: `bash scripts/slice.sh down --volumes && bash scripts/slice.sh up`. Expected: thoát 0; danh sách role và database của PostgreSQL (lệnh ghi trong bản ghi) có `ledger_migration`, `ledger_app`, `ledger`.

- [ ] **Step 5: Xoá `build-smoke`, tài liệu, kiểm, commit**

Run: `bash scripts/check.sh`. Expected: thoát 0 sau khi xoá module tạm; `mise exec -- pnpm nx show projects` có `dev.walletplatform:wallet-ledger`, `dev.walletplatform:platform-support` và `dev.walletplatform:test-support`.

```bash
git commit -m "feat: add wallet-ledger service with append-only ledger schema"
```

### Task 6b: Cổng độ phủ, kiểm giá trị viết cứng, sổ cái chạy trong lát

**Files:**

- Create: `scripts/check-no-hardcoded-values.sh`, `docs/architecture/09-decisions/00NN-test-coverage-gate.md`, `services/wallet-ledger/Dockerfile` (tối thiểu), `deploy/compose/services.yaml`, `changes/stage-1/units/06b-quality-gates-and-ledger-container.md`
- Modify: `libs/java/platform-parent/pom.xml` (plugin đo độ phủ), `scripts/check.sh`, `scripts/slice.sh` (thêm `up --all`), `deploy/versions.env` (`JAVA_BASE_IMAGE`), `services/wallet-ledger/README.md`, `docs/architecture/09-decisions/0026-public-safety-check.md` (câu nhắc "Task 6 Step 6" nay là Task 6b Step 4; kết quả của bước đó), `docs/how-to/run-checks.md`, `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: `wallet-ledger`, `platform-support`, hai điểm kiểm khoẻ, database `ledger` và hai role của Task 6a; `tenants.local.yaml`, `sample-data.yaml` của Task 5a; `ensure_secrets` của Task 4.
- Produces: bước "coverage: java" và bước "source: no hard-coded tenant or image" trong `check.sh`; trang `00NN-test-coverage-gate.md` (Task 13 thêm phần TypeScript).
- Produces: `bash scripts/slice.sh up --all` dựng jar và đầu ra build của các service, rồi bật hạ tầng và mọi service đã có mục trong `deploy/compose/services.yaml` (Task 12, 13, 16a thêm mục của mình), và chờ điểm kiểm khoẻ `readiness` hoặc `/health/ready` của từng service như dòng "Điểm kiểm khoẻ".

- [ ] **Step 1: Tra tài liệu, viết trang quyết định về độ phủ**

Tra và ghi nguồn: công cụ đo độ phủ test cho Maven và cách đặt ngưỡng làm build hỏng; công cụ tương ứng cho dự án TypeScript dùng Vitest (Task 13 áp). Viết trang quyết định `00NN-test-coverage-gate.md`: công cụ, ngưỡng theo dòng và theo nhánh, phạm vi (mã chạy thật; không tính mã sinh và `test-support`), và lý do; ngưỡng không được hạ để qua kiểm tra. Tra image nền chính thức cho Java dùng trong Dockerfile tối thiểu; ghi tag và digest vào `JAVA_BASE_IMAGE`.

- [ ] **Step 2: Thêm bước "coverage: java" và chứng minh nó chặn được**

Bước đo độ phủ của mọi project Java có mã chạy thật và hỏng khi dưới ngưỡng. Run: `bash scripts/check.sh`. Expected: thoát 0; độ phủ của `wallet-ledger` và `platform-support` không dưới ngưỡng; thiếu thì viết thêm test. Chứng minh trên nhánh thử: thêm một lớp không có test vào `wallet-ledger` đủ để độ phủ xuống dưới ngưỡng, chạy lại. Expected: thoát khác 0 ở bước "coverage: java". Hoàn nguyên, dán kết quả.

- [ ] **Step 3: Thêm bước "source: no hard-coded tenant or image" và chứng minh nó chặn được (Proof IT-01)**

`scripts/check-no-hardcoded-values.sh` kiểm hai điều, in `file:dòng` của mỗi lần gặp và thoát 1 khi có:

- **Tenant và người dùng mẫu**, trong mã chạy thật (`services/*/src/main/`, `libs/*/*/src/main/`, và `src/` của project Node trừ file `*.spec.ts`, `*.test.ts`): `id`, `host` của mọi tenant trong `deploy/tenants/tenants*.yaml` và `test-fixtures/two-tenants/tenants.yaml`, và `id`, `walletNumber` của mọi người dùng trong hai file `sample-data.yaml`. So khớp nguyên từ (ranh giới từ ở hai bên) hoặc đúng nguyên một chuỗi literal, không khớp một phần của từ dài hơn.
- **Tham chiếu image**, trong mã chạy thật và cả mã test (`services/`, `libs/`, `apps/`, `deploy/test/`): phần tên image (trước dấu `:`) của mọi biến `*_IMAGE` trong `deploy/versions.env` đứng trước một nhãn hoặc digest.

Chứng minh trên nhánh thử, mỗi lần chạy `bash scripts/check.sh`:

- chuỗi `"alpha"` trong `LedgerApplication.java`: thoát 1 ở bước này và nêu `LedgerApplication.java`;
- thay bằng một từ dài hơn chứa nó (`"alphabet"`): bước này qua;
- một test của `wallet-ledger` ghi thẳng tên và nhãn của image PostgreSQL: thoát 1 và nêu file test đó.

Dán ba kết quả vào bản ghi dưới tiêu đề `### Proof IT-01`, kèm dòng `Kết quả: đạt`; hoàn nguyên.

- [ ] **Step 4: Dockerfile và mục trong lát**

Trước tiên: luật `unix-home-path` của `scripts/check-public-safety.sh` chặn mọi đường dẫn thư mục home viết nguyên văn, kể cả thư mục home của tài khoản mà image container tạo sẵn (0026). Hoặc Dockerfile và file Compose của task này không cần đường dẫn nào như vậy (ví dụ thư mục làm việc nằm ngoài thư mục home), hoặc task mở rộng luật theo trang quyết định 0026, kèm tự kiểm chứng minh mọi ca phải bị chặn của script vẫn bị chặn, kể cả các dạng `..`. Không làm được cách nào: dừng và báo.

Dockerfile tối thiểu chạy jar do Maven dựng trên `JAVA_BASE_IMAGE` (Task 22 chọn cách dựng cuối cùng). `deploy/compose/services.yaml` có mục `wallet-ledger` với `WALLETPLATFORM_TENANTS_FILE` và `WALLETPLATFORM_SAMPLE_DATA_FILE` trỏ tới file của `deploy/tenants/` gắn vào container, `walletplatform.sample-data.enabled=true`, `walletplatform.sample-data.tenants=alpha`, mật khẩu của `ledger_app` cho nguồn dữ liệu và của `ledger_migration` cho Flyway, và kiểm khoẻ ở `/actuator/health/readiness`. `slice.sh up --all` dựng jar bằng `mise exec -- mvn` (và, từ Task 13, đầu ra build của mỗi project Node có mục trong `services.yaml` bằng `mise exec -- pnpm nx build`) trước khi gọi `docker compose`, và dừng nếu bước dựng hỏng.

Run: `bash scripts/slice.sh up --all && bash scripts/slice.sh status`. Expected: `wallet-ledger` khoẻ; hai ví của `alpha` có số dư mẫu (truy vấn ghi trong bản ghi). Ghi mức dùng bộ nhớ của container `wallet-ledger`.

- [ ] **Step 5: Tài liệu, kiểm, commit**

Run: `bash scripts/check.sh`. Expected: thoát 0.

```bash
git commit -m "build: add coverage and hard-coded value gates, run the ledger in the slice"
```

### Task 7: Ghi bút toán kép và các bất biến

**Topics:** `data/acid-transactions`, `testing/unit-testing`, `fintech/e-wallet`

**Files:**

- Create: `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/posting/` (`LedgerPostingService`, `PostingRequest`, `PostingLine`, `PostedTransaction`, các ngoại lệ miền), test dưới `src/test/java/dev/walletplatform/ledger/posting/`, `changes/stage-1/units/07-ledger-posting.md`

**Interfaces:**

- Consumes: các bảng của Task 6a; `ContainerImages` của `dev.walletplatform:test-support` cho test tích hợp.
- Produces:
  - `PostedTransaction LedgerPostingService.post(PostingRequest request)`: chạy trong một giao dịch cơ sở dữ liệu do bên gọi mở hoặc tự mở;
  - `PostingRequest(String tenantId, TransactionKind kind, String initiatorSubject, String idempotencyKey, String requestHash, UUID reversesTransactionId, String note, List<PostingLine> lines)`; `reversesTransactionId` và `note` để `null` được, `note` ghi vào cột `ledger_transaction.note`;
  - `PostingLine(UUID accountId, Direction direction, long amount)`;
  - `PostedTransaction(UUID transactionId, Instant createdAt)`;
  - ngoại lệ `UnbalancedPostingException`, `InsufficientFundsException`, `BalanceLimitExceededException`, `AccountNotFoundException`, `DuplicateIdempotencyKeyException` (khoá `(tenantId, initiatorSubject, idempotencyKey)` đã có giao dịch; ném trước khi kiểm số dư), `AlreadyReversedException` (giao dịch gốc đã có giao dịch đảo; sinh từ khoá duy nhất `(tenant_id, reverses_transaction_id)` của Task 6a, nên đúng cả khi hai lệnh đảo chạy đồng thời);
  - `PostedTransaction LedgerPostingService.reverse(String tenantId, UUID transactionId, String initiatorSubject, String idempotencyKey)`;
  - hằng số `Money.MAX_AMOUNT = 9007199254740991L` (0025 điểm 1).

- [ ] **Step 1: Tra tài liệu PostgreSQL**

Tra và ghi nguồn trong trang `acid-transactions`:

- Khoá hàng (`SELECT ... FOR UPDATE` và các mức khác) và mức cô lập của giao dịch; chọn mức cô lập và ghi lý do.
- Hai giao dịch cùng chèn một giá trị của khoá duy nhất: giao dịch sau chờ giao dịch trước kết thúc hay báo lỗi ngay; và sau lỗi vi phạm khoá duy nhất, giao dịch hiện tại còn dùng được không (có cần giao dịch mới, điểm lưu `SAVEPOINT`, hay cách chèn bỏ qua khi trùng). Câu trả lời quyết định cách Task 8 đọc lại giao dịch đã có.
- Cách PostgreSQL phát hiện khoá chéo và mã lỗi SQLSTATE của nó; test `oppositeTransfersDoNotDeadlock` khẳng định không có lỗi mang mã đó.

- [ ] **Step 2: Viết test đơn vị cho luật (hỏng trước)**

- `rejectsUnbalancedLines_IT13`: tổng nợ khác tổng có thì ném `UnbalancedPostingException`, không ghi gì.
- `rejectsFewerThanTwoLines`, `rejectsNonPositiveAmount`, `rejectsLinesAcrossTenants`.
- `rejectsAmountAboveMaxAmount`: một dòng có `amount` bằng `9007199254740992` bị từ chối; `9007199254740991` được nhận.

- [ ] **Step 3: Viết test tích hợp (hỏng trước)**

- `postWritesEntriesAndBalancesInOneTransaction_IT13`.
- `overdraftIsRejectedAndNothingIsWritten_IT12`: ví có 100, ghi nợ 101: `InsufficientFundsException`; số hàng của `ledger_entry` và số dư không đổi.
- `systemTestFundsMayGoNegative`.
- `creditAboveBalanceLimitIsRejected`: ví người dùng có `9007199254740981`; ghi có 11: `BalanceLimitExceededException`, không ghi gì; ghi có 10: được nhận, số dư bằng `9007199254740991`.
- `failureAfterEntriesRollsEverythingBack_IT14`: chèn lỗi giả sau khi ghi bút toán và trước khi cập nhật số dư; sau đó không còn hàng nào của giao dịch.
- `reverseWritesMirrorEntries_IT18`: giao dịch đảo có `kind` là `REVERSAL`, trỏ tới giao dịch gốc, các dòng đổi chiều.
- `secondReversalIsRejected_IT18`: đảo lần hai cùng một giao dịch với một khoá chống trùng khác ném `AlreadyReversedException`, không ghi gì, số dư không đổi; hai lệnh đảo đồng thời thì đúng một lệnh thành công.
- `noteIsStoredWithTheTransaction`: `note` của `PostingRequest` đọc lại được từ `ledger_transaction`; `null` thì cột trống.
- `duplicateKeyIsDetectedBeforeBalanceCheck`: giao dịch với khoá `K` đã ghi và ví gửi đã về 0; `post` lần nữa với khoá `K` ném `DuplicateIdempotencyKeyException`, không ném `InsufficientFundsException`, không ghi gì.
- `concurrentDebitsNeverOverdraw` (Review Focus 1): ví có 1.000; 20 luồng cùng ghi nợ 100, mỗi luồng một khoá; đúng 10 lần thành công, số dư cuối bằng 0.
- `oppositeTransfersDoNotDeadlock` (Review Focus 1): A và B mỗi ví có 1.000.000; 50 cặp lệnh A sang B và B sang A, mỗi lệnh 1, chạy song song. Khẳng định: cả 100 lệnh thành công; không lệnh nào gặp lỗi khoá chéo (mã SQLSTATE tra ở Step 1); tổng hai số dư không đổi; số dư của A và B bằng 1.000.000.

- [ ] **Step 4: Viết `LedgerPostingService`**

Thứ tự trong một giao dịch: (1) chèn hàng `ledger_transaction`, để khoá chống trùng được giữ trước mọi việc khác; trùng khoá thì ném `DuplicateIdempotencyKeyException`; (2) khoá các hàng `account_balance` liên quan theo thứ tự `account_id` tăng dần; (3) kiểm số dư không âm và không vượt `Money.MAX_AMOUNT`; (4) chèn `ledger_entry`; (5) cập nhật số dư. Thứ tự khoá là điều `oppositeTransfersDoNotDeadlock` kiểm; việc giữ khoá trước khi kiểm số dư là điều `duplicateKeyIsDetectedBeforeBalanceCheck` kiểm.

- [ ] **Step 5: Chạy test**

Run: `mise exec -- mvn -q -pl services/wallet-ledger -am verify`
Expected: đạt; các test đồng thời chạy 20 lần liên tiếp không hỏng lần nào (dán lệnh lặp và kết quả).

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add double-entry posting with balance and append-only invariants"
```

### Task 8: Lệnh chuyển tiền và khoá chống trùng

**Files:**

- Create: `contracts/errors/error-codes.yaml`, `libs/java/platform-support/src/main/java/dev/walletplatform/support/errors/` (`ErrorCatalog`, `ErrorEntry`), `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/web/ProblemAdvice.java`, `.../ledger/web/LedgerErrorCode.java`, `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/transfer/` (`TransferService`, `TransferCommand`, `TransferResult`, `TransferController`, `WalletController`), `.../ledger/security/CallerContext.java`, test dưới `src/test/java/dev/walletplatform/ledger/transfer/`, `.../ledger/web/` và dưới `libs/java/platform-support/src/test/`, `changes/stage-1/units/08-transfer-api.md`
- Modify: `services/wallet-ledger/pom.xml` và `libs/java/platform-parent/pom.xml` (thư viện kiểm OpenAPI, công cụ chèn độ trễ), `libs/java/platform-support/pom.xml` (khai `contracts/errors/` là thư mục tài nguyên), cấu hình Nx của `dev.walletplatform:platform-support` (`contracts/errors/` là đầu vào), `deploy/versions.env` (`LATENCY_PROXY_IMAGE`)

**Interfaces:**

- Consumes: `LedgerPostingService.post` của Task 7; `wallet-ledger-v1.yaml` của Task 3.
- Produces:
  - `TransferResult TransferService.transfer(TransferCommand command)`;
  - `TransferCommand(String tenantId, String initiatorSubject, String idempotencyKey, String toWalletNumber, long amount, String currency, String note)`;
  - `TransferResult(UUID transferId, boolean replayed, String fromWalletNumber, String toWalletNumber, long amount, String currency, String note, Instant createdAt)`; khi gửi lại, mọi trường đọc từ giao dịch đã ghi, kể cả `note`;
  - `POST /v1/transfers` và `GET /v1/wallets/me` đúng như file OpenAPI. Ở task này tenant và người gọi lấy từ `CallerContext(String tenantId, String subject)` mà test tự đặt; không có `CallerContext` thì trả 401 `UNAUTHENTICATED`, không có giá trị mặc định. Task 9 nối nó với token.
  - `contracts/errors/error-codes.yaml` với mọi mã của dòng "Danh mục mã lỗi"; `ErrorCatalog.load()`, `int ErrorCatalog.status(String code)`, `String ErrorCatalog.message(String code, Locale locale)` trong artifact `dev.walletplatform:platform-support`. Mọi lỗi của sổ cái ra dạng `application/problem+json` với `code` qua `ProblemAdvice`; mã trạng thái lấy từ danh mục; `title` và `detail` theo `Accept-Language`, mặc định tiếng Việt. Enum `LedgerErrorCode` liệt kê mọi mã sổ cái có thể trả. Task 9, 12 và 14 dùng lại các thứ này.
  - Giới hạn thời gian của lời gọi tới PostgreSQL gồm hai cấu hình: `walletplatform.database.statement-timeout` (mặc định 2 giây), do máy chủ PostgreSQL áp, chặn câu lệnh chạy lâu hay chờ khoá; `walletplatform.database.socket-timeout` (mặc định 3 giây), do driver ở phía service áp, chặn mạng hay máy chủ không trả lời, điều giới hạn thứ nhất không thấy được. Quá một trong hai thì trả 503 `DEPENDENCY_TIMEOUT`.

- [ ] **Step 1: Tra tài liệu**

Tra và ghi nguồn: cách đặt giới hạn thời gian cho câu lệnh và cho việc chờ khoá của PostgreSQL qua cấu hình nguồn dữ liệu của Spring Boot; cách đặt giới hạn thời gian đọc socket của driver PostgreSQL, đơn vị của nó, và điều xảy ra với kết nối cùng giao dịch đang mở khi quá hạn; công cụ mà Testcontainers đề xuất để chèn độ trễ giữa service và một phụ thuộc chạy trong container (dùng ở test này và ở Task 9, 10, 11, 12, 13, 14), ghi image của nó vào `LATENCY_PROXY_IMAGE`; thư viện kiểm câu trả lời theo OpenAPI cho Java; tài liệu Spring về Problem Details; tài liệu Maven Resources Plugin về khai một thư mục ngoài module làm tài nguyên.

- [ ] **Step 2: Viết test của service (hỏng trước)**

- `transferMovesMoney_IT04`: An có 1.000.000, chuyển 150.000 cho Bình: số dư 850.000 và 350.000; một giao dịch `TRANSFER` với hai dòng.
- `sameKeySameBodyIsReplayed_IT16`: gọi hai lần cùng khoá: lần hai có `replayed` là `true`, cùng `transferId`; sổ cái có một giao dịch; An bị trừ một lần.
- `sameKeyDifferentBodyIsRejected`: mã lỗi `IDEMPOTENCY_KEY_REUSED`, không ghi gì.
- `sameKeyInTwoTenantsIsTwoTransfers_IT17`.
- `concurrentSameKeyWritesOnce` (Review Focus 2): ví gửi có 1.000.000; 10 luồng cùng khoá, cùng nội dung, số tiền 150.000: đúng một giao dịch; cả 10 lời gọi trả cùng `transferId`, không lời gọi nào ném lỗi không được xử lý.
- `concurrentSameKeyWritesOnceWhenBalanceEqualsAmount_IT16` (Review Focus 2): ví gửi có đúng 150.000; 10 luồng cùng khoá, cùng nội dung, số tiền 150.000. Khẳng định: cả 10 lời gọi trả cùng `transferId`; không lời gọi nào nhận `INSUFFICIENT_FUNDS`; sổ cái có đúng một giao dịch `TRANSFER`; số dư cuối của ví gửi bằng 0.
- `rejectedTransferReleasesTheKey_IT16` (0025 điểm 7): ví gửi có 100.000, chuyển 150.000 với khoá `K`: `INSUFFICIENT_FUNDS`. Trường hợp một: ví gửi nhận thêm 100.000 rồi gửi lại cùng khoá `K`, cùng nội dung: thành công với `replayed` là `false` (201 ở lớp HTTP); sổ cái có đúng một giao dịch `TRANSFER` mang khoá `K`; số dư ví gửi bằng 50.000. Trường hợp hai, dữ liệu mới: không nạp thêm, gửi lại khoá `K` với số tiền 80.000: thành công như trên, không nhận `IDEMPOTENCY_KEY_REUSED`; số dư ví gửi bằng 20.000.
- `concurrentSameKeyRejectedLeavesNoKeyAndNoEntries_IT12` (0025 điểm 7): ví gửi có 100.000; 2 luồng cùng khoá, cùng nội dung, số tiền 150.000, luồng thứ hai tới khi luồng thứ nhất chưa kết thúc. Khẳng định: cả hai nhận `INSUFFICIENT_FUNDS`; không còn hàng `ledger_transaction` nào mang khoá đó; số hàng của `ledger_entry` và số dư hai ví không đổi.
- `recipientInOtherTenantIsNotFound_IT11`: `WALLET_NOT_FOUND`, sổ cái của cả hai tenant không đổi.
- `transferToOwnWalletIsRejected`: `SAME_WALLET`.
- `insufficientFundsWritesNothing_IT12`: `INSUFFICIENT_FUNDS`.
- `recipientBalanceLimitIsEnforced`: ví nhận có `9007199254740891`, chuyển 101: `BALANCE_LIMIT_EXCEEDED`, không ghi gì; chuyển 100: thành công, ví nhận có `9007199254740991`.

- [ ] **Step 3: Viết test của lớp HTTP (hỏng trước)**

- `returns201ThenReplays200WithHeader_IT15_IT16`.
- `missingIdempotencyKeyIs400_IT15`: 400 `IDEMPOTENCY_KEY_REQUIRED`; `malformedIdempotencyKeyIs400` (65 ký tự; có dấu cách): 400 `IDEMPOTENCY_KEY_INVALID`.
- Bảng số tiền ở biên (Review Focus 5): `0`, `-1`, `1.5`, `"abc"`, `9007199254740992`, `9223372036854775808`, thiếu trường: đều 400 `INVALID_AMOUNT`; `9007199254740991` với ví gửi có đúng số đó và ví nhận có số dư 0 (hai ví do test tạo, không phải ví mẫu): 201, và ví nhận có `9007199254740991`. `currency` là `USD`: 400 `UNSUPPORTED_CURRENCY`; thiếu `currency` hoặc `currency` không phải chuỗi: 400 `INVALID_CURRENCY`. Thiếu `toWalletNumber`, `toWalletNumber` là `12345` hoặc `abcdefghij`: 400 `INVALID_WALLET_NUMBER`. Thân không phải JSON: 400 `MALFORMED_BODY`. Sau mỗi trường hợp lỗi, số hàng của `ledger_entry` không đổi.
- `noteLongerThan140IsRejected`: `note` 141 ký tự: 400 `INVALID_NOTE`; 140 ký tự: 201.
- `noteIsReturnedAndReplayed_IT16`: câu trả lời 201 có `note` đã gửi; gửi lại cùng khoá trả 200 với cùng `note`; cùng khoá mà `note` khác: 422 `IDEMPOTENCY_KEY_REUSED`; lệnh không có `note` thì câu trả lời không có trường đó.
- `callWithoutCallerContextIs401`: 401 `UNAUTHENTICATED`.
- `errorsAreLocalised_IT06`: cùng một lỗi `INSUFFICIENT_FUNDS` trả `title` tiếng Việt khi không có `Accept-Language`, tiếng Anh với `Accept-Language: en`; `code` giống nhau; câu chữ bằng câu trong `error-codes.yaml`.
- `everyEmittedCodeIsInCatalog`: mỗi giá trị của `LedgerErrorCode` có trong danh mục; mã trạng thái mà sổ cái trả cho mã đó bằng `status` của danh mục.
- `lockWaitBeyondStatementTimeoutReturnsDependencyTimeout`: `statement-timeout` đặt 1 giây; một giao dịch khác giữ khoá hàng số dư của ví gửi. Khẳng định: 503 `DEPENDENCY_TIMEOUT` trong không quá 1,5 giây; số hàng của `ledger_entry` không đổi.
- `slowDatabaseReturnsDependencyTimeoutWithinConfiguredTime`: `socket-timeout` đặt 1 giây trong test, `statement-timeout` giữ mặc định; độ trễ 3 giây chèn giữa service và PostgreSQL bằng công cụ của Step 1. Khẳng định: câu trả lời 503 `DEPENDENCY_TIMEOUT` tới trong không quá 1,5 giây; số hàng của `ledger_entry` không đổi.
- `responsesMatchOpenApi`: mỗi câu trả lời của các test trên hợp lệ theo `wallet-ledger-v1.yaml`.
- `walletMeReturnsOwnBalance_IT03`.

`platform-support`:

- `catalogEntriesHaveStatusAndBothLanguages_IT06`: mỗi mục của `error-codes.yaml` có `status` từ 400 tới 599 và `messages.vi`, `messages.en` khác rỗng; tập mã đúng bằng tập mã của dòng "Danh mục mã lỗi".

- [ ] **Step 4: Viết danh mục lỗi, service và controller**

Sổ cái không có file thông điệp lỗi riêng; mọi câu chữ của lỗi lấy từ `ErrorCatalog`. `request_hash` là băm của nội dung lệnh đã chuẩn hoá (số ví nhận, số tiền, đơn vị tiền, `note`); so nó khi gặp lại khoá. Khi `LedgerPostingService.post` ném `DuplicateIdempotencyKeyException` (khoá được giữ trước khi kiểm số dư, Task 7 Step 4), `TransferService` đọc giao dịch đã ghi theo cách mà Task 7 Step 1 tra ra (giao dịch mới, điểm lưu, hay cách chèn bỏ qua khi trùng), rồi trả nó với `replayed` là `true` nếu `request_hash` khớp, hoặc `IDEMPOTENCY_KEY_REUSED` nếu không. Khi lần đầu đã được ghi, lời gọi thua cuộc đua không bao giờ tới bước kiểm số dư.

- [ ] **Step 5: Chạy test**

Run: `mise exec -- mvn -q -pl services/wallet-ledger,libs/java/platform-support -am verify`
Expected: đạt; `concurrentSameKeyWritesOnce` và `concurrentSameKeyWritesOnceWhenBalanceEqualsAmount_IT16` mỗi test chạy 20 lần liên tiếp không hỏng (dán lệnh lặp và kết quả).

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add transfer command with idempotency key and error catalog"
```

### Task 9: Xác thực token và tenant từ issuer

**Topics:** `architecture/multi-tenant`

**Files:**

- Create: cấu hình bảo mật và bộ dựng `CallerContext` từ token trong `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/security/`, `libs/java/test-support/src/main/java/dev/walletplatform/testsupport/TwoTenantKeycloak.java`, test dưới `services/wallet-ledger/src/test/java/dev/walletplatform/ledger/security/` và dưới `libs/java/test-support/src/test/`, `changes/stage-1/units/09-ledger-security.md`
- Modify: `services/wallet-ledger/pom.xml`, `libs/java/test-support/pom.xml`, `libs/java/platform-parent/pom.xml` (phiên bản thư viện mới, nếu có), `.../ledger/web/ProblemAdvice.java` và `LedgerErrorCode.java` của Task 8 (lỗi xác thực và Keycloak quá hạn), `services/wallet-ledger/README.md`

**Interfaces:**

- Consumes: `TenantDirectory` của Task 6a; `CallerContext`, `ErrorCatalog`, `ProblemAdvice`, `LedgerErrorCode` của Task 8; hai file realm và `test-fixtures/two-tenants/` của Task 5a.
- Produces: lớp `TwoTenantKeycloak` của `dev.walletplatform:test-support` theo dòng "Hàm hỗ trợ test": nạp hai file realm của `deploy/keycloak/realms/`, cùng realm `untrusted`, ba client thử và người dùng của `test-fixtures/two-tenants/` vào một container, mật khẩu sinh ngẫu nhiên trong tiến trình test. Task 12 dùng lại nó.
- Produces: `CallerContext(String tenantId, String subject)` dựng từ token đã xác thực: `tenantId` là tenant có `issuer` bằng `iss` của token; `subject` là `sub`. Khoá công khai được tải qua `issuerInternalUrl` của tenant; giới hạn thời gian của lời gọi tới Keycloak là cấu hình `walletplatform.identity.fetch-timeout` (mặc định 2 giây), quá hạn thì 503 `DEPENDENCY_TIMEOUT`. Lỗi do Spring Security sinh ra (401) cũng đi qua `ErrorCatalog` và có cùng định dạng với lỗi khác.

- [ ] **Step 1: Tra tài liệu**

Tra và ghi nguồn: tài liệu Spring Security về resource server với nhiều issuer tin cậy (0018 nêu `fromTrustedIssuers` cho bản phản ứng; tìm bản tương ứng cho ứng dụng servlet), kiểm audience, độ lệch đồng hồ cho phép khi kiểm `exp`, giới hạn thời gian khi tải khoá công khai; và việc dựng bộ giải mã cho mỗi issuer tin cậy tải khoá ở một địa chỉ khác `issuer` (`issuerInternalUrl`) mà vẫn so `iss` với `issuer`. Làm được: dùng cách đó. Không làm được: dừng và báo (lựa chọn 19).

- [ ] **Step 2: Viết test (hỏng trước), với Keycloak thật từ `TwoTenantKeycloak`**

- `tokenFromAlphaResolvesTenantAlpha`.
- `tokenFromUntrustedIssuerIs401`: `untrustedIssuerToken()`, token ký bởi một realm không có trong danh sách.
- `tokenWithoutExpectedAudienceIs401`: biến thể `NO_AUDIENCE`.
- `expiredTokenIs401`: biến thể `EXPIRED`; độ lệch đồng hồ cho phép của bộ kiểm đặt bằng 0 trong test (tra cách đặt ở Step 1).
- `noTokenIs401_IT09`: mã lỗi `UNAUTHENTICATED`.
- `callerOnlySeesOwnWallet`: token của Bình gọi `GET /v1/wallets/me` thấy ví của Bình.
- `everyRepositoryQueryFiltersByTenant`: với dữ liệu của `test-fixtures/two-tenants/`, nơi hai người dùng `an` của `alpha` và `beta` có cùng số ví, token của `alpha` không bao giờ đọc được hàng của `beta` (lặp qua mọi phương thức đọc công khai của kho dữ liệu).
- `slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime`: `fetch-timeout` đặt 1 giây; độ trễ 3 giây chèn giữa service và Keycloak bằng công cụ của Task 8 Step 1; chưa có khoá nào trong bộ đệm. Khẳng định: câu trả lời 503 `DEPENDENCY_TIMEOUT` tới trong không quá 1,5 giây.
- `authenticationErrorsAreLocalised_IT06`: lỗi 401 của `noTokenIs401_IT09` là `application/problem+json` với `title` tiếng Việt khi không có `Accept-Language`, tiếng Anh với `Accept-Language: en`, bằng câu trong `error-codes.yaml`.
- `healthEndpointsNeedNoToken`: hai điểm kiểm khoẻ của Task 6a trả 200 khi không có token; mọi đường dẫn khác của Actuator thì không mở.

`test-support`:

- `twoTenantKeycloakIssuesTokens`, `twoTenantKeycloakIssuesInvalidVariants`: như hai test cùng tên của `@wallet-platform/test-support` ở Task 5a.

- [ ] **Step 3: Viết `TwoTenantKeycloak` và cấu hình bảo mật**

Chạy `bash scripts/check-public-safety.sh` ngay khi có bản nháp đầu tiên của `TwoTenantKeycloak` trong vùng chờ commit; có vi phạm thì xử lý như Task 5a Step 2.

Danh sách issuer tin cậy đọc từ `TenantDirectory`; không có đường nào tin một issuer ngoài danh sách. Các test của Task 8 vẫn đạt.

- [ ] **Step 4: Chạy test, tài liệu, kiểm, commit**

Run: `mise exec -- mvn -q -pl services/wallet-ledger,libs/java/test-support -am verify`
Expected: đạt; độ phủ không dưới ngưỡng. Run: `bash scripts/slice.sh up --all`, rồi gọi `GET /v1/wallets/me` của sổ cái không có token, từ một container trong mạng của lát. Expected: container khoẻ; 401 `UNAUTHENTICATED`.

```bash
git commit -m "feat: resolve tenant from token issuer in the ledger"
```

---

## Tuần 3: sự kiện, cổng, thông báo, giao diện

### Task 10: Outbox và phát sự kiện ra Kafka

**Topics:** `messaging/kafka`, `messaging/event-driven-design`, `distributed-systems/eventual-consistency`

**Files:**

- Create: `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/` (`OutboxWriter`, `OutboxRelay`, `TransferCompletedMapper`, `TransferEventSerializer`, `PlainProtobufTransferEventSerializer`), test dưới `src/test/java/dev/walletplatform/ledger/outbox/`, `deploy/kafka/create-topics.sh`, `changes/stage-1/units/10-outbox-kafka.md`
- Modify: `services/wallet-ledger/pom.xml` và `libs/java/platform-parent/pom.xml` (Spring for Apache Kafka, `contracts-events`), `TransferService` (ghi outbox trong cùng giao dịch), `deploy/compose/infra.yaml` (chạy `create-topics.sh` sau khi Kafka khoẻ), `deploy/compose/services.yaml` (địa chỉ Kafka của `wallet-ledger`), `scripts/slice.sh` (container chạy một lần), `services/wallet-ledger/README.md`, `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: `TransferCompleted` của Task 3; bảng `outbox_event` của Task 6a; mục `wallet-ledger` của lát (Task 6b). Task này chưa cần registry: Task 11 thêm nó sau cấu hình `walletplatform.outbox.serializer`.
- Produces: `deploy/kafka/create-topics.sh` tạo topic `wallet.transfer-completed.v1`, chạy bằng công cụ có trong `KAFKA_IMAGE`, đọc địa chỉ từ `KAFKA_BOOTSTRAP_SERVERS`, chạy lại không đổi gì. Task 23b chạy đúng script này trong cụm.
- Produces: quy ước cho container chạy một lần của lát, mang nhãn Compose `wallet-platform.one-shot=true` (ở đây là container tạo topic; Task 11 thêm container đăng ký lược đồ). `slice.sh up` chờ mọi container thường báo khoẻ và mọi container chạy một lần kết thúc với mã 0, trong cùng giới hạn thời gian; mã khác 0 thì `up` thoát khác 0, nêu tên container và in log của nó. `slice.sh status` in container chạy một lần là "đã xong" hoặc "hỏng (mã N)".
- Produces: mỗi lệnh chuyển thành công có đúng một hàng `outbox_event` với `event_type` là `walletplatform.wallet.v1.TransferCompleted`, `message_key` là `<tenant_id>:<to_wallet_number>`, `payload` là message Protobuf đã mã hoá không có khung, `trace_parent` để trống (Task 20 điền). `OutboxRelay` gửi hàng chưa phát lên topic `wallet.transfer-completed.v1` kèm header `event-id` (giá trị là cột `outbox_event.event_id`, cũng là `event_id` trong message; `OutboxWriter` sinh UUID một lần và ghi nó vào cả cột lẫn message) và `event-type` (bằng `event_type`), không đặt header `traceparent`, rồi ghi `published_at`. Giá trị của message là đầu ra của `byte[] TransferEventSerializer.serialize(byte[] payload)`; bản cài chọn bằng cấu hình `walletplatform.outbox.serializer`: `plain` (`PlainProtobufTransferEventSerializer`, trả nguyên `payload`) ở task này, `registry` do Task 11 thêm khi registry chạy từ chặng 1. Bảo đảm: ít nhất một lần; `event_id` không đổi giữa các lần gửi lại; mỗi lúc một tiến trình chuyển tiếp hoạt động; hàng được gửi theo `seq` tăng dần; một lần gửi hỏng làm dừng lô (0025 điểm 13). Cấu hình: `walletplatform.outbox.poll-interval` (mặc định 1 giây), `walletplatform.outbox.batch-size` (mặc định 100), `walletplatform.outbox.send-timeout` (mặc định 5 giây).

- [ ] **Step 1: Tra tài liệu**

Tra và ghi nguồn: Spring for Apache Kafka (gửi có xác nhận, cấu hình giới hạn thời gian gửi của bên phát); Testcontainers cho Kafka và cách tạm dừng một container trong test; tài liệu PostgreSQL về khoá giữ được cho "một tiến trình chuyển tiếp hoạt động" (khoá tư vấn theo phiên hay theo giao dịch, hay khoá hàng của một bảng điều phối), và khoá được nhả thế nào khi tiến trình chết hoặc mất kết nối.

- [ ] **Step 2: Viết test (hỏng trước)**

- `transferWritesOutboxRowInSameTransaction_IT19`.
- `rolledBackTransferLeavesNoOutboxRow_IT19`: dùng lỗi giả của Task 7.
- `replayedTransferWritesNoSecondEvent_IT16`.
- `relayPublishesProtobufWithHeaders_IT20`: bên nghe test đọc được message, giải mã thành `TransferCompleted` với mười trường đúng; header `event-id` bằng `event_id` của message và bằng cột `event_id` của hàng; header `event-type` bằng `walletplatform.wallet.v1.TransferCompleted`; không có header `traceparent`.
- `transferSucceedsWhileKafkaIsDown` (Review Focus 3): dừng container Kafka; lệnh chuyển trả 201 trong giới hạn thời gian; bật lại Kafka; sự kiện tới.
- `relayCrashAfterSendRepublishesSameEventId` (Review Focus 3): cho tiến trình chuyển tiếp dừng sau khi gửi và trước khi ghi `published_at`; lần chạy sau gửi lại; hai message có cùng `event-id`.
- `onlyOneRelayIsActiveAtATime`: hai bản `OutboxRelay` cùng chạy trên một cơ sở dữ liệu với 50 hàng chưa phát. Khẳng định: trong lúc bản thứ nhất giữ khoá, bản thứ hai không gửi message nào; dừng bản thứ nhất thì bản thứ hai nhận khoá trong hai chu kỳ quét và gửi phần còn lại; tổng cộng mỗi hàng được gửi đúng một lần.
- `relaySendsInSeqOrder`: 20 hàng cùng `message_key`; thứ tự message trên partition bằng thứ tự `seq`.
- `failedSendStopsTheBatch`: lần gửi hàng thứ 2 của lô hỏng (bên phát giả ném lỗi một lần). Khẳng định: trong chu kỳ đó hàng thứ 3 trở đi không được gửi và không có `published_at`; chu kỳ sau gửi hàng 2 rồi hàng 3 theo đúng thứ tự.
- `slowKafkaSendTimesOutAndRowStaysUnpublished`: `send-timeout` đặt 1 giây; tạm dừng container Kafka. Khẳng định: lần gửi hỏng trong không quá 1,5 giây kể từ lúc gửi; hàng giữ `published_at` trống; sau khi Kafka chạy lại, chu kỳ sau gửi hàng đó.
- `publishLatencyStaysWithinPollIntervalPlusSendTimeout`: ứng dụng chạy trong test với cấu hình mặc định, PostgreSQL và Kafka thật; gọi `TransferService.transfer` 20 lần; với mỗi lệnh, đo từ lúc lời gọi trả về tới lúc bên nghe test nhận message có `event-id` tương ứng. Khẳng định: giá trị lớn nhất không quá `poll-interval` cộng `send-timeout` (6 giây). Test in trung vị và giá trị lớn nhất.

- [ ] **Step 3: Viết `OutboxWriter`, `OutboxRelay`, `PlainProtobufTransferEventSerializer`**

Tiến trình chuyển tiếp không cập nhật bảng sổ cái; nó chỉ cập nhật `outbox_event.published_at` (bảng này không thuộc phạm vi chỉ-ghi-thêm của IT-18; ghi rõ trong trang `event-driven-design`). Thử lại của tiến trình chuyển tiếp là chu kỳ quét sau, không có vòng thử lại riêng và không có số lần tối đa (0025 điểm 12).

- [ ] **Step 4: Chạy test, đo độ trễ phát, tài liệu, commit**

Run: `mise exec -- mvn -q -pl services/wallet-ledger -am verify`
Expected: đạt; ghi trung vị và giá trị lớn nhất mà `publishLatencyStaysWithinPollIntervalPlusSendTimeout` in; vượt thì dừng và báo. Phép đo nằm trong test tích hợp vì lát không có cách lấy token ngoài đăng nhập bằng trình duyệt. Run: `bash scripts/slice.sh up --all`. Expected: thoát 0; `wallet-ledger` khoẻ; `status` in container tạo topic là "đã xong"; danh sách topic của Kafka có `wallet.transfer-completed.v1`; log của `wallet-ledger` không có lỗi nối Kafka. Cho `create-topics.sh` thoát 1 trên bản làm việc rồi chạy lại `up`. Expected: thoát khác 0 và nêu container đó; hoàn nguyên.

```bash
git commit -m "feat: publish transfer events through a transactional outbox"
```

### Task 11: Schema registry và chế độ tương thích

Task này làm theo đề xuất của 0020 (mục "Câu hỏi cho chủ dự án"): registry chạy từ chặng 1. Nếu trước task này chủ dự án đã chọn chặng 3: bỏ task, ghi một dòng vào bản ghi của Task 10; `walletplatform.outbox.serializer` giữ `plain`, và các task sau dùng message Protobuf không có khung của registry.

**Files:**

- Create: `contracts/registry/register-schemas.sh`, `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/RegistryTransferEventSerializer.java`, test dưới `services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/registry/`, `changes/stage-1/units/11-schema-registry.md`
- Modify: `deploy/compose/infra.yaml` (dịch vụ schema registry; một container chạy một lần theo quy ước của Task 10, chạy `register-schemas.sh` khi registry khoẻ và topic đã có), `deploy/compose/services.yaml` (`walletplatform.outbox.serializer=registry` và địa chỉ registry của `wallet-ledger`), `deploy/versions.env` (`SCHEMA_REGISTRY_IMAGE`), `services/wallet-ledger/pom.xml`, `libs/java/platform-parent/pom.xml` (phiên bản serializer; kho Maven của Confluent nếu tài liệu ghi gói không có trên Maven Central), `services/wallet-ledger/README.md`, `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: `TransferEventSerializer` và `deploy/kafka/create-topics.sh` của Task 10.
- Produces: `contracts/registry/register-schemas.sh`: đọc `SCHEMA_REGISTRY_URL`, đặt `BACKWARD_TRANSITIVE` cho subject của topic rồi đăng ký lược đồ của `contracts/events/`, chạy lại không đổi gì, chỉ dùng công cụ có trong image chạy nó. Task 23b chạy đúng script này trong cụm.
- Produces: giới hạn thời gian của lời gọi từ tiến trình chuyển tiếp tới registry là cấu hình `walletplatform.schema-registry.request-timeout` (mặc định 2 giây); quá hạn là một lần gửi hỏng: hàng giữ nguyên chưa gửi và chu kỳ sau thử lại (0025 điểm 12).
- Produces: `RegistryTransferEventSerializer` (bản cài `registry` của `TransferEventSerializer`); `OutboxRelay` và `OutboxWriter` không đổi. Subject của topic `wallet.transfer-completed.v1` ở chế độ `BACKWARD_TRANSITIVE`; message trên topic theo định dạng khung của Confluent. Task 13 dùng deserializer có registry của gói `@confluentinc/schemaregistry` mà 0020 nêu.

- [ ] **Step 1: Tra tài liệu và đo trước**

Tra tài liệu Confluent Schema Registry (image, cấu hình tối thiểu với Kafka của lát, API đặt chế độ tương thích theo subject, serializer Protobuf cho Java, cách đặt tên subject, cách tắt tự đăng ký, cách đặt giới hạn thời gian cho client HTTP của serializer, kho Maven có gói serializer, và trong image registry có công cụ nào gọi được HTTP cho `register-schemas.sh`). Không đặt được giới hạn thời gian: dừng và báo. Tra trang tiến hoá lược đồ của Confluent cho Protobuf: thay đổi nào bị từ chối ở `BACKWARD_TRANSITIVE`. Ứng viên là đổi kiểu của `amount` từ `int64` sang `string`. Trang ghi ứng viên đó là không tương thích: test dùng nó. Trang ghi nó tương thích hoặc không nói tới: chọn một thay đổi mà trang ghi rõ là không tương thích, trích câu và nguồn. Trang không ghi thay đổi nào là không tương thích với Protobuf: dừng và báo (0020 mục Confirmation điểm 4 không kiểm được). Đo ổ đĩa trước khi tải image (0020 ghi image khoảng 605 MB nén).

- [ ] **Step 2: Viết test (hỏng trước)**

- `subjectUsesBackwardTransitive`.
- `incompatibleSchemaIsRejectedByRegistry`: đăng ký bản lược đồ có đúng thay đổi chọn ở Step 1: registry trả lỗi không tương thích, và subject vẫn chỉ có phiên bản cũ.
- `compatibleSchemaIsAccepted`: thêm một trường mới với số trường 11.
- `relayPublishesFramedMessage`: với `walletplatform.outbox.serializer=registry`, bên nghe test dùng deserializer có registry đọc được.
- `relayDoesNotRegisterSchemasAtRuntime`: tắt tự đăng ký ở serializer; lược đồ chỉ vào registry qua `contracts/registry/register-schemas.sh`.
- `registerSchemasIsIdempotent`: chạy script hai lần: lần hai thoát 0, subject vẫn một phiên bản.
- `slowSchemaRegistryTimesOutAndRowStaysUnpublished`: `request-timeout` đặt 1 giây; độ trễ 3 giây chèn giữa sổ cái và registry bằng công cụ của Task 8 Step 1; serializer chưa có lược đồ trong bộ đệm. Khẳng định: lần gửi hỏng trong không quá 1,5 giây; hàng giữ `published_at` trống; `POST /v1/transfers` trong lúc đó vẫn thành công; gỡ độ trễ thì chu kỳ sau gửi hàng đó.

- [ ] **Step 3: Nối vào lát, đo bộ nhớ**

Run: `bash scripts/slice.sh down --volumes && bash scripts/slice.sh up --all`. Expected: mọi container khoẻ, hai container chạy một lần "đã xong"; subject của topic có trong registry với chế độ `BACKWARD_TRANSITIVE`. Ghi mức dùng bộ nhớ của container registry khi rỗi và tổng mới của lát (mục "Số đo của máy" của Global Constraints). Nếu lát vượt khoảng 8 GB: ghi số đo, báo; không tự bỏ thành phần nào.

- [ ] **Step 4: Chạy test, tài liệu, commit**

Run: `mise exec -- mvn -q -pl services/wallet-ledger -am verify` rồi `bash scripts/check.sh`. Expected: đạt; thoát 0.

```bash
git commit -m "feat: add schema registry with backward-transitive compatibility"
```

### Task 12: Cổng API

**Topics:** `architecture/api-gateway`, `identity-security/oauth2-oidc`

**Files:**

- Create: `services/api-gateway/pom.xml`, `services/api-gateway/src/main/java/dev/walletplatform/gateway/` (`GatewayApplication`, `TenantResolver`, `TenantIssuerFilter`, `HostDiagnosticsEndpoint`, `GatewayErrorCode`, cấu hình route, cấu hình bảo mật, xử lý lỗi), test dưới `src/test/java/dev/walletplatform/gateway/`, `services/api-gateway/Dockerfile` (tối thiểu, như Task 6b), `services/api-gateway/README.md`, `changes/stage-1/units/12-api-gateway.md`
- Modify: `pom.xml`, `libs/java/platform-parent/pom.xml` (Spring Cloud), `deploy/compose/services.yaml` (thêm mục `api-gateway`), `deploy/versions.env` (`API_GATEWAY_PORT`), `scripts/slice.sh`, `CLAUDE.md`

**Interfaces:**

- Consumes: `TenantDirectory`, `ErrorCatalog` của `dev.walletplatform:platform-support` (Task 6a, 8); `TwoTenantKeycloak` của `dev.walletplatform:test-support` (Task 9); hai service phía sau.
- Produces: `GET /actuator/health/liveness` và `GET /actuator/health/readiness` của cổng, không cần token và không qua bước nhận diện tenant; đường dẫn khác của Actuator không mở. Cổng nhận kết nối từ máy ở `API_GATEWAY_PORT` trên loopback.
- Produces: cổng nhận `Host` của yêu cầu, tìm tenant bằng `TenantDirectory.byHost`, xác thực token với issuer của đúng tenant đó (khoá tải qua `issuerInternalUrl`), rồi chuyển tiếp nguyên header `Authorization` và `Host`. Cổng không đọc `X-Forwarded-Host` (lựa chọn 19). Route: `/v1/wallets/**` và `/v1/transfers/**` tới sổ cái; `/v1/notifications/**` tới thông báo; địa chỉ của hai service là cấu hình. Giới hạn thời gian tới service phía sau là cấu hình `walletplatform.gateway.backend-timeout` (mặc định 5 giây); tới Keycloak là `walletplatform.identity.fetch-timeout` như Task 9. Lỗi của cổng, mã trạng thái theo danh mục: `UNAUTHENTICATED` (401), `TENANT_MISMATCH` (403), `UNKNOWN_TENANT_HOST` (404), `UPSTREAM_UNAVAILABLE` (503, service phía sau không nhận kết nối), `UPSTREAM_TIMEOUT` (504), `DEPENDENCY_TIMEOUT` (503, Keycloak quá hạn); enum `GatewayErrorCode` liệt kê chúng. Điểm cuối chẩn đoán `GET /internal/diagnostics/host` trả `{"host": "<Host cổng nhận>"}` sau bước nhận diện tenant, không cần token, chỉ có khi `walletplatform.diagnostics.enabled` là `true` (0022 mục Confirmation cần nó).

- [ ] **Step 1: Tra tài liệu**

Tra phiên bản Spring Cloud tương thích với Spring Boot đang khoá, tài liệu Spring Cloud Gateway (route bằng cấu hình, giới hạn thời gian theo route, giữ nguyên `Host` khi chuyển tiếp, header chuyển tiếp và cách cổng xử lý `X-Forwarded-*`), và `JwtIssuerReactiveAuthenticationManagerResolver` mà 0018 nêu, kể cả việc tải khoá ở `issuerInternalUrl` mà vẫn so `iss` với `issuer` (không làm được: dừng và báo, lựa chọn 19). Ghi nguồn.

- [ ] **Step 2: Viết test (hỏng trước), Keycloak thật từ `TwoTenantKeycloak`, hai service phía sau là máy chủ giả**

- `validTokenForMatchingHostIsForwarded`: máy chủ giả nhận đúng `Authorization` và `Host` gốc.
- `noTokenIsRejectedBeforeReachingBackend_IT09`: máy chủ giả không nhận yêu cầu nào.
- `tokenOfOtherTenantIsRejected_IT10`: token của `beta` gửi tới `alpha.localhost`: 403 `TENANT_MISMATCH`; máy chủ giả không nhận gì.
- `untrustedIssuerIsRejected`: `untrustedIssuerToken()`.
- `hostIsMatchedCaseInsensitivelyAndWithoutPort` (Review Focus 4): `ALPHA.localhost:8080` khớp `alpha`.
- `unknownHostIs404`: 404 `UNKNOWN_TENANT_HOST`.
- `clientSuppliedForwardedHostIsIgnored` (Review Focus 4): `Host` là `alpha.localhost`, `X-Forwarded-Host` là `beta.localhost`, token của `beta`: 403 `TENANT_MISMATCH`. Ghi trong trang `api-gateway` cấu hình nào của Spring Cloud Gateway làm cổng không đọc `X-Forwarded-Host`.
- `backendTimeoutBecomes504WithProblemBody`: `backend-timeout` đặt 1 giây; máy chủ giả trả lời sau 3 giây. Khẳng định: 504 `UPSTREAM_TIMEOUT`, thân dạng `application/problem+json`, tới trong không quá 1,5 giây.
- `backendDownBecomes503`: máy chủ giả đã tắt: 503 `UPSTREAM_UNAVAILABLE`.
- `slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime`: như test cùng tên của Task 9, ở cổng.
- `diagnosticsEndpointEchoesHostOnlyWhenEnabled`: bật: `GET /internal/diagnostics/host` với `Host: alpha.localhost` trả `{"host": "alpha.localhost"}`; tắt: 404.
- `gatewayErrorsAreLocalised_IT06`.
- `everyEmittedCodeIsInCatalog`: như test cùng tên của Task 8, với `GatewayErrorCode`.
- `backendProblemBodyPassesThroughUnchanged`.
- `healthEndpointsNeedNoTokenAndNoTenantHost`: hai điểm kiểm khoẻ trả 200 với `Host: localhost` và không có token.

- [ ] **Step 3: Viết cổng**

Không giới hạn tần suất, không ngắt mạch (thiết kế mục 12.2 xếp chúng vào "chưa làm"). Không thử lại lời gọi tới service phía sau (0025 điểm 12). Câu chữ của lỗi lấy từ `ErrorCatalog`; cổng không có file thông điệp riêng.

- [ ] **Step 4: Chạy test, nối vào lát, tài liệu, commit**

Run: `mise exec -- mvn -q -pl services/api-gateway -am verify`
Expected: đạt; độ phủ không dưới ngưỡng. Run: `bash scripts/slice.sh up --all`, rồi gọi `GET /v1/wallets/me` ở `http://alpha.localhost:<API_GATEWAY_PORT>` không có token, và cùng đường dẫn ở một tên máy lạ. Expected: `api-gateway` khoẻ; 401 `UNAUTHENTICATED`; 404 `UNKNOWN_TENANT_HOST`. Đường có token hợp lệ được chứng minh bằng test của Step 2, và trên lát bằng trình duyệt ở Task 17 Step 4: không client nào của realm `alpha` đang chạy cho lấy token bằng mật khẩu (Task 5a kiểm).

```bash
git commit -m "feat: add api gateway with token and tenant checks"
```

### Task 13: Service thông báo: nghe sự kiện và lưu

**Topics:** `backend-polyglot/nestjs`, `backend-polyglot/kafkajs`, `data/mongodb`

**Files:**

- Create: `services/notification/package.json`, `services/notification/src/` (`main.ts`, `app.module.ts`, `transfer-events/transfer-events.consumer.ts`, `notifications/notification.repository.ts`, `notifications/notification.model.ts`, `config/`), test cạnh mã (`*.spec.ts`) và test tích hợp dưới `services/notification/test/`, `services/notification/Dockerfile` (tối thiểu; image nền chính thức cho Node, tag và digest trong `NODE_BASE_IMAGE` của `deploy/versions.env`), `services/notification/README.md`, `deploy/mongodb/init/01-notification.js`, `docs/architecture/09-decisions/00NN-node-kafka-client.md`, `changes/stage-1/units/13-notification-consumer.md`
- Modify: `deploy/compose/services.yaml` (thêm mục `notification`, với chính sách khởi động lại khi thoát khác 0), `deploy/compose/infra.yaml` (script khởi tạo của MongoDB), `scripts/lib/secrets.sh` (`NOTIFICATION_DB_APP_PASSWORD`), `deploy/versions.env`, `scripts/slice.sh`, `CLAUDE.md`, `scripts/check.sh` (độ phủ của TypeScript), `docs/how-to/run-checks.md`, `docs/architecture/09-decisions/00NN-test-coverage-gate.md` (phần TypeScript), `docs/features/notifications/feature.yaml` (`status: in-progress`)

**Interfaces:**

- Consumes: topic, message và dòng "Bên nghe Kafka của thông báo" của bảng "Hợp đồng dùng chung"; gói `@wallet-platform/contracts-events`; `containerImage` của `@wallet-platform/test-support` (Task 5a); định dạng khung của registry nếu Task 11 đã làm.
- Produces: người dùng `notification_app` của MongoDB, chỉ có quyền đọc và ghi trên database `notification`, tạo bởi `deploy/mongodb/init/01-notification.js`; service chỉ dùng người dùng này.
- Produces: `GET /health/live` và `GET /health/ready` của `notification`, không cần token; `ready` trả 503 khi MongoDB không trả lời hoặc bên nghe chưa vào nhóm.
- Produces: giới hạn thời gian của mọi thao tác MongoDB là `NOTIFICATION_MONGO_TIMEOUT_MS` (mặc định 2000), của lời gọi tới schema registry là `NOTIFICATION_SCHEMA_REGISTRY_TIMEOUT_MS` (mặc định 2000); quá hạn là một lần thử hỏng.
- Produces: metric đếm message hỏng đã bỏ qua, tạo bằng Metrics API của OpenTelemetry (`@opentelemetry/api`) với tên `notification.events.skipped` và nhãn `topic`, `reason` (`undecodable`, `invalid_content`); tên của nó trong Prometheus là `notification_events_skipped_total`. Lúc khởi động service cộng 0 cho từng `reason`, để chuỗi dữ liệu có mặt trước khi có message hỏng. Task này chỉ dùng API: chưa có bộ xuất nào thì API không làm gì, test đọc giá trị bằng bộ đọc trong bộ nhớ của SDK. Task 20 gắn SDK, Task 21 đưa metric ra Prometheus và kiểm tên.
- Produces: mục `notification` của lát tự khởi động lại khi tiến trình thoát với mã khác 0 (0025 điểm 12: hết số lần thử thì dừng để hệ điều phối bật lại); `slice.sh down` và `EnvironmentControl.stop` của Task 19 vẫn giữ nó dừng.
- Produces: collection `notifications` với tài liệu `{ _id: <event_id>, tenantId, recipientSubject, type: "TRANSFER_RECEIVED", amount, currency, fromWalletNumber, createdAt }`, trong đó `createdAt` là `occurred_at` của sự kiện, `amount` lưu bằng kiểu số nguyên 64 bit của BSON (`long`); `NotificationRepository.insertIfAbsent(notification): Promise<boolean>` và `NotificationRepository.listForRecipient(tenantId, recipientSubject, limit): Promise<Notification[]>`, với `Notification.amount` kiểu `number`. Message có `amount` lớn hơn 9007199254740991, hoặc có `event_id`, `tenant_id`, `recipient_subject` rỗng, được xử lý như message hỏng. Bước đo độ phủ của TypeScript trong `check.sh`, áp cho mọi project TypeScript có mã chạy thật, kể cả project của các task sau.

- [ ] **Step 1: Chọn client Kafka cho Node bằng trang quyết định**

Yêu cầu gốc nêu `kafkajs`; bản ghi đơn vị 12 của chặng 0 ghi `kafkajs` không có bản phát hành nào từ đầu năm 2023. Tra trang phát hành của `kafkajs` và của client JavaScript do Confluent phát hành, và phần tích hợp Kafka trong tài liệu NestJS. Viết trang quyết định với ít nhất hai phương án, yếu tố: còn được bảo trì, hỗ trợ commit offset bằng tay, hỗ trợ header, cấu hình nơi bắt đầu đọc khi nhóm chưa có offset, dùng được với deserializer của registry. Trang `kafkajs` vẫn được viết dù chọn bên nào, vì yêu cầu gốc nêu nó: nếu không chọn, trang ghi lý do và phần so sánh.

- [ ] **Step 2: Tra phần còn lại**

Tra và ghi nguồn:

- Tài liệu NestJS (ứng dụng vừa có HTTP vừa có bên nghe), Testcontainers cho Node.
- Mã TypeScript sinh bởi `@bufbuild/protobuf` trả `int64` ở kiểu nào (`bigint`, chuỗi, hay `number` tuỳ tuỳ chọn). Bên nghe đổi giá trị đó sang `number` chỉ sau khi kiểm nó không lớn hơn 9007199254740991.
- Driver MongoDB cho Node ghi và đọc số nguyên 64 bit thế nào (lớp nào, tuỳ chọn đọc trả `number` hay đối tượng riêng), để `amount` lưu là `long` và kho dữ liệu trả `number`.
- Tên cấu hình nơi bắt đầu đọc khi nhóm chưa có offset của client đã chọn, để đặt `earliest`.
- Cách đặt giới hạn thời gian cho thao tác của driver MongoDB và cho client HTTP của deserializer có registry, và cách phân biệt lỗi "không giải mã được" với lỗi "registry không trả lời"; công cụ chèn độ trễ của Testcontainers cho Node dùng `LATENCY_PROXY_IMAGE`.
- Cách image MongoDB chạy script khởi tạo khi thư mục dữ liệu trống.
- Metrics API của OpenTelemetry cho Node: tạo bộ đếm, bộ đọc trong bộ nhớ cho test, và một bộ đếm được cộng 0 có xuất chuỗi dữ liệu không; quy tắc đổi tên sang Prometheus.
- Chính sách khởi động lại của Compose: giá trị nào chỉ bật lại khi mã thoát khác 0, và nó làm gì khi container bị dừng bằng tay.
- Công cụ đo độ phủ cho Vitest; thêm phần TypeScript vào trang `00NN-test-coverage-gate.md` với cùng ngưỡng như Java hoặc lý do khác.

Thêm project vào Nx với các target `lint`, `typecheck`, `test`, `build`.

- [ ] **Step 3: Viết test (hỏng trước), Kafka và MongoDB thật trong container**

- `storesNotificationForRecipient_IT05`.
- `duplicateEventIsStoredOnce` (Review Focus 3): cùng `event-id` tới hai lần: một tài liệu.
- `offsetIsCommittedOnlyAfterStore`: làm MongoDB lỗi ở lần ghi đầu; message được xử lý lại và cuối cùng được lưu.
- `consumerStopsWithoutCommitWhenRetriesAreExhausted`: `NOTIFICATION_CONSUMER_MAX_ATTEMPTS=3`, `NOTIFICATION_CONSUMER_RETRY_BACKOFF_MS=100`, MongoDB dừng. Khẳng định: sau 3 lần thử tiến trình thoát với mã khác 0; offset của message không được ghi nhận; bật lại MongoDB rồi bật lại bên nghe thì thông báo được lưu đúng một lần (0025 điểm 12).
- `eventsPublishedWhileStoppedArriveAfterRestart_IT22`: dừng bên nghe, phát ba sự kiện, bật lại: ba thông báo.
- `newConsumerGroupStartsFromEarliest_IT22`: phát một sự kiện khi nhóm bên nghe chưa từng chạy; bật bên nghe với nhóm đó: thông báo được lưu.
- `slowMongoWriteTimesOutAndCountsAsFailedAttempt`: `NOTIFICATION_MONGO_TIMEOUT_MS=1000`, độ trễ 3 giây tới MongoDB. Khẳng định: lần ghi hỏng trong không quá 1,5 giây, offset không được ghi nhận, message được thử lại; gỡ độ trễ thì thông báo được lưu đúng một lần.
- `slowSchemaRegistryIsRetriedNotSkipped`: `NOTIFICATION_SCHEMA_REGISTRY_TIMEOUT_MS=1000`, độ trễ 3 giây tới registry, lược đồ chưa có trong bộ đệm. Khẳng định: message không bị bỏ qua, metric `notification_events_skipped_total` không tăng; gỡ độ trễ thì thông báo được lưu. Bỏ test này nếu Task 11 đã bị bỏ.
- `malformedMessageDoesNotBlockThePartition`: một message không giải mã được bị ghi log lỗi kèm topic, partition và offset, làm `notification_events_skipped_total` tăng 1, và bị bỏ qua; message sau vẫn được xử lý. Ghi trong trang `kafka` rằng hàng đợi thư chết chưa có ở chặng 1.
- `skippedMetricStartsAtZero`: ngay sau khi khởi động, bộ đọc metric thấy cả hai `reason` với giá trị 0.
- `requiredIdsMustBeNonEmpty`: message có `recipient_subject` rỗng, hoặc `event_id` rỗng, hoặc `tenant_id` rỗng: không có tài liệu nào được lưu, log lỗi nêu trường cùng topic, partition, offset, metric tăng, message sau vẫn được xử lý.
- `amountIsStoredAsInt64`: sau khi lưu một thông báo có `amount` 150000, truy vấn `{ amount: { $type: "long" } }` trả đúng tài liệu đó; `listForRecipient` trả `amount` là `number` 150000.
- `amountAboveSafeIntegerIsTreatedAsMalformed`: `amount` bằng 9007199254740992: không lưu, log lỗi; `amount` bằng 9007199254740991: lưu, đọc lại đúng giá trị.
- `senderGetsNoNotification`.
- `notificationKeepsTenantOfEvent`.
- `createdAtIsOccurredAtOfTheEvent`: sự kiện có `occurred_at` cách đây một giờ: `createdAt` đọc lại bằng đúng thời điểm đó.
- `healthEndpointsReportReadiness`: cả hai trả 200 khi MongoDB và Kafka chạy; dừng MongoDB: `/health/ready` trả 503, `/health/live` vẫn 200.
- `appUserCannotReachOtherDatabases`: `notification_app` đọc database khác bị từ chối.

- [ ] **Step 4: Viết bên nghe và kho dữ liệu**

Khử trùng bằng `_id` là `event_id`. Tên nhóm bên nghe, topic, địa chỉ, số lần thử và khoảng chờ là cấu hình; nơi bắt đầu đọc là `earliest`; offset chỉ được ghi nhận sau khi lưu.

- [ ] **Step 5: Thêm độ phủ của TypeScript vào `check.sh` và chứng minh nó chặn được**

Bước "coverage: typescript" đo độ phủ của mọi project TypeScript có mã chạy thật và hỏng khi dưới ngưỡng. Chứng minh trên nhánh thử: thêm một hàm không có test vào `notification` đủ để độ phủ xuống dưới ngưỡng. Expected: `bash scripts/check.sh` thoát khác 0 ở bước đó. Hoàn nguyên.

- [ ] **Step 6: Chạy test, nối vào lát, đo bộ nhớ, tài liệu, commit**

Run: `mise exec -- pnpm nx run-many -t lint typecheck test -p notification`
Expected: đạt; độ phủ không dưới ngưỡng. Run: `bash scripts/slice.sh down --volumes && bash scripts/slice.sh up --all`. Expected: `notification` khoẻ; công cụ xem nhóm bên nghe của Kafka cho thấy nhóm của `notification` đã nhận partition của `wallet.transfer-completed.v1`; `docker inspect` cho thấy container `notification` có chính sách khởi động lại đã chọn. Đường từ một lệnh chuyển tới thông báo trên lát được chứng minh bằng trình duyệt ở Task 17 Step 4. Ghi mức dùng bộ nhớ của container `notification`.

```bash
git commit -m "feat: add notification service consuming transfer events"
```

### Task 14: Service thông báo: API đọc

**Files:**

- Create: `services/notification/src/notifications/notifications.controller.ts`, `src/auth/` (xác thực token nhiều issuer), `src/problem/` (định dạng lỗi, danh sách mã `NOTIFICATION_ERROR_CODES`), `libs/ts/platform-support/` (`package.json`, `src/tenants.ts`, `src/errors.ts`, test), test cạnh mã và dưới `test/`, `changes/stage-1/units/14-notification-api.md`
- Modify: `services/notification/package.json`, `deploy/compose/services.yaml` (biến `WALLETPLATFORM_TENANTS_FILE` cho `notification`), cấu hình Nx của `@wallet-platform/platform-support` (`contracts/errors/` là đầu vào), `services/notification/README.md`

**Interfaces:**

- Consumes: `NotificationRepository.listForRecipient` của Task 13; `notification-v1.yaml` của Task 3; `contracts/errors/error-codes.yaml` của Task 8; `tenants.local.yaml`, `startTwoTenantKeycloak` và `test-fixtures/two-tenants/` của Task 5a; `NOTIFICATION_MONGO_TIMEOUT_MS` của Task 13.
- Produces: gói `@wallet-platform/platform-support` xuất `loadTenants(filePath: string): TenantConfig[]`, `tenantByHost(tenants, host): TenantConfig | undefined` (không phân biệt hoa thường, bỏ phần cổng), `tenantByIssuer(tenants, issuer): TenantConfig | undefined`, kiểu `TenantConfig` với đúng các trường của dòng "Cấu hình tenant", `statusOf(code: string): number`, `messageFor(code: string, locale: 'vi' | 'en'): string`. Task 16a, 17 dùng gói này.
- Produces: `GET /v1/notifications?limit=<1..100, mặc định 20>` trả thông báo của chính người gọi trong tenant của token, mới nhất trước theo `createdAt` (lúc lệnh chuyển được ghi); lỗi cùng định dạng như Task 8, mã trạng thái và câu chữ từ danh mục. Mã service này trả: `UNAUTHENTICATED`, `INVALID_LIMIT`, `DEPENDENCY_TIMEOUT`, `INTERNAL_ERROR`. Giới hạn thời gian tới MongoDB là `NOTIFICATION_MONGO_TIMEOUT_MS` của Task 13; tới Keycloak là `NOTIFICATION_IDENTITY_FETCH_TIMEOUT_MS` (mặc định 2000).

- [ ] **Step 1: Tra tài liệu**

Tra cách xác thực JWT với nhiều issuer tin cậy trong NestJS (thư viện nào, có kiểm `aud`, có lưu đệm khoá công khai, có tải khoá ở `issuerInternalUrl` mà vẫn so `iss` với `issuer`, có giới hạn thời gian khi tải khoá). Thư viện không tải khoá ở địa chỉ khác `issuer` được: dừng và báo (lựa chọn 19). Ghi nguồn; lựa chọn thư viện ghi trong bản ghi.

- [ ] **Step 2: Viết test (hỏng trước), Keycloak thật từ `startTwoTenantKeycloak({ withUsers: true })`**

`platform-support`:

- `loadsEveryFieldOfTheTenantsFile`, `tenantByHostIgnoresCaseAndPort`, `loadFailsOnInvalidTenantsFile`: như ba test cùng ý của `dev.walletplatform:platform-support` ở Task 6a.
- `catalogHasEveryCodeWithBothLanguages_IT06`: `statusOf` và `messageFor` trả giá trị cho mọi mã của dòng "Danh mục mã lỗi"; `messageFor('INSUFFICIENT_FUNDS', 'vi')` bằng `messages.vi` của mục đó trong `error-codes.yaml`.

`notification`:

- `returnsOwnNotificationsNewestFirst_IT05`.
- `doesNotReturnOtherUsersNotifications`.
- `doesNotReturnOtherTenantsNotifications`: cùng `recipientSubject` ở `beta`.
- `noTokenIs401`, `untrustedIssuerIs401` (`untrustedIssuerToken()`), `wrongAudienceIs401` (biến thể `no-audience`): 401 `UNAUTHENTICATED`.
- `limitOutOfRangeIs400`: `limit=0` và `limit=101`: 400 `INVALID_LIMIT`; `limit=100`: 200.
- `slowMongoReturnsDependencyTimeoutWithinConfiguredTime`: `NOTIFICATION_MONGO_TIMEOUT_MS=1000`; độ trễ 3 giây chèn giữa service và MongoDB bằng công cụ của Task 13 Step 2. Khẳng định: 503 `DEPENDENCY_TIMEOUT` trong không quá 1,5 giây.
- `slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime`: `NOTIFICATION_IDENTITY_FETCH_TIMEOUT_MS=1000`, độ trễ 3 giây tới Keycloak, chưa có khoá trong bộ đệm: 503 `DEPENDENCY_TIMEOUT` trong không quá 1,5 giây.
- `responsesMatchOpenApi`.
- `errorsAreLocalised_IT06`.
- `everyEmittedCodeIsInCatalog`: mỗi mã của `NOTIFICATION_ERROR_CODES` có trong danh mục, và mã trạng thái service trả bằng `statusOf` của mã đó.

- [ ] **Step 3: Viết gói `platform-support`, controller và xác thực, chạy test**

Service thông báo không có file thông điệp lỗi riêng; câu chữ lấy từ `messageFor`.

Run: `mise exec -- pnpm nx run-many -t lint typecheck test -p notification @wallet-platform/platform-support`
Expected: đạt; độ phủ không dưới ngưỡng. Run: `bash scripts/slice.sh up --all`, rồi gọi `GET /v1/notifications` ở `http://alpha.localhost:<API_GATEWAY_PORT>` không có token. Expected: 401 `UNAUTHENTICATED`; `notification` khoẻ. Đọc thông báo thật trên lát được chứng minh bằng trình duyệt ở Task 17 Step 4.

- [ ] **Step 4: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add notification read API"
```

### Task 15: Contract test cho sự kiện chuyển tiền

**Topics:** `testing/contract-testing`

**Files:**

- Create: `services/notification/test/contract/transfer-completed.consumer.pact.spec.ts`, `services/wallet-ledger/src/test/java/dev/walletplatform/ledger/contract/TransferCompletedProviderPactTest.java`, `changes/stage-1/units/15-event-contract-test.md`
- Delete: `spikes/pact-protobuf/`
- Modify: `services/wallet-ledger/pom.xml` (nhãn và profile của Step 2), cấu hình Nx của hai project, `scripts/check.sh` (bước "contract: provider verifies the consumer pact", đứng ngay sau bước "nx: every package script and Maven module is an Nx target" và trước bước Nx `lint typecheck test`), `docs/how-to/run-checks.md`, `.github/workflows/ci.yml` (gỡ job `pact-protobuf-spike` của Task 2)

**Interfaces:**

- Consumes: cách cấu hình và các gói đã thử ở Task 2; quy tắc "message hỏng" của Task 13 (`event_id`, `tenant_id`, `recipient_subject` không rỗng).
- Produces: file hợp đồng do test của bên nghe sinh ra, ở một đường dẫn đầu ra của project `notification` mà project `wallet-ledger` khai là đầu vào; target `pact-verify` của `dev.walletplatform:wallet-ledger` phụ thuộc target `pact-generate` của `notification`.
- Produces: test bên phát chỉ chạy ở nơi có file hợp đồng. Nó mang nhãn JUnit `pact-provider`; `mvn verify` và target `test` thường loại nhãn này, nên chúng chạy được khi chưa có file; profile Maven `pact-provider` chỉ chạy nhãn này, và target `pact-verify` gọi profile đó. Thiếu file hợp đồng khi chạy `pact-verify` thì hỏng, không bỏ qua.
- Produces: bước Pact chạy được ở vị trí trước bước Nx chính vì nó tự lo điều kiện của mình: `pact-verify` phụ thuộc `pact-generate` và target build của các project nó dùng; `pact-generate` phụ thuộc `build` của các gói nó dùng (gồm `@wallet-platform/contracts-events`). Cả hai không phụ thuộc target `test` của `wallet-ledger` hay `notification`: nếu có, test tích hợp sẽ hỏng trước và che bước này.

- [ ] **Step 1: Viết test của bên nghe**

Target `pact-generate` của `notification` chỉ chạy các test dưới `services/notification/test/contract/` và khai file hợp đồng là đầu ra. Test `transferCompletedConsumerContract_IT21` trong `transfer-completed.consumer.pact.spec.ts`. Hợp đồng chỉ nêu các trường service thông báo thật sự đọc: `event_id`, `tenant_id`, `recipient_subject` (mỗi trường khớp biểu thức chính quy `.+`, tức không rỗng), `amount` (số nguyên lớn hơn 0), `currency`, `from_wallet_number`, `occurred_at`. Cách khai matcher biểu thức chính quy cho message Protobuf theo tài liệu đã tra ở Task 2; chưa tra điều này ở Task 2 thì tra ở bước này và ghi nguồn. Test đưa message mẫu qua đúng hàm xử lý của bên nghe ở Task 13, không qua một hàm viết riêng cho test.

- [ ] **Step 2: Viết bước xác minh của bên phát**

Tra và ghi nguồn: cách plugin test của Maven đang khoá loại và chọn nhãn JUnit, cách khai chúng trong một profile, và cách thêm một target riêng cho một project Maven do `@nx/maven` suy ra. Cơ chế ở Interfaces là mặc định; tài liệu cho thấy một phần không làm được thì dừng và báo. Bản ghi nêu đúng cơ chế đã dùng.

Phương thức `verifyTransferCompletedContract_IT21` trong `TransferCompletedProviderPactTest`. Message đem xác minh do `TransferCompletedMapper` của Task 10 tạo từ một giao dịch mẫu, không dựng tay.

- [ ] **Step 3: Chạy theo đồ thị của Nx**

Run: xoá file hợp đồng, rồi `mise exec -- mvn -q -pl services/wallet-ledger -am verify`. Expected: đạt, không chạy test bên phát. Run: `mise exec -- pnpm nx affected -t pact-verify --base=origin/main`
Expected: `pact-generate` của `notification` chạy trước, `pact-verify` của `wallet-ledger` chạy sau và đạt. Bước mới của `check.sh` chạy cùng target đó: `nx affected` khi có `NX_BASE`, `nx run-many` khi không, như các bước Nx khác. Kiểm vị trí của nó: trên bản checkout sạch (không có đầu ra sinh, `NX_SKIP_NX_CACHE=true`), `bash scripts/check.sh` thoát 0; đầu ra cho thấy bước Pact chạy sau các kiểm hợp đồng của Task 3, trước bước Nx `lint typecheck test`, và không chạy target `test` của hai service.

- [ ] **Step 4: Chứng minh CI bắt được (Proof IT-21)**

Trên máy trước: sửa `TransferCompletedMapper` để bỏ không gán `recipient_subject` (message mang chuỗi rỗng), chạy bước xác minh. Expected: hỏng và nêu `recipient_subject`. Lặp lại với `event_id` và `tenant_id`. Expected: mỗi lần hỏng và nêu đúng trường. Rồi trên một nhánh thử chỉ có thay đổi với `recipient_subject`: đẩy lên, mở pull request thử. Expected: job `check` hỏng ở bước "contract: provider verifies the consumer pact" và nêu trường; các bước trước nó trong `check.sh` (kể cả `buf breaking`) đạt, vì `.proto` không đổi. Bước này phải đứng trước bước Nx chính, vì `relayPublishesProtobufWithHeaders_IT20` của Task 10 cũng hỏng với thay đổi đó. Dán kết quả và liên kết lần chạy vào bản ghi dưới tiêu đề `### Proof IT-21`, kèm dòng `Kết quả: đạt`; đóng pull request thử không merge.

- [ ] **Step 5: Chứng minh sửa hợp đồng làm chạy lại bên phát**

Commit chỉ sửa test của bên nghe. Expected: lệnh liệt kê project bị ảnh hưởng của Nx (Task 3 Step 1) liệt kê `dev.walletplatform:wallet-ledger`, và `nx affected -t pact-verify` chạy target đó.

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "test: add message contract test for transfer events"
```

### Task 16a: Ứng dụng ví: khung, hai ngôn ngữ, đăng nhập

**Topics:** `frontend/nextjs`

**Files:**

- Create: `apps/wallet-web/` (ứng dụng Next.js: `package.json`, `README.md`, cấu hình, `src/app/[locale]/` với trang chủ và bố cục, `src/app/health/` hai điểm kiểm khoẻ, `src/auth/` phần phiên phía server, `src/security/` kiểm `Origin`, `src/i18n/` với `messages/vi.json`, `messages/en.json`, `src/tenant/` đọc tenant từ tên máy), test cạnh mã, `apps/wallet-web/Dockerfile` (tối thiểu, như Task 13), `docs/architecture/09-decisions/00NN-wallet-web-auth-and-i18n-libraries.md`, `changes/stage-1/units/16a-wallet-web-login.md`
- Modify: `deploy/compose/services.yaml` (thêm mục `wallet-web` với `WALLET_WEB_GATEWAY_URL`, `WALLETPLATFORM_TENANTS_FILE`, `WALLET_WEB_PUBLIC_SCHEME`, `WALLET_WEB_PUBLIC_PORT`, `WALLET_WEB_CLIENT_SECRET`, `WALLET_WEB_SESSION_SECRET`), `scripts/lib/secrets.sh` (`WALLET_WEB_SESSION_SECRET`), `scripts/slice.sh`, `scripts/seed-identity.sh` và `deploy/test/seed-identity.test.ts` (địa chỉ quay lại chính xác), `docs/how-to/run-the-slice.md`, `CLAUDE.md`

**Interfaces:**

- Consumes: realm, client `wallet-web`, theme của Task 5a; `seed-identity.sh` và `WALLET_WEB_CLIENT_SECRET` của Task 5b; `loadTenants`, `tenantByHost`, `messageFor` của `@wallet-platform/platform-support` (Task 14); cổng của Task 12; `WALLET_WEB_PORT` của `deploy/versions.env`.
- Ràng buộc từ Task 5a: đăng nhập của ứng dụng ví không dùng `request`, `request_uri`, hay `response_mode` khác mặc định, vì lớp biên từ chối cả ba (Task 23a). Pushed authorization request (`par`) đã tắt ở Keycloak theo quyết định của Task 5a: nó giấu chế độ trả lời khỏi lớp biên, và không task nào cần nó. Thư viện OIDC được chọn phải chạy được khi không có `par`.
- Ràng buộc từ Task 5b: `seed-identity.sh` đang đặt địa chỉ quay lại sau đăng nhập của `wallet-web` là `<gốc công khai>/*`, vì đường dẫn chính xác chưa có. Task này thay nó bằng đúng một địa chỉ (Step 4). Sau đăng xuất, Keycloak chỉ nhận đúng `<gốc công khai>/`. (Phiên điều phối quyết ngày 2026-12-29, đơn vị 16a: đăng xuất kết thúc phiên Keycloak từ phía server, theo trang quyết định 0034, nên client `wallet-web` không có địa chỉ quay lại sau đăng xuất; `seed-identity.sh` đặt giá trị "không có".) Task 24 và Task 28 không được thêm đích khi dấu `*` còn đó.
- Ràng buộc từ Task 5b: tới một tài nguyên người dùng của Keycloak Admin API chỉ bằng `adminPath` (`deploy/test/admin-api.ts`) trong TypeScript và `realm_url` (`scripts/seed-identity.sh`) trong shell, không viết liền đường dẫn: `scripts/check-public-safety.sh` bắt đường dẫn viết liền, và trang 0026 không có danh sách cho qua.
- Produces: `getSession(): Promise<Session | null>` phía server, với `Session { tenantId, subject, displayName, accessToken, expiresAt }`; `apiFetch(path, init): Promise<Response>` phía server, gọi cổng ở `WALLET_WEB_GATEWAY_URL` với header `Host` bằng `host` của tenant, kèm token và `Accept-Language` của ngôn ngữ đang chọn, làm mới token khi sắp hết hạn, và trả lỗi `UPSTREAM_TIMEOUT` khi cổng không trả lời trong `WALLET_WEB_GATEWAY_TIMEOUT_MS` (mặc định 5000). Phía server gọi Keycloak qua `issuerInternalUrl` với giới hạn `WALLET_WEB_IDENTITY_TIMEOUT_MS` (mặc định 2000).
- Produces: trình duyệt chỉ có cookie phiên `HttpOnly`, `Secure`, `SameSite=Lax`, được bảo vệ bằng `WALLET_WEB_SESSION_SECRET`; `assertSameOrigin(request)` của `src/security/`, mà mọi Server Action và Route Handler đổi trạng thái gọi: trả 403 `ORIGIN_NOT_ALLOWED` khi `Origin` khác gốc của tenant, ghép từ `WALLET_WEB_PUBLIC_SCHEME`, `host` của tenant và `WALLET_WEB_PUBLIC_PORT` (0025 điểm 20).
- Produces: đăng xuất: một nút trên bố cục gọi Server Action `logout()`, xoá phiên của ứng dụng, kết thúc phiên ở Keycloak của realm, rồi về trang chủ. Task 19 kiểm nó bằng trình duyệt.
- Produces: `GET /health/live` và `GET /health/ready`, không cần phiên hay tên máy của tenant và không bị chuyển hướng theo ngôn ngữ; `ready` trả 200 khi file tenant đã đọc được. Một đường dẫn không tồn tại trả 404 (sau khi theo chuyển hướng ngôn ngữ nếu có).

- [ ] **Step 1: Chọn thư viện bằng trang quyết định, tra phần còn lại**

Tra hướng dẫn xác thực và hướng dẫn đa ngôn ngữ trong tài liệu Next.js của phiên bản hiện hành, và tài liệu của các thư viện mà hai hướng dẫn đó nêu. Viết một trang quyết định cho hai lựa chọn: thư viện OIDC phía server (yếu tố: client bảo mật với authorization code và PKCE, làm mới token, đăng xuất ở Keycloak, nhiều issuer theo tên máy, phiên ở cookie mã hoá hay ở kho phía server, gọi điểm token và tải khoá ở `issuerInternalUrl` trong khi chuyển hướng trình duyệt tới `issuer`) và thư viện đa ngôn ngữ (yếu tố: dùng được ở cả thành phần phía server và phía trình duyệt, định dạng số và ngày theo ngôn ngữ). Không thư viện OIDC nào tách được địa chỉ nội bộ và `issuer`: dừng và báo (lựa chọn 19).

Tra thêm, ghi nguồn cho từng câu:

- `fetch` ở phía server của Next.js (hoặc client HTTP mà trang quyết định chọn) có cho đặt header `Host` không. Có: `apiFetch` đặt nó. Không: dừng và báo (lựa chọn 19).
- Next.js có tự so `Origin` với `Host` cho Server Action không, trả gì khi khác, và có áp cho Route Handler không. Phần nào không có thì `src/security/` tự kiểm.
- Thuộc tính `SameSite` của cookie phiên có giữ được phiên khi trình duyệt quay lại từ trang đăng nhập của Keycloak ở gốc khác không, với `Lax` và với `Strict`. Kết quả tra quyết giá trị (lựa chọn 20): `Strict` giữ được phiên thì ghi lại và báo, phiên điều phối chọn và ghi lại theo 0027; chỉ `Lax` giữ được thì giữ `Lax` và ghi nguồn; cả hai đều không thì dừng và báo.
- Tiền tố của tên cookie phiên (`__Host-Http-` mà RFC 10017 mục 6.1.3.2 khuyên, hoặc `__Host-`): điều kiện của từng tiền tố, trình duyệt nào áp dụng nó, thư viện phiên đã chọn có cho đặt tên cookie không, và nó có dùng được ở `http://alpha.localhost` không. Chọn tiền tố hoặc ghi lý do không dùng, rồi sửa 0025 điểm 20.
- Cách đặt giới hạn thời gian cho lời gọi phía server tới cổng và tới Keycloak.
- Độ dài và dạng của khoá phiên mà thư viện đã chọn đòi, để `ensure_secrets` sinh đúng.

- [ ] **Step 2: Viết test (hỏng trước)**

- `everyMessageKeyExistsInBothLanguages_IT06`: hai file thông điệp có cùng tập khoá.
- `layoutShowsTestEnvironmentNotice_IT07`: bố cục của mọi trang có dòng thông báo môi trường thử nghiệm ở cả hai ngôn ngữ.
- `noSignUpRouteExists_IT08`: không có trang hay liên kết đăng ký.
- `tenantIsResolvedFromHost`: `alpha.localhost` ra tenant `alpha`; tên máy lạ ra trang lỗi, không ra tenant mặc định.
- `brandingComesFromTenantsFile`: tên hiển thị trên bố cục bằng `displayName` của `alpha` trong file ở `WALLETPLATFORM_TENANTS_FILE`.
- `unauthenticatedVisitRedirectsToTenantRealm_IT02`: địa chỉ chuyển hướng thuộc `issuer` của `alpha`.
- `sessionCookieIsHttpOnlySecureSameSiteLax`: cookie phiên có `HttpOnly`, `Secure` và `SameSite=Lax`.
- `missingSecretsStopStartup`: thiếu `WALLET_WEB_CLIENT_SECRET` hoặc `WALLET_WEB_SESSION_SECRET` thì ứng dụng không khởi động và nêu tên biến, không in giá trị.
- `crossOriginPostIsRejected`: một yêu cầu đổi trạng thái (Server Action hoặc Route Handler) có `Origin: http://evil.localhost` và cookie phiên hợp lệ: 403; cổng giả không nhận yêu cầu nào. Cùng yêu cầu với `Origin` bằng gốc của `alpha`: được xử lý.
- `logoutEndsSessionHereAndAtKeycloak`: sau `logout()`, `getSession()` trả `null`, cookie phiên bị xoá, và Keycloak giả nhận yêu cầu kết thúc phiên.
- `apiFetchCallsInternalGatewayWithTenantHost`: cổng giả ở `WALLET_WEB_GATEWAY_URL` nhận yêu cầu có `Host: alpha.localhost`, `Authorization` có token của phiên.
- `slowGatewayReturnsUpstreamTimeoutWithinConfiguredTime`: `WALLET_WEB_GATEWAY_TIMEOUT_MS=1000`, cổng giả trả lời sau 3 giây: `apiFetch` trả lỗi mã `UPSTREAM_TIMEOUT` trong không quá 1,5 giây.
- `slowTokenRefreshEndsWithCodedErrorWithinConfiguredTime`: `WALLET_WEB_IDENTITY_TIMEOUT_MS=1000`, điểm token giả trả lời sau 3 giây khi token đã hết hạn: `apiFetch` trả lỗi mã `DEPENDENCY_TIMEOUT` trong không quá 1,5 giây.
- `expiredAccessTokenIsRefreshedOnce`: hai lời gọi `apiFetch` đồng thời khi token đã hết hạn chỉ gây một lần làm mới.
- `refreshFailureEndsSessionAndRedirectsToLogin`.
- `apiFetchSendsAcceptLanguageOfActiveLocale`.
- `healthEndpointsAnswerWithoutSessionOrTenantHost`: `GET /health/live` và `GET /health/ready` với `Host: localhost` trả 200, không chuyển hướng.

- [ ] **Step 3: Viết khung ứng dụng**

Mặc định tiếng Việt; có nút đổi ngôn ngữ và nút đăng xuất. Thương hiệu của tenant (tên hiển thị) đọc từ file tenant.

- [ ] **Step 4: Thu hẹp địa chỉ quay lại của `wallet-web`**

Viết test trước: trong `deploy/test/seed-identity.test.ts`, `clientSecretAndRedirectComeFromInputs` khẳng định `redirectUris` có đúng một phần tử, là địa chỉ quay lại chính xác của ứng dụng (gốc công khai cộng đường dẫn mà thư viện OIDC đã chọn dùng), và Keycloak trả 400 cho một đường dẫn khác dưới cùng gốc. Thấy test hỏng, rồi trong `scripts/seed-identity.sh` thay `<gốc công khai>/*` bằng địa chỉ đó. Đường dẫn quay lại phụ thuộc ngôn ngữ thì liệt kê từng địa chỉ, không dùng `*`.

Run: `mise exec -- pnpm nx test @wallet-platform/deploy`. Expected: đạt.

- [ ] **Step 5: Chạy test, nối vào lát, tài liệu, commit**

Run: `mise exec -- pnpm nx run-many -t lint typecheck test build -p wallet-web`
Expected: đạt; độ phủ không dưới ngưỡng. Run: `bash scripts/slice.sh up --all`, rồi `curl` trang chủ ở `http://alpha.localhost:<WALLET_WEB_PORT>` và đường dẫn đăng nhập của ứng dụng. Expected: `wallet-web` khoẻ; trang chủ trả 200 và có dòng môi trường thử nghiệm; đường dẫn đăng nhập chuyển hướng tới `issuer` của `alpha`. Đăng nhập thật bằng trình duyệt là việc của Task 16b. Ghi mức dùng bộ nhớ của container `wallet-web`.

```bash
git commit -m "feat: add wallet web app with server-side login and two languages"
```

### Task 16b: Bộ E2E và kịch bản đăng nhập

**Files:**

- Create: `apps/e2e/package.json`, `apps/e2e/README.md`, `apps/e2e/playwright.config.ts`, `apps/e2e/fixtures/settings.ts` (đọc các biến `E2E_*`), `apps/e2e/fixtures/credentials.ts`, `apps/e2e/fixtures/test.ts` (`test` dùng chung, xử lý nhãn `@observability`), `apps/e2e/tests/login.spec.ts`, `changes/stage-1/units/16b-e2e-scaffold.md`
- Modify: `docs/how-to/run-the-slice.md`, `docs/how-to/setup-machine.md` (nơi lưu trình duyệt của Playwright, tả bằng lời), `CLAUDE.md`

**Interfaces:**

- Consumes: `wallet-web` trong lát (Task 16a); file bí mật với `SAMPLE_PASSWORD_ALPHA_AN` (Task 5b); `sample-data.yaml` (Task 5a).
- Produces: project Nx `e2e` (`apps/e2e`) chạy bằng `mise exec -- pnpm nx e2e e2e` với một lát đang chạy, đọc các biến của dòng "Biến của bộ E2E" (Task 19 thêm `E2E_ENVIRONMENT`, Task 20 và 21 thêm bốn địa chỉ quan sát). `check.sh` chạy `lint` và `typecheck` của project này, không chạy target `e2e`. Target `e2e` chỉ gồm kịch bản dưới `apps/e2e/tests/`; test của lớp điều khiển môi trường nằm ở target riêng `e2e-control` (Task 19). Task 19, 20, 21, 22, 24, 25, 28 dùng project này.
- Produces: `apps/e2e/fixtures/test.ts` xuất `test`, `expect`; mọi kịch bản import từ đây. Kịch bản mang nhãn `@observability` theo đúng dòng "Kịch bản cần bộ quan sát".
- Produces: `passwordOf(tenantId, username)` và `sampleUser(tenantId, username)` trong `credentials.ts`: mật khẩu từ `E2E_CREDENTIALS_FILE`, số ví và tên hiển thị từ `deploy/tenants/sample-data.yaml`.

- [ ] **Step 1: Tra tài liệu**

Tra tài liệu Playwright, ghi nguồn: cài trình duyệt và biến môi trường đặt nơi lưu trình duyệt; nhãn của test, cách một fixture tự động đọc nhãn và bỏ qua test kèm lý do, và báo cáo hiện test bị bỏ qua thế nào.

- [ ] **Step 2: Cài trình duyệt của Playwright**

Đo ổ đĩa trước. Cài trình duyệt vào ổ không phải ổ hệ thống, theo biến môi trường đã tra ở Step 1. Đo ổ đĩa sau.

- [ ] **Step 3: Viết kịch bản đăng nhập (hỏng trước) và fixture dùng chung**

- `login.spec.ts`, `seededUserLogsInAndSeesDisplayName_IT02`: mở gốc ghép từ `E2E_SCHEME`, `E2E_BASE_HOST`, `E2E_PORT`; đăng nhập bằng `an`; thấy tên hiển thị của `an` và dòng môi trường thử nghiệm.
- Kiểm cookie `Secure` dùng được ở `http://alpha.localhost` trên trình duyệt mà Playwright dùng: kịch bản trên chỉ đạt khi trình duyệt gửi lại cookie phiên. Không dùng được: dừng và báo, kèm cách bật TLS cho lát theo tài liệu; không bỏ thuộc tính `Secure`.

- [ ] **Step 4: Chạy, chứng minh cơ chế nhãn**

Run: `bash scripts/slice.sh up --all && mise exec -- pnpm nx e2e e2e`
Expected: `seededUserLogsInAndSeesDisplayName_IT02` đạt. Thêm một kịch bản thử mang nhãn `@observability` gọi một địa chỉ không có ai nghe. Run: `E2E_OBSERVABILITY=off mise exec -- pnpm nx e2e e2e`. Expected: thoát 0, báo cáo ghi 1 kịch bản bị bỏ qua kèm lý do có `E2E_OBSERVABILITY=off`. Run lại với `E2E_OBSERVABILITY=on`. Expected: thoát khác 0. Xoá kịch bản thử; dán hai kết quả.

- [ ] **Step 5: Tài liệu, kiểm, commit**

Run: `bash scripts/check.sh`. Expected: thoát 0.

```bash
git commit -m "test: add playwright project with the login scenario"
```

### Task 17: Ứng dụng ví: số dư, chuyển tiền, thông báo

**Files:**

- Create: `apps/wallet-web/src/app/[locale]/wallet/` (trang số dư), `.../transfer/` (biểu mẫu và server action), `.../notifications/` (danh sách), `src/api/` (kiểu sinh từ hai file OpenAPI), test cạnh mã, `changes/stage-1/units/17-wallet-web-features.md`
- Modify: `apps/wallet-web/package.json` (công cụ sinh kiểu, script sinh, target và đầu vào Nx), `apps/wallet-web/README.md`, `apps/wallet-web/src/i18n/messages/vi.json`, `en.json`, `.gitignore` (kiểu sinh)

**Interfaces:**

- Consumes: `getSession`, `apiFetch` và `assertSameOrigin` của Task 16a; `messageFor` của Task 14; hai file OpenAPI của Task 3.
- Produces: các trang `/wallet`, `/transfer`, `/notifications` dưới tiền tố ngôn ngữ; server action `submitTransfer(formData): Promise<TransferFormState>`. Khoá chống trùng là một trường của biểu mẫu, sinh khi biểu mẫu mở, nên gửi lại đúng yêu cầu đó là gửi lại cùng khoá (Task 19 dựa vào điều này). Biểu mẫu có ô `note` tuỳ chọn, tối đa 140 ký tự.

- [ ] **Step 1: Sinh kiểu từ OpenAPI**

Tra công cụ sinh kiểu TypeScript từ OpenAPI, khoá phiên bản. Kiểu sinh không commit. Target sinh khai hai file `contracts/openapi/*.yaml` là đầu vào; `lint`, `typecheck`, `test` và `build` của `wallet-web` phụ thuộc target đó (Task 3 đã lo thứ tự với project khác, đây là phần sinh mã của chính project). Chứng minh: xoá kiểu sinh, chạy `typecheck` với `NX_SKIP_NX_CACHE=true`. Expected: đạt.

- [ ] **Step 2: Viết test (hỏng trước)**

- `walletPageShowsBalanceFormattedForLocale_IT03`: 1.000.000 hiện theo quy ước số của từng ngôn ngữ, kèm đơn vị tiền.
- `transferFormShowsNewBalanceAfterSuccess_IT04`: cổng giả trả số dư 1.000.000, nhận lệnh chuyển 150.000 với 201, rồi trả số dư 850.000; sau khi gửi biểu mẫu, trang số dư hiện 850.000 và thông báo thành công có số tiền 150.000 và số ví nhận.
- `transferFormCreatesOneIdempotencyKeyPerSubmission_IT15`: khoá sinh khi biểu mẫu mở; bấm gửi hai lần liền nhau gửi cùng một khoá; sau khi thành công, biểu mẫu mới có khoá mới.
- `retryAfterNetworkErrorReusesTheKey_IT16`.
- `apiErrorCodeIsShownInActiveLanguage_IT06`: với mỗi mã của `contracts/errors/error-codes.yaml`, câu hiện ra bằng `messageFor(code, locale)` ở cả `vi` và `en`; mã lạ ra thông điệp chung, không ra mã thô.
- `submitTransferFromForeignOriginIsRejected`: gọi `submitTransfer` với `Origin: http://evil.localhost`: 403, cổng giả không nhận lệnh chuyển nào (0025 điểm 20).
- `amountFieldRejectsNonIntegerBeforeSubmit`: `1.5`, `abc`, `0`, `-1` và `9007199254740992` bị chặn trước khi gửi; `9007199254740991` được gửi.
- `noteIsSentAndLimitedTo140Characters`: `note` đã nhập có trong lệnh gửi tới cổng giả; 141 ký tự bị chặn trước khi gửi.
- `notificationsPageRendersTransferReceivedFromParameters_IT05`: câu dựng từ `amount`, `currency`, `fromWalletNumber` theo ngôn ngữ.
- `emptyNotificationsShowsEmptyState`.
- `pagesAreNotCachedAcrossUsers`: hai phiên khác nhau không thấy dữ liệu của nhau (tra cơ chế lưu đệm của Next.js và ghi cấu hình đã dùng).

- [ ] **Step 3: Viết ba trang**

Số tiền nhập là số nguyên đồng. Không có chức năng nạp, rút (thiết kế mục 2.3 điểm 1). Câu chữ của lỗi API lấy từ `messageFor` của `@wallet-platform/platform-support`, không chép vào `messages/*.json`.

- [ ] **Step 4: Chạy test, thử trọn luồng với lát, tài liệu, commit**

Run: `mise exec -- pnpm nx run-many -t lint typecheck test build -p wallet-web`
Expected: đạt; độ phủ không dưới ngưỡng.

Thử trọn luồng bằng tay với `bash scripts/slice.sh up --all`, ghi từng bước và kết quả vào bản ghi: đăng nhập `an` ở `alpha.localhost`, chuyển 1.000 cho số ví của `binh`. Expected: trang số dư của `an` giảm đúng 1.000. Đăng nhập `binh` ở một ngữ cảnh trình duyệt khác. Expected: số dư tăng đúng 1.000; trang thông báo có một dòng mới với 1.000 và số ví của `an`, ở ngôn ngữ đang chọn. Đổi ngôn ngữ sang `en`. Expected: cùng dòng đó hiện bằng tiếng Anh.

```bash
git commit -m "feat: add balance, transfer and notification pages"
```

### Task 18: Danh sách quyền IAM và bảng chi phí cho buổi dựng

Task này phải xong trước Task 26, vì chủ dự án cần danh sách quyền để tạo tài khoản IAM (thiết kế mục 15). Ngay khi task đã merge, phiên điều phối gửi chủ dự án yêu cầu thứ nhất của chặng, gom mọi việc cần đứng tên chủ dự án mà lúc đó đã làm được; việc xây không chờ câu trả lời mà đi tiếp từ Task 19. Các yêu cầu được gom lại, ít lần nhất có thể. Bản ghi NS cho tên miền con thuộc yêu cầu thứ hai, vì giá trị của nó chỉ có sau khi Task 27a Step 5 tạo vùng Route 53; phần cập nhật chính sách IAM, nếu Task 27a thấy thiếu quyền, cũng đi cùng yêu cầu đó. Câu trả lời chưa có khi Task 25 đã merge: làm theo mục "Khi đầu vào của chủ dự án tới muộn" ở đầu kế hoạch.

**Files:**

- Create: `infra/aws/iam/agent-session-policy.json`, `infra/aws/iam/session-role-boundary.json` (ranh giới quyền cho mọi vai trò mà buổi dựng tạo), `infra/aws/iam/resource-star-exceptions.json` (danh sách ngoại lệ cho `"Resource": "*"`), `infra/aws/iam/check-policy.sh`, `infra/aws/iam/README.md`, `docs/how-to/aws-session.md` (phần chuẩn bị), `changes/stage-1/units/18-aws-iam-and-cost.md`
- Modify: `docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md` (nếu giá đã đổi), `scripts/check.sh` (chạy `check-policy.sh`), `mise.toml` (công cụ đọc JSON cho script), `docs/how-to/run-checks.md`

**Interfaces:**

- Produces: một chính sách IAM chỉ gồm các hành động mà Task 26, 27a, 27b, 28 cần, giới hạn theo vùng `ap-southeast-1` và theo nhãn tài nguyên của dự án ở chỗ dịch vụ cho phép; một ranh giới quyền `wallet-platform-session-boundary` mà mọi vai trò do buổi dựng tạo (vai trò của hàm chặn, vai trò của máy EC2) phải mang; danh sách việc chủ dự án làm, chia theo hai yêu cầu: yêu cầu thứ nhất (tạo người dùng IAM, tạo chính sách ranh giới từ file, gắn chính sách, đặt khoá truy cập của người dùng đó vào một hồ sơ AWS CLI trên máy phát triển; và cho biết bốn giá trị: `alert_email`, `project_domain`, tên hồ sơ AWS CLI đó, và nơi quản lý tên miền gốc có cho đặt bản ghi NS cho tên miền con không), yêu cầu thứ hai sau Task 27a Step 5 (đặt bản ghi NS, và cập nhật chính sách IAM nếu cần). Khoá truy cập không đi qua tin nhắn hay repo; các giá trị khác được điền vào `deploy/.secrets/aws-owner.env`. Email xác nhận đăng ký cảnh báo chỉ được gửi khi Task 26 áp hàng rào, nên việc bấm xác nhận thuộc Task 26 Step 5, không thuộc yêu cầu thứ nhất; bảng chi phí mỗi giờ đã đọc lại. Theo 0025 điểm 18, chính sách không có quyền nào cho CI đẩy image lên ECR.

- [ ] **Step 1: Liệt kê tài nguyên**

Từ thiết kế mục 7.2 và 12.2 và 0024: ngân sách và cảnh báo, hàm chặn và đường kích hoạt nó, nơi lưu trạng thái Terraform, VPC, subnet, Security Group, máy EC2, ổ EBS, Elastic IP, vùng Route 53 và bản ghi, kho ECR (đẩy image từ máy của agent trong buổi dựng, kéo từ máy EC2), quyền Systems Manager cho máy, vai trò của hàm chặn và của máy EC2. Thêm quyền đọc danh sách máy, ổ, snapshot, địa chỉ IP trong vùng mà không lọc theo nhãn, cho `leftovers` của Task 27b. Thêm quyền cho chứng chỉ TLS wildcard, vốn cần xác minh qua DNS: vai trò của máy EC2 được tạo và xoá bản ghi TXT `_acme-challenge` trong vùng của dự án và đọc trạng thái thay đổi, và ranh giới quyền cho phép đúng các hành động đó. Không thêm tài nguyên thiết kế không nêu; nếu thấy thiếu một thứ bắt buộc (ví dụ đường từ cảnh báo ngân sách tới hàm chặn, điều 0024 ghi là thiết kế chưa nêu), báo phiên điều phối kèm đề xuất (0027).

- [ ] **Step 2: Tra quyền của từng dịch vụ**

Tra trang tham chiếu quyền của AWS cho từng dịch vụ: hành động cần cho tạo, đọc, xoá; hành động nào giới hạn được theo nhãn hoặc theo vùng. Ghi nguồn cho từng nhóm hành động. Với Route 53, tra danh sách quyền mà tài liệu của hai phương án TLS ở Task 27b Step 2 (ACME của Traefik, cert-manager) đòi cho xác minh qua DNS, và khoá điều kiện nào giới hạn được theo tên và loại bản ghi (ứng viên: `route53:ChangeResourceRecordSetsNormalizedRecordNames`, `route53:ChangeResourceRecordSetsRecordTypes`). Với IAM, tra và trích nguồn cho: khoá điều kiện nào buộc một vai trò mới phải mang một ranh giới quyền đã định (ứng viên: `iam:PermissionsBoundary`) và áp được cho những hành động nào (tạo vai trò, gắn hay đặt chính sách cho vai trò); cách giới hạn `iam:PassRole` theo tên vai trò và theo dịch vụ nhận vai trò (ứng viên: `iam:PassedToService`); những hành động nào cho phép gỡ hoặc sửa ranh giới quyền. Không có khoá điều kiện nào buộc được ranh giới: dừng và báo, vì khi đó quyền tạo vai trò cho phép tự nâng quyền. Công cụ đọc JSON cho `check-policy.sh` (ví dụ `jq`): có trong registry của mise thì thêm vào `mise.toml`; không có thì ghi lại và dùng cách cài mà tài liệu công cụ nêu, khoá phiên bản.

- [ ] **Step 3: Viết test cho chính sách (hỏng trước)**

`infra/aws/iam/check-policy.sh` đọc hai file chính sách và `resource-star-exceptions.json` (mỗi mục có `sid`, `actions`, `reason`, `source`), và thoát 1, in câu lệnh vi phạm, khi:

- có `"Action": "*"`, hoặc `"Resource": "*"` ở một câu lệnh mà `Sid` và tập hành động không khớp đúng một mục của `resource-star-exceptions.json`;
- một mục của `resource-star-exceptions.json` thiếu `reason` hay `source`, hoặc không khớp câu lệnh nào (ngoại lệ thừa);
- một câu lệnh cho phép tạo vai trò, gắn hay đặt chính sách cho vai trò mà không có điều kiện ranh giới quyền bằng `wallet-platform-session-boundary`;
- `iam:PassRole` có tài nguyên không giới hạn ở vai trò tên bắt đầu bằng `wallet-platform-`, hoặc không có điều kiện dịch vụ nhận vai trò thuộc Lambda và EC2;
- chính sách cho phép xoá, sửa phiên bản, hay gỡ ranh giới quyền khỏi vai trò, hoặc cho phép tạo người dùng IAM, khoá truy cập, hay gắn chính sách cho người dùng;
- ranh giới quyền cho phép bất kỳ hành động IAM nào.

Thêm bước "aws: iam policy checks" chạy script này vào `check.sh`. Chứng minh: một bản sao thử của chính sách với `iam:PassRole` trên `*` làm script thoát 1 và nêu câu lệnh đó; một bản sao thêm một hành động vào câu lệnh đang có ngoại lệ mà không sửa danh sách cũng làm script thoát 1.

- [ ] **Step 4: Viết chính sách và kiểm cú pháp**

Chỗ buộc phải dùng `*` thì thêm một mục vào `resource-star-exceptions.json`; `README.md` trỏ tới file đó, không chép lại. Kiểm cú pháp bằng công cụ mà tài liệu AWS nêu chạy được không cần tài khoản; nếu chỉ kiểm được khi có tài khoản thì ghi là chưa kiểm và kiểm ở Task 26. Run: `bash infra/aws/iam/check-policy.sh`. Expected: thoát 0.

- [ ] **Step 5: Đọc lại bảng giá**

Đọc lại từng giá của 0024 ở đúng nguồn nó ghi. Giá nào đổi: sửa 0024 kèm ngày. Tính lại ví dụ một buổi 4 giờ và số buổi tối đa trong tháng trước mức 50% và 100% của 20 USD, theo cách giữ địa chỉ IPv4 mà chủ dự án đã chọn ở 0024 (chưa chọn: tính cả hai cách như 0024).

- [ ] **Step 6: Viết phần chuẩn bị của hướng dẫn, kiểm, commit**

Hướng dẫn không chứa mã tài khoản, tên miền hay địa chỉ email thật; dùng chỗ giữ `<...>`.

```bash
git commit -m "docs: add narrow IAM policy and cost sheet for AWS sessions"
```

---

## Tuần 4: kiểm thử đầu cuối, quan sát, đóng gói

### Task 19: Kịch bản E2E và ba tiêu chí xong ở mức hệ thống

**Topics:** `testing/e2e-testing-playwright`

**Files:**

- Create: `apps/e2e/tests/internal-transfer.spec.ts`, `apps/e2e/tests/session-security.spec.ts`, `apps/e2e/tests/public-notice.spec.ts`, `apps/e2e/tests/resilience.spec.ts`, `apps/e2e/fixtures/environment.ts` (lớp điều khiển môi trường: dừng và bật một thành phần), `apps/e2e/fixtures/environment-compose.ts` (bản cài cho lát Compose), `apps/e2e/control/environment-compose.spec.ts`, `apps/e2e/playwright.control.config.ts`, `changes/stage-1/units/19-e2e.md`
- Modify: `apps/e2e/package.json` (target `e2e-control`), `apps/e2e/playwright.config.ts`, `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: project `e2e`, `apps/e2e/fixtures/test.ts` và các biến ở dòng "Biến của bộ E2E" (Task 16b); đăng xuất, kiểm `Origin` của Task 16a; biểu mẫu có khoá chống trùng của Task 17; lát đầy đủ bật bằng `bash scripts/slice.sh up --all` (Task 6b; mục của từng service ở Task 6b, 12, 13, 16a).
- Ràng buộc từ Task 5b: tới một tài nguyên người dùng của Keycloak Admin API chỉ bằng `adminPath` (`deploy/test/admin-api.ts`) trong TypeScript và `realm_url` (`scripts/seed-identity.sh`) trong shell, không viết liền đường dẫn: `scripts/check-public-safety.sh` bắt đường dẫn viết liền, và trang 0026 không có danh sách cho qua.
- Produces: `mise exec -- pnpm nx e2e e2e` chạy mọi kịch bản với một lát đang chạy; thoát khác 0 khi một kịch bản hỏng. Interface `EnvironmentControl { stop(component: 'notification' | 'kafka' | 'wallet-ledger'): Promise<void>; start(component): Promise<void> }`, chọn bản cài bằng `E2E_ENVIRONMENT` (`compose` mặc định; Task 24 thêm `k8s`). Task 21, 24, 28 dùng lại các test này.
- Produces: target Nx `e2e-control` của project `e2e`, dùng `playwright.control.config.ts`: tự kiểm lớp điều khiển môi trường, chạy file `apps/e2e/control/environment-<E2E_ENVIRONMENT>.spec.ts`. Nó không phải kịch bản: target `e2e` không chạy nó và không đếm nó, kể cả trong số bị bỏ qua. Task này chạy nó trên Compose; Task 24 thêm bản `k8s`.

- [ ] **Step 1: Viết lớp điều khiển môi trường**

`environment-compose.ts` dừng và bật một container của lát bằng `docker compose` với đúng file của `deploy/compose/`, và chờ kiểm khoẻ có giới hạn thời gian. Lời gọi này theo quy tắc về `docker compose` ở mục "Global Constraints". Test `composeControlStopsAndStartsNotification` trong `apps/e2e/control/environment-compose.spec.ts`: sau `stop('notification')`, `slice.sh status` báo container dừng; sau `start`, báo khoẻ. Run: `bash scripts/slice.sh up --all && mise exec -- pnpm nx e2e-control e2e`. Expected: 1 test đạt.

- [ ] **Step 2: Viết kịch bản chính (hỏng trước)**

`internal-transfer.spec.ts`, một test `transferIsSeenByRecipient_IT02_IT03_IT04_IT05`: An đăng nhập ở tên miền con của tenant, thấy số dư của mình, chuyển 150.000 cho số ví của Bình, thấy số dư giảm 150.000; Bình đăng nhập ở một ngữ cảnh trình duyệt khác, thấy số dư tăng 150.000 và một thông báo có số tiền đó. Test tính theo chênh lệch: đọc số dư của hai người trước khi chuyển và so sau khi chuyển, để chạy lại được trên một lát đã dùng; không khẳng định nào dùng giá trị `openingBalance`. Mọi lần chạy trọn bộ chuyển tiền theo cả hai chiều hoặc với số tiền nhỏ, để số dư của `an` không cạn sau nhiều lần chạy; số dư không đủ thì test hỏng với thông báo nêu số dư.

- [ ] **Step 3: Viết kiểm tra phiên của 0019 và của giao diện công khai**

`session-security.spec.ts`: sau khi đăng nhập, không chuỗi nào trong `localStorage`, `sessionStorage`, `document.cookie` có dạng ba đoạn base64 ngăn bằng dấu chấm; cookie phiên có `HttpOnly`, `Secure`, `SameSite=Lax`; cookie của `alpha` không được gửi tới tên máy của tenant khác. Thêm ba test:

- `foreignOriginIsRejected`: phát lại yêu cầu của biểu mẫu chuyển tiền với cookie phiên của `an` và `Origin: http://evil.localhost`: 403; số dư của `an` không đổi.
- `logoutEndsTheSession`: sau khi `an` đăng xuất, mở `/wallet` dẫn tới trang đăng nhập của Keycloak và trang đó đòi mật khẩu.
- `gatewayRejectsCallWithoutToken_IT09`: `GET /v1/wallets/me` ở `E2E_GATEWAY_URL` không có token nhận 401 `UNAUTHENTICATED` (0019 mục Confirmation).

Không kịch bản nào lấy hay gửi token (realm đang chạy không cho lấy bằng mật khẩu, Task 5a kiểm): mọi hành vi của cổng cần token đã được chứng minh bằng test tích hợp của Task 8, 9 và 12.

`public-notice.spec.ts`, test `publicPagesShowTestNoticeAndNoSignUp_IT07_IT08`: trang chủ của ứng dụng ví và trang đăng nhập của Keycloak mà nó chuyển tới đều có dòng môi trường thử nghiệm, ở `vi` và ở `en`; không trang nào có liên kết đăng ký.

- [ ] **Step 4: Viết ba kiểm tra bền vững**

`resilience.spec.ts`, mọi việc dừng và bật đi qua `EnvironmentControl`:

- `doubleSubmitChargesOnce_IT16`: trên trình duyệt, `an` mở biểu mẫu, bấm gửi hai lần liền nhau, rồi test phát lại đúng yêu cầu đầu tiên của biểu mẫu (Playwright bắt yêu cầu đó và gửi lại trong cùng ngữ cảnh, nên cùng cookie, cùng nội dung, cùng khoá chống trùng). Khẳng định: lần phát lại cho kết quả thành công; số dư của `an` giảm đúng một lần số tiền; `binh` có đúng một thông báo mới.
- `notificationArrivesAfterNotificationServiceRestart_IT22`: dừng thành phần thông báo, chuyển tiền, bật lại, thông báo xuất hiện trong 60 giây.
- `transferWorksWhileKafkaRestarts`: dừng Kafka, chuyển tiền thành công, bật lại, thông báo tới trong 60 giây.

- [ ] **Step 5: Chạy ba lần liền (Proof IT-27 trên máy)**

Run: `bash scripts/slice.sh up --all && mise exec -- pnpm nx e2e e2e`
Expected: target `e2e` đạt ba lần liên tiếp, không kịch bản nào bị bỏ qua (chưa có kịch bản `@observability`). Test nào chập chờn thì sửa nguyên nhân, không thêm lần thử lại vô điều kiện. Dán đầu ra của lần thứ ba vào bản ghi dưới tiêu đề `### Proof IT-27 (máy)`, kèm dòng `Kết quả: đạt`.

- [ ] **Step 6: Đo bộ nhớ của lát đầy đủ, tài liệu, commit**

Ghi mức dùng bộ nhớ của từng container và tổng của lát đầy đủ (mục "Số đo của máy" của Global Constraints).

```bash
git commit -m "test: add end-to-end scenarios for internal transfer"
```

### Task 20: Một trace liền từ trình duyệt tới thông báo

**Topics:** `observability/observability-three-pillars`, `observability/opentelemetry`, `observability/opentelemetry-node-sdk`, `observability/tempo`

**Files:**

- Create: `deploy/compose/observability.yaml`, `deploy/observability/alloy/`, `deploy/observability/tempo/`, `apps/e2e/tests/trace.spec.ts` (nhãn `@observability`), cấu hình OpenTelemetry trong bốn thành phần, phần OpenTelemetry của trình duyệt trong `apps/wallet-web/src/telemetry/`, Route Handler `apps/wallet-web/src/app/telemetry/v1/traces/route.ts`, `changes/stage-1/units/20-tracing.md`
- Modify: `OutboxWriter`, `OutboxRelay` (mang ngữ cảnh trace), test `relayPublishesProtobufWithHeaders_IT20` của Task 10 (bỏ khẳng định "không có header `traceparent`"), bên nghe của Task 13, `apiFetch` của Task 16a, `apps/e2e/fixtures/settings.ts` (`E2E_TEMPO_URL`), `deploy/compose/services.yaml`, `scripts/slice.sh` (thêm `up --obs`), `deploy/versions.env` (`ALLOY_IMAGE`, `TEMPO_IMAGE`, `TEMPO_PORT`)

**Interfaces:**

- Consumes: `outbox_event.trace_parent` (để trống từ Task 10); project `e2e` và nhãn `@observability` của Task 16b; lát đầy đủ của Task 19; `getSession`, `assertSameOrigin` của Task 16a.
- Produces: mọi thành phần gửi trace bằng OTLP tới Alloy; Alloy chuyển tới Tempo. Tên service trong trace: `wallet-web-browser` (span của trình duyệt), `wallet-web`, `api-gateway`, `wallet-ledger`, `notification`. Trình duyệt gửi span tới Route Handler `POST /telemetry/v1/traces` của ứng dụng ví cùng tên miền, Route Handler chuyển tiếp tới Alloy ở `WALLET_WEB_OTLP_FORWARD_URL`; bộ thu không mở ra ngoài (0025 điểm 17). Đường này tới được từ Internet nên chỉ nhận yêu cầu có phiên hợp lệ, `Origin` bằng gốc của tenant, kiểu nội dung của OTLP qua HTTP mà bộ xuất của trình duyệt dùng, và thân không quá `WALLET_WEB_OTLP_MAX_BODY_BYTES` (mặc định 65536); lần lượt sai thì trả 401 `UNAUTHENTICATED`, 403 `ORIGIN_NOT_ALLOWED`, 415 `UNSUPPORTED_MEDIA_TYPE`, 413 `PAYLOAD_TOO_LARGE`, và không chuyển gì đi. Lời gọi tới Alloy có giới hạn `WALLET_WEB_OTLP_TIMEOUT_MS` (mặc định 2000); quá hạn thì trả 504 `UPSTREAM_TIMEOUT`, không nối được thì 503 `UPSTREAM_UNAVAILABLE`. Ngữ cảnh trace đi qua HTTP bằng header `traceparent`. Qua outbox: `OutboxWriter` ghi `traceparent` của yêu cầu vào `outbox_event.trace_parent`; `OutboxRelay` mở cho mỗi hàng một span gửi có ngữ cảnh lưu trong hàng làm cha (hoặc liên kết, theo Step 1), và để instrumentation của bên phát Kafka đặt header `traceparent` từ span đó; relay không tự chép header.

- [ ] **Step 1: Tra tài liệu**

Tra và ghi nguồn cho từng câu:

- Hỗ trợ OpenTelemetry của phiên bản Spring Boot đang khoá (kể cả cho Spring Cloud Gateway và Spring for Apache Kafka).
- Instrumentation của bên phát Kafka trong cách gắn đã chọn cho Spring: có đặt `traceparent` từ span hiện hành không, và khi message đã có header `traceparent` thì nó thay hay thêm một header thứ hai. Câu trả lời quyết định relay chỉ mở span và để instrumentation đặt header (cách của Interfaces), và test `relayPublishesExactlyOneTraceparentHeader` giữ nguyên.
- Span gửi của relay nên là con của ngữ cảnh lưu trong hàng hay có liên kết span tới nó, theo quy ước ngữ nghĩa của OpenTelemetry cho messaging; ghi lựa chọn trong trang `opentelemetry`.
- OpenTelemetry cho Node và cho client Kafka đã chọn ở Task 13.
- Phần OpenTelemetry trong tài liệu Next.js của phiên bản đang khoá: span của `fetch` phía server có truyền `traceparent` sang cổng không (0019 ghi là chưa xác nhận); cách tạo span ở trình duyệt, gửi span qua một Route Handler cùng tên miền, và đưa ngữ cảnh của span trình duyệt vào yêu cầu Server Action để span phía server là con của nó. Không làm được với phiên bản Next.js đang khoá: dừng và báo (0025 điểm 17); không tự chuyển sang trace bắt đầu ở phía server.
- Grafana Alloy nhận OTLP và gửi tới Tempo; API tìm trace của Tempo.

- [ ] **Step 2: Viết test trace (hỏng trước)**

`trace.spec.ts`, `oneTraceSpansBrowserToNotification_IT23`: thực hiện một lệnh chuyển qua giao diện, lấy mã trace của lệnh đó từ span của trình duyệt, hỏi Tempo ở `E2E_TEMPO_URL` cho tới khi trace đủ hoặc hết 60 giây. Khẳng định: một mã trace duy nhất có span của cả năm tên service; span gốc của trace thuộc `wallet-web-browser`; span phía server của `wallet-web` là con của span trình duyệt; span của `api-gateway` là con cháu của span của `wallet-web` (0019 mục Confirmation); span của `wallet-ledger` là con cháu của span của `api-gateway`; span nghe Kafka của `notification` nối với span gửi của relay, và span gửi nối với ngữ cảnh lưu trong hàng outbox (là con, hoặc có liên kết span, theo Step 1).

- [ ] **Step 3: Gắn OpenTelemetry vào từng thành phần**

Địa chỉ nhận OTLP, tên service, tỉ lệ lấy mẫu là cấu hình. Khi bộ quan sát không chạy, các thành phần vẫn chạy bình thường (kiểm ở Step 5: `slice.sh up --all` không có `--obs`). Test của Route Handler, viết trước, với Alloy giả; mỗi lần yêu cầu bị từ chối (401, 403, 415, 413) Alloy giả không nhận gì:

- `telemetryRouteRequiresSession`: không có phiên: 401 `UNAUTHENTICATED`.
- `telemetryRouteRejectsForeignOrigin`: `Origin: http://evil.localhost`, có phiên: 403 `ORIGIN_NOT_ALLOWED`.
- `telemetryRouteRejectsOtherContentTypes`: `text/plain`: 415 `UNSUPPORTED_MEDIA_TYPE`.
- `telemetryRouteCapsBodySize`: thân lớn hơn `WALLET_WEB_OTLP_MAX_BODY_BYTES` một byte: 413 `PAYLOAD_TOO_LARGE`, kể cả khi yêu cầu không khai `Content-Length`; đúng bằng giới hạn: được chuyển.
- `telemetryRouteForwardsValidSpans`: yêu cầu hợp lệ: Alloy giả nhận đúng thân đó, không nhận cookie hay token.
- `slowCollectorTimesOutWithinConfiguredTime`: `WALLET_WEB_OTLP_TIMEOUT_MS=1000`, Alloy giả trả lời sau 3 giây: 504 `UPSTREAM_TIMEOUT` trong không quá 1,5 giây; một lệnh chuyển gửi cùng lúc vẫn thành công.

- [ ] **Step 4: Giữ ngữ cảnh qua outbox**

Test (hỏng trước), Kafka và PostgreSQL thật:

- `outboxRowCarriesTraceParentOfRequest`: với một span đang mở khi gọi lệnh chuyển, `outbox_event.trace_parent` có cùng mã trace với span đó.
- `relayPublishesExactlyOneTraceparentHeader`: message đọc từ topic có đúng một header `traceparent`, và mã trace trong đó bằng mã trace trong `trace_parent` của hàng.
- `rowWithoutTraceParentIsStillPublished`: hàng có `trace_parent` trống (ghi trước khi có Task 20) vẫn được gửi, với một header `traceparent` của span gửi.

Sửa `relayPublishesProtobufWithHeaders_IT20` của Task 10 cùng lúc: khẳng định "không có header `traceparent`" mâu thuẫn với `relayPublishesExactlyOneTraceparentHeader`, nên đổi thành đúng một header `traceparent`; các khẳng định khác của test đó giữ nguyên.

- [ ] **Step 5: Chạy, đo, ghi**

Run: `bash scripts/slice.sh up --all --obs && mise exec -- pnpm nx e2e e2e`
Expected: mọi kịch bản đạt, kể cả `trace.spec.ts`, không cái nào bị bỏ qua. Run: `bash scripts/slice.sh down && bash scripts/slice.sh up --all && E2E_OBSERVABILITY=off mise exec -- pnpm nx e2e e2e`. Expected: mọi kịch bản không mang nhãn đạt; đúng 1 kịch bản (`oneTraceSpansBrowserToNotification_IT23`) bị bỏ qua với lý do đã định. Ghi mức dùng bộ nhớ của từng container và tổng của lát có bộ quan sát (mục "Số đo của máy" của Global Constraints). Nếu vượt khoảng 8 GB: áp điều thiết kế mục 3 cho phép (bộ quan sát ở chế độ một tiến trình), ghi số đo trước và sau.

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: trace one transfer from browser to notification"
```

### Task 21: Log gắn mã trace, metric và bảng theo dõi

**Topics:** `observability/prometheus`, `observability/loki`, `observability/grafana`, `observability/log-shipping-alloy`

**Files:**

- Create: `deploy/observability/loki/`, `deploy/observability/prometheus/`, `deploy/observability/grafana/provisioning/`, `deploy/observability/grafana/dashboards/internal-transfer.json`, `apps/e2e/tests/observability.spec.ts` (nhãn `@observability`), `changes/stage-1/units/21-logs-metrics-dashboard.md`
- Modify: `deploy/compose/observability.yaml`, `deploy/versions.env` (`LOKI_IMAGE`, `PROMETHEUS_IMAGE`, `GRAFANA_IMAGE` và ba cổng), `scripts/lib/secrets.sh` (`GRAFANA_ADMIN_PASSWORD`), `apps/e2e/fixtures/settings.ts` (`E2E_LOKI_URL`, `E2E_PROMETHEUS_URL`, `E2E_GRAFANA_URL`), cấu hình log của bốn thành phần

**Interfaces:**

- Consumes: `up --obs`, Alloy và Tempo của Task 20; nhãn `@observability` của Task 16b; `EnvironmentControl` của Task 19; metric `notification_events_skipped_total` của Task 13.
- Produces: log dạng JSON có trường `trace_id`, `span_id`, `service`, `tenant_id`; metric HTTP của ba service phía sau có nhãn route và mã trạng thái; một bảng Grafana nạp từ file với ba hàng: tần suất, tỉ lệ lỗi, độ trễ theo phân vị, cho cổng, sổ cái và thông báo.

- [ ] **Step 1: Tra tài liệu**

Tra: Alloy thu log (từ container hay nhận OTLP) và gửi Loki; Prometheus nhận metric từ Alloy hay tự kéo; nạp nguồn dữ liệu và bảng cho Grafana bằng file; liên kết từ dòng log sang trace trong Grafana. Ghi nguồn và lý do chọn đường đi của log và metric; ưu tiên một đường chạy được giống nhau ở lát Compose và trong cụm K8s, vì Task 23b đưa cùng cấu hình vào chart.

- [ ] **Step 2: Viết test (hỏng trước)**

`observability.spec.ts`:

- `logsOfAllServicesCarryTheTraceId_IT24`: sau một lệnh chuyển, hỏi Loki theo mã trace: có ít nhất một dòng của mỗi service trên luồng.
- `logsNeverContainTokens`: lấy log của lần chạy cho từng service trong `wallet-web`, `api-gateway`, `wallet-ledger`, `notification`. Khẳng định: mỗi service có ít nhất một dòng (kết quả rỗng làm test hỏng), và không dòng nào chứa chuỗi có dạng JWT hay header `Authorization`.
- `requestRateErrorRateAndLatencyAreQueryable_IT25`: 20 lệnh chuyển gửi bằng biểu mẫu của ứng dụng ví: 10 lệnh thành công; 5 lệnh với số tiền lớn hơn số dư (422 `INSUFFICIENT_FUNDS`); 5 lệnh từ các biểu mẫu mở sẵn, gửi trong lúc `wallet-ledger` bị dừng bằng `EnvironmentControl` của Task 19 (cổng trả 503 `UPSTREAM_UNAVAILABLE` hoặc 504 `UPSTREAM_TIMEOUT`), rồi bật lại `wallet-ledger`; `binh` mở trang thông báo 5 lần. Khẳng định: ba truy vấn mà bảng dùng (tần suất, tỉ lệ lỗi, độ trễ) trả dữ liệu khác rỗng cho cả cổng, sổ cái và thông báo; tỉ lệ lỗi của cổng lớn hơn 0; tỉ lệ lỗi của sổ cái bằng 0, vì 5 lỗi 422 là lỗi của người gọi; tỉ lệ lỗi của thông báo bằng 0.
- `skippedEventsMetricIsQueryable`: truy vấn `notification_events_skipped_total` trong Prometheus trả chuỗi dữ liệu cho cả hai `reason`, kể cả khi giá trị bằng 0 (Task 13 khởi tạo chúng).
- `dashboardFileLoadsWithoutErrors`: API của Grafana trả bảng với đủ ba hàng.

- [ ] **Step 3: Cấu hình log, metric, bảng**

Tỉ lệ lỗi chỉ đếm câu trả lời 5xx; lỗi 4xx do người gọi không tính là lỗi của service. Ghi định nghĩa trong trang `observability-three-pillars`.

- [ ] **Step 4: Chạy, đo bộ nhớ, tài liệu, commit**

Run: `bash scripts/slice.sh up --all --obs && mise exec -- pnpm nx e2e e2e`
Expected: mọi kịch bản đạt, kể cả `observability.spec.ts` và `trace.spec.ts`, không cái nào bị bỏ qua. Ghi mức dùng bộ nhớ của các container mới và tổng của lát (mục "Số đo của máy" của Global Constraints).

```bash
git commit -m "feat: add trace-correlated logs, metrics and a RED dashboard"
```

### Task 22: Image container và quét bằng Trivy

**Topics:** `cicd/trivy`

**Files:**

- Create: các `.dockerignore`, `scripts/images.sh`, `docs/architecture/09-decisions/00NN-container-image-build.md`, `changes/stage-1/units/22-images-trivy.md`
- Modify: `services/wallet-ledger/Dockerfile`, `services/api-gateway/Dockerfile`, `services/notification/Dockerfile`, `apps/wallet-web/Dockerfile` (bản tối thiểu của Task 6b, 12, 13, 16a), `mise.toml` và `mise.lock` (Trivy), `deploy/compose/services.yaml` (dùng image do `images.sh` dựng), `scripts/slice.sh` (`up --all` gọi `images.sh build` thay cho bước dựng jar và đầu ra Node), `deploy/versions.env`, `scripts/check.sh` (bước "images: trivy config scan"), `docs/how-to/run-checks.md`, `docs/how-to/run-the-slice.md`, `CLAUDE.md`

**Interfaces:**

- Consumes: bốn Dockerfile tối thiểu và mục của chúng trong `deploy/compose/services.yaml`; các đường dẫn ở dòng "Điểm kiểm khoẻ".
- Produces: bước "images: trivy config scan" trong `check.sh`: Trivy quét cấu hình của các Dockerfile và của `deploy/`, thoát khác 0 theo mức đã chọn. Lúc này `deploy/` chưa có chart; Task 23a, 23b lo giá trị mà việc quét chart cần và chứng minh chart được quét thật. Quét image không nằm trong `check.sh`; nó chạy trong job `images` của CI (Task 25).
- Produces: `bash scripts/images.sh build|scan [<tên>]`. `build` dựng bốn image với tên `wallet-platform/<thành phần>` và nhãn là mã commit; `scan` chạy Trivy trên từng image và thoát khác 0 khi có lỗ hổng từ mức đã chọn trở lên có bản vá. Task 23a, 24, 25, 28 dùng đúng tên image này.
- Mọi image có jar chứa `kafka-protobuf-provider`, trước hết là `wallet-ledger`, mang theo thông báo mà Confluent Community License đòi kèm mỗi bản, và `images.sh build` có một kiểm tra cho thấy thông báo nằm trong image (0020, mục "Giấy phép của serializer Java").

- [ ] **Step 1: Chọn cách dựng image bằng trang quyết định**

Tra tài liệu Spring Boot về dựng image (Dockerfile với jar tách lớp, hay buildpack), tài liệu Next.js về đầu ra chạy độc lập, tài liệu Docker về dựng nhiều giai đoạn, và image nền chính thức cho Java và Node. Yếu tố: kích thước, chạy bằng người dùng không phải root, dựng lại được, thời gian dựng trên CI. Ghi nguồn. Viết lại bốn Dockerfile tối thiểu theo cách đã chọn; trang quyết định ghi bản tối thiểu khác bản cuối ở đâu.

- [ ] **Step 2: Tra Trivy và thêm vào `mise.toml`**

Tra các lệnh con quét image, quét cấu hình, mức nghiêm trọng, cờ chỉ báo lỗi khi có bản vá, file bỏ qua. Mức chặn và lý do ghi trong trang `trivy`.

- [ ] **Step 3: Viết kiểm tra cho image (hỏng trước)**

Trong `images.sh`, sau khi dựng: mỗi image chạy bằng người dùng không phải root; không image nào chứa file `.env`, khoá hay thư mục `.git`; mỗi image khởi động và trả lời kiểm khoẻ trong giới hạn thời gian: `/actuator/health/liveness` với `wallet-ledger` và `api-gateway`, `/health/live` với `notification` và `wallet-web` (kiểm sống, vì image chạy một mình không có phụ thuộc). Ứng dụng nào không khởi động được khi thiếu phụ thuộc thì kiểm trên lát ở Step 6 và ghi rõ.

- [ ] **Step 4: Viết Dockerfile, dựng, quét**

Run: `bash scripts/images.sh build && bash scripts/images.sh scan`
Expected: thoát 0. Có phát hiện: nâng image nền hoặc thư viện; chỉ thêm vào file bỏ qua khi có lý do ghi kèm từng mục và ngày xem lại.

- [ ] **Step 5: Chứng minh Trivy bắt được**

Dựng một image thử từ một image nền cũ có lỗ hổng đã biết (chọn theo cơ sở dữ liệu của Trivy, ghi nguồn). Expected: `scan` thoát khác 0. Xoá image thử. Thêm một lỗi cấu hình mà Trivy bắt (ví dụ Dockerfile chạy bằng root) trên bản làm việc, chạy `bash scripts/check.sh`. Expected: thoát khác 0 ở bước "images: trivy config scan"; hoàn nguyên.

- [ ] **Step 6: Lát chạy bằng image, E2E, đo ổ đĩa, tài liệu, commit**

Run: `bash scripts/slice.sh up --all --obs && E2E_OBSERVABILITY=on mise exec -- pnpm nx e2e e2e`
Expected: trọn bộ kịch bản đạt với image vừa dựng, kể cả các kịch bản `@observability`, không cái nào bị bỏ qua (Dockerfile mới có thể làm mất phần gắn OpenTelemetry, nên lần này chạy đủ). Ghi kích thước từng image và kết quả so với ngưỡng ổ đĩa.

```bash
git commit -m "build: add container images and trivy scanning"
```

### Task 23a: Helm chart của ứng dụng và route

**Topics:** `platform/helm`

**Files:**

- Create: `deploy/helm/wallet-ledger/`, `deploy/helm/api-gateway/`, `deploy/helm/notification/`, `deploy/helm/wallet-web/`, `deploy/helm/slice/` (chart gom: `Chart.yaml`, `values.yaml`, `values-local.yaml`, `templates/_helpers.tpl`, mẫu ConfigMap `tenants` và ConfigMap `sample-data`, `templates/gateway.yaml`, `templates/httproutes.yaml`), `deploy/helm/check-rendered.sh` (kiểm đầu ra đã dựng), `deploy/test/helm-tenants.test.ts`, `deploy/test/helm-routes.test.ts`, `changes/stage-1/units/23a-application-charts.md`
- Modify: `mise.toml` và `mise.lock` (Helm, công cụ kiểm manifest), `scripts/check.sh` (bước "helm: lint and rendered manifests"; bước "images: trivy config scan" nhận giá trị cho chart), `docs/how-to/run-checks.md`, `CLAUDE.md`

**Interfaces:**

- Consumes: bước "images: trivy config scan" của Task 22; cấu hình OTLP của bốn ứng dụng (Task 20); lược đồ `deploy/tenants/tenants.schema.json` và `sample-data.yaml` của Task 5a; tên image của Task 22; các dòng "Điểm kiểm khoẻ" và "Địa chỉ issuer" cùng mục "Bí mật" của "Hợp đồng dùng chung".
- Produces: chart `slice` dựng bốn ứng dụng, file tenant, dữ liệu mẫu và route. Task 23b thêm phụ thuộc và bộ quan sát vào chính chart này; Task 24 cài nó lên cụm. Giá trị: `global.domain` (tên miền gốc của lát; tenant nằm ngay dưới nó), `global.tenants[]` (mỗi mục `id`, `displayName`, `audience`, `webClientId`), `global.publicScheme`, `global.publicPort` (lựa chọn 20), `global.image.registry`, `global.image.tag`, `global.secretName` (mặc định `slice-secrets`), `global.tls.enabled` và `global.tls.secretName` (listener HTTPS của `Gateway`; tắt ở `values-local.yaml`), `global.edge.enabled` (tắt được `Gateway` và mọi `HTTPRoute`), `walletLedger.sampleData.enabled`, `walletLedger.sampleData.tenants` (chart chuyển thành `walletplatform.sample-data.enabled` và `walletplatform.sample-data.tenants`; `values-local.yaml` bật cho `alpha`), `global.sampleData.file` (nội dung của `sample-data.yaml`), `apiGateway.diagnostics.enabled` (mặc định `false`), `global.observability.mode` (mặc định `in-cluster`) và `global.observability.otlpEndpoint` theo dòng "Bộ quan sát trong cụm": `in-cluster` cho bốn ứng dụng gửi OTLP tới Service `alloy`, `external` tới `otlpEndpoint`, `off` không gửi.
- Produces: ConfigMap `tenants` chứa file tenant đúng lược đồ: `host` = `<id>.<global.domain>`, `issuer` theo dòng "Địa chỉ issuer", `issuerInternalUrl` = địa chỉ Service `keycloak` trong cụm; gắn vào mọi pod ứng dụng ở đường dẫn đặt trong `WALLETPLATFORM_TENANTS_FILE` (0025 điểm 21). Hàm mẫu `slice.publicOrigin` là nơi duy nhất ghép scheme, tên máy và cổng; ConfigMap `tenants` và biến của `wallet-web` dùng nó.
- Produces: tên Service trong cụm: `wallet-ledger`, `api-gateway`, `notification`, `wallet-web`, và các tên mà ứng dụng gọi và Task 23b phải tạo: `postgresql`, `kafka`, `keycloak`, `mongodb`, `schema-registry`, `alloy`.
- Produces: route của lớp biên, mỗi tenant một tên máy:

  | Đường dẫn | Tới |
  | --- | --- |
  | `/v1` | `api-gateway` |
  | `/internal/diagnostics/host` | `api-gateway` (trả 404 khi điểm cuối chẩn đoán tắt) |
  | `/realms/<id>` của chính tenant đó, và tài nguyên của theme | `keycloak` |
  | còn lại | `wallet-web` |

  Không có route nào tới Keycloak cho `/admin` hay `/realms/master`; hai đường dẫn đó rơi vào `wallet-web` và nhận 404 của nó. Route `/realms/<id>` cũng mở `/realms/<id>/account`: Task 5a đã tắt trang tài khoản trong file realm, và task này giữ một kiểm tra rằng đường dẫn đó không trả trang nào thiếu dòng môi trường thử nghiệm. Quy tắc: mọi trang của Keycloak mà lớp biên đưa ra công khai và có nội dung nhìn thấy được phải có dòng môi trường thử nghiệm; chỉ ba file chỉ chứa script dưới `/realms/<id>/protocol/openid-connect/` được miễn: `login-status-iframe.html`, `3p-cookies/step1.html`, `3p-cookies/step2.html`; và trừ phần còn lại của `client_data` trên `/login-actions/` đã được chấp nhận ngày 2026-12-26.

  Trang form_post của Keycloak không có dòng thông báo (bản ghi đơn vị 05a, mục "Quyết định về dòng môi trường thử nghiệm"). Theo quyết định của chủ dự án ngày 2026-12-26 (phương án B), trước khi có bất kỳ route nào tới `/realms/<id>`, lớp biên phải:

  - áp quy tắc chỉ `GET` và ba phép từ chối dưới đây cho mọi địa chỉ mà Keycloak phục vụ điểm xin đăng nhập, không phải cho một cách viết. Tối thiểu là `/realms/<id>/protocol/openid-connect/auth` và `/realms/<id>/protocol/openid-connect/auth/` (có dấu `/` ở cuối); Task 5a thử hơn 50 cách viết và chỉ hai cách này tới được điểm đó;
  - mặc định chặn: địa chỉ dưới `/realms/<id>/protocol/openid-connect/` mà lớp biên không mở đích danh thì không được chuyển tới Keycloak, kể cả qua route chung `/realms/<id>`. Task này lập danh sách địa chỉ cần mở;
  - chỉ mở `GET` tới điểm xin đăng nhập. HTTPRoute chuẩn khớp đường dẫn, header, tham số trên địa chỉ và phương thức, không khớp thân biểu mẫu, nên `POST` tới đó không có route;
  - từ chối `GET` tới đó khi có tham số `response_mode`, `request` hoặc `request_uri`, với bất kỳ giá trị nào. Với `GET`, cả ba chỉ nằm được trong phần truy vấn của địa chỉ (sau dấu `?`), ở bất kỳ vị trí nào; tên tham số viết dạng `%xx` và tham số lặp lại cũng phải bị từ chối.

  `client_data` trên `/login-actions/` không bị chặn, theo cùng quyết định đó. Dừng và báo, không mở route, khi lớp biên không diễn đạt được một trong các điều: chỉ `GET`, mặc định chặn, hoặc một trong ba phép từ chối, ở mọi cách viết nêu trên. Rủi ro đã biết, theo [`httproute_types.go`](https://github.com/kubernetes-sigs/gateway-api/blob/main/apis/v1/httproute_types.go) (đọc ngày 2026-12-26): khớp tham số với giá trị bất kỳ cần kiểu `RegularExpression`, là "Implementation-specific"; hành vi với tham số lặp lại "purposely left undefined"; phần về khớp tham số không nói tên tham số viết dạng `%xx` có được giải mã trước khi khớp không. Task này phải tra và thử trên bản cài Gateway đang dùng.
- Produces: bí mật không nằm trong file values được commit; pod đọc từ Secret `global.secretName` với đúng các tên biến của mục "Bí mật"; `scripts/lib/secrets.sh` tạo Secret đó (Task 24).

- [ ] **Step 1: Tra Helm và công cụ kiểm manifest, thêm vào `mise.toml`**

Tra `helm lint`, `helm template`, test của chart, chart gom có chart con trong cùng repo, và một công cụ kiểm manifest theo lược đồ của K8s, kể cả lược đồ của CRD Gateway API. Tra đặc tả `Gateway`, `HTTPRoute`: khớp đường dẫn theo tiền tố và theo đúng giá trị, thứ tự ưu tiên khi nhiều luật cùng khớp, listener HTTPS trỏ tới một Secret; và đường dẫn tài nguyên theme mà trang đăng nhập của Keycloak tải (để route cho nó mà không mở `/admin`). Ghi nguồn.

Tra tài liệu Trivy: nó quét chart Helm thế nào, làm gì khi chart không dựng được vì thiếu một giá trị bắt buộc (báo lỗi, hay lặng lẽ bỏ qua chart), và các cờ truyền giá trị, file values và file cho chart. Thử đúng trường hợp đó với một chart thử và dán kết quả. Lặng lẽ bỏ qua: bước quét phải tự hỏng khi `helm template` của cùng chart với cùng giá trị hỏng.

Tra thêm trong tài liệu Helm: cách đưa file nằm ngoài thư mục chart vào cụm. Trang "Accessing Files Inside Templates" (đọc 2026-12-12) ghi "The `.Files` object only exposes files packaged with the chart" và "Charts must be smaller than 1M because of the storage limitations of Kubernetes objects"; trang `helm upgrade` ghi "You can use '--set-file' to set individual values from a file". Mặc định theo tài liệu: lệnh cài truyền `sample-data.yaml` bằng `--set-file global.sampleData.file=deploy/tenants/sample-data.yaml`, chart dựng ConfigMap từ giá trị đó; Task 23b làm tương tự với file realm và script. Không cách nào tránh được việc chép file vào chart: dừng và báo.

- [ ] **Step 2: Viết kiểm tra (hỏng trước), thêm vào `check.sh`**

- `helm lint` mọi chart; `helm template` với `values-local.yaml` rồi kiểm lược đồ: không lỗi.
- `deploy/helm/check-rendered.sh` kiểm đầu ra đã dựng: mọi Deployment và StatefulSet có kiểm sẵn sàng và kiểm sống, có yêu cầu và giới hạn tài nguyên, chạy không phải root; bốn ứng dụng dùng đúng đường dẫn ở dòng "Điểm kiểm khoẻ"; không manifest nào chứa giá trị bí mật dạng chữ, và mọi tên khoá đọc từ Secret có trong danh sách của `scripts/lib/secrets.sh`; mọi tên máy đều suy ra từ `global.domain`; không `HTTPRoute` nào tới Keycloak có đường dẫn ngoài `/realms/<id>` của một tenant trong values và đường dẫn tài nguyên theme đã tra.
- `helm-tenants.test.ts`, `renderedTenantsFileMatchesSchema`: dựng chart với `values-local.yaml`, lấy file tenant từ ConfigMap, kiểm theo `tenants.schema.json`.
- `helm-tenants.test.ts`, `issuerOmitsOnlyTheDefaultPort`: `issuer` của `alpha` là `http://alpha.localhost:8080/realms/alpha` khi `publicScheme=http`, `publicPort=8080`; không có phần cổng khi `http` với `80`, `https` với `443`, và khi `publicPort` rỗng; gốc công khai trong biến của `wallet-web` khớp với gốc của `issuer`.
- `helm-tenants.test.ts`, `observabilityModeSetsOtlpOfApplications`: với `in-cluster`, `external` và `off`, cấu hình OTLP của cả bốn ứng dụng đúng như Interfaces.
- `helm-routes.test.ts`, `routesFollowTheTable`: với hai tenant, các route đã dựng đúng như bảng ở Interfaces.
- `helm-routes.test.ts`, `authorizationEndpointIsRoutedForPlainGetOnly`: không route nào đưa `POST` tới `/realms/<id>/protocol/openid-connect/auth` hay `/realms/<id>/protocol/openid-connect/auth/`; luật từ chối `response_mode`, `request`, `request_uri` có mặt cho cả hai cách viết ở mỗi tenant; địa chỉ khác dưới `/realms/<id>/protocol/openid-connect/` chỉ tới Keycloak khi được mở đích danh. Test này chỉ đọc manifest đã dựng; Keycloak trả gì là việc của kiểm tra khói ở Task 24.
- `helm-tenants.test.ts`, `noLocalhostWhenDomainChanges`: dựng với `global.domain` đổi thành một giá trị khác: không còn chuỗi `localhost` nào trong đầu ra (kiểm việc không viết cứng tên miền).

- [ ] **Step 3: Viết chart**

Chứng minh `check-rendered.sh` bắt được: một bản sao thử thêm route `/admin` tới Keycloak làm script thoát 1 và nêu route đó; một bản sao thử bỏ kiểm sẵn sàng của một Deployment làm script thoát 1 và nêu Deployment đó.

Bước "images: trivy config scan" quét `deploy/helm/slice` với `values-local.yaml`. Chứng minh: đặt `privileged: true` cho một container của chart `wallet-ledger` trên bản làm việc, chạy lệnh quét của bước đó. Expected: thoát khác 0 và nêu template đó; hoàn nguyên.

- [ ] **Step 4: Kiểm, tài liệu, commit**

Run: `bash scripts/check.sh`
Expected: thoát 0, có bước "helm: lint and rendered manifests".

```bash
git commit -m "build: add helm charts and edge routes for the applications"
```

### Task 23b: Helm chart của phụ thuộc, registry và bộ quan sát

**Files:**

- Create: `deploy/helm/dependencies/` (PostgreSQL, Kafka, Keycloak, MongoDB, schema registry; và Job `register-contracts`), `deploy/helm/observability/` (Alloy, Tempo, Loki, Prometheus, Grafana), `scripts/lib/helm-inputs.sh`, `deploy/test/helm-dependencies.test.ts`, `docs/architecture/09-decisions/00NN-stateful-dependencies-on-kubernetes.md`, `changes/stage-1/units/23b-dependency-charts.md`
- Modify: `deploy/helm/slice/` (`Chart.yaml`, `values.yaml`, `values-local.yaml`), `deploy/helm/check-rendered.sh`, `scripts/check.sh` (`helm lint`, `helm template` và Trivy nhận giá trị từ `helm-inputs.sh`), `docs/how-to/run-checks.md`

**Interfaces:**

- Consumes: chart `slice`, `check-rendered.sh`, `global.observability.*` và tên các Service của Task 23a; image bên thứ ba trong `deploy/versions.env`; script khởi tạo `deploy/postgres/init/`, `deploy/mongodb/init/`; `deploy/kafka/create-topics.sh` (Task 10); `contracts/registry/register-schemas.sh` (Task 11); file realm và theme (Task 5a); cấu hình của `deploy/observability/` (Task 20, 21); mục "Bí mật".
- Keycloak trong cụm tắt đúng những tính năng ở `KC_FEATURES_DISABLED` của `deploy/compose/infra.yaml` (Task 5a); `helm-dependencies.test.ts` so hai nơi.
- Produces: `helm upgrade --install slice deploy/helm/slice -f <values>` dựng toàn bộ lát trên một cụm. Giá trị thêm: `global.thirdPartyImages.<tên>` với `<tên>` là tên biến của `deploy/versions.env` (`POSTGRES_IMAGE`, `KAFKA_IMAGE`, `KEYCLOAK_IMAGE`, `MONGO_IMAGE`, `SCHEMA_REGISTRY_IMAGE`, `ALLOY_IMAGE`, `TEMPO_IMAGE`, `LOKI_IMAGE`, `PROMETHEUS_IMAGE`, `GRAFANA_IMAGE`); không file nào trong `deploy/helm/` ghi tên hay nhãn image của bên thứ ba.
- Produces: `scripts/lib/helm-inputs.sh`, hàm `helm_input_args` in các tham số `--set` và `--set-file` đưa vào chart mọi image từ `deploy/versions.env` và mọi file nằm ngoài chart (dữ liệu mẫu, file realm của các tenant nạp sẵn, theme, script khởi tạo, `create-topics.sh`, `register-schemas.sh` cùng lược đồ, cấu hình quan sát). Test của task này và lệnh `deploy` của Task 24, 28 dùng cùng hàm đó. Cùng file có `trivy_helm_args`, in đúng các giá trị ấy dưới dạng cờ của Trivy (Task 23a Step 1 tra).
- Produces: Job `register-contracts` tạo topic bằng `create-topics.sh` rồi đăng ký lược đồ bằng `register-schemas.sh`, là đúng hai script của lát Compose; chạy lại ở mỗi lần cài, không đổi gì khi đã có, và thử lại cho tới khi Kafka và registry sẵn sàng, trong một giới hạn thời gian.
- Produces: chart `observability` chạy mỗi công cụ ở chế độ một tiến trình, với cùng cấu hình và bảng của lát Compose; bật theo dòng "Bộ quan sát trong cụm". Không route công khai nào tới năm công cụ này.

- [ ] **Step 1: Chọn cách chạy PostgreSQL, Kafka, Keycloak, MongoDB, registry và bộ quan sát trong cụm bằng trang quyết định**

Phương án phải xét: chart do chính dự án đó phát hành, operator, và chart tự viết tối thiểu dùng image chính thức. Tra trang chính thức của từng dự án về cách cài trên K8s, điều kiện giấy phép và phí của nguồn chart, và chế độ một tiến trình của Tempo và Loki. Yếu tố: bộ nhớ trong lát 8 GB, một bản sao là đủ ở chặng 1, cùng image với lát Compose, dùng lại được script khởi tạo và cấu hình của lát Compose, không phụ thuộc kho chart có thể đổi điều khoản. Ghi nguồn.

- [ ] **Step 2: Tra cách đưa thư mục file vào cụm**

Theme và cấu hình quan sát là thư mục nhiều file: tra xem truyền từng file bằng `--set-file` hay một cách khác mà tài liệu Helm hoặc Keycloak nêu, rồi chọn và ghi lý do. Kiểm kích thước của bản phát hành theo giới hạn 1 MB mà tài liệu Helm nêu. Không cách nào tránh được việc chép file vào chart: dừng và báo.

- [ ] **Step 3: Viết kiểm tra (hỏng trước)**

`helm-dependencies.test.ts`, dựng chart với `values-local.yaml` và `helm_input_args`:

- `everyServiceNameUsedByTheApplicationsExists`: mỗi tên Service mà Task 23a liệt kê có một Service được dựng.
- `everyThirdPartyImageComesFromVersionsFile`: mọi image không phải của `wallet-platform/` bằng đúng một giá trị trong `deploy/versions.env`; thiếu `global.thirdPartyImages.SCHEMA_REGISTRY_IMAGE` thì `helm template` hỏng với thông báo nêu khoá.
- `registerContractsJobUsesTheComposeScripts`: nội dung hai script trong Job bằng từng byte với file trong repo.
- `databaseRolesComeFromTheSharedInitScripts`: script khởi tạo trong ConfigMap bằng từng byte với file trong `deploy/postgres/init/` và `deploy/mongodb/init/`.
- `observabilityFollowsMode`: `in-cluster` dựng đủ năm công cụ, mỗi công cụ một bản sao; `external` và `off` không dựng công cụ nào (phần cấu hình của ứng dụng đã có test ở Task 23a).

`check-rendered.sh` thêm: không file nào trong `deploy/helm/` chứa phần tên image của một biến `*_IMAGE` trong `deploy/versions.env` kèm nhãn (tìm chuỗi theo danh sách đó); mọi kiểm của Task 23a áp cho cả các chart mới. Thành phần bên thứ ba không chạy được bằng người dùng không phải root thì dừng và báo.

- [ ] **Step 4: Viết chart**

Chứng minh kiểm tra bắt được: ghi thẳng một image có nhãn vào một template thử: `check-rendered.sh` thoát 1 và nêu file; hoàn nguyên. Đặt `privileged: true` cho một container của chart `dependencies`, chạy lệnh quét của bước "images: trivy config scan". Expected: thoát khác 0 và nêu template đó, tức chart có giá trị bắt buộc vẫn được quét; hoàn nguyên.

- [ ] **Step 5: Kiểm, tài liệu, commit**

Run: `bash scripts/check.sh`
Expected: thoát 0. Cài thật lên cụm là việc của Task 24.

```bash
git commit -m "build: add helm charts for dependencies, schema registration and observability"
```

### Task 24: Lát chạy trên K8s trên máy, sau lớp biên Gateway API

**Topics:** `platform/kubernetes`

**Files:**

- Create: `deploy/k3d/cluster.yaml`, `scripts/cluster.sh`, `scripts/smoke.sh`, `scripts/lib/deploy-slice.sh`, `scripts/lib/port-forward.sh`, `deploy/helm/slice/values-edge-check.yaml` (thêm tenant `beta` vào `global.tenants[]` và bật điểm cuối chẩn đoán, chỉ dùng cho kiểm lớp biên), `apps/e2e/fixtures/environment-k8s.ts`, `apps/e2e/control/environment-k8s.spec.ts`, `deploy/test/slice-prune.test.ts`, `docs/how-to/run-on-local-kubernetes.md`, `changes/stage-1/units/24-local-kubernetes.md`
- Modify: `mise.toml` và `mise.lock` (k3d, kubectl), `deploy/versions.env` (`K3S_VERSION`, một nơi cho cả máy và EC2), `deploy/helm/slice/values-local.yaml` (cổng k3d mở ra máy, chế độ quan sát đã chọn ở Step 4), `scripts/lib/secrets.sh` (hàm `apply_cluster_secret`), `scripts/slice.sh` (thêm `up --obs-only`, `disk-usage` và `prune`), `scripts/seed-identity.sh` (đích `k3d`), `apps/e2e/fixtures/environment.ts` (chọn bản cài `k8s`), `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: chart `slice`, `gateway.yaml`, `httproutes.yaml` của Task 23a; chart phụ thuộc, chart quan sát và `helm_input_args` của Task 23b; image của Task 22; các kịch bản E2E và `EnvironmentControl` của Task 19, 20, 21; `seed-identity.sh` của Task 5b; điểm cuối chẩn đoán của Task 12.
- Ràng buộc từ Task 5b: không thêm đích `k3d` vào `seed-identity.sh` khi địa chỉ quay lại sau đăng nhập của `wallet-web` còn dấu `*`. Kiểm `redirectUris` trong script trước khi viết đích; Task 16a chưa thu hẹp nó thì dừng và báo.
- Ràng buộc từ Task 5b: tới một tài nguyên người dùng của Keycloak Admin API chỉ bằng `adminPath` (`deploy/test/admin-api.ts`) trong TypeScript và `realm_url` (`scripts/seed-identity.sh`) trong shell, không viết liền đường dẫn: `scripts/check-public-safety.sh` bắt đường dẫn viết liền, và trang 0026 không có danh sách cho qua.
- Produces: `bash scripts/cluster.sh create|deploy|smoke|e2e [<target>]|status|delete`. `create` tạo cụm k3d với image k3s đúng phiên bản `K3S_VERSION`, bật Gateway API của Traefik; `deploy [-f <values thêm>]` đưa image vào cụm, ghi `deploy/.secrets/k3d-values.yaml` rồi gọi `deploy_slice` với `values-local.yaml`, values thêm, và file vừa ghi; `smoke` gọi `scripts/smoke.sh`; `e2e` mở port-forward tới Tempo, Loki, Prometheus, Grafana (khi chúng ở trong cụm), đặt các biến `E2E_*` của cụm (`E2E_ENVIRONMENT=k8s`, `E2E_CREDENTIALS_FILE=deploy/.secrets/k3d.env`, `E2E_BASE_HOST`, `E2E_PORT`, `E2E_GATEWAY_URL` lấy từ `values-local.yaml`), chạy target Nx `<target>` của project `e2e` (mặc định `e2e`; giá trị khác là `e2e-control`), rồi đóng port-forward.
- Produces: `scripts/lib/deploy-slice.sh`, hàm `deploy_slice <file bí mật> <đích của seed-identity> <file values>...`, dùng chung với Task 28: gọi `ensure_secrets` cho file bí mật, tạo Secret `slice-secrets` bằng `apply_cluster_secret`, cài chart `slice` vào namespace `wallet-platform` (tạo nó khi chưa có) với `helm_input_args` và các file values theo thứ tự đã cho, chờ mọi pod sẵn sàng có giới hạn thời gian, rồi chạy `seed-identity.sh <đích>`.
- Produces: `scripts/smoke.sh` theo dòng "Kiểm tra khói" của bảng "Hợp đồng dùng chung" (0021 mục Confirmation: kiểm tra khói qua ở cả hai cụm). Các kiểm tra:
  - `Gateway` và mọi `HTTPRoute` có điều kiện `Accepted` và `Programmed` hoặc `ResolvedRefs` là `True`;
  - `GET /v1/wallets/me` không có token trả 401 `UNAUTHENTICATED`;
  - `GET /admin/` và `GET /realms/master/` qua tên máy của tenant kết thúc ở 404 (theo chuyển hướng nếu có) và thân không phải trang của Keycloak;
  - trang đăng nhập của realm `alpha` có dòng môi trường thử nghiệm và không có liên kết đăng ký; `GET` tới đường dẫn đăng ký của realm (đã tra ở Task 5a) không trả trang đăng ký;
  - `GET /realms/alpha/account` không trả trang nào thiếu dòng môi trường thử nghiệm (Task 5a đã tắt trang tài khoản trong file realm). Quy tắc: mọi trang của Keycloak mà lớp biên đưa ra công khai và có nội dung nhìn thấy được phải có dòng môi trường thử nghiệm; chỉ ba file chỉ chứa script dưới `/realms/<id>/protocol/openid-connect/` được miễn: `login-status-iframe.html`, `3p-cookies/step1.html`, `3p-cookies/step2.html`; và trừ phần còn lại của `client_data` trên `/login-actions/` đã được chấp nhận ngày 2026-12-26;
  - trang form_post không mở được qua lớp biên. Gửi tới địa chỉ xin đăng nhập của `alpha`, với client `wallet-web` và địa chỉ quay lại thật của nó, từng dạng bị từ chối: `response_mode=form_post` (và `form_post.jwt`); `request` là một JWT không ký mang `response_mode=form_post`; `request_uri`. Mỗi dạng gửi bằng `GET`, và `response_mode` gửi thêm bằng `POST`, tới cả `/auth` và `/auth/`. Gửi thêm, ở cả hai địa chỉ: tên tham số viết dạng `%xx` (`response%5Fmode=form_post`, `%72equest=...`) và tham số lặp lại (`response_mode=form_post&response_mode=query`). Gửi thêm `response_mode=form_post` tới `//auth`, `/%61uth` và `/x/../auth`, giữ nguyên cách viết: Keycloak tự từ chối chúng, nhưng lớp biên có thể chuẩn hoá đường dẫn trước khi chuyển đi. Không phản hồi nào là trang có tiêu đề "OIDC Form_Post Response". Đối chứng: cùng yêu cầu `GET` không có ba tham số đó ra trang đăng nhập. Dùng `wallet-web` vì `security-admin-console` đã tắt: kiểm bằng client đó luôn đạt mà không chứng minh gì. Script không kiểm `client_data`, chỉ có một comment nêu phần còn lại đã được chấp nhận ngày 2026-12-26;
  - `POST /realms/alpha/protocol/openid-connect/ext/par/request` trả 404;
  - `issuer` trong cấu hình OIDC của realm `alpha`, đọc qua lớp biên, bằng đúng `issuer` của `alpha` trong ConfigMap `tenants`;
  - Job `register-contracts` đã hoàn thành;
  - `SMOKE_EDGE_CHECK=on`: `GET /internal/diagnostics/host` với tên máy của `alpha` và của `beta` trả đúng tên máy đã gửi; `off`: trả 404.
- `seed-identity.sh k3d` (đích viết ở task này, theo dòng "Đầu vào của `seed-identity.sh`") gọi Admin API của Keycloak qua một port-forward tới Service của Keycloak trong cụm, không qua lớp biên, vì lớp biên chặn `/admin` (Step 1 tra); biến `K3S_VERSION` trong `deploy/versions.env` là giá trị Task 27b dùng cho `INSTALL_K3S_VERSION`.
- Produces: `bash scripts/slice.sh up --obs-only` bật riêng bộ quan sát của lát Compose, cho chế độ `external`.
- Produces: `bash scripts/slice.sh disk-usage` in tổng dung lượng image, volume và bộ đệm dựng của dự án (chỉ tính thứ của dự án: tên bắt đầu bằng `wallet-platform` và image trong `deploy/versions.env`; lệnh đo do Step 1 tra chọn), và kết quả so chỗ trống của ổ chứa dữ liệu Docker với ngưỡng của thiết kế mục 3 (đạt hay dưới ngưỡng, không in con số chỗ trống, để đầu ra dán được vào bản ghi theo mục "Số đo của máy" của Global Constraints); `bash scripts/slice.sh prune --dry-run` in những gì sẽ bị dọn (image của dự án không còn được dùng, image bên thứ ba không còn trong `deploy/versions.env`, volume của lát đã tắt) mà không xoá; `prune` không có `--dry-run` chỉ chủ dự án chạy (CLAUDE.md: agent không dọn dữ liệu Docker).
- Produces: `EnvironmentControl` bản `k8s`, chọn bằng `E2E_ENVIRONMENT=k8s`, dừng và bật thành phần bằng cách đổi số bản sao của Deployment hoặc StatefulSet. Test tự kiểm của nó, `k8sControlStopsAndStartsNotification` trong `apps/e2e/control/environment-k8s.spec.ts`: sau `stop('notification')` không còn pod nào của `notification`; sau `start`, pod sẵn sàng. Test này thuộc target `e2e-control`, không thuộc target `e2e`.

- [ ] **Step 1: Tra tài liệu**

Tra tài liệu k3d (file cấu hình cụm, mở cổng ra máy, nạp image vào cụm), tài liệu k3s về Traefik có sẵn và `HelmChartConfig`, tài liệu Traefik về bật nhà cung cấp Gateway API, và đặc tả `Gateway`, `HTTPRoute`. 0022 ghi một điểm chưa khớp phiên bản giữa Traefik trong k3s và báo cáo conformance; kiểm ở Step 5. Tra tài liệu Docker về cách đo dung lượng image, volume và bộ đệm dựng chỉ của dự án (lệnh nào cho số theo từng đối tượng và lọc được theo tên; tài liệu quyết định lệnh, kế hoạch không chọn trước), và các lệnh dọn có chế độ chạy thử; lệnh nào không có chế độ chạy thử thì `prune --dry-run` tự liệt kê bằng lệnh đọc. Tra cách `kubectl port-forward` mở một cổng trên máy tới Service của Keycloak trong cụm, để `seed-identity.sh k3d` gọi Admin API mà không cần route công khai; mặc định là port-forward, không bao giờ là một route qua lớp biên. Ghi nguồn.

- [ ] **Step 2: Đo ổ đĩa và bộ nhớ trước**

Lát Compose phải tắt trước khi tạo cụm. Ghi kết quả so với ngưỡng ổ đĩa (mục "Số đo của máy" của Global Constraints).

- [ ] **Step 3: Tạo cụm và triển khai**

Run: `bash scripts/cluster.sh create && bash scripts/cluster.sh deploy && bash scripts/cluster.sh status`
Expected: mọi pod sẵn sàng, gồm bộ quan sát (`global.observability.mode=in-cluster`). `kubectl version` in phiên bản server bằng `K3S_VERSION`. `seed-identity.sh k3d` chạy lần hai không báo lỗi và không đổi gì.

- [ ] **Step 4: Đo bộ nhớ, chọn nơi chạy bộ quan sát (0021 mục Confirmation)**

Ghi mức dùng bộ nhớ của các container nút k3d khi lát và bộ quan sát đang chạy, và `kubectl top pod` của Traefik (mục "Số đo của máy" của Global Constraints). Khoảng 8 GB trở xuống: giữ `in-cluster`. Vượt: đặt `external`, chạy bộ quan sát bằng Compose ngoài cụm (`slice.sh up --obs-only`) như thiết kế mục 3 cho phép, đo lại. Ghi chế độ đã dùng, số đo trước và sau; `values-local.yaml` mang chế độ đó.

- [ ] **Step 5: Kiểm khói và kiểm lớp biên (0021, 0022 mục Confirmation; Proof IT-10)**

Run: `bash scripts/cluster.sh smoke`. Expected: thoát 0, điểm cuối chẩn đoán trả 404. Run: `bash scripts/cluster.sh deploy -f deploy/helm/slice/values-edge-check.yaml`, rồi `SMOKE_EDGE_CHECK=on bash scripts/cluster.sh smoke`. Expected: thoát 0. Kiểm thêm bằng tay:

- `kubectl get gatewayclass`: lớp của Traefik ở trạng thái được chấp nhận.
- Gửi `X-Forwarded-Host` của `beta` kèm tên máy của `alpha`: câu trả lời có `host` của `alpha` (Review Focus 4, ở mức hệ thống).

Dán lệnh và kết quả vào bản ghi dưới tiêu đề `### Proof IT-10`, kèm dòng `Kết quả: đạt`. Rồi chạy lại `bash scripts/cluster.sh deploy` không có values thêm và `bash scripts/cluster.sh smoke`. Expected: thoát 0. Một kiểm tra không đạt: dừng, ghi kết quả, báo; không tự đổi bản cài Gateway API.

- [ ] **Step 6: Chạy E2E trên cụm**

Run: `bash scripts/cluster.sh e2e e2e-control`. Expected: `k8sControlStopsAndStartsNotification` đạt.

Run: `E2E_OBSERVABILITY=on bash scripts/cluster.sh e2e`
Expected: target `e2e`, tức trọn bộ kịch bản của Task 16b, 19, 20 và 21, đạt, không cái nào bị bỏ qua, dù bộ quan sát ở trong cụm hay chạy bằng Compose; các kiểm tra bền vững dừng và bật pod qua `EnvironmentControl` bản `k8s`.

- [ ] **Step 7: Đo ổ đĩa sau khi có đủ image của chặng 1 (thiết kế mục 3)**

Lúc này mọi image của chặng 1 đã được kéo hoặc dựng. Test `pruneDryRunDeletesNothing` trong `deploy/test/slice-prune.test.ts`: đếm image và volume của dự án (chỉ đối tượng có tên bắt đầu bằng `wallet-platform`, để test khác chạy song song tạo hay xoá container thử không đổi kết quả), chạy `slice.sh prune --dry-run`, đếm lại: hai số bằng nhau, và đầu ra liệt kê image thử `wallet-platform/prune-probe` mà test tạo trước đó; test xoá đúng image thử đó khi xong. Run: `bash scripts/slice.sh disk-usage`. Expected: in tổng dung lượng của dự án và kết quả so với ngưỡng. Ghi tổng dung lượng của dự án vào bản ghi và vào `docs/how-to/run-the-slice.md` (con số của dự án, không phải dung lượng ổ của máy), cùng lệnh dọn định kỳ `bash scripts/slice.sh prune --dry-run` rồi `prune` do chủ dự án chạy.

- [ ] **Step 8: Xoá cụm, tài liệu, commit**

Run: `bash scripts/cluster.sh delete`
Expected: không còn container hay volume của cụm. Ghi ngày của lần chạy đạt gần nhất vào đầu `docs/how-to/run-on-local-kubernetes.md` (thiết kế mục 7.1), theo dạng "Lần chạy đạt gần nhất: YYYY-MM-DD, commit `<mã>`".

```bash
git commit -m "feat: run the slice on local kubernetes behind gateway api"
```

### Task 25: CI cho chặng 1

**Files:**

- Create: `docs/architecture/09-decisions/00NN-ci-image-registry.md`, `changes/stage-1/units/25-ci.md`
- Modify: `.github/workflows/ci.yml`, `scripts/check.sh`, `docs/how-to/run-checks.md`, `CLAUDE.md`

**Interfaces:**

- Consumes: `images.sh` và bước "images: trivy config scan" của Task 22; bộ E2E và nhãn `@observability` của Task 16b, 19, 20, 21; bước kiểm hợp đồng của Task 3 và 15.
- Produces: trong `ci.yml`, các job:
  - `static-checks`: chạy `bash scripts/check.sh` với phần bị ảnh hưởng (gồm test tích hợp với container, `buf breaking`, contract test, Trivy quét cấu hình); đây là nội dung của job `check` trước task này;
  - `images`: dựng và quét bằng Trivy: trên pull request chỉ các image bị ảnh hưởng; trên `main` cả bốn image, ở mọi commit, rồi lưu bốn image đã quét làm tệp đính kèm (artifact) của lần chạy;
  - `e2e`: kịch bản E2E trên lát Compose;
  - `check`: job cuối, `needs` ba job trên, chạy cả khi chúng hỏng (`if: always()`), và hỏng khi một job có kết quả khác `success`. Tên kiểm tra bắt buộc giữ là `check`, nên E2E và quét image chặn được merge mà không phải đổi bảo vệ nhánh;
  - `gitleaks`: không đổi;
  - `publish-images`: chỉ trên `main`, sau `check`, đẩy image lên registry của GitHub (`ghcr.io/<chủ repo>/wallet-platform/<thành phần>`) theo 0025 điểm 18. Mỗi commit của `main` có đủ bốn image mang nhãn là mã commit đó, kể cả khi commit không đổi thành phần nào; job này không dựng lại: nó nạp bốn image từ tệp đính kèm của job `images` trong cùng lần chạy rồi đẩy chúng, nên image được đẩy đúng là image đã qua quét. CI không có quyền nào trên AWS. Task 28 chép image từ đây sang ECR trong buổi dựng.
- Job `images` hay `e2e` không có việc phải làm (ví dụ pull request chỉ sửa tài liệu) thì vẫn chạy, in lý do và kết thúc `success`; không dùng điều kiện làm job bị bỏ qua, vì `check` coi `skipped` là hỏng.
- `publish-images` không đẩy image có jar chứa `kafka-protobuf-provider` mà thiếu thông báo của Confluent Community License (0020, mục "Giấy phép của serializer Java"; kiểm tra của Task 22).

- [ ] **Step 1: Ghi cách đẩy image bằng trang quyết định**

0025 điểm 18 đã chọn registry của GitHub cho chặng 1; trang quyết định `00NN-ci-image-registry.md` ghi lựa chọn đó, phương án bị loại (CI đẩy thẳng lên ECR qua OIDC) và lý do (ECR chỉ nhận image trong buổi dựng, sau hàng rào của Task 26). Tra và ghi nguồn: quyền tối thiểu của `GITHUB_TOKEN` để đẩy lên registry của GitHub; image của repo công khai có công khai mặc định không, và có cần đặt gì để máy EC2 hay máy của agent kéo được; pull request từ fork có đẩy được không; giới hạn dung lượng và thời gian giữ của tệp đính kèm giữa hai job (đặt thời gian giữ ngắn nhất cho phép). Image không kéo được mà không có khoá: dừng và báo, vì Task 28 cần kéo.

- [ ] **Step 2: Tra giới hạn của máy chạy CI và cách một job gom kết quả**

Tra tài liệu GitHub về bộ nhớ, ổ đĩa và Docker trên máy chạy `ubuntu-latest` cho repo công khai. Lát đầy đủ kèm bộ quan sát vừa thì job `e2e` chạy `up --all --obs` với `E2E_OBSERVABILITY=on`, không kịch bản nào bị bỏ qua. Không vừa thì chạy `up --all` với `E2E_OBSERVABILITY=off`: mọi kịch bản không mang nhãn đạt, và số kịch bản bị bỏ qua bằng đúng số kịch bản `@observability` của `trace.spec.ts` và `observability.spec.ts`, mỗi cái có lý do trong báo cáo; ghi rõ các test đó chỉ chạy trên máy (Task 21, 22, 24). Ghi chế độ đã chọn và số đo.

Tra và ghi nguồn: `needs`, `if: always()` và `needs.<job>.result`; GitHub coi một kiểm tra bắt buộc bị `skipped` là đạt hay không (lý do job `check` không bao giờ được để bị bỏ qua).

- [ ] **Step 3: Viết workflow**

Action của bên thứ ba ghi bằng mã commit đầy đủ kèm comment phiên bản. Job `e2e` tải log của lát và báo cáo Playwright lên làm tệp đính kèm khi hỏng. Job `publish-images` chỉ chạy trên `main` và là job duy nhất có quyền ghi package.

- [ ] **Step 4: Chứng minh từng cổng chặn được (Proof IT-21, Proof IT-26)**

Năm pull request thử, mỗi cái một lỗi cố ý. Expected cho từng cái: job ở cột giữa hỏng với thông báo chỉ ra nguyên nhân, `check` hỏng vì job đó, và GitHub báo pull request không merge được. Job `e2e` có thể hỏng theo ở các dòng làm hỏng ứng dụng; bản ghi nêu rõ.

| Lỗi cố ý | Job phải hỏng | Thông báo nêu |
| --- | --- | --- |
| một test tích hợp hỏng | `static-checks` | tên test |
| mapper bỏ không gán `recipient_subject` (như Task 15 Step 4) | `static-checks`, ở bước "contract: provider verifies the consumer pact" | `recipient_subject` |
| xoá trường `amount` khỏi `.proto` mà không thêm `reserved` (0020 mục Confirmation điểm 3) | `static-checks`, ở bước `buf breaking` | `amount` |
| một kịch bản E2E hỏng | `e2e` | tên kịch bản |
| một image có lỗ hổng | `images` | mã lỗ hổng và image |

Dán liên kết năm lần chạy vào bản ghi: lần của mapper dưới tiêu đề `### Proof IT-21`, cả năm dưới tiêu đề `### Proof IT-26`, mỗi tiêu đề kèm dòng `Kết quả: đạt`; đóng không merge. Kiểm thêm một pull request chỉ sửa tài liệu: `check` đạt.

- [ ] **Step 5: Đo thời gian và ghi**

Thời gian của `static-checks`, `images`, `e2e` và của cả `check` trên một pull request chỉ sửa tài liệu, một pull request sửa sổ cái, và một pull request sửa hợp đồng. Nếu `check` vượt 15 phút: ghi lại và đề xuất cách giảm (lưu đệm, tách job), không tắt bước nào.

- [ ] **Step 6: Tài liệu, kiểm, commit**

Sau khi merge, phiên điều phối kiểm lần chạy trên `main`: `publish-images` đạt, bốn image có nhãn là mã commit merge và kéo được mà không cần khoá; ghi kết quả vào bản ghi chặng. Chưa đạt thì sửa trước Task 28.

```bash
git commit -m "ci: test affected projects, scan images and run end-to-end checks"
```

---

## Tuần 5: AWS, tài liệu, đóng chặng, kế hoạch chặng 2

### Task 26: Hàng rào chi phí trên AWS

**Topics:** `aws-iac/terraform`, `aws-iac/aws-cost-management`, `aws-iac/aws-lambda`

**Files:**

- Create: `infra/aws/guardrails/` (`versions.tf`, `variables.tf`, `budget.tf`, `stop_function.tf`, `outputs.tf`, mã của hàm chặn trong `function/` là một project của workspace tên `budget-stop-function`, có target `lint`, `typecheck` nếu ngôn ngữ có, `test`, `build`), `infra/aws/README.md`, `docs/architecture/09-decisions/00NN-budget-stop-function.md`, `changes/stage-1/aws-sessions.md` (bảng các buổi dùng AWS: ngày, việc, thời lượng, chi phí ước tính, chi phí thật khi có), `changes/stage-1/units/26-aws-guardrails.md`
- Modify: `mise.toml` và `mise.lock` (Terraform theo 0023, AWS CLI, và công cụ của ngôn ngữ hàm chặn nếu cần), `pnpm-workspace.yaml` (thêm `infra/aws/guardrails/function`) nếu hàm viết bằng TypeScript hoặc `pom.xml` nếu viết bằng Java, `scripts/check.sh` (bước "aws: terraform fmt and validate"; bước "images: trivy config scan" quét thêm `infra/aws`; bước độ phủ sẵn có của ngôn ngữ đó phủ luôn hàm chặn), `.gitignore` (trạng thái và thư mục làm việc của Terraform), `docs/how-to/aws-session.md`, `docs/how-to/run-checks.md`

**Interfaces:**

- Consumes: tài khoản IAM quyền hẹp do chủ dự án tạo từ chính sách và ranh giới quyền của Task 18 (yêu cầu gửi khi Task 18 đã merge), và các giá trị của `deploy/.secrets/aws-owner.env` (dòng "Giá trị chủ dự án đưa cho AWS"). Chưa có tài khoản hay giá trị: làm tới hết Step 4 rồi dừng, báo; phiên điều phối làm theo mục "Khi đầu vào của chủ dự án tới muộn".
- Produces: ngân sách tháng 20 USD có cảnh báo ở 50% và 80%; ở 100% hàm chặn chạy, theo đường kích hoạt mà Step 1 tìm thấy trong tài liệu AWS; hàm chặn dừng và huỷ mọi tài nguyên mang nhãn của dự án mà buổi dựng tạo ra; nhãn chuẩn `project = wallet-platform` và `lifecycle = session` hoặc `permanent`. Vai trò của hàm có tên bắt đầu bằng `wallet-platform-` và mang ranh giới `wallet-platform-session-boundary`. Biến `alert_email`, `project_domain` nhận từ `TF_VAR_alert_email`, `TF_VAR_project_domain` của file đó. `changes/stage-1/aws-sessions.md` ghi mọi buổi dùng AWS từ buổi đầu ở Task 26 (thiết kế mục 7.2); Task 27a, 27b, 28 thêm dòng.
- Produces: trạng thái Terraform của `infra/aws/guardrails/` là một file cục bộ nằm ngoài repo, trong thư mục `WALLET_PLATFORM_TF_STATE_DIR`; nhờ vậy không tài nguyên AWS nào, kể cả nơi lưu trạng thái, có trước hàng rào chi phí. Task 27a tạo nơi lưu trạng thái trên AWS rồi chuyển trạng thái này sang đó.

- [ ] **Step 1: Tra tài liệu, chọn ngôn ngữ của hàm chặn**

Tra và ghi nguồn cho từng câu:

- AWS Budgets: cảnh báo, hành động, độ trễ của dữ liệu chi phí so với thời điểm tiêu. Độ trễ phải ghi rõ: hàm chặn ở 100% không thay cho việc huỷ sau mỗi buổi.
- Đường từ ngân sách vượt 100% tới Lambda: hành động của Budgets có gọi Lambda trực tiếp không, hay cần thông báo qua một dịch vụ trung gian (ứng viên: SNS) rồi Lambda đăng ký nhận. Terraform dựng đúng đường mà tài liệu nêu; tài liệu không nêu đường nào: dừng và báo.
- Quyền tối thiểu của hàm.
- Trạng thái Terraform cục bộ ở một đường dẫn nhận từ biến lúc `init`, và chạy `validate` trong CI không cần trạng thái hay tài khoản; provider AWS (0023 ghi phiên bản đã tra).
- Ngôn ngữ của hàm chặn: những runtime Lambda đang được hỗ trợ, và mỗi ứng viên cần thêm công cụ nào vào `mise.toml` để viết và test. Mặc định: ngôn ngữ cần ít công cụ mới nhất so với những gì repo đã có (Java, Node). Trang quyết định `00NN-budget-stop-function.md` ghi lựa chọn, các phương án và nguồn.

Tạo `changes/stage-1/aws-sessions.md` với tiêu đề cột và dòng của Task 26 (thời điểm bắt đầu ghi ở Step 5).

- [ ] **Step 2: Viết test của hàm chặn (hỏng trước), không cần AWS**

Với client AWS giả: `stopsAndTerminatesOnlyResourcesTaggedForThisProject`; `leavesPermanentResourcesAlone` (vùng Route 53, kho trạng thái, kho ECR mang `lifecycle = permanent`); `isIdempotentWhenNothingIsRunning`; `reportsWhatItDidInItsLog`; `aFailureOnOneResourceDoesNotStopTheRest`. Test chạy trong `check.sh` qua Nx như mọi project khác, và project có trong cổng độ phủ của Task 6b (Java) hoặc Task 13 (TypeScript): `bash scripts/check-nx-projects.sh` đếm thêm project này, và đầu ra của bước độ phủ có tên nó.

- [ ] **Step 3: Viết Terraform và hàm**

Không tên miền, mã tài khoản hay email nào trong file được commit.

- [ ] **Step 4: Kiểm tĩnh**

Run: `mise exec -- terraform -chdir=infra/aws/guardrails fmt -check && mise exec -- terraform -chdir=infra/aws/guardrails validate` (tra cú pháp cờ của phiên bản đang khoá trước khi chạy) và `mise exec -- trivy config infra/aws`.
Expected: không lỗi. Phát hiện của Trivy: sửa, hoặc ghi lý do bỏ qua từng mục.

- [ ] **Step 5: Áp lên AWS**

Đây là hành động đầu tiên trên AWS. Phiên điều phối báo chủ dự án trước khi bắt đầu; không chờ duyệt (0027). Chạy `plan`, dán bản tóm tắt đã che theo Global Constraints (mã tài khoản, ARN, tên miền của dự án, email, địa chỉ IP công khai, đường dẫn thư mục người dùng), phiên điều phối đối chiếu bản tóm tắt với Step 3 và trần 20 USD rồi mới cho `apply`. Expected: ngân sách và hai cảnh báo có trong tài khoản; file trạng thái nằm trong `WALLET_PLATFORM_TF_STATE_DIR`, không trong repo. Nếu đường cảnh báo đã chọn gửi email xác nhận đăng ký, phiên điều phối nhờ chủ dự án bấm xác nhận ngay lúc này. Việc đó không chặn các bước sau của Task 26 và Task 27a, nhưng lệnh đọc của AWS phải cho thấy đăng ký đã được xác nhận trước Task 27b Step 6 (máy đầu tiên). Sau bước này phiên điều phối báo chủ dự án thời gian và chi phí.

- [ ] **Step 6: Thử hàm chặn thật**

Tạo một tài nguyên thử rẻ nhất mang nhãn `lifecycle = session`, gọi hàm chặn bằng tay với một sự kiện mẫu có dạng mà đường kích hoạt của Step 1 gửi tới. Expected: tài nguyên thử bị huỷ; tài nguyên `permanent` còn nguyên. Ghi thời gian và chi phí ước tính của bước này vào bản ghi và thêm dòng vào `changes/stage-1/aws-sessions.md`.

- [ ] **Step 7: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add AWS budget alerts and a budget stop function"
```

### Task 27a: Hạ tầng thường trực trên AWS và kiểm tra tĩnh

**Topics:** `aws-iac/aws-route53`, `aws-iac/aws-ecr`

**Files:**

- Create: `infra/aws/permanent/` (`versions.tf`, `variables.tf`, `state.tf` nơi lưu trạng thái Terraform, `dns.tf` vùng Route 53, `ecr.tf` kho ECR cho bốn image với quy tắc vòng đời, `outputs.tf`, và Elastic IP nếu chủ dự án chọn giữ địa chỉ ở 0024), `infra/aws/check-plan.sh` (kiểm tĩnh trên đầu ra của `terraform plan`), `infra/aws/test-plans/` (đầu ra `plan` mẫu, đạt và vi phạm, không có giá trị thật), `changes/stage-1/units/27a-aws-permanent-infra.md`
- Modify: `infra/aws/guardrails/versions.tf` (nơi lưu trạng thái mới), `infra/aws/iam/` nếu Step 1 thấy thiếu quyền, `scripts/check.sh` (bước "aws: static plan rules", và thêm thư mục này vào bước "aws: terraform fmt and validate"), `docs/how-to/aws-session.md`, `docs/how-to/run-checks.md`, `changes/stage-1/aws-sessions.md`

**Interfaces:**

- Consumes: nhãn, hàm chặn và trạng thái cục bộ của Task 26; ranh giới quyền của Task 18; `deploy/.secrets/aws-owner.env`; cách giữ địa chỉ IPv4 của 0024.
- Produces: vùng Route 53 của `project_domain`; bốn kho ECR `wallet-platform/<thành phần>` với biến `ecr_keep_images` (số image giữ lại mỗi kho, mặc định 3); nơi lưu trạng thái Terraform có khoá, dùng cho `infra/aws/guardrails/`, `infra/aws/permanent/` và `infra/aws/session/`. Tên nơi lưu trạng thái truyền lúc `init` từ một file cấu hình trong `deploy/.secrets/`, không ghi vào file được commit. Mọi tài nguyên mang `project = wallet-platform` và `lifecycle = permanent`.
- Produces: `bash infra/aws/check-plan.sh <file plan dạng JSON>` với các luật của Step 2; Task 27b thêm luật cho hạ tầng của buổi dựng.

- [ ] **Step 1: Tra tài liệu, đối chiếu quyền**

Tra và ghi nguồn cho từng câu:

- Uỷ quyền tên miền con cho một vùng Route 53 bằng bản ghi NS.
- ECR: đẩy image, cú pháp quy tắc vòng đời giữ N image gần nhất.
- Nơi lưu trạng thái Terraform trên AWS và cách khoá trạng thái của phiên bản Terraform đang khoá; cách chuyển trạng thái cục bộ sang đó, và thứ tự khi chính nơi lưu nằm trong root `permanent`.
- Đầu ra `plan` ở dạng máy đọc được.
- Đối chiếu chính sách của Task 18 với mọi hành động mà Task 27a và 27b cần, gồm các lệnh đọc của `leftovers` (máy, ổ, snapshot do tài khoản sở hữu, địa chỉ IP công khai, giao diện mạng trong một vùng, không lọc theo nhãn) và xác minh DNS cho chứng chỉ. Thiếu thì cập nhật file chính sách (và danh sách ngoại lệ) của Task 18 và đưa việc cập nhật vào yêu cầu thứ hai gửi chủ dự án (Step 5); quyền thiếu chặn chính Step 5 thì gửi phần đó trước.

- [ ] **Step 2: Viết kiểm tra tĩnh (hỏng trước)**

`infra/aws/check-plan.sh` thoát 1 kèm tên tài nguyên vi phạm khi:

- một tài nguyên thiếu nhãn `project` hoặc `lifecycle`, hoặc tài nguyên của root `permanent` không mang `lifecycle = permanent`;
- kho ECR không có quy tắc vòng đời, hoặc quy tắc giữ nhiều hơn `ecr_keep_images` image;
- nơi lưu trạng thái mở công khai, không mã hoá hoặc không giữ phiên bản cũ;
- có tài nguyên thuộc loại thiết kế cấm (dịch vụ managed cho Kafka, PostgreSQL, Redis; cổng NAT);
- vai trò IAM không mang ranh giới `wallet-platform-session-boundary`.

Bước "aws: static plan rules" của `check.sh` chạy script trên `infra/aws/test-plans/`, không cần tài khoản: mỗi file mẫu vi phạm một luật phải làm script thoát 1 và nêu tài nguyên, file mẫu đạt phải thoát 0. Kiểm trên `plan` thật chạy trước mỗi lần `apply`.

- [ ] **Step 3: Viết Terraform**

Không tên miền, mã tài khoản hay tên nơi lưu trạng thái nào trong file được commit.

- [ ] **Step 4: Kiểm tĩnh**

Run: `bash scripts/check.sh`
Expected: thoát 0, gồm `fmt`, `validate`, `trivy config` và bước "aws: static plan rules".

- [ ] **Step 5: Áp hạ tầng thường trực, chuyển trạng thái, gửi yêu cầu thứ hai**

Áp `infra/aws/permanent/` một lần, theo cách của Task 26 Step 5 (`plan`, `check-plan.sh` trên plan đó, bản tóm tắt đã che, phiên điều phối đối chiếu rồi mới cho `apply`): `apply` lần đầu với trạng thái cục bộ trong `WALLET_PLATFORM_TF_STATE_DIR`, rồi chuyển trạng thái của `permanent` và của `guardrails` sang nơi lưu vừa tạo. Expected: `plan` của cả hai root sau khi chuyển không có thay đổi nào; bốn kho ECR và vùng Route 53 có trong tài khoản. Thêm dòng vào `changes/stage-1/aws-sessions.md`.

Sau đó phiên điều phối gửi chủ dự án yêu cầu thứ hai của chặng: đặt bản ghi NS của tên miền con theo giá trị của vùng Route 53 vừa tạo, và cập nhật chính sách IAM nếu Step 1 thấy thiếu quyền. Giá trị gửi ngoài repo. Task 27b bắt đầu mà không chờ bản ghi NS; phần chứng chỉ thật của nó và Task 28 thì cần.

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add permanent AWS infrastructure and static plan rules"
```

### Task 27b: Hạ tầng của một buổi dựng: mạng, máy k3s, TLS, lần chạy thật

**Topics:** `aws-iac/aws-vpc-security-group`, `aws-iac/aws-ec2-ebs-elastic-ip`, `aws-iac/aws-systems-manager`, `platform/linux-server`

**Files:**

- Create: `infra/aws/session/` (`versions.tf`, `variables.tf`, `network.tf`, `instance.tf`, `dns.tf`, `outputs.tf`, `user-data.sh.tftpl`), `deploy/tls/` (file cài cơ chế chứng chỉ mà Step 2 chọn: `HelmChartConfig` của Traefik, hoặc values của cert-manager cùng `ClusterIssuer` và `Certificate`), `deploy/test/tls.test.ts`, `scripts/aws-session.sh`, `docs/architecture/09-decisions/00NN-tls-for-tenant-subdomains.md`, `changes/stage-1/units/27b-aws-session-infra.md`
- Modify: `infra/aws/check-plan.sh` và `infra/aws/test-plans/` (luật của Step 3), `mise.toml` và `mise.lock` (công cụ mà truy cập qua Systems Manager cần, nếu có), `deploy/versions.env` (image của cơ chế chứng chỉ, nếu có), `scripts/check.sh` (thêm thư mục này vào bước "aws: terraform fmt and validate"), `docs/how-to/aws-session.md`, `changes/stage-1/aws-sessions.md`

**Interfaces:**

- Consumes: nhãn và hàm chặn của Task 26; vùng Route 53, kho ECR, nơi lưu trạng thái và `check-plan.sh` của Task 27a; `K3S_VERSION` của Task 24; loại máy và cách giữ địa chỉ IPv4 của 0024; ranh giới quyền và quyền xác minh DNS của Task 18; `scripts/lib/port-forward.sh` của Task 24; listener HTTPS của `Gateway` với `global.tls.enabled`, `global.tls.secretName` của Task 23a.
- Produces: biến Terraform `instance_type` (mặc định `t3a.xlarge`), `cpu_credits` (mặc định `standard`), `keep_public_ip` (mặc định theo lựa chọn của chủ dự án ở 0024; chưa chọn thì `false`, tức trả địa chỉ cuối buổi). Vai trò của máy EC2 có tên bắt đầu bằng `wallet-platform-` và mang ranh giới `wallet-platform-session-boundary`; nó kéo được image từ ECR và chỉ sửa được bản ghi TXT `_acme-challenge` của vùng dự án.
- Produces: `bash scripts/aws-session.sh up [--network-only]|tls [--staging]|status|down|leftovers`. `up` dựng hạ tầng và chờ k3s sẵn sàng; `up --network-only` chỉ dựng VPC, subnet và Security Group, không dựng máy và không tạo bản ghi DNS (chưa có địa chỉ nào để bản ghi trỏ tới); `tls` tạo namespace `wallet-platform` khi chưa có, cài cơ chế chứng chỉ của `deploy/tls/` và chờ tới khi Secret `global.tls.secretName` có chứng chỉ cho `*.<project_domain>`, với `--staging` thì dùng địa chỉ thử của nơi cấp chứng chỉ; `down` huỷ mọi thứ mang `lifecycle = session`; `leftovers` liệt kê, trong vùng `ap-southeast-1` và không lọc theo nhãn, mọi máy EC2 chưa ở trạng thái đã huỷ, mọi ổ EBS, mọi snapshot do tài khoản sở hữu, mọi địa chỉ IPv4 công khai đã cấp (Elastic IP) và mọi giao diện mạng có địa chỉ công khai, cùng mọi tài nguyên mang nhãn dự án; thoát khác 0 nếu còn thứ gì ngoài danh sách thường trực (vùng Route 53, kho ECR, nơi lưu trạng thái Terraform, tài nguyên của Task 26, và đúng một địa chỉ khi `keep_public_ip = true`). Mỗi lệnh ghi thời điểm bắt đầu và kết thúc vào một file nhật ký buổi dựng bị git bỏ qua. Đầu ra: tên máy của lát, cách lấy kubeconfig qua Systems Manager.

- [ ] **Step 1: Tra tài liệu**

Tra và ghi nguồn cho từng câu:

- Cài k3s bằng script với `INSTALL_K3S_VERSION` (0021); truy cập máy qua Systems Manager không mở cổng SSH.
- Chế độ tín dụng CPU của dòng máy đã chọn: thuộc tính Terraform nào đặt nó, và giá trị mặc định của tài khoản là gì (0024 ghi là chưa xác nhận). Không đặt rõ được bằng Terraform: dừng và báo.
- Kéo image từ ECR trên máy EC2 bằng vai trò của máy: k3s cần cấu hình gì để kubelet lấy được khoá tạm của ECR và làm mới nó.
- Nhãn có truyền từ máy sang ổ gốc và snapshot không.

- [ ] **Step 2: Chọn cách có chứng chỉ TLS wildcard bằng trang quyết định**

Chứng chỉ wildcard cho `*.<tên miền con của dự án>` (thiết kế mục 7.2); chứng chỉ wildcard cần xác minh qua DNS. Phương án phải xét: tính năng ACME có sẵn của Traefik với xác minh qua DNS của Route 53; cert-manager. Tra tài liệu của cả hai: cơ chế nào cấp được chứng chỉ cho listener của Gateway API (Secret mà `Gateway` trỏ tới); quyền Route 53 nào cần, so với chính sách của Task 18; địa chỉ thử (staging) của nơi cấp chứng chỉ; giới hạn số lần cấp (dựng nhiều buổi không được chạm giới hạn; có nên giữ chứng chỉ giữa các buổi không, và giữ ở đâu mà không vào repo). Ghi nguồn. Trang quyết định liệt kê đúng các file của `deploy/tls/` cài cơ chế đó.

- [ ] **Step 3: Viết kiểm tra tĩnh (hỏng trước)**

`infra/aws/check-plan.sh` thêm các luật sau cho `infra/aws/session/`, mỗi luật một file mẫu vi phạm trong `infra/aws/test-plans/`:

- Security Group mở cổng 22, hoặc mở ra ngoài cổng nào khác 80 và 443;
- ổ EBS không được mã hoá hoặc không xoá cùng máy;
- máy EC2 có loại khác `var.instance_type`, hoặc chế độ tín dụng CPU khác `standard` khi dùng biến mẫu (file mẫu có `cpu_credits = "unlimited"` làm script thoát 1 và nêu máy EC2);
- tài nguyên của root `session` không mang `lifecycle = session`.

`deploy/test/tls.test.ts`: `certificateCoversTenantSubdomains` (tên trong chứng chỉ yêu cầu bằng `*.<global.domain>`, Secret đích bằng `global.tls.secretName` của chart); `stagingIsUsedWhenAsked` (`--staging` cho ra địa chỉ thử, không có cờ thì ra địa chỉ thật); `noDomainOrAccountInTlsFiles` (file trong `deploy/tls/` chỉ có chỗ giữ).

- [ ] **Step 4: Viết Terraform, `deploy/tls/` và `aws-session.sh`**

`down` chạy được cả khi `up` hỏng giữa chừng. `leftovers` dùng các lệnh đọc đã tra ở Task 27a Step 1, không dựa vào trạng thái Terraform, và không lọc theo nhãn ở phần máy, ổ, snapshot, địa chỉ IP. `up` chạy `check-plan.sh` trên plan thật trước `apply`. Run: `bash scripts/check.sh`. Expected: thoát 0.

- [ ] **Step 5: Thử huỷ sạch trên bản dựng chỉ có mạng (trước khi dựng máy)**

Đây là "lệnh huỷ sạch đã thử" mà thiết kế mục 7.2 đòi trước lần dựng đầy đủ đầu tiên. Phiên điều phối báo chủ dự án trước khi bắt đầu, và báo thời gian cùng chi phí sau Step 5 và sau Step 6.

1. Run: `bash scripts/aws-session.sh up --network-only && bash scripts/aws-session.sh down && bash scripts/aws-session.sh leftovers`. Expected: `leftovers` thoát 0.
2. Chạy lại `up --network-only`, ngắt giữa chừng (Ctrl-C sau khi VPC đã tạo), rồi `down` và `leftovers`. Expected: `leftovers` thoát 0.

Ghi lệnh và kết quả vào bản ghi (đã che theo Global Constraints) và thêm dòng vào `changes/stage-1/aws-sessions.md`. Một lần không thoát 0: dừng, không làm Step 6, báo phiên điều phối; Step 6 chỉ làm khi cả hai lần đã thoát 0.

- [ ] **Step 6: Dựng máy, cấp chứng chỉ thử, đo, huỷ**

Trước khi dựng: đăng ký nhận cảnh báo ngân sách đã được xác nhận (Task 26 Step 5); chưa thì dừng và báo. Run: `bash scripts/aws-session.sh up`, rồi kiểm `kubectl get nodes` qua Systems Manager, phiên bản server bằng `K3S_VERSION`, loại máy bằng `t3a.xlarge` và chế độ tín dụng CPU bằng `standard` theo lệnh đọc của AWS, và một pod thử kéo được một image nhỏ đã đẩy lên một kho ECR (xoá image đó sau khi thử).

Bản ghi NS đã có hiệu lực (tra từ DNS công khai): Run: `bash scripts/aws-session.sh tls --staging`. Expected: Secret có chứng chỉ cho `*.<project_domain>` do địa chỉ thử cấp. Chỉ khi lần thử đạt mới Run: `bash scripts/aws-session.sh tls`. Expected: chứng chỉ do nơi cấp thật cấp; giữ nó theo trang quyết định của Step 2. Bản ghi NS chưa có: không chạy phần này, ghi "chưa chạy" vào bản ghi; Task 28 Step 3 chạy `tls --staging` trước rồi mới tới chứng chỉ thật.

Run: `bash scripts/aws-session.sh down && bash scripts/aws-session.sh leftovers`.
Expected: `leftovers` thoát 0. Ghi thời gian dựng, thời gian huỷ và chi phí ước tính theo bảng của 0024 vào bản ghi và vào `changes/stage-1/aws-sessions.md`; đầu ra dán vào đã che theo Global Constraints.

- [ ] **Step 7: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add terraform for a disposable k3s session on AWS"
```

### Task 28: Triển khai lên AWS, kiểm, huỷ, ghi chi phí

**Files:**

- Create: `deploy/helm/slice/values-aws.yaml` (không chứa tên miền thật; nhận từ biến), `changes/stage-1/units/28-aws-session.md`
- Modify: `scripts/aws-session.sh` (thêm `push-images`, `deploy`, `smoke`, `e2e`), `scripts/smoke.sh` (kiểm chứng chỉ TLS), `scripts/seed-identity.sh` (đích `aws`), `deploy/helm/check-rendered.sh` (dựng thêm với `values-aws.yaml`), `mise.toml` và `mise.lock` (công cụ chép image, nếu cần), `docs/how-to/aws-session.md`, `changes/stage-1/aws-sessions.md` (dòng của buổi dựng đầy đủ)

**Interfaces:**

- Consumes: kho ECR của Task 27a; `aws-session.sh up|tls|down|leftovers` của Task 27b; chart và `check-rendered.sh` của Task 23a, 23b; `deploy_slice`, `smoke.sh`, `port-forward.sh`, `values-edge-check.yaml` của Task 24; image trên registry của GitHub do job `publish-images` của Task 25 đẩy; kịch bản E2E của Task 16b, 19, 20, 21 và `EnvironmentControl` bản `k8s` của Task 24; `seed-identity.sh` của Task 5b.
- Ràng buộc từ Task 5b: không thêm đích `aws` vào `seed-identity.sh` khi địa chỉ quay lại sau đăng nhập của `wallet-web` còn dấu `*`. Kiểm `redirectUris` trong script trước khi viết đích; Task 16a chưa thu hẹp nó thì dừng và báo.
- Ràng buộc từ Task 5b: tới một tài nguyên người dùng của Keycloak Admin API chỉ bằng `adminPath` (`deploy/test/admin-api.ts`) trong TypeScript và `realm_url` (`scripts/seed-identity.sh`) trong shell, không viết liền đường dẫn: `scripts/check-public-safety.sh` bắt đường dẫn viết liền, và trang 0026 không có danh sách cho qua.
- Produces: `values-aws.yaml`: `global.publicScheme` là `https`, `global.publicPort` rỗng, `global.tls.enabled` là `true`, `walletLedger.sampleData.enabled` là `true` với `walletLedger.sampleData.tenants` là `alpha` (bản demo công khai dùng tài khoản tạo sẵn, thiết kế mục 2.3 điểm 2; không có nó thì AWS không có ví nào), `apiGateway.diagnostics.enabled` là `false`.
- Produces: `bash scripts/aws-session.sh push-images|deploy [-f <values thêm>]|smoke|e2e`.
- Produces: `push-images` chép bốn image từ registry của GitHub sang kho ECR (0025 điểm 18), chỉ chạy được sau `up`. Nhãn là commit của `main` mà CI đã dựng và quét: `git merge-base HEAD origin/main`, sau khi `git fetch origin main`. Script dừng với thông báo nêu file khác nhau khi mã đi vào image khác nhau giữa commit đó và cây làm việc (`git diff` so với commit đó cho file được theo dõi, và `git status --porcelain` cho file chưa được theo dõi, trên `services/`, `apps/wallet-web/`, `libs/`, `contracts/`, `deploy/versions.env`, `pom.xml`, `package.json`, `pnpm-lock.yaml`, `pnpm-workspace.yaml`, `tsconfig.base.json` và mọi file `.dockerignore`), và khi registry thiếu một trong bốn image có nhãn đó. Chart và script lấy từ commit đang checkout, nên task này sửa được chúng mà không cần image mới. `deploy` đặt `global.image.tag` bằng đúng nhãn đó.
- Produces: `deploy` ghi `deploy/.secrets/aws-values.yaml` (`global.domain` từ `TF_VAR_project_domain`, địa chỉ kho ECR từ đầu ra Terraform, nhãn image ở trên) rồi gọi `deploy_slice deploy/.secrets/aws.env aws` với `values-aws.yaml`, values thêm, và file vừa ghi; `aws-session.sh` là nơi sinh duy nhất của `aws.env` (mục "Bí mật"). `e2e` như `cluster.sh e2e` của Task 24, với `E2E_SCHEME=https`, `E2E_PORT` rỗng, `E2E_BASE_HOST=alpha.<project_domain>`, `E2E_GATEWAY_URL` cùng gốc, `E2E_CREDENTIALS_FILE=deploy/.secrets/aws.env`.
- Produces: `smoke` gọi `scripts/smoke.sh` với `SMOKE_SCHEME=https`; task này thêm vào script đó kiểm tra: khi scheme là `https`, chứng chỉ của tên máy tenant được kho chứng chỉ mặc định của máy tin, có tên khớp, và còn hạn.
- `seed-identity.sh aws` (đích viết ở task này, theo dòng "Đầu vào của `seed-identity.sh`") gọi Admin API của Keycloak qua một port-forward tới Service của Keycloak, dùng kubeconfig lấy qua Systems Manager, không qua lớp biên hay một route công khai (Step 1 tra).

- [ ] **Step 1: Kiểm trước buổi dựng**

Ba điều thiết kế mục 7.2 đòi: cảnh báo ngân sách đang bật và đăng ký đã được xác nhận (Task 26), lệnh huỷ sạch đã thử (Task 27b Step 5), bảng chi phí theo giá hiện hành (Task 18; đọc lại nếu đã quá 14 ngày). Chi phí từ đầu tháng tới giờ cộng với ước tính của buổi này phải dưới 20 USD; ghi phép tính. Không dưới: dừng và hỏi chủ dự án. Bản ghi NS của yêu cầu thứ hai (Task 27a Step 5) đã có hiệu lực: tra NS của tên miền con từ DNS công khai; chưa có thì dừng và báo. Phiên điều phối báo chủ dự án trước buổi dựng đầy đủ đầu tiên; không chờ duyệt. Tra và ghi nguồn: cách chép image từ registry của GitHub sang ECR (kéo rồi đẩy bằng Docker, hay một công cụ chép registry); công cụ nào cần thêm vào `mise.toml` thì thêm và khoá phiên bản. Tra cách `seed-identity.sh aws` tới Admin API của Keycloak khi `/admin` bị chặn ở lớp biên: mặc định là `kubectl port-forward` tới Service của Keycloak qua đường kết nối Systems Manager mà Task 27b dùng cho kubeconfig, không bao giờ là một route công khai; cách đó không chạy được thì dừng và báo.

- [ ] **Step 2: Viết các lệnh và `values-aws.yaml`, kiểm trên máy trước khi tốn tiền**

Viết `values-aws.yaml`, bốn lệnh mới của `aws-session.sh`, đích `aws` của `seed-identity.sh` và kiểm chứng chỉ của `smoke.sh`. Mọi kiểm tra dưới đây không cần AWS và phải đạt trước Step 3:

- Run: `bash scripts/check.sh`. Expected: thoát 0, gồm shellcheck, `check-rendered.sh` và Trivy với `values-aws.yaml` (thêm một file values thử có tên miền giả).
- `push-images`: sửa một dòng trong `services/` mà không commit, rồi thử lại với một file mới chưa được theo dõi trong `libs/`. Expected: cả hai lần script dừng trước mọi lời gọi tới AWS và nêu file; hoàn nguyên.
- Bốn image có nhãn `git merge-base HEAD origin/main` kéo được từ registry của GitHub. Expected: đủ bốn.
- `smoke.sh` với `SMOKE_SCHEME=https` tới một máy chủ thử trên loopback có chứng chỉ tự ký. Expected: thoát khác 0 và nêu kiểm tra chứng chỉ.

Commit và đẩy nhánh trước khi dựng. Lỗi thấy trong buổi dựng thì sửa, chạy lại các kiểm tra này rồi mới triển khai lại.

- [ ] **Step 3: Dựng, cấp chứng chỉ, chép image, triển khai, đo trỏ DNS**

Task 27b chưa chạy được phần chứng chỉ thì sau `up` chạy `bash scripts/aws-session.sh tls --staging` và chỉ đi tiếp khi nó đạt.

Run: `bash scripts/aws-session.sh up && bash scripts/aws-session.sh tls && bash scripts/aws-session.sh push-images && bash scripts/aws-session.sh deploy -f deploy/helm/slice/values-edge-check.yaml && SMOKE_EDGE_CHECK=on bash scripts/aws-session.sh smoke`
Expected: thoát 0, gồm kiểm tra chứng chỉ TLS. Ghi thời điểm từng bước.

Với cách trả địa chỉ IPv4 cuối buổi (0024 cách (a)): ghi thời gian từ lúc Terraform ghi bản ghi DNS tới lúc `smoke` gọi được qua tên miền, và chứng chỉ TLS có phải cấp lại không (0024 mục Confirmation). Bỏ bước này nếu chủ dự án đã chọn giữ địa chỉ.

- [ ] **Step 4: Kiểm lớp biên trên k3s của EC2 (0022 mục Confirmation)**

Kết quả của `smoke` ở Step 3 gồm kiểm hai tenant qua điểm cuối chẩn đoán. Ghi `kubectl top pod` của Traefik (mục "Số đo của máy" của Global Constraints). Rồi Run: `bash scripts/aws-session.sh deploy && bash scripts/aws-session.sh smoke`. Expected: thoát 0, với điểm cuối chẩn đoán trả 404 và `beta` không còn được phục vụ.

- [ ] **Step 5: Chạy E2E trên AWS (Proof IT-27, Proof IT-07, Proof IT-08)**

`aws-session.sh e2e` chạy target `e2e`, tức chỉ các kịch bản. Target `e2e-control` không chạy ở đây; bản `k8s` của nó đã đạt ở Task 24.

Đo bộ nhớ còn lại của máy bằng `kubectl top node` khi lát và bộ quan sát (`global.observability.mode=in-cluster`) đang chạy.

- Đủ: Run: `E2E_OBSERVABILITY=on bash scripts/aws-session.sh e2e`. Expected: trọn bộ kịch bản đạt, không cái nào bị bỏ qua.
- Pod bị thiếu bộ nhớ hay máy báo áp lực bộ nhớ: triển khai lại với `global.observability.mode=off`, rồi Run: `E2E_OBSERVABILITY=off bash scripts/aws-session.sh e2e`. Expected: mọi kịch bản không mang nhãn đạt; số kịch bản bị bỏ qua bằng đúng số kịch bản `@observability`, mỗi cái có lý do.

Cả hai trường hợp phải có `transferIsSeenByRecipient_IT02_IT03_IT04_IT05`, `session-security.spec.ts`, `resilience.spec.ts` và `publicPagesShowTestNoticeAndNoSignUp_IT07_IT08` đạt; một kịch bản hỏng thì dừng và báo. Dán đầu ra đã che (tên miền của dự án thay bằng `<tên miền con của dự án>`) vào bản ghi dưới ba tiêu đề `### Proof IT-27 (AWS)`, `### Proof IT-07 (AWS)`, `### Proof IT-08 (AWS)`, mỗi tiêu đề kèm dòng `Kết quả: đạt`; ảnh chụp màn hình để ngoài repo.

- [ ] **Step 6: Ghi kết quả trace trên AWS (IT-23)**

Step 5 chạy với bộ quan sát: dán kết quả của `oneTraceSpansBrowserToNotification_IT23` dưới tiêu đề `### Proof IT-23 (AWS)`, kèm dòng `Kết quả: đạt`. Step 5 chạy không có bộ quan sát: ghi số đo đã làm lý do dưới tiêu đề `### Unproven IT-23 (AWS)`, và phiên điều phối đưa nó vào bản ghi chặng; IT-23 khi đó chỉ có bằng chứng trên máy (Task 20), và mục này không được tính là bằng chứng.

- [ ] **Step 7: Huỷ và kiểm còn sót**

Run: `bash scripts/aws-session.sh down && bash scripts/aws-session.sh leftovers`
Expected: thoát 0. Chạy `leftovers` lần nữa sau 10 phút. Expected: thoát 0.

- [ ] **Step 8: Ghi thời gian và chi phí (Proof IT-28)**

Thời lượng buổi dựng từ nhật ký; chi phí ước tính theo bảng giá; chi phí thật từ công cụ chi phí của AWS khi dữ liệu có (ghi ngày đọc; dữ liệu chi phí tới trễ, nên dòng "chi phí thật" được bổ sung ở Task 30). Tổng tháng so với 20 USD. Ghi vào bản ghi dưới tiêu đề `### Proof IT-28` (kèm dòng `Kết quả: đạt` khi tổng ước tính của tháng dưới 20 USD) và thêm dòng vào `changes/stage-1/aws-sessions.md`. Phiên điều phối báo chủ dự án thời gian và chi phí của buổi.

- [ ] **Step 9: Tài liệu, kiểm, commit**

`aws-session.md` ghi ngày gần nhất các lệnh chạy thành công. Mọi đầu ra dán vào bản ghi đã che theo Global Constraints.

```bash
git commit -m "feat: deploy the slice to AWS, verify, destroy and record cost"
```

### Task 29: Đường đi của yêu cầu và tài liệu kiến trúc của chặng

**Topics:** `distributed-systems/distributed-systems`, `architecture/production-ready-architecture`

**Files:**

- Create: `docs/architecture/06-runtime-view/internal-transfer.md`, `docs/reference/ledger-schema.md` (sơ đồ ER do tbls sinh, là file sinh), `scripts/db-docs.sh`, `scripts/check-it-coverage.sh`, `changes/stage-1/units/29-runtime-view-and-docs.md`
- Modify: `docs/topics/platform/nginx.md` (`stage` sang 4, theo điểm 15 của 0025, trừ khi chủ dự án đã bác), `docs/architecture/06-runtime-view/README.md`, `docs/architecture/workspace.dsl` và `c4-views.md` (sinh lại), `docs/architecture/03-context-and-scope.md`, `docs/architecture/04-solution-strategy.md`, `docs/features/internal-transfer/README.md` và `feature.yaml`, `docs/features/wallet-ledger/feature.yaml`, `docs/features/notifications/feature.yaml`, `docs/features/prd.md`, `mise.toml` (tbls, nếu có trong registry của mise), `scripts/check.sh` (bước `db-docs.sh check` và bước "docs: every IT criterion has a passing proof"), `docs/how-to/run-checks.md`, `README.md`, `CLAUDE.md`

**Interfaces:**

- Consumes: mã và tài liệu của Task 1 đến 28; lược đồ của Task 6a đến 10; các dạng tiêu đề bằng chứng ở Global Constraints.
- Thứ tự: khi đầu vào của chủ dự án tới muộn, Step 1, 2, 3 và 5 làm trước Task 26 trong một pull request, còn Step 4 cùng bước mới của nó trong `check.sh` làm sau Task 28 trong pull request thứ hai của task này. Phần nào của Step 1, 3, 5 nói về AWS thì cập nhật ở pull request thứ hai.
- Produces: trang đường đi của yêu cầu cho chuyển tiền nội bộ; mô hình C4 khớp với thứ đang chạy; `bash scripts/db-docs.sh generate|check`: `generate` dựng PostgreSQL trong container, chạy migration của `wallet-ledger`, sinh sơ đồ ER bằng tbls vào `docs/reference/ledger-schema.md`; `check` làm như `generate` vào thư mục tạm và thoát 1 khi kết quả khác file đã commit.
- Produces: `bash scripts/check-it-coverage.sh`, một bước của `check.sh`, thoát 1 và in từng số cùng lý do khi:
  - một số từ IT-01 đến IT-28 không có trong tên test nào dưới `services/`, `apps/`, `deploy/test/`, `libs/` (chữ `IT` theo sau là hai chữ số, ví dụ `_IT05` hay `_IT02_IT03`) và cũng không có bằng chứng đạt trong `changes/stage-1/units/`. Bằng chứng đạt là tiêu đề bắt đầu bằng `### Proof IT-NN` mà trước tiêu đề kế tiếp có một dòng riêng `Kết quả: đạt`;
  - IT-27 thiếu một trong hai bằng chứng đạt `### Proof IT-27 (máy)` và `### Proof IT-27 (AWS)`, vì PRD đòi cả hai nơi;
  - có tiêu đề `### Proof IT-NN` mà không có dòng kết quả đó;
  - có tiêu đề `### Unproven IT-NN (<môi trường>)` mà số đó không được nhắc cùng môi trường trong `changes/stage-1/stage-record.md`, khi file này đã có (Task 30 tạo). Một mục `Unproven` không bao giờ được tính là bằng chứng.

- [ ] **Step 1: Viết trang đường đi của yêu cầu và sơ đồ trạng thái**

Một sơ đồ tuần tự Mermaid (thiết kế mục 9.3) cho lệnh chuyển thành công, từ trình duyệt tới lúc người nhận thấy thông báo, và ba sơ đồ ngắn cho: gửi lại cùng khoá; token của tenant khác; service thông báo tắt rồi bật lại. Mỗi bước trỏ tới file mã thực hiện nó và tới test chứng minh nó. Kèm một ảnh chụp trace thật trên Tempo mô tả bằng chữ (ảnh để ngoài repo) và mã trace mẫu.

Thêm hai sơ đồ trạng thái UML bằng Mermaid (thiết kế mục 9.3): vòng đời của một lệnh chuyển theo khoá idempotency (chưa có, đã ghi, trả lại kết quả cũ, bị từ chối) và vòng đời của một hàng outbox (chưa gửi, đã gửi; gửi hỏng giữ nguyên chưa gửi). Mỗi chuyển trạng thái trỏ tới test chứng minh nó.

- [ ] **Step 2: Sơ đồ ER sinh từ cơ sở dữ liệu thật (thiết kế mục 9.3)**

Tra và ghi nguồn: tbls có trong registry của mise không, hay chạy bằng image chính thức của nó; định dạng đầu ra Markdown kèm Mermaid hay ảnh; cách thêm phần khai báo đầu file mà `docs:check` đòi (có `title`), hoặc cách loại file sinh này khỏi kiểm phần khai báo mà không tắt kiểm cho file khác. Không thêm được phần khai báo và không loại riêng được: dừng và báo. Viết `scripts/db-docs.sh`; thêm bước "docs: ledger ER diagram is up to date" chạy `db-docs.sh check` vào `check.sh`. Chứng minh: thêm một cột thử vào một migration trên nhánh thử, `db-docs.sh check` thoát 1.

- [ ] **Step 3: Cập nhật mô hình C4**

Mô hình thêm các quan hệ mà chặng 1 đã quyết và đã chạy: giao diện tới Keycloak theo 0019, cổng tới thông báo, phía server của giao diện tới cổng; công nghệ của từng container theo thứ đã dùng; schema registry nếu có. Run: `bash scripts/c4.sh export && bash scripts/c4.sh check`. Sơ đồ container khó đọc ở độ rộng mặc định (bản ghi đơn vị 10 của chặng 0): chủ dự án đã quyết tách hay không thì theo đó; chưa quyết thì phiên điều phối quyết có thêm một view chỉ gồm các container của chặng 1 hay không, và ghi lại theo 0027.

- [ ] **Step 4: Đối chiếu 28 tiêu chí**

Step này làm sau Task 28. Trong trang tính năng, mỗi IT-01 đến IT-28 có: đường dẫn test hoặc tiêu đề `### Proof IT-NN` chứng minh nó, và trạng thái đạt hay chưa. Tiêu chí chưa đạt ghi rõ thiếu gì. Viết `scripts/check-it-coverage.sh` và thêm bước "docs: every IT criterion has a passing proof" vào `check.sh`. Run: `bash scripts/check-it-coverage.sh`. Expected: thoát 0. Số nào thiếu bằng chứng đạt thì dừng và báo; không thêm tiêu đề cho một việc chưa chạy. Chứng minh trên nhánh thử: xoá dòng `Kết quả: đạt` dưới `### Proof IT-28`: script thoát 1 và in `IT-28`; đổi `### Proof IT-27 (AWS)` thành `### Unproven IT-27 (AWS)`: script thoát 1 và in `IT-27`. Rồi bỏ hậu tố `_IT19` khỏi `transferWritesOutboxRowInSameTransaction_IT19` và `rolledBackTransferLeavesNoOutboxRow_IT19` (hai tên duy nhất mang IT-19). Expected: script thoát 1 và in `IT-19`. Ghi lệnh và kết quả của ba lần vào bản ghi.

- [ ] **Step 5: Soát 43 trang kiến thức của chặng 1, trạng thái tính năng**

Mỗi trang ghi ở dòng **Topics** của các task đã có nội dung và trạng thái đúng trong phần khai báo; `docs/STATUS.md` sinh lại. Trang `nginx` theo điểm 15 của 0025: lùi sang chặng 4, trừ khi chủ dự án đã bác. Trang nào còn thiếu thì liệt kê trong bản ghi, không đánh dấu xong.

Trạng thái trong `feature.yaml`: `internal-transfer` là `done` chỉ khi cả 28 tiêu chí đạt ở Step 4, nếu không thì `in-progress`; `wallet-ledger` và `notifications` giữ `in-progress` (các chặng sau còn thêm năng lực cho chúng). Run: `mise exec -- pnpm docs:gen`. Expected: `docs/STATUS.md` có đúng ba trạng thái đó.

- [ ] **Step 6: Kiểm, commit**

Run: `mise exec -- pnpm docs:gen && bash scripts/check.sh`
Expected: thoát 0.

```bash
git commit -m "docs: add runtime view for internal transfer and update architecture"
```

### Task 30: Đóng chặng 1

**Files:**

- Create: `changes/stage-1/stage-record.md`, `changes/stage-1/study-guide.md` (hướng dẫn học), `changes/stage-1/summary.md` (trang tóm tắt cho điểm dừng), `changes/stage-1/units/30-close-stage.md`
- Modify: `changes/stage-1/aws-sessions.md` (chi phí thật), `docs/topics/platform/nginx.md` (trang đã có; chỉ viết nội dung nếu chủ dự án đã bác điểm 15 của 0025)

**Interfaces:**

- Consumes: mọi bản ghi đơn vị của chặng 1; `scripts/check-it-coverage.sh` của Task 29.
- Produces: bản ghi chặng 1 mà Task 31 dùng làm đầu vào; hướng dẫn học của chặng; trang tóm tắt và demo chuyển tiền mà chủ dự án dùng ở điểm dừng (0027).
- Chặng 1 "đã xây" khi Task 31 đã merge, vòng soát cuối cho cả chặng đã làm và các phát hiện của nó đã xử lý; khi đó phiên điều phối tạo tag `stage-1-built` trên `main`. Chặng 1 "đóng" chỉ khi chủ dự án đã review nó.

- [ ] **Step 1: Kiểm tiêu chí xong của chặng trên bản clone mới**

Clone repo vào một thư mục tạm ở ổ không phải ổ hệ thống. Đặt `NX_SKIP_NX_CACHE=true` cho mọi lệnh của bước này (bản ghi chặng 0, phát hiện về bộ đệm của Nx), để kết quả không lấy từ bộ đệm của bản làm việc. Volume của lát có tên cố định trên máy, còn bản clone mới sinh mật khẩu mới, nên trước khi bật lát phải chạy `bash scripts/slice.sh down --volumes` từ bản clone; lệnh này xoá dữ liệu của lát hằng ngày (chỉ là dữ liệu mẫu và các lệnh chuyển thử), và bản ghi nêu điều đó. Run: `bash scripts/check.sh` (gồm `check-it-coverage.sh`), rồi `bash scripts/slice.sh down --volumes && bash scripts/slice.sh up --all --obs` và `E2E_OBSERVABILITY=on mise exec -- pnpm nx e2e e2e`. Expected: mỗi lệnh thoát 0, không kịch bản nào bị bỏ qua. Cuối bước chạy `bash scripts/slice.sh down --volumes` từ bản clone, để bản làm việc bật lại lát từ dữ liệu trống với mật khẩu của nó. Năm tiêu chí xong của thiết kế mục 12.2, mỗi tiêu chí một dòng với test hoặc bằng chứng: E2E qua trên máy và trên AWS; gửi lại hai lần chỉ trừ một lần; tắt bật thông báo; trace liền trên Tempo; chi phí trong ngân sách.

- [ ] **Step 2: Viết bản ghi chặng**

Mỗi đơn vị một dòng: liên kết pull request, kết quả CI, `Review hours` và `Owner result` (ghi "Chưa có" khi chủ dự án chưa review). Các mốc theo git. Số giờ review trung bình, số tuần lệch và ngày kết thúc dự kiến mới (thiết kế mục 11.3) ghi là chưa tính được cho tới khi chủ dự án review, không ước lượng thay. Liệt kê mọi quyết định của phiên điều phối theo mục "Dừng và báo" của Global Constraints (quyết gì, vì sao, cái giá nếu sai, bản ghi đơn vị nào), mọi mục `### Unproven IT-NN (<môi trường>)` của các bản ghi đơn vị kèm lý do, thứ tự task nếu đã đổi, các trang còn `proposed`, việc còn mở và việc chờ chủ dự án, như bản ghi chặng 0. Đọc kết quả gần nhất của workflow `links` và xử lý liên kết hỏng.

- [ ] **Step 3: Đo ổ đĩa và ghi chi phí AWS thật (Proof IT-28)**

Run: `bash scripts/slice.sh disk-usage`. Ghi tổng dung lượng của dự án và kết quả so với ngưỡng (mục "Số đo của máy" của Global Constraints). Chi phí thật của tháng từ công cụ chi phí của AWS, so với 20 USD; bổ sung cột "chi phí thật" của `changes/stage-1/aws-sessions.md`. Ghi vào bản ghi dưới tiêu đề `### Proof IT-28`, kèm dòng `Kết quả: đạt` khi tổng thật không quá 20 USD; vượt thì dừng và hỏi chủ dự án.

- [ ] **Step 4: Trang `nginx` nếu điểm 15 bị bác**

Chủ dự án chưa bác điểm 15 (`nginx` lùi sang chặng 4): bỏ bước này. Đã bác: viết trang `nginx` mỏng theo mẫu trang kiến thức, trạng thái `draft`, với nguồn chính thức.

- [ ] **Step 5: Hướng dẫn học, trang tóm tắt, demo cho điểm dừng**

`changes/stage-1/study-guide.md`: theo mẫu `changes/_templates/study-guide.md` (thứ tự đọc, chạy gì, đọc bản ghi đơn vị và trang quyết định nào, liên kết tới các câu hỏi tự kiểm trong bản ghi, không chép câu hỏi), gồm lệnh checkout tag `stage-1-built`.

`changes/stage-1/summary.md`: chặng 1 đã xây gì, cách chạy demo chuyển tiền (bật lát, đăng nhập hai người dùng mẫu, chuyển, xem thông báo và trace), kết quả năm tiêu chí xong, các quyết định của phiên điều phối, việc còn mở, và chi phí AWS thật. Demo cùng trang này đọc xong trong khoảng một giờ; đây không phải review từng task. Chạy demo đúng từng lệnh như trang viết và dán kết quả vào bản ghi. Expected: mọi lệnh cho kết quả trang nêu.

- [ ] **Step 6: Tài liệu, kiểm, commit, mở pull request**

Run: `mise exec -- pnpm docs:gen && bash scripts/check.sh`
Expected: thoát 0.

```bash
git commit -m "docs: close stage 1"
```

### Task 31: Kế hoạch chặng 2

**Files:**

- Create: các trang quyết định cho lựa chọn thiết kế để lại cho chặng 2 trong `docs/architecture/09-decisions/`, `changes/stage-2/plan.md`, `changes/stage-1/units/31-stage-2-plan.md`

**Interfaces:**

- Consumes: `changes/stage-1/stage-record.md` của Task 30 (mức dùng của lát, kết quả so với ngưỡng, việc còn mở).
- Produces: kế hoạch chặng 2, được soát độc lập, không cần chủ dự án duyệt (0027). Chặng 2 không bắt đầu khi chủ dự án chưa nói làm tiếp.

- [ ] **Step 1: Trang quyết định cho chặng 2**

Thiết kế mục 11.1 và 14 để lại cho chặng 2: phương án lược đồ riêng cho mỗi tenant so với Row-Level Security (mục 6.3), cách xác thực bổ sung khi chuyển tiền, cách làm nhật ký kiểm toán chống sửa, cách dựng bản sao đọc và phân vùng trên lát 8 GB. Mỗi lựa chọn một trang theo mẫu MADR, trạng thái `proposed`, có nguồn chính thức.

- [ ] **Step 2: Viết kế hoạch chặng 2**

Dùng skill `superpowers:writing-plans` với thiết kế mục 11.1 dòng chặng 2, các trang ở Step 1 và số đo trong bản ghi chặng 1. Các task làm lần lượt, không có giới hạn số đơn vị mỗi tuần. Lưu vào `changes/stage-2/plan.md`.

- [ ] **Step 3: Tài liệu, kiểm, commit, mở pull request**

Run: `mise exec -- pnpm docs:gen && bash scripts/check.sh`
Expected: thoát 0.

```bash
git commit -m "docs: add stage 2 decisions and plan"
```

- [ ] **Step 4: Điểm dừng (phiên điều phối làm, sau khi merge)**

Vòng soát cuối cho cả chặng; phát hiện phải sửa thì sửa qua một đơn vị mới. Rồi phiên điều phối tạo tag `stage-1-built` trên `main`, gửi chủ dự án `changes/stage-1/summary.md` và dừng. Không task nào của chặng 2 bắt đầu khi chủ dự án chưa nói làm tiếp.

---

## Phụ lục A: tiêu chí của PRD và task chứng minh

Mỗi task ghi ở một dòng có ít nhất một test mang số IT đó trong tên (ví dụ `_IT05`), hoặc một bước ghi kết quả dưới tiêu đề `### Proof IT-NN` kèm dòng `Kết quả: đạt` trong bản ghi đơn vị. `scripts/check-it-coverage.sh` của Task 29 kiểm điều này.

| Tiêu chí | Task |
| --- | --- |
| IT-01 | 5b, 6a, 6b |
| IT-02 | 16a, 16b, 19 |
| IT-03 | 8, 17, 19 |
| IT-04 | 8, 17, 19 |
| IT-05 | 13, 14, 17, 19 |
| IT-06 | 8, 9, 12, 14, 16a, 17 |
| IT-07 | 5a, 16a, 19, 28 |
| IT-08 | 5a, 16a, 19, 28 |
| IT-09 | 9, 12, 19 |
| IT-10 | 12, 24 |
| IT-11 | 8 |
| IT-12 | 7, 8 |
| IT-13 | 7 |
| IT-14 | 7 |
| IT-15 | 8, 17 |
| IT-16 | 8, 10, 17, 19 |
| IT-17 | 6a, 8 |
| IT-18 | 6a, 7 |
| IT-19 | 10 |
| IT-20 | 3, 10 |
| IT-21 | 15, 25 |
| IT-22 | 13, 19 |
| IT-23 | 20, 28 |
| IT-24 | 21 |
| IT-25 | 21 |
| IT-26 | 25 |
| IT-27 | 19, 28 |
| IT-28 | 28, 30 |

Test của IT-26 (unit, integration với container, contract test, E2E) nằm ở Task 5a đến 15 và 19; Task 25 chứng minh CI chạy và chặn được cả bốn loại, qua job `check`.

## Phụ lục B: phạm vi của thiết kế mục 12.2, các ràng buộc liên quan và task thực hiện

| Dòng của thiết kế | Task |
| --- | --- |
| 12.2 Keycloak với một tenant và hai người dùng nạp sẵn; realm không mở đăng ký, trang đăng nhập có dòng môi trường thử nghiệm; trang quản trị không ra Internet | 5a, 5b, 23a, 24, 28 |
| 12.2 Cổng API: xác thực token, nhận diện tenant | 12 |
| 12.2 Ví và sổ cái: bút toán kép tối thiểu, khoá chống trùng, giao dịch nguyên tử, outbox | 6a, 7, 8, 9, 10 |
| 12.2 Kafka với một loại sự kiện có lược đồ | 3, 10, 11, 23b |
| 12.2 Service thông báo: nghe sự kiện, lưu, đưa ra cho giao diện | 13, 14 |
| 12.2 Giao diện Next.js: đăng nhập, số dư, chuyển tiền, thông báo; hai ngôn ngữ | 16a, 16b, 17 |
| 12.2 Test: unit, integration, một contract test cho sự kiện, một kịch bản E2E | 5a đến 15, 16b, 19 |
| 12.2 Quan sát: một trace liền; log gắn mã trace; một bảng theo dõi | 20, 21, 23b |
| 12.2 Đóng gói: image, Helm chart, K8s trên máy; một lệnh bật lát | 4, 5b, 6b, 12, 13, 16a, 22, 23a, 23b, 24 |
| 12.2 CI: build và test phần bị ảnh hưởng, Gitleaks, Trivy, đẩy image | 22, 25 |
| 12.2 AWS: cảnh báo ngân sách; Terraform dựng mạng, K8s trên EC2 và triển khai; kiểm tra khói; huỷ; ghi thời gian và chi phí | 18, 24 (`smoke.sh`), 26, 27a, 27b, 28 |
| 12.2 Tài liệu: trang tính năng, đường đi của yêu cầu, trang kiến thức, hướng dẫn bật lát, dựng và huỷ AWS | mọi task; 4, 24, 28, 29 |
| 12.2 Bút toán chỉ-ghi-thêm, sai thì ghi bút toán đảo | 6a, 7 |
| 3 Đo dung lượng thật sau khi kéo đủ image của chặng 1, kèm lệnh dọn định kỳ | 24, 30 |
| 6.6 Mỗi bước gọi ra ngoài có giới hạn thời gian; thử lại có giới hạn (hai chỗ khác thiết kế ghi ở 0025 điểm 12) | 8, 9, 10, 11, 12, 13, 14, 16a, 20 |
| 7.1 Hướng dẫn chạy trên K8s trên máy ghi ngày của lần chạy đạt gần nhất | 24 |
| 7.2 Lệnh huỷ sạch đã thử trước lần dựng đầu; nhật ký các buổi dùng AWS | 26, 27a, 27b, 28 |
| 7.2 Chứng chỉ TLS wildcard cho tên miền con của tenant | 18 (quyền), 23a (listener), 27b, 28 |
| 9.1 `README.md` cạnh mã của mỗi service và ứng dụng | 6a, 12, 13, 16a, 16b |
| 9.3 Sơ đồ ER sinh từ cơ sở dữ liệu thật trong CI; sơ đồ trạng thái UML | 29 |
| 10.1 Độ phủ test là một cổng | 6b, 13, 26 |

## Phụ lục C: điều kế hoạch này chưa xác nhận

Các điều dưới đây kế hoạch nêu ra nhưng chưa được chạy hay tra tới nơi; mỗi điều có bước kiểm ở task ghi trong ngoặc. Bước kiểm không đạt thì dừng và báo, như Global Constraints.

1. Pact kiểm được message Protobuf với bên nghe viết bằng TypeScript (Task 2).
2. Tên máy `alpha.localhost` phân giải được trong Git Bash, Node và Java trên Windows mà không sửa file hosts (Task 1).
3. Admin API của Keycloak nhận `id` cho trước khi tạo người dùng, hoặc nhập một phần giữ `id`; mật khẩu, bí mật và địa chỉ quay lại của client đặt được sau khi nhập (Task 5b); file realm nhập lúc khởi động giữ `id` của người dùng (Task 5a, cho test).
4. Cookie `Secure` dùng được ở `http://alpha.localhost` (Task 16b).
5. Phía server của Next.js truyền ngữ cảnh trace sang cổng (Task 20; 0019 ghi là chưa xác nhận).
6. Lát đầy đủ cùng bộ quan sát vừa khoảng 8 GB (Task 19, 20, 21, 24).
7. Traefik có sẵn trong k3s chạy đúng `Gateway` và `HTTPRoute` với phiên bản CRD mà k3s cài (Task 24; 0022).
8. Máy chạy CI của GitHub đủ bộ nhớ cho lát E2E (Task 25).
9. Chế độ tín dụng CPU và giá phụ trội của dòng máy đã chọn, và Terraform đặt được chế độ đó rõ ràng (Task 27b; 0024).
10. Tên các thư viện và phiên bản không ghi trong kế hoạch này: mỗi task tra rồi khoá, không lấy theo trí nhớ.
11. Theme đăng nhập của Keycloak thêm được dòng môi trường thử nghiệm ở hai ngôn ngữ; realm tắt được tự đăng ký và đường dẫn đăng ký không trả trang (Task 5a).
12. Flyway chạy được migration viết bằng Java, bật theo cấu hình, đọc file YAML dữ liệu mẫu (Task 6a; 0025 điểm 21).
13. Hành vi của PostgreSQL khi hai giao dịch cùng chèn một khoá duy nhất, và giao dịch còn dùng được hay không sau lỗi vi phạm khoá duy nhất (Task 7).
14. Thay đổi nào của message Protobuf bị Confluent Schema Registry từ chối ở chế độ `BACKWARD_TRANSITIVE`; ứng viên là đổi kiểu `amount` từ `int64` sang `string` (Task 11).
15. Kiểu mà `@bufbuild/protobuf` dùng cho `int64` trong TypeScript, và kiểu `long` của MongoDB lưu được từ Node (Task 13).
16. Spring Security và thư viện JWT của NestJS tải khoá ở `issuerInternalUrl` trong khi so `iss` với `issuer` (Task 9, 12, 14); thư viện OIDC của Next.js gọi điểm token ở địa chỉ nội bộ (Task 16a; 0025 điểm 19).
17. `fetch` phía server của Next.js đặt được header `Host`; Next.js tự so `Origin` cho Server Action hay không, và cho Route Handler hay không (Task 16a; 0025 điểm 19, 20).
18. Trình duyệt tạo được span đầu tiên, gửi qua Route Handler cùng tên miền, và span phía server của Next.js là con của nó (Task 20; 0025 điểm 17).
19. Instrumentation của bên phát Kafka đặt đúng một header `traceparent` từ span gửi của relay (Task 20).
20. Khoá điều kiện `iam:PermissionsBoundary` buộc được ranh giới quyền cho vai trò mới, và `iam:PassedToService` giới hạn được `iam:PassRole` (Task 18).
21. Đường từ ngân sách AWS vượt 100% tới hàm chặn (trực tiếp, hay qua SNS) (Task 26).
22. Lệnh đọc của AWS liệt kê được máy, ổ, snapshot, địa chỉ IP trong vùng không theo nhãn; nhãn có truyền sang ổ gốc và snapshot không (Task 27a, 27b).
23. Image trên registry của GitHub của repo công khai kéo được mà không cần khoá, và chép được sang ECR trong buổi dựng (Task 25, 28; 0025 điểm 18).
24. tbls sinh được sơ đồ ER dạng Markdown có phần khai báo mà `docs:check` nhận (Task 29).
25. Lệnh báo dung lượng và lệnh dọn của Docker có chế độ chạy thử (Task 24).
26. Cách Nx gộp hay chọn giữa khoá theo executor và khoá theo tên target trong `targetDefaults` (Task 3).
27. Serializer Protobuf của Confluent cho Java và deserializer cho Node đặt được giới hạn thời gian cho lời gọi tới registry (Task 11, 13).
28. Test bên phát của Pact tách được bằng nhãn JUnit và profile Maven, và thêm được target Nx riêng cho một project Maven (Task 15).
29. Trong image của Kafka và của schema registry có đủ công cụ để chạy `create-topics.sh` và `register-schemas.sh` (Task 10, 11, 23b).
30. Cơ chế chứng chỉ nào cấp được chứng chỉ wildcard cho listener của Gateway API trong k3s; quyền Route 53 giới hạn được theo tên và loại bản ghi (Task 18, 27b).
31. Máy EC2 chạy k3s kéo được image từ ECR bằng vai trò của máy (Task 27b).
32. Shellcheck cài được qua mise và khoá được trong `mise.lock` (Task 4).
33. Lát kèm bộ quan sát trong cụm vừa khoảng 8 GB trên k3d, và vừa máy EC2 đã chọn (Task 24, 28).
34. Keycloak tự thêm client nào khi nhập một realm, và chúng có direct access grant bật hay không (Task 5a).
35. Trivy làm gì khi một chart Helm không dựng được vì thiếu giá trị (Task 23a).
36. Driver PostgreSQL đặt được giới hạn thời gian đọc socket ở mức một giây (Task 8).
37. Bốn image của chặng 1 vừa giới hạn tệp đính kèm giữa hai job của GitHub Actions (Task 25).
