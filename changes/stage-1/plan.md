# Chặng 1 (một luồng xuyên suốt) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Một người dùng ví của một tenant đăng nhập, chuyển tiền cho người dùng khác cùng tenant, và người nhận thấy thông báo; luồng đó chạy trên máy bằng một lệnh, chạy trên K8s trên máy bằng Helm, chạy một lần trên AWS rồi được huỷ sạch, có test ở mọi tầng và một trace liền từ trình duyệt tới service thông báo.

**Architecture:** Ứng dụng ví Next.js giữ phiên đăng nhập ở phía server và gọi cổng API (Spring Cloud Gateway); cổng xác thực token, đối chiếu tenant của tên miền con với issuer của token, rồi chuyển REST tới service ví và sổ cái (Spring Boot, PostgreSQL) và service thông báo (NestJS, MongoDB). Sổ cái ghi bút toán kép và sự kiện vào bảng outbox trong cùng một giao dịch; một tiến trình chuyển tiếp đưa sự kiện Protobuf ra Kafka; service thông báo nghe, khử trùng và lưu. Mọi thành phần phát trace, metric, log qua OpenTelemetry về Tempo, Prometheus, Loki.

**Tech Stack:** Java (Amazon Corretto 25), Spring Boot, Spring Cloud Gateway, Spring Security, PostgreSQL, Flyway, Testcontainers, Kafka, Protobuf và buf, Confluent Schema Registry, Pact, NestJS, MongoDB, Next.js, Playwright, Keycloak, OpenTelemetry, Grafana Alloy, Tempo, Loki, Prometheus, Grafana, Docker Compose, Helm, k3d và k3s, Traefik (Gateway API), Trivy, Terraform, AWS (EC2, EBS, Elastic IP, VPC, Route 53, ECR, Systems Manager, Lambda, Budgets). Phiên bản của từng thứ được tra và khoá ở task đầu tiên dùng nó; các phiên bản đã tra ngày 2026-12-12 nằm trong các trang quyết định 0018 đến 0024.

**Spec:** `changes/00-overall/design.md` (mục 12.2 là phạm vi; mục 6, 7, 10, 11.3 là ràng buộc), `docs/features/prd.md` (tiêu chí IT-01 đến IT-28), và các trang quyết định `docs/architecture/09-decisions/0018` đến `0024`.

## Trạng thái của kế hoạch này

Kế hoạch này chờ chủ dự án duyệt. Chặng 1 chưa bắt đầu khi còn một trong ba điều sau:

1. Chủ dự án chưa duyệt kế hoạch này.
2. Chặng 0 chưa đóng: các đơn vị 04 đến 12 chưa được chủ dự án review (`changes/stage-0/stage-record.md`, mục "Chặng 0 chưa đóng").
3. Cổng chỗ trống ổ đĩa của thiết kế mục 3 chưa đạt. Lần đo ngày 2026-12-12 cho thấy ổ chứa dữ liệu Docker dưới cả hai ngưỡng (`changes/stage-0/stage-record.md`).

Kế hoạch viết theo phương án đề xuất của các trang 0018 đến 0024, là các trang còn ở trạng thái `proposed`. Bảng dưới ghi task nào đổi nếu chủ dự án bác một trang.

| Trang | Kế hoạch giả định | Nếu chủ dự án bác |
| --- | --- | --- |
| 0018 | Mỗi tenant một realm Keycloak; tenant của token suy ra từ issuer | Viết lại Task 5, 9, 12 và phần xác thực của Task 14 |
| 0019 | Phía server của Next.js làm OAuth client | Viết lại Task 16, 17 và các kiểm tra phiên ở Task 19 |
| 0020 | Sự kiện Protobuf; Confluent Schema Registry chạy từ chặng 1 | Định dạng: viết lại Task 2, 3, 10, 13, 15. Registry lùi sang chặng 3: bỏ Task 11 |
| 0021 | k3d trên máy, k3s trên EC2 | Viết lại Task 24, 27 |
| 0022 | Traefik có sẵn trong k3s làm lớp biên Gateway API | Viết lại phần lớp biên của Task 24, 28 |
| 0023 | Terraform | Đổi công cụ ở Task 26, 27, 28 |
| 0024 | Máy t3a.xlarge ở Singapore | Đổi loại máy ở Task 18, 27 |

## Lựa chọn của người viết kế hoạch, cần chủ dự án soát

Thiết kế và PRD để mở các điều dưới đây (PRD mục "Thiết kế chưa quyết"). Kế hoạch chọn một phương án cho mỗi điều để viết được test. Task 1 ghi chúng thành trang quyết định 0025; chủ dự án sửa ở đó trước khi Task 6 bắt đầu.

1. **Tiền:** chặng 1 chỉ có một đơn vị tiền, VND, không có phần thập phân. Số tiền là số nguyên đồng, kiểu 64 bit có dấu. Một lệnh chuyển hợp lệ khi số tiền từ 1 trở lên. Không có phí. Không có hạn mức ở chặng 1 (thiết kế mục 12.2 xếp hạn mức vào "chưa làm").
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
12. **Giới hạn thời gian và thử lại (thiết kế mục 6.6):** ở chặng 1 mọi lời gọi ra ngoài tiến trình (cổng tới service, service tới cơ sở dữ liệu, Kafka, Keycloak; phía server của giao diện tới cổng) có giới hạn thời gian đặt bằng cấu hình. Thử lại chỉ có ở tiến trình chuyển tiếp outbox và ở bên nghe Kafka. Ngắt mạch vào ở chặng 3 cùng trang `circuit-breaker-retry-timeout`.
13. **Outbox:** tiến trình chuyển tiếp là một tác vụ định kỳ trong service ví và sổ cái, đọc bảng outbox bằng khoá hàng. Công cụ đọc log thay đổi của cơ sở dữ liệu không dùng ở chặng 1.
14. **Contract test của sự kiện** trao file hợp đồng giữa bên nghe và bên phát qua bước build trong repo. Pact Broker vào khi có hợp đồng REST đầu tiên giữa hai service (chặng 3).
15. **Trang kiến thức `nginx`** (mỏng, đăng ký ở chặng 1): với lớp biên là Traefik (0022), chặng 1 không có chỗ nào dùng Nginx thật. Đề xuất: đổi `stage` của trang sang 4, nơi giao diện tĩnh được phát qua S3 và CloudFront và có thể so với Nginx trong cụm. Kế hoạch này không viết trang đó.
16. **Nhịp làm:** mỗi tuần không quá 9 đơn vị, để tổng giờ review không vượt mức một tuần mà thiết kế mục 3 ghi. Agent không bắt đầu đơn vị của tuần sau khi đơn vị của tuần trước chưa được review (thiết kế mục 10.3).

## Global Constraints

- Tài liệu và trao đổi bằng tiếng Việt có dấu; code, comment, tên file, tên thư mục, thông điệp commit bằng tiếng Anh.
- Mọi script chạy được cả trong Git Bash trên Windows 10 lẫn trên Linux của CI. Mọi lệnh công cụ chạy qua `mise exec -- <lệnh>`, trừ `docker`, `git`, `gh`.
- Phiên bản chỉ ghi ở một nơi cho mỗi loại: công cụ dòng lệnh trong `mise.toml` và `mise.lock`; gói npm trong `package.json`, cài bằng `pnpm add -E <gói>@latest`; thư viện Java và plugin Maven trong `libs/java/platform-parent/pom.xml`; image container trong một file biến dùng chung của `deploy/` kèm digest; provider Terraform trong file khoá của Terraform.
- Trước khi dùng một công cụ, thư viện, cờ lệnh hay giá: tra tài liệu chính thức hoặc chạy `--help`, ghi nguồn và ngày tra vào trang quyết định hoặc bản ghi đơn vị. Không viết theo trí nhớ. Điều chưa xác nhận được thì ghi là chưa xác nhận.
- Nói một bước là đạt thì dán lệnh đã chạy và kết quả vào bản ghi đơn vị. Chưa chạy thì ghi là chưa chạy. Bước kiểm tra không cho kết quả mong đợi: dừng, ghi kết quả thật, báo; không tự đổi công cụ, không nới kiểm tra.
- Không giá trị nào viết cứng trong mã: tên miền, địa chỉ issuer, cổng, tên topic, giới hạn thời gian, số tiền mẫu đều là cấu hình hoặc dữ liệu mẫu.
- Mọi chuỗi người dùng nhìn thấy (giao diện, lỗi của API) có tiếng Việt và tiếng Anh. Lỗi của API theo một định dạng chung, có trường `code` ổn định; test trích mã lỗi, không trích câu chữ.
- Mọi thay đổi mã có test viết trước (test hỏng, rồi mới viết mã). Test tích hợp dùng PostgreSQL, Kafka, MongoDB, Keycloak thật trong container.
- Test trích số tiêu chí của PRD trong tên hoặc nhãn, ví dụ `IT-16`.
- Bốn điều cấm của thiết kế mục 2.3: không tiền thật, không dữ liệu cá nhân thật, không mạo danh ngân hàng hay mạng chuyển mạch thật, mọi giao diện công khai ghi rõ là môi trường thử nghiệm.
- Không có bí mật trong repo. Mật khẩu, bí mật của client, khoá AWS nằm trong file bị git bỏ qua hoặc trong kho bí mật của cụm, sinh lúc chạy.
- Không file nào chứa thông tin về chủ dự án: tên, kinh nghiệm, mục tiêu cá nhân, lịch làm việc, cấu hình máy, tài khoản. Tên miền của dự án, mã tài khoản AWS và địa chỉ email nhận cảnh báo là giá trị cấu hình nằm ngoài repo.
- Một lát chạy trong khoảng 8 GB bộ nhớ (thiết kế mục 3). Task nào thêm container vào lát thì đo bằng `docker stats` và ghi số đo.
- Ổ đĩa: task nào tải image mới thì đo chỗ trống của ổ chứa dữ liệu Docker trước và sau, và dừng nếu dưới ngưỡng của thiết kế mục 3. Agent không dọn, không chuyển dữ liệu Docker.
- AWS: chỉ dùng tài khoản IAM quyền hẹp do chủ dự án tạo; vùng `ap-southeast-1`; toàn bộ hoá đơn tháng không quá 20 USD; không tài nguyên nào chạy sau khi buổi dựng kết thúc ngoài các khoản thường trực đã liệt kê ở 0024; chủ dự án có mặt ở buổi dựng đầu tiên.
- Thông điệp commit theo Conventional Commits, không có dòng `Co-Authored-By` hay `Claude-Session`; mô tả pull request không nhắc tới công cụ AI nào.
- Mỗi task là một đơn vị review: nhánh `stage-1/<NN>-<tên-ngắn>`, một pull request, một bản ghi `changes/stage-1/units/<NN>-<tên-ngắn>.md` từ mẫu. Agent làm task không tự merge. Phiên điều phối merge bằng merge commit khi vòng soát độc lập đạt và `check`, `gitleaks` qua trên commit mới nhất.
- Mỗi task cập nhật các trang tài liệu nó chạm tới, viết các trang kiến thức ghi ở dòng **Topics** của nó theo quy tắc ở thiết kế mục 9.2, chạy `mise exec -- pnpm docs:gen`, và `bash scripts/check.sh` thoát 0 trước khi commit.
- Lựa chọn đáng kể trong một task ghi thành trang quyết định theo mẫu MADR, đánh số tiếp từ 0025, trạng thái `proposed`.

## Review Focus

Năm tình huống thiết kế không nêu rõ, dễ gây lỗi nhất khi dùng thật. Mỗi dòng có test ở task ghi trong ngoặc.

1. Hai lệnh chuyển chạy đồng thời trên cùng một ví, hoặc hai lệnh ngược chiều nhau (A sang B và B sang A cùng lúc). Mong đợi: không ví nào âm, tổng tiền của tenant không đổi, không lệnh nào treo vì khoá chéo. (Task 7)
2. Cùng một khoá chống trùng tới hai lần gần như đồng thời, trước khi lần đầu kịp ghi xong. Mong đợi: đúng một bộ bút toán; lần còn lại nhận kết quả của lần đầu, không nhận lỗi 500. (Task 8)
3. Sự kiện tới bên nghe hai lần, hoặc tiến trình chuyển tiếp outbox chết sau khi gửi mà chưa kịp đánh dấu đã gửi; Kafka không chạy lúc người dùng chuyển tiền. Mong đợi: lệnh chuyển vẫn thành công, sự kiện tới sau, người nhận thấy đúng một thông báo. (Task 10, Task 13)
4. Token hợp lệ của tenant khác, token của một issuer lạ, tên máy viết hoa hoặc kèm cổng, header `X-Forwarded-Host` do bên gọi tự đặt. Mong đợi: cổng chỉ tin tên máy do lớp biên đưa vào, so khớp không phân biệt hoa thường, và từ chối khi không khớp. (Task 12)
5. Số tiền ở biên: 0, số âm, số có phần thập phân, số vượt 64 bit, chuỗi chữ, đơn vị tiền khác VND, thiếu trường. Mong đợi: lỗi 400 với mã lỗi rõ, không có bút toán nào được ghi. (Task 8)

Hai tình huống nữa có test nhưng không nằm trong năm dòng trên: token hết hạn giữa phiên làm việc trên giao diện (Task 16), và địa chỉ issuer nhìn từ trình duyệt khác địa chỉ nhìn từ container (Task 5).

---

## Cấu trúc file

```text
contracts/
  buf.yaml, buf.gen.yaml                    lint, breaking and code generation settings
  events/walletplatform/wallet/v1/transfer_completed.proto
  openapi/wallet-ledger-v1.yaml             public REST contract of the ledger
  openapi/notification-v1.yaml              public REST contract of notifications
libs/java/contracts-events/                 Java classes generated from contracts/events
libs/ts/contracts-events/                   TypeScript generated from contracts/events
services/wallet-ledger/                     Spring Boot: accounts, postings, transfers, outbox
services/api-gateway/                       Spring Cloud Gateway: token check, tenant check, routes
services/notification/                      NestJS: Kafka listener, MongoDB store, REST read API
apps/wallet-web/                            Next.js: login, balance, transfer, notifications
apps/e2e/                                   Playwright scenarios against a running slice
deploy/versions.env                         image tags and digests, one place
deploy/tenants/                             tenant list (id, host, issuer) and sample data values
deploy/keycloak/realms/                     realm files: alpha (seeded), beta (tests only)
deploy/compose/                             Docker Compose files: infra, services, observability
deploy/observability/                       Alloy, Tempo, Loki, Prometheus, Grafana configuration and dashboards
deploy/helm/                                one chart per component and one chart for the slice
deploy/k3d/                                 local cluster definition
infra/aws/iam/                              permission list for the narrow IAM user
infra/aws/guardrails/                       Terraform: budget, alerts, stop function
infra/aws/session/                          Terraform: network, EC2 with k3s, DNS, registry
scripts/slice.sh                            up, down, status, logs for the daily slice
scripts/cluster.sh                          create, deploy, delete for the local k3d cluster
scripts/aws-session.sh                      up, smoke, down, leftovers for an AWS session
changes/stage-1/units/                      one review-unit record per task
```

`libs/java/build-smoke` bị xoá ở Task 6, khi service Java đầu tiên vào repo. `pnpm-workspace.yaml` thêm `services/*` và `libs/ts/*` ở task đầu tiên tạo gói Node ở đó.

## Hợp đồng dùng chung giữa các task

Các tên dưới đây cố định cho cả chặng. Task nào tạo ra chúng thì ghi ở cột cuối.

| Thứ | Giá trị | Tạo ở |
| --- | --- | --- |
| Gói Java gốc | `dev.walletplatform.<service>`, ví dụ `dev.walletplatform.ledger` | Task 6 |
| Cấu hình tenant | danh sách `walletplatform.tenants[]`, mỗi phần tử có `id`, `host`, `issuer`; cùng hình dạng ở cổng, sổ cái, thông báo và giao diện | Task 5 |
| Tenant mẫu | `alpha`; tên máy trên máy là `alpha.localhost` | Task 5 |
| Topic Kafka | `wallet.transfer-completed.v1` | Task 3 |
| Message | `walletplatform.wallet.v1.TransferCompleted` | Task 3 |
| Header của message | `traceparent`, `event-type`, `event-id` | Task 10 |
| REST của sổ cái | `GET /v1/wallets/me`, `POST /v1/transfers` | Task 3, Task 8 |
| REST của thông báo | `GET /v1/notifications` | Task 3, Task 14 |
| Định dạng lỗi | `application/problem+json`, có trường `code`; ngôn ngữ theo `Accept-Language`, mặc định `vi` | Task 9 |
| Mã lỗi | `INVALID_AMOUNT`, `UNSUPPORTED_CURRENCY`, `INSUFFICIENT_FUNDS`, `WALLET_NOT_FOUND`, `SAME_WALLET`, `IDEMPOTENCY_KEY_REQUIRED`, `IDEMPOTENCY_KEY_INVALID`, `IDEMPOTENCY_KEY_REUSED`, `UNAUTHENTICATED`, `TENANT_MISMATCH` | Task 8, 9, 12 |

Message `TransferCompleted` có các trường, theo thứ tự số trường từ 1: `event_id` (string), `tenant_id` (string), `transfer_id` (string), `from_wallet_number` (string), `to_wallet_number` (string), `sender_subject` (string), `recipient_subject` (string), `amount` (int64), `currency` (string), `occurred_at` (`google.protobuf.Timestamp`). Khoá của message trên Kafka là `<tenant_id>:<to_wallet_number>`.

---

## Tuần 2: nền của lát và lõi sổ cái

### Task 1: Cổng vào chặng 1 và quy ước của lệnh chuyển

**Files:**

- Create: `docs/architecture/09-decisions/0025-transfer-rules-stage-1.md`, `changes/stage-1/units/01-stage-gate.md`
- Modify: `docs/features/prd.md` (mục "Thiết kế chưa quyết"), `docs/features/internal-transfer/README.md`, trạng thái của các trang 0009, 0012, 0014, 0017 đến 0024 theo quyết định của chủ dự án

**Interfaces:**

- Consumes: quyết định của chủ dự án ghi ở `changes/stage-0/stage-record.md`, mục "Chủ dự án cần quyết".
- Produces: trang 0025 là nguồn cho mọi giá trị ở mục "Lựa chọn của người viết kế hoạch" điểm 1 đến 12; các task sau trích số điểm của trang đó.

- [ ] **Step 1: Kiểm ba điều kiện bắt đầu**

Đọc `changes/stage-0/stage-record.md`. Nếu còn đơn vị của chặng 0 chưa được review, hoặc kế hoạch này chưa được duyệt: dừng, báo, không làm tiếp.

- [ ] **Step 2: Đo ổ đĩa**

Chạy lệnh đo ở `changes/stage-0/units/01-disk-gate.md`. Expected: ổ chứa dữ liệu Docker và ổ hệ thống đều trên ngưỡng của thiết kế mục 3. Dưới ngưỡng: dừng, báo số đo.

- [ ] **Step 3: Kiểm tên máy `alpha.localhost` trên Windows và Linux**

Chạy một máy chủ HTTP thử ở một cổng trống rồi gọi `http://alpha.localhost:<cổng>/` bằng `curl` trong Git Bash, bằng Node (`fetch`) và bằng Java (`HttpClient`), trên Windows và trên Linux của CI. Ghi kết quả từng cái. Nếu một trong ba không phân giải được tên máy: không sửa file hosts của máy; ghi lại và dùng cách của công cụ đó để trỏ tên máy về địa chỉ loopback trong test (tra tài liệu), rồi nêu trong bản ghi.

- [ ] **Step 4: Ghi quyết định của chủ dự án vào các trang đang `proposed`**

Với mỗi trang 0009, 0012, 0014, 0017 đến 0024: đổi `status` thành `accepted` hoặc `rejected` đúng như chủ dự án đã quyết, kèm ngày. Trang nào chủ dự án chưa quyết thì giữ nguyên và liệt kê trong bản ghi. Trang bị bác: dừng ở task tương ứng của bảng "Nếu chủ dự án bác".

- [ ] **Step 5: Viết trang 0025**

Mỗi điểm 1 đến 12 của mục "Lựa chọn của người viết kế hoạch" là một quyết định con, có ít nhất một phương án khác và lý do. Nguồn cho mỗi điểm là câu của thiết kế hoặc PRD mà nó lấp. Trạng thái `proposed` cho tới khi chủ dự án nhận.

- [ ] **Step 6: Cập nhật PRD và trang tính năng**

Mỗi dòng của "Thiết kế chưa quyết" đã có câu trả lời ở 0025 thì trỏ tới 0025. Các tiêu chí IT-01, IT-03, IT-04, IT-11, IT-15, IT-16, IT-17 bỏ câu "thuộc mục Thiết kế chưa quyết" và ghi giá trị đã chọn. Danh sách ô đánh dấu ở `internal-transfer/README.md` khớp PRD.

- [ ] **Step 7: Kiểm và commit**

Run: `mise exec -- pnpm docs:gen && bash scripts/check.sh`
Expected: thoát mã 0.

```bash
git commit -m "docs: record stage 1 gate and transfer rules"
```

### Task 2: Thử contract test cho message Protobuf

**Files:**

- Create: `spikes/pact-protobuf/` (bên nghe TypeScript, bên phát Java, một file `.proto` thử), `changes/stage-1/units/02-pact-protobuf-spike.md`
- Modify: `docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md` (mục Confirmation, kết quả điểm 1)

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

Chạy Step 2 đến 4 trong Git Bash trên Windows và trong một job CI trên Linux. Ghi kết quả từng hệ, kể cả plugin được tải về đâu và nặng bao nhiêu.

- [ ] **Step 6: Kết luận**

Cả hai hệ đạt: ghi vào 0020 và giữ Protobuf. Một hệ không đạt: dừng, ghi kết quả thật vào 0020 và bản ghi, báo chủ dự án; phương án dự phòng là JSON Schema và chủ dự án quyết. Không tự chuyển.

- [ ] **Step 7: Dọn và commit**

Thư mục `spikes/pact-protobuf/` được giữ tới Task 15 rồi xoá ở đó.

```bash
git commit -m "test: try pact message contracts with protobuf"
```

### Task 3: Hợp đồng trong repo và kiểm phá tương thích

**Topics:** `architecture/rest-api`

**Files:**

- Create: `contracts/buf.yaml`, `contracts/buf.gen.yaml`, `contracts/events/walletplatform/wallet/v1/transfer_completed.proto`, `contracts/openapi/wallet-ledger-v1.yaml`, `contracts/openapi/notification-v1.yaml`, `libs/java/contracts-events/pom.xml`, `libs/ts/contracts-events/package.json`, `changes/stage-1/units/03-contracts.md`
- Modify: `pom.xml` (thêm module), `pnpm-workspace.yaml` (thêm `libs/ts/*`, `services/*`), `mise.toml`, `scripts/check.sh`, `docs/how-to/run-checks.md`, `CLAUDE.md`

**Interfaces:**

- Produces: lớp Java `dev.walletplatform.contracts.wallet.v1.TransferCompleted` trong artifact `dev.walletplatform:contracts-events`; gói TypeScript `@wallet-platform/contracts-events` xuất kiểu `TransferCompleted` và lược đồ của nó; hai file OpenAPI là nguồn cho test khớp hợp đồng ở Task 8 và Task 14.

- [ ] **Step 1: Tra và khoá công cụ**

Tra tài liệu buf (`buf lint`, `buf breaking`, `buf generate`, cách so với một nhánh git), plugin sinh mã Java và TypeScript mà 0020 nêu (`@bufbuild/protobuf`), và oasdiff (`breaking`, `--fail-on`). Thêm `buf` và `oasdiff` vào `mise.toml` nếu registry của mise có; không có thì ghi lại và dùng cách cài mà tài liệu công cụ nêu, khoá phiên bản.

- [ ] **Step 2: Viết file `.proto`**

Theo bảng "Hợp đồng dùng chung": gói `walletplatform.wallet.v1`, message `TransferCompleted`, mười trường với số trường 1 đến 10. Run: `mise exec -- buf lint contracts`. Expected: không có lỗi.

- [ ] **Step 3: Viết hai file OpenAPI**

`wallet-ledger-v1.yaml`: `GET /v1/wallets/me` trả `walletNumber`, `currency`, `balance`; `POST /v1/transfers` nhận header `Idempotency-Key` và thân gồm `toWalletNumber`, `amount`, `currency`, `note` (tuỳ chọn, tối đa 140 ký tự), trả `transferId`, `status`, `amount`, `currency`, `fromWalletNumber`, `toWalletNumber`, `createdAt`; mọi câu trả lời lỗi theo lược đồ `Problem` có `type`, `title`, `status`, `detail`, `code`. Mã trạng thái theo mục "Lựa chọn của người viết kế hoạch" điểm 7 đến 9. `notification-v1.yaml`: `GET /v1/notifications` trả `items[]` với `id`, `type`, `amount`, `currency`, `fromWalletNumber`, `createdAt`.

- [ ] **Step 4: Sinh mã**

Module Maven `libs/java/contracts-events` sinh lớp Java từ `contracts/events` trong pha build. Gói `libs/ts/contracts-events` sinh TypeScript bằng script `build`. Mã sinh không commit; thư mục sinh nằm trong `.gitignore`. Run: `mise exec -- mvn -q -pl libs/java/contracts-events -am verify` và `mise exec -- pnpm nx build contracts-events`. Expected: cả hai thoát 0.

- [ ] **Step 5: Thêm ba bước vào `check.sh`**

`buf lint`; `buf breaking` so với `main`; `oasdiff breaking` giữa bản ở `main` và bản đang làm với mức báo lỗi mà 0010 ghi. Khi file chưa có ở `main` (lần đầu), bước so sánh in rõ là bỏ qua vì chưa có bản gốc, không báo đạt im lặng.

- [ ] **Step 6: Chứng minh kiểm tra bắt được thay đổi phá vỡ**

Trên một nhánh thử, sau khi Step 2 đã ở `main` của nhánh thử: xoá trường `amount` mà không đánh dấu `reserved`. Expected: `buf breaking` thoát khác 0 và nêu trường. Xoá `toWalletNumber` khỏi thân của `POST /v1/transfers`. Expected: oasdiff thoát khác 0. Dán kết quả vào bản ghi; không merge nhánh thử.

- [ ] **Step 7: Khai báo đầu vào cho Nx**

File dưới `contracts/` là đầu vào của các project dùng chúng, để sửa hợp đồng làm build và test lại mọi bên dùng (thiết kế mục 7.3.1). Chứng minh: commit chỉ sửa `.proto` thì `nx affected` chọn `contracts-events` của cả hai ngôn ngữ.

- [ ] **Step 8: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add event and REST contracts with compatibility checks"
```

### Task 4: Lát hạ tầng trên máy bằng một lệnh

**Files:**

- Create: `deploy/versions.env`, `deploy/compose/infra.yaml`, `scripts/slice.sh`, `docs/how-to/run-the-slice.md`, `changes/stage-1/units/04-local-slice.md`
- Modify: `.gitignore`, `CLAUDE.md`, `docs/how-to/run-checks.md`

**Interfaces:**

- Produces: `bash scripts/slice.sh up|down|status|logs [<tên>]`. `up` thoát 0 khi mọi container báo khoẻ; `status` in mỗi container một dòng kèm trạng thái khoẻ; `down` dừng và giữ dữ liệu; `down --volumes` xoá dữ liệu của lát. File `deploy/compose/.env.local` (bị git bỏ qua) chứa mật khẩu sinh ngẫu nhiên ở lần `up` đầu. Cổng của từng thứ là biến trong `deploy/versions.env` hoặc `.env.local`, có mặc định.

- [ ] **Step 1: Tra image và cách chạy**

Tra trang chính thức của PostgreSQL, Apache Kafka (chế độ không cần ZooKeeper), Keycloak (chạy bằng container, biến môi trường về tên máy, cách nhập realm khi khởi động), MongoDB: tên image chính thức, phiên bản đang được hỗ trợ, cách kiểm khoẻ. Ghi tag và digest vào `deploy/versions.env`.

- [ ] **Step 2: Đo ổ đĩa trước khi tải**

Ghi chỗ trống. Dưới ngưỡng thì dừng.

- [ ] **Step 3: Viết `infra.yaml` và `slice.sh`**

Bốn dịch vụ với kiểm khoẻ; dữ liệu ở volume có tên bắt đầu bằng `wallet-platform-`; không dịch vụ nào mở cổng ra ngoài địa chỉ loopback. `slice.sh` kiểm Docker chạy được, sinh `.env.local` nếu chưa có, và chờ khoẻ có giới hạn thời gian.

- [ ] **Step 4: Kiểm**

Run: `bash scripts/slice.sh up && bash scripts/slice.sh status`
Expected: bốn dòng, đều khoẻ. Run lại `up`. Expected: không tạo lại gì, thoát 0. Run: `bash scripts/slice.sh down --volumes` rồi `docker volume ls`. Expected: không còn volume nào có tiền tố `wallet-platform-`.

- [ ] **Step 5: Kiểm lỗi**

Tắt Docker rồi chạy `up`. Expected: thoát 1 với thông báo rõ. Chiếm sẵn cổng của PostgreSQL rồi chạy `up`. Expected: thoát khác 0 và nêu cổng.

- [ ] **Step 6: Đo bộ nhớ và ổ đĩa**

Dán `docker stats --no-stream` khi lát rỗi, và chỗ trống ổ đĩa sau khi tải.

- [ ] **Step 7: Tài liệu, kiểm, commit**

`run-the-slice.md` ghi ngày gần nhất lệnh chạy thành công (thiết kế mục 7.1).

```bash
git commit -m "feat: add local infrastructure slice started by one command"
```

### Task 5: Realm Keycloak cho tenant, bằng file

**Topics:** `identity-security/keycloak`

**Files:**

- Create: `deploy/keycloak/realms/alpha-realm.json`, `deploy/keycloak/realms/beta-realm.json`, `deploy/tenants/tenants.yaml`, `deploy/tenants/sample-data.yaml`, `deploy/keycloak/test/realm-isolation.test.ts` (hoặc test Java tương đương, chọn theo nơi chạy thuận nhất và ghi lý do), `changes/stage-1/units/05-keycloak-realms.md`
- Modify: `deploy/compose/infra.yaml`, `scripts/slice.sh`, `docs/how-to/run-the-slice.md`

**Interfaces:**

- Produces: realm `alpha` với người dùng `an` và `binh` có `id` cố định ghi trong `sample-data.yaml`; client bảo mật `wallet-web`; `tenants.yaml` với `id`, `host`, `issuer` của từng tenant. Token truy cập có `iss` là issuer của realm, `sub` là `id` của người dùng, và `aud` chứa tên mà resource server kiểm (tên đó ghi trong `tenants.yaml`). Realm `beta` chỉ được nạp trong test.

- [ ] **Step 1: Tra tài liệu Keycloak**

Tra: định dạng file realm và cách nhập lúc khởi động; file nhập có giữ `id` của người dùng không; cách đặt mật khẩu và bí mật của client sau khi nhập mà không ghi chúng vào file realm; cấu hình tên máy để địa chỉ issuer giống nhau khi nhìn từ trình duyệt và từ container khác; cách thêm audience vào token. Ghi nguồn.

- [ ] **Step 2: Viết test cô lập realm (hỏng trước)**

Ba khẳng định của 0018 mục Confirmation, điểm đầu: nạp `alpha` và `beta`, mỗi realm một người dùng cùng địa chỉ email; Admin API trả hai người dùng khác `id`; đăng nhập ở `alpha` bằng mật khẩu của `beta` thất bại. Thêm: token của `an` có `iss` bằng `issuer` của `alpha` trong `tenants.yaml` và `sub` bằng `id` trong `sample-data.yaml`.

- [ ] **Step 3: Viết hai file realm và nối vào lát**

File realm không chứa mật khẩu hay bí mật. `slice.sh up` đặt mật khẩu của `an`, `binh` và bí mật của `wallet-web` từ `.env.local` sau khi Keycloak khoẻ, và in ra nơi đọc chúng, không in giá trị.

- [ ] **Step 4: Kiểm issuer từ hai phía**

Lấy cấu hình OIDC của realm `alpha` từ máy chủ (ngoài container) và từ một container trong mạng của lát. Expected: giá trị `issuer` giống nhau từng ký tự. Khác nhau: sửa cấu hình tên máy theo tài liệu, không nới kiểm tra issuer ở resource server.

- [ ] **Step 5: Chạy test, quét bí mật, commit**

Run: test ở Step 2. Expected: đạt. Run: `mise exec -- gitleaks dir deploy/keycloak` (tra lệnh con đúng của phiên bản đang khoá trước khi chạy). Expected: không có phát hiện.

```bash
git commit -m "feat: add keycloak realms for the seeded tenant and the test tenant"
```

### Task 6: Service ví và sổ cái: khung, lược đồ, dữ liệu mẫu

**Topics:** `data/postgresql`, `backend-java/java-spring-boot`, `testing/integration-testing`

**Files:**

- Create: `services/wallet-ledger/pom.xml`, `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/LedgerApplication.java`, `services/wallet-ledger/src/main/resources/db/migration/V1__ledger_schema.sql`, `V2__append_only_guards.sql`, `services/wallet-ledger/src/main/resources/db/sample/` (migration dữ liệu mẫu, chỉ chạy khi bật bằng cấu hình), các lớp test dưới `src/test/java/dev/walletplatform/ledger/schema/`, `changes/stage-1/units/06-ledger-schema.md`
- Delete: `libs/java/build-smoke/`
- Modify: `pom.xml`, `libs/java/platform-parent/pom.xml` (phiên bản thư viện mới), `CLAUDE.md` (bản đồ thư mục)

**Interfaces:**

- Produces: các bảng, mọi bảng có `tenant_id`:
  - `account(id, tenant_id, type, owner_subject, wallet_number, currency, allow_negative, created_at)`, duy nhất `(tenant_id, wallet_number)` và `(tenant_id, owner_subject)` cho ví người dùng;
  - `ledger_transaction(id, tenant_id, kind, initiator_subject, idempotency_key, request_hash, reverses_transaction_id, created_at)`, `kind` thuộc `OPENING`, `TRANSFER`, `REVERSAL`, duy nhất `(tenant_id, initiator_subject, idempotency_key)`;
  - `ledger_entry(id, tenant_id, transaction_id, account_id, direction, amount, created_at)`, `direction` thuộc `DEBIT`, `CREDIT`, `amount > 0`;
  - `account_balance(account_id, tenant_id, balance, updated_at)`;
  - `outbox_event(id, tenant_id, event_type, message_key, payload, trace_parent, created_at, published_at)`.
- Produces: điểm kiểm khoẻ của Spring Boot Actuator; cấu hình `walletplatform.tenants[]`.

- [ ] **Step 1: Tra và khoá thư viện**

Tra phiên bản và cách dùng với Spring Boot đang khoá ở POM cha: Flyway, driver PostgreSQL, Testcontainers (PostgreSQL), cách Spring Boot nối container test vào cấu hình. Ghi nguồn. Khoá phiên bản ở POM cha.

- [ ] **Step 2: Viết test lược đồ (hỏng trước)**

- `migrationsApplyOnEmptyDatabase`: Flyway chạy hết trên PostgreSQL trong container.
- `ledgerEntryCannotBeUpdatedOrDeleted_IT18`: `UPDATE` và `DELETE` trên `ledger_entry` và `ledger_transaction` bằng tài khoản của ứng dụng đều bị cơ sở dữ liệu từ chối.
- `entryAmountMustBePositive`: chèn `amount` bằng 0 hoặc âm bị từ chối.
- `uniqueKeysIncludeTenant_IT17`: cùng `wallet_number` và cùng `idempotency_key` ở hai tenant chèn được; trùng trong một tenant bị từ chối.
- `sampleDataOpensWalletsByDoubleEntry_IT01`: sau migration dữ liệu mẫu, tenant `alpha` có hai ví với `owner_subject` bằng `id` trong `deploy/tenants/sample-data.yaml`; mỗi ví có một giao dịch `OPENING`; tổng nợ bằng tổng có; số dư bằng giá trị trong file dữ liệu mẫu; tài khoản `SYSTEM_TEST_FUNDS` âm đúng bằng tổng hai số dư.
- `sampleDataIsOffByDefault`: không bật cấu hình thì không có hàng nào trong `account`.

- [ ] **Step 3: Viết migration và khung ứng dụng**

Chặn sửa, xoá bằng hai lớp: quyền của tài khoản ứng dụng (không có `UPDATE`, `DELETE` trên hai bảng sổ cái) và trigger từ chối. Migration chạy bằng một tài khoản khác tài khoản ứng dụng. Giá trị dữ liệu mẫu đọc từ `deploy/tenants/sample-data.yaml`, không lặp lại trong SQL.

- [ ] **Step 4: Chạy test**

Run: `mise exec -- mvn -q -pl services/wallet-ledger -am verify`
Expected: mọi test ở Step 2 đạt.

- [ ] **Step 5: Xoá `build-smoke`, nối vào lát**

`slice.sh up` chạy migration và dữ liệu mẫu của `alpha`. `check.sh` vẫn thoát 0 sau khi xoá module tạm; Nx thấy project `wallet-ledger`.

- [ ] **Step 6: Tài liệu, kiểm, commit**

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
  - ngoại lệ `UnbalancedPostingException`, `InsufficientFundsException`, `AccountNotFoundException`;
  - `PostedTransaction LedgerPostingService.reverse(String tenantId, UUID transactionId, String initiatorSubject, String idempotencyKey)`.

- [ ] **Step 1: Viết test đơn vị cho luật (hỏng trước)**

- `rejectsUnbalancedLines_IT13`: tổng nợ khác tổng có thì ném `UnbalancedPostingException`, không ghi gì.
- `rejectsFewerThanTwoLines`, `rejectsNonPositiveAmount`, `rejectsLinesAcrossTenants`.

- [ ] **Step 2: Viết test tích hợp (hỏng trước)**

- `postWritesEntriesAndBalancesInOneTransaction_IT13`.
- `overdraftIsRejectedAndNothingIsWritten_IT12`: ví có 100, ghi nợ 101: `InsufficientFundsException`; số hàng của `ledger_entry` và số dư không đổi.
- `systemTestFundsMayGoNegative`.
- `failureAfterEntriesRollsEverythingBack_IT14`: chèn lỗi giả sau khi ghi bút toán và trước khi cập nhật số dư; sau đó không còn hàng nào của giao dịch.
- `reverseWritesMirrorEntries_IT18`: giao dịch đảo có `kind` là `REVERSAL`, trỏ tới giao dịch gốc, các dòng đổi chiều; đảo hai lần cùng một giao dịch bị từ chối.
- `concurrentDebitsNeverOverdraw` (Review Focus 1): ví có 1.000; 20 luồng cùng ghi nợ 100; đúng 10 lần thành công, số dư cuối bằng 0.
- `oppositeTransfersDoNotDeadlock` (Review Focus 1): 50 cặp ghi A sang B và B sang A chạy song song xong trong giới hạn thời gian của test; tổng hai số dư không đổi.

- [ ] **Step 3: Viết `LedgerPostingService`**

Khoá các hàng `account_balance` liên quan theo thứ tự `account_id` tăng dần trước khi kiểm số dư; đây là điều test `oppositeTransfersDoNotDeadlock` kiểm. Mức cô lập của giao dịch chọn sau khi tra tài liệu PostgreSQL về khoá hàng, ghi lý do trong trang `acid-transactions`.

- [ ] **Step 4: Chạy test**

Run: `mise exec -- mvn -q -pl services/wallet-ledger -am verify`
Expected: đạt; hai test đồng thời chạy 20 lần liên tiếp không hỏng lần nào (dán lệnh lặp và kết quả).

- [ ] **Step 5: Tài liệu, kiểm, commit**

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

- [ ] **Step 1: Viết test của service (hỏng trước)**

- `transferMovesMoney_IT04`: An có 1.000.000, chuyển 150.000 cho Bình: số dư 850.000 và 350.000; một giao dịch `TRANSFER` với hai dòng.
- `sameKeySameBodyIsReplayed_IT16`: gọi hai lần cùng khoá: lần hai có `replayed` là `true`, cùng `transferId`; sổ cái có một giao dịch; An bị trừ một lần.
- `sameKeyDifferentBodyIsRejected`: mã lỗi `IDEMPOTENCY_KEY_REUSED`, không ghi gì.
- `sameKeyInTwoTenantsIsTwoTransfers_IT17`.
- `concurrentSameKeyWritesOnce` (Review Focus 2): 10 luồng cùng khoá, cùng nội dung: đúng một giao dịch; cả 10 lời gọi trả cùng `transferId`, không lời gọi nào ném lỗi không được xử lý.
- `recipientInOtherTenantIsNotFound_IT11`: `WALLET_NOT_FOUND`, sổ cái của cả hai tenant không đổi.
- `transferToOwnWalletIsRejected`: `SAME_WALLET`.
- `insufficientFundsWritesNothing_IT12`: `INSUFFICIENT_FUNDS`.

- [ ] **Step 2: Viết test của lớp HTTP (hỏng trước)**

- `returns201ThenReplays200WithHeader_IT15_IT16`.
- `missingIdempotencyKeyIs400_IT15`; `malformedIdempotencyKeyIs400` (65 ký tự; có dấu cách).
- Bảng số tiền ở biên (Review Focus 5): `0`, `-1`, `1.5`, `"abc"`, `9223372036854775808`, thiếu trường: đều 400 `INVALID_AMOUNT`; `currency` là `USD`: 400 `UNSUPPORTED_CURRENCY`; sau mỗi trường hợp số hàng của `ledger_entry` không đổi.
- `noteLongerThan140IsRejected`.
- `responsesMatchOpenApi`: mỗi câu trả lời của các test trên hợp lệ theo `wallet-ledger-v1.yaml` (tra thư viện kiểm câu trả lời theo OpenAPI cho Java; ghi nguồn).
- `walletMeReturnsOwnBalance_IT03`.

- [ ] **Step 3: Viết service và controller**

`request_hash` là băm của nội dung lệnh đã chuẩn hoá; so nó khi gặp lại khoá. Cuộc đua ở `concurrentSameKeyWritesOnce` được giải bằng ràng buộc duy nhất của cơ sở dữ liệu: lời gọi thua bắt lỗi trùng khoá, đọc lại giao dịch đã ghi và trả về như gửi lại.

- [ ] **Step 4: Chạy test**

Run: `mise exec -- mvn -q -pl services/wallet-ledger -am verify`
Expected: đạt; `concurrentSameKeyWritesOnce` chạy 20 lần liên tiếp không hỏng.

- [ ] **Step 5: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add transfer command with idempotency key"
```

### Task 9: Xác thực token, tenant từ issuer, lỗi hai ngôn ngữ

**Topics:** `architecture/multi-tenant`

**Files:**

- Create: `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/security/`, `.../ledger/web/ProblemAdvice.java`, `src/main/resources/messages.properties`, `messages_en.properties`, test dưới `src/test/java/dev/walletplatform/ledger/security/` và `.../web/`, `changes/stage-1/units/09-ledger-security-i18n.md`

**Interfaces:**

- Consumes: `walletplatform.tenants[]`; realm `alpha`, `beta` của Task 5.
- Produces: `CallerContext(String tenantId, String subject)` dựng từ token đã xác thực: `tenantId` là tenant có `issuer` bằng `iss` của token; `subject` là `sub`. Mọi lỗi của service ra dạng `application/problem+json` với `code`; `title` và `detail` theo `Accept-Language`, mặc định tiếng Việt.

- [ ] **Step 1: Tra tài liệu**

Tra tài liệu Spring Security về resource server với nhiều issuer tin cậy (0018 nêu `fromTrustedIssuers` cho bản phản ứng; tìm bản tương ứng cho ứng dụng servlet), kiểm audience, và tài liệu Spring về Problem Details và nguồn thông điệp theo ngôn ngữ. Ghi nguồn.

- [ ] **Step 2: Viết test (hỏng trước), với Keycloak thật trong container**

- `tokenFromAlphaResolvesTenantAlpha`.
- `tokenFromUntrustedIssuerIs401`: token ký bởi một realm không có trong danh sách.
- `tokenWithoutExpectedAudienceIs401`.
- `expiredTokenIs401`.
- `noTokenIs401_IT09`: mã lỗi `UNAUTHENTICATED`.
- `callerOnlySeesOwnWallet`: token của Bình gọi `GET /v1/wallets/me` thấy ví của Bình.
- `everyRepositoryQueryFiltersByTenant`: với dữ liệu của `alpha` và `beta` cùng có số ví `0000000001`, token của `alpha` không bao giờ đọc được hàng của `beta` (lặp qua mọi phương thức đọc công khai của kho dữ liệu).
- `errorsAreLocalised_IT06`: cùng một lỗi `INSUFFICIENT_FUNDS` trả `title` tiếng Việt khi không có `Accept-Language`, tiếng Anh với `Accept-Language: en`; `code` giống nhau.
- `everyErrorCodeHasBothLanguages`: mỗi mã lỗi của bảng "Hợp đồng dùng chung" có khoá ở cả hai file thông điệp.

- [ ] **Step 3: Viết cấu hình bảo mật và `ProblemAdvice`**

Danh sách issuer tin cậy đọc từ `walletplatform.tenants[]`; không có đường nào tin một issuer ngoài danh sách.

- [ ] **Step 4: Chạy test, tài liệu, kiểm, commit**

Run: `mise exec -- mvn -q -pl services/wallet-ledger -am verify`
Expected: đạt.

```bash
git commit -m "feat: resolve tenant from token issuer and localise ledger errors"
```

---

## Tuần 3: sự kiện, cổng, thông báo, giao diện

### Task 10: Outbox và phát sự kiện ra Kafka

**Topics:** `messaging/kafka`, `messaging/event-driven-design`, `distributed-systems/eventual-consistency`

**Files:**

- Create: `services/wallet-ledger/src/main/java/dev/walletplatform/ledger/outbox/` (`OutboxWriter`, `OutboxRelay`, `TransferCompletedMapper`), test dưới `src/test/java/dev/walletplatform/ledger/outbox/`, `changes/stage-1/units/10-outbox-kafka.md`
- Modify: `TransferService` (ghi outbox trong cùng giao dịch), `deploy/compose/infra.yaml` (tạo topic)

**Interfaces:**

- Consumes: `TransferCompleted` của Task 3; bảng `outbox_event` của Task 6.
- Produces: mỗi lệnh chuyển thành công có đúng một hàng `outbox_event` với `event_type` là `TransferCompleted`, `message_key` là `<tenant_id>:<to_wallet_number>`, `payload` là message Protobuf đã mã hoá, `trace_parent` là ngữ cảnh trace của yêu cầu. `OutboxRelay` gửi hàng chưa phát lên topic `wallet.transfer-completed.v1` kèm header `event-id` (bằng `event_id` trong message), `event-type`, `traceparent`, rồi ghi `published_at`. Bảo đảm: ít nhất một lần; `event_id` không đổi giữa các lần gửi lại.

- [ ] **Step 1: Tra tài liệu**

Tra tài liệu Spring for Apache Kafka (gửi có xác nhận, giới hạn thời gian gửi), Testcontainers cho Kafka, và tài liệu PostgreSQL về đọc hàng với khoá bỏ qua hàng đang bị khoá. Ghi nguồn.

- [ ] **Step 2: Viết test (hỏng trước)**

- `transferWritesOutboxRowInSameTransaction_IT19`.
- `rolledBackTransferLeavesNoOutboxRow_IT19`: dùng lỗi giả của Task 7.
- `replayedTransferWritesNoSecondEvent_IT16`.
- `relayPublishesProtobufWithHeaders_IT20`: bên nghe test đọc được message, giải mã thành `TransferCompleted` với mười trường đúng, và ba header.
- `transferSucceedsWhileKafkaIsDown` (Review Focus 3): dừng container Kafka; lệnh chuyển trả 201 trong giới hạn thời gian; bật lại Kafka; sự kiện tới.
- `relayCrashAfterSendRepublishesSameEventId` (Review Focus 3): cho tiến trình chuyển tiếp dừng sau khi gửi và trước khi ghi `published_at`; lần chạy sau gửi lại; hai message có cùng `event-id`.
- `twoRelaysDoNotBlockEachOther`: hai tiến trình chuyển tiếp cùng chạy, không hàng nào bị bỏ sót.
- `relayKeepsOrderPerMessageKey`.

- [ ] **Step 3: Viết `OutboxWriter`, `OutboxRelay`**

Chu kỳ quét, kích thước lô, giới hạn thời gian gửi là cấu hình. Tiến trình chuyển tiếp không cập nhật bảng sổ cái; nó chỉ cập nhật `outbox_event.published_at` (bảng này không thuộc phạm vi chỉ-ghi-thêm của IT-18; ghi rõ trong trang `event-driven-design`).

- [ ] **Step 4: Chạy test, đo, tài liệu, commit**

Run: `mise exec -- mvn -q -pl services/wallet-ledger -am verify`
Expected: đạt.

```bash
git commit -m "feat: publish transfer events through a transactional outbox"
```

### Task 11: Schema registry và chế độ tương thích

Task này chỉ làm khi chủ dự án chọn registry chạy từ chặng 1 (0020, mục "Câu hỏi cho chủ dự án"). Nếu chủ dự án chọn chặng 3: bỏ task, ghi một dòng vào bản ghi của Task 10, và các task sau dùng message Protobuf không có khung của registry.

**Files:**

- Create: `deploy/compose/registry.yaml` (hoặc thêm vào `infra.yaml`), `contracts/registry/` (script đăng ký lược đồ và đặt chế độ), test dưới `services/wallet-ledger/src/test/java/dev/walletplatform/ledger/outbox/registry/`, `changes/stage-1/units/11-schema-registry.md`
- Modify: `OutboxRelay` hoặc `TransferCompletedMapper` (dùng serializer có registry), `deploy/versions.env`, `scripts/slice.sh`

**Interfaces:**

- Produces: subject của topic `wallet.transfer-completed.v1` ở chế độ `BACKWARD_TRANSITIVE`; message trên topic theo định dạng khung của Confluent. Task 13 dùng deserializer có registry của gói `@confluentinc/schemaregistry` mà 0020 nêu.

- [ ] **Step 1: Tra tài liệu và đo trước**

Tra tài liệu Confluent Schema Registry (image, cấu hình tối thiểu với Kafka của lát, API đặt chế độ tương thích theo subject, serializer Protobuf cho Java, cách đặt tên subject). Đo ổ đĩa trước khi tải image (0020 ghi image khoảng 605 MB nén).

- [ ] **Step 2: Viết test (hỏng trước)**

- `subjectUsesBackwardTransitive`.
- `incompatibleSchemaIsRejectedByRegistry`: đăng ký một bản xoá trường `amount`: registry trả lỗi không tương thích.
- `compatibleSchemaIsAccepted`: thêm một trường tuỳ chọn mới.
- `relayPublishesFramedMessage`: bên nghe test dùng deserializer có registry đọc được.
- `relayDoesNotRegisterSchemasAtRuntime`: tắt tự đăng ký ở serializer; lược đồ chỉ vào registry qua script trong `contracts/registry/`.

- [ ] **Step 3: Nối vào lát, đo bộ nhớ**

Dán `docker stats --no-stream` của container registry khi rỗi. Nếu lát vượt khoảng 8 GB: ghi số đo, báo; không tự bỏ thành phần nào.

- [ ] **Step 4: Chạy test, tài liệu, commit**

```bash
git commit -m "feat: add schema registry with backward-transitive compatibility"
```

### Task 12: Cổng API

**Topics:** `architecture/api-gateway`, `identity-security/oauth2-oidc`

**Files:**

- Create: `services/api-gateway/pom.xml`, `services/api-gateway/src/main/java/dev/walletplatform/gateway/` (`GatewayApplication`, `TenantResolver`, `TenantIssuerFilter`, cấu hình route, cấu hình bảo mật, xử lý lỗi), `src/main/resources/messages*.properties`, test dưới `src/test/java/dev/walletplatform/gateway/`, `changes/stage-1/units/12-api-gateway.md`
- Modify: `pom.xml`, `deploy/compose/` (thêm cổng), `scripts/slice.sh`

**Interfaces:**

- Consumes: `walletplatform.tenants[]`; hai service phía sau.
- Produces: cổng nhận `Host` của yêu cầu, tìm tenant có `host` khớp (không phân biệt hoa thường, bỏ phần cổng), xác thực token với issuer của đúng tenant đó, rồi chuyển tiếp nguyên header `Authorization`. Route: `/v1/wallets/**` và `/v1/transfers/**` tới sổ cái; `/v1/notifications/**` tới thông báo. Lỗi của cổng: `UNAUTHENTICATED` (401), `TENANT_MISMATCH` (403), tên máy không thuộc tenant nào (404), cùng định dạng lỗi của Task 9. Một điểm cuối chẩn đoán trả về tên máy cổng nhận được, chỉ bật bằng cấu hình (0022 mục Confirmation cần nó).

- [ ] **Step 1: Tra tài liệu**

Tra phiên bản Spring Cloud tương thích với Spring Boot đang khoá, tài liệu Spring Cloud Gateway (route bằng cấu hình, giới hạn thời gian theo route, header chuyển tiếp và cách cổng xử lý `X-Forwarded-*`), và `JwtIssuerReactiveAuthenticationManagerResolver` mà 0018 nêu. Ghi nguồn.

- [ ] **Step 2: Viết test (hỏng trước), Keycloak thật, hai service phía sau là máy chủ giả**

- `validTokenForMatchingHostIsForwarded`.
- `noTokenIsRejectedBeforeReachingBackend_IT09`: máy chủ giả không nhận yêu cầu nào.
- `tokenOfOtherTenantIsRejected_IT10`: token của `beta` gửi tới `alpha.localhost`: 403 `TENANT_MISMATCH`; máy chủ giả không nhận gì.
- `untrustedIssuerIsRejected`.
- `hostIsMatchedCaseInsensitivelyAndWithoutPort` (Review Focus 4): `ALPHA.localhost:8080` khớp `alpha`.
- `unknownHostIs404`.
- `clientSuppliedForwardedHostIsIgnored` (Review Focus 4): `Host` là `alpha.localhost`, `X-Forwarded-Host` là `beta.localhost`, token của `beta`: bị từ chối. Ghi trong trang `api-gateway` cổng tin header nào khi đứng sau lớp biên (Task 24) và cấu hình nào bật điều đó.
- `backendTimeoutBecomes504WithProblemBody`: máy chủ giả trả lời chậm hơn giới hạn đã cấu hình.
- `gatewayErrorsAreLocalised_IT06`.
- `backendProblemBodyPassesThroughUnchanged`.

- [ ] **Step 3: Viết cổng**

Không giới hạn tần suất, không ngắt mạch (thiết kế mục 12.2 xếp chúng vào "chưa làm").

- [ ] **Step 4: Chạy test, nối vào lát, tài liệu, commit**

Run: `mise exec -- mvn -q -pl services/api-gateway -am verify`
Expected: đạt. Với lát đang chạy: lấy token của `an` rồi gọi `GET /v1/wallets/me` qua cổng ở `alpha.localhost`. Expected: 200 với số dư mẫu.

```bash
git commit -m "feat: add api gateway with token and tenant checks"
```

### Task 13: Service thông báo: nghe sự kiện và lưu

**Topics:** `backend-polyglot/nestjs`, `backend-polyglot/kafkajs`, `data/mongodb`

**Files:**

- Create: `services/notification/package.json`, `services/notification/src/` (`main.ts`, `app.module.ts`, `transfer-events/transfer-events.consumer.ts`, `notifications/notification.repository.ts`, `notifications/notification.model.ts`, `config/`), test cạnh mã (`*.spec.ts`) và test tích hợp dưới `services/notification/test/`, `docs/architecture/09-decisions/00NN-node-kafka-client.md`, `changes/stage-1/units/13-notification-consumer.md`
- Modify: `deploy/compose/`, `scripts/slice.sh`

**Interfaces:**

- Consumes: topic và message của bảng "Hợp đồng dùng chung"; gói `@wallet-platform/contracts-events`; định dạng khung của registry nếu Task 11 đã làm.
- Produces: collection `notifications` với tài liệu `{ _id: <event_id>, tenantId, recipientSubject, type: "TRANSFER_RECEIVED", amount, currency, fromWalletNumber, createdAt }`; `NotificationRepository.insertIfAbsent(notification): Promise<boolean>` và `NotificationRepository.listForRecipient(tenantId, recipientSubject, limit): Promise<Notification[]>`.

- [ ] **Step 1: Chọn client Kafka cho Node bằng trang quyết định**

Yêu cầu gốc nêu `kafkajs`; bản ghi đơn vị 12 của chặng 0 ghi `kafkajs` không có bản phát hành nào từ đầu năm 2023. Tra trang phát hành của `kafkajs` và của client JavaScript do Confluent phát hành, và phần tích hợp Kafka trong tài liệu NestJS. Viết trang quyết định với ít nhất hai phương án, yếu tố: còn được bảo trì, hỗ trợ commit offset bằng tay, hỗ trợ header, dùng được với deserializer của registry. Trang `kafkajs` vẫn được viết dù chọn bên nào, vì yêu cầu gốc nêu nó: nếu không chọn, trang ghi lý do và phần so sánh.

- [ ] **Step 2: Tra phần còn lại**

Tài liệu NestJS (ứng dụng vừa có HTTP vừa có bên nghe), driver MongoDB, Testcontainers cho Node. Ghi nguồn. Thêm project vào Nx với các target `lint`, `typecheck`, `test`, `build`.

- [ ] **Step 3: Viết test (hỏng trước), Kafka và MongoDB thật trong container**

- `storesNotificationForRecipient_IT05`.
- `duplicateEventIsStoredOnce` (Review Focus 3): cùng `event-id` tới hai lần: một tài liệu.
- `offsetIsCommittedOnlyAfterStore`: làm MongoDB lỗi ở lần ghi đầu; message được xử lý lại và cuối cùng được lưu.
- `eventsPublishedWhileStoppedArriveAfterRestart_IT22`: dừng bên nghe, phát ba sự kiện, bật lại: ba thông báo.
- `malformedMessageDoesNotBlockThePartition`: một message không giải mã được bị ghi log lỗi kèm offset và bỏ qua; message sau vẫn được xử lý. Ghi trong trang `kafka` rằng hàng đợi thư chết chưa có ở chặng 1.
- `senderGetsNoNotification`.
- `notificationKeepsTenantOfEvent`.

- [ ] **Step 4: Viết bên nghe và kho dữ liệu**

Khử trùng bằng `_id` là `event_id`. Tên nhóm bên nghe, topic, địa chỉ là cấu hình.

- [ ] **Step 5: Chạy test, nối vào lát, đo bộ nhớ, tài liệu, commit**

Run: `mise exec -- pnpm nx run-many -t lint typecheck test -p notification`
Expected: đạt.

```bash
git commit -m "feat: add notification service consuming transfer events"
```

### Task 14: Service thông báo: API đọc

**Files:**

- Create: `services/notification/src/notifications/notifications.controller.ts`, `src/auth/` (xác thực token nhiều issuer), `src/problem/` (định dạng lỗi, thông điệp hai ngôn ngữ), test cạnh mã và dưới `test/`, `changes/stage-1/units/14-notification-api.md`

**Interfaces:**

- Consumes: `NotificationRepository.listForRecipient` của Task 13; `notification-v1.yaml` của Task 3; `walletplatform.tenants[]`.
- Produces: `GET /v1/notifications?limit=<1..100, mặc định 20>` trả thông báo của chính người gọi trong tenant của token, mới nhất trước; lỗi cùng định dạng và cùng mã `UNAUTHENTICATED` như Task 9.

- [ ] **Step 1: Tra tài liệu**

Tra cách xác thực JWT với nhiều issuer tin cậy trong NestJS (thư viện nào, có kiểm `aud`, có lưu đệm khoá công khai). Ghi nguồn; lựa chọn thư viện ghi trong bản ghi.

- [ ] **Step 2: Viết test (hỏng trước), Keycloak thật**

- `returnsOwnNotificationsNewestFirst_IT05`.
- `doesNotReturnOtherUsersNotifications`.
- `doesNotReturnOtherTenantsNotifications`: cùng `recipientSubject` ở `beta`.
- `noTokenIs401`, `untrustedIssuerIs401`, `wrongAudienceIs401`.
- `limitOutOfRangeIs400`.
- `responsesMatchOpenApi`.
- `errorsAreLocalised_IT06`.

- [ ] **Step 3: Viết controller và xác thực, chạy test**

Run: `mise exec -- pnpm nx run-many -t lint typecheck test -p notification`
Expected: đạt. Với lát đang chạy: chuyển tiền bằng token của `an` qua cổng, rồi `GET /v1/notifications` bằng token của `binh` qua cổng. Expected: một thông báo với đúng số tiền.

- [ ] **Step 4: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add notification read API"
```

### Task 15: Contract test cho sự kiện chuyển tiền

**Topics:** `testing/contract-testing`

**Files:**

- Create: `services/notification/test/contract/transfer-completed.consumer.pact.spec.ts`, `services/wallet-ledger/src/test/java/dev/walletplatform/ledger/contract/TransferCompletedProviderPactTest.java`, `changes/stage-1/units/15-event-contract-test.md`
- Delete: `spikes/pact-protobuf/`
- Modify: cấu hình Nx của hai project, `scripts/check.sh` nếu cần, `docs/how-to/run-checks.md`

**Interfaces:**

- Consumes: cách cấu hình và các gói đã thử ở Task 2.
- Produces: file hợp đồng do test của bên nghe sinh ra, ở một đường dẫn đầu ra của project `notification` mà project `wallet-ledger` khai là đầu vào; target kiểm bên phát phụ thuộc target sinh hợp đồng của bên nghe.

- [ ] **Step 1: Viết test của bên nghe**

Hợp đồng chỉ nêu các trường service thông báo thật sự đọc: `event_id`, `tenant_id`, `recipient_subject`, `amount` (số nguyên lớn hơn 0), `currency`, `from_wallet_number`, `occurred_at`. Test đưa message mẫu qua đúng hàm xử lý của bên nghe ở Task 13, không qua một hàm viết riêng cho test.

- [ ] **Step 2: Viết bước xác minh của bên phát**

Message đem xác minh do `TransferCompletedMapper` của Task 10 tạo từ một giao dịch mẫu, không dựng tay.

- [ ] **Step 3: Chạy theo đồ thị của Nx**

Run: `mise exec -- pnpm nx affected -t test --base=origin/main`
Expected: test của bên nghe chạy trước, bước xác minh của bên phát chạy sau và đạt.

- [ ] **Step 4: Chứng minh CI bắt được (IT-21)**

Trên một nhánh thử: đổi tên trường `recipient_subject` trong mapper thành giá trị rỗng, hoặc bỏ không gán. Đẩy lên, mở pull request thử. Expected: job `check` hỏng ở bước xác minh và nêu trường. Dán liên kết lần chạy; đóng pull request thử không merge.

- [ ] **Step 5: Chứng minh sửa hợp đồng làm chạy lại bên phát**

Commit chỉ sửa test của bên nghe. Expected: `nx affected` chọn cả target kiểm của `wallet-ledger`.

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "test: add message contract test for transfer events"
```

### Task 16: Ứng dụng ví: khung, hai ngôn ngữ, đăng nhập

**Topics:** `frontend/nextjs`

**Files:**

- Create: `apps/wallet-web/` (ứng dụng Next.js: `package.json`, cấu hình, `src/app/[locale]/` với trang chủ và bố cục, `src/auth/` phần phiên phía server, `src/i18n/` với `messages/vi.json`, `messages/en.json`, `src/tenant/` đọc tenant từ tên máy), test cạnh mã, `docs/architecture/09-decisions/00NN-wallet-web-auth-and-i18n-libraries.md`, `changes/stage-1/units/16-wallet-web-login.md`
- Modify: `deploy/compose/`, `scripts/slice.sh`

**Interfaces:**

- Consumes: realm và client `wallet-web` của Task 5; `walletplatform.tenants[]`; cổng của Task 12.
- Produces: `getSession(): Promise<Session | null>` phía server, với `Session { tenantId, subject, displayName, accessToken, expiresAt }`; `apiFetch(path, init): Promise<Response>` phía server, gọi cổng ở đúng tên máy của tenant kèm token và `Accept-Language` của ngôn ngữ đang chọn, và làm mới token khi sắp hết hạn. Trình duyệt chỉ có cookie phiên.

- [ ] **Step 1: Chọn thư viện bằng trang quyết định**

Tra hướng dẫn xác thực và hướng dẫn đa ngôn ngữ trong tài liệu Next.js của phiên bản hiện hành, và tài liệu của các thư viện mà hai hướng dẫn đó nêu. Viết một trang quyết định cho hai lựa chọn: thư viện OIDC phía server (yếu tố: client bảo mật với authorization code và PKCE, làm mới token, nhiều issuer theo tên máy, phiên ở cookie mã hoá hay ở kho phía server) và thư viện đa ngôn ngữ (yếu tố: dùng được ở cả thành phần phía server và phía trình duyệt, định dạng số và ngày theo ngôn ngữ). Ghi nguồn.

- [ ] **Step 2: Viết test (hỏng trước)**

- `everyMessageKeyExistsInBothLanguages_IT06`: hai file thông điệp có cùng tập khoá.
- `layoutShowsTestEnvironmentNotice_IT07`: bố cục của mọi trang có dòng thông báo môi trường thử nghiệm ở cả hai ngôn ngữ.
- `noSignUpRouteExists_IT08`: không có trang hay liên kết đăng ký.
- `tenantIsResolvedFromHost`: `alpha.localhost` ra tenant `alpha`; tên máy lạ ra trang lỗi, không ra tenant mặc định.
- `unauthenticatedVisitRedirectsToTenantRealm_IT02`: địa chỉ chuyển hướng thuộc issuer của `alpha`.
- `sessionCookieIsHttpOnlySecureSameSite`: theo 0019.
- `expiredAccessTokenIsRefreshedOnce`: hai lời gọi `apiFetch` đồng thời khi token đã hết hạn chỉ gây một lần làm mới.
- `refreshFailureEndsSessionAndRedirectsToLogin`.
- `apiFetchSendsAcceptLanguageOfActiveLocale`.

- [ ] **Step 3: Viết khung ứng dụng**

Mặc định tiếng Việt; có nút đổi ngôn ngữ. Thương hiệu của tenant (tên hiển thị) đọc từ cấu hình tenant. Kiểm cookie `Secure` dùng được ở `http://alpha.localhost` trên trình duyệt mà Playwright dùng; không được thì ghi kết quả và bật TLS cho lát theo tài liệu, không bỏ thuộc tính `Secure`.

- [ ] **Step 4: Chạy test và thử tay có ghi lại**

Run: `mise exec -- pnpm nx run-many -t lint typecheck test build -p wallet-web`
Expected: đạt. Với lát đang chạy: mở `alpha.localhost` bằng trình duyệt tự động, đăng nhập bằng `an`, thấy tên hiển thị. Ghi các bước và kết quả.

- [ ] **Step 5: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add wallet web app with server-side login and two languages"
```

### Task 17: Ứng dụng ví: số dư, chuyển tiền, thông báo

**Files:**

- Create: `apps/wallet-web/src/app/[locale]/wallet/` (trang số dư), `.../transfer/` (biểu mẫu và server action), `.../notifications/` (danh sách), `src/api/` (kiểu sinh từ hai file OpenAPI), test cạnh mã, `changes/stage-1/units/17-wallet-web-features.md`

**Interfaces:**

- Consumes: `getSession`, `apiFetch` của Task 16; hai file OpenAPI của Task 3.
- Produces: các trang `/wallet`, `/transfer`, `/notifications` dưới tiền tố ngôn ngữ; server action `submitTransfer(formData): Promise<TransferFormState>`.

- [ ] **Step 1: Sinh kiểu từ OpenAPI**

Tra công cụ sinh kiểu TypeScript từ OpenAPI, khoá phiên bản. Kiểu sinh không commit.

- [ ] **Step 2: Viết test (hỏng trước)**

- `walletPageShowsBalanceFormattedForLocale_IT03`: 1.000.000 hiện theo quy ước số của từng ngôn ngữ, kèm đơn vị tiền.
- `transferFormCreatesOneIdempotencyKeyPerSubmission_IT15`: khoá sinh khi biểu mẫu mở; bấm gửi hai lần liền nhau gửi cùng một khoá; sau khi thành công, biểu mẫu mới có khoá mới.
- `retryAfterNetworkErrorReusesTheKey_IT16`.
- `apiErrorCodeIsShownInActiveLanguage_IT06`: `INSUFFICIENT_FUNDS`, `WALLET_NOT_FOUND`, `SAME_WALLET`, `INVALID_AMOUNT` mỗi mã có thông điệp ở hai ngôn ngữ; mã lạ ra thông điệp chung, không ra mã thô.
- `amountFieldRejectsNonIntegerBeforeSubmit`.
- `notificationsPageRendersTransferReceivedFromParameters_IT05`: câu dựng từ `amount`, `currency`, `fromWalletNumber` theo ngôn ngữ.
- `emptyNotificationsShowsEmptyState`.
- `pagesAreNotCachedAcrossUsers`: hai phiên khác nhau không thấy dữ liệu của nhau (tra cơ chế lưu đệm của Next.js và ghi cấu hình đã dùng).

- [ ] **Step 3: Viết ba trang**

Số tiền nhập là số nguyên đồng. Không có chức năng nạp, rút (thiết kế mục 2.3 điểm 1).

- [ ] **Step 4: Chạy test, thử trọn luồng với lát, tài liệu, commit**

Run: `mise exec -- pnpm nx run-many -t lint typecheck test build -p wallet-web`
Expected: đạt.

```bash
git commit -m "feat: add balance, transfer and notification pages"
```

### Task 18: Danh sách quyền IAM và bảng chi phí cho buổi dựng

Task này phải xong trong tuần 3, vì chủ dự án cần danh sách quyền để tạo tài khoản IAM trước tuần 4 (thiết kế mục 15).

**Files:**

- Create: `infra/aws/iam/agent-session-policy.json`, `infra/aws/iam/README.md`, `docs/how-to/aws-session.md` (phần chuẩn bị), `changes/stage-1/units/18-aws-iam-and-cost.md`
- Modify: `docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md` (nếu giá đã đổi)

**Interfaces:**

- Produces: một chính sách IAM chỉ gồm các hành động mà Task 26, 27, 28 cần, giới hạn theo vùng `ap-southeast-1` và theo nhãn tài nguyên của dự án ở chỗ dịch vụ cho phép; danh sách việc chủ dự án làm một lần (tạo người dùng IAM, gắn chính sách, đặt bản ghi NS cho tên miền con, xác nhận địa chỉ nhận cảnh báo); bảng chi phí mỗi giờ đã đọc lại.

- [ ] **Step 1: Liệt kê tài nguyên**

Từ thiết kế mục 7.2 và 12.2 và 0024: ngân sách và cảnh báo, hàm chặn và đường kích hoạt nó, nơi lưu trạng thái Terraform, VPC, subnet, Security Group, máy EC2, ổ EBS, Elastic IP, vùng Route 53 và bản ghi, kho ECR, quyền Systems Manager cho máy. Không thêm tài nguyên thiết kế không nêu; nếu thấy thiếu một thứ bắt buộc (ví dụ đường từ cảnh báo ngân sách tới hàm chặn, điều 0024 ghi là thiết kế chưa nêu), ghi thành câu hỏi cho chủ dự án kèm đề xuất.

- [ ] **Step 2: Tra quyền của từng dịch vụ**

Tra trang tham chiếu quyền của AWS cho từng dịch vụ: hành động cần cho tạo, đọc, xoá; hành động nào giới hạn được theo nhãn hoặc theo vùng. Ghi nguồn cho từng nhóm hành động.

- [ ] **Step 3: Viết chính sách và kiểm cú pháp**

Không có `"Action": "*"` và không có `"Resource": "*"` ở chỗ dịch vụ cho phép hẹp hơn; chỗ buộc phải dùng `*` thì ghi lý do và nguồn. Kiểm cú pháp bằng công cụ mà tài liệu AWS nêu chạy được không cần tài khoản; nếu chỉ kiểm được khi có tài khoản thì ghi là chưa kiểm và kiểm ở Task 26.

- [ ] **Step 4: Đọc lại bảng giá**

Đọc lại từng giá của 0024 ở đúng nguồn nó ghi. Giá nào đổi: sửa 0024 kèm ngày. Tính lại ví dụ một buổi 4 giờ và số buổi tối đa trong tháng trước mức 50% và 100% của 20 USD.

- [ ] **Step 5: Viết phần chuẩn bị của hướng dẫn, kiểm, commit**

Hướng dẫn không chứa mã tài khoản, tên miền hay địa chỉ email thật; dùng chỗ giữ `<...>`.

```bash
git commit -m "docs: add narrow IAM policy and cost sheet for AWS sessions"
```

---

## Tuần 4: kiểm thử đầu cuối, quan sát, đóng gói

### Task 19: Kịch bản E2E và ba tiêu chí xong ở mức hệ thống

**Topics:** `testing/e2e-testing-playwright`

**Files:**

- Create: `apps/e2e/package.json`, `apps/e2e/playwright.config.ts`, `apps/e2e/tests/internal-transfer.spec.ts`, `apps/e2e/tests/session-security.spec.ts`, `apps/e2e/tests/resilience.spec.ts`, `apps/e2e/fixtures/`, `deploy/compose/services.yaml` (bốn thành phần chạy từ mã nguồn hoặc image dựng tại chỗ), `changes/stage-1/units/19-e2e.md`
- Modify: `scripts/slice.sh` (thêm `up --all`), `docs/how-to/run-the-slice.md`

**Interfaces:**

- Consumes: lát đầy đủ; biến môi trường `E2E_BASE_HOST` (mặc định `alpha.localhost`) và `E2E_SCHEME`, để Task 24 và Task 28 chạy lại đúng các test này trên cụm và trên AWS.
- Produces: `mise exec -- pnpm nx e2e e2e` chạy mọi kịch bản với một lát đang chạy; thoát khác 0 khi một kịch bản hỏng.

- [ ] **Step 1: Tra và cài**

Tra tài liệu Playwright về cài trình duyệt và nơi nó lưu trình duyệt. Trình duyệt tải về nằm ở ổ không phải ổ hệ thống; đo ổ đĩa trước và sau.

- [ ] **Step 2: Viết kịch bản chính (hỏng trước)**

`internal-transfer.spec.ts`, một test `transferIsSeenByRecipient_IT02_IT03_IT04_IT05`: An đăng nhập ở tên miền con của tenant, thấy số dư mẫu, chuyển 150.000 cho số ví của Bình, thấy số dư giảm 150.000; Bình đăng nhập ở một ngữ cảnh trình duyệt khác, thấy số dư tăng 150.000 và một thông báo có số tiền đó. Test tự đưa dữ liệu về trạng thái đầu bằng cách tạo lại lát có dữ liệu mẫu, hoặc tính theo chênh lệch; cách chọn ghi trong bản ghi.

- [ ] **Step 3: Viết kiểm tra phiên của 0019**

`session-security.spec.ts`: sau khi đăng nhập, không chuỗi nào trong `localStorage`, `sessionStorage`, `document.cookie` có dạng ba đoạn base64 ngăn bằng dấu chấm; cookie phiên có `HttpOnly`, `Secure`, `SameSite`; gọi thẳng cổng không có token nhận 401; cookie của `alpha` không được gửi tới tên máy của tenant khác.

- [ ] **Step 4: Viết ba kiểm tra bền vững**

`resilience.spec.ts`:

- `doubleSubmitChargesOnce_IT16`: gửi cùng một lệnh hai lần với cùng khoá qua cổng; ví gửi bị trừ một lần.
- `notificationArrivesAfterNotificationServiceRestart_IT22`: dừng container thông báo, chuyển tiền, bật lại, thông báo xuất hiện trong giới hạn thời gian.
- `transferWorksWhileKafkaRestarts`: dừng Kafka, chuyển tiền thành công, bật lại, thông báo tới.

- [ ] **Step 5: Chạy ba lần liền**

Run: `bash scripts/slice.sh up --all && mise exec -- pnpm nx e2e e2e`
Expected: đạt ba lần liên tiếp. Test nào chập chờn thì sửa nguyên nhân, không thêm lần thử lại vô điều kiện.

- [ ] **Step 6: Đo bộ nhớ của lát đầy đủ, tài liệu, commit**

```bash
git commit -m "test: add end-to-end scenarios for internal transfer"
```

### Task 20: Một trace liền từ trình duyệt tới thông báo

**Topics:** `observability/observability-three-pillars`, `observability/opentelemetry`, `observability/opentelemetry-node-sdk`, `observability/tempo`

**Files:**

- Create: `deploy/compose/observability.yaml`, `deploy/observability/alloy/`, `deploy/observability/tempo/`, `apps/e2e/tests/trace.spec.ts`, cấu hình OpenTelemetry trong bốn thành phần, `changes/stage-1/units/20-tracing.md`
- Modify: `OutboxWriter`, `OutboxRelay` (mang ngữ cảnh trace), bên nghe của Task 13, `apiFetch` của Task 16, `scripts/slice.sh` (thêm `up --obs`), `deploy/versions.env`

**Interfaces:**

- Produces: mọi thành phần gửi trace bằng OTLP tới Alloy; Alloy chuyển tới Tempo. Tên service trong trace: `wallet-web`, `api-gateway`, `wallet-ledger`, `notification`. Ngữ cảnh trace đi qua HTTP bằng header `traceparent` và qua Kafka bằng header `traceparent` lấy từ `outbox_event.trace_parent`.

- [ ] **Step 1: Tra tài liệu**

Tra: hỗ trợ OpenTelemetry của phiên bản Spring Boot đang khoá (kể cả cho Spring Cloud Gateway và Spring for Apache Kafka); OpenTelemetry cho Node và cho client Kafka đã chọn ở Task 13; phần OpenTelemetry trong tài liệu Next.js và việc span của `fetch` phía server có truyền `traceparent` đi không (0019 ghi là chưa xác nhận); cách trình duyệt bắt đầu trace; Grafana Alloy nhận OTLP và gửi tới Tempo; API tìm trace của Tempo. Ghi nguồn.

- [ ] **Step 2: Viết test trace (hỏng trước)**

`trace.spec.ts`, `oneTraceSpansBrowserToNotification_IT23`: thực hiện một lệnh chuyển qua giao diện, lấy mã trace của yêu cầu đó, hỏi Tempo cho tới khi trace đủ hoặc hết giới hạn thời gian. Khẳng định: một mã trace duy nhất có span của cả bốn tên service; span của `api-gateway` là con cháu của span của `wallet-web`; span nghe Kafka của `notification` nối với span của `wallet-ledger` (là con, hoặc có liên kết span; ghi rõ dạng nào và vì sao trong trang `opentelemetry`).

- [ ] **Step 3: Gắn OpenTelemetry vào từng thành phần**

Địa chỉ nhận OTLP, tên service, tỉ lệ lấy mẫu là cấu hình. Khi bộ quan sát không chạy, các thành phần vẫn chạy bình thường (test: `slice.sh up --all` không có `--obs`, kịch bản chính của Task 19 vẫn đạt).

- [ ] **Step 4: Giữ ngữ cảnh qua outbox**

`OutboxWriter` ghi `traceparent` của yêu cầu vào hàng; `OutboxRelay` đặt nó làm header của message. Test đơn vị: `outboxRowCarriesTraceParentOfRequest`, `relayCopiesTraceParentToHeader`.

- [ ] **Step 5: Chạy, đo, ghi**

Run: `bash scripts/slice.sh up --all --obs && mise exec -- pnpm nx e2e e2e`
Expected: `trace.spec.ts` đạt. Dán `docker stats --no-stream` của lát có bộ quan sát. Nếu vượt khoảng 8 GB: áp điều thiết kế mục 3 cho phép (bộ quan sát ở chế độ một tiến trình), ghi số đo trước và sau.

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
- `requestRateErrorRateAndLatencyAreQueryable_IT25`: ba truy vấn mà bảng dùng trả về dữ liệu khác rỗng sau 20 lệnh chuyển, trong đó 5 lệnh cố ý lỗi; tỉ lệ lỗi đo được lớn hơn 0.
- `dashboardFileLoadsWithoutErrors`: API của Grafana trả bảng với đủ ba hàng.

- [ ] **Step 3: Cấu hình log, metric, bảng**

Lỗi 4xx do người gọi không tính là lỗi của service ở hàng tỉ lệ lỗi; ghi định nghĩa trong trang `observability-three-pillars`.

- [ ] **Step 4: Chạy, đo bộ nhớ, tài liệu, commit**

```bash
git commit -m "feat: add trace-correlated logs, metrics and a RED dashboard"
```

### Task 22: Image container và quét bằng Trivy

**Topics:** `cicd/trivy`

**Files:**

- Create: `services/wallet-ledger/Dockerfile`, `services/api-gateway/Dockerfile`, `services/notification/Dockerfile`, `apps/wallet-web/Dockerfile`, các `.dockerignore`, `scripts/images.sh`, `docs/architecture/09-decisions/00NN-container-image-build.md`, `changes/stage-1/units/22-images-trivy.md`
- Modify: `mise.toml`, `deploy/compose/services.yaml` (dùng image), `scripts/check.sh`, `docs/how-to/run-checks.md`, `CLAUDE.md`

**Interfaces:**

- Produces: `bash scripts/images.sh build|scan [<tên>]`. `build` dựng bốn image với tên `wallet-platform/<thành phần>` và nhãn là mã commit; `scan` chạy Trivy trên từng image và thoát khác 0 khi có lỗ hổng từ mức đã chọn trở lên có bản vá. Task 23, 25, 28 dùng đúng tên image này.

- [ ] **Step 1: Chọn cách dựng image bằng trang quyết định**

Tra tài liệu Spring Boot về dựng image (Dockerfile với jar tách lớp, hay buildpack), tài liệu Next.js về đầu ra chạy độc lập, tài liệu Docker về dựng nhiều giai đoạn, và image nền chính thức cho Java và Node. Yếu tố: kích thước, chạy bằng người dùng không phải root, dựng lại được, thời gian dựng trên CI. Ghi nguồn.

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
Expected: đạt với image vừa dựng.

```bash
git commit -m "build: add container images and trivy scanning"
```

### Task 23: Helm chart

**Topics:** `platform/helm`

**Files:**

- Create: `deploy/helm/wallet-ledger/`, `deploy/helm/api-gateway/`, `deploy/helm/notification/`, `deploy/helm/wallet-web/`, `deploy/helm/slice/` (chart gom, có `values.yaml`, `values-local.yaml`), `docs/architecture/09-decisions/00NN-stateful-dependencies-on-kubernetes.md`, `changes/stage-1/units/23-helm-charts.md`
- Modify: `mise.toml`, `scripts/check.sh`, `docs/how-to/run-checks.md`

**Interfaces:**

- Produces: `helm upgrade --install slice deploy/helm/slice -f <values>` dựng toàn bộ lát trên một cụm. Giá trị bắt buộc: `global.domain` (tên miền gốc của lát; tenant nằm ngay dưới nó), `global.tenants[]`, `global.image.registry`, `global.image.tag`. Bí mật không nằm trong file values được commit; chart đọc từ Secret có tên cấu hình được, và `scripts/cluster.sh` (Task 24) tạo Secret đó từ giá trị sinh ngẫu nhiên.

- [ ] **Step 1: Chọn cách chạy PostgreSQL, Kafka, Keycloak, MongoDB, registry trong cụm bằng trang quyết định**

Phương án phải xét: chart do chính dự án đó phát hành, operator, và chart tự viết tối thiểu dùng image chính thức. Tra trang chính thức của từng dự án về cách cài trên K8s và điều kiện giấy phép, phí của nguồn chart. Yếu tố: bộ nhớ trong lát 8 GB, một bản sao là đủ ở chặng 1, cùng image với lát Compose, không phụ thuộc kho chart có thể đổi điều khoản. Ghi nguồn.

- [ ] **Step 2: Tra Helm và công cụ kiểm manifest, thêm vào `mise.toml`**

Tra `helm lint`, `helm template`, test của chart, và một công cụ kiểm manifest theo lược đồ của K8s. Ghi nguồn.

- [ ] **Step 3: Viết kiểm tra (hỏng trước), thêm vào `check.sh`**

- `helm lint` mọi chart.
- `helm template` với `values-local.yaml` rồi kiểm lược đồ: không lỗi.
- Một script kiểm đầu ra đã dựng: mọi Deployment có kiểm sẵn sàng và kiểm sống, có yêu cầu và giới hạn tài nguyên, chạy không phải root; không manifest nào chứa giá trị bí mật dạng chữ; mọi tên máy đều suy ra từ `global.domain`.
- Dựng với `global.domain` đổi thành một giá trị khác: không còn chuỗi `localhost` nào trong đầu ra (kiểm việc không viết cứng tên miền).

- [ ] **Step 4: Viết chart**

Route của lớp biên (`Gateway`, `HTTPRoute`) nằm trong chart `slice` nhưng tắt được bằng giá trị; Task 24 bật và kiểm.

- [ ] **Step 5: Kiểm, tài liệu, commit**

Run: `bash scripts/check.sh`
Expected: thoát 0, có bước mới của Helm.

```bash
git commit -m "build: add helm charts for the slice"
```

### Task 24: Lát chạy trên K8s trên máy, sau lớp biên Gateway API

**Topics:** `platform/kubernetes`

**Files:**

- Create: `deploy/k3d/cluster.yaml`, `scripts/cluster.sh`, `deploy/helm/slice/templates/gateway.yaml`, `httproutes.yaml`, `docs/how-to/run-on-local-kubernetes.md`, `changes/stage-1/units/24-local-kubernetes.md`
- Modify: `mise.toml` (k3d, kubectl), `deploy/versions.env` (phiên bản k3s, một nơi cho cả máy và EC2)

**Interfaces:**

- Consumes: chart của Task 23; image của Task 22; các kịch bản E2E của Task 19.
- Produces: `bash scripts/cluster.sh create|deploy|status|delete`. `create` tạo cụm k3d với image k3s đúng phiên bản trong `deploy/versions.env`; `deploy` đưa image vào cụm và cài chart `slice`; biến `K3S_VERSION` trong `deploy/versions.env` là giá trị Task 27 dùng cho `INSTALL_K3S_VERSION`.

- [ ] **Step 1: Tra tài liệu**

Tra tài liệu k3d (file cấu hình cụm, mở cổng ra máy, nạp image vào cụm), tài liệu k3s về Traefik có sẵn và `HelmChartConfig`, tài liệu Traefik về bật nhà cung cấp Gateway API, và đặc tả `Gateway`, `HTTPRoute`. 0022 ghi một điểm chưa khớp phiên bản giữa Traefik trong k3s và báo cáo conformance; kiểm ở Step 4.

- [ ] **Step 2: Đo ổ đĩa và bộ nhớ trước**

Lát Compose phải tắt trước khi tạo cụm; ghi chỗ trống ổ đĩa.

- [ ] **Step 3: Tạo cụm và triển khai**

Run: `bash scripts/cluster.sh create && bash scripts/cluster.sh deploy && bash scripts/cluster.sh status`
Expected: mọi pod sẵn sàng. `kubectl version` in phiên bản server bằng `K3S_VERSION`.

- [ ] **Step 4: Kiểm lớp biên (0022 mục Confirmation)**

- `kubectl get gatewayclass`: lớp của Traefik ở trạng thái được chấp nhận.
- `Gateway` và mọi `HTTPRoute` của lát có điều kiện `Accepted` và `Programmed` hoặc `ResolvedRefs` là `True`.
- Gọi điểm cuối chẩn đoán của cổng (Task 12) qua lớp biên với hai tên máy của hai tenant: tên máy cổng nhận được khớp tên máy đã gửi.
- Gửi `X-Forwarded-Host` giả từ bên ngoài: cổng vẫn nhận diện tenant theo tên máy thật (Review Focus 4, ở mức hệ thống).

Một kiểm tra không đạt: dừng, ghi kết quả, báo; không tự đổi bản cài Gateway API.

- [ ] **Step 5: Chạy E2E trên cụm**

Run: `E2E_BASE_HOST=<tên máy của cụm> mise exec -- pnpm nx e2e e2e`
Expected: mọi kịch bản của Task 19 đạt; các kiểm tra bền vững dùng lệnh của K8s để dừng và bật pod thay cho lệnh của Docker (lớp điều khiển môi trường trong `apps/e2e/fixtures/` có hai bản cài).

- [ ] **Step 6: Đo (0021 mục Confirmation)**

Dán `docker stats --no-stream` của các container nút k3d khi lát và bộ quan sát đang chạy, và `kubectl top pod` của Traefik. Vượt khoảng 8 GB: chạy bộ quan sát bằng Compose ngoài cụm như thiết kế mục 3 cho phép, ghi số đo trước và sau.

- [ ] **Step 7: Xoá cụm, tài liệu, commit**

Run: `bash scripts/cluster.sh delete`
Expected: không còn container hay volume của cụm.

```bash
git commit -m "feat: run the slice on local kubernetes behind gateway api"
```

### Task 25: CI cho chặng 1

**Files:**

- Create: `.github/workflows/e2e.yml` (hoặc job mới trong `ci.yml`, chọn và ghi lý do), `docs/architecture/09-decisions/00NN-ci-image-registry.md`, `changes/stage-1/units/25-ci.md`
- Modify: `.github/workflows/ci.yml`, `scripts/check.sh`, `docs/how-to/run-checks.md`, `CLAUDE.md`

**Interfaces:**

- Produces: trên pull request: build và test phần bị ảnh hưởng (gồm test tích hợp với container và contract test), Trivy quét cấu hình và image bị ảnh hưởng, kịch bản E2E trên lát Compose. Trên `main`: đẩy image có nhãn là mã commit lên registry đã chọn. Hai kiểm tra bắt buộc `check` và `gitleaks` giữ nguyên tên.

- [ ] **Step 1: Chọn registry cho CI bằng trang quyết định**

Thiết kế mục 12.2 ghi "đẩy ảnh lên registry" và mục 7.2 liệt kê ECR là dịch vụ AWS dùng thật. Phương án phải xét: CI đẩy thẳng lên ECR bằng vai trò IAM nhận qua OIDC của GitHub (không có khoá AWS dài hạn trong GitHub); CI đẩy lên registry của GitHub và buổi dựng AWS chép sang ECR. Tra tài liệu GitHub về OIDC với AWS, tài liệu ECR, và giá ở 0024. Yếu tố: không bí mật dài hạn, chi phí lưu trữ thường trực, repo công khai và pull request từ fork không được đẩy image. Nếu phương án chọn cần thêm quyền IAM: cập nhật chính sách của Task 18 và báo chủ dự án.

- [ ] **Step 2: Tra giới hạn của máy chạy CI**

Tra tài liệu GitHub về bộ nhớ, ổ đĩa và Docker trên máy chạy `ubuntu-latest` cho repo công khai. Lát đầy đủ không vừa thì job E2E chạy lát không có bộ quan sát; ghi rõ test nào vì thế chỉ chạy trên máy.

- [ ] **Step 3: Viết workflow**

Action của bên thứ ba ghi bằng mã commit đầy đủ kèm comment phiên bản. Job E2E tải log của lát lên làm tệp đính kèm khi hỏng. Job đẩy image chỉ chạy trên `main` và có quyền tối thiểu.

- [ ] **Step 4: Chứng minh từng cổng chặn được**

Bốn pull request thử, mỗi cái một lỗi cố ý: một test tích hợp hỏng; một thay đổi phá hợp đồng sự kiện; một kịch bản E2E hỏng; một image có lỗ hổng. Expected: mỗi cái làm đúng một job hỏng với thông báo chỉ ra nguyên nhân. Dán liên kết bốn lần chạy; đóng không merge.

- [ ] **Step 5: Đo thời gian và ghi**

Thời gian của `check` và của job E2E trên một pull request chỉ sửa tài liệu, một pull request sửa sổ cái, và một pull request sửa hợp đồng. Nếu `check` vượt 15 phút: ghi lại và đề xuất cách giảm (lưu đệm, tách job), không tắt bước nào.

- [ ] **Step 6: Tài liệu, kiểm, commit**

```bash
git commit -m "ci: test affected projects, scan images and run end-to-end checks"
```

---

## Tuần 5: AWS, tài liệu, đóng chặng

### Task 26: Hàng rào chi phí trên AWS

**Topics:** `aws-iac/terraform`, `aws-iac/aws-cost-management`, `aws-iac/aws-lambda`

**Files:**

- Create: `infra/aws/guardrails/` (`versions.tf`, `variables.tf`, `budget.tf`, `stop_function.tf`, `outputs.tf`, mã của hàm chặn trong `function/` kèm test), `infra/aws/README.md`, `changes/stage-1/units/26-aws-guardrails.md`
- Modify: `mise.toml` (Terraform theo 0023), `scripts/check.sh` (`terraform fmt -check`, `terraform validate`), `.gitignore`, `docs/how-to/aws-session.md`

**Interfaces:**

- Consumes: tài khoản IAM quyền hẹp do chủ dự án tạo từ chính sách của Task 18. Chưa có tài khoản: làm tới hết Step 4 rồi dừng, báo.
- Produces: ngân sách tháng 20 USD có cảnh báo ở 50% và 80% và hành động ở 100% gọi hàm chặn; hàm chặn dừng và huỷ mọi tài nguyên mang nhãn của dự án mà buổi dựng tạo ra; nhãn chuẩn `project = wallet-platform` và `lifecycle = session` hoặc `permanent`. Biến `alert_email`, `project_domain` nhận từ file biến bị git bỏ qua.

- [ ] **Step 1: Tra tài liệu**

Tra: AWS Budgets (cảnh báo, hành động, độ trễ của dữ liệu chi phí so với thời điểm tiêu); đường từ cảnh báo ngân sách tới Lambda; quyền tối thiểu của hàm; nơi lưu trạng thái Terraform và cách khoá trạng thái của phiên bản Terraform đang khoá; provider AWS (0023 ghi phiên bản đã tra). Ghi nguồn. Độ trễ của dữ liệu chi phí là điều phải ghi rõ: hàm chặn ở 100% không thay cho việc huỷ sau mỗi buổi.

- [ ] **Step 2: Viết test của hàm chặn (hỏng trước), không cần AWS**

Với client AWS giả: `stopsAndTerminatesOnlyResourcesTaggedForThisProject`; `leavesPermanentResourcesAlone` (vùng Route 53, kho trạng thái, kho ECR mang `lifecycle = permanent`); `isIdempotentWhenNothingIsRunning`; `reportsWhatItDidInItsLog`; `aFailureOnOneResourceDoesNotStopTheRest`.

- [ ] **Step 3: Viết Terraform và hàm**

Không tên miền, mã tài khoản hay email nào trong file được commit.

- [ ] **Step 4: Kiểm tĩnh**

Run: `mise exec -- terraform -chdir=infra/aws/guardrails fmt -check && mise exec -- terraform -chdir=infra/aws/guardrails validate` (tra cú pháp cờ của phiên bản đang khoá trước khi chạy) và `mise exec -- trivy config infra/aws`.
Expected: không lỗi. Phát hiện của Trivy: sửa, hoặc ghi lý do bỏ qua từng mục.

- [ ] **Step 5: Áp lên AWS, có chủ dự án**

Đây là hành động đầu tiên trên AWS. Chủ dự án có mặt. Chạy `plan`, dán bản tóm tắt (đã bỏ mã tài khoản), chủ dự án đồng ý rồi mới `apply`. Expected: ngân sách và hai cảnh báo có trong tài khoản; email xác nhận đăng ký cảnh báo tới địa chỉ của chủ dự án.

- [ ] **Step 6: Thử hàm chặn thật**

Tạo một tài nguyên thử rẻ nhất mang nhãn `lifecycle = session`, gọi hàm chặn bằng tay với một sự kiện mẫu. Expected: tài nguyên thử bị huỷ; tài nguyên `permanent` còn nguyên. Ghi thời gian và chi phí ước tính của bước này.

- [ ] **Step 7: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add AWS budget alerts and a budget stop function"
```

### Task 27: Hạ tầng của một buổi dựng: mạng, máy k3s, tên miền, kho image

**Topics:** `aws-iac/aws-vpc-security-group`, `aws-iac/aws-ec2-ebs-elastic-ip`, `aws-iac/aws-route53`, `aws-iac/aws-systems-manager`, `aws-iac/aws-ecr`, `platform/linux-server`

**Files:**

- Create: `infra/aws/session/` (`versions.tf`, `variables.tf`, `network.tf`, `instance.tf`, `dns.tf`, `registry.tf`, `outputs.tf`, `user-data.sh.tftpl`), `infra/aws/permanent/` (vùng Route 53, kho ECR nếu chọn giữ thường trực), `scripts/aws-session.sh`, `docs/architecture/09-decisions/00NN-tls-for-tenant-subdomains.md`, `changes/stage-1/units/27-aws-session-infra.md`
- Modify: `docs/how-to/aws-session.md`, `scripts/check.sh`

**Interfaces:**

- Consumes: nhãn và hàm chặn của Task 26; `K3S_VERSION` của Task 24; loại máy của 0024.
- Produces: `bash scripts/aws-session.sh up|status|down|leftovers`. `up` dựng hạ tầng và chờ k3s sẵn sàng; `down` huỷ mọi thứ mang `lifecycle = session`; `leftovers` liệt kê mọi tài nguyên mang nhãn dự án còn tồn tại và thoát khác 0 nếu còn thứ gì ngoài danh sách thường trực; mỗi lệnh ghi thời điểm bắt đầu và kết thúc vào một file nhật ký buổi dựng bị git bỏ qua. Đầu ra: tên máy của lát, cách lấy kubeconfig qua Systems Manager.

- [ ] **Step 1: Tra tài liệu**

Tra: cài k3s bằng script với `INSTALL_K3S_VERSION` (0021); truy cập máy qua Systems Manager không mở cổng SSH; uỷ quyền tên miền con cho một vùng Route 53; chế độ tín dụng CPU của dòng máy đã chọn và cách đặt nó rõ ràng (0024 ghi là chưa xác nhận); ECR (đẩy, kéo từ máy EC2 bằng vai trò của máy). Ghi nguồn.

- [ ] **Step 2: Chọn cách có chứng chỉ TLS wildcard bằng trang quyết định**

Chứng chỉ wildcard cho `*.<tên miền con của dự án>` (thiết kế mục 7.2). Phương án phải xét: tính năng ACME có sẵn của Traefik với xác minh qua DNS của Route 53; cert-manager. Tra tài liệu của cả hai và giới hạn số lần cấp của nơi cấp chứng chỉ (dựng nhiều buổi không được chạm giới hạn; có nên giữ chứng chỉ giữa các buổi không, và giữ ở đâu). Ghi nguồn.

- [ ] **Step 3: Viết kiểm tra tĩnh (hỏng trước)**

Trên đầu ra của `terraform plan` ở dạng máy đọc được, với biến mẫu: Security Group không mở cổng 22; chỉ mở 80 và 443 ra ngoài; mọi tài nguyên có nhãn `project` và `lifecycle`; ổ EBS được mã hoá và xoá cùng máy; không có tài nguyên nào thuộc loại thiết kế cấm (dịch vụ managed cho Kafka, PostgreSQL, Redis; cổng NAT). Thêm `fmt`, `validate`, `trivy config` cho thư mục mới vào `check.sh`.

- [ ] **Step 4: Viết Terraform và `aws-session.sh`**

`down` chạy được cả khi `up` hỏng giữa chừng. `leftovers` hỏi AWS theo nhãn, không dựa vào trạng thái Terraform.

- [ ] **Step 5: Dựng hạ tầng rỗng, đo, huỷ**

Chủ dự án có mặt nếu đây là buổi dựng đầu. Run: `bash scripts/aws-session.sh up`, rồi kiểm `kubectl get nodes` qua Systems Manager và phiên bản server bằng `K3S_VERSION`, rồi `bash scripts/aws-session.sh down && bash scripts/aws-session.sh leftovers`.
Expected: `leftovers` thoát 0. Ghi thời gian dựng, thời gian huỷ và chi phí ước tính theo bảng của 0024.

- [ ] **Step 6: Thử huỷ khi dựng dở**

Ngắt `up` giữa chừng (Ctrl-C sau khi VPC đã tạo), chạy `down` rồi `leftovers`. Expected: thoát 0. Đây là "lệnh huỷ sạch đã thử" mà thiết kế mục 7.2 đòi trước lần dựng đầy đủ.

- [ ] **Step 7: Tài liệu, kiểm, commit**

```bash
git commit -m "feat: add terraform for a disposable k3s session on AWS"
```

### Task 28: Triển khai lên AWS, kiểm, huỷ, ghi chi phí

**Files:**

- Create: `deploy/helm/slice/values-aws.yaml` (không chứa tên miền thật; nhận từ biến), `changes/stage-1/units/28-aws-session.md`, `changes/stage-1/aws-sessions.md` (bảng các buổi dựng: ngày, thời lượng, chi phí ước tính, chi phí thật khi có)
- Modify: `scripts/aws-session.sh` (thêm `deploy`, `smoke`), `docs/how-to/aws-session.md`

**Interfaces:**

- Consumes: hạ tầng của Task 27; chart của Task 23; image trên registry của Task 25; kịch bản E2E của Task 19.
- Produces: `bash scripts/aws-session.sh deploy|smoke`. `smoke` kiểm điều kiện của `Gateway` và `HTTPRoute`, chứng chỉ TLS hợp lệ cho tên máy của tenant, và `GET /v1/wallets/me` không có token trả 401 qua HTTPS.

- [ ] **Step 1: Kiểm trước buổi dựng**

Ba điều thiết kế mục 7.2 đòi: cảnh báo ngân sách đang bật (Task 26), lệnh huỷ sạch đã thử (Task 27 Step 6), bảng chi phí theo giá hiện hành (Task 18; đọc lại nếu đã quá 14 ngày). Chi phí từ đầu tháng tới giờ cộng với ước tính của buổi này phải dưới 20 USD; ghi phép tính. Chủ dự án có mặt ở buổi dựng đầy đủ đầu tiên.

- [ ] **Step 2: Dựng và triển khai**

Run: `bash scripts/aws-session.sh up && bash scripts/aws-session.sh deploy && bash scripts/aws-session.sh smoke`
Expected: thoát 0. Ghi thời điểm từng bước.

- [ ] **Step 3: Chạy E2E trên AWS (IT-27)**

Run: `E2E_BASE_HOST=<tên máy của tenant trên AWS> E2E_SCHEME=https mise exec -- pnpm nx e2e e2e`
Expected: kịch bản chính và kiểm tra phiên đạt. Kiểm tra bền vững chạy được trên AWS thì chạy; cái nào không chạy thì ghi rõ là chỉ chạy trên máy và vì sao. Trang giao diện trên AWS hiện dòng môi trường thử nghiệm (IT-07) và không có đăng ký (IT-08); chụp màn hình, để ngoài repo.

- [ ] **Step 4: Kiểm trace trên AWS**

`trace.spec.ts` của Task 20 chạy với bộ quan sát trong cụm, nếu máy đủ bộ nhớ (đo bằng `kubectl top node`). Không đủ: ghi số đo; IT-23 khi đó được chứng minh trên máy, và nêu rõ trong bản ghi.

- [ ] **Step 5: Huỷ và kiểm còn sót**

Run: `bash scripts/aws-session.sh down && bash scripts/aws-session.sh leftovers`
Expected: thoát 0. Chạy `leftovers` lần nữa sau 10 phút.

- [ ] **Step 6: Ghi thời gian và chi phí (IT-28)**

Thời lượng buổi dựng từ nhật ký; chi phí ước tính theo bảng giá; chi phí thật từ công cụ chi phí của AWS khi dữ liệu có (ghi ngày đọc; dữ liệu chi phí tới trễ, nên dòng "chi phí thật" được bổ sung ở Task 30). Tổng tháng so với 20 USD.

- [ ] **Step 7: Tài liệu, kiểm, commit**

`aws-session.md` ghi ngày gần nhất các lệnh chạy thành công.

```bash
git commit -m "feat: deploy the slice to AWS, verify, destroy and record cost"
```

### Task 29: Đường đi của yêu cầu và tài liệu kiến trúc của chặng

**Topics:** `distributed-systems/distributed-systems`, `architecture/production-ready-architecture`

**Files:**

- Create: `docs/architecture/06-runtime-view/internal-transfer.md`, `changes/stage-1/units/29-runtime-view-and-docs.md`
- Modify: `docs/architecture/06-runtime-view/README.md`, `docs/architecture/workspace.dsl` và `c4-views.md` (sinh lại), `docs/architecture/03-context-and-scope.md`, `docs/architecture/04-solution-strategy.md`, `docs/features/internal-transfer/README.md` và `feature.yaml`, `docs/features/prd.md`, `README.md`, `CLAUDE.md`

**Interfaces:**

- Consumes: mã và tài liệu của Task 1 đến 28.
- Produces: trang đường đi của yêu cầu cho chuyển tiền nội bộ; mô hình C4 khớp với thứ đang chạy.

- [ ] **Step 1: Viết trang đường đi của yêu cầu**

Một sơ đồ tuần tự Mermaid (thiết kế mục 9.3) cho lệnh chuyển thành công, từ trình duyệt tới lúc người nhận thấy thông báo, và ba sơ đồ ngắn cho: gửi lại cùng khoá; token của tenant khác; service thông báo tắt rồi bật lại. Mỗi bước trỏ tới file mã thực hiện nó và tới test chứng minh nó. Kèm một ảnh chụp trace thật trên Tempo mô tả bằng chữ (ảnh để ngoài repo) và mã trace mẫu.

- [ ] **Step 2: Cập nhật mô hình C4**

Mô hình thêm các quan hệ mà chặng 1 đã quyết và đã chạy: giao diện tới Keycloak theo 0019, cổng tới thông báo, phía server của giao diện tới cổng; công nghệ của từng container theo thứ đã dùng; schema registry nếu có. Run: `bash scripts/c4.sh export && bash scripts/c4.sh check`. Sơ đồ container khó đọc ở độ rộng mặc định (bản ghi đơn vị 10 của chặng 0): nếu chủ dự án đã quyết tách, thêm một view chỉ gồm các container của chặng 1.

- [ ] **Step 3: Đối chiếu 28 tiêu chí**

Trong trang tính năng, mỗi IT-01 đến IT-28 có: đường dẫn test chứng minh nó, và trạng thái đạt hay chưa. Tiêu chí chưa đạt ghi rõ thiếu gì. Một script nhỏ trong `tools/docs-tools` hoặc một lệnh `grep` ghi trong bản ghi kiểm rằng mỗi số IT xuất hiện trong ít nhất một tên test.

- [ ] **Step 4: Soát 43 trang kiến thức của chặng 1**

Mỗi trang ghi ở dòng **Topics** của các task đã có nội dung và trạng thái đúng trong phần khai báo; `docs/STATUS.md` sinh lại. Trang `nginx` theo quyết định của chủ dự án ở điểm 15. Trang nào còn thiếu thì liệt kê trong bản ghi, không đánh dấu xong.

- [ ] **Step 5: Kiểm, commit**

Run: `mise exec -- pnpm docs:gen && bash scripts/check.sh`
Expected: thoát 0.

```bash
git commit -m "docs: add runtime view for internal transfer and update architecture"
```

### Task 30: Đóng chặng 1 và chuẩn bị chặng 2

**Files:**

- Create: `changes/stage-1/stage-record.md`, các trang quyết định cho lựa chọn thiết kế để lại cho chặng 2, `changes/stage-2/plan.md`, `changes/stage-1/units/30-close-stage.md`
- Modify: `changes/stage-1/aws-sessions.md` (chi phí thật)

**Interfaces:**

- Consumes: mọi bản ghi đơn vị của chặng 1, có số giờ review thật của chủ dự án.

- [ ] **Step 1: Kiểm tiêu chí xong của chặng trên bản clone mới**

Clone repo vào một thư mục tạm ở ổ không phải ổ hệ thống. Run: `bash scripts/check.sh`, rồi `bash scripts/slice.sh up --all --obs` và `mise exec -- pnpm nx e2e e2e`. Expected: thoát 0. Năm tiêu chí xong của thiết kế mục 12.2, mỗi tiêu chí một dòng với test hoặc bằng chứng: E2E qua trên máy và trên AWS; gửi lại hai lần chỉ trừ một lần; tắt bật thông báo; trace liền trên Tempo; chi phí trong ngân sách.

- [ ] **Step 2: Viết bản ghi chặng**

Mỗi đơn vị một dòng: số giờ review thật, kết quả tự kiểm, liên kết pull request. Tổng giờ, số tuần thật, số tuần lệch so với 4 tuần kế hoạch. Số giờ review trung bình của một đơn vị, và từ đó tính lại số tuần của các chặng 2 đến 7 và ngày kết thúc dự kiến mới (thiết kế mục 11.3); ghi phép tính. Số liệu nào chủ dự án chưa điền thì ghi là chưa tính được, không ước lượng thay.

- [ ] **Step 3: Đo ổ đĩa và ghi chi phí AWS thật**

Lệnh đo ở bản ghi đơn vị 01 của chặng 0. Chi phí thật của tháng từ công cụ chi phí của AWS, so với 20 USD.

- [ ] **Step 4: Trang quyết định cho chặng 2**

Thiết kế mục 11.1 và 14 để lại cho chặng 2: phương án lược đồ riêng cho mỗi tenant so với Row-Level Security (mục 6.3), cách xác thực bổ sung khi chuyển tiền, cách làm nhật ký kiểm toán chống sửa, cách dựng bản sao đọc và phân vùng trên lát 8 GB. Mỗi lựa chọn một trang, có nguồn chính thức.

- [ ] **Step 5: Viết kế hoạch chặng 2**

Dùng skill `superpowers:writing-plans` với thiết kế mục 11.1 dòng chặng 2, các trang ở Step 4 và số đo của chặng 1. Lưu vào `changes/stage-2/plan.md`.

- [ ] **Step 6: Commit, mở pull request, chờ chủ dự án duyệt kế hoạch chặng 2**

```bash
git commit -m "docs: close stage 1 and add stage 2 decisions and plan"
```

---

## Phụ lục A: tiêu chí của PRD và task chứng minh

| Tiêu chí | Task |
| --- | --- |
| IT-01 | 5, 6 |
| IT-02 | 16, 19 |
| IT-03 | 8, 17, 19 |
| IT-04 | 8, 17, 19 |
| IT-05 | 13, 14, 17, 19 |
| IT-06 | 9, 12, 14, 16, 17 |
| IT-07 | 16, 28 |
| IT-08 | 16, 28 |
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
| IT-26 | 7, 8, 10, 13, 15, 19 |
| IT-27 | 19, 28 |
| IT-28 | 18, 28, 30 |

## Phụ lục B: phạm vi của thiết kế mục 12.2 và task thực hiện

| Dòng của mục 12.2 | Task |
| --- | --- |
| Keycloak với một tenant và hai người dùng nạp sẵn | 5 |
| Cổng API: xác thực token, nhận diện tenant | 12 |
| Ví và sổ cái: bút toán kép tối thiểu, khoá chống trùng, giao dịch nguyên tử, outbox | 6, 7, 8, 9, 10 |
| Kafka với một loại sự kiện có lược đồ | 3, 10, 11 |
| Service thông báo: nghe sự kiện, lưu, đưa ra cho giao diện | 13, 14 |
| Giao diện Next.js: đăng nhập, số dư, chuyển tiền, thông báo; hai ngôn ngữ | 16, 17 |
| Test: unit, integration, một contract test cho sự kiện, một kịch bản E2E | 6 đến 15, 19 |
| Quan sát: một trace liền; log gắn mã trace; một bảng theo dõi | 20, 21 |
| Đóng gói: image, Helm chart, K8s trên máy; một lệnh bật lát | 4, 22, 23, 24 |
| CI: build và test phần bị ảnh hưởng, Gitleaks, Trivy, đẩy image | 22, 25 |
| AWS: cảnh báo ngân sách; Terraform dựng mạng, K8s trên EC2 và triển khai; kiểm tra khói; huỷ; ghi thời gian và chi phí | 18, 26, 27, 28 |
| Tài liệu: trang tính năng, đường đi của yêu cầu, trang kiến thức, hướng dẫn bật lát, dựng và huỷ AWS | mọi task; 4, 28, 29 |
| Bút toán chỉ-ghi-thêm, sai thì ghi bút toán đảo | 6, 7 |

## Phụ lục C: điều kế hoạch này chưa xác nhận

Các điều dưới đây kế hoạch nêu ra nhưng chưa được chạy hay tra tới nơi; mỗi điều có bước kiểm ở task ghi trong ngoặc. Bước kiểm không đạt thì dừng và báo, như Global Constraints.

1. Pact kiểm được message Protobuf với bên nghe viết bằng TypeScript (Task 2).
2. Tên máy `alpha.localhost` phân giải được trong Git Bash, Node và Java trên Windows mà không sửa file hosts (Task 1).
3. File realm của Keycloak giữ `id` của người dùng khi nhập (Task 5).
4. Cookie `Secure` dùng được ở `http://alpha.localhost` (Task 16).
5. Phía server của Next.js truyền ngữ cảnh trace sang cổng (Task 20; 0019 ghi là chưa xác nhận).
6. Lát đầy đủ cùng bộ quan sát vừa khoảng 8 GB (Task 19, 20, 21, 24).
7. Traefik có sẵn trong k3s chạy đúng `Gateway` và `HTTPRoute` với phiên bản CRD mà k3s cài (Task 24; 0022).
8. Máy chạy CI của GitHub đủ bộ nhớ cho lát E2E (Task 25).
9. Chế độ tín dụng CPU và giá phụ trội của dòng máy đã chọn (Task 27; 0024).
10. Tên các thư viện và phiên bản không ghi trong kế hoạch này: mỗi task tra rồi khoá, không lấy theo trí nhớ.
