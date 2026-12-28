// C4 model of wallet-platform. It restates the approved design (changes/00-overall/design.md):
// people from section 5.1, containers and their technology from the table in section 6.1,
// relationship protocols from section 6.2. Where the design names no protocol, the relationship
// has no technology. Diagrams are generated from this file: bash scripts/c4.sh export.
// The "stage" property is the stage in which the design places the container (sections 6.1, 11.1, 12.2).
workspace "wallet-platform" "Nền tảng ví điện tử trắng nhãn đa tenant, môi trường thử nghiệm: không có tiền thật, không có dữ liệu cá nhân thật." {

    model {
        platformOperator = person "Người vận hành nền tảng" "Chủ nền tảng."
        tenantStaff = person "Nhân viên của tenant" "Người của công ty fintech thuê nền tảng."
        walletUser = person "Người dùng ví" "Khách hàng cuối của tenant."
        merchant = person "Merchant" "Cửa hàng nhận thanh toán, thuộc một tenant."
        thirdParty = person "Bên thứ ba" "Ứng dụng ngoài truy cập dữ liệu theo sự đồng ý của người dùng."

        switchSimulator = softwareSystem "Bộ giả lập mạng chuyển mạch và ngân hàng" "Bộ giả lập, không phải hệ thống thật. Chủ động gây lỗi: trễ, hết giờ, trả lời trùng, trả lời sai thứ tự, mất kết nối." "External"
        ekycSimulator = softwareSystem "Bộ giả lập nhà cung cấp eKYC" "Bộ giả lập, chỉ chạy trên dữ liệu giả. Chủ động gây lỗi như bộ giả lập mạng chuyển mạch." "External"
        paymentSandbox = softwareSystem "Sandbox nhà cung cấp thanh toán" "Môi trường sandbox của một nhà cung cấp thanh toán, không có tiền thật." "External"
        llmApi = softwareSystem "API mô hình ngôn ngữ" "Nhà cung cấp mô hình đứng sau một lớp chuyển đổi; test và CI dùng bản giả." "External"
        emailService = softwareSystem "Dịch vụ email" "Amazon SES." "External"

        walletPlatform = softwareSystem "Wallet Platform" "Nền tảng ví điện tử trắng nhãn đa tenant: ví, sổ cái và điều phối thanh toán dùng chung cho nhiều công ty fintech." {
            walletWeb = container "Ứng dụng ví trên web" "Giao diện của người dùng ví; khung chính của các giao diện." "Next.js" {
                properties {
                    "stage" "1"
                }
            }
            tenantAdminWeb = container "Trang quản trị tenant" "Giao diện của nhân viên tenant." "React" {
                properties {
                    "stage" "6"
                }
            }
            merchantWeb = container "Cổng merchant" "Giao diện của merchant." "Vue" {
                properties {
                    "stage" "6"
                }
            }
            operatorWeb = container "Trang vận hành" "Giao diện của người vận hành nền tảng." "Angular" {
                properties {
                    "stage" "6"
                }
            }

            apiGateway = container "Cổng API" "Xác thực token, nhận diện tenant, giới hạn tần suất, ngắt mạch." "Java, Spring Cloud Gateway" {
                properties {
                    "stage" "1"
                }
            }
            bff = container "BFF" "Gom dữ liệu cho các giao diện, gọi lõi qua gRPC." "NestJS, GraphQL" {
                properties {
                    "stage" "6"
                }
            }
            ledger = container "Ví và sổ cái" "Số dư, bút toán kép, giữ tiền, hạn mức." "Java" {
                properties {
                    "stage" "1, 2"
                }
            }
            paymentOrchestration = container "Điều phối thanh toán" "Chuyển tiền liên ngân hàng, QR; saga và bù trừ khi lỗi." "Java, Axon" {
                properties {
                    "stage" "3"
                }
            }
            lending = container "Cho vay" "Hồ sơ vay, lịch trả, tính lãi, chạy lô cuối ngày." "Java" {
                properties {
                    "stage" "7"
                }
            }
            notification = container "Thông báo" "Nghe sự kiện Kafka, gửi thông báo đẩy và email, thử lại khi lỗi." "NestJS" {
                properties {
                    "stage" "1"
                }
            }
            bankConnector = container "Kết nối ngân hàng" "Nói chuyện với bộ giả lập qua TCP." "Go" {
                properties {
                    "stage" "3"
                }
            }
            tenantAdmin = container "Quản trị tenant, merchant, đối soát" "Mở tenant, cấu hình phí, merchant, báo cáo đối soát." ".NET" {
                properties {
                    "stage" "6"
                }
            }
            onboarding = container "Mở tài khoản, eKYC, rủi ro, AI" "Luồng eKYC, chấm điểm gian lận và tín dụng, trợ lý AI." "Python" {
                properties {
                    "stage" "5"
                }
            }

            keycloak = container "Keycloak" "Đăng nhập, SSO, OAuth2 và OIDC, vai trò và quyền." "Keycloak" {
                properties {
                    "stage" "1"
                }
            }
            kafka = container "Kafka" "Sự kiện bất đồng bộ giữa các service." "Kafka" {
                properties {
                    "stage" "1"
                }
            }
            schemaRegistry = container "Schema registry" "Giữ các phiên bản lược đồ sự kiện, từ chối phiên bản phá tương thích." "Confluent Schema Registry" {
                properties {
                    "stage" "1"
                }
            }
            axonServer = container "Axon Server" "Kho sự kiện của điều phối thanh toán." "Axon Server" {
                properties {
                    "stage" "3"
                }
            }
            redis = container "Redis" "Dữ liệu của cổng API." "Redis" {
                properties {
                    "stage" "2"
                }
            }
            ledgerDb = container "Cơ sở dữ liệu ví và sổ cái" "" "PostgreSQL" "Database" {
                properties {
                    "stage" "1"
                }
            }
            lendingDb = container "Cơ sở dữ liệu cho vay" "" "Oracle" "Database" {
                properties {
                    "stage" "7"
                }
            }
            notificationDb = container "Cơ sở dữ liệu thông báo" "" "MongoDB" "Database" {
                properties {
                    "stage" "1"
                }
            }
            notificationQueue = container "Hàng đợi việc gửi" "Chỉ bên trong service thông báo: hàng đợi việc gửi có thử lại." "RabbitMQ" {
                properties {
                    "stage" "5"
                }
            }
            tenantAdminDb = container "Cơ sở dữ liệu quản trị" "" "MySQL" "Database" {
                properties {
                    "stage" "6"
                }
            }
        }

        // People and their user interfaces (design 5.1).
        walletUser -> walletWeb "Dùng"
        tenantStaff -> tenantAdminWeb "Dùng"
        merchant -> merchantWeb "Dùng"
        platformOperator -> operatorWeb "Dùng"
        thirdParty -> apiGateway "Truy cập dữ liệu qua API mở" "REST"

        // User interfaces: REST from outside into the gateway, GraphQL to the BFF through it (6.1, 6.2).
        // The server of the wallet application signs its users in at Keycloak (decision 0019). The other user
        // interfaces have no such edge until they are built.
        walletWeb -> apiGateway "Gọi API" "REST, GraphQL"
        walletWeb -> keycloak "Đăng nhập, lấy và làm mới token" "OIDC"
        tenantAdminWeb -> apiGateway "Gọi API" "REST, GraphQL"
        merchantWeb -> apiGateway "Gọi API" "REST, GraphQL"
        operatorWeb -> apiGateway "Gọi API" "REST, GraphQL"

        // Gateway (6.1): the link to Keycloak and Redis as the design draws them, GraphQL to the BFF, and
        // REST straight to a service only where the design says so: the core services (2.1, 6.1 "REST qua
        // cổng API là hợp đồng công khai lâu dài của các service lõi") and the notification service, which
        // serves notifications to the user interface from stage 1 (12.2), before stage 6 over REST (6.1).
        // Which other services the gateway forwards REST to is left open by the design.
        apiGateway -> keycloak "Xác thực token"
        apiGateway -> redis "Đọc, ghi"
        apiGateway -> bff "Chuyển tiếp" "GraphQL"
        apiGateway -> ledger "Chuyển tiếp" "REST"
        apiGateway -> paymentOrchestration "Chuyển tiếp" "REST"
        apiGateway -> notification "Chuyển tiếp" "REST"

        // Synchronous calls between internal services (6.1 map, 6.2).
        bff -> ledger "Gọi" "gRPC"
        bff -> paymentOrchestration "Gọi" "gRPC"
        bff -> lending "Gọi" "gRPC"
        bff -> tenantAdmin "Gọi" "gRPC"
        bff -> onboarding "Gọi" "gRPC"
        paymentOrchestration -> ledger "Gọi" "gRPC"
        paymentOrchestration -> bankConnector "Gọi" "gRPC"

        // These services check every access token themselves and load the public keys for that (decision 0031).
        ledger -> keycloak "Tải khoá công khai"
        notification -> keycloak "Tải khoá công khai"

        // Each service owns its data (6.1 table, 6.3).
        ledger -> ledgerDb "Đọc, ghi"
        paymentOrchestration -> axonServer "Lưu sự kiện"
        lending -> lendingDb "Đọc, ghi"
        notification -> notificationDb "Đọc, ghi"
        notification -> notificationQueue "Xếp hàng việc gửi, thử lại khi lỗi"
        tenantAdmin -> tenantAdminDb "Đọc, ghi"

        // Kafka: every service publishes and consumes events; the notification service consumes them (6.1).
        apiGateway -> kafka "Phát và nghe sự kiện" "Kafka"
        bff -> kafka "Phát và nghe sự kiện" "Kafka"
        ledger -> kafka "Phát và nghe sự kiện" "Kafka"
        paymentOrchestration -> kafka "Phát và nghe sự kiện" "Kafka"
        lending -> kafka "Phát và nghe sự kiện" "Kafka"
        bankConnector -> kafka "Phát và nghe sự kiện" "Kafka"
        tenantAdmin -> kafka "Phát và nghe sự kiện" "Kafka"
        onboarding -> kafka "Phát và nghe sự kiện" "Kafka"
        notification -> kafka "Nghe sự kiện" "Kafka"

        // Decision 0020. The registry keeps the schemas in a topic of Kafka. The ledger asks it for the id of its
        // schema; the consumer reads the schema of a message from it.
        schemaRegistry -> kafka "Lưu lược đồ" "Kafka"
        ledger -> schemaRegistry "Hỏi mã lược đồ" "HTTP"
        notification -> schemaRegistry "Đọc lược đồ" "HTTP"

        // External partners (5.1, 5.3, 6.1, 7.2, 7.7). Each stands behind an adapter (5.3).
        bankConnector -> switchSimulator "Chuyển tiền liên ngân hàng" "TCP"
        onboarding -> ekycSimulator "Xác minh danh tính"
        onboarding -> llmApi "Trợ lý AI"
        notification -> emailService "Gửi email"
        // The design does not say which service connects to the payment sandbox, so the relationship
        // is drawn from the system as a whole.
        walletPlatform -> paymentSandbox "Thanh toán qua sandbox"
    }

    views {
        systemContext walletPlatform "SystemContext" {
            title "Bối cảnh hệ thống: Wallet Platform"
            include *
            autoLayout
        }

        container walletPlatform "Containers" {
            title "Container: Wallet Platform"
            include *
            autoLayout
        }

        styles {
            element "Database" {
                shape cylinder
            }
            element "External" {
                background #999999
                color #ffffff
            }
        }
    }

}
