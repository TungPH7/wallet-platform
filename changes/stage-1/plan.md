# Chặng 1 (một luồng xuyên suốt) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Một người dùng ví của một tenant đăng nhập, chuyển tiền cho người dùng khác cùng tenant, và người nhận thấy thông báo; luồng đó chạy trên máy bằng một lệnh, chạy trên K8s trên máy bằng Helm, chạy một lần trên AWS rồi được huỷ sạch, có test ở mọi tầng và một trace liền từ trình duyệt tới service thông báo.

**Architecture:** Ứng dụng ví Next.js giữ phiên đăng nhập ở phía server và gọi cổng API (Spring Cloud Gateway); cổng xác thực token, đối chiếu tenant của tên miền con với issuer của token, rồi chuyển REST tới service ví và sổ cái (Spring Boot, PostgreSQL) và service thông báo (NestJS, MongoDB). Sổ cái ghi bút toán kép và sự kiện vào bảng outbox trong cùng một giao dịch; một tiến trình chuyển tiếp đưa sự kiện Protobuf ra Kafka; service thông báo nghe, khử trùng và lưu. Mọi thành phần phát trace, metric, log qua OpenTelemetry về Tempo, Prometheus, Loki.

**Tech Stack:** Java (Amazon Corretto 25), Spring Boot, Spring Cloud Gateway, Spring Security, PostgreSQL, Flyway, Testcontainers, Kafka, Protobuf và buf, Confluent Schema Registry, Pact, NestJS, MongoDB, Next.js, Playwright, Keycloak, OpenTelemetry, Grafana Alloy, Tempo, Loki, Prometheus, Grafana, Docker Compose, Helm, k3d và k3s, Traefik (Gateway API), Trivy, Terraform, AWS (EC2, EBS, Elastic IP, VPC, Route 53, ECR, Systems Manager, Lambda, Budgets). Phiên bản của từng thứ được tra và khoá ở task đầu tiên dùng nó; các phiên bản đã tra ngày 2026-12-12 nằm trong các trang quyết định 0018 đến 0024.

**Spec:** `changes/00-overall/design.md` (mục 12.2 là phạm vi; mục 6, 7, 10, 11.3 là ràng buộc), `docs/features/prd.md` (tiêu chí IT-01 đến IT-28), và các trang quyết định `docs/architecture/09-decisions/0018` đến `0024`.

## Trạng thái của kế hoạch này

Kế hoạch này đã được soát độc lập ở đơn vị 12 và 13 của chặng 0. Nó được thực hiện theo trang quyết định `docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md` (chủ dự án quyết ngày 2026-12-26): không chờ chủ dự án duyệt kế hoạch, review chặng 0 hay nhận các trang quyết định. Các task làm lần lượt theo số, không song song. Khi chặng 1 đã xây thì agent dừng, và chặng 2 chỉ bắt đầu khi chủ dự án nói làm tiếp (Task 30, Task 31).

Cổng còn lại là chỗ trống ổ đĩa của thiết kế mục 3. Lần đo ngày 2026-12-26 đạt cả hai ngưỡng (`changes/stage-0/stage-record.md`, mục "Chỗ trống ổ đĩa"); Task 1 Step 2 đo lại.

Các tiêu đề "Tuần 2" đến "Tuần 5" dưới đây chỉ cho biết thứ tự và nhóm task, không phải lịch (thiết kế mục 11.1).

Kế hoạch viết theo phương án đề xuất của các trang 0018 đến 0024, là các trang còn ở trạng thái `proposed`. Bảng dưới là cái giá khi chủ dự án bác một trang về sau: những task phải làm lại.

| Trang | Kế hoạch giả định | Nếu chủ dự án bác |
| --- | --- | --- |
| 0018 | Mỗi tenant một realm Keycloak; tenant của token suy ra từ issuer | Viết lại Task 5, 9, 12 và phần xác thực của Task 14 |
| 0019 | Phía server của Next.js làm OAuth client | Viết lại Task 16, 17, phần trình duyệt của Task 20 và các kiểm tra phiên ở Task 19 |
| 0020 | Sự kiện Protobuf; Confluent Schema Registry chạy từ chặng 1 | Định dạng: viết lại Task 2, 3, 10, 13, 15. Registry lùi sang chặng 3: bỏ Task 11; Task 10 dùng `PlainProtobufTransferEventSerializer` |
| 0021 | k3d trên máy, k3s trên EC2 | Viết lại Task 24, 27 |
| 0022 | Traefik có sẵn trong k3s làm lớp biên Gateway API | Viết lại phần lớp biên của Task 23, 24, 28 |
| 0023 | Terraform | Đổi công cụ ở Task 26, 27, 28 |
| 0024 | Máy t3a.xlarge ở Singapore, chế độ tín dụng CPU `standard`; địa chỉ IPv4 công khai trả lại cuối mỗi buổi. Điều sau là đề xuất khác thiết kế mục 7.2; kế hoạch xây theo đề xuất, chủ dự án nhận hoặc bác khi review | Bác loại máy: đổi biến loại máy ở Task 27 và bảng chi phí ở Task 18. Chủ dự án chọn giữ một địa chỉ cả tháng như thiết kế mục 7.2: Task 27 đặt Elastic IP vào `infra/aws/permanent/` với nhãn `lifecycle = permanent`, `leftovers` chấp nhận đúng một địa chỉ, Task 18 tính lại bảng chi phí với khoản 3,60 USD mỗi tháng, và Task 28 bỏ bước đo thời gian trỏ lại bản ghi DNS |

## Lựa chọn của người viết kế hoạch, cần chủ dự án soát

Thiết kế và PRD để mở các điều dưới đây (PRD mục "Thiết kế chưa quyết"). Kế hoạch chọn một phương án cho mỗi điều để viết được test. Task 1 ghi cả 22 điều thành trang quyết định 0025, trạng thái `proposed`. Các task sau xây theo trang đó mà không chờ chủ dự án nhận (0027); chủ dự án bác hay sửa một điểm về sau thì các task dùng điểm đó được làm lại.

1. **Tiền:** chặng 1 chỉ có một đơn vị tiền, VND, không có phần thập phân. Số tiền là số nguyên đồng. Một lệnh chuyển hợp lệ khi số tiền từ 1 tới 9.007.199.254.740.991 (2^53 − 1), là số nguyên lớn nhất mà bên dùng JavaScript (service thông báo, giao diện) đọc từ JSON không mất chính xác. Số dư của một ví người dùng cũng không vượt mức đó; lệnh làm ví nhận vượt mức bị từ chối với mã lỗi `BALANCE_LIMIT_EXCEEDED`. Cơ sở dữ liệu và message Protobuf dùng số nguyên 64 bit. Không có phí. Không có hạn mức nghiệp vụ ở chặng 1 (thiết kế mục 12.2 xếp hạn mức vào "chưa làm"); giới hạn trên đây là giới hạn kỹ thuật của kiểu số.
2. **Tài khoản sổ cái:** mỗi tenant có một tài khoản hệ thống loại `SYSTEM_TEST_FUNDS`, là loại duy nhất được phép âm; ví người dùng (`USER_WALLET`) không được âm.
3. **Ví và số dư mở đầu:** mỗi người dùng nạp sẵn có một ví. Số dư mở đầu được ghi bằng một giao dịch loại `OPENING`: ghi nợ `SYSTEM_TEST_FUNDS`, ghi có ví người dùng. Số tiền mở đầu là giá trị của file dữ liệu mẫu (1.000.000 đồng và 200.000 đồng), không nằm trong mã.
4. **Tenant và người dùng mẫu:** tenant `alpha`, hai người dùng `an` và `binh`, email dưới tên miền `.test`. Tên không trùng ngân hàng hay ví thật nào (thiết kế mục 2.3 điểm 3). Mật khẩu của người dùng mẫu và bí mật của client không nằm trong repo: script bật lát sinh ngẫu nhiên ở lần chạy đầu và lưu vào một file bị git bỏ qua.
5. **Tenant thứ hai** (`beta`) chỉ là dữ liệu của test tích hợp và E2E; lát hằng ngày nạp một tenant.
6. **Người nhận** được chỉ định bằng số ví (`walletNumber`), một chuỗi 10 chữ số duy nhất trong tenant.
7. **Khoá chống trùng:** header `Idempotency-Key`, bắt buộc, 1 đến 64 ký tự thuộc `[A-Za-z0-9_-]`. Duy nhất theo bộ (tenant, người gọi, khoá). Gửi lại cùng khoá và cùng nội dung: trả lại kết quả của lần đầu với mã 200 và header `Idempotent-Replayed: true` (lần đầu trả 201). Cùng khoá mà khác nội dung: 422, mã lỗi `IDEMPOTENCY_KEY_REUSED`. Thiếu khoá: 400, mã lỗi `IDEMPOTENCY_KEY_REQUIRED`.
8. **Chuyển tới chính ví của mình** bị từ chối: 422, mã lỗi `SAME_WALLET`.
9. **Ví nhận ở tenant khác hoặc không tồn tại** cho cùng một câu trả lời: 404, mã lỗi `WALLET_NOT_FOUND`, để không lộ ví của tenant khác có tồn tại hay không.
10. **Thông báo:** chỉ người nhận có thông báo. Service thông báo lưu loại thông báo và tham số (số tiền, số ví gửi), không lưu câu chữ; giao diện dựng câu theo ngôn ngữ đang chọn.
11. **Cô lập tenant trong cơ sở dữ liệu:** ở chặng 1 mọi bảng có cột `tenant_id`, mọi khoá duy nhất gồm `tenant_id`, mọi truy vấn lọc theo tenant và có test. Row-Level Security vào ở chặng 2, nơi thiết kế mục 11.1 ghi "cô lập tenant".
12. **Giới hạn thời gian và thử lại (thiết kế mục 6.6):** ở chặng 1 mọi lời gọi ra ngoài tiến trình (cổng tới service, service tới cơ sở dữ liệu, Kafka, Keycloak; phía server của giao diện tới cổng) có giới hạn thời gian đặt bằng cấu hình, và mỗi chặng gọi có một test "phụ thuộc chậm thì trả lỗi có mã trong thời gian đã cấu hình". Thử lại chỉ có ở tiến trình chuyển tiếp outbox và ở bên nghe Kafka, với số lần và khoảng chờ là cấu hình: tiến trình chuyển tiếp thử lại ở chu kỳ sau; bên nghe hết số lần thử thì dừng tiến trình mà không ghi nhận offset, để hệ điều phối bật lại nó, không bỏ qua message. Ngắt mạch vào ở chặng 3 cùng trang `circuit-breaker-retry-timeout`.
13. **Outbox:** tiến trình chuyển tiếp là một tác vụ định kỳ trong service ví và sổ cái. Mỗi lúc chỉ một tiến trình chuyển tiếp hoạt động (giữ một khoá của cơ sở dữ liệu); hàng được gửi theo một số thứ tự tăng dần; một lần gửi hỏng làm dừng cả lô, không gửi vượt lên trước. Công cụ đọc log thay đổi của cơ sở dữ liệu không dùng ở chặng 1.
14. **Contract test của sự kiện** trao file hợp đồng giữa bên nghe và bên phát qua bước build trong repo. Pact Broker vào khi có hợp đồng REST đầu tiên giữa hai service (chặng 3).
15. **Trang kiến thức `nginx`** (mỏng, đăng ký ở chặng 1): với lớp biên là Traefik (0022), chặng 1 không có chỗ nào dùng Nginx thật. Đề xuất: đổi `stage` của trang sang 4, nơi giao diện tĩnh được phát qua S3 và CloudFront và có thể so với Nginx trong cụm. Kế hoạch làm theo đề xuất. Nếu chủ dự án bác nó trước Task 30, Task 30 viết trang đó ở mức mỏng và ghi rõ chặng 1 không dùng Nginx ở đâu.
16. **Nhịp làm:** các task làm lần lượt, mỗi task một nhánh và một pull request, có test, vòng soát độc lập, CI và bản ghi đơn vị trước khi merge; task sau bắt đầu khi task trước đã merge, không chờ chủ dự án review. Không có giới hạn số đơn vị mỗi tuần. Một điểm dừng duy nhất: khi chặng 1 đã xây. Điểm này viết lại ngày 2026-12-26 theo 0027; giới hạn số đơn vị mỗi tuần và các điểm dừng theo nhóm task của bản trước đã rút. Mỗi đơn vị vẫn đủ nhỏ để review trong không quá 2 giờ (thiết kế mục 10.1).
17. **Trace "từ trình duyệt" (IT-23):** trình duyệt tự tạo span đầu tiên của lệnh chuyển và gửi nó về bộ thu qua một đường cùng tên miền của ứng dụng ví, để không mở bộ thu ra ngoài. Nếu bước tra ở Task 20 cho thấy cách này không làm được với phiên bản Next.js đang dùng: dừng và báo phiên điều phối, phiên điều phối quyết và ghi lại theo 0027 (mục "Dừng và báo" của Global Constraints); phương án khác là trace bắt đầu ở phía server của ứng dụng ví, một cách hiểu hẹp hơn của IT-23, nên quyết định đó cần một trang `proposed`.
18. **Registry cho image ở chặng 1:** CI đẩy image lên registry của GitHub. ECR chỉ nhận image bên trong một buổi dựng AWS, sau khi hàng rào chi phí của Task 26 đã có, và kho ECR có quy tắc vòng đời giới hạn số image giữ lại. Lý do: không hành động nào trên AWS được xảy ra trước hàng rào chi phí (thiết kế mục 7.2), và mỗi lần merge đẩy bốn image thì tiền lưu trữ thường trực tăng dần.
19. **Lời gọi bên trong một môi trường:** không container hay pod nào phân giải tên máy của tenant. Phía server của ứng dụng ví gọi cổng ở một địa chỉ nội bộ là cấu hình (`WALLET_WEB_GATEWAY_URL`) và đặt header `Host` bằng `host` của tenant; cổng luôn nhận diện tenant từ `Host` (lớp biên giữ nguyên `Host` khi chuyển tiếp). Service tới Keycloak đi qua `issuerInternalUrl` của tenant, còn `iss` của token được so với `issuer` công khai. Chỉ trình duyệt và bộ chạy E2E dùng tên máy của tenant. Phương án khác là gọi cổng qua lớp biên bằng tên máy công khai; nó cần mọi container phân giải được tên máy công khai, điều khác nhau giữa Compose, k3d và AWS.
20. **Cookie phiên và chống CSRF (0019, RFC 10017 mục 6.1.3.3):** cookie phiên của ứng dụng ví có `HttpOnly`, `Secure`, `SameSite=Lax`; mọi Server Action và Route Handler đổi trạng thái chỉ nhận yêu cầu có `Origin` bằng đúng gốc của tenant (scheme, `host`, cổng), khác thì trả 403 và không gọi cổng. `Lax` là giá trị khởi đầu, chưa phải kết luận: lần quay lại từ trang đăng nhập của Keycloak là một điều hướng từ gốc khác, và Task 16 Step 1 tra xem `Lax` hay `Strict` giữ được phiên trong lần quay lại đó rồi quyết; kết quả tra khác thì sửa điểm này và test của nó. Gốc của tenant ghép từ ba phần: `host` lấy từ file tenant; scheme lấy từ `WALLET_WEB_PUBLIC_SCHEME` và cổng từ `WALLET_WEB_PUBLIC_PORT` (trống nghĩa là cổng mặc định của scheme), cả hai là cấu hình của ứng dụng ví. Lát Compose đặt hai biến trong mục `wallet-web` của `deploy/compose/services.yaml` (`http`, cổng của lớp biên trên máy); k3d và AWS nhận chúng từ giá trị Helm `global.publicScheme`, `global.publicPort` (`values-local.yaml`: `http` và cổng k3d mở ra máy; `values-aws.yaml`: `https`, cổng trống).
21. **Cấu hình tenant và dữ liệu mẫu, mỗi thứ một nguồn:** cấu hình tenant là một file YAML có một hình dạng (lược đồ `deploy/tenants/tenants.schema.json`), mỗi môi trường một file: `deploy/tenants/tenants.local.yaml` cho lát Compose, còn Helm dựng file cùng hình dạng từ `global.tenants[]` cho k3d và AWS; mọi tiến trình đọc file ở đường dẫn trong biến `WALLETPLATFORM_TENANTS_FILE`. Người dùng mẫu (kể cả `id`, là `sub` của token) chỉ ghi ở `deploy/tenants/sample-data.yaml`; file realm không chứa người dùng, và `scripts/seed-identity.sh` tạo người dùng trong Keycloak từ file đó. Số dư mở đầu được nạp bằng một migration viết bằng Java của Flyway, đọc cùng file đó, chỉ chạy khi bật bằng cấu hình (thiết kế mục 6.1 ghi dữ liệu mẫu nạp "qua migration"). Nếu Task 6 tra thấy Flyway không chạy được migration như vậy: dừng và báo phiên điều phối, phiên điều phối quyết và ghi lại theo 0027 (mục "Dừng và báo" của Global Constraints); phương án khác là một bộ nạp chạy lúc khởi động ứng dụng, khác câu chữ của thiết kế mục 6.1, nên quyết định đó cần một trang `proposed`.
22. **Danh mục mã lỗi:** mọi mã lỗi của sổ cái, cổng, thông báo và giao diện nằm trong một file `contracts/errors/error-codes.yaml` (mã, mã trạng thái HTTP, câu chữ tiếng Việt và tiếng Anh); không service nào chép câu chữ của lỗi. Danh mục đầy đủ, cùng tập mã với dòng "Danh mục mã lỗi" của mục "Hợp đồng dùng chung giữa các task": 400 `INVALID_AMOUNT`, `INVALID_CURRENCY`, `UNSUPPORTED_CURRENCY`, `INVALID_WALLET_NUMBER`, `INVALID_NOTE`, `MALFORMED_BODY`, `INVALID_LIMIT`, `IDEMPOTENCY_KEY_REQUIRED`, `IDEMPOTENCY_KEY_INVALID`; 401 `UNAUTHENTICATED`; 403 `TENANT_MISMATCH`; 404 `WALLET_NOT_FOUND`, `UNKNOWN_TENANT_HOST`; 422 `INSUFFICIENT_FUNDS`, `SAME_WALLET`, `IDEMPOTENCY_KEY_REUSED`, `BALANCE_LIMIT_EXCEEDED`; 500 `INTERNAL_ERROR`; 503 `UPSTREAM_UNAVAILABLE`, `DEPENDENCY_TIMEOUT`; 504 `UPSTREAM_TIMEOUT`. Mã nào sinh ra ở điểm nào thì xem điểm 1, 7, 8, 9 và task tương ứng; thêm mã mới thì sửa cả điểm này lẫn bảng đó.

## Global Constraints

- Tài liệu và trao đổi bằng tiếng Việt có dấu; code, comment, tên file, tên thư mục, thông điệp commit bằng tiếng Anh.
- Mọi script chạy được cả trong Git Bash trên Windows 10 lẫn trên Linux của CI. Mọi lệnh công cụ chạy qua `mise exec -- <lệnh>`. `docker`, `git` và `gh` không do mise quản lý nên gọi thẳng.
- Tên project của Nx trong các lệnh của kế hoạch này là tên gợi nhớ. Tên thật lấy từ `mise exec -- pnpm nx show projects` (project Maven có dạng `dev.walletplatform:<artifactId>`, project Node lấy tên trong `package.json`); bản ghi đơn vị dán lệnh với tên thật. So sánh với nhánh chính dùng `origin/main` hoặc `NX_BASE`, không dùng `main` trần, vì bản checkout của CI không có nhánh đó.
- Chạy task Maven qua `pnpm nx` bằng tay trên Windows thì đặt `MAVEN_HOME` như dòng `MAVEN_HOME=` trong `scripts/check.sh` (CLAUDE.md, mục Lệnh); `check.sh` tự đặt biến này và dừng khi nó trống.
- Phiên bản chỉ ghi ở một nơi cho mỗi loại: công cụ dòng lệnh trong `mise.toml` và `mise.lock`; gói npm trong `package.json`, cài bằng `pnpm add -E <gói>@latest`; thư viện Java và plugin Maven trong `libs/java/platform-parent/pom.xml`; image container trong một file biến dùng chung của `deploy/` kèm digest; provider Terraform trong file khoá của Terraform.
- Trước khi dùng một công cụ, thư viện, cờ lệnh hay giá: tra tài liệu chính thức hoặc chạy `--help`, ghi nguồn và ngày tra vào trang quyết định hoặc bản ghi đơn vị. Không viết theo trí nhớ. Điều chưa xác nhận được thì ghi là chưa xác nhận.
- Nói một bước là đạt thì dán lệnh đã chạy và kết quả vào bản ghi đơn vị; đầu ra có số đo của máy thì tóm thành kết quả so với ngưỡng (mục "Số đo của máy" dưới đây). Chưa chạy thì ghi là chưa chạy.
- Dừng và báo (0027): bước kiểm tra không cho kết quả mong đợi, hoặc một bước của kế hoạch ghi "dừng và báo", thì agent làm task dừng, ghi kết quả thật và báo phiên điều phối. Phiên điều phối quyết trong phạm vi thiết kế, ghi quyết định, lý do và cái giá nếu sai vào bản ghi đơn vị (lựa chọn đáng kể thì thêm một trang quyết định `proposed`), rồi cho làm tiếp; bản ghi chặng liệt kê các quyết định này. Không nới hay bỏ một kiểm tra, không lặng lẽ đổi công cụ. Các việc mà thiết kế mục 10.3 buộc hỏi chủ dự án (chi vượt trần, bốn điều cấm của sản phẩm, tài khoản đứng tên chủ dự án, thứ ngoài dự án, viết lại lịch sử git, đổi bảo vệ nhánh) thì vẫn dừng và hỏi chủ dự án.
- Không giá trị nào viết cứng trong mã: tên miền, địa chỉ issuer, cổng, tên topic, giới hạn thời gian, số tiền mẫu đều là cấu hình hoặc dữ liệu mẫu.
- Mọi chuỗi người dùng nhìn thấy (giao diện, lỗi của API) có tiếng Việt và tiếng Anh. Lỗi của API theo một định dạng chung, có trường `code` ổn định; test trích mã lỗi, không trích câu chữ.
- Mọi thay đổi mã có test viết trước (test hỏng, rồi mới viết mã). Test tích hợp dùng PostgreSQL, Kafka, MongoDB, Keycloak thật trong container.
- Độ phủ test là một cổng chất lượng (thiết kế mục 10.1): mỗi project có mã chạy thật đo độ phủ trong `check.sh` và hỏng khi dưới ngưỡng. Công cụ đo và ngưỡng chọn bằng một trang quyết định ở Task 6 (Java) và áp cho TypeScript ở Task 13; ngưỡng không được hạ để qua kiểm tra.
- Test trích số tiêu chí của PRD trong tên hoặc nhãn, ví dụ `IT-16`.
- Bốn điều cấm của thiết kế mục 2.3: không tiền thật, không dữ liệu cá nhân thật, không mạo danh ngân hàng hay mạng chuyển mạch thật, mọi giao diện công khai ghi rõ là môi trường thử nghiệm.
- Không có bí mật trong repo. Mật khẩu, bí mật của client, khoá AWS nằm trong file bị git bỏ qua hoặc trong kho bí mật của cụm, sinh lúc chạy.
- Không file nào chứa thông tin về chủ dự án: tên, kinh nghiệm, mục tiêu cá nhân, lịch làm việc, cấu hình máy, tài khoản. Tên miền của dự án, mã tài khoản AWS và địa chỉ email nhận cảnh báo là giá trị cấu hình nằm ngoài repo.
- Một lát chạy trong khoảng 8 GB bộ nhớ (thiết kế mục 3). Task nào thêm container vào lát thì đo bằng `docker stats` và ghi mức dùng của từng container cùng tổng của lát.
- Ổ đĩa: task nào tải image mới thì đo chỗ trống của ổ chứa dữ liệu Docker trước và sau, và dừng nếu dưới ngưỡng của thiết kế mục 3. Agent không dọn, không chuyển dữ liệu Docker.
- Số đo của máy trong file được theo dõi (chủ dự án quyết ngày 2026-12-12, điều 9 của mục "Chủ dự án cần quyết" trong `changes/stage-0/stage-record.md`): bản ghi đơn vị ghi mức dùng của chính lát và kết quả so với ngưỡng (đạt hay không đạt, kèm hướng khi điều đó quan trọng cho một quyết định, ví dụ dưới ngưỡng). Không bao giờ ghi vào file được theo dõi: tổng bộ nhớ của máy, cột giới hạn bộ nhớ của `docker stats`, dung lượng hay chỗ trống của ổ đĩa, và đường dẫn thật của thư mục công cụ (dùng chỗ giữ như `<tools-dir>`). Số giờ mỗi tuần của chủ dự án chỉ được viết là quỹ giờ mỗi tuần có hạn, giữ ngoài repo. Số đo mà chủ dự án có thể cần thì báo cho chủ dự án ngoài repo. Bước nào trong kế hoạch ghi "đo bộ nhớ" hay "đo ổ đĩa" là ghi theo đúng điều này: bộ nhớ là cột mức dùng của `docker stats --no-stream` (hoặc `kubectl top`) cho từng container và tổng của lát; ổ đĩa là kết quả so với ngưỡng của thiết kế mục 3.
- Mọi đầu ra dán vào file được theo dõi phải được che trước: mã tài khoản AWS, ARN, tên miền của dự án, địa chỉ email, địa chỉ IP công khai, đường dẫn thư mục người dùng. Thay bằng chỗ giữ như `<account-id>`.
- AWS: chỉ dùng tài khoản IAM quyền hẹp do chủ dự án tạo; vùng `ap-southeast-1`; toàn bộ hoá đơn tháng không quá 20 USD, vượt thì dừng và hỏi chủ dự án; không tài nguyên nào chạy sau khi buổi dựng kết thúc ngoài các khoản thường trực đã liệt kê ở 0024; phiên điều phối báo chủ dự án trước khi buổi dựng đầu tiên bắt đầu, và báo thời gian cùng chi phí thực tế sau mỗi buổi, không chờ duyệt. Không hành động nào tạo tài nguyên trên AWS xảy ra trước khi hàng rào chi phí của Task 26 đã được áp.
- Thông điệp commit theo Conventional Commits, không có dòng `Co-Authored-By` hay `Claude-Session`; mô tả pull request không nhắc tới công cụ AI nào.
- Mỗi task là một đơn vị review: nhánh `stage-1/<NN>-<tên-ngắn>`, một pull request, một bản ghi `changes/stage-1/units/<NN>-<tên-ngắn>.md` từ mẫu. Agent làm task không tự merge. Phiên điều phối merge bằng merge commit khi vòng soát độc lập đạt và `check`, `gitleaks` qua trên commit mới nhất; khi đó task ở trạng thái "Đã xây và kiểm chứng" và task sau bắt đầu. `Owner result` và `Review hours` ghi "Chưa có" cho tới khi chủ dự án review chặng.
- Mỗi task cập nhật các trang tài liệu nó chạm tới, viết các trang kiến thức ghi ở dòng **Topics** của nó theo quy tắc ở thiết kế mục 9.2, chạy `mise exec -- pnpm docs:gen`, và `bash scripts/check.sh` thoát 0 trước khi commit.
- Lựa chọn đáng kể trong một task ghi thành trang quyết định theo mẫu MADR, lấy số tiếp theo chưa dùng, trạng thái `proposed`. Số 0025 dành cho trang của Task 1; số 0026 và 0027 đã dùng ở đơn vị 13 và 15 của chặng 0, nên trang mới tiếp theo bắt đầu từ 0028. Trang giữ `proposed` và việc xây đi theo nó; chỉ chủ dự án đổi trạng thái đó.

## Review Focus

Năm tình huống thiết kế không nêu rõ, dễ gây lỗi nhất khi dùng thật. Mỗi dòng có test ở task ghi trong ngoặc.

1. Hai lệnh chuyển chạy đồng thời trên cùng một ví, hoặc hai lệnh ngược chiều nhau (A sang B và B sang A cùng lúc). Mong đợi: không ví nào âm, tổng tiền của tenant không đổi, không lệnh nào treo vì khoá chéo. (Task 7)
2. Cùng một khoá chống trùng tới hai lần gần như đồng thời, trước khi lần đầu kịp ghi xong, kể cả khi số dư bằng đúng số tiền chuyển. Mong đợi: đúng một bộ bút toán; lần còn lại nhận kết quả của lần đầu, không nhận lỗi 500 hay 422. (Task 7, Task 8)
3. Sự kiện tới bên nghe hai lần, hoặc tiến trình chuyển tiếp outbox chết sau khi gửi mà chưa kịp đánh dấu đã gửi; Kafka không chạy lúc người dùng chuyển tiền. Mong đợi: lệnh chuyển vẫn thành công, sự kiện tới sau, người nhận thấy đúng một thông báo. (Task 10, Task 13)
4. Token hợp lệ của tenant khác, token của một issuer lạ, tên máy viết hoa hoặc kèm cổng, header `X-Forwarded-Host` do bên gọi tự đặt. Mong đợi: cổng chỉ tin tên máy do lớp biên đưa vào, so khớp không phân biệt hoa thường, và từ chối khi không khớp. (Task 12)
5. Số tiền ở biên: 0, số âm, số có phần thập phân, số vượt 2^53 − 1, số vượt 64 bit, chuỗi chữ, đơn vị tiền khác VND, thiếu trường; lệnh làm ví nhận vượt 2^53 − 1. Mong đợi: lỗi 400 (hoặc 422 `BALANCE_LIMIT_EXCEEDED` với ví nhận) với mã lỗi rõ, không có bút toán nào được ghi. (Task 7, Task 8)

Hai tình huống nữa có test nhưng không nằm trong năm dòng trên: token hết hạn giữa phiên làm việc trên giao diện (Task 16), và địa chỉ issuer nhìn từ trình duyệt khác địa chỉ nhìn từ container (Task 5).

---

## Cấu trúc file

```text
contracts/
  buf.yaml, buf.gen.yaml                    lint, breaking and code generation settings
  events/walletplatform/wallet/v1/transfer_completed.proto
  openapi/wallet-ledger-v1.yaml             public REST contract of the ledger
  openapi/notification-v1.yaml              public REST contract of notifications
  errors/error-codes.yaml                   error catalog: code, HTTP status, Vietnamese and English text
libs/java/contracts-events/                 Java classes generated from contracts/events
libs/ts/contracts-events/                   TypeScript generated from contracts/events
libs/java/platform-support/                 Java: tenant file loader, error catalog reader
libs/ts/platform-support/                   TypeScript: tenant file loader, error catalog reader
services/wallet-ledger/                     Spring Boot: accounts, postings, transfers, outbox
services/api-gateway/                       Spring Cloud Gateway: token check, tenant check, routes
services/notification/                      NestJS: Kafka listener, MongoDB store, REST read API
apps/wallet-web/                            Next.js: login, balance, transfer, notifications
apps/e2e/                                   Playwright scenarios against a running slice
deploy/package.json, deploy/test/           workspace package: realm, tenant file and chart tests
deploy/versions.env                         image tags and digests, one place
deploy/tenants/                             tenant file schema, tenants.local.yaml, sample-data.yaml
deploy/keycloak/realms/                     realm files without users: alpha (seeded), beta (tests only)
deploy/keycloak/themes/                     login theme with the test-environment notice
deploy/compose/                             Docker Compose files: infra, services, observability
deploy/observability/                       Alloy, Tempo, Loki, Prometheus, Grafana configuration and dashboards
deploy/helm/                                one chart per component, one chart for the slice, check-rendered.sh
deploy/k3d/                                 local cluster definition
deploy/.secrets/                            generated credentials per environment, ignored by git
infra/aws/iam/                              permission list, permissions boundary, check-policy.sh
infra/aws/guardrails/                       Terraform: budget, alerts, stop function
infra/aws/permanent/                        Terraform: Route 53 zone, ECR repositories with lifecycle rules
infra/aws/session/                          Terraform: network, EC2 with k3s, DNS record
infra/aws/check-plan.sh                     static checks on the Terraform plan output
scripts/slice.sh                            up, down, status, logs, disk-usage, prune for the daily slice
scripts/seed-identity.sh                    sample users, passwords and client secret in Keycloak
scripts/lib/secrets.sh                      adds missing generated credentials to one environment file
scripts/cluster.sh                          create, deploy, status, delete for the local k3d cluster
scripts/aws-session.sh                      up, status, push-images, deploy, smoke, down, leftovers
scripts/db-docs.sh                          ER diagram of the ledger schema with tbls, into docs/reference/
scripts/check-no-hardcoded-tenants.sh       fails when a tenant id, host or sample user id is in source
scripts/check-it-coverage.sh                fails when an IT number has no test or proof
changes/stage-1/units/                      one review-unit record per task
changes/stage-1/aws-sessions.md             one row per AWS session: date, duration, cost
```

`libs/java/build-smoke` bị xoá ở Task 6, khi service Java đầu tiên vào repo. `pnpm-workspace.yaml` thêm `services/*` và `libs/ts/*` ở Task 3 và `deploy` ở Task 5.

## Hợp đồng dùng chung giữa các task

Các tên dưới đây cố định cho cả chặng. Task nào tạo ra chúng thì ghi ở cột cuối.

| Thứ | Giá trị | Tạo ở |
| --- | --- | --- |
| Gói Java gốc | `dev.walletplatform.<service>`, ví dụ `dev.walletplatform.ledger` | Task 6 |
| Cấu hình tenant | file YAML, khoá gốc `walletplatform.tenants[]`; mỗi phần tử có `id`, `host`, `displayName`, `issuer` (so với `iss`, dùng cho trình duyệt), `issuerInternalUrl` (địa chỉ của cùng realm nhìn từ bên trong môi trường), `audience` (giá trị `aud` mà resource server đòi), `webClientId`. Lược đồ `deploy/tenants/tenants.schema.json`. Lát Compose dùng `deploy/tenants/tenants.local.yaml`; Helm dựng file cùng hình dạng từ `global.tenants[]`. Mọi tiến trình đọc file ở đường dẫn trong biến `WALLETPLATFORM_TENANTS_FILE` | Task 5 (file, lược đồ), Task 6 (trình đọc Java), Task 14 (trình đọc TypeScript), Task 23 (Helm) |
| Dữ liệu mẫu | `deploy/tenants/sample-data.yaml`: mỗi tenant có `tenantId` và `users[]` với `id` (UUID, nguồn duy nhất của `sub`), `username`, `email` (dưới `.test`), `displayName`, `walletNumber`, `openingBalance`. Sổ cái đọc file ở `WALLETPLATFORM_SAMPLE_DATA_FILE` và chỉ nạp các tenant ở `walletplatform.sample-data.tenants` khi `walletplatform.sample-data.enabled` là `true` | Task 5, Task 6 |
| Tenant mẫu | `alpha`; tên máy trên máy là `alpha.localhost` | Task 5 |
| Bí mật sinh lúc chạy | `deploy/compose/.env.local` (lát Compose), `deploy/.secrets/k3d.env`, `deploy/.secrets/aws.env`, đều bị git bỏ qua; mỗi file có `WALLET_WEB_CLIENT_SECRET` và `SAMPLE_PASSWORD_<USERNAME>` cho từng người dùng mẫu. Mỗi file có đúng một nơi sinh, và nơi đó thêm giá trị còn thiếu bằng hàm dùng chung `scripts/lib/secrets.sh`: `.env.local` do `slice.sh up` (Task 4 tạo file, Task 5 thêm hai loại giá trị trên), `k3d.env` do `cluster.sh deploy` (Task 24), `aws.env` do `aws-session.sh deploy` (Task 28). `bash scripts/seed-identity.sh <đích>` chỉ đọc file của đích và đặt các giá trị vào Keycloak, không ghi file; đích `local` do Task 5 viết, `k3d` do Task 24, `aws` do Task 28. Bộ chạy E2E đọc file ở `E2E_CREDENTIALS_FILE` (mặc định `deploy/compose/.env.local`) | Task 4, Task 5, Task 24, Task 28 |
| Cổng nhìn từ phía server của giao diện | địa chỉ nội bộ `WALLET_WEB_GATEWAY_URL`, header `Host` bằng `host` của tenant (điểm 19) | Task 16 |
| Điểm cuối chẩn đoán của cổng | `GET /internal/diagnostics/host` trả `{"host": "<Host cổng nhận>"}`; chỉ có khi `walletplatform.diagnostics.enabled` là `true` | Task 12 |
| Topic Kafka | `wallet.transfer-completed.v1` | Task 3 |
| Message | `walletplatform.wallet.v1.TransferCompleted` | Task 3 |
| Header của message | `event-type` (giá trị là tên đầy đủ của message, `walletplatform.wallet.v1.TransferCompleted`), `event-id` (bằng `event_id` trong message); `traceparent` (đúng một header, do instrumentation của bên phát đặt) | Task 10; `traceparent` ở Task 20 |
| Bên nghe Kafka của thông báo | nhóm bên nghe là cấu hình; đọc từ đầu topic khi nhóm chưa có offset (`earliest`); ghi nhận offset bằng tay sau khi lưu; số lần thử `NOTIFICATION_CONSUMER_MAX_ATTEMPTS` (mặc định 5), khoảng chờ `NOTIFICATION_CONSUMER_RETRY_BACKOFF_MS` (mặc định 1000) | Task 13 |
| REST của sổ cái | `GET /v1/wallets/me`, `POST /v1/transfers` | Task 3, Task 8 |
| REST của thông báo | `GET /v1/notifications` | Task 3, Task 14 |
| Định dạng lỗi | `application/problem+json`, có trường `code`; ngôn ngữ theo `Accept-Language`, mặc định `vi` | Task 9 |
| Danh mục mã lỗi | `contracts/errors/error-codes.yaml`, mỗi mục có `code`, `status`, `messages.vi`, `messages.en`; nguồn duy nhất cho sổ cái, cổng, thông báo và giao diện. Mã và mã trạng thái: `INVALID_AMOUNT` 400, `INVALID_CURRENCY` 400, `UNSUPPORTED_CURRENCY` 400, `INVALID_WALLET_NUMBER` 400, `INVALID_NOTE` 400, `MALFORMED_BODY` 400, `INVALID_LIMIT` 400, `IDEMPOTENCY_KEY_REQUIRED` 400, `IDEMPOTENCY_KEY_INVALID` 400, `UNAUTHENTICATED` 401, `TENANT_MISMATCH` 403, `WALLET_NOT_FOUND` 404, `UNKNOWN_TENANT_HOST` 404, `INSUFFICIENT_FUNDS` 422, `SAME_WALLET` 422, `IDEMPOTENCY_KEY_REUSED` 422, `BALANCE_LIMIT_EXCEEDED` 422, `INTERNAL_ERROR` 500, `UPSTREAM_UNAVAILABLE` 503, `DEPENDENCY_TIMEOUT` 503, `UPSTREAM_TIMEOUT` 504 | Task 9 (file, trình đọc Java), Task 14 (trình đọc TypeScript) |
| Giới hạn số tiền | `9007199254740991` (2^53 − 1) cho một lệnh và cho số dư của ví người dùng (0025 điểm 1); là giới hạn của kiểu số nên là hằng số trong mã, không phải cấu hình | Task 7 |

Message `TransferCompleted` có các trường, theo thứ tự số trường từ 1: `event_id` (string), `tenant_id` (string), `transfer_id` (string), `from_wallet_number` (string), `to_wallet_number` (string), `sender_subject` (string), `recipient_subject` (string), `amount` (int64), `currency` (string), `occurred_at` (`google.protobuf.Timestamp`). Khoá của message trên Kafka là `<tenant_id>:<to_wallet_number>`.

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

Script trong `spikes/localhost-names/` chạy một máy chủ HTTP thử ở một cổng trống rồi gọi `http://alpha.localhost:<cổng>/` bằng `curl` trong Git Bash, bằng Node (`fetch`) và bằng Java (`HttpClient`), in mỗi cách một dòng `ok` hoặc `fail`. Chạy nó trong Git Bash trên Windows, và trên Linux của CI bằng job tạm `localhost-names` thêm vào `.github/workflows/ci.yml` trên nhánh của task. Expected: sáu dòng `ok`; dán đầu ra của máy và liên kết lần chạy CI vào bản ghi. Nếu một cách in `fail`: không sửa file hosts của máy; ghi lại và dùng cách của công cụ đó để trỏ tên máy về địa chỉ loopback trong test (tra tài liệu), rồi nêu trong bản ghi. Sau khi có kết quả, gỡ job tạm và xoá `spikes/localhost-names/` trong cùng nhánh.

- [ ] **Step 4: Ghi quyết định của chủ dự án vào các trang đang `proposed`, nếu có**

Bước này không chờ chủ dự án. Trong các trang 0009, 0012, 0014, 0017 đến 0024 và 0026, trang nào chủ dự án đã quyết thì đổi `status` thành `accepted` hoặc `rejected` đúng như chủ dự án đã quyết, kèm ngày. Trang nào chủ dự án chưa quyết thì giữ `proposed`, liệt kê trong bản ghi, và việc xây đi theo nó. Trang đã bị bác: báo phiên điều phối để sửa các task ở bảng "Nếu chủ dự án bác" trước khi làm chúng.

- [ ] **Step 5: Viết trang 0025**

Mỗi điểm 1 đến 22 của mục "Lựa chọn của người viết kế hoạch" là một quyết định con, có ít nhất một phương án khác và lý do. Nguồn cho mỗi điểm là câu của thiết kế hoặc PRD mà nó lấp. Trạng thái `proposed`; chỉ chủ dự án đổi nó.

- [ ] **Step 6: Cập nhật PRD và trang tính năng, chỉ trỏ tới đề xuất**

Mỗi dòng của "Thiết kế chưa quyết" đã có đề xuất ở 0025 thì thêm câu "đề xuất ở 0025 điểm N, chờ chủ dự án nhận"; dòng đó chưa bị xoá. Trong PRD hiện nay, dòng của IT-03, IT-04, IT-11 có câu "thuộc mục Thiết kế chưa quyết", dòng của IT-01 trỏ tới "(mục Thiết kế chưa quyết)", dòng của IT-17 lấy điều kiện trước "như ở IT-11"; dòng của IT-15 và IT-16 không có câu nào như vậy, điểm chưa quyết của chúng chỉ nằm ở dòng "Lệnh gửi lại lần hai (IT-16) nhận lại kết quả gì; lệnh thiếu khoá chống trùng (IT-15) được xử lý thế nào" của mục "Thiết kế chưa quyết". IT-01, IT-03, IT-04, IT-11 giữ chỗ trỏ đó và thêm trỏ tới điểm tương ứng của 0025; dòng của IT-15, IT-16, IT-17 không đổi, vì dòng "Thiết kế chưa quyết" của chúng đã nhận câu trỏ ở trên; giá trị chưa được chép vào tiêu chí. Task 3 Step 1 chép giá trị đề xuất của 0025. Danh sách ô đánh dấu ở `internal-transfer/README.md` khớp PRD.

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
- Modify: `pom.xml` (thêm module), `pnpm-workspace.yaml` (thêm `libs/ts/*`, `services/*`), `mise.toml`, `scripts/check.sh`, `docs/how-to/run-checks.md`, `CLAUDE.md`, `docs/features/prd.md` và `docs/features/internal-transfer/README.md` (giá trị đề xuất của 0025)

**Interfaces:**

- Consumes: trang 0025 đã merge ở Task 1 (trạng thái `proposed` là đủ, 0027).
- Produces: lớp Java `dev.walletplatform.contracts.wallet.v1.TransferCompleted` trong artifact `dev.walletplatform:contracts-events` (project Nx `dev.walletplatform:contracts-events`); gói TypeScript `@wallet-platform/contracts-events` (project Nx cùng tên) xuất kiểu `TransferCompleted` và lược đồ của nó; hai file OpenAPI là nguồn cho test khớp hợp đồng ở Task 8 và Task 14.

- [ ] **Step 1: Chép giá trị của 0025 vào PRD, tra và khoá công cụ**

0025 phải có trên `main`. Đọc lại các dòng IT-01, IT-03, IT-04, IT-11, IT-15, IT-16, IT-17 của PRD trước khi sửa (Task 1 Step 6 ghi dòng nào có chỗ trỏ tới "Thiết kế chưa quyết"). IT-01, IT-03, IT-04, IT-11 bỏ chỗ trỏ đó và ghi giá trị của 0025 (kể cả chỗ chủ dự án đã sửa, nếu có), kèm "theo 0025 điểm N"; IT-17 chỉ sửa khi điều kiện trước của IT-11 đổi nghĩa; IT-15 và IT-16 không có câu để bỏ, nên thêm vào dòng của chúng một câu nêu cách xử lý của 0025 (lệnh thiếu khoá với IT-15, kết quả của lần gửi lại với IT-16); dòng tương ứng của "Thiết kế chưa quyết" trỏ tới 0025; `internal-transfer/README.md` khớp PRD.

Tra tài liệu buf (`buf lint`, `buf breaking`, `buf generate`, cách so với một nhánh git ở xa như `origin/main`), plugin sinh mã Java và TypeScript mà 0020 nêu (`@bufbuild/protobuf`), oasdiff (`breaking`, `--fail-on`, cách đọc bản gốc từ một commit), và lệnh của Nx liệt kê project bị ảnh hưởng so với một nhánh gốc. Thêm `buf` và `oasdiff` vào `mise.toml` nếu registry của mise có; không có thì ghi lại và dùng cách cài mà tài liệu công cụ nêu, khoá phiên bản.

- [ ] **Step 2: Viết file `.proto`**

Theo bảng "Hợp đồng dùng chung": gói `walletplatform.wallet.v1`, message `TransferCompleted`, mười trường với số trường 1 đến 10. Run: `mise exec -- buf lint contracts`. Expected: không có lỗi.

- [ ] **Step 3: Viết hai file OpenAPI**

`wallet-ledger-v1.yaml`: `GET /v1/wallets/me` trả `walletNumber`, `currency`, `balance`; `POST /v1/transfers` nhận header `Idempotency-Key` và thân gồm `toWalletNumber` (10 chữ số), `amount` (số nguyên từ 1 tới 9007199254740991), `currency`, `note` (tuỳ chọn, tối đa 140 ký tự), trả `transferId`, `status`, `amount`, `currency`, `fromWalletNumber`, `toWalletNumber`, `createdAt`; mọi câu trả lời lỗi theo lược đồ `Problem` có `type`, `title`, `status`, `detail`, `code`. Mã trạng thái theo bảng "Danh mục mã lỗi" của mục "Hợp đồng dùng chung". `notification-v1.yaml`: `GET /v1/notifications?limit=` (1 tới 100, mặc định 20) trả `items[]` với `id`, `type`, `amount`, `currency`, `fromWalletNumber`, `createdAt`. `balance` và `amount` khai `type: integer`, `format: int64`, `maximum: 9007199254740991`.

- [ ] **Step 4: Sinh mã**

Module Maven `libs/java/contracts-events` sinh lớp Java từ `contracts/events` trong pha build. Gói `libs/ts/contracts-events` sinh TypeScript bằng script `build`. Mã sinh không commit; thư mục sinh nằm trong `.gitignore`. Run: `mise exec -- mvn -q -pl libs/java/contracts-events -am verify` và `mise exec -- pnpm nx build @wallet-platform/contracts-events`. Expected: cả hai thoát 0. `mise exec -- pnpm nx show projects` liệt kê cả `dev.walletplatform:contracts-events` và `@wallet-platform/contracts-events`, hai tên khác nhau.

- [ ] **Step 5: Thêm ba bước vào `check.sh`**

`buf lint`; `buf breaking` so với bản ở nhánh gốc; `oasdiff breaking` giữa bản ở nhánh gốc và bản đang làm với `--fail-on ERR` như 0010 ghi. Nhánh gốc là `$NX_BASE` khi biến này có (CI), không thì `origin/main`; không dùng `main` trần. Khi file chưa có ở nhánh gốc (lần đầu), bước so sánh in rõ là bỏ qua vì chưa có bản gốc, không báo đạt im lặng.

- [ ] **Step 6: Chứng minh kiểm tra bắt được thay đổi phá vỡ (Proof IT-20)**

Trên một nhánh thử, sau khi Step 2 đã ở `origin/main` của nhánh thử (đẩy nhánh thử lên rồi so với nó bằng `NX_BASE`): xoá trường `amount` mà không thêm `reserved`. Expected: `buf breaking` thoát khác 0 và nêu trường. Rồi thêm `reserved` cho số trường và tên của `amount`, chạy lại, và ghi đúng điều `buf breaking` báo với nhóm luật `FILE` của 0010 (thoát 0 hay khác 0, nêu luật nào); bước này không kết luận trước. Xoá `toWalletNumber` khỏi thân của `POST /v1/transfers`. Expected: oasdiff thoát khác 0. Dán kết quả vào bản ghi dưới tiêu đề `### Proof IT-20`; không merge nhánh thử.

- [ ] **Step 7: Khai báo đầu vào cho Nx**

File dưới `contracts/` là đầu vào của các project dùng chúng, để sửa hợp đồng làm build và test lại mọi bên dùng (thiết kế mục 7.3.1). Chứng minh: commit chỉ sửa `.proto` thì lệnh liệt kê project bị ảnh hưởng của Nx, so với `origin/main` (lệnh và cờ tra ở Step 1), liệt kê cả `dev.walletplatform:contracts-events` và `@wallet-platform/contracts-events`.

- [ ] **Step 8: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add event and REST contracts with compatibility checks"
```

### Task 4: Lát hạ tầng trên máy bằng một lệnh

**Files:**

- Create: `deploy/versions.env`, `deploy/compose/infra.yaml`, `scripts/slice.sh`, `docs/how-to/run-the-slice.md`, `changes/stage-1/units/04-local-slice.md`
- Modify: `.gitignore`, `CLAUDE.md`, `docs/how-to/run-checks.md`

**Interfaces:**

- Produces: `bash scripts/slice.sh up|down|status|logs [<tên>]` (Task 6 thêm `up --all`, Task 20 thêm `--obs`, Task 24 thêm `disk-usage` và `prune`). `up` thoát 0 khi mọi container báo khoẻ; `status` in mỗi container một dòng kèm trạng thái khoẻ; `down` dừng và giữ dữ liệu; `down --volumes` xoá dữ liệu của lát. File `deploy/compose/.env.local` (bị git bỏ qua) chứa mật khẩu sinh ngẫu nhiên ở lần `up` đầu. Cổng của từng thứ là biến trong `deploy/versions.env` hoặc `.env.local`, có mặc định.

- [ ] **Step 1: Tra image và cách chạy**

Tra trang chính thức của PostgreSQL, Apache Kafka (chế độ không cần ZooKeeper), Keycloak (chạy bằng container, biến môi trường về tên máy, cách nhập realm khi khởi động), MongoDB: tên image chính thức, phiên bản đang được hỗ trợ, cách kiểm khoẻ. Ghi tag và digest vào `deploy/versions.env`.

- [ ] **Step 2: Đo ổ đĩa trước khi tải**

Ghi kết quả so với ngưỡng. Dưới ngưỡng thì dừng.

- [ ] **Step 3: Viết `infra.yaml` và `slice.sh`**

Bốn dịch vụ với kiểm khoẻ; dữ liệu ở volume có tên bắt đầu bằng `wallet-platform-`; không dịch vụ nào mở cổng ra ngoài địa chỉ loopback. `slice.sh` kiểm Docker chạy được, sinh `.env.local` nếu chưa có, và chờ khoẻ có giới hạn thời gian.

- [ ] **Step 4: Kiểm**

Run: `bash scripts/slice.sh up && bash scripts/slice.sh status`
Expected: bốn dòng, đều khoẻ. Run lại `up`. Expected: không tạo lại gì, thoát 0. Run: `bash scripts/slice.sh down --volumes` rồi `docker volume ls`. Expected: không còn volume nào có tiền tố `wallet-platform-`.

- [ ] **Step 5: Kiểm lỗi**

Tắt Docker rồi chạy `up`. Expected: thoát 1 với thông báo rõ. Chiếm sẵn cổng của PostgreSQL rồi chạy `up`. Expected: thoát khác 0 và nêu cổng.

- [ ] **Step 6: Đo bộ nhớ và ổ đĩa**

Khi lát rỗi, ghi cột mức dùng bộ nhớ của `docker stats --no-stream` cho từng container và tổng của lát; ghi kết quả so với ngưỡng ổ đĩa sau khi tải (mục "Số đo của máy" của Global Constraints).

- [ ] **Step 7: Tài liệu, kiểm, commit**

`run-the-slice.md` ghi ngày gần nhất lệnh chạy thành công (thiết kế mục 7.1).

```bash
git commit -m "feat: add local infrastructure slice started by one command"
```

### Task 5: Realm Keycloak cho tenant, bằng file

**Topics:** `identity-security/keycloak`

**Files:**

- Create: `deploy/keycloak/realms/alpha-realm.json`, `deploy/keycloak/realms/beta-realm.json` (không chứa người dùng, mật khẩu hay bí mật), `deploy/keycloak/themes/wallet-platform/` (theme trang đăng nhập có dòng môi trường thử nghiệm ở hai ngôn ngữ), `deploy/tenants/tenants.schema.json`, `deploy/tenants/tenants.local.yaml`, `deploy/tenants/sample-data.yaml`, `scripts/seed-identity.sh`, `scripts/lib/secrets.sh`, `deploy/package.json` (gói workspace `@wallet-platform/deploy` có target `lint`, `typecheck`, `test`), `deploy/test/realm-isolation.test.ts`, `deploy/test/tenants-files.test.ts`, `changes/stage-1/units/05-keycloak-realms.md`
- Modify: `pnpm-workspace.yaml` (thêm `deploy`), `deploy/compose/infra.yaml`, `scripts/slice.sh`, `.gitignore` (`deploy/.secrets/`), `mise.toml` (công cụ đọc YAML cho script), `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: `deploy/compose/.env.local` và `slice.sh` của Task 4.
- Produces: realm `alpha` với client bảo mật `wallet-web`, tự đăng ký tắt, theme `wallet-platform` cho trang đăng nhập; realm `beta` chỉ được nạp trong test. `deploy/tenants/tenants.schema.json` và `deploy/tenants/tenants.local.yaml` theo dòng "Cấu hình tenant" của bảng "Hợp đồng dùng chung"; `deploy/tenants/sample-data.yaml` theo dòng "Dữ liệu mẫu" (người dùng `an`, `binh` của `alpha`; một người dùng của `beta` cùng địa chỉ email với `an`). `bash scripts/seed-identity.sh local` theo dòng "Bí mật sinh lúc chạy" (Task 24 thêm đích `k3d`, Task 28 thêm đích `aws`): đọc `sample-data.yaml` và file bí mật của đích, tạo người dùng của các tenant đang nạp với đúng `id`, đặt mật khẩu và bí mật của client, in nơi đọc chúng mà không in giá trị, không ghi file bí mật, chạy lại không đổi gì. `scripts/lib/secrets.sh`: hàm thêm vào một file bí mật những giá trị còn thiếu (`WALLET_WEB_CLIENT_SECRET`, `SAMPLE_PASSWORD_<USERNAME>` theo `sample-data.yaml`), sinh ngẫu nhiên, giữ nguyên giá trị đã có; `slice.sh up` gọi nó cho `.env.local`, Task 24 và 28 gọi nó cho file của mình. Token truy cập có `iss` bằng `issuer`, `sub` bằng `id` của người dùng trong `sample-data.yaml`, `aud` chứa `audience` của tenant. Project Nx `@wallet-platform/deploy` mà `check.sh` chạy test.

- [ ] **Step 1: Tra tài liệu Keycloak**

Tra và ghi nguồn cho từng câu:

- Định dạng file realm và cách nhập lúc khởi động.
- Giao diện quản trị của Keycloak (Admin REST API hoặc công cụ dòng lệnh quản trị) có nhận `id` cho trước khi tạo người dùng không. Nhận: `seed-identity.sh` tạo người dùng với `id` đó. Không nhận: tra cách nhập từng phần (partial import) có giữ `id` không; giữ thì `seed-identity.sh` dựng file nhập từng phần từ `sample-data.yaml` vào thư mục bị git bỏ qua rồi nhập. Không cách nào giữ `id`: dừng và báo.
- Cách đặt mật khẩu và bí mật của client sau khi nhập mà không ghi chúng vào file realm.
- Cấu hình tên máy để `issuer` trong cấu hình OIDC và trong token là địa chỉ công khai, kể cả khi service gọi Keycloak qua `issuerInternalUrl`.
- Cách thêm audience vào token.
- Thuộc tính realm tắt tự đăng ký, và đường dẫn trang đăng ký mà trang đăng nhập trỏ tới khi tự đăng ký bật.
- Cách viết theme trang đăng nhập kế thừa theme mặc định để thêm một dòng thông báo, và cách theme có câu chữ theo hai ngôn ngữ (chọn ngôn ngữ bằng tham số nào của trang đăng nhập).
- Đường dẫn của trang quản trị và của realm `master`; cách tách trang quản trị sang tên máy hoặc cổng khác (Task 23, 28 dùng câu trả lời này để không mở chúng ra Internet).
- Công cụ dòng lệnh đọc YAML cho `seed-identity.sh` (ví dụ `yq`): có trong registry của mise không; không có thì ghi lại và dùng cách cài mà tài liệu công cụ nêu, khoá phiên bản.
- Testcontainers cho Node với Keycloak, và cách bộ chạy test của workspace (Vitest, như `tools/docs-tools`) chạy test dài.

- [ ] **Step 2: Viết test (hỏng trước)**

`deploy/test/realm-isolation.test.ts`, Keycloak thật trong container, nạp `alpha` và `beta` rồi chạy `seed-identity.sh` với cả hai tenant:

- `realmsIsolateUsersWithTheSameEmail`: ba khẳng định của 0018 mục Confirmation, điểm đầu: mỗi realm một người dùng cùng địa chỉ email; Admin API trả hai người dùng khác `id`; đăng nhập ở `alpha` bằng mật khẩu của người dùng `beta` thất bại.
- `sampleUsersComeFromSampleDataFile_IT01`: token của `an` có `iss` bằng `issuer` của `alpha` trong `tenants.local.yaml`, `sub` bằng `id` của `an` trong `sample-data.yaml`, `aud` chứa `audience` của `alpha`.
- `realmsDoNotAllowSelfRegistration_IT08`: biểu diễn realm của `alpha` và `beta` qua Admin API có thuộc tính tắt tự đăng ký (tên tra ở Step 1) bằng `false`; HTML trang đăng nhập của `alpha` không chứa đường dẫn trang đăng ký.
- `loginPageShowsTestEnvironmentNotice_IT07`: HTML trang đăng nhập của `alpha` chứa câu thông báo môi trường thử nghiệm tiếng Việt khi chọn `vi` và câu tiếng Anh khi chọn `en`; câu lấy từ file thông điệp của theme, test không chép câu.
- `seedIdentityIsIdempotent`: chạy `seed-identity.sh` hai lần; lần hai thoát 0, số người dùng và `id` không đổi.

`deploy/test/tenants-files.test.ts`:

- `everyTenantsFileMatchesSchema`: mọi file `deploy/tenants/tenants*.yaml` hợp lệ theo `tenants.schema.json`; một file thiếu `issuerInternalUrl` bị lược đồ từ chối.
- `sampleDataTenantsExistInTenantsFile`: mỗi `tenantId` trong `sample-data.yaml` mà lát nạp (`alpha`) có trong `tenants.local.yaml`.

- [ ] **Step 3: Viết file realm, theme, `seed-identity.sh` và nối vào lát**

File realm không chứa người dùng, mật khẩu hay bí mật. `slice.sh up` gọi hàm của `scripts/lib/secrets.sh` cho `.env.local` trước khi bật container, rồi chạy `seed-identity.sh local` sau khi Keycloak khoẻ. Thêm `deploy` vào `pnpm-workspace.yaml`.

- [ ] **Step 4: Kiểm issuer từ hai phía**

Lấy cấu hình OIDC của realm `alpha` ở `issuer` từ máy chủ (ngoài container) và ở `issuerInternalUrl` từ một container trong mạng của lát. Expected: giá trị `issuer` của hai lần giống nhau từng ký tự và bằng `issuer` trong `tenants.local.yaml`. Khác nhau: sửa cấu hình tên máy theo tài liệu, không nới kiểm tra issuer ở resource server.

- [ ] **Step 5: Chạy test trong `check.sh`, quét bí mật, commit**

Run: `mise exec -- pnpm nx show projects` rồi `bash scripts/check.sh`. Expected: danh sách project có `@wallet-platform/deploy`; đầu ra của `check.sh` có dòng chạy target `test` của project đó, các test ở Step 2 đạt, và thoát 0 (0018 mục Confirmation: test nằm trong CI). Run: `mise exec -- gitleaks dir deploy` (tra lệnh con đúng của phiên bản đang khoá trước khi chạy). Expected: không có phát hiện.

```bash
git commit -m "feat: add keycloak realms for the seeded tenant and the test tenant"
```

### Task 6: Service ví và sổ cái: khung, lược đồ, dữ liệu mẫu

**Topics:** `data/postgresql`, `backend-java/java-spring-boot`, `testing/integration-testing`

**Files:**

- Create: `services/wallet-ledger/pom.xml`, `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/LedgerApplication.java`, `services/wallet-ledger/src/main/resources/db/migration/V1__ledger_schema.sql`, `V2__append_only_guards.sql`, `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/sampledata/` (migration dữ liệu mẫu viết bằng Java, chỉ chạy khi bật bằng cấu hình), `libs/java/platform-support/` (`pom.xml`, `dev.walletplatform.support.tenants.TenantDirectory`, `TenantConfig`, test), các lớp test dưới `services/wallet-ledger/src/test/java/dev/walletplatform/ledger/schema/`, `services/wallet-ledger/Dockerfile` (tối thiểu), `deploy/compose/services.yaml`, `scripts/check-no-hardcoded-tenants.sh`, `docs/architecture/09-decisions/00NN-test-coverage-gate.md`, `changes/stage-1/units/06-ledger-schema.md`
- Delete: `libs/java/build-smoke/`
- Modify: `pom.xml`, `libs/java/platform-parent/pom.xml` (phiên bản thư viện mới, plugin đo độ phủ), `scripts/check.sh`, `scripts/slice.sh` (thêm `up --all`), `deploy/versions.env` (image nền cho Java), `docs/how-to/run-checks.md`, `docs/how-to/run-the-slice.md`, `docs/features/wallet-ledger/feature.yaml` (`status: in-progress`), `CLAUDE.md` (bản đồ thư mục)

**Interfaces:**

- Consumes: `tenants.local.yaml`, `sample-data.yaml` của Task 5.
- Produces: các bảng, mọi bảng có `tenant_id`:
  - `account(id, tenant_id, type, owner_subject, wallet_number, currency, allow_negative, created_at)`, duy nhất `(tenant_id, wallet_number)` và `(tenant_id, owner_subject)` cho ví người dùng;
  - `ledger_transaction(id, tenant_id, kind, initiator_subject, idempotency_key, request_hash, reverses_transaction_id, created_at)`, `kind` thuộc `OPENING`, `TRANSFER`, `REVERSAL`, duy nhất `(tenant_id, initiator_subject, idempotency_key)`;
  - `ledger_entry(id, tenant_id, transaction_id, account_id, direction, amount, created_at)`, `direction` thuộc `DEBIT`, `CREDIT`, `amount > 0`, `amount` kiểu số nguyên 64 bit;
  - `account_balance(account_id, tenant_id, balance, updated_at)`, `balance` kiểu số nguyên 64 bit;
  - `outbox_event(id, seq, tenant_id, event_type, message_key, payload, trace_parent, created_at, published_at)`; `seq` là số nguyên 64 bit tăng dần gán lúc chèn, `trace_parent` để trống được.
- Produces: `TenantDirectory.load(Path file)`; `Optional<TenantConfig> TenantDirectory.byHost(String host)` (so không phân biệt hoa thường, bỏ phần cổng); `Optional<TenantConfig> TenantDirectory.byIssuer(String issuer)`; `TenantConfig(String id, String host, String displayName, String issuer, String issuerInternalUrl, String audience, String webClientId)`; tất cả trong artifact `dev.walletplatform:platform-support`. Sổ cái đọc file ở `WALLETPLATFORM_TENANTS_FILE`.
- Produces: điểm kiểm khoẻ của Spring Boot Actuator; `bash scripts/slice.sh up --all` dựng jar và đầu ra build của các service, rồi bật hạ tầng và mọi service đã có mục trong `deploy/compose/services.yaml` (Task 12, 13, 16 thêm mục của mình); bước đo độ phủ của Java trong `check.sh`; bước `check-no-hardcoded-tenants.sh` trong `check.sh`.

- [ ] **Step 1: Tra và khoá thư viện**

Tra phiên bản và cách dùng với Spring Boot đang khoá ở POM cha, ghi nguồn, khoá phiên bản ở POM cha:

- Flyway, driver PostgreSQL, Testcontainers (PostgreSQL), cách Spring Boot nối container test vào cấu hình.
- Flyway có chạy migration viết bằng Java không, quy ước tên lớp, và cách chỉ chạy nó khi một cấu hình bật. Chạy được: dữ liệu mẫu nạp bằng migration Java đọc `sample-data.yaml` ở `WALLETPLATFORM_SAMPLE_DATA_FILE`. Không chạy được: dừng và báo (lựa chọn 21).
- Lịch sử migration của Flyway làm gì khi cờ đổi trên một cơ sở dữ liệu đã có, mỗi câu trả lời kèm hành động:
  - Cờ tắt sau khi migration dữ liệu mẫu đã chạy: Flyway có báo lỗi kiểm (validate) vì một migration đã áp không còn được tìm thấy không. Có: migration dữ liệu mẫu luôn được nạp và tự không làm gì khi cờ tắt, thay vì bị loại khỏi danh sách migration; ghi cách đã chọn. Không: ghi lại, dữ liệu đã nạp ở lại.
  - Cờ bật khi lịch sử đã có migration số cao hơn: Flyway báo lỗi, lặng lẽ bỏ qua, hay chạy migration số thấp hơn. Báo lỗi: giữ lỗi đó và ghi cách tạo lại cơ sở dữ liệu (`slice.sh down --volumes`) vào `docs/how-to/run-the-slice.md`. Lặng lẽ bỏ qua: ứng dụng tự kiểm lúc khởi động (cờ bật mà lịch sử không có migration dữ liệu mẫu) và dừng với thông báo nêu cách tạo lại. Chạy: ghi lại, test ở Step 2 khẳng định kết quả.
  - Sửa `sample-data.yaml` sau khi đã nạp: Flyway có chạy lại migration Java không (migration Java có checksum không). Không: ghi vào `run-the-slice.md` rằng đổi dữ liệu mẫu cần cơ sở dữ liệu mới. Có: dừng và báo, vì nạp lần hai mở thêm giao dịch `OPENING`.
- Thư viện đọc YAML đã có trong Spring Boot, để `TenantDirectory` và migration dữ liệu mẫu đọc file theo đường dẫn.
- Công cụ đo độ phủ test cho Maven và cách đặt ngưỡng làm build hỏng; công cụ tương ứng cho dự án TypeScript dùng Vitest (Task 13 áp). Viết trang quyết định `00NN-test-coverage-gate.md`: công cụ, ngưỡng theo dòng và theo nhánh, phạm vi (mã chạy thật, không tính mã sinh), và lý do; ngưỡng không được hạ để qua kiểm tra.
- Image nền chính thức cho Java dùng trong Dockerfile tối thiểu; ghi tag và digest vào `deploy/versions.env`.

- [ ] **Step 2: Viết test (hỏng trước)**

Lược đồ, PostgreSQL thật trong container:

- `migrationsApplyOnEmptyDatabase`: Flyway chạy hết trên PostgreSQL trong container.
- `ledgerEntryCannotBeUpdatedOrDeleted_IT18`: `UPDATE` và `DELETE` trên `ledger_entry` và `ledger_transaction` bằng tài khoản của ứng dụng đều bị cơ sở dữ liệu từ chối.
- `ledgerTriggersRejectChangesForMigrationAccount_IT18`: lớp trigger kiểm riêng: kết nối bằng tài khoản chạy migration (có quyền `UPDATE`, `DELETE` trên bảng); `UPDATE` và `DELETE` trên hai bảng vẫn bị từ chối, và lỗi là lỗi do trigger nêu (thông điệp của trigger có tên bảng).
- `entryAmountMustBePositive`: chèn `amount` bằng 0 hoặc âm bị từ chối.
- `uniqueKeysIncludeTenant_IT17`: cùng `wallet_number` và cùng `idempotency_key` ở hai tenant chèn được; trùng trong một tenant bị từ chối.
- `outboxSeqIncreasesWithInsertOrder`: ba hàng chèn lần lượt có `seq` tăng ngặt.
- `sampleDataOpensWalletsByDoubleEntry_IT01`: sau migration dữ liệu mẫu với `walletplatform.sample-data.tenants=alpha`, tenant `alpha` có hai ví với `owner_subject` bằng `id` trong `deploy/tenants/sample-data.yaml`; mỗi ví có một giao dịch `OPENING`; tổng nợ bằng tổng có; số dư bằng `openingBalance` trong file; tài khoản `SYSTEM_TEST_FUNDS` âm đúng bằng tổng hai số dư; không có hàng nào của `beta`.
- `sampleDataIsOffByDefault`: không bật cấu hình thì không có hàng nào trong `account`.
- `sampleDataFlagChangeOnExistingDatabase`: trên cùng một cơ sở dữ liệu, migrate với cờ tắt, rồi khởi động lại với cờ bật, rồi tắt lại. Khẳng định đúng hành động đã chọn ở Step 1 cho từng lần đổi; không lần nào để lại một nửa dữ liệu mẫu hay nạp dữ liệu mẫu hai lần.

`sampleDataIsOffByDefault` và `sampleDataOpensWalletsByDoubleEntry_IT01` mỗi test dùng một cơ sở dữ liệu mới (container hoặc database riêng), vì lịch sử Flyway của test này đổi kết quả của test kia.

`platform-support`:

- `loadsEveryFieldOfTheTenantsFile`: đọc `deploy/tenants/tenants.local.yaml`, mọi trường của dòng "Cấu hình tenant" có giá trị.
- `byHostIgnoresCaseAndPort`: `ALPHA.localhost:8080` ra `alpha`; `unknown.localhost` ra rỗng.
- `startupFailsOnMissingOrInvalidTenantsFile`: thiếu file hoặc thiếu `issuer` thì `load` ném lỗi nêu đường dẫn và trường.

- [ ] **Step 3: Viết migration, `TenantDirectory` và khung ứng dụng**

Chặn sửa, xoá bằng hai lớp: quyền của tài khoản ứng dụng (không có `UPDATE`, `DELETE` trên hai bảng sổ cái) và trigger từ chối. Migration chạy bằng một tài khoản khác tài khoản ứng dụng. Giá trị dữ liệu mẫu chỉ đọc từ `sample-data.yaml`, không lặp lại trong mã hay SQL.

- [ ] **Step 4: Chạy test và đo độ phủ**

Run: `mise exec -- mvn -q -pl services/wallet-ledger,libs/java/platform-support -am verify`
Expected: mọi test ở Step 2 đạt; độ phủ của hai project không dưới ngưỡng của trang `00NN-test-coverage-gate.md`.

- [ ] **Step 5: Thêm hai bước vào `check.sh` và chứng minh chúng chặn được**

Bước "coverage: java" chạy đo độ phủ của mọi project Java và hỏng khi dưới ngưỡng. Bước "source: no hard-coded tenant" chạy `scripts/check-no-hardcoded-tenants.sh`: script lấy `id`, `host` của mọi tenant trong `deploy/tenants/*.yaml` và `id`, `walletNumber` của mọi người dùng trong `sample-data.yaml`, tìm chúng trong mã chạy thật (`services/*/src/main/`, `libs/*/*/src/main/`, và `src/` của project Node trừ file `*.spec.ts`, `*.test.ts`), so khớp nguyên từ (ranh giới từ ở hai bên) hoặc đúng nguyên một chuỗi literal, không khớp một phần của từ dài hơn (`alpha` không khớp `alphabet`), in `file:dòng` của mỗi lần gặp và thoát 1 khi có. Chứng minh trên nhánh thử: thêm một lớp không có test vào `wallet-ledger` đủ để độ phủ xuống dưới ngưỡng, chạy `bash scripts/check.sh`. Expected: thoát khác 0 ở bước "coverage: java". Thêm chuỗi `"alpha"` vào `LedgerApplication.java`, chạy lại. Expected: thoát 1 ở bước "source: no hard-coded tenant" và nêu `LedgerApplication.java`. Thay chuỗi đó bằng một tên chứa `alpha` như một phần của từ dài hơn (`alphabet`), chạy lại. Expected: bước đó qua. Dán cả ba kết quả vào bản ghi dưới tiêu đề `### Proof IT-01`; hoàn nguyên.

- [ ] **Step 6: Xoá `build-smoke`, nối vào lát**

Trước tiên: luật `unix-home-path` của `scripts/check-public-safety.sh` chặn mọi đường dẫn thư mục home viết nguyên văn, kể cả thư mục home của tài khoản mà image container tạo sẵn (0026). Hoặc Dockerfile và file Compose của task này không viết nguyên văn đường dẫn nào như vậy (ví dụ thư mục làm việc nằm ngoài thư mục home), hoặc task mở rộng luật theo trang quyết định 0026, kèm tự kiểm chứng minh mọi ca phải bị chặn của script vẫn bị chặn, kể cả các dạng `..`. Không làm được cách nào: dừng và báo.

Dockerfile tối thiểu chạy jar do Maven dựng trên image nền của Step 1 (Task 22 chọn cách dựng cuối cùng). `deploy/compose/services.yaml` có mục `wallet-ledger` với `WALLETPLATFORM_TENANTS_FILE` và `WALLETPLATFORM_SAMPLE_DATA_FILE` trỏ tới file của `deploy/tenants/` gắn vào container, `walletplatform.sample-data.enabled=true`, `walletplatform.sample-data.tenants=alpha`. `slice.sh up --all` dựng jar bằng `mise exec -- mvn` (và, từ Task 13, đầu ra build của mỗi project Node có mục trong `services.yaml` bằng `mise exec -- pnpm nx build`) trước khi gọi `docker compose`, và dừng nếu bước dựng hỏng. Run: `bash scripts/slice.sh up --all && bash scripts/slice.sh status`. Expected: `wallet-ledger` khoẻ; hai ví của `alpha` có số dư mẫu (truy vấn ghi trong bản ghi). Run: `bash scripts/check.sh`. Expected: thoát 0 sau khi xoá module tạm; `mise exec -- pnpm nx show projects` có `dev.walletplatform:wallet-ledger` và `dev.walletplatform:platform-support`.

- [ ] **Step 7: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add wallet-ledger service with append-only ledger schema"
```

### Task 7: Ghi bút toán kép và các bất biến

**Topics:** `data/acid-transactions`, `testing/unit-testing`, `fintech/e-wallet`

**Files:**

- Create: `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/posting/` (`LedgerPostingService`, `PostingRequest`, `PostingLine`, `PostedTransaction`, các ngoại lệ miền), test dưới `src/test/java/dev/walletplatform/ledger/posting/`, `changes/stage-1/units/07-ledger-posting.md`

**Interfaces:**

- Consumes: các bảng của Task 6.
- Produces:
  - `PostedTransaction LedgerPostingService.post(PostingRequest request)`: chạy trong một giao dịch cơ sở dữ liệu do bên gọi mở hoặc tự mở;
  - `PostingRequest(String tenantId, TransactionKind kind, String initiatorSubject, String idempotencyKey, String requestHash, UUID reversesTransactionId, List<PostingLine> lines)`;
  - `PostingLine(UUID accountId, Direction direction, long amount)`;
  - `PostedTransaction(UUID transactionId, Instant createdAt)`;
  - ngoại lệ `UnbalancedPostingException`, `InsufficientFundsException`, `BalanceLimitExceededException`, `AccountNotFoundException`, `DuplicateIdempotencyKeyException` (khoá `(tenantId, initiatorSubject, idempotencyKey)` đã có giao dịch; ném trước khi kiểm số dư);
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
- `reverseWritesMirrorEntries_IT18`: giao dịch đảo có `kind` là `REVERSAL`, trỏ tới giao dịch gốc, các dòng đổi chiều; đảo hai lần cùng một giao dịch bị từ chối.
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

- Create: `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/transfer/` (`TransferService`, `TransferCommand`, `TransferResult`, `TransferController`, `WalletController`), test dưới `src/test/java/dev/walletplatform/ledger/transfer/`, `changes/stage-1/units/08-transfer-api.md`

**Interfaces:**

- Consumes: `LedgerPostingService.post` của Task 7; `wallet-ledger-v1.yaml` của Task 3.
- Produces:
  - `TransferResult TransferService.transfer(TransferCommand command)`;
  - `TransferCommand(String tenantId, String initiatorSubject, String idempotencyKey, String toWalletNumber, long amount, String currency, String note)`;
  - `TransferResult(UUID transferId, boolean replayed, String fromWalletNumber, String toWalletNumber, long amount, String currency, Instant createdAt)`;
  - `POST /v1/transfers` và `GET /v1/wallets/me` đúng như file OpenAPI. Ở task này tenant và người gọi lấy từ một lớp `CallerContext` mà test tự đặt; Task 9 nối nó với token.
  - Giới hạn thời gian của lời gọi tới PostgreSQL là cấu hình `walletplatform.database.statement-timeout` (mặc định 2 giây); quá hạn thì trả 503 `DEPENDENCY_TIMEOUT`.

- [ ] **Step 1: Tra tài liệu**

Tra và ghi nguồn: cách đặt giới hạn thời gian cho câu lệnh và cho việc chờ khoá của PostgreSQL qua cấu hình nguồn dữ liệu của Spring Boot; công cụ mà Testcontainers đề xuất để chèn độ trễ giữa service và một phụ thuộc chạy trong container (dùng ở test này và ở Task 9, 10, 12, 13, 14); thư viện kiểm câu trả lời theo OpenAPI cho Java.

- [ ] **Step 2: Viết test của service (hỏng trước)**

- `transferMovesMoney_IT04`: An có 1.000.000, chuyển 150.000 cho Bình: số dư 850.000 và 350.000; một giao dịch `TRANSFER` với hai dòng.
- `sameKeySameBodyIsReplayed_IT16`: gọi hai lần cùng khoá: lần hai có `replayed` là `true`, cùng `transferId`; sổ cái có một giao dịch; An bị trừ một lần.
- `sameKeyDifferentBodyIsRejected`: mã lỗi `IDEMPOTENCY_KEY_REUSED`, không ghi gì.
- `sameKeyInTwoTenantsIsTwoTransfers_IT17`.
- `concurrentSameKeyWritesOnce` (Review Focus 2): ví gửi có 1.000.000; 10 luồng cùng khoá, cùng nội dung, số tiền 150.000: đúng một giao dịch; cả 10 lời gọi trả cùng `transferId`, không lời gọi nào ném lỗi không được xử lý.
- `concurrentSameKeyWritesOnceWhenBalanceEqualsAmount_IT16` (Review Focus 2): ví gửi có đúng 150.000; 10 luồng cùng khoá, cùng nội dung, số tiền 150.000. Khẳng định: cả 10 lời gọi trả cùng `transferId`; không lời gọi nào nhận `INSUFFICIENT_FUNDS`; sổ cái có đúng một giao dịch `TRANSFER`; số dư cuối của ví gửi bằng 0.
- `recipientInOtherTenantIsNotFound_IT11`: `WALLET_NOT_FOUND`, sổ cái của cả hai tenant không đổi.
- `transferToOwnWalletIsRejected`: `SAME_WALLET`.
- `insufficientFundsWritesNothing_IT12`: `INSUFFICIENT_FUNDS`.
- `recipientBalanceLimitIsEnforced`: ví nhận có `9007199254740891`, chuyển 101: `BALANCE_LIMIT_EXCEEDED`, không ghi gì; chuyển 100: thành công, ví nhận có `9007199254740991`.

- [ ] **Step 3: Viết test của lớp HTTP (hỏng trước)**

- `returns201ThenReplays200WithHeader_IT15_IT16`.
- `missingIdempotencyKeyIs400_IT15`: 400 `IDEMPOTENCY_KEY_REQUIRED`; `malformedIdempotencyKeyIs400` (65 ký tự; có dấu cách): 400 `IDEMPOTENCY_KEY_INVALID`.
- Bảng số tiền ở biên (Review Focus 5): `0`, `-1`, `1.5`, `"abc"`, `9007199254740992`, `9223372036854775808`, thiếu trường: đều 400 `INVALID_AMOUNT`; `9007199254740991` với ví gửi có đúng số đó: 201. `currency` là `USD`: 400 `UNSUPPORTED_CURRENCY`; thiếu `currency` hoặc `currency` không phải chuỗi: 400 `INVALID_CURRENCY`. Thiếu `toWalletNumber`, `toWalletNumber` là `12345` hoặc `abcdefghij`: 400 `INVALID_WALLET_NUMBER`. Thân không phải JSON: 400 `MALFORMED_BODY`. Sau mỗi trường hợp lỗi, số hàng của `ledger_entry` không đổi.
- `noteLongerThan140IsRejected`: `note` 141 ký tự: 400 `INVALID_NOTE`; 140 ký tự: 201.
- `slowDatabaseReturnsDependencyTimeoutWithinConfiguredTime`: `statement-timeout` đặt 1 giây trong test; độ trễ 3 giây chèn giữa service và PostgreSQL bằng công cụ của Step 1. Khẳng định: câu trả lời 503 `DEPENDENCY_TIMEOUT` tới trong không quá 1,5 giây; số hàng của `ledger_entry` không đổi.
- `responsesMatchOpenApi`: mỗi câu trả lời của các test trên hợp lệ theo `wallet-ledger-v1.yaml`.
- `walletMeReturnsOwnBalance_IT03`.

- [ ] **Step 4: Viết service và controller**

`request_hash` là băm của nội dung lệnh đã chuẩn hoá; so nó khi gặp lại khoá. Khi `LedgerPostingService.post` ném `DuplicateIdempotencyKeyException` (khoá được giữ trước khi kiểm số dư, Task 7 Step 4), `TransferService` đọc giao dịch đã ghi theo cách mà Task 7 Step 1 tra ra (giao dịch mới, điểm lưu, hay cách chèn bỏ qua khi trùng), rồi trả nó với `replayed` là `true` nếu `request_hash` khớp, hoặc `IDEMPOTENCY_KEY_REUSED` nếu không. Lời gọi thua cuộc đua không bao giờ tới bước kiểm số dư.

- [ ] **Step 5: Chạy test**

Run: `mise exec -- mvn -q -pl services/wallet-ledger -am verify`
Expected: đạt; `concurrentSameKeyWritesOnce` và `concurrentSameKeyWritesOnceWhenBalanceEqualsAmount_IT16` mỗi test chạy 20 lần liên tiếp không hỏng (dán lệnh lặp và kết quả).

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add transfer command with idempotency key"
```

### Task 9: Xác thực token, tenant từ issuer, lỗi hai ngôn ngữ

**Topics:** `architecture/multi-tenant`

**Files:**

- Create: `contracts/errors/error-codes.yaml`, `libs/java/platform-support/src/main/java/dev/walletplatform/support/errors/` (`ErrorCatalog`, `ErrorEntry`), `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/security/`, `.../ledger/web/ProblemAdvice.java`, `.../ledger/web/LedgerErrorCode.java`, test dưới `src/test/java/dev/walletplatform/ledger/security/` và `.../web/` và dưới `libs/java/platform-support/src/test/`, `changes/stage-1/units/09-ledger-security-i18n.md`
- Modify: `libs/java/platform-support/pom.xml` (khai `contracts/errors/` là thư mục tài nguyên), cấu hình Nx của `dev.walletplatform:platform-support` (`contracts/errors/` là đầu vào)

**Interfaces:**

- Consumes: `TenantDirectory` của Task 6; realm `alpha`, `beta` và `seed-identity.sh` của Task 5.
- Produces: `CallerContext(String tenantId, String subject)` dựng từ token đã xác thực: `tenantId` là tenant có `issuer` bằng `iss` của token; `subject` là `sub`. Khoá công khai được tải qua `issuerInternalUrl` của tenant; giới hạn thời gian của lời gọi tới Keycloak là cấu hình `walletplatform.identity.fetch-timeout` (mặc định 2 giây), quá hạn thì 503 `DEPENDENCY_TIMEOUT`.
- Produces: `contracts/errors/error-codes.yaml` với mọi mã của dòng "Danh mục mã lỗi"; `ErrorCatalog.load()`, `int ErrorCatalog.status(String code)`, `String ErrorCatalog.message(String code, Locale locale)` trong artifact `dev.walletplatform:platform-support`. Mọi lỗi của sổ cái ra dạng `application/problem+json` với `code`; mã trạng thái lấy từ danh mục; `title` và `detail` theo `Accept-Language`, mặc định tiếng Việt. Enum `LedgerErrorCode` liệt kê mọi mã sổ cái có thể trả.

- [ ] **Step 1: Tra tài liệu**

Tra và ghi nguồn: tài liệu Spring Security về resource server với nhiều issuer tin cậy (0018 nêu `fromTrustedIssuers` cho bản phản ứng; tìm bản tương ứng cho ứng dụng servlet), kiểm audience, giới hạn thời gian khi tải khoá công khai; và việc dựng bộ giải mã cho mỗi issuer tin cậy tải khoá ở một địa chỉ khác `issuer` (`issuerInternalUrl`) mà vẫn so `iss` với `issuer`. Làm được: dùng cách đó. Không làm được: dừng và báo (lựa chọn 19). Tra tài liệu Spring về Problem Details, và tài liệu Maven Resources Plugin về khai một thư mục ngoài module làm tài nguyên.

- [ ] **Step 2: Viết test (hỏng trước), với Keycloak thật trong container**

- `tokenFromAlphaResolvesTenantAlpha`.
- `tokenFromUntrustedIssuerIs401`: token ký bởi một realm không có trong danh sách.
- `tokenWithoutExpectedAudienceIs401`.
- `expiredTokenIs401`.
- `noTokenIs401_IT09`: mã lỗi `UNAUTHENTICATED`.
- `callerOnlySeesOwnWallet`: token của Bình gọi `GET /v1/wallets/me` thấy ví của Bình.
- `everyRepositoryQueryFiltersByTenant`: với dữ liệu của `alpha` và `beta` cùng có số ví `0000000001`, token của `alpha` không bao giờ đọc được hàng của `beta` (lặp qua mọi phương thức đọc công khai của kho dữ liệu).
- `slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime`: `fetch-timeout` đặt 1 giây; độ trễ 3 giây chèn giữa service và Keycloak bằng công cụ của Task 8 Step 1; chưa có khoá nào trong bộ đệm. Khẳng định: câu trả lời 503 `DEPENDENCY_TIMEOUT` tới trong không quá 1,5 giây.
- `errorsAreLocalised_IT06`: cùng một lỗi `INSUFFICIENT_FUNDS` trả `title` tiếng Việt khi không có `Accept-Language`, tiếng Anh với `Accept-Language: en`; `code` giống nhau; câu chữ bằng câu trong `error-codes.yaml`.
- `everyEmittedCodeIsInCatalog`: mỗi giá trị của `LedgerErrorCode` có trong danh mục; mã trạng thái mà sổ cái trả cho mã đó bằng `status` của danh mục.

`platform-support`:

- `catalogEntriesHaveStatusAndBothLanguages_IT06`: mỗi mục của `error-codes.yaml` có `status` từ 400 tới 599 và `messages.vi`, `messages.en` khác rỗng; mọi mã của dòng "Danh mục mã lỗi" có mặt.

- [ ] **Step 3: Viết cấu hình bảo mật, `ErrorCatalog` và `ProblemAdvice`**

Danh sách issuer tin cậy đọc từ `TenantDirectory`; không có đường nào tin một issuer ngoài danh sách. Sổ cái không có file thông điệp lỗi riêng; mọi câu chữ của lỗi lấy từ `ErrorCatalog`.

- [ ] **Step 4: Chạy test, tài liệu, kiểm, commit**

Run: `mise exec -- mvn -q -pl services/wallet-ledger,libs/java/platform-support -am verify`
Expected: đạt; độ phủ không dưới ngưỡng.

```bash
git commit -m "feat: resolve tenant from token issuer and localise ledger errors"
```

---

## Tuần 3: sự kiện, cổng, thông báo, giao diện

### Task 10: Outbox và phát sự kiện ra Kafka

**Topics:** `messaging/kafka`, `messaging/event-driven-design`, `distributed-systems/eventual-consistency`

**Files:**

- Create: `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/` (`OutboxWriter`, `OutboxRelay`, `TransferCompletedMapper`, `TransferEventSerializer`, `PlainProtobufTransferEventSerializer`), test dưới `src/test/java/dev/walletplatform/ledger/outbox/`, `changes/stage-1/units/10-outbox-kafka.md`
- Modify: `TransferService` (ghi outbox trong cùng giao dịch), `deploy/compose/infra.yaml` (tạo topic)

**Interfaces:**

- Consumes: `TransferCompleted` của Task 3; bảng `outbox_event` của Task 6; registry chạy từ chặng 1 theo đề xuất của 0020 (Task 11).
- Produces: mỗi lệnh chuyển thành công có đúng một hàng `outbox_event` với `event_type` là `walletplatform.wallet.v1.TransferCompleted`, `message_key` là `<tenant_id>:<to_wallet_number>`, `payload` là message Protobuf đã mã hoá không có khung, `trace_parent` để trống (Task 20 điền). `OutboxRelay` gửi hàng chưa phát lên topic `wallet.transfer-completed.v1` kèm header `event-id` (bằng `event_id` trong message) và `event-type` (bằng `event_type`), không đặt header `traceparent`, rồi ghi `published_at`. Giá trị của message là đầu ra của `byte[] TransferEventSerializer.serialize(byte[] payload)`; bản cài chọn bằng cấu hình `walletplatform.outbox.serializer`: `plain` (`PlainProtobufTransferEventSerializer`, trả nguyên `payload`) ở task này, `registry` do Task 11 thêm khi registry chạy từ chặng 1. Bảo đảm: ít nhất một lần; `event_id` không đổi giữa các lần gửi lại; mỗi lúc một tiến trình chuyển tiếp hoạt động; hàng được gửi theo `seq` tăng dần; một lần gửi hỏng làm dừng lô (0025 điểm 13). Cấu hình: `walletplatform.outbox.poll-interval` (mặc định 1 giây), `walletplatform.outbox.batch-size` (mặc định 100), `walletplatform.outbox.send-timeout` (mặc định 5 giây).

- [ ] **Step 1: Tra tài liệu**

Tra và ghi nguồn: Spring for Apache Kafka (gửi có xác nhận, cấu hình giới hạn thời gian gửi của bên phát); Testcontainers cho Kafka và cách tạm dừng một container trong test; tài liệu PostgreSQL về khoá giữ được cho "một tiến trình chuyển tiếp hoạt động" (khoá tư vấn theo phiên hay theo giao dịch, hay khoá hàng của một bảng điều phối), và khoá được nhả thế nào khi tiến trình chết hoặc mất kết nối.

- [ ] **Step 2: Viết test (hỏng trước)**

- `transferWritesOutboxRowInSameTransaction_IT19`.
- `rolledBackTransferLeavesNoOutboxRow_IT19`: dùng lỗi giả của Task 7.
- `replayedTransferWritesNoSecondEvent_IT16`.
- `relayPublishesProtobufWithHeaders_IT20`: bên nghe test đọc được message, giải mã thành `TransferCompleted` với mười trường đúng; header `event-id` bằng `event_id`; header `event-type` bằng `walletplatform.wallet.v1.TransferCompleted`; không có header `traceparent`.
- `transferSucceedsWhileKafkaIsDown` (Review Focus 3): dừng container Kafka; lệnh chuyển trả 201 trong giới hạn thời gian; bật lại Kafka; sự kiện tới.
- `relayCrashAfterSendRepublishesSameEventId` (Review Focus 3): cho tiến trình chuyển tiếp dừng sau khi gửi và trước khi ghi `published_at`; lần chạy sau gửi lại; hai message có cùng `event-id`.
- `onlyOneRelayIsActiveAtATime`: hai bản `OutboxRelay` cùng chạy trên một cơ sở dữ liệu với 50 hàng chưa phát. Khẳng định: trong lúc bản thứ nhất giữ khoá, bản thứ hai không gửi message nào; dừng bản thứ nhất thì bản thứ hai nhận khoá trong hai chu kỳ quét và gửi phần còn lại; tổng cộng mỗi hàng được gửi đúng một lần.
- `relaySendsInSeqOrder`: 20 hàng cùng `message_key`; thứ tự message trên partition bằng thứ tự `seq`.
- `failedSendStopsTheBatch`: lần gửi hàng thứ 2 của lô hỏng (bên phát giả ném lỗi một lần). Khẳng định: trong chu kỳ đó hàng thứ 3 trở đi không được gửi và không có `published_at`; chu kỳ sau gửi hàng 2 rồi hàng 3 theo đúng thứ tự.
- `slowKafkaSendTimesOutAndRowStaysUnpublished`: `send-timeout` đặt 1 giây; tạm dừng container Kafka. Khẳng định: lần gửi hỏng trong không quá 1,5 giây kể từ lúc gửi; hàng giữ `published_at` trống; sau khi Kafka chạy lại, chu kỳ sau gửi hàng đó.

- [ ] **Step 3: Viết `OutboxWriter`, `OutboxRelay`, `PlainProtobufTransferEventSerializer`**

Tiến trình chuyển tiếp không cập nhật bảng sổ cái; nó chỉ cập nhật `outbox_event.published_at` (bảng này không thuộc phạm vi chỉ-ghi-thêm của IT-18; ghi rõ trong trang `event-driven-design`). Thử lại của tiến trình chuyển tiếp là chu kỳ quét sau, không có vòng thử lại riêng (0025 điểm 12).

- [ ] **Step 4: Chạy test, đo độ trễ phát, tài liệu, commit**

Run: `mise exec -- mvn -q -pl services/wallet-ledger -am verify`
Expected: đạt. Đo: với lát đang chạy và cấu hình mặc định, gửi 20 lệnh chuyển; với mỗi lệnh, đo từ lúc nhận 201 tới lúc một bên nghe thử nhận message có `event-id` tương ứng. Ghi trung vị và giá trị lớn nhất. Expected: giá trị lớn nhất không quá `poll-interval` cộng `send-timeout` (6 giây); vượt thì ghi và báo.

```bash
git commit -m "feat: publish transfer events through a transactional outbox"
```

### Task 11: Schema registry và chế độ tương thích

Task này làm theo đề xuất của 0020 (mục "Câu hỏi cho chủ dự án"): registry chạy từ chặng 1. Nếu trước task này chủ dự án đã chọn chặng 3: bỏ task, ghi một dòng vào bản ghi của Task 10; `walletplatform.outbox.serializer` giữ `plain`, và các task sau dùng message Protobuf không có khung của registry.

**Files:**

- Create: `deploy/compose/registry.yaml` (hoặc thêm vào `infra.yaml`), `contracts/registry/` (script đăng ký lược đồ và đặt chế độ), `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/RegistryTransferEventSerializer.java`, test dưới `services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/registry/`, `changes/stage-1/units/11-schema-registry.md`
- Modify: cấu hình của sổ cái (`walletplatform.outbox.serializer=registry` trong lát), `deploy/compose/services.yaml`, `deploy/versions.env`, `scripts/slice.sh`

**Interfaces:**

- Consumes: `TransferEventSerializer` của Task 10.
- Produces: `RegistryTransferEventSerializer` (bản cài `registry` của `TransferEventSerializer`); `OutboxRelay` và `OutboxWriter` không đổi. Subject của topic `wallet.transfer-completed.v1` ở chế độ `BACKWARD_TRANSITIVE`; message trên topic theo định dạng khung của Confluent. Task 13 dùng deserializer có registry của gói `@confluentinc/schemaregistry` mà 0020 nêu.

- [ ] **Step 1: Tra tài liệu và đo trước**

Tra tài liệu Confluent Schema Registry (image, cấu hình tối thiểu với Kafka của lát, API đặt chế độ tương thích theo subject, serializer Protobuf cho Java, cách đặt tên subject, cách tắt tự đăng ký). Tra trang tiến hoá lược đồ của Confluent cho Protobuf: thay đổi nào bị từ chối ở `BACKWARD_TRANSITIVE`. Ứng viên là đổi kiểu của `amount` từ `int64` sang `string`. Trang ghi ứng viên đó là không tương thích: test dùng nó. Trang ghi nó tương thích hoặc không nói tới: chọn một thay đổi mà trang ghi rõ là không tương thích, trích câu và nguồn. Trang không ghi thay đổi nào là không tương thích với Protobuf: dừng và báo (0020 mục Confirmation điểm 4 không kiểm được). Đo ổ đĩa trước khi tải image (0020 ghi image khoảng 605 MB nén).

- [ ] **Step 2: Viết test (hỏng trước)**

- `subjectUsesBackwardTransitive`.
- `incompatibleSchemaIsRejectedByRegistry`: đăng ký bản lược đồ có đúng thay đổi chọn ở Step 1: registry trả lỗi không tương thích, và subject vẫn chỉ có phiên bản cũ.
- `compatibleSchemaIsAccepted`: thêm một trường mới với số trường 11.
- `relayPublishesFramedMessage`: với `walletplatform.outbox.serializer=registry`, bên nghe test dùng deserializer có registry đọc được.
- `relayDoesNotRegisterSchemasAtRuntime`: tắt tự đăng ký ở serializer; lược đồ chỉ vào registry qua script trong `contracts/registry/`.

- [ ] **Step 3: Nối vào lát, đo bộ nhớ**

Ghi mức dùng bộ nhớ của container registry khi rỗi và tổng mới của lát (mục "Số đo của máy" của Global Constraints). Nếu lát vượt khoảng 8 GB: ghi số đo, báo; không tự bỏ thành phần nào.

- [ ] **Step 4: Chạy test, tài liệu, commit**

```bash
git commit -m "feat: add schema registry with backward-transitive compatibility"
```

### Task 12: Cổng API

**Topics:** `architecture/api-gateway`, `identity-security/oauth2-oidc`

**Files:**

- Create: `services/api-gateway/pom.xml`, `services/api-gateway/src/main/java/dev/walletplatform/gateway/` (`GatewayApplication`, `TenantResolver`, `TenantIssuerFilter`, `HostDiagnosticsEndpoint`, `GatewayErrorCode`, cấu hình route, cấu hình bảo mật, xử lý lỗi), test dưới `src/test/java/dev/walletplatform/gateway/`, `services/api-gateway/Dockerfile` (tối thiểu, như Task 6), `changes/stage-1/units/12-api-gateway.md`
- Modify: `pom.xml`, `deploy/compose/services.yaml` (thêm mục `api-gateway`), `scripts/slice.sh`

**Interfaces:**

- Consumes: `TenantDirectory`, `ErrorCatalog` của `dev.walletplatform:platform-support` (Task 6, 9); hai service phía sau.
- Produces: cổng nhận `Host` của yêu cầu, tìm tenant bằng `TenantDirectory.byHost`, xác thực token với issuer của đúng tenant đó (khoá tải qua `issuerInternalUrl`), rồi chuyển tiếp nguyên header `Authorization` và `Host`. Cổng không đọc `X-Forwarded-Host` (lựa chọn 19). Route: `/v1/wallets/**` và `/v1/transfers/**` tới sổ cái; `/v1/notifications/**` tới thông báo; địa chỉ của hai service là cấu hình. Giới hạn thời gian tới service phía sau là cấu hình `walletplatform.gateway.backend-timeout` (mặc định 5 giây); tới Keycloak là `walletplatform.identity.fetch-timeout` như Task 9. Lỗi của cổng, mã trạng thái theo danh mục: `UNAUTHENTICATED` (401), `TENANT_MISMATCH` (403), `UNKNOWN_TENANT_HOST` (404), `UPSTREAM_UNAVAILABLE` (503, service phía sau không nhận kết nối), `UPSTREAM_TIMEOUT` (504), `DEPENDENCY_TIMEOUT` (503, Keycloak quá hạn); enum `GatewayErrorCode` liệt kê chúng. Điểm cuối chẩn đoán `GET /internal/diagnostics/host` trả `{"host": "<Host cổng nhận>"}` sau bước nhận diện tenant, không cần token, chỉ có khi `walletplatform.diagnostics.enabled` là `true` (0022 mục Confirmation cần nó).

- [ ] **Step 1: Tra tài liệu**

Tra phiên bản Spring Cloud tương thích với Spring Boot đang khoá, tài liệu Spring Cloud Gateway (route bằng cấu hình, giới hạn thời gian theo route, giữ nguyên `Host` khi chuyển tiếp, header chuyển tiếp và cách cổng xử lý `X-Forwarded-*`), và `JwtIssuerReactiveAuthenticationManagerResolver` mà 0018 nêu, kể cả việc tải khoá ở `issuerInternalUrl` mà vẫn so `iss` với `issuer` (không làm được: dừng và báo, lựa chọn 19). Ghi nguồn.

- [ ] **Step 2: Viết test (hỏng trước), Keycloak thật, hai service phía sau là máy chủ giả**

- `validTokenForMatchingHostIsForwarded`: máy chủ giả nhận đúng `Authorization` và `Host` gốc.
- `noTokenIsRejectedBeforeReachingBackend_IT09`: máy chủ giả không nhận yêu cầu nào.
- `tokenOfOtherTenantIsRejected_IT10`: token của `beta` gửi tới `alpha.localhost`: 403 `TENANT_MISMATCH`; máy chủ giả không nhận gì.
- `untrustedIssuerIsRejected`.
- `hostIsMatchedCaseInsensitivelyAndWithoutPort` (Review Focus 4): `ALPHA.localhost:8080` khớp `alpha`.
- `unknownHostIs404`: 404 `UNKNOWN_TENANT_HOST`.
- `clientSuppliedForwardedHostIsIgnored` (Review Focus 4): `Host` là `alpha.localhost`, `X-Forwarded-Host` là `beta.localhost`, token của `beta`: 403 `TENANT_MISMATCH`. Ghi trong trang `api-gateway` cấu hình nào của Spring Cloud Gateway làm cổng không đọc `X-Forwarded-Host`.
- `backendTimeoutBecomes504WithProblemBody`: `backend-timeout` đặt 1 giây; máy chủ giả trả lời sau 3 giây. Khẳng định: 504 `UPSTREAM_TIMEOUT`, thân dạng `application/problem+json`, tới trong không quá 1,5 giây.
- `backendDownBecomes503`: máy chủ giả đã tắt: 503 `UPSTREAM_UNAVAILABLE`.
- `slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime`: như test cùng tên của Task 9, ở cổng.
- `diagnosticsEndpointEchoesHostOnlyWhenEnabled`: bật: `GET /internal/diagnostics/host` với `Host: alpha.localhost` trả `{"host": "alpha.localhost"}`; tắt: 404.
- `gatewayErrorsAreLocalised_IT06`.
- `everyEmittedCodeIsInCatalog`: như test cùng tên của Task 9, với `GatewayErrorCode`.
- `backendProblemBodyPassesThroughUnchanged`.

- [ ] **Step 3: Viết cổng**

Không giới hạn tần suất, không ngắt mạch (thiết kế mục 12.2 xếp chúng vào "chưa làm"). Không thử lại lời gọi tới service phía sau (0025 điểm 12). Câu chữ của lỗi lấy từ `ErrorCatalog`; cổng không có file thông điệp riêng.

- [ ] **Step 4: Chạy test, nối vào lát, tài liệu, commit**

Run: `mise exec -- mvn -q -pl services/api-gateway -am verify`
Expected: đạt; độ phủ không dưới ngưỡng. Run: `bash scripts/slice.sh up --all`, lấy token của `an` (mật khẩu đọc từ `deploy/compose/.env.local`), rồi gọi `GET /v1/wallets/me` qua cổng ở `alpha.localhost`. Expected: 200 với số dư mẫu của `an`.

```bash
git commit -m "feat: add api gateway with token and tenant checks"
```

### Task 13: Service thông báo: nghe sự kiện và lưu

**Topics:** `backend-polyglot/nestjs`, `backend-polyglot/kafkajs`, `data/mongodb`

**Files:**

- Create: `services/notification/package.json`, `services/notification/src/` (`main.ts`, `app.module.ts`, `transfer-events/transfer-events.consumer.ts`, `notifications/notification.repository.ts`, `notifications/notification.model.ts`, `config/`), test cạnh mã (`*.spec.ts`) và test tích hợp dưới `services/notification/test/`, `services/notification/Dockerfile` (tối thiểu; image nền chính thức cho Node, tag và digest trong `deploy/versions.env`), `docs/architecture/09-decisions/00NN-node-kafka-client.md`, `changes/stage-1/units/13-notification-consumer.md`
- Modify: `deploy/compose/services.yaml` (thêm mục `notification`), `deploy/versions.env`, `scripts/slice.sh`, `scripts/check.sh` (độ phủ của TypeScript), `docs/how-to/run-checks.md`, `docs/architecture/09-decisions/00NN-test-coverage-gate.md` (phần TypeScript), `docs/features/notifications/feature.yaml` (`status: in-progress`)

**Interfaces:**

- Consumes: topic, message và dòng "Bên nghe Kafka của thông báo" của bảng "Hợp đồng dùng chung"; gói `@wallet-platform/contracts-events`; định dạng khung của registry nếu Task 11 đã làm.
- Produces: collection `notifications` với tài liệu `{ _id: <event_id>, tenantId, recipientSubject, type: "TRANSFER_RECEIVED", amount, currency, fromWalletNumber, createdAt }`, trong đó `amount` lưu bằng kiểu số nguyên 64 bit của BSON (`long`); `NotificationRepository.insertIfAbsent(notification): Promise<boolean>` và `NotificationRepository.listForRecipient(tenantId, recipientSubject, limit): Promise<Notification[]>`, với `Notification.amount` kiểu `number`. Message có `amount` lớn hơn 9007199254740991, hoặc có `event_id`, `tenant_id`, `recipient_subject` rỗng, được xử lý như message hỏng. Bước đo độ phủ của TypeScript trong `check.sh`, áp cho mọi project TypeScript có mã chạy thật, kể cả project của các task sau.

- [ ] **Step 1: Chọn client Kafka cho Node bằng trang quyết định**

Yêu cầu gốc nêu `kafkajs`; bản ghi đơn vị 12 của chặng 0 ghi `kafkajs` không có bản phát hành nào từ đầu năm 2023. Tra trang phát hành của `kafkajs` và của client JavaScript do Confluent phát hành, và phần tích hợp Kafka trong tài liệu NestJS. Viết trang quyết định với ít nhất hai phương án, yếu tố: còn được bảo trì, hỗ trợ commit offset bằng tay, hỗ trợ header, cấu hình nơi bắt đầu đọc khi nhóm chưa có offset, dùng được với deserializer của registry. Trang `kafkajs` vẫn được viết dù chọn bên nào, vì yêu cầu gốc nêu nó: nếu không chọn, trang ghi lý do và phần so sánh.

- [ ] **Step 2: Tra phần còn lại**

Tra và ghi nguồn:

- Tài liệu NestJS (ứng dụng vừa có HTTP vừa có bên nghe), Testcontainers cho Node.
- Mã TypeScript sinh bởi `@bufbuild/protobuf` trả `int64` ở kiểu nào (`bigint`, chuỗi, hay `number` tuỳ tuỳ chọn). Bên nghe đổi giá trị đó sang `number` chỉ sau khi kiểm nó không lớn hơn 9007199254740991.
- Driver MongoDB cho Node ghi và đọc số nguyên 64 bit thế nào (lớp nào, tuỳ chọn đọc trả `number` hay đối tượng riêng), để `amount` lưu là `long` và kho dữ liệu trả `number`.
- Tên cấu hình nơi bắt đầu đọc khi nhóm chưa có offset của client đã chọn, để đặt `earliest`.
- Công cụ đo độ phủ cho Vitest; thêm phần TypeScript vào trang `00NN-test-coverage-gate.md` với cùng ngưỡng như Java hoặc lý do khác.

Thêm project vào Nx với các target `lint`, `typecheck`, `test`, `build`.

- [ ] **Step 3: Viết test (hỏng trước), Kafka và MongoDB thật trong container**

- `storesNotificationForRecipient_IT05`.
- `duplicateEventIsStoredOnce` (Review Focus 3): cùng `event-id` tới hai lần: một tài liệu.
- `offsetIsCommittedOnlyAfterStore`: làm MongoDB lỗi ở lần ghi đầu; message được xử lý lại và cuối cùng được lưu.
- `consumerStopsWithoutCommitWhenRetriesAreExhausted`: `NOTIFICATION_CONSUMER_MAX_ATTEMPTS=3`, `NOTIFICATION_CONSUMER_RETRY_BACKOFF_MS=100`, MongoDB dừng. Khẳng định: sau 3 lần thử tiến trình thoát với mã khác 0; offset của message không được ghi nhận; bật lại MongoDB rồi bật lại bên nghe thì thông báo được lưu đúng một lần (0025 điểm 12).
- `eventsPublishedWhileStoppedArriveAfterRestart_IT22`: dừng bên nghe, phát ba sự kiện, bật lại: ba thông báo.
- `newConsumerGroupStartsFromEarliest_IT22`: phát một sự kiện khi nhóm bên nghe chưa từng chạy; bật bên nghe với nhóm đó: thông báo được lưu.
- `malformedMessageDoesNotBlockThePartition`: một message không giải mã được bị ghi log lỗi kèm offset và bỏ qua; message sau vẫn được xử lý. Ghi trong trang `kafka` rằng hàng đợi thư chết chưa có ở chặng 1.
- `requiredIdsMustBeNonEmpty`: message có `recipient_subject` rỗng, hoặc `event_id` rỗng, hoặc `tenant_id` rỗng: không có tài liệu nào được lưu, log lỗi nêu trường, message sau vẫn được xử lý.
- `amountIsStoredAsInt64`: sau khi lưu một thông báo có `amount` 150000, truy vấn `{ amount: { $type: "long" } }` trả đúng tài liệu đó; `listForRecipient` trả `amount` là `number` 150000.
- `amountAboveSafeIntegerIsTreatedAsMalformed`: `amount` bằng 9007199254740992: không lưu, log lỗi; `amount` bằng 9007199254740991: lưu, đọc lại đúng giá trị.
- `senderGetsNoNotification`.
- `notificationKeepsTenantOfEvent`.

- [ ] **Step 4: Viết bên nghe và kho dữ liệu**

Khử trùng bằng `_id` là `event_id`. Tên nhóm bên nghe, topic, địa chỉ, số lần thử và khoảng chờ là cấu hình; nơi bắt đầu đọc là `earliest`; offset chỉ được ghi nhận sau khi lưu.

- [ ] **Step 5: Thêm độ phủ của TypeScript vào `check.sh` và chứng minh nó chặn được**

Bước "coverage: typescript" đo độ phủ của mọi project TypeScript có mã chạy thật và hỏng khi dưới ngưỡng. Chứng minh trên nhánh thử: thêm một hàm không có test vào `notification` đủ để độ phủ xuống dưới ngưỡng. Expected: `bash scripts/check.sh` thoát khác 0 ở bước đó. Hoàn nguyên.

- [ ] **Step 6: Chạy test, nối vào lát, đo bộ nhớ, tài liệu, commit**

Run: `mise exec -- pnpm nx run-many -t lint typecheck test -p notification`
Expected: đạt; độ phủ không dưới ngưỡng. Run: `bash scripts/slice.sh up --all`, chuyển tiền bằng token của `an` qua cổng. Expected: collection `notifications` có một tài liệu cho `binh` với đúng số tiền. Ghi mức dùng bộ nhớ của container `notification`.

```bash
git commit -m "feat: add notification service consuming transfer events"
```

### Task 14: Service thông báo: API đọc

**Files:**

- Create: `services/notification/src/notifications/notifications.controller.ts`, `src/auth/` (xác thực token nhiều issuer), `src/problem/` (định dạng lỗi, danh sách mã `NOTIFICATION_ERROR_CODES`), `libs/ts/platform-support/` (`package.json`, `src/tenants.ts`, `src/errors.ts`, test), test cạnh mã và dưới `test/`, `changes/stage-1/units/14-notification-api.md`
- Modify: `deploy/compose/services.yaml` (biến `WALLETPLATFORM_TENANTS_FILE` cho `notification`), cấu hình Nx của `@wallet-platform/platform-support` (`contracts/errors/` là đầu vào)

**Interfaces:**

- Consumes: `NotificationRepository.listForRecipient` của Task 13; `notification-v1.yaml` của Task 3; `contracts/errors/error-codes.yaml` của Task 9; `tenants.local.yaml` của Task 5.
- Produces: gói `@wallet-platform/platform-support` xuất `loadTenants(filePath: string): TenantConfig[]`, `tenantByHost(tenants, host): TenantConfig | undefined` (không phân biệt hoa thường, bỏ phần cổng), `tenantByIssuer(tenants, issuer): TenantConfig | undefined`, kiểu `TenantConfig` với đúng các trường của dòng "Cấu hình tenant", `statusOf(code: string): number`, `messageFor(code: string, locale: 'vi' | 'en'): string`. Task 16, 17 dùng gói này.
- Produces: `GET /v1/notifications?limit=<1..100, mặc định 20>` trả thông báo của chính người gọi trong tenant của token, mới nhất trước; lỗi cùng định dạng như Task 9, mã trạng thái và câu chữ từ danh mục. Mã service này trả: `UNAUTHENTICATED`, `INVALID_LIMIT`, `DEPENDENCY_TIMEOUT`, `INTERNAL_ERROR`. Giới hạn thời gian tới MongoDB là cấu hình `NOTIFICATION_MONGO_TIMEOUT_MS` (mặc định 2000); tới Keycloak là `NOTIFICATION_IDENTITY_FETCH_TIMEOUT_MS` (mặc định 2000).

- [ ] **Step 1: Tra tài liệu**

Tra cách xác thực JWT với nhiều issuer tin cậy trong NestJS (thư viện nào, có kiểm `aud`, có lưu đệm khoá công khai, có tải khoá ở `issuerInternalUrl` mà vẫn so `iss` với `issuer`, có giới hạn thời gian khi tải khoá). Thư viện không tải khoá ở địa chỉ khác `issuer` được: dừng và báo (lựa chọn 19). Tra cách đặt giới hạn thời gian cho thao tác của driver MongoDB, và công cụ mà Testcontainers cho Node đề xuất để chèn độ trễ giữa service và một phụ thuộc trong container. Ghi nguồn; lựa chọn thư viện ghi trong bản ghi.

- [ ] **Step 2: Viết test (hỏng trước), Keycloak thật**

`platform-support`:

- `loadsEveryFieldOfTheTenantsFile`, `tenantByHostIgnoresCaseAndPort`, `loadFailsOnInvalidTenantsFile`: như ba test cùng ý của `dev.walletplatform:platform-support` ở Task 6.
- `catalogHasEveryCodeWithBothLanguages_IT06`: `statusOf` và `messageFor` trả giá trị cho mọi mã của dòng "Danh mục mã lỗi"; `messageFor('INSUFFICIENT_FUNDS', 'vi')` bằng `messages.vi` của mục đó trong `error-codes.yaml`.

`notification`:

- `returnsOwnNotificationsNewestFirst_IT05`.
- `doesNotReturnOtherUsersNotifications`.
- `doesNotReturnOtherTenantsNotifications`: cùng `recipientSubject` ở `beta`.
- `noTokenIs401`, `untrustedIssuerIs401`, `wrongAudienceIs401`: 401 `UNAUTHENTICATED`.
- `limitOutOfRangeIs400`: `limit=0` và `limit=101`: 400 `INVALID_LIMIT`; `limit=100`: 200.
- `slowMongoReturnsDependencyTimeoutWithinConfiguredTime`: `NOTIFICATION_MONGO_TIMEOUT_MS=1000`; độ trễ 3 giây chèn giữa service và MongoDB bằng công cụ mà Testcontainers cho Node đề xuất (tra ở Step 1). Khẳng định: 503 `DEPENDENCY_TIMEOUT` trong không quá 1,5 giây.
- `slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime`: `NOTIFICATION_IDENTITY_FETCH_TIMEOUT_MS=1000`, độ trễ 3 giây tới Keycloak, chưa có khoá trong bộ đệm: 503 `DEPENDENCY_TIMEOUT` trong không quá 1,5 giây.
- `responsesMatchOpenApi`.
- `errorsAreLocalised_IT06`.
- `everyEmittedCodeIsInCatalog`: mỗi mã của `NOTIFICATION_ERROR_CODES` có trong danh mục, và mã trạng thái service trả bằng `statusOf` của mã đó.

- [ ] **Step 3: Viết gói `platform-support`, controller và xác thực, chạy test**

Service thông báo không có file thông điệp lỗi riêng; câu chữ lấy từ `messageFor`.

Run: `mise exec -- pnpm nx run-many -t lint typecheck test -p notification @wallet-platform/platform-support`
Expected: đạt; độ phủ không dưới ngưỡng. Run: `bash scripts/slice.sh up --all`; chuyển tiền bằng token của `an` qua cổng, rồi `GET /v1/notifications` bằng token của `binh` qua cổng. Expected: một thông báo với đúng số tiền.

- [ ] **Step 4: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add notification read API"
```

### Task 15: Contract test cho sự kiện chuyển tiền

**Topics:** `testing/contract-testing`

**Files:**

- Create: `services/notification/test/contract/transfer-completed.consumer.pact.spec.ts`, `services/wallet-ledger/src/test/java/dev/walletplatform/ledger/contract/TransferCompletedProviderPactTest.java`, `changes/stage-1/units/15-event-contract-test.md`
- Delete: `spikes/pact-protobuf/`
- Modify: cấu hình Nx của hai project, `scripts/check.sh` nếu cần, `docs/how-to/run-checks.md`, `.github/workflows/ci.yml` (gỡ job `pact-protobuf-spike` của Task 2)

**Interfaces:**

- Consumes: cách cấu hình và các gói đã thử ở Task 2; quy tắc "message hỏng" của Task 13 (`event_id`, `tenant_id`, `recipient_subject` không rỗng).
- Produces: file hợp đồng do test của bên nghe sinh ra, ở một đường dẫn đầu ra của project `notification` mà project `wallet-ledger` khai là đầu vào; target kiểm bên phát phụ thuộc target sinh hợp đồng của bên nghe.

- [ ] **Step 1: Viết test của bên nghe**

Test `transferCompletedConsumerContract_IT21` trong `transfer-completed.consumer.pact.spec.ts`. Hợp đồng chỉ nêu các trường service thông báo thật sự đọc: `event_id`, `tenant_id`, `recipient_subject` (mỗi trường khớp biểu thức chính quy `.+`, tức không rỗng), `amount` (số nguyên lớn hơn 0), `currency`, `from_wallet_number`, `occurred_at`. Cách khai matcher biểu thức chính quy cho message Protobuf theo tài liệu đã tra ở Task 2; chưa tra điều này ở Task 2 thì tra ở bước này và ghi nguồn. Test đưa message mẫu qua đúng hàm xử lý của bên nghe ở Task 13, không qua một hàm viết riêng cho test.

- [ ] **Step 2: Viết bước xác minh của bên phát**

Phương thức `verifyTransferCompletedContract_IT21` trong `TransferCompletedProviderPactTest`. Message đem xác minh do `TransferCompletedMapper` của Task 10 tạo từ một giao dịch mẫu, không dựng tay.

- [ ] **Step 3: Chạy theo đồ thị của Nx**

Run: `mise exec -- pnpm nx affected -t test --base=origin/main`
Expected: test của bên nghe chạy trước, bước xác minh của bên phát chạy sau và đạt.

- [ ] **Step 4: Chứng minh CI bắt được (Proof IT-21)**

Trên máy trước: sửa `TransferCompletedMapper` để bỏ không gán `recipient_subject` (message mang chuỗi rỗng), chạy bước xác minh. Expected: hỏng và nêu `recipient_subject`. Lặp lại với `event_id` và `tenant_id`. Expected: mỗi lần hỏng và nêu đúng trường. Rồi trên một nhánh thử chỉ có thay đổi với `recipient_subject`: đẩy lên, mở pull request thử. Expected: job `check` hỏng ở bước xác minh và nêu trường; các bước trước nó trong `check.sh` (kể cả `buf breaking`) đạt, vì `.proto` không đổi. Dán kết quả và liên kết lần chạy vào bản ghi dưới tiêu đề `### Proof IT-21`; đóng pull request thử không merge.

- [ ] **Step 5: Chứng minh sửa hợp đồng làm chạy lại bên phát**

Commit chỉ sửa test của bên nghe. Expected: lệnh liệt kê project bị ảnh hưởng của Nx (Task 3 Step 1) liệt kê `dev.walletplatform:wallet-ledger`, và `nx affected -t test` chạy cả target kiểm bên phát.

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "test: add message contract test for transfer events"
```

### Task 16: Ứng dụng ví: khung, hai ngôn ngữ, đăng nhập

**Topics:** `frontend/nextjs`

**Files:**

- Create: `apps/wallet-web/` (ứng dụng Next.js: `package.json`, cấu hình, `src/app/[locale]/` với trang chủ và bố cục, `src/auth/` phần phiên phía server, `src/security/` kiểm `Origin`, `src/i18n/` với `messages/vi.json`, `messages/en.json`, `src/tenant/` đọc tenant từ tên máy), test cạnh mã, `apps/wallet-web/Dockerfile` (tối thiểu, như Task 13), `apps/e2e/package.json`, `apps/e2e/playwright.config.ts`, `apps/e2e/fixtures/credentials.ts`, `apps/e2e/tests/login.spec.ts`, `docs/architecture/09-decisions/00NN-wallet-web-auth-and-i18n-libraries.md`, `changes/stage-1/units/16-wallet-web-login.md`
- Modify: `deploy/compose/services.yaml` (thêm mục `wallet-web` với `WALLET_WEB_GATEWAY_URL`, `WALLETPLATFORM_TENANTS_FILE`, `WALLET_WEB_PUBLIC_SCHEME`, `WALLET_WEB_PUBLIC_PORT`), `scripts/slice.sh`, `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: realm, client `wallet-web`, theme và `seed-identity.sh` của Task 5; `loadTenants`, `tenantByHost`, `messageFor` của `@wallet-platform/platform-support` (Task 14); cổng của Task 12.
- Produces: `getSession(): Promise<Session | null>` phía server, với `Session { tenantId, subject, displayName, accessToken, expiresAt }`; `apiFetch(path, init): Promise<Response>` phía server, gọi cổng ở `WALLET_WEB_GATEWAY_URL` với header `Host` bằng `host` của tenant, kèm token và `Accept-Language` của ngôn ngữ đang chọn, làm mới token khi sắp hết hạn, và trả lỗi `UPSTREAM_TIMEOUT` khi cổng không trả lời trong `WALLET_WEB_GATEWAY_TIMEOUT_MS` (mặc định 5000). Phía server gọi Keycloak qua `issuerInternalUrl` với giới hạn `WALLET_WEB_IDENTITY_TIMEOUT_MS` (mặc định 2000). Trình duyệt chỉ có cookie phiên `HttpOnly`, `Secure`, `SameSite=Lax`; mọi Server Action và Route Handler đổi trạng thái trả 403 khi `Origin` khác gốc của tenant, ghép từ `WALLET_WEB_PUBLIC_SCHEME`, `host` của tenant và `WALLET_WEB_PUBLIC_PORT` (0025 điểm 20).
- Produces: project Nx `e2e` (`apps/e2e`) chạy bằng `mise exec -- pnpm nx e2e e2e` với một lát đang chạy; đọc `E2E_BASE_HOST` (mặc định `alpha.localhost`), `E2E_SCHEME` (mặc định `http`), `E2E_CREDENTIALS_FILE` (mặc định `deploy/compose/.env.local`). Task 19, 20, 21, 24, 28 dùng project này.

- [ ] **Step 1: Chọn thư viện bằng trang quyết định, tra phần còn lại**

Tra hướng dẫn xác thực và hướng dẫn đa ngôn ngữ trong tài liệu Next.js của phiên bản hiện hành, và tài liệu của các thư viện mà hai hướng dẫn đó nêu. Viết một trang quyết định cho hai lựa chọn: thư viện OIDC phía server (yếu tố: client bảo mật với authorization code và PKCE, làm mới token, nhiều issuer theo tên máy, phiên ở cookie mã hoá hay ở kho phía server, gọi điểm token và tải khoá ở `issuerInternalUrl` trong khi chuyển hướng trình duyệt tới `issuer`) và thư viện đa ngôn ngữ (yếu tố: dùng được ở cả thành phần phía server và phía trình duyệt, định dạng số và ngày theo ngôn ngữ). Không thư viện OIDC nào tách được địa chỉ nội bộ và `issuer`: dừng và báo (lựa chọn 19).

Tra thêm, ghi nguồn cho từng câu:

- `fetch` ở phía server của Next.js (hoặc client HTTP mà trang quyết định chọn) có cho đặt header `Host` không. Có: `apiFetch` đặt nó. Không: dừng và báo (lựa chọn 19).
- Next.js có tự so `Origin` với `Host` cho Server Action không, trả gì khi khác, và có áp cho Route Handler không. Phần nào không có thì `src/security/` tự kiểm.
- Thuộc tính `SameSite` của cookie phiên có giữ được phiên khi trình duyệt quay lại từ trang đăng nhập của Keycloak ở gốc khác không, với `Lax` và với `Strict`. Kết quả tra quyết giá trị (lựa chọn 20): `Strict` giữ được phiên thì ghi lại và báo, phiên điều phối chọn và ghi lại theo 0027; chỉ `Lax` giữ được thì giữ `Lax` và ghi nguồn; cả hai đều không thì dừng và báo.
- Cách đặt giới hạn thời gian cho lời gọi phía server tới cổng và tới Keycloak.
- Tài liệu Playwright về cài trình duyệt và biến môi trường đặt nơi lưu trình duyệt.

- [ ] **Step 2: Viết test (hỏng trước)**

- `everyMessageKeyExistsInBothLanguages_IT06`: hai file thông điệp có cùng tập khoá.
- `layoutShowsTestEnvironmentNotice_IT07`: bố cục của mọi trang có dòng thông báo môi trường thử nghiệm ở cả hai ngôn ngữ.
- `noSignUpRouteExists_IT08`: không có trang hay liên kết đăng ký.
- `tenantIsResolvedFromHost`: `alpha.localhost` ra tenant `alpha`; tên máy lạ ra trang lỗi, không ra tenant mặc định.
- `brandingComesFromTenantsFile`: tên hiển thị trên bố cục bằng `displayName` của `alpha` trong file ở `WALLETPLATFORM_TENANTS_FILE`.
- `unauthenticatedVisitRedirectsToTenantRealm_IT02`: địa chỉ chuyển hướng thuộc `issuer` của `alpha`.
- `sessionCookieIsHttpOnlySecureSameSiteLax`: cookie phiên có `HttpOnly`, `Secure` và `SameSite=Lax`.
- `crossOriginPostIsRejected`: một yêu cầu đổi trạng thái (Server Action hoặc Route Handler) có `Origin: http://evil.localhost` và cookie phiên hợp lệ: 403; cổng giả không nhận yêu cầu nào. Cùng yêu cầu với `Origin: http://alpha.localhost`: được xử lý.
- `apiFetchCallsInternalGatewayWithTenantHost`: cổng giả ở `WALLET_WEB_GATEWAY_URL` nhận yêu cầu có `Host: alpha.localhost`, `Authorization` có token của phiên.
- `slowGatewayReturnsUpstreamTimeoutWithinConfiguredTime`: `WALLET_WEB_GATEWAY_TIMEOUT_MS=1000`, cổng giả trả lời sau 3 giây: `apiFetch` trả lỗi mã `UPSTREAM_TIMEOUT` trong không quá 1,5 giây.
- `slowTokenRefreshEndsWithCodedErrorWithinConfiguredTime`: `WALLET_WEB_IDENTITY_TIMEOUT_MS=1000`, điểm token giả trả lời sau 3 giây khi token đã hết hạn: `apiFetch` trả lỗi mã `DEPENDENCY_TIMEOUT` trong không quá 1,5 giây.
- `expiredAccessTokenIsRefreshedOnce`: hai lời gọi `apiFetch` đồng thời khi token đã hết hạn chỉ gây một lần làm mới.
- `refreshFailureEndsSessionAndRedirectsToLogin`.
- `apiFetchSendsAcceptLanguageOfActiveLocale`.

- [ ] **Step 3: Viết khung ứng dụng**

Mặc định tiếng Việt; có nút đổi ngôn ngữ. Thương hiệu của tenant (tên hiển thị) đọc từ file tenant. Kiểm cookie `Secure` dùng được ở `http://alpha.localhost` trên trình duyệt mà Playwright dùng; không được thì ghi kết quả và bật TLS cho lát theo tài liệu, không bỏ thuộc tính `Secure`.

- [ ] **Step 4: Cài trình duyệt của Playwright và viết kịch bản đăng nhập**

Đo ổ đĩa trước. Cài trình duyệt của Playwright vào ổ không phải ổ hệ thống, theo biến môi trường đã tra ở Step 1. Đo ổ đĩa sau. `apps/e2e/tests/login.spec.ts`, test `seededUserLogsInAndSeesDisplayName_IT02`: mở `E2E_SCHEME://E2E_BASE_HOST`, đăng nhập bằng `an` với mật khẩu đọc từ `E2E_CREDENTIALS_FILE`, thấy tên hiển thị của `an` và dòng môi trường thử nghiệm.

- [ ] **Step 5: Chạy test**

Run: `mise exec -- pnpm nx run-many -t lint typecheck test build -p wallet-web`
Expected: đạt; độ phủ không dưới ngưỡng. Run: `bash scripts/slice.sh up --all && mise exec -- pnpm nx e2e e2e`
Expected: `seededUserLogsInAndSeesDisplayName_IT02` đạt. Ghi mức dùng bộ nhớ của container `wallet-web`.

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add wallet web app with server-side login and two languages"
```

### Task 17: Ứng dụng ví: số dư, chuyển tiền, thông báo

**Files:**

- Create: `apps/wallet-web/src/app/[locale]/wallet/` (trang số dư), `.../transfer/` (biểu mẫu và server action), `.../notifications/` (danh sách), `src/api/` (kiểu sinh từ hai file OpenAPI), test cạnh mã, `changes/stage-1/units/17-wallet-web-features.md`

**Interfaces:**

- Consumes: `getSession`, `apiFetch` và kiểm `Origin` của Task 16; `messageFor` của Task 14; hai file OpenAPI của Task 3.
- Produces: các trang `/wallet`, `/transfer`, `/notifications` dưới tiền tố ngôn ngữ; server action `submitTransfer(formData): Promise<TransferFormState>`.

- [ ] **Step 1: Sinh kiểu từ OpenAPI**

Tra công cụ sinh kiểu TypeScript từ OpenAPI, khoá phiên bản. Kiểu sinh không commit.

- [ ] **Step 2: Viết test (hỏng trước)**

- `walletPageShowsBalanceFormattedForLocale_IT03`: 1.000.000 hiện theo quy ước số của từng ngôn ngữ, kèm đơn vị tiền.
- `transferFormShowsNewBalanceAfterSuccess_IT04`: cổng giả trả số dư 1.000.000, nhận lệnh chuyển 150.000 với 201, rồi trả số dư 850.000; sau khi gửi biểu mẫu, trang số dư hiện 850.000 và thông báo thành công có số tiền 150.000 và số ví nhận.
- `transferFormCreatesOneIdempotencyKeyPerSubmission_IT15`: khoá sinh khi biểu mẫu mở; bấm gửi hai lần liền nhau gửi cùng một khoá; sau khi thành công, biểu mẫu mới có khoá mới.
- `retryAfterNetworkErrorReusesTheKey_IT16`.
- `apiErrorCodeIsShownInActiveLanguage_IT06`: với mỗi mã của `contracts/errors/error-codes.yaml`, câu hiện ra bằng `messageFor(code, locale)` ở cả `vi` và `en`; mã lạ ra thông điệp chung, không ra mã thô.
- `submitTransferFromForeignOriginIsRejected`: gọi `submitTransfer` với `Origin: http://evil.localhost`: 403, cổng giả không nhận lệnh chuyển nào (0025 điểm 20).
- `amountFieldRejectsNonIntegerBeforeSubmit`: `1.5`, `abc`, `0`, `-1` và `9007199254740992` bị chặn trước khi gửi; `9007199254740991` được gửi.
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

Task này phải xong trước Task 26, vì chủ dự án cần danh sách quyền để tạo tài khoản IAM (thiết kế mục 15). Khi task đã merge, phiên điều phối gửi chủ dự án yêu cầu thứ nhất của chặng, gom mọi việc cần đứng tên chủ dự án mà lúc đó đã làm được. Các yêu cầu được gom lại, ít lần nhất có thể. Bản ghi NS cho tên miền con thuộc yêu cầu thứ hai, vì giá trị của nó chỉ có sau khi Task 27 Step 4 tạo vùng Route 53; phần cập nhật chính sách IAM, nếu Task 27 thấy thiếu quyền, cũng đi cùng yêu cầu đó.

**Files:**

- Create: `infra/aws/iam/agent-session-policy.json`, `infra/aws/iam/session-role-boundary.json` (ranh giới quyền cho mọi vai trò mà buổi dựng tạo), `infra/aws/iam/check-policy.sh`, `infra/aws/iam/README.md`, `docs/how-to/aws-session.md` (phần chuẩn bị), `changes/stage-1/units/18-aws-iam-and-cost.md`
- Modify: `docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md` (nếu giá đã đổi), `scripts/check.sh` (chạy `check-policy.sh`), `mise.toml` (công cụ đọc JSON cho script), `docs/how-to/run-checks.md`

**Interfaces:**

- Produces: một chính sách IAM chỉ gồm các hành động mà Task 26, 27, 28 cần, giới hạn theo vùng `ap-southeast-1` và theo nhãn tài nguyên của dự án ở chỗ dịch vụ cho phép; một ranh giới quyền `wallet-platform-session-boundary` mà mọi vai trò do buổi dựng tạo (vai trò của hàm chặn, vai trò của máy EC2) phải mang; danh sách việc chủ dự án làm, chia theo hai yêu cầu: yêu cầu thứ nhất (tạo người dùng IAM, tạo chính sách ranh giới từ file, gắn chính sách, xác nhận địa chỉ nhận cảnh báo, và cho biết nơi quản lý tên miền gốc có cho đặt bản ghi NS cho tên miền con không), yêu cầu thứ hai sau Task 27 Step 4 (đặt bản ghi NS, và cập nhật chính sách IAM nếu cần); bảng chi phí mỗi giờ đã đọc lại. Theo 0025 điểm 18, chính sách không có quyền nào cho CI đẩy image lên ECR.

- [ ] **Step 1: Liệt kê tài nguyên**

Từ thiết kế mục 7.2 và 12.2 và 0024: ngân sách và cảnh báo, hàm chặn và đường kích hoạt nó, nơi lưu trạng thái Terraform, VPC, subnet, Security Group, máy EC2, ổ EBS, Elastic IP, vùng Route 53 và bản ghi, kho ECR (đẩy image từ máy của agent trong buổi dựng, kéo từ máy EC2), quyền Systems Manager cho máy, vai trò của hàm chặn và của máy EC2. Thêm quyền đọc danh sách máy, ổ, snapshot, địa chỉ IP trong vùng mà không lọc theo nhãn, cho `leftovers` của Task 27. Không thêm tài nguyên thiết kế không nêu; nếu thấy thiếu một thứ bắt buộc (ví dụ đường từ cảnh báo ngân sách tới hàm chặn, điều 0024 ghi là thiết kế chưa nêu), báo phiên điều phối kèm đề xuất (0027).

- [ ] **Step 2: Tra quyền của từng dịch vụ**

Tra trang tham chiếu quyền của AWS cho từng dịch vụ: hành động cần cho tạo, đọc, xoá; hành động nào giới hạn được theo nhãn hoặc theo vùng. Ghi nguồn cho từng nhóm hành động. Với IAM, tra và trích nguồn cho: khoá điều kiện nào buộc một vai trò mới phải mang một ranh giới quyền đã định (ứng viên: `iam:PermissionsBoundary`) và áp được cho những hành động nào (tạo vai trò, gắn hay đặt chính sách cho vai trò); cách giới hạn `iam:PassRole` theo tên vai trò và theo dịch vụ nhận vai trò (ứng viên: `iam:PassedToService`); những hành động nào cho phép gỡ hoặc sửa ranh giới quyền. Không có khoá điều kiện nào buộc được ranh giới: dừng và báo, vì khi đó quyền tạo vai trò cho phép tự nâng quyền. Công cụ đọc JSON cho `check-policy.sh` (ví dụ `jq`): có trong registry của mise thì thêm vào `mise.toml`; không có thì ghi lại và dùng cách cài mà tài liệu công cụ nêu, khoá phiên bản.

- [ ] **Step 3: Viết test cho chính sách (hỏng trước)**

`infra/aws/iam/check-policy.sh` đọc hai file JSON và thoát 1, in câu lệnh vi phạm, khi:

- có `"Action": "*"`, hoặc `"Resource": "*"` ở một câu lệnh không nằm trong danh sách ngoại lệ ghi kèm lý do trong `README.md`;
- một câu lệnh cho phép tạo vai trò, gắn hay đặt chính sách cho vai trò mà không có điều kiện ranh giới quyền bằng `wallet-platform-session-boundary`;
- `iam:PassRole` có tài nguyên không giới hạn ở vai trò tên bắt đầu bằng `wallet-platform-`, hoặc không có điều kiện dịch vụ nhận vai trò thuộc Lambda và EC2;
- chính sách cho phép xoá, sửa phiên bản, hay gỡ ranh giới quyền khỏi vai trò, hoặc cho phép tạo người dùng IAM, khoá truy cập, hay gắn chính sách cho người dùng;
- ranh giới quyền cho phép bất kỳ hành động IAM nào.

Thêm bước "aws: iam policy checks" chạy script này vào `check.sh`. Chứng minh: một bản sao thử của chính sách với `iam:PassRole` trên `*` làm script thoát 1 và nêu câu lệnh đó.

- [ ] **Step 4: Viết chính sách và kiểm cú pháp**

Chỗ buộc phải dùng `*` thì ghi lý do và nguồn trong `README.md`. Kiểm cú pháp bằng công cụ mà tài liệu AWS nêu chạy được không cần tài khoản; nếu chỉ kiểm được khi có tài khoản thì ghi là chưa kiểm và kiểm ở Task 26. Run: `bash infra/aws/iam/check-policy.sh`. Expected: thoát 0.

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

- Create: `apps/e2e/tests/internal-transfer.spec.ts`, `apps/e2e/tests/session-security.spec.ts`, `apps/e2e/tests/public-notice.spec.ts`, `apps/e2e/tests/resilience.spec.ts`, `apps/e2e/fixtures/environment.ts` (lớp điều khiển môi trường: dừng và bật một thành phần), `apps/e2e/fixtures/environment-compose.ts` (bản cài cho lát Compose), `changes/stage-1/units/19-e2e.md`
- Modify: `apps/e2e/playwright.config.ts`, `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: project `e2e` và các biến `E2E_BASE_HOST`, `E2E_SCHEME`, `E2E_CREDENTIALS_FILE` của Task 16; lát đầy đủ bật bằng `bash scripts/slice.sh up --all` (Task 6; mục của từng service ở Task 6, 12, 13, 16).
- Produces: `mise exec -- pnpm nx e2e e2e` chạy mọi kịch bản với một lát đang chạy; thoát khác 0 khi một kịch bản hỏng. Interface `EnvironmentControl { stop(component: 'notification' | 'kafka' | 'wallet-ledger'): Promise<void>; start(component): Promise<void> }`, chọn bản cài bằng `E2E_ENVIRONMENT` (`compose` mặc định; Task 24 thêm `k8s`). Task 21, 24, 28 dùng lại các test này.

- [ ] **Step 1: Viết lớp điều khiển môi trường**

`environment-compose.ts` dừng và bật một container của lát bằng `docker compose` với đúng file của `deploy/compose/`, và chờ kiểm khoẻ có giới hạn thời gian. Test `composeControlStopsAndStartsNotification`: sau `stop('notification')`, `slice.sh status` báo container dừng; sau `start`, báo khoẻ.

- [ ] **Step 2: Viết kịch bản chính (hỏng trước)**

`internal-transfer.spec.ts`, một test `transferIsSeenByRecipient_IT02_IT03_IT04_IT05`: An đăng nhập ở tên miền con của tenant, thấy số dư mẫu, chuyển 150.000 cho số ví của Bình, thấy số dư giảm 150.000; Bình đăng nhập ở một ngữ cảnh trình duyệt khác, thấy số dư tăng 150.000 và một thông báo có số tiền đó. Test tính theo chênh lệch: đọc số dư của hai người trước khi chuyển và so sau khi chuyển, để chạy lại được trên một lát đã dùng.

- [ ] **Step 3: Viết kiểm tra phiên của 0019 và của giao diện công khai**

`session-security.spec.ts`: sau khi đăng nhập, không chuỗi nào trong `localStorage`, `sessionStorage`, `document.cookie` có dạng ba đoạn base64 ngăn bằng dấu chấm; cookie phiên có `HttpOnly`, `Secure`, `SameSite=Lax`; gọi thẳng cổng không có token nhận 401 `UNAUTHENTICATED`; cookie của `alpha` không được gửi tới tên máy của tenant khác.

`public-notice.spec.ts`, test `publicPagesShowTestNoticeAndNoSignUp_IT07_IT08`: trang chủ của ứng dụng ví và trang đăng nhập của Keycloak mà nó chuyển tới đều có dòng môi trường thử nghiệm, ở `vi` và ở `en`; không trang nào có liên kết đăng ký.

- [ ] **Step 4: Viết ba kiểm tra bền vững**

`resilience.spec.ts`, mọi việc dừng và bật đi qua `EnvironmentControl`:

- `doubleSubmitChargesOnce_IT16`: gửi cùng một lệnh hai lần với cùng khoá qua cổng; ví gửi bị trừ một lần.
- `notificationArrivesAfterNotificationServiceRestart_IT22`: dừng thành phần thông báo, chuyển tiền, bật lại, thông báo xuất hiện trong 60 giây.
- `transferWorksWhileKafkaRestarts`: dừng Kafka, chuyển tiền thành công, bật lại, thông báo tới trong 60 giây.

- [ ] **Step 5: Chạy ba lần liền (Proof IT-27 trên máy)**

Run: `bash scripts/slice.sh up --all && mise exec -- pnpm nx e2e e2e`
Expected: đạt ba lần liên tiếp. Test nào chập chờn thì sửa nguyên nhân, không thêm lần thử lại vô điều kiện. Dán đầu ra của lần thứ ba vào bản ghi dưới tiêu đề `### Proof IT-27 (máy)`.

- [ ] **Step 6: Đo bộ nhớ của lát đầy đủ, tài liệu, commit**

Ghi mức dùng bộ nhớ của từng container và tổng của lát đầy đủ (mục "Số đo của máy" của Global Constraints).

```bash
git commit -m "test: add end-to-end scenarios for internal transfer"
```

### Task 20: Một trace liền từ trình duyệt tới thông báo

**Topics:** `observability/observability-three-pillars`, `observability/opentelemetry`, `observability/opentelemetry-node-sdk`, `observability/tempo`

**Files:**

- Create: `deploy/compose/observability.yaml`, `deploy/observability/alloy/`, `deploy/observability/tempo/`, `apps/e2e/tests/trace.spec.ts`, cấu hình OpenTelemetry trong bốn thành phần, phần OpenTelemetry của trình duyệt trong `apps/wallet-web/src/telemetry/`, Route Handler `apps/wallet-web/src/app/telemetry/v1/traces/route.ts`, `changes/stage-1/units/20-tracing.md`
- Modify: `OutboxWriter`, `OutboxRelay` (mang ngữ cảnh trace), test `relayPublishesProtobufWithHeaders_IT20` của Task 10 (bỏ khẳng định "không có header `traceparent`"), bên nghe của Task 13, `apiFetch` của Task 16, `deploy/compose/services.yaml`, `scripts/slice.sh` (thêm `up --obs`), `deploy/versions.env`

**Interfaces:**

- Consumes: `outbox_event.trace_parent` (để trống từ Task 10); project `e2e` của Task 16; lát đầy đủ của Task 19.
- Produces: mọi thành phần gửi trace bằng OTLP tới Alloy; Alloy chuyển tới Tempo. Tên service trong trace: `wallet-web-browser` (span của trình duyệt), `wallet-web`, `api-gateway`, `wallet-ledger`, `notification`. Trình duyệt gửi span tới Route Handler `POST /telemetry/v1/traces` của ứng dụng ví cùng tên miền, Route Handler chuyển tiếp tới Alloy ở `WALLET_WEB_OTLP_FORWARD_URL` và áp kiểm `Origin` của Task 16; bộ thu không mở ra ngoài (0025 điểm 17). Ngữ cảnh trace đi qua HTTP bằng header `traceparent`. Qua outbox: `OutboxWriter` ghi `traceparent` của yêu cầu vào `outbox_event.trace_parent`; `OutboxRelay` mở cho mỗi hàng một span gửi có ngữ cảnh lưu trong hàng làm cha (hoặc liên kết, theo Step 1), và để instrumentation của bên phát Kafka đặt header `traceparent` từ span đó; relay không tự chép header.

- [ ] **Step 1: Tra tài liệu**

Tra và ghi nguồn cho từng câu:

- Hỗ trợ OpenTelemetry của phiên bản Spring Boot đang khoá (kể cả cho Spring Cloud Gateway và Spring for Apache Kafka).
- Instrumentation của bên phát Kafka trong cách gắn đã chọn cho Spring: có đặt `traceparent` từ span hiện hành không, và khi message đã có header `traceparent` thì nó thay hay thêm một header thứ hai. Câu trả lời quyết định relay chỉ mở span và để instrumentation đặt header (cách của Interfaces), và test `relayPublishesExactlyOneTraceparentHeader` giữ nguyên.
- Span gửi của relay nên là con của ngữ cảnh lưu trong hàng hay có liên kết span tới nó, theo quy ước ngữ nghĩa của OpenTelemetry cho messaging; ghi lựa chọn trong trang `opentelemetry`.
- OpenTelemetry cho Node và cho client Kafka đã chọn ở Task 13.
- Phần OpenTelemetry trong tài liệu Next.js của phiên bản đang khoá: span của `fetch` phía server có truyền `traceparent` sang cổng không (0019 ghi là chưa xác nhận); cách tạo span ở trình duyệt, gửi span qua một Route Handler cùng tên miền, và đưa ngữ cảnh của span trình duyệt vào yêu cầu Server Action để span phía server là con của nó. Không làm được với phiên bản Next.js đang khoá: dừng và báo (0025 điểm 17); không tự chuyển sang trace bắt đầu ở phía server.
- Grafana Alloy nhận OTLP và gửi tới Tempo; API tìm trace của Tempo.

- [ ] **Step 2: Viết test trace (hỏng trước)**

`trace.spec.ts`, `oneTraceSpansBrowserToNotification_IT23`: thực hiện một lệnh chuyển qua giao diện, lấy mã trace của lệnh đó từ span của trình duyệt, hỏi Tempo cho tới khi trace đủ hoặc hết 60 giây. Khẳng định: một mã trace duy nhất có span của cả năm tên service; span gốc của trace thuộc `wallet-web-browser`; span phía server của `wallet-web` là con của span trình duyệt; span của `api-gateway` là con cháu của span của `wallet-web` (0019 mục Confirmation); span của `wallet-ledger` là con cháu của span của `api-gateway`; span nghe Kafka của `notification` nối với span gửi của relay, và span gửi nối với ngữ cảnh lưu trong hàng outbox (là con, hoặc có liên kết span, theo Step 1).

- [ ] **Step 3: Gắn OpenTelemetry vào từng thành phần**

Địa chỉ nhận OTLP, tên service, tỉ lệ lấy mẫu là cấu hình. Khi bộ quan sát không chạy, các thành phần vẫn chạy bình thường (test: `slice.sh up --all` không có `--obs`, kịch bản chính của Task 19 vẫn đạt). Test `telemetryRouteRejectsForeignOrigin`: `POST /telemetry/v1/traces` với `Origin: http://evil.localhost` trả 403 và không chuyển gì tới Alloy giả.

- [ ] **Step 4: Giữ ngữ cảnh qua outbox**

Test (hỏng trước), Kafka và PostgreSQL thật:

- `outboxRowCarriesTraceParentOfRequest`: với một span đang mở khi gọi lệnh chuyển, `outbox_event.trace_parent` có cùng mã trace với span đó.
- `relayPublishesExactlyOneTraceparentHeader`: message đọc từ topic có đúng một header `traceparent`, và mã trace trong đó bằng mã trace trong `trace_parent` của hàng.
- `rowWithoutTraceParentIsStillPublished`: hàng có `trace_parent` trống (ghi trước khi có Task 20) vẫn được gửi, với một header `traceparent` của span gửi.

Sửa `relayPublishesProtobufWithHeaders_IT20` của Task 10 cùng lúc: khẳng định "không có header `traceparent`" mâu thuẫn với `relayPublishesExactlyOneTraceparentHeader`, nên đổi thành đúng một header `traceparent`; các khẳng định khác của test đó giữ nguyên.

- [ ] **Step 5: Chạy, đo, ghi**

Run: `bash scripts/slice.sh up --all --obs && mise exec -- pnpm nx e2e e2e`
Expected: `trace.spec.ts` đạt. Ghi mức dùng bộ nhớ của từng container và tổng của lát có bộ quan sát (mục "Số đo của máy" của Global Constraints). Nếu vượt khoảng 8 GB: áp điều thiết kế mục 3 cho phép (bộ quan sát ở chế độ một tiến trình), ghi số đo trước và sau.

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: trace one transfer from browser to notification"
```

### Task 21: Log gắn mã trace, metric và bảng theo dõi

**Topics:** `observability/prometheus`, `observability/loki`, `observability/grafana`, `observability/log-shipping-alloy`

**Files:**

- Create: `deploy/observability/loki/`, `deploy/observability/prometheus/`, `deploy/observability/grafana/provisioning/`, `deploy/observability/grafana/dashboards/internal-transfer.json`, `apps/e2e/tests/observability.spec.ts`, `changes/stage-1/units/21-logs-metrics-dashboard.md`
- Modify: `deploy/compose/observability.yaml`, cấu hình log của bốn thành phần

**Interfaces:**

- Produces: log dạng JSON có trường `trace_id`, `span_id`, `service`, `tenant_id`; metric HTTP của ba service phía sau có nhãn route và mã trạng thái; một bảng Grafana nạp từ file với ba hàng: tần suất, tỉ lệ lỗi, độ trễ theo phân vị, cho cổng, sổ cái và thông báo.

- [ ] **Step 1: Tra tài liệu**

Tra: Alloy thu log (từ container hay nhận OTLP) và gửi Loki; Prometheus nhận metric từ Alloy hay tự kéo; nạp nguồn dữ liệu và bảng cho Grafana bằng file; liên kết từ dòng log sang trace trong Grafana. Ghi nguồn và lý do chọn đường đi của log và metric.

- [ ] **Step 2: Viết test (hỏng trước)**

`observability.spec.ts`:

- `logsOfAllServicesCarryTheTraceId_IT24`: sau một lệnh chuyển, hỏi Loki theo mã trace: có ít nhất một dòng của mỗi service trên luồng.
- `logsNeverContainTokens`: không dòng log nào của lần chạy chứa chuỗi có dạng JWT hay header `Authorization`.
- `requestRateErrorRateAndLatencyAreQueryable_IT25`: 20 lệnh chuyển qua cổng: 10 lệnh thành công; 5 lệnh với số tiền lớn hơn số dư (422 `INSUFFICIENT_FUNDS`); 5 lệnh gửi trong lúc `wallet-ledger` bị dừng bằng `EnvironmentControl` của Task 19 (cổng trả 503 `UPSTREAM_UNAVAILABLE` hoặc 504 `UPSTREAM_TIMEOUT`), rồi bật lại `wallet-ledger`. Khẳng định: ba truy vấn mà bảng dùng trả dữ liệu khác rỗng cho cổng và sổ cái; tỉ lệ lỗi của cổng lớn hơn 0; tỉ lệ lỗi của sổ cái bằng 0, vì 5 lỗi 422 là lỗi của người gọi.
- `dashboardFileLoadsWithoutErrors`: API của Grafana trả bảng với đủ ba hàng.

- [ ] **Step 3: Cấu hình log, metric, bảng**

Tỉ lệ lỗi chỉ đếm câu trả lời 5xx; lỗi 4xx do người gọi không tính là lỗi của service. Ghi định nghĩa trong trang `observability-three-pillars`.

- [ ] **Step 4: Chạy, đo bộ nhớ, tài liệu, commit**

Run: `bash scripts/slice.sh up --all --obs && mise exec -- pnpm nx e2e e2e`
Expected: `observability.spec.ts` đạt. Ghi mức dùng bộ nhớ của các container mới và tổng của lát (mục "Số đo của máy" của Global Constraints).

```bash
git commit -m "feat: add trace-correlated logs, metrics and a RED dashboard"
```

### Task 22: Image container và quét bằng Trivy

**Topics:** `cicd/trivy`

**Files:**

- Create: các `.dockerignore`, `scripts/images.sh`, `docs/architecture/09-decisions/00NN-container-image-build.md`, `changes/stage-1/units/22-images-trivy.md`
- Modify: `services/wallet-ledger/Dockerfile`, `services/api-gateway/Dockerfile`, `services/notification/Dockerfile`, `apps/wallet-web/Dockerfile` (bản tối thiểu của Task 6, 12, 13, 16), `mise.toml`, `deploy/compose/services.yaml` (dùng image do `images.sh` dựng), `deploy/versions.env`, `scripts/check.sh`, `docs/how-to/run-checks.md`, `CLAUDE.md`

**Interfaces:**

- Consumes: bốn Dockerfile tối thiểu và mục của chúng trong `deploy/compose/services.yaml`.
- Produces: `bash scripts/images.sh build|scan [<tên>]`. `build` dựng bốn image với tên `wallet-platform/<thành phần>` và nhãn là mã commit; `scan` chạy Trivy trên từng image và thoát khác 0 khi có lỗ hổng từ mức đã chọn trở lên có bản vá. Task 23, 25, 28 dùng đúng tên image này.

- [ ] **Step 1: Chọn cách dựng image bằng trang quyết định**

Tra tài liệu Spring Boot về dựng image (Dockerfile với jar tách lớp, hay buildpack), tài liệu Next.js về đầu ra chạy độc lập, tài liệu Docker về dựng nhiều giai đoạn, và image nền chính thức cho Java và Node. Yếu tố: kích thước, chạy bằng người dùng không phải root, dựng lại được, thời gian dựng trên CI. Ghi nguồn. Viết lại bốn Dockerfile tối thiểu theo cách đã chọn; trang quyết định ghi bản tối thiểu khác bản cuối ở đâu.

- [ ] **Step 2: Tra Trivy và thêm vào `mise.toml`**

Tra các lệnh con quét image, quét cấu hình, mức nghiêm trọng, cờ chỉ báo lỗi khi có bản vá, file bỏ qua. Mức chặn và lý do ghi trong trang `trivy`.

- [ ] **Step 3: Viết kiểm tra cho image (hỏng trước)**

Trong `images.sh`, sau khi dựng: mỗi image chạy bằng người dùng không phải root; không image nào chứa file `.env`, khoá hay thư mục `.git`; mỗi image khởi động và trả lời kiểm khoẻ trong giới hạn thời gian.

- [ ] **Step 4: Viết Dockerfile, dựng, quét**

Run: `bash scripts/images.sh build && bash scripts/images.sh scan`
Expected: thoát 0. Có phát hiện: nâng image nền hoặc thư viện; chỉ thêm vào file bỏ qua khi có lý do ghi kèm từng mục và ngày xem lại.

- [ ] **Step 5: Chứng minh Trivy bắt được**

Dựng một image thử từ một image nền cũ có lỗ hổng đã biết (chọn theo cơ sở dữ liệu của Trivy, ghi nguồn). Expected: `scan` thoát khác 0. Xoá image thử.

- [ ] **Step 6: Lát chạy bằng image, E2E, đo ổ đĩa, tài liệu, commit**

Run: `bash scripts/slice.sh up --all && mise exec -- pnpm nx e2e e2e`
Expected: đạt với image vừa dựng. Ghi kích thước từng image và kết quả so với ngưỡng ổ đĩa.

```bash
git commit -m "build: add container images and trivy scanning"
```

### Task 23: Helm chart

**Topics:** `platform/helm`

**Files:**

- Create: `deploy/helm/wallet-ledger/`, `deploy/helm/api-gateway/`, `deploy/helm/notification/`, `deploy/helm/wallet-web/`, `deploy/helm/slice/` (chart gom, có `values.yaml`, `values-local.yaml`, mẫu ConfigMap `tenants` và ConfigMap `sample-data`), `deploy/helm/check-rendered.sh` (kiểm đầu ra đã dựng), `deploy/test/helm-tenants.test.ts`, `docs/architecture/09-decisions/00NN-stateful-dependencies-on-kubernetes.md`, `changes/stage-1/units/23-helm-charts.md`
- Modify: `mise.toml`, `scripts/check.sh`, `docs/how-to/run-checks.md`

**Interfaces:**

- Consumes: lược đồ `deploy/tenants/tenants.schema.json` và `sample-data.yaml` của Task 5; tên image của Task 22; phiên bản image bên thứ ba trong `deploy/versions.env`.
- Produces: `helm upgrade --install slice deploy/helm/slice -f <values>` dựng toàn bộ lát trên một cụm. Giá trị bắt buộc: `global.domain` (tên miền gốc của lát; tenant nằm ngay dưới nó), `global.tenants[]` (mỗi mục `id`, `displayName`, `audience`, `webClientId`), `global.image.registry`, `global.image.tag`, `global.thirdPartyImages.<tên>` (Keycloak, PostgreSQL, Kafka, MongoDB, Traefik nếu chart dựng nó). Chart dựng từ `global.tenants[]` và `global.domain` một ConfigMap chứa file tenant đúng lược đồ (`host` = `<id>.<global.domain>`, `issuer` = `<scheme>://<host>/realms/<id>`, `issuerInternalUrl` = địa chỉ Service của Keycloak trong cụm), gắn vào mọi pod ở đường dẫn đặt trong `WALLETPLATFORM_TENANTS_FILE` (0025 điểm 21). Bí mật không nằm trong file values được commit; chart đọc từ Secret có tên cấu hình được, và `scripts/cluster.sh` (Task 24) tạo Secret đó từ giá trị sinh ngẫu nhiên. Không file nào trong `deploy/helm/` ghi tên hay nhãn image của bên thứ ba; script dựng (Task 24, 28) chuyển chúng từ `deploy/versions.env` vào `global.thirdPartyImages`.
- Produces: `HTTPRoute` của Keycloak chỉ chuyển tới Keycloak các đường dẫn `/realms/<id>` của từng tenant trong `global.tenants[]` và tài nguyên của theme; không có route cho `/admin` hay `/realms/master`.
- Produces: file nằm ngoài chart (`deploy/tenants/sample-data.yaml`, file realm trong `deploy/keycloak/realms/`, theme trong `deploy/keycloak/themes/wallet-platform/`) vào cụm mà không chép vào `deploy/helm/`; cách làm theo Step 2. Giá trị Helm cho dữ liệu mẫu của sổ cái: `global.sampleData.file` (nội dung của `sample-data.yaml`, chart dựng ConfigMap `sample-data` từ nó và gắn vào pod ở đường dẫn trong `WALLETPLATFORM_SAMPLE_DATA_FILE`), `walletLedger.sampleData.enabled` và `walletLedger.sampleData.tenants` (chart chuyển thành `walletplatform.sample-data.enabled` và `walletplatform.sample-data.tenants` của sổ cái); `values-local.yaml` bật cho `alpha`. Giá trị công khai của gốc tenant: `global.publicScheme`, `global.publicPort` (lựa chọn 20).

- [ ] **Step 1: Chọn cách chạy PostgreSQL, Kafka, Keycloak, MongoDB, registry trong cụm bằng trang quyết định**

Phương án phải xét: chart do chính dự án đó phát hành, operator, và chart tự viết tối thiểu dùng image chính thức. Tra trang chính thức của từng dự án về cách cài trên K8s và điều kiện giấy phép, phí của nguồn chart. Yếu tố: bộ nhớ trong lát 8 GB, một bản sao là đủ ở chặng 1, cùng image với lát Compose, không phụ thuộc kho chart có thể đổi điều khoản. Ghi nguồn.

- [ ] **Step 2: Tra Helm và công cụ kiểm manifest, thêm vào `mise.toml`**

Tra `helm lint`, `helm template`, test của chart, và một công cụ kiểm manifest theo lược đồ của K8s. Tra cách `HTTPRoute` của Gateway API khớp đường dẫn theo tiền tố và theo đúng giá trị, và đường dẫn tài nguyên theme mà trang đăng nhập của Keycloak tải (để route cho nó mà không mở `/admin`). Ghi nguồn.

Tra thêm trong tài liệu Helm: cách đưa file nằm ngoài thư mục chart vào cụm. Trang "Accessing Files Inside Templates" (đọc 2026-12-12) ghi "The `.Files` object only exposes files packaged with the chart" và "Charts must be smaller than 1M because of the storage limitations of Kubernetes objects"; trang `helm upgrade` ghi "You can use '--set-file' to set individual values from a file". Mặc định theo tài liệu: script dựng (Task 24, 28) truyền `sample-data.yaml` và từng file realm bằng `--set-file` (ví dụ `--set-file global.sampleData.file=deploy/tenants/sample-data.yaml`), chart dựng ConfigMap từ các giá trị đó. Theme là một thư mục nhiều file: tra xem truyền từng file bằng `--set-file` hay một cách khác mà tài liệu Helm hoặc Keycloak nêu, rồi chọn và ghi lý do. Kiểm kích thước của bản phát hành theo giới hạn trên. Không cách nào tránh được việc chép file vào chart: dừng và báo.

- [ ] **Step 3: Viết kiểm tra (hỏng trước), thêm vào `check.sh`**

- `helm lint` mọi chart.
- `helm template` với `values-local.yaml` rồi kiểm lược đồ: không lỗi.
- `deploy/helm/check-rendered.sh` kiểm đầu ra đã dựng: mọi Deployment có kiểm sẵn sàng và kiểm sống, có yêu cầu và giới hạn tài nguyên, chạy không phải root; không manifest nào chứa giá trị bí mật dạng chữ; mọi tên máy đều suy ra từ `global.domain`; không `HTTPRoute` nào có đường dẫn bắt đầu bằng `/admin` hay `/realms/master`, và mọi đường dẫn tới Keycloak bắt đầu bằng `/realms/<id>` của một tenant trong values hoặc là đường dẫn tài nguyên theme đã tra.
- Không file nào trong `deploy/helm/` khớp với tên image của bên thứ ba có nhãn (ví dụ `postgres:` hay `quay.io/`), kiểm bằng tìm chuỗi theo danh sách tên trong `deploy/versions.env`; thiếu `global.thirdPartyImages.<tên>` thì `helm template` hỏng với thông báo nêu khoá.
- `deploy/test/helm-tenants.test.ts`, test `renderedTenantsFileMatchesSchema`: dựng chart với `values-local.yaml`, lấy file tenant từ ConfigMap, kiểm theo `tenants.schema.json`; `issuer` của `alpha` bằng `http://alpha.localhost/realms/alpha`.
- Dựng với `global.domain` đổi thành một giá trị khác: không còn chuỗi `localhost` nào trong đầu ra (kiểm việc không viết cứng tên miền).

- [ ] **Step 4: Viết chart**

Route của lớp biên (`Gateway`, `HTTPRoute`) nằm trong chart `slice` nhưng tắt được bằng giá trị; Task 24 bật và kiểm. Chứng minh `check-rendered.sh` bắt được: một bản sao thử của values thêm route `/admin` làm script thoát 1 và nêu route đó.

- [ ] **Step 5: Kiểm, tài liệu, commit**

Run: `bash scripts/check.sh`
Expected: thoát 0, có bước mới của Helm.

```bash
git commit -m "build: add helm charts for the slice"
```

### Task 24: Lát chạy trên K8s trên máy, sau lớp biên Gateway API

**Topics:** `platform/kubernetes`

**Files:**

- Create: `deploy/k3d/cluster.yaml`, `scripts/cluster.sh`, `deploy/helm/slice/templates/gateway.yaml`, `httproutes.yaml`, `deploy/helm/slice/values-edge-check.yaml` (thêm tenant `beta` vào `global.tenants[]` và bật điểm cuối chẩn đoán, chỉ dùng cho kiểm lớp biên), `apps/e2e/fixtures/environment-k8s.ts`, `deploy/test/slice-prune.test.ts`, `docs/how-to/run-on-local-kubernetes.md`, `changes/stage-1/units/24-local-kubernetes.md`
- Modify: `mise.toml` (k3d, kubectl), `deploy/versions.env` (phiên bản k3s, một nơi cho cả máy và EC2), `scripts/slice.sh` (thêm `disk-usage` và `prune`), `scripts/seed-identity.sh` (đích `k3d`), `apps/e2e/fixtures/environment.ts` (chọn bản cài `k8s`), `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: chart của Task 23; image của Task 22; các kịch bản E2E và `EnvironmentControl` của Task 19; `seed-identity.sh` của Task 5; điểm cuối chẩn đoán của Task 12.
- Produces: `bash scripts/cluster.sh create|deploy|status|delete`. `create` tạo cụm k3d với image k3s đúng phiên bản trong `deploy/versions.env`; `deploy [-f <values thêm>]` đưa image vào cụm, sinh giá trị còn thiếu vào `deploy/.secrets/k3d.env` (git bỏ qua; `cluster.sh` là nơi sinh duy nhất của file này, dùng hàm của `scripts/lib/secrets.sh`) rồi tạo Secret từ file đó, chuyển phiên bản image bên thứ ba từ `deploy/versions.env` vào `global.thirdPartyImages`, cài chart `slice`, rồi chạy `bash scripts/seed-identity.sh k3d` (đích `k3d` viết ở task này). `seed-identity.sh k3d` gọi Admin API của Keycloak qua một port-forward tới Service của Keycloak trong cụm, không qua lớp biên, vì lớp biên chặn `/admin` (Step 1 tra); biến `K3S_VERSION` trong `deploy/versions.env` là giá trị Task 27 dùng cho `INSTALL_K3S_VERSION`.
- Produces: `bash scripts/slice.sh disk-usage` in tổng dung lượng image, volume và bộ đệm dựng của dự án (chỉ tính thứ của dự án: tên bắt đầu bằng `wallet-platform` và image trong `deploy/versions.env`; lệnh đo do Step 1 tra chọn), và kết quả so chỗ trống của ổ chứa dữ liệu Docker với ngưỡng của thiết kế mục 3 (đạt hay dưới ngưỡng, không in con số chỗ trống, để đầu ra dán được vào bản ghi theo mục "Số đo của máy" của Global Constraints); `bash scripts/slice.sh prune --dry-run` in những gì sẽ bị dọn (image của dự án không còn được dùng, image bên thứ ba không còn trong `deploy/versions.env`, volume của lát đã tắt) mà không xoá; `prune` không có `--dry-run` chỉ chủ dự án chạy (CLAUDE.md: agent không dọn dữ liệu Docker).
- Produces: `EnvironmentControl` bản `k8s`, chọn bằng `E2E_ENVIRONMENT=k8s`, dừng và bật thành phần bằng cách đổi số bản sao của Deployment hoặc StatefulSet.

- [ ] **Step 1: Tra tài liệu**

Tra tài liệu k3d (file cấu hình cụm, mở cổng ra máy, nạp image vào cụm), tài liệu k3s về Traefik có sẵn và `HelmChartConfig`, tài liệu Traefik về bật nhà cung cấp Gateway API, và đặc tả `Gateway`, `HTTPRoute`. 0022 ghi một điểm chưa khớp phiên bản giữa Traefik trong k3s và báo cáo conformance; kiểm ở Step 4. Tra tài liệu Docker về cách đo dung lượng image, volume và bộ đệm dựng chỉ của dự án (lệnh nào cho số theo từng đối tượng và lọc được theo tên; tài liệu quyết định lệnh, kế hoạch không chọn trước), và các lệnh dọn có chế độ chạy thử; lệnh nào không có chế độ chạy thử thì `prune --dry-run` tự liệt kê bằng lệnh đọc. Tra cách `kubectl port-forward` mở một cổng trên máy tới Service của Keycloak trong cụm, để `seed-identity.sh k3d` gọi Admin API mà không cần route công khai; mặc định là port-forward, không bao giờ là một route qua lớp biên. Ghi nguồn.

- [ ] **Step 2: Đo ổ đĩa và bộ nhớ trước**

Lát Compose phải tắt trước khi tạo cụm. Ghi kết quả so với ngưỡng ổ đĩa (mục "Số đo của máy" của Global Constraints).

- [ ] **Step 3: Tạo cụm và triển khai**

Run: `bash scripts/cluster.sh create && bash scripts/cluster.sh deploy && bash scripts/cluster.sh status`
Expected: mọi pod sẵn sàng. `kubectl version` in phiên bản server bằng `K3S_VERSION`. `seed-identity.sh k3d` chạy lần hai không báo lỗi và không đổi gì.

- [ ] **Step 4: Kiểm lớp biên (0022 mục Confirmation; Proof IT-10)**

Run: `bash scripts/cluster.sh deploy -f deploy/helm/slice/values-edge-check.yaml`, rồi:

- `kubectl get gatewayclass`: lớp của Traefik ở trạng thái được chấp nhận.
- `Gateway` và mọi `HTTPRoute` của lát có điều kiện `Accepted` và `Programmed` hoặc `ResolvedRefs` là `True`.
- `GET /internal/diagnostics/host` qua lớp biên với tên máy của `alpha` và của `beta`: mỗi câu trả lời có `host` bằng đúng tên máy đã gửi.
- Gửi `X-Forwarded-Host` của `beta` kèm tên máy của `alpha`: câu trả lời có `host` của `alpha` (Review Focus 4, ở mức hệ thống).
- `GET /admin/` và `GET /realms/master/` qua lớp biên với tên máy của `alpha`: 404, không phải trang của Keycloak.

Dán lệnh và kết quả vào bản ghi dưới tiêu đề `### Proof IT-10`. Rồi chạy lại `bash scripts/cluster.sh deploy` không có values thêm. Expected: `GET /internal/diagnostics/host` trả 404. Một kiểm tra không đạt: dừng, ghi kết quả, báo; không tự đổi bản cài Gateway API.

- [ ] **Step 5: Chạy E2E trên cụm**

Run: `E2E_ENVIRONMENT=k8s E2E_BASE_HOST=alpha.<global.domain của cụm> E2E_CREDENTIALS_FILE=deploy/.secrets/k3d.env mise exec -- pnpm nx e2e e2e` (tên máy thật lấy từ `values-local.yaml`).
Expected: mọi kịch bản của Task 19 đạt; các kiểm tra bền vững dừng và bật pod qua `EnvironmentControl` bản `k8s`.

- [ ] **Step 6: Đo bộ nhớ (0021 mục Confirmation) và ổ đĩa sau khi có đủ image của chặng 1 (thiết kế mục 3)**

Ghi mức dùng bộ nhớ của các container nút k3d khi lát và bộ quan sát đang chạy, và `kubectl top pod` của Traefik (mục "Số đo của máy" của Global Constraints). Vượt khoảng 8 GB: chạy bộ quan sát bằng Compose ngoài cụm như thiết kế mục 3 cho phép, ghi số đo trước và sau.

Lúc này mọi image của chặng 1 đã được kéo hoặc dựng. Test `pruneDryRunDeletesNothing` trong `deploy/test/slice-prune.test.ts`: đếm image và volume của dự án (chỉ đối tượng có tên bắt đầu bằng `wallet-platform`, để test khác chạy song song tạo hay xoá container thử không đổi kết quả), chạy `slice.sh prune --dry-run`, đếm lại: hai số bằng nhau, và đầu ra liệt kê image thử `wallet-platform/prune-probe` mà test tạo trước đó; test xoá đúng image thử đó khi xong. Run: `bash scripts/slice.sh disk-usage`. Expected: in tổng dung lượng của dự án và kết quả so với ngưỡng. Ghi tổng dung lượng của dự án vào bản ghi và vào `docs/how-to/run-the-slice.md` (con số của dự án, không phải dung lượng ổ của máy), cùng lệnh dọn định kỳ `bash scripts/slice.sh prune --dry-run` rồi `prune` do chủ dự án chạy.

- [ ] **Step 7: Xoá cụm, tài liệu, commit**

Run: `bash scripts/cluster.sh delete`
Expected: không còn container hay volume của cụm. Ghi ngày của lần chạy đạt gần nhất vào đầu `docs/how-to/run-on-local-kubernetes.md` (thiết kế mục 7.1), theo dạng "Lần chạy đạt gần nhất: YYYY-MM-DD, commit `<mã>`".

```bash
git commit -m "feat: run the slice on local kubernetes behind gateway api"
```

### Task 25: CI cho chặng 1

**Files:**

- Create: `.github/workflows/e2e.yml` (hoặc job mới trong `ci.yml`, chọn và ghi lý do), `docs/architecture/09-decisions/00NN-ci-image-registry.md`, `changes/stage-1/units/25-ci.md`
- Modify: `.github/workflows/ci.yml`, `scripts/check.sh`, `docs/how-to/run-checks.md`, `CLAUDE.md`

**Interfaces:**

- Produces: trên pull request: build và test phần bị ảnh hưởng (gồm test tích hợp với container và contract test), Trivy quét cấu hình và image bị ảnh hưởng, kịch bản E2E trên lát Compose. Trên `main`: đẩy image có nhãn là mã commit lên registry của GitHub (`ghcr.io/<chủ repo>/wallet-platform/<thành phần>`) theo 0025 điểm 18; CI không có quyền nào trên AWS. Hai kiểm tra bắt buộc `check` và `gitleaks` giữ nguyên tên. Task 28 chép image từ đây sang ECR trong buổi dựng.

- [ ] **Step 1: Ghi cách đẩy image bằng trang quyết định**

0025 điểm 18 đã chọn registry của GitHub cho chặng 1; trang quyết định `00NN-ci-image-registry.md` ghi lựa chọn đó, phương án bị loại (CI đẩy thẳng lên ECR qua OIDC) và lý do (ECR chỉ nhận image trong buổi dựng, sau hàng rào của Task 26). Tra và ghi nguồn: quyền tối thiểu của `GITHUB_TOKEN` để đẩy lên registry của GitHub; image của repo công khai có công khai mặc định không, và có cần đặt gì để máy EC2 hay máy của agent kéo được; pull request từ fork có đẩy được không. Image không kéo được mà không có khoá: dừng và báo, vì Task 28 cần kéo.

- [ ] **Step 2: Tra giới hạn của máy chạy CI**

Tra tài liệu GitHub về bộ nhớ, ổ đĩa và Docker trên máy chạy `ubuntu-latest` cho repo công khai. Lát đầy đủ không vừa thì job E2E chạy lát không có bộ quan sát; ghi rõ test nào vì thế chỉ chạy trên máy.

- [ ] **Step 3: Viết workflow**

Action của bên thứ ba ghi bằng mã commit đầy đủ kèm comment phiên bản. Job E2E tải log của lát lên làm tệp đính kèm khi hỏng. Job đẩy image chỉ chạy trên `main` và có quyền tối thiểu.

- [ ] **Step 4: Chứng minh từng cổng chặn được (Proof IT-21, Proof IT-26)**

Bốn pull request thử, mỗi cái một lỗi cố ý: một test tích hợp hỏng; một thay đổi phá hợp đồng sự kiện (mapper bỏ không gán `recipient_subject`, như Task 15 Step 4); một kịch bản E2E hỏng; một image có lỗ hổng. Expected: mỗi cái làm đúng một job hỏng với thông báo chỉ ra nguyên nhân. Dán liên kết bốn lần chạy vào bản ghi: lần phá hợp đồng dưới tiêu đề `### Proof IT-21`, cả bốn dưới tiêu đề `### Proof IT-26`; đóng không merge.

- [ ] **Step 5: Đo thời gian và ghi**

Thời gian của `check` và của job E2E trên một pull request chỉ sửa tài liệu, một pull request sửa sổ cái, và một pull request sửa hợp đồng. Nếu `check` vượt 15 phút: ghi lại và đề xuất cách giảm (lưu đệm, tách job), không tắt bước nào.

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "ci: test affected projects, scan images and run end-to-end checks"
```

---

## Tuần 5: AWS, tài liệu, đóng chặng, kế hoạch chặng 2

### Task 26: Hàng rào chi phí trên AWS

**Topics:** `aws-iac/terraform`, `aws-iac/aws-cost-management`, `aws-iac/aws-lambda`

**Files:**

- Create: `infra/aws/guardrails/` (`versions.tf`, `variables.tf`, `budget.tf`, `stop_function.tf`, `outputs.tf`, mã của hàm chặn trong `function/` kèm test), `infra/aws/README.md`, `docs/architecture/09-decisions/00NN-budget-stop-function.md`, `changes/stage-1/aws-sessions.md` (bảng các buổi dùng AWS: ngày, việc, thời lượng, chi phí ước tính, chi phí thật khi có), `changes/stage-1/units/26-aws-guardrails.md`
- Modify: `mise.toml` (Terraform theo 0023, và công cụ của ngôn ngữ hàm chặn nếu cần), `scripts/check.sh` (`terraform fmt -check`, `terraform validate`, test của hàm chặn), `.gitignore`, `docs/how-to/aws-session.md`, `docs/how-to/run-checks.md`

**Interfaces:**

- Consumes: tài khoản IAM quyền hẹp do chủ dự án tạo từ chính sách và ranh giới quyền của Task 18 (yêu cầu gửi khi Task 18 đã merge). Chưa có tài khoản: làm tới hết Step 4 rồi dừng, báo.
- Produces: ngân sách tháng 20 USD có cảnh báo ở 50% và 80%; ở 100% hàm chặn chạy, theo đường kích hoạt mà Step 1 tìm thấy trong tài liệu AWS; hàm chặn dừng và huỷ mọi tài nguyên mang nhãn của dự án mà buổi dựng tạo ra; nhãn chuẩn `project = wallet-platform` và `lifecycle = session` hoặc `permanent`. Vai trò của hàm có tên bắt đầu bằng `wallet-platform-` và mang ranh giới `wallet-platform-session-boundary`. Biến `alert_email`, `project_domain` nhận từ file biến bị git bỏ qua. `changes/stage-1/aws-sessions.md` ghi mọi buổi dùng AWS từ buổi đầu ở Task 26 (thiết kế mục 7.2); Task 27, 28 thêm dòng.

- [ ] **Step 1: Tra tài liệu, chọn ngôn ngữ của hàm chặn**

Tra và ghi nguồn cho từng câu:

- AWS Budgets: cảnh báo, hành động, độ trễ của dữ liệu chi phí so với thời điểm tiêu. Độ trễ phải ghi rõ: hàm chặn ở 100% không thay cho việc huỷ sau mỗi buổi.
- Đường từ ngân sách vượt 100% tới Lambda: hành động của Budgets có gọi Lambda trực tiếp không, hay cần thông báo qua một dịch vụ trung gian (ứng viên: SNS) rồi Lambda đăng ký nhận. Terraform dựng đúng đường mà tài liệu nêu; tài liệu không nêu đường nào: dừng và báo.
- Quyền tối thiểu của hàm.
- Nơi lưu trạng thái Terraform và cách khoá trạng thái của phiên bản Terraform đang khoá; provider AWS (0023 ghi phiên bản đã tra).
- Ngôn ngữ của hàm chặn: những runtime Lambda đang được hỗ trợ, và mỗi ứng viên cần thêm công cụ nào vào `mise.toml` để viết và test. Mặc định: ngôn ngữ cần ít công cụ mới nhất so với những gì repo đã có (Java, Node). Trang quyết định `00NN-budget-stop-function.md` ghi lựa chọn, các phương án và nguồn.

Tạo `changes/stage-1/aws-sessions.md` với tiêu đề cột và dòng của Task 26 (thời điểm bắt đầu ghi ở Step 5).

- [ ] **Step 2: Viết test của hàm chặn (hỏng trước), không cần AWS**

Với client AWS giả: `stopsAndTerminatesOnlyResourcesTaggedForThisProject`; `leavesPermanentResourcesAlone` (vùng Route 53, kho trạng thái, kho ECR mang `lifecycle = permanent`); `isIdempotentWhenNothingIsRunning`; `reportsWhatItDidInItsLog`; `aFailureOnOneResourceDoesNotStopTheRest`. Test chạy trong `check.sh` qua Nx.

- [ ] **Step 3: Viết Terraform và hàm**

Không tên miền, mã tài khoản hay email nào trong file được commit.

- [ ] **Step 4: Kiểm tĩnh**

Run: `mise exec -- terraform -chdir=infra/aws/guardrails fmt -check && mise exec -- terraform -chdir=infra/aws/guardrails validate` (tra cú pháp cờ của phiên bản đang khoá trước khi chạy) và `mise exec -- trivy config infra/aws`.
Expected: không lỗi. Phát hiện của Trivy: sửa, hoặc ghi lý do bỏ qua từng mục.

- [ ] **Step 5: Áp lên AWS**

Đây là hành động đầu tiên trên AWS. Phiên điều phối báo chủ dự án trước khi bắt đầu; không chờ duyệt (0027). Chạy `plan`, dán bản tóm tắt đã che theo Global Constraints (mã tài khoản, ARN, tên miền của dự án, email, địa chỉ IP công khai, đường dẫn thư mục người dùng), phiên điều phối đối chiếu bản tóm tắt với Step 3 và trần 20 USD rồi mới cho `apply`. Expected: ngân sách và hai cảnh báo có trong tài khoản; email xác nhận đăng ký cảnh báo tới địa chỉ của chủ dự án (việc bấm xác nhận nằm trong yêu cầu đã gom ở Task 18). Sau bước này phiên điều phối báo chủ dự án thời gian và chi phí.

- [ ] **Step 6: Thử hàm chặn thật**

Tạo một tài nguyên thử rẻ nhất mang nhãn `lifecycle = session`, gọi hàm chặn bằng tay với một sự kiện mẫu có dạng mà đường kích hoạt của Step 1 gửi tới. Expected: tài nguyên thử bị huỷ; tài nguyên `permanent` còn nguyên. Ghi thời gian và chi phí ước tính của bước này vào bản ghi và thêm dòng vào `changes/stage-1/aws-sessions.md`.

- [ ] **Step 7: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add AWS budget alerts and a budget stop function"
```

### Task 27: Hạ tầng của một buổi dựng: mạng, máy k3s, tên miền, kho image

**Topics:** `aws-iac/aws-vpc-security-group`, `aws-iac/aws-ec2-ebs-elastic-ip`, `aws-iac/aws-route53`, `aws-iac/aws-systems-manager`, `aws-iac/aws-ecr`, `platform/linux-server`

**Files:**

- Create: `infra/aws/session/` (`versions.tf`, `variables.tf`, `network.tf`, `instance.tf`, `dns.tf`, `outputs.tf`, `user-data.sh.tftpl`), `infra/aws/permanent/` (`versions.tf`, `variables.tf`, vùng Route 53, kho ECR cho bốn image với quy tắc vòng đời, và Elastic IP nếu chủ dự án chọn giữ địa chỉ ở 0024), `infra/aws/check-plan.sh` (kiểm tĩnh trên đầu ra của `terraform plan`), `scripts/aws-session.sh`, `docs/architecture/09-decisions/00NN-tls-for-tenant-subdomains.md`, `changes/stage-1/units/27-aws-session-infra.md`
- Modify: `docs/how-to/aws-session.md`, `scripts/check.sh`, `changes/stage-1/aws-sessions.md`

**Interfaces:**

- Consumes: nhãn và hàm chặn của Task 26; `K3S_VERSION` của Task 24; loại máy và cách giữ địa chỉ IPv4 của 0024; ranh giới quyền của Task 18.
- Produces: biến Terraform `instance_type` (mặc định `t3a.xlarge`), `cpu_credits` (mặc định `standard`), `keep_public_ip` (mặc định theo lựa chọn của chủ dự án ở 0024; chưa chọn thì `false`, tức trả địa chỉ cuối buổi), `ecr_keep_images` (số image giữ lại mỗi kho, mặc định 3). Kho ECR mang `lifecycle = permanent`, quy tắc vòng đời giữ không quá `ecr_keep_images` image mỗi kho; vai trò của máy EC2 có tên bắt đầu bằng `wallet-platform-` và mang ranh giới `wallet-platform-session-boundary`.
- Produces: `bash scripts/aws-session.sh up [--network-only]|status|down|leftovers`. `up` dựng hạ tầng và chờ k3s sẵn sàng; `up --network-only` chỉ dựng VPC, subnet và Security Group, không dựng máy và không tạo bản ghi DNS (chưa có địa chỉ nào để bản ghi trỏ tới); `down` huỷ mọi thứ mang `lifecycle = session`; `leftovers` liệt kê, trong vùng `ap-southeast-1` và không lọc theo nhãn, mọi máy EC2 chưa ở trạng thái đã huỷ, mọi ổ EBS, mọi snapshot do tài khoản sở hữu, mọi địa chỉ IPv4 công khai đã cấp (Elastic IP) và mọi giao diện mạng có địa chỉ công khai, cùng mọi tài nguyên mang nhãn dự án; thoát khác 0 nếu còn thứ gì ngoài danh sách thường trực (vùng Route 53, kho ECR, nơi lưu trạng thái Terraform, tài nguyên của Task 26, và đúng một địa chỉ khi `keep_public_ip = true`). Mỗi lệnh ghi thời điểm bắt đầu và kết thúc vào một file nhật ký buổi dựng bị git bỏ qua. Đầu ra: tên máy của lát, cách lấy kubeconfig qua Systems Manager.

- [ ] **Step 1: Tra tài liệu**

Tra và ghi nguồn cho từng câu:

- Cài k3s bằng script với `INSTALL_K3S_VERSION` (0021); truy cập máy qua Systems Manager không mở cổng SSH; uỷ quyền tên miền con cho một vùng Route 53.
- Chế độ tín dụng CPU của dòng máy đã chọn: thuộc tính Terraform nào đặt nó, và giá trị mặc định của tài khoản là gì (0024 ghi là chưa xác nhận). Không đặt rõ được bằng Terraform: dừng và báo.
- ECR: đẩy image, kéo từ máy EC2 bằng vai trò của máy, cú pháp quy tắc vòng đời giữ N image gần nhất.
- Lệnh đọc của AWS CLI (hoặc API) liệt kê máy, ổ, snapshot do tài khoản sở hữu, địa chỉ IP công khai và giao diện mạng trong một vùng, không lọc theo nhãn; nhãn có truyền từ máy sang ổ gốc và snapshot không. Quyền đọc cần cho các lệnh đó đã có trong chính sách của Task 18; thiếu thì cập nhật file chính sách của Task 18 và đưa việc cập nhật vào yêu cầu thứ hai gửi chủ dự án (Step 4); quyền thiếu chặn chính Step 4 thì gửi phần đó trước.

- [ ] **Step 2: Chọn cách có chứng chỉ TLS wildcard bằng trang quyết định**

Chứng chỉ wildcard cho `*.<tên miền con của dự án>` (thiết kế mục 7.2). Phương án phải xét: tính năng ACME có sẵn của Traefik với xác minh qua DNS của Route 53; cert-manager. Tra tài liệu của cả hai và giới hạn số lần cấp của nơi cấp chứng chỉ (dựng nhiều buổi không được chạm giới hạn; có nên giữ chứng chỉ giữa các buổi không, và giữ ở đâu). Ghi nguồn.

- [ ] **Step 3: Viết kiểm tra tĩnh (hỏng trước)**

`infra/aws/check-plan.sh` đọc đầu ra của `terraform plan` ở dạng máy đọc được của `infra/aws/session/` và `infra/aws/permanent/`, với biến mẫu, và thoát 1 kèm tên tài nguyên vi phạm khi:

- Security Group mở cổng 22, hoặc mở ra ngoài cổng nào khác 80 và 443;
- một tài nguyên thiếu nhãn `project` hoặc `lifecycle`;
- ổ EBS không được mã hoá hoặc không xoá cùng máy;
- máy EC2 có loại khác `var.instance_type`, hoặc chế độ tín dụng CPU khác `standard` khi dùng biến mẫu;
- kho ECR không có quy tắc vòng đời, hoặc quy tắc giữ nhiều hơn `ecr_keep_images` image;
- có tài nguyên thuộc loại thiết kế cấm (dịch vụ managed cho Kafka, PostgreSQL, Redis; cổng NAT);
- vai trò IAM không mang ranh giới `wallet-platform-session-boundary`.

Chứng minh: biến mẫu thử với `cpu_credits = "unlimited"` làm script thoát 1 và nêu máy EC2. Thêm `fmt`, `validate`, `trivy config` và `check-plan.sh` (chạy `plan` không cần tài khoản thì chạy trong `check.sh`; cần tài khoản thì ghi là chỉ chạy trong buổi dựng, trước `apply`) vào `check.sh`.

- [ ] **Step 4: Viết Terraform và `aws-session.sh`**

`down` chạy được cả khi `up` hỏng giữa chừng. `leftovers` dùng các lệnh đọc đã tra ở Step 1, không dựa vào trạng thái Terraform, và không lọc theo nhãn ở phần máy, ổ, snapshot, địa chỉ IP. Áp `infra/aws/permanent/` một lần, theo cách của Task 26 Step 5; thêm dòng vào `changes/stage-1/aws-sessions.md`. Sau đó phiên điều phối gửi chủ dự án yêu cầu thứ hai của chặng: đặt bản ghi NS của tên miền con theo giá trị của vùng Route 53 vừa tạo, và cập nhật chính sách IAM nếu Step 1 thấy thiếu quyền. Giá trị gửi ngoài repo. Step 5 và Step 6 không cần bản ghi NS; Task 28 cần.

- [ ] **Step 5: Thử huỷ sạch trên bản dựng chỉ có mạng (trước khi dựng máy)**

Đây là "lệnh huỷ sạch đã thử" mà thiết kế mục 7.2 đòi trước lần dựng đầy đủ đầu tiên. Phiên điều phối báo chủ dự án trước khi bắt đầu, và báo thời gian cùng chi phí sau Step 5 và sau Step 6.

1. Run: `bash scripts/aws-session.sh up --network-only && bash scripts/aws-session.sh down && bash scripts/aws-session.sh leftovers`. Expected: `leftovers` thoát 0.
2. Chạy lại `up --network-only`, ngắt giữa chừng (Ctrl-C sau khi VPC đã tạo), rồi `down` và `leftovers`. Expected: `leftovers` thoát 0.

Ghi lệnh và kết quả vào bản ghi (đã che theo Global Constraints) và thêm dòng vào `changes/stage-1/aws-sessions.md`. Một lần không thoát 0: dừng, không làm Step 6, báo phiên điều phối; Step 6 chỉ làm khi cả hai lần đã thoát 0.

- [ ] **Step 6: Dựng máy, đo, huỷ**

Run: `bash scripts/aws-session.sh up`, rồi kiểm `kubectl get nodes` qua Systems Manager, phiên bản server bằng `K3S_VERSION`, loại máy bằng `t3a.xlarge` và chế độ tín dụng CPU bằng `standard` theo lệnh đọc của AWS, rồi `bash scripts/aws-session.sh down && bash scripts/aws-session.sh leftovers`.
Expected: `leftovers` thoát 0. Ghi thời gian dựng, thời gian huỷ và chi phí ước tính theo bảng của 0024 vào bản ghi và vào `changes/stage-1/aws-sessions.md`; đầu ra dán vào đã che theo Global Constraints.

- [ ] **Step 7: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add terraform for a disposable k3s session on AWS"
```

### Task 28: Triển khai lên AWS, kiểm, huỷ, ghi chi phí

**Files:**

- Create: `deploy/helm/slice/values-aws.yaml` (không chứa tên miền thật; nhận từ biến), `changes/stage-1/units/28-aws-session.md`
- Modify: `scripts/aws-session.sh` (thêm `push-images`, `deploy`, `smoke`), `scripts/seed-identity.sh` (đích `aws`), `docs/how-to/aws-session.md`, `changes/stage-1/aws-sessions.md` (dòng của buổi dựng đầy đủ)

**Interfaces:**

- Consumes: hạ tầng và kho ECR của Task 27; chart, `values-edge-check.yaml` và `check-rendered.sh` của Task 23, 24; image trên registry của GitHub do Task 25 đẩy; kịch bản E2E và `EnvironmentControl` bản `k8s` của Task 19, 24; `seed-identity.sh` của Task 5.
- Produces: `bash scripts/aws-session.sh push-images|deploy [-f <values thêm>]|smoke`. `push-images` chép bốn image có nhãn là mã commit đang triển khai từ registry của GitHub sang kho ECR (0025 điểm 18), chỉ chạy được sau `up`. `deploy` sinh giá trị còn thiếu vào `deploy/.secrets/aws.env` (git bỏ qua; `aws-session.sh` là nơi sinh duy nhất của file này, dùng hàm của `scripts/lib/secrets.sh`) rồi tạo Secret từ file đó, chuyển phiên bản image bên thứ ba từ `deploy/versions.env`, cài chart `slice` với `values-aws.yaml`, rồi chạy `bash scripts/seed-identity.sh aws` (đích `aws` viết ở task này). `seed-identity.sh aws` gọi Admin API của Keycloak qua một port-forward tới Service của Keycloak, dùng kubeconfig lấy qua Systems Manager, không qua lớp biên hay một route công khai (Step 1 tra). `smoke` thoát khác 0 kèm tên kiểm tra hỏng khi một điều sau không đúng:
  - `Gateway` và mọi `HTTPRoute` có điều kiện `Accepted` và `Programmed` hoặc `ResolvedRefs` là `True`;
  - chứng chỉ TLS hợp lệ cho tên máy của tenant;
  - `GET /v1/wallets/me` không có token trả 401 `UNAUTHENTICATED` qua HTTPS;
  - `GET /admin/` và `GET /realms/master/` qua tên máy của tenant trả 404;
  - trang đăng nhập của realm `alpha` có dòng môi trường thử nghiệm và không có liên kết đăng ký; `GET` tới đường dẫn đăng ký của realm (đã tra ở Task 5) không trả trang đăng ký;
  - khi cài với `values-edge-check.yaml`: `GET /internal/diagnostics/host` với tên máy của `alpha` và của `beta` trả đúng tên máy đã gửi; khi cài không có nó: trả 404.

- [ ] **Step 1: Kiểm trước buổi dựng**

Ba điều thiết kế mục 7.2 đòi: cảnh báo ngân sách đang bật (Task 26), lệnh huỷ sạch đã thử (Task 27 Step 5), bảng chi phí theo giá hiện hành (Task 18; đọc lại nếu đã quá 14 ngày). Chi phí từ đầu tháng tới giờ cộng với ước tính của buổi này phải dưới 20 USD; ghi phép tính. Không dưới: dừng và hỏi chủ dự án. Bản ghi NS của yêu cầu thứ hai (Task 27 Step 4) đã có hiệu lực: tra NS của tên miền con từ DNS công khai; chưa có thì dừng và báo. Phiên điều phối báo chủ dự án trước buổi dựng đầy đủ đầu tiên; không chờ duyệt. Tra và ghi nguồn: cách chép image từ registry của GitHub sang ECR (kéo rồi đẩy bằng Docker, hay một công cụ chép registry); công cụ nào cần thêm vào `mise.toml` thì thêm và khoá phiên bản. Tra cách `seed-identity.sh aws` tới Admin API của Keycloak khi `/admin` bị chặn ở lớp biên: mặc định là `kubectl port-forward` tới Service của Keycloak qua đường kết nối Systems Manager mà Task 27 dùng cho kubeconfig, không bao giờ là một route công khai; cách đó không chạy được thì dừng và báo.

- [ ] **Step 2: Dựng, chép image, triển khai, đo trỏ DNS**

Run: `bash scripts/aws-session.sh up && bash scripts/aws-session.sh push-images && bash scripts/aws-session.sh deploy -f deploy/helm/slice/values-edge-check.yaml && bash scripts/aws-session.sh smoke`
Expected: thoát 0. Ghi thời điểm từng bước.

Với cách trả địa chỉ IPv4 cuối buổi (0024 cách (a)): ghi thời gian từ lúc Terraform ghi bản ghi DNS tới lúc `smoke` gọi được qua tên miền, và chứng chỉ TLS có phải cấp lại không (0024 mục Confirmation). Bỏ bước này nếu chủ dự án đã chọn giữ địa chỉ.

- [ ] **Step 3: Kiểm lớp biên trên k3s của EC2 (0022 mục Confirmation)**

Kết quả của `smoke` ở Step 2 gồm kiểm hai tenant qua điểm cuối chẩn đoán. Ghi `kubectl top pod` của Traefik (mục "Số đo của máy" của Global Constraints). Rồi Run: `bash scripts/aws-session.sh deploy && bash scripts/aws-session.sh smoke`. Expected: thoát 0, với điểm cuối chẩn đoán trả 404 và `beta` không còn được phục vụ.

- [ ] **Step 4: Chạy E2E trên AWS (Proof IT-27, Proof IT-07, Proof IT-08)**

Run: `E2E_ENVIRONMENT=k8s E2E_BASE_HOST=alpha.<tên miền con của dự án> E2E_SCHEME=https E2E_CREDENTIALS_FILE=deploy/.secrets/aws.env mise exec -- pnpm nx e2e e2e`
Expected: `transferIsSeenByRecipient_IT02_IT03_IT04_IT05`, `session-security.spec.ts` và `publicPagesShowTestNoticeAndNoSignUp_IT07_IT08` đạt. Kiểm tra bền vững chạy được trên AWS thì chạy; cái nào không chạy thì ghi rõ là chỉ chạy trên máy và vì sao. Dán đầu ra đã che (tên miền của dự án thay bằng `<tên miền con của dự án>`) vào bản ghi dưới ba tiêu đề `### Proof IT-27`, `### Proof IT-07`, `### Proof IT-08`; ảnh chụp màn hình để ngoài repo.

- [ ] **Step 5: Kiểm trace trên AWS (Proof IT-23)**

`trace.spec.ts` của Task 20 chạy với bộ quan sát trong cụm, nếu máy đủ bộ nhớ (đo bằng `kubectl top node`). Expected: `oneTraceSpansBrowserToNotification_IT23` đạt; dán kết quả dưới tiêu đề `### Proof IT-23`. Không đủ bộ nhớ: ghi số đo dưới cùng tiêu đề; IT-23 khi đó được chứng minh trên máy ở Task 20, và nêu rõ trong bản ghi.

- [ ] **Step 6: Huỷ và kiểm còn sót**

Run: `bash scripts/aws-session.sh down && bash scripts/aws-session.sh leftovers`
Expected: thoát 0. Chạy `leftovers` lần nữa sau 10 phút. Expected: thoát 0.

- [ ] **Step 7: Ghi thời gian và chi phí (Proof IT-28)**

Thời lượng buổi dựng từ nhật ký; chi phí ước tính theo bảng giá; chi phí thật từ công cụ chi phí của AWS khi dữ liệu có (ghi ngày đọc; dữ liệu chi phí tới trễ, nên dòng "chi phí thật" được bổ sung ở Task 30). Tổng tháng so với 20 USD. Ghi vào bản ghi dưới tiêu đề `### Proof IT-28` và thêm dòng vào `changes/stage-1/aws-sessions.md`. Phiên điều phối báo chủ dự án thời gian và chi phí của buổi.

- [ ] **Step 8: Tài liệu, kiểm, commit**

`aws-session.md` ghi ngày gần nhất các lệnh chạy thành công. Mọi đầu ra dán vào bản ghi đã che theo Global Constraints.

```bash
git commit -m "feat: deploy the slice to AWS, verify, destroy and record cost"
```

### Task 29: Đường đi của yêu cầu và tài liệu kiến trúc của chặng

**Topics:** `distributed-systems/distributed-systems`, `architecture/production-ready-architecture`

**Files:**

- Create: `docs/architecture/06-runtime-view/internal-transfer.md`, `docs/reference/ledger-schema.md` (sơ đồ ER do tbls sinh, là file sinh), `scripts/db-docs.sh`, `scripts/check-it-coverage.sh`, `changes/stage-1/units/29-runtime-view-and-docs.md`
- Modify: `docs/architecture/06-runtime-view/README.md`, `docs/architecture/workspace.dsl` và `c4-views.md` (sinh lại), `docs/architecture/03-context-and-scope.md`, `docs/architecture/04-solution-strategy.md`, `docs/features/internal-transfer/README.md` và `feature.yaml`, `docs/features/wallet-ledger/feature.yaml`, `docs/features/notifications/feature.yaml`, `docs/features/prd.md`, `mise.toml` (tbls, nếu có trong registry của mise), `scripts/check.sh` (bước `db-docs.sh check`), `docs/how-to/run-checks.md`, `README.md`, `CLAUDE.md`

**Interfaces:**

- Consumes: mã và tài liệu của Task 1 đến 28; lược đồ của Task 6 đến 10.
- Produces: trang đường đi của yêu cầu cho chuyển tiền nội bộ; mô hình C4 khớp với thứ đang chạy; `bash scripts/db-docs.sh generate|check`: `generate` dựng PostgreSQL trong container, chạy migration của `wallet-ledger`, sinh sơ đồ ER bằng tbls vào `docs/reference/ledger-schema.md`; `check` làm như `generate` vào thư mục tạm và thoát 1 khi kết quả khác file đã commit. `bash scripts/check-it-coverage.sh` thoát 1, in số còn thiếu, khi một số từ IT-01 đến IT-28 không có trong tên test nào dưới `services/`, `apps/`, `deploy/test/`, `libs/` (chữ `IT` theo sau là hai chữ số, ví dụ `_IT05` hay `_IT02_IT03`) và cũng không có tiêu đề bắt đầu bằng `### Proof IT-NN` trong `changes/stage-1/units/`.

- [ ] **Step 1: Viết trang đường đi của yêu cầu và sơ đồ trạng thái**

Một sơ đồ tuần tự Mermaid (thiết kế mục 9.3) cho lệnh chuyển thành công, từ trình duyệt tới lúc người nhận thấy thông báo, và ba sơ đồ ngắn cho: gửi lại cùng khoá; token của tenant khác; service thông báo tắt rồi bật lại. Mỗi bước trỏ tới file mã thực hiện nó và tới test chứng minh nó. Kèm một ảnh chụp trace thật trên Tempo mô tả bằng chữ (ảnh để ngoài repo) và mã trace mẫu.

Thêm hai sơ đồ trạng thái UML bằng Mermaid (thiết kế mục 9.3): vòng đời của một lệnh chuyển theo khoá idempotency (chưa có, đã ghi, trả lại kết quả cũ, bị từ chối) và vòng đời của một hàng outbox (chưa gửi, đã gửi; gửi hỏng giữ nguyên chưa gửi). Mỗi chuyển trạng thái trỏ tới test chứng minh nó.

- [ ] **Step 2: Sơ đồ ER sinh từ cơ sở dữ liệu thật (thiết kế mục 9.3)**

Tra và ghi nguồn: tbls có trong registry của mise không, hay chạy bằng image chính thức của nó; định dạng đầu ra Markdown kèm Mermaid hay ảnh; cách thêm phần khai báo đầu file mà `docs:check` đòi (có `title`), hoặc cách loại file sinh này khỏi kiểm phần khai báo mà không tắt kiểm cho file khác. Không thêm được phần khai báo và không loại riêng được: dừng và báo. Viết `scripts/db-docs.sh`; thêm bước "docs: ledger ER diagram is up to date" chạy `db-docs.sh check` vào `check.sh`. Chứng minh: thêm một cột thử vào một migration trên nhánh thử, `db-docs.sh check` thoát 1.

- [ ] **Step 3: Cập nhật mô hình C4**

Mô hình thêm các quan hệ mà chặng 1 đã quyết và đã chạy: giao diện tới Keycloak theo 0019, cổng tới thông báo, phía server của giao diện tới cổng; công nghệ của từng container theo thứ đã dùng; schema registry nếu có. Run: `bash scripts/c4.sh export && bash scripts/c4.sh check`. Sơ đồ container khó đọc ở độ rộng mặc định (bản ghi đơn vị 10 của chặng 0): chủ dự án đã quyết tách hay không thì theo đó; chưa quyết thì phiên điều phối quyết có thêm một view chỉ gồm các container của chặng 1 hay không, và ghi lại theo 0027.

- [ ] **Step 4: Đối chiếu 28 tiêu chí**

Trong trang tính năng, mỗi IT-01 đến IT-28 có: đường dẫn test hoặc tiêu đề `### Proof IT-NN` chứng minh nó, và trạng thái đạt hay chưa. Tiêu chí chưa đạt ghi rõ thiếu gì. Viết `scripts/check-it-coverage.sh`. Run: `bash scripts/check-it-coverage.sh`. Expected: thoát 0. Chứng minh: trên nhánh thử, bỏ hậu tố `_IT19` khỏi `transferWritesOutboxRowInSameTransaction_IT19` và `rolledBackTransferLeavesNoOutboxRow_IT19` (hai tên duy nhất mang IT-19). Expected: script thoát 1 và in `IT-19`. Ghi lệnh và kết quả vào bản ghi. Script không thêm vào `check.sh`, vì tiêu đề Proof của Task 28 phụ thuộc buổi dựng AWS; Task 30 Step 1 chạy lại nó.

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

- Create: `changes/stage-1/stage-record.md`, `changes/stage-1/study-guide.md` (hướng dẫn học), `changes/stage-1/summary.md` (trang tóm tắt cho điểm dừng), `changes/stage-1/units/30-close-stage.md`, trang `nginx` mỏng nếu chủ dự án đã bác điểm 15 của 0025
- Modify: `changes/stage-1/aws-sessions.md` (chi phí thật)

**Interfaces:**

- Consumes: mọi bản ghi đơn vị của chặng 1; `scripts/check-it-coverage.sh` của Task 29.
- Produces: bản ghi chặng 1 mà Task 31 dùng làm đầu vào; hướng dẫn học của chặng; trang tóm tắt và demo chuyển tiền mà chủ dự án dùng ở điểm dừng (0027).
- Chặng 1 "đã xây" khi Task 31 đã merge, vòng soát cuối cho cả chặng đã làm và các phát hiện của nó đã xử lý; khi đó phiên điều phối tạo tag `stage-1-built` trên `main`. Chặng 1 "đóng" chỉ khi chủ dự án đã review nó.

- [ ] **Step 1: Kiểm tiêu chí xong của chặng trên bản clone mới**

Clone repo vào một thư mục tạm ở ổ không phải ổ hệ thống. Đặt `NX_SKIP_NX_CACHE=true` cho mọi lệnh của bước này (bản ghi chặng 0, phát hiện về bộ đệm của Nx), để kết quả không lấy từ bộ đệm của bản làm việc. Run: `bash scripts/check.sh`, rồi `bash scripts/check-it-coverage.sh`, rồi `bash scripts/slice.sh up --all --obs` và `mise exec -- pnpm nx e2e e2e`. Expected: mỗi lệnh thoát 0. Năm tiêu chí xong của thiết kế mục 12.2, mỗi tiêu chí một dòng với test hoặc bằng chứng: E2E qua trên máy và trên AWS; gửi lại hai lần chỉ trừ một lần; tắt bật thông báo; trace liền trên Tempo; chi phí trong ngân sách.

- [ ] **Step 2: Viết bản ghi chặng**

Mỗi đơn vị một dòng: liên kết pull request, kết quả CI, `Review hours` và `Owner result` (ghi "Chưa có" khi chủ dự án chưa review). Các mốc theo git. Số giờ review trung bình, số tuần lệch và ngày kết thúc dự kiến mới (thiết kế mục 11.3) ghi là chưa tính được cho tới khi chủ dự án review, không ước lượng thay. Liệt kê mọi quyết định của phiên điều phối theo mục "Dừng và báo" của Global Constraints (quyết gì, vì sao, cái giá nếu sai, bản ghi đơn vị nào), các trang còn `proposed`, việc còn mở và việc chờ chủ dự án, như bản ghi chặng 0. Đọc kết quả gần nhất của workflow `links` và xử lý liên kết hỏng.

- [ ] **Step 3: Đo ổ đĩa và ghi chi phí AWS thật (Proof IT-28)**

Run: `bash scripts/slice.sh disk-usage`. Ghi tổng dung lượng của dự án và kết quả so với ngưỡng (mục "Số đo của máy" của Global Constraints). Chi phí thật của tháng từ công cụ chi phí của AWS, so với 20 USD; bổ sung cột "chi phí thật" của `changes/stage-1/aws-sessions.md`. Ghi vào bản ghi dưới tiêu đề `### Proof IT-28`.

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

Mỗi task ghi ở một dòng có ít nhất một test mang số IT đó trong tên (ví dụ `_IT05`), hoặc một bước ghi kết quả dưới tiêu đề `### Proof IT-NN` trong bản ghi đơn vị. `scripts/check-it-coverage.sh` của Task 29 kiểm điều này.

| Tiêu chí | Task |
| --- | --- |
| IT-01 | 5, 6 |
| IT-02 | 16, 19 |
| IT-03 | 8, 17, 19 |
| IT-04 | 8, 17, 19 |
| IT-05 | 13, 14, 17, 19 |
| IT-06 | 9, 12, 14, 16, 17 |
| IT-07 | 5, 16, 19, 28 |
| IT-08 | 5, 16, 19, 28 |
| IT-09 | 9, 12 |
| IT-10 | 12, 24 |
| IT-11 | 8 |
| IT-12 | 7, 8 |
| IT-13 | 7 |
| IT-14 | 7 |
| IT-15 | 8, 17 |
| IT-16 | 8, 10, 17, 19 |
| IT-17 | 6, 8 |
| IT-18 | 6, 7 |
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

Test của IT-26 (unit, integration với container, contract test, E2E) nằm ở Task 6 đến 15 và 19; Task 25 chứng minh CI chạy và chặn được cả bốn loại.

## Phụ lục B: phạm vi của thiết kế mục 12.2, các ràng buộc liên quan và task thực hiện

| Dòng của thiết kế | Task |
| --- | --- |
| 12.2 Keycloak với một tenant và hai người dùng nạp sẵn; realm không mở đăng ký, trang đăng nhập có dòng môi trường thử nghiệm; trang quản trị không ra Internet | 5, 23, 24, 28 |
| 12.2 Cổng API: xác thực token, nhận diện tenant | 12 |
| 12.2 Ví và sổ cái: bút toán kép tối thiểu, khoá chống trùng, giao dịch nguyên tử, outbox | 6, 7, 8, 9, 10 |
| 12.2 Kafka với một loại sự kiện có lược đồ | 3, 10, 11 |
| 12.2 Service thông báo: nghe sự kiện, lưu, đưa ra cho giao diện | 13, 14 |
| 12.2 Giao diện Next.js: đăng nhập, số dư, chuyển tiền, thông báo; hai ngôn ngữ | 16, 17 |
| 12.2 Test: unit, integration, một contract test cho sự kiện, một kịch bản E2E | 6 đến 15, 19 |
| 12.2 Quan sát: một trace liền; log gắn mã trace; một bảng theo dõi | 20, 21 |
| 12.2 Đóng gói: image, Helm chart, K8s trên máy; một lệnh bật lát | 4, 6, 12, 13, 16, 22, 23, 24 |
| 12.2 CI: build và test phần bị ảnh hưởng, Gitleaks, Trivy, đẩy image | 22, 25 |
| 12.2 AWS: cảnh báo ngân sách; Terraform dựng mạng, K8s trên EC2 và triển khai; kiểm tra khói; huỷ; ghi thời gian và chi phí | 18, 26, 27, 28 |
| 12.2 Tài liệu: trang tính năng, đường đi của yêu cầu, trang kiến thức, hướng dẫn bật lát, dựng và huỷ AWS | mọi task; 4, 24, 28, 29 |
| 12.2 Bút toán chỉ-ghi-thêm, sai thì ghi bút toán đảo | 6, 7 |
| 3 Đo dung lượng thật sau khi kéo đủ image của chặng 1, kèm lệnh dọn định kỳ | 24, 30 |
| 6.6 Mỗi bước gọi ra ngoài có giới hạn thời gian; thử lại có giới hạn | 8, 9, 10, 12, 13, 14, 16 |
| 7.1 Hướng dẫn chạy trên K8s trên máy ghi ngày của lần chạy đạt gần nhất | 24 |
| 7.2 Lệnh huỷ sạch đã thử trước lần dựng đầu; nhật ký các buổi dùng AWS | 26, 27, 28 |
| 9.3 Sơ đồ ER sinh từ cơ sở dữ liệu thật trong CI; sơ đồ trạng thái UML | 29 |
| 10.1 Độ phủ test là một cổng | 6, 13 |

## Phụ lục C: điều kế hoạch này chưa xác nhận

Các điều dưới đây kế hoạch nêu ra nhưng chưa được chạy hay tra tới nơi; mỗi điều có bước kiểm ở task ghi trong ngoặc. Bước kiểm không đạt thì dừng và báo, như Global Constraints.

1. Pact kiểm được message Protobuf với bên nghe viết bằng TypeScript (Task 2).
2. Tên máy `alpha.localhost` phân giải được trong Git Bash, Node và Java trên Windows mà không sửa file hosts (Task 1).
3. Admin API của Keycloak nhận `id` cho trước khi tạo người dùng, hoặc nhập một phần giữ `id`; mật khẩu và bí mật của client đặt được sau khi nhập (Task 5).
4. Cookie `Secure` dùng được ở `http://alpha.localhost` (Task 16).
5. Phía server của Next.js truyền ngữ cảnh trace sang cổng (Task 20; 0019 ghi là chưa xác nhận).
6. Lát đầy đủ cùng bộ quan sát vừa khoảng 8 GB (Task 19, 20, 21, 24).
7. Traefik có sẵn trong k3s chạy đúng `Gateway` và `HTTPRoute` với phiên bản CRD mà k3s cài (Task 24; 0022).
8. Máy chạy CI của GitHub đủ bộ nhớ cho lát E2E (Task 25).
9. Chế độ tín dụng CPU và giá phụ trội của dòng máy đã chọn, và Terraform đặt được chế độ đó rõ ràng (Task 27; 0024).
10. Tên các thư viện và phiên bản không ghi trong kế hoạch này: mỗi task tra rồi khoá, không lấy theo trí nhớ.
11. Theme đăng nhập của Keycloak thêm được dòng môi trường thử nghiệm ở hai ngôn ngữ; realm tắt được tự đăng ký và đường dẫn đăng ký không trả trang (Task 5).
12. Flyway chạy được migration viết bằng Java, bật theo cấu hình, đọc file YAML dữ liệu mẫu (Task 6; 0025 điểm 21).
13. Hành vi của PostgreSQL khi hai giao dịch cùng chèn một khoá duy nhất, và giao dịch còn dùng được hay không sau lỗi vi phạm khoá duy nhất (Task 7).
14. Thay đổi nào của message Protobuf bị Confluent Schema Registry từ chối ở chế độ `BACKWARD_TRANSITIVE`; ứng viên là đổi kiểu `amount` từ `int64` sang `string` (Task 11).
15. Kiểu mà `@bufbuild/protobuf` dùng cho `int64` trong TypeScript, và kiểu `long` của MongoDB lưu được từ Node (Task 13).
16. Spring Security và thư viện JWT của NestJS tải khoá ở `issuerInternalUrl` trong khi so `iss` với `issuer` (Task 9, 12, 14); thư viện OIDC của Next.js gọi điểm token ở địa chỉ nội bộ (Task 16; 0025 điểm 19).
17. `fetch` phía server của Next.js đặt được header `Host`; Next.js tự so `Origin` cho Server Action hay không, và cho Route Handler hay không (Task 16; 0025 điểm 19, 20).
18. Trình duyệt tạo được span đầu tiên, gửi qua Route Handler cùng tên miền, và span phía server của Next.js là con của nó (Task 20; 0025 điểm 17).
19. Instrumentation của bên phát Kafka đặt đúng một header `traceparent` từ span gửi của relay (Task 20).
20. Khoá điều kiện `iam:PermissionsBoundary` buộc được ranh giới quyền cho vai trò mới, và `iam:PassedToService` giới hạn được `iam:PassRole` (Task 18).
21. Đường từ ngân sách AWS vượt 100% tới hàm chặn (trực tiếp, hay qua SNS) (Task 26).
22. Lệnh đọc của AWS liệt kê được máy, ổ, snapshot, địa chỉ IP trong vùng không theo nhãn; nhãn có truyền sang ổ gốc và snapshot không (Task 27).
23. Image trên registry của GitHub của repo công khai kéo được mà không cần khoá, và chép được sang ECR trong buổi dựng (Task 25, 28; 0025 điểm 18).
24. tbls sinh được sơ đồ ER dạng Markdown có phần khai báo mà `docs:check` nhận (Task 29).
25. Lệnh báo dung lượng và lệnh dọn của Docker có chế độ chạy thử (Task 24).
