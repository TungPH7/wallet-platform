---
title: "0016. Tenant xác định theo tên miền con; danh tính người dùng độc lập giữa các tenant"
status: accepted
date: 2026-12-11
decision-makers: chủ dự án
---

## Context and Problem Statement

Trong ví trắng nhãn, tenant là công ty fintech vận hành một thương hiệu ví riêng ([0002](0002-domain-white-label-wallet.md)). Mỗi yêu cầu vào hệ thống phải thuộc đúng một tenant, và dữ liệu của tenant này không được lẫn sang tenant khác. Cần quyết hai điều: hệ thống biết một yêu cầu thuộc tenant nào bằng cách nào, và một người dùng ở hai tenant là một hay hai danh tính.

Đây là lựa chọn của người viết thiết kế, chủ dự án chưa xác nhận riêng và duyệt cùng tài liệu ngày 2026-12-11 (thiết kế mục 6.4 và mục 13 điểm 13). Mô hình tenant trong Keycloak (một realm dùng tính năng tổ chức, hay mỗi tenant một realm) không thuộc trang này: thiết kế để người xây chọn ở chặng 1 sau khi tra tài liệu, ghi thành trang quyết định riêng; mô hình đó phải thoả hai điều ở trang này.

## Decision Drivers

- Mỗi tenant có thương hiệu riêng trên ứng dụng ví; tên thương hiệu lấy từ cấu hình của tenant (thiết kế mục 5, 6.4).
- Không có tenant viết cứng trong code (thiết kế mục 2.3 điểm 5).
- Mỗi tenant là một công ty riêng với khách hàng riêng.
- Cô lập dữ liệu giữa các tenant là phần tuân thủ phải làm thật (thiết kế mục 5.3).

## Considered Options

- Tên miền con cho mỗi tenant, đối chiếu với tenant trong token; danh tính người dùng độc lập theo tenant
- Một tên miền chung cho mọi tenant, tenant chỉ lấy từ token
- Một danh tính người dùng dùng chung cho nhiều tenant

Hai phương án sau do người viết trang này nêu ra từ chính lý do ở thiết kế mục 6.4; thiết kế chỉ ghi phương án được chọn.

## Decision Outcome

Chosen option: "Tên miền con cho mỗi tenant, đối chiếu với tenant trong token; danh tính người dùng độc lập theo tenant", because mỗi tenant có tên miền con và thương hiệu riêng trên ứng dụng ví, việc đối chiếu tên miền với token từ chối yêu cầu đi lạc tenant, và mỗi tenant là một công ty riêng với khách hàng riêng.

Loại "Một tên miền chung, tenant chỉ lấy từ token", vì thiết kế đòi mỗi tenant có tên miền con và thương hiệu riêng trên ứng dụng ví, và đòi tenant xác định từ tên miền phải khớp với tenant trong token; với một tên miền chung thì không có gì để đối chiếu.

Loại "Một danh tính dùng chung cho nhiều tenant", vì mỗi tenant là một công ty riêng với khách hàng riêng, nên cùng một người ở hai tenant là hai tài khoản không liên quan.

Cụ thể (thiết kế mục 6.4, 7.2):

- Tenant được xác định từ tên miền của yêu cầu và phải khớp với thông tin tenant trong token; không khớp thì từ chối. Việc đối chiếu này nằm ở cổng API ([0006](0006-two-layer-api-gateway.md)).
- Trên máy dùng tên miền con của `localhost`. Trên AWS, tenant nằm dưới tên miền con dành cho dự án, dạng `<tenant>.<tên miền con của dự án>.<tên miền gốc>`. Chứng chỉ TLS wildcard chỉ phủ một cấp tên miền con, nên tenant phải nằm ngay dưới tên miền con của dự án ([0004](0004-local-slices-and-on-demand-aws.md)). Tên miền là giá trị cấu hình.
- Cùng một người ở hai tenant là hai tài khoản không liên quan.
- Mọi khoá duy nhất trong sổ cái đều gồm mã tenant.
- Trước chặng 5 và 6, tenant và người dùng được nạp sẵn bằng dữ liệu mẫu qua migration, không viết cứng trong code (thiết kế mục 6.1).

Theo chặng: chặng 1 có Keycloak với một tenant và hai người dùng nạp sẵn, cổng API xác thực token và nhận diện tenant, và trang quyết định mô hình tenant trong Keycloak (thiết kế mục 12.2, 14). Chặng 2 làm cô lập tenant trong sổ cái; mặc định dùng chung lược đồ với cột tenant và Row-Level Security của PostgreSQL, phương án lược đồ riêng cho mỗi tenant được so sánh trong một trang quyết định ở chặng 2 (thiết kế mục 6.3, 11.1).

### Consequences

- Good, because tenant không bao giờ chỉ dựa vào một nguồn: tên miền và token phải khớp nhau.
- Good, because mỗi tenant có thương hiệu riêng theo tên miền con.
- Good, because khoá duy nhất có mã tenant, nên hai tenant không đụng nhau trong sổ cái.
- Bad, because một người dùng ở nhiều tenant phải đăng nhập và quản lý nhiều tài khoản.
- Bad, because cần quản lý tên miền con trên máy và trên AWS, và chứng chỉ TLS wildcard giới hạn tenant ở một cấp tên miền con.

### Confirmation

Cổng API từ chối yêu cầu khi tenant của tên miền khác tenant trong token: `tokenOfOtherTenantIsRejected_IT10` trong `ApiGatewayTest`, với token của Keycloak thật. Khoá duy nhất có mã tenant nằm ở migration `V1` của sổ cái. Còn chờ: luồng E2E của chặng 1 chạy với tenant nạp sẵn (thiết kế mục 12.2).

## Pros and Cons of the Options

### Tên miền con, đối chiếu với token; danh tính độc lập theo tenant

- Good, because có thương hiệu riêng theo tên miền; tenant được kiểm từ hai nguồn.
- Bad, because nhiều tài khoản cho một người ở nhiều tenant; phải quản lý tên miền con.

### Một tên miền chung, tenant chỉ lấy từ token

- Good, because chỉ một tên miền, không cần chứng chỉ wildcard.
- Bad, because không có tên miền con và thương hiệu riêng theo tên miền cho mỗi tenant; không có gì để đối chiếu với token.

### Một danh tính dùng chung cho nhiều tenant

- Good, because một người chỉ có một tài khoản.
- Bad, because trái với việc mỗi tenant là một công ty riêng với khách hàng riêng.

## More Information

- Thiết kế tổng mục 6.4, cùng mục 2.3, 5, 5.3, 6.1, 6.3, 7.2, 11.1, 12.2, 13, 14: [design.md](../../../changes/00-overall/design.md).
- Thiết kế mục 16 không có nguồn ngoài cho quyết định này.
