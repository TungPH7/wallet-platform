---
title: "Đơn vị 06: cây tài liệu và đăng ký mọi mục của yêu cầu gốc"
---

## Unit

- Số và tên: 06, cây tài liệu và đăng ký mọi mục của yêu cầu gốc.
- Task trong kế hoạch: `changes/stage-0/plan.md`, Task 6, Step 1 đến Step 7.
- Nhánh: `stage-0/06-register-topics`, tạo từ `main` ở commit `b9eb9c0`.
- Commit:
  - `0082a91` docs: register every requirement item as a topic, lab or feature
  - commit thêm liên kết pull request và bằng chứng CI vào bản ghi này: docs: record unit 06 PR and CI evidence

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/4>, đích là `main`.

## What changed and why

Mục đích: mọi mục của yêu cầu gốc có một chỗ đứng cố định ngay từ chặng 0, để các chặng sau liên kết tới bằng slug hoặc id, và `docs/STATUS.md` cho thấy mục nào chưa học.

- **`docs/_manifest.yaml`.** Hai danh sách `topics:` (111 slug) và `labs:` (11 slug), viết dạng danh sách khối thụt lề, giữ nguyên chú thích đầu file. 110 slug kiến thức và 11 slug lab lấy đúng Phụ lục A của kế hoạch; slug thứ 111 là `code-review`, thêm ở Step 6 (xem mục đối chiếu).
- **122 trang trong `docs/topics/<nhóm>/` và `docs/labs/`.** Mỗi trang có phần khai báo theo `TopicMeta`: nhóm, mức, chặng lấy đúng Phụ lục A; `type: topic` cho trang kiến thức, `type: lab` và `tier: lab` cho lab (thiết kế tổng mục 8 xếp các mục này vào mức Lab; Phụ lục A không ghi mức cho lab); `level: core` khi `tier: deep`, còn lại `reference`; `also_in: []`; `build_status: planned`; `learn_status: not-started`; `last_reviewed: null`. Thân trang đúng hai dòng của kế hoạch, với số chặng của trang. Số trang theo nhóm: `architecture` 11, `distributed-systems` 11, `backend-java` 4, `backend-polyglot` 10, `data` 9, `messaging` 3, `identity-security` 5, `frontend` 5, `platform` 6, `cicd` 6, `observability` 8, `aws-iac` 13, `testing` 6, `fintech` 9, `process` 5 (4 của Phụ lục A cộng `code-review`); `labs` 11.
- **`source_item`.** Chép nguyên văn mục tương ứng trong file yêu cầu gốc (bỏ dấu đầu dòng). Bốn trang không có mục nào trong yêu cầu gốc nêu tên, nên ghi mục thiết kế: `eks` (`design: 7.2`), `github-actions` (`design: 7.3`), `load-testing-k6` (`design: 7.6`), `apisix` (`design: 6.1`). Các chỗ không chép nguyên cả dòng:
  - Dòng 138, 141, 146, 147 mở đầu bằng "Có kinh nghiệm ..." và gộp cả phần không phải kỹ thuật. Chỉ chép phần kỹ thuật, ví dụ `performance-and-troubleshooting` ghi "performance tuning, production troubleshooting và system optimization". Áp dụng cho `high-availability-fault-tolerance`, `concurrency-control`, `query-optimization`, `llm-integration`, `performance-and-troubleshooting`.
  - Dòng 126: bỏ hai chữ cuối "để:" (chúng dẫn vào danh sách con), còn "Sử dụng NX Workspace hoặc Turbo Repo" cho `turborepo`.
  - Dòng 68 và 69 là một mục bị ngắt dòng giữa "Public" và "IPv4"; nối lại bằng một dấu cách cho 10 trang `aws-*` có tên trong dòng đó.
  - Dòng 57 đến 60 là bốn gói của một mục; nối bằng dấu phẩy cho `opentelemetry-node-sdk`.
- **11 tính năng trong `docs/features/<id>/`.** Mỗi thư mục có `feature.yaml` (`id`, `stage`, `services` đúng bảng của kế hoạch; `status: planned` vì thiết kế mục 5.2 không ghi trạng thái và đây là giá trị đầu mà validator nhận; `title` và `topics` như dưới) và `README.md` (tiêu đề, một đoạn lấy từ thiết kế mục 5.2, mục `## Tiêu chí hoàn thành` ghi tiêu chí được viết khi chặng của tính năng bắt đầu).
- **`docs/how-to/run-checks.md`.** Cách chạy `bash scripts/check.sh`, mỗi bước kiểm gì, chạy riêng `docs:gen` và `docs:check`, đọc dòng lỗi `file: rule: message`, và cách sửa các lỗi hay gặp. Mọi điều trong trang lấy từ `scripts/check.sh`, `scripts/check-public-safety.sh`, `.markdownlint-cli2.jsonc` và mã của `tools/docs-tools/src/`; dòng lỗi ví dụ là dòng thật (xem phần bằng chứng). Phần cài máy liên kết tới `setup-machine.md`, không chép lại.
- **File sinh.** `docs/STATUS.md` và các `README.md` mục lục được sinh lại bằng `pnpm docs:gen` và commit, để `docs:check` qua trên bản clone mới. Không sửa tay file sinh nào.

### Chọn `topics` cho từng tính năng

| Tính năng | `topics` | Lý do |
| --- | --- | --- |
| `tenant-onboarding` | `multi-tenant`, `saas`, `keycloak`, `roles-and-permissions`, `dotnet`, `mysql` | Mở tenant là bài toán đa tenant của SaaS; mỗi tenant cần cấu hình định danh và vai trò trong Keycloak; service `tenant-admin` viết bằng .NET với MySQL (thiết kế 6.1). |
| `user-onboarding-ekyc` | `ekyc`, `python`, `keycloak`, `multi-tenant`, `circuit-breaker-retry-timeout` | Luồng eKYC chạy trong service Python; tài khoản tạo trong Keycloak, riêng theo tenant (thiết kế 6.4); nhà cung cấp eKYC là đối tác ngoài, mọi lời gọi ra ngoài có timeout, retry, ngắt mạch (thiết kế 6.6). |
| `wallet-ledger` | `e-wallet`, `java-spring-boot`, `postgresql`, `acid-transactions`, `concurrency-control`, `ddd` | Sổ cái viết bằng Java trên PostgreSQL, dùng ACID thuần (thiết kế 6.3); giữ tiền và số dư không âm đòi kiểm soát truy cập đồng thời; mô hình ví và bút toán là phần miền cốt lõi. |
| `internal-transfer` | `rest-api`, `api-gateway`, `keycloak`, `acid-transactions`, `kafka`, `event-driven-design` | Yêu cầu đi từ ngoài qua cổng API bằng REST, xác thực bằng token Keycloak; chuyển tiền là một giao dịch cơ sở dữ liệu (thiết kế 6.1); sự kiện ra Kafka để service thông báo nghe. |
| `interbank-transfer` | `interbank-transfer-napas`, `saga`, `event-sourcing-cqrs`, `axon-framework`, `grpc`, `tcp`, `circuit-breaker-retry-timeout` | Điều phối thanh toán dùng Axon với event sourcing và saga có bù trừ; gọi sổ cái và kết nối ngân hàng qua gRPC, kết nối ngân hàng nói TCP với bộ giả lập; bộ giả lập chủ động gây lỗi. |
| `qr-payment` | `qr-payment`, `payment-platform`, `saga`, `axon-framework`, `dotnet` | Luồng QR do service điều phối thanh toán (Axon, saga) lo; merchant được quản lý trong `tenant-admin` viết bằng .NET. |
| `reconciliation` | `payment-platform`, `interbank-transfer-napas`, `event-sourcing-cqrs`, `eventual-consistency`, `kafka` | Đối soát so sổ sách của nền tảng với phía mạng chuyển mạch, cho các luồng do điều phối thanh toán (event sourcing) lo; thiết kế 6.1 cho mọi service trao đổi sự kiện qua Kafka, nên hai phía chỉ khớp nhau sau một độ trễ. Cách lấy dữ liệu đối soát chốt khi chặng 3 bắt đầu. |
| `lending` | `digital-lending`, `java-spring-boot`, `oracle`, `acid-transactions` | Service cho vay viết bằng Java trên Oracle (thiết kế 6.1); giải ngân, lịch trả, tính lãi là các thao tác ghi tiền cần giao dịch. |
| `open-api` | `open-banking`, `rest-api`, `api-gateway`, `oauth2-oidc`, `apisix` | API mở xây trên REST công khai qua cổng API (thiết kế 6.1); bên thứ ba truy cập theo sự đồng ý của người dùng (thiết kế 5.1), bài toán mà OAuth2 sinh ra để giải; APISIX là lab của chặng này để quản lý bên thứ ba và hạn ngạch. |
| `notifications` | `push-notification`, `nestjs`, `kafkajs`, `rabbitmq`, `mongodb`, `aws-ses` | Service thông báo viết bằng NestJS, nghe Kafka qua KafkaJS, dùng RabbitMQ làm hàng đợi gửi có thử lại, lưu ở MongoDB, gửi email qua SES (thiết kế 6.1, 6.2, 7.2). |
| `risk-and-ai-assistant` | `python`, `llm-integration`, `kafka` | Service Python chấm điểm rủi ro và gọi mô hình ngôn ngữ cho trợ lý (thiết kế 6.1, 7.7); thiết kế 6.1 cho mọi service nghe sự kiện qua Kafka, nên đây là đường tự nhiên để giao dịch tới chỗ chấm điểm. Cách nhận giao dịch chốt khi chặng 5 bắt đầu. |

## Đối chiếu với yêu cầu gốc

Đọc file yêu cầu gốc từng dòng, dòng 16 đến 130 và 133 đến 156. Cột thứ hai chỉ ghi phần kỹ thuật của mục; với các dòng mở đầu bằng "Có kinh nghiệm ..." hay "Có khả năng ...", phần mở đầu đó được bỏ. Dòng trống (137) và dòng tiêu đề nhóm không có nội dung riêng thì gộp vào dòng con.

| Dòng | Mục (phần kỹ thuật) | Slug hoặc tính năng phủ nó |
| --- | --- | --- |
| 16 | SDLC | `sdlc` |
| 17 | System Design | `system-design` |
| 18 | Micro frontend: React.js, Next.js, Vue, Angular | `micro-frontend`, `react`, `nextjs`, `vue`, `angular` |
| 19 | Micro service | `microservices-vs-monolith`, `production-ready-architecture` |
| 20 | Java springboot | `java-spring-boot` |
| 21 | Nest.js | `nestjs` |
| 22 | .NET | `dotnet` |
| 23 | Go | `go` |
| 24 | Python | `python` |
| 25 | distributed systems | `distributed-systems` |
| 26 | API Gateway | `api-gateway` |
| 27 | GraphQL | `graphql` |
| 28 | DB: PostgreSQL, MySQL, MongoDB, Oracle | `postgresql`, `mysql`, `mongodb`, `oracle` |
| 29 | message queue: rabbitmq, kafka | `rabbitmq`, `kafka` |
| 30 | Keycloak | `keycloak` |
| 31 | Event Sourcing & CQRS | `event-sourcing-cqrs` |
| 32 | Axon Framework - Event sourcing, CQRS & Saga orchestration | `axon-framework`, `event-sourcing-cqrs`, `saga` |
| 33 | Axon Server - Event store & message routing | `axon-server` |
| 34 | Message Broker & Communication | `communication-protocols`, `kafka`, `rabbitmq` |
| 35 | Apache Kafka: Event streaming platform | `kafka` |
| 36 | TCP: Inter-service communication | `tcp` |
| 37 | gRPC: High-performance RPC | `grpc` |
| 38 | `@grpc/grpc-js`: gRPC implementation | `grpc-js` |
| 39 | KafkaJS: Kafka client | `kafkajs` |
| 40 | Phương pháp thiết kế phần mềm: DDD, TDD | `ddd`, `tdd` |
| 41 | Redis | `redis` |
| 42 | Mono repo | `monorepo-nx` |
| 43 | Multi tenant | `multi-tenant` |
| 44 | SaaS | `saas` |
| 45 | CI/CD | `cicd-pipelines`, `github-actions` |
| 46 | Gitleaks | `gitleaks` |
| 47 | Jenkins | `jenkins` |
| 48 | SonarQube | `sonarqube` |
| 49 | Trivy | `trivy` |
| 50 | CircleCI | `circleci` (lab) |
| 51 | centralized logging and monitoring with ELK, Prometheus and Grafana | `elk` (lab), `prometheus`, `grafana`, `observability-three-pillars` |
| 52 | Helm | `helm` |
| 53 | Loki | `loki` |
| 54 | Tempo: Distributed tracing backend | `tempo` |
| 55 | Promtail: Log shipping | `log-shipping-alloy` (Promtail đã hết vòng đời; thiết kế 7.4 dùng Grafana Alloy) |
| 56 | OpenTelemetry: Instrumentation framework | `opentelemetry` |
| 57 | `@opentelemetry/api` | `opentelemetry-node-sdk` |
| 58 | `@opentelemetry/sdk-trace-node` | `opentelemetry-node-sdk` |
| 59 | `@opentelemetry/auto-instrumentations-node` | `opentelemetry-node-sdk` |
| 60 | `@opentelemetry/exporter-trace-otlp-proto` | `opentelemetry-node-sdk` |
| 61 | Linux Server, Nginx, K8s | `linux-server`, `nginx`, `kubernetes` |
| 62 | IaC tools: Terraform, Terragrunt, CloudFormation | `terraform`, `terragrunt`, `cloudformation` (lab) |
| 63 | Security Best Practices: DevSecOps tools, vulnerability scanning | `security-best-practices`, `trivy`, `gitleaks`, `sonarqube` |
| 64 | Podman | `podman` (lab) |
| 65 | OpenShift | `openshift` (lab) |
| 66 | RedHat | `red-hat-ubi` (lab) |
| 67 | ArgoCD | `argocd` |
| 68–69 | AWS: EC2, EBS, Elastic IP, Public IPv4 | `aws-ec2-ebs-elastic-ip` (Elastic IP là một địa chỉ IPv4 công khai tĩnh, gắn vào instance EC2; nguồn ở cuối mục Evidence) |
| 68–69 | AWS: S3 + CloudFront | `aws-s3-cloudfront` |
| 68–69 | AWS: ECR | `aws-ecr` |
| 68–69 | AWS: VPC, Security Group | `aws-vpc-security-group` |
| 68–69 | AWS: ALB | `aws-alb` |
| 68–69 | AWS: Route 53 | `aws-route53` |
| 68–69 | AWS: CloudWatch | `aws-cloudwatch` |
| 68–69 | AWS: Systems Manager | `aws-systems-manager` |
| 68–69 | AWS: Lambda | `aws-lambda` |
| 68–69 | AWS: SES | `aws-ses` |
| 68–69 | AWS: "...." (các dịch vụ khác) | `eks`, `aws-cost-management` |
| 70 | Load Balancing | `load-balancing`, `aws-alb` |
| 71 | Horizontal scaling | `horizontal-scaling` |
| 72 | Indexing | `indexing` |
| 73 | ACID transactions | `acid-transactions` |
| 74 | Replication | `replication` |
| 75 | Sharding | `sharding` |
| 76 | Consistent Hashing | `consistent-hashing` |
| 77 | Eventual consistency | `eventual-consistency` |
| 78 | Consensus | `consensus` |
| 79 | Circuit Breaker | `circuit-breaker-retry-timeout` |
| 80 | testing: Cypress, Playright, Selenium | `cypress` (lab), `e2e-testing-playwright`, `selenium` (lab) |
| 81 | Datadog | `datadog` (lab) |
| 82 | eKYC | `ekyc`; tính năng `user-onboarding-ekyc` |
| 83 | Payment Platform | `payment-platform` |
| 84 | Chuyển tiền liên ngân hàng – Napas, Citad | `interbank-transfer-napas`, `citad`; tính năng `interbank-transfer` |
| 85 | Open Banking | `open-banking`; tính năng `open-api` |
| 86 | Push Notification | `push-notification`; tính năng `notifications` |
| 87 | Digital Lending | `digital-lending`; tính năng `lending` |
| 88 | Thanh toán QR | `qr-payment`; tính năng `qr-payment` |
| 89 | Ví điện tử | `e-wallet`; tính năng `wallet-ledger` |
| 90 | Production-Ready Architecture | `production-ready-architecture` |
| 91 | 9 microservices độc lập, deploy lên production được ngay | `production-ready-architecture`, `microservices-vs-monolith` |
| 92 | Observability Toàn Diện | `observability-three-pillars` |
| 93 | Triển khai đầy đủ 3 pillars của Observability | `observability-three-pillars` |
| 94 | Logging | `loki`, `log-shipping-alloy` |
| 95 | Metrics | `prometheus` |
| 96 | Tracing | `tempo`, `opentelemetry` |
| 97 | Event-Driven Design | `event-driven-design` |
| 98 | Apache Kafka cho asynchronous communication | `kafka`, `event-driven-design` |
| 99 | Loose coupling giữa các services | `event-driven-design` |
| 100 | High throughput | `kafka` |
| 101 | Fault tolerance | `high-availability-fault-tolerance` |
| 102 | Scalability | `horizontal-scaling` |
| 103 | Saga Pattern Implementation | `saga` |
| 104 | Xử lý distributed transactions phức tạp | `saga`, `distributed-systems` |
| 105 | Saga Orchestration | `saga`, `axon-framework` |
| 106 | Compensation logic | `saga` |
| 107 | State management | `saga` |
| 108 | Error recovery | `saga`, `circuit-breaker-retry-timeout` |
| 109–110 | Multiple Communication Protocols | `communication-protocols` |
| 111 | REST API cho external clients | `rest-api` |
| 112 | TCP cho internal sync communication | `tcp` |
| 113 | gRPC cho high-performance RPC | `grpc` |
| 114 | Kafka cho async events | `kafka` |
| 115 | Enterprise Authentication | `keycloak` |
| 116 | Single Sign-On (SSO) | `sso` |
| 117 | OAuth2/OIDC | `oauth2-oidc` |
| 118 | Role & Permission management | `roles-and-permissions` |
| 119 | Multi-tenant support | `multi-tenant` |
| 120 | Comprehensive Testing | bốn dòng dưới |
| 121 | Unit Tests | `unit-testing` |
| 122 | Integration Tests | `integration-testing` |
| 123 | E2E Tests | `e2e-testing-playwright` |
| 124 | Contract Tests | `contract-testing` |
| 125 | Monorepo Management | `monorepo-nx` |
| 126 | NX Workspace hoặc Turbo Repo | `monorepo-nx`, `turborepo` (lab) |
| 127 | Share code giữa các services | `monorepo-nx` |
| 128 | Consistent tooling | `monorepo-nx` |
| 129 | Dependency graph visualization | `monorepo-nx` |
| 130 | Incremental builds | `monorepo-nx`, `cicd-pipelines` |
| 133 | Define scope, design architecture, and drive solutions based on real user needs | `system-design`, `ddd`, `technical-specs-and-decision-records` |
| 134 | Write technical specs (PRDs, APIs), code alongside your team, and lead code reviews | `technical-specs-and-decision-records`, `rest-api`, `code-review` (trang thêm ở bước này) |
| 135 | Propose and present architectural decisions and technology strategies | `technical-specs-and-decision-records` |
| 136 | AI Coding Agents và Agentic Development Workflow trong SDLC | `agentic-workflow`, `sdlc` |
| 138 | Microservices / Distributed Systems; High Availability, Scalability, Fault Tolerance, vận hành trong production | `microservices-vs-monolith`, `distributed-systems`, `high-availability-fault-tolerance`, `horizontal-scaling`, `production-ready-architecture` |
| 139 | Backend Java/Spring Boot: thiết kế API, business logic, tối ưu hiệu năng, độ ổn định, khả năng bảo trì | `java-spring-boot`, `rest-api`, `ddd`, `performance-and-troubleshooting` |
| 140 | Phân tích yêu cầu nghiệp vụ, thiết kế giải pháp kỹ thuật, technical design, quyết định kỹ thuật | `system-design`, `ddd`, `technical-specs-and-decision-records` |
| 141 | Oracle, PostgreSQL; Transaction, indexing, concurrency, tối ưu truy vấn | `oracle`, `postgresql`, `acid-transactions`, `indexing`, `concurrency-control`, `query-optimization` |
| 142 | Agentic Development Workflow với AI Coding Agents: phân tích codebase, implementation, testing, code review, refactoring, troubleshooting; phân rã task, quản lý context, kiểm soát phạm vi thay đổi, review và validate kết quả | `agentic-workflow`, `code-review` |
| 143 | Kubernetes, Kafka, Redis, observability/monitoring trong hệ thống backend | `kubernetes`, `kafka`, `redis`, `observability-three-pillars` |
| 144 | Chất lượng, độ ổn định, khả năng vận hành của hệ thống | `production-ready-architecture`, `high-availability-fault-tolerance`, `observability-three-pillars` |
| 145 | Xây dựng, chuẩn hoá, cải tiến Agentic Development Workflow ở phạm vi team hoặc project | `agentic-workflow` |
| 146 | Tích hợp giải pháp LLM / AI Agent vào sản phẩm | `llm-integration`; tính năng `risk-and-ai-assistant` |
| 147 | Performance tuning, production troubleshooting, system optimization | `performance-and-troubleshooting`, `load-testing-k6`, `query-optimization` |
| 148 | Architecture review | `technical-specs-and-decision-records`, `code-review` |
| 149 | CI/CD pipelines cho ứng dụng cloud quy mô lớn | `cicd-pipelines`, `github-actions`, `jenkins`, `argocd` |
| 150 | AWS cloud infrastructure: performance, scalability, security, cost efficiency | `aws-cost-management`, `terraform`, `eks`, `aws-cloudwatch`, `security-best-practices` |
| 151 | Architectural Understanding | năm dòng dưới |
| 152 | Trade-offs giữa Monolith và Microservices | `microservices-vs-monolith` |
| 153 | Design patterns: Saga, CQRS, Event Sourcing | `saga`, `event-sourcing-cqrs` |
| 154 | CAP theorem và consistency patterns | `cap-theorem`, `eventual-consistency`, `consensus` |
| 155 | Resilient systems với Circuit Breaker, Retry, Timeout | `circuit-breaker-retry-timeout` |
| 156 | API Gateway pattern | `api-gateway` |

Kết quả:

- Mọi dòng có nội dung kỹ thuật đều có ít nhất một slug.
- Một mục không có trang: "lead code reviews" (dòng 134), cũng xuất hiện ở dòng 142 ("code review") và 148 ("architecture review"). Đã thêm `code-review`: nhóm `process`, mức `deep`, chặng 0. Lý do: mọi đơn vị review từ chặng 0 đều qua review mã trên pull request (thiết kế mục 10.1 và 10.2), cùng mức với `agentic-workflow`. Tổng mới: 122 trang (111 trang kiến thức, 11 lab).
- Phần không phải yêu cầu kỹ thuật, không đăng ký trang: tinh thần ownership và chủ động (dòng 144), mentoring và technical leadership (dòng 148).
- Chiều ngược lại: bốn slug của Phụ lục A không có mục nào trong yêu cầu gốc nêu tên, đều do thiết kế thêm: `eks` (thiết kế 7.2), `github-actions` (7.3), `load-testing-k6` (7.6), `apisix` (6.1). Ba slug đầu vẫn được dùng trong bảng trên làm slug phủ thêm cho các mục rộng (AWS, CI/CD, hiệu năng). Mọi slug còn lại khớp ít nhất một dòng của yêu cầu gốc.

## Evidence

Ngày chạy: 2026-12-12. Máy cục bộ: Windows 10, Git Bash; mọi lệnh công cụ qua `mise exec --`.

### Step 2: manifest đã điền, chưa có trang

```text
$ mise exec -- pnpm docs:check > out.txt; echo "exit=$?"
exit=1
$ grep -c manifest-missing-page out.txt
121
$ grep -vc manifest-missing-page out.txt
2
```

Hai dòng còn lại là dòng lệnh `$ tsx tools/docs-tools/src/cli.ts check` và `[ELIFECYCLE] Command failed with exit code 1.` của pnpm. Trước khi chạy, danh sách slug trong manifest được so với Phụ lục A bằng `diff` (sắp xếp cả hai bên): không khác dòng nào, 110 slug kiến thức và 11 slug lab.

### Nhóm, mức, chặng khớp Phụ lục A

Lấy bộ (slug, nhóm, mức, chặng) từ Phụ lục A (lab lấy mức `lab`) và từ phần khai báo của từng trang, rồi so:

```text
$ diff expected.txt actual.txt && echo "GROUP/TIER/STAGE MATCH APPENDIX A"
GROUP/TIER/STAGE MATCH APPENDIX A
```

Lần so này chạy khi mới có 121 trang của Phụ lục A, trước khi thêm `code-review`.

### Step 5: sinh, kiểm tra, vòng lặp slug

Lần chạy cuối, sau khi thêm `code-review`:

```text
$ mise exec -- pnpm docs:gen && mise exec -- pnpm docs:check; echo "exit=$?"
docs-tools gen: 0 file(s) written, 25 up to date
docs-tools check: ok, 122 topic and lab pages, 11 features, 13 other pages, 25 generated files up to date
exit=0
$ grep -oE '^\s+- [a-z0-9-]+' docs/_manifest.yaml | sed 's/.*- //' | while read -r s; do
    grep -q "\`$s\`" docs/STATUS.md || echo "MISSING $s"
  done
(không in dòng nào)
$ grep -oE '^\s+- [a-z0-9-]+' docs/_manifest.yaml | wc -l
122
$ grep 'Tổng cộng' docs/STATUS.md
Tổng cộng 122 trang: 111 trang kiến thức và 11 lab.
```

Lần chạy đầu của Step 5, khi mới có 121 trang của Phụ lục A, cũng thoát 0 (`121 topic and lab pages, 11 features, 12 other pages`) và vòng lặp không in dòng nào. 13 "other pages" là `setup-machine.md`, `run-checks.md` và 11 `README.md` của tính năng.

### Số trang, slug, `type` theo thư mục, `id` theo thư mục

docs-tools chưa kiểm `type` theo thư mục và `id` theo tên thư mục, nên kiểm bằng lệnh:

```bash
for d in docs/topics/*/; do printf '%s %s\n' "$(basename "$d")" "$(ls "$d" | grep -v '^README.md$' | grep -c '\.md$')"; done
printf 'labs %s\n' "$(ls docs/labs | grep -v '^README.md$' | grep -c '\.md$')"
# slug trong manifest mà số file mang slug đó khác 1
grep -oE '^\s+- [a-z0-9-]+' docs/_manifest.yaml | sed 's/.*- //' | while read -r s; do
  n=$(find docs/topics docs/labs -name "$s.md" | wc -l); [ "$n" -eq 1 ] || echo "$s $n"; done
# slug trùng giữa các nhóm và lab
find docs/topics docs/labs -name '*.md' ! -name README.md -exec basename {} .md \; | sort | uniq -d
# type theo thư mục
for f in docs/topics/*/*.md; do [ "$(basename "$f")" = README.md ] && continue; grep -qx 'type: topic' "$f" || echo "NOT topic: $f"; done
for f in docs/labs/*.md; do [ "$(basename "$f")" = README.md ] && continue; grep -qx 'type: lab' "$f" || echo "NOT lab: $f"; done
# id theo thư mục
for f in docs/features/*/feature.yaml; do d=$(basename "$(dirname "$f")"); id=$(sed -n 's/^id: //p' "$f"); [ "$d" = "$id" ] || echo "MISMATCH $d id=$id"; done
```

```text
== pages per group (docs/topics/<group>, docs/labs)
architecture 11
aws-iac 13
backend-java 4
backend-polyglot 10
cicd 6
data 9
distributed-systems 11
fintech 9
frontend 5
identity-security 5
messaging 3
observability 8
platform 6
process 5
testing 6
labs 11
== manifest slugs with file count != 1
== duplicate slugs across topics and labs
== total page files, manifest slugs
122
122
== type vs folder (prints mismatches)
type: topic count 111, type: lab count 11
== feature id vs folder (prints mismatches)
features checked: 11
```

Không có dòng lệch nào. Số trang mỗi nhóm bằng Phụ lục A, riêng `process` là 4 cộng `code-review`. Mọi file mới cũng được kiểm là ở dạng NFC và không có ký tự CR (một đoạn `node -e` so `text === text.normalize('NFC')` trên 165 file mới hoặc đã sửa trong `docs/`: `bad 0`).

### Dòng lỗi ví dụ trong `run-checks.md` là dòng thật

Sửa tạm `stage: 1` thành `stage: 9` trong `docs/topics/messaging/kafka.md`, chạy kiểm tra, rồi chép lại bản gốc:

```text
$ mise exec -- pnpm docs:check
docs/STATUS.md: generated-drift: differs from what `pnpm docs:gen` writes; run it and commit the result
docs/_manifest.yaml: manifest-missing-page: "kafka" is listed but no valid topic or lab page has this slug
docs/topics/messaging/README.md: generated-drift: differs from what `pnpm docs:gen` writes; run it and commit the result
docs/topics/messaging/kafka.md: stage: must be one of 0, 1, 2, 3, 4, 5, 6, 7, got 9
```

Bỏ tạm dòng `- kafka` khỏi manifest:

```text
docs/topics/messaging/kafka.md: page-not-in-manifest: slug "kafka" is missing from docs/_manifest.yaml
```

Hai lần chạy này còn một dòng `generated-drift` cho `docs/how-to/README.md`, vì lúc đó `run-checks.md` mới tạo và chưa sinh lại mục lục; dòng đó được lược ở trên. Lần chạy đầu cho thấy một trang lỗi khai báo kéo theo `manifest-missing-page` và `generated-drift`; điều này được ghi vào trang hướng dẫn.

### `bash scripts/check.sh`

Chạy một lần trước khi commit, khi mọi file của đơn vị (kể cả bản ghi này) đã được `git add`:

```text
$ bash scripts/check.sh
== tools: mise install --locked
== dependencies: pnpm install --frozen-lockfile
== public safety: self-test
self-test passed: 10 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
Linting: 170 files
Summary: 0 issues in 0 files
== nx: lint, typecheck, test
 NX   3 tasks: 3 succeeded
== docs: generated files, manifest and links
$ tsx tools/docs-tools/src/cli.ts check
docs-tools check: ok, 122 topic and lab pages, 11 features, 13 other pages, 25 generated files up to date
== all checks passed
exit=0
```

markdownlint đọc cả 25 file sinh và không báo lỗi nào, nên không có lỗi nào của file sinh cần chuyển cho công cụ.

### Không có file yêu cầu gốc và thông tin chủ dự án

```text
$ git status --short | grep -c raw-expectiation
0
```

Phần thêm vào của mọi file đã stage được dò bằng `grep` tìm tên người, tên tài khoản, đường dẫn máy và các từ về mục tiêu cá nhân; không có dòng nào chứa thông tin về chủ dự án. Các mục của yêu cầu gốc chỉ được chép phần kỹ thuật, như ghi ở trên. Các script tạo trang nằm ngoài repo và không được commit.

### CI trên Linux

Commit `0082a91`:

```text
$ gh pr checks 4 --watch --interval 15
check     pass  23s  https://github.com/TungPH7/wallet-platform/actions/runs/48842946949/job/150187543777
gitleaks  pass  7s   https://github.com/TungPH7/wallet-platform/actions/runs/48842946949/job/150187544751
```

Run: <https://github.com/TungPH7/wallet-platform/actions/runs/48842946949>. Log job `check` (lược mã màu và dấu thời gian):

```text
Image: ubuntu-26.04
== public safety: tracked files
public-safety: no violations
== markdown lint
Linting: 170 files
Summary: 0 issues in 0 files
== nx: lint, typecheck, test
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 13 other pages, 25 generated files up to date
== all checks passed
```

25 file sinh trên Windows được `check` trên Linux so từng byte và thấy khớp.

### Nguồn đã tra

Đọc ngày 2026-12-12.

- AWS, trang "Elastic IP addresses" (<https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/elastic-ip-addresses-eip.html>): "An Elastic IP address is a public IPv4 address, which is reachable from the internet." và "associate it with your instance or a network interface". Dùng cho việc xếp "Public IPv4" của dòng 68–69 vào `aws-ec2-ebs-elastic-ip`.
- Promtail hết vòng đời và được thay bằng Grafana Alloy: thiết kế tổng mục 7.4 (`changes/00-overall/design.md`), không tra lại ở đơn vị này.

## Docs touched

- `docs/_manifest.yaml`: điền 111 slug kiến thức và 11 slug lab.
- `docs/topics/<nhóm>/<slug>.md` (111 trang) và `docs/labs/<slug>.md` (11 trang): mới.
- `docs/features/<id>/feature.yaml` và `docs/features/<id>/README.md` cho 11 tính năng: mới.
- `docs/how-to/run-checks.md`: mới.
- `docs/STATUS.md`, `docs/README.md` và các `README.md` mục lục trong `docs/`: sinh lại bằng `pnpm docs:gen`.
- `changes/stage-0/units/06-register-topics.md`: mới, bản ghi này.

## Self-check questions

1. Sắp tới chặng 3 bạn cần đọc về saga. Kể hai cách tìm trang đó trong repo mà không dùng tìm kiếm toàn văn, và giải thích vì sao đường dẫn `docs/topics/architecture/saga.md` sẽ không đổi khi trang được viết nội dung, dù hôm nay trang còn trống.
2. Mở `docs/STATUS.md`: làm sao biết chặng 1 có bao nhiêu trang mức `core` chưa học? Một trang vào mục `## Cần ôn` khi nào? Khi bạn học xong Kafka, bạn sửa trạng thái học ở file nào, và vì sao không sửa trong `STATUS.md`?
3. `docs/features/internal-transfer/` và `docs/topics/data/acid-transactions.md` khác nhau thế nào: mỗi cái trả lời câu hỏi gì, trạng thái nào thuộc về cái nào, và vì sao một trang kiến thức có thể được nhiều tính năng trỏ tới mà không sao chép nội dung?

## Owner result

Chưa có.

## Review hours

Chưa có.
