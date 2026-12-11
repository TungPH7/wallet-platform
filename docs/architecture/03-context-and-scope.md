---
title: "3. Bối cảnh và phạm vi"
---

Mục 3 của tài liệu kiến trúc theo arc42: hệ thống nằm ở đâu giữa người dùng và các hệ thống ngoài, và trao đổi gì với từng bên. Trang này viết lại [thiết kế tổng](../../changes/00-overall/design.md) mục 5.1, 5.3, 6.1, 6.2, 7.2 và 7.7; số mục trong ngoặc là mục của thiết kế tổng.

Sơ đồ: [view `SystemContext` trong sơ đồ C4](c4-views.md#systemcontext), mức bối cảnh hệ thống. Bên trong hệ thống ở [view `Containers`](c4-views.md#containers). Cả hai sinh từ mô hình [workspace.dsl](workspace.dsl) bằng `bash scripts/c4.sh export`.

## Bối cảnh nghiệp vụ

Người dùng hệ thống, theo các vai ở thiết kế mục 5.1:

| Vai | Là ai | Dùng gì |
| --- | --- | --- |
| Người vận hành nền tảng | Chủ nền tảng | Trang vận hành (Angular) |
| Nhân viên của tenant | Người của công ty fintech thuê nền tảng | Trang quản trị tenant (React) |
| Người dùng ví | Khách hàng cuối của tenant | Ứng dụng ví trên web (Next.js) |
| Merchant | Cửa hàng nhận thanh toán, thuộc một tenant | Cổng merchant (Vue) |
| Bên thứ ba | Ứng dụng ngoài truy cập dữ liệu theo sự đồng ý của người dùng | API mở, REST qua cổng API (6.2), từ chặng 7 (11.1) |

Giao diện người dùng gọi cổng API bằng REST, và từ khi có BFF thì gọi GraphQL qua cổng API tới BFF (6.1, 6.2). Keycloak lo đăng nhập, SSO, OAuth2 và OIDC, và các giao diện dùng chung một lần đăng nhập (6.4, 6.5). Giao diện gọi thẳng Keycloak hay đăng nhập qua cổng API thì thiết kế chưa quyết; việc đó chọn ở chặng 1, cùng mô hình tenant trong Keycloak (6.4), nên sơ đồ chỉ vẽ quan hệ giữa cổng API và Keycloak như thiết kế mục 6.1.

## Giao diện với hệ thống ngoài

Mọi đối tác bên ngoài là bộ giả lập hoặc sandbox, không phải hệ thống thật của ngân hàng hay mạng chuyển mạch (2.2, 2.3). Mỗi đối tác đứng sau một lớp chuyển đổi riêng, để bộ giả lập, sandbox và kết nối thật thay được cho nhau bằng cấu hình (5.3). "Thiết kế chưa nêu" nghĩa là thiết kế tổng không ghi giao thức hay service đó; mô hình C4 để trống chỗ đó, không tự chọn.

| Đối tác | Trao đổi gì | Service phía hệ thống | Giao thức | Bộ giả lập hay sandbox | Chặng | Nguồn |
| --- | --- | --- | --- | --- | --- | --- |
| Mạng chuyển mạch và ngân hàng | Lệnh chuyển tiền liên ngân hàng và trả lời của nó | Kết nối ngân hàng (Go) | TCP, chỉ giữa service kết nối ngân hàng và bộ giả lập | Bộ giả lập. Chủ động gây lỗi: trễ, hết giờ, trả lời trùng, trả lời sai thứ tự, mất kết nối | 3 | 5.2, 6.1, 6.2 |
| Nhà cung cấp eKYC | Xác minh danh tính khi mở tài khoản | Mở tài khoản, eKYC, rủi ro, AI (Python) | Thiết kế chưa nêu | Bộ giả lập, chạy trên dữ liệu giả; gây lỗi như bộ giả lập trên | 5 | 2.3, 5.2, 6.1 |
| Nhà cung cấp thanh toán | Thanh toán qua sandbox của một nhà cung cấp thanh toán thật (nấc 1 ở 5.3) | Thiết kế chưa nêu | Thiết kế chưa nêu | Sandbox, không có tiền thật | 6 | 5.3, 11.1, 13 |
| Nhà cung cấp mô hình ngôn ngữ (Claude API) | Lời gọi của trợ lý AI cho nhân viên vận hành | Mở tài khoản, eKYC, rủi ro, AI (Python) | Thiết kế chưa nêu | API thật khi chạy, trần 5 USD cho cả dự án; test và CI dùng bản giả | 5 | 5.2, 7.7 |
| Dịch vụ email (Amazon SES) | Email thông báo | Thông báo (NestJS) | Thiết kế chưa nêu | Dịch vụ AWS; SES ở chế độ sandbox chỉ gửi tới địa chỉ đã xác minh, việc này kiểm khi tới chặng | 5 | 5.2, 6.1, 7.2, 11.1, 14 |

Vì thiết kế không nói service nào nối sandbox thanh toán, mô hình vẽ quan hệ đó từ cả hệ thống: đối tác này có ở view `SystemContext` nhưng không có ở view `Containers`.

## Bối cảnh kỹ thuật

Các kiểu giao tiếp, theo thiết kế mục 6.2:

| Kiểu | Dùng ở đâu |
| --- | --- |
| REST | Từ bên ngoài vào cổng API; API mở |
| GraphQL | Giữa giao diện và BFF |
| gRPC | Gọi đồng bộ giữa các service nội bộ |
| Kafka | Sự kiện bất đồng bộ giữa các service |
| TCP | Chỉ giữa service kết nối ngân hàng và bộ giả lập |
| RabbitMQ | Chỉ bên trong service thông báo, làm hàng đợi việc gửi có thử lại |

Hợp đồng giao tiếp (đặc tả API, lược đồ sự kiện, file protobuf) nằm trong repo, có phiên bản, và CI kiểm tra thay đổi có phá tương thích không (6.2).

## Phạm vi

Bên trong hệ thống: 9 service, 4 ứng dụng giao diện, các thành phần dùng sẵn và cơ sở dữ liệu của từng service, như ở thiết kế mục 6.1 và [view `Containers`](c4-views.md#containers). Ngoài phạm vi: ứng dụng mobile, kết nối thật tới Napas, Citad, CIC, ngân hàng hoặc cơ sở dữ liệu dân cư, chạy nhiều vùng (2.2); danh sách đầy đủ ở [mục 1](01-introduction-and-goals.md#tổng-quan-yêu-cầu).
