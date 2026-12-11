---
title: "0002. Miền nghiệp vụ: ví điện tử trắng nhãn, tenant là công ty fintech"
status: accepted
date: 2026-12-11
decision-makers: chủ dự án
---

## Context and Problem Statement

Dự án cần một miền nghiệp vụ đủ lớn để chia thành 9 service có lý do thật, và phủ được nhiều nhất các mục trong danh sách yêu cầu gốc, đặc biệt các mục fintech và hệ phân tán. Miền nghiệp vụ quyết định kiểu khó của cả hệ thống, nên phải chọn trước mọi thứ khác.

Đây là điều chủ dự án đã chốt trong buổi trao đổi: thiết kế tổng mục 4.2 ghi "đã chốt" cho cả miền nghiệp vụ lẫn mô hình tenant.

## Decision Drivers

- Phủ được các mục fintech của yêu cầu gốc (eKYC, ví, QR, Napas và Citad, open banking, cho vay, payment platform).
- Có bài toán hệ phân tán thật: saga, ACID, event sourcing.
- Chia được đủ 9 service mà không gượng.
- Đo tải và vận hành nằm trong ngân sách hạ tầng nhỏ (thiết kế mục 3).

## Considered Options

- Ví điện tử trắng nhãn cho fintech
- E-commerce
- Bán vé concert

Trong phương án ví trắng nhãn, có hai cách hiểu tenant:

- Tenant là công ty fintech vận hành một thương hiệu ví riêng
- Tenant là merchant, kiểu cổng thanh toán

## Decision Outcome

Chosen option: "Ví điện tử trắng nhãn cho fintech", because nó phủ đủ 7 mục fintech, mạnh về saga, ACID và event sourcing, và khớp nhất với yêu cầu gốc. Kiểu khó của nó là độ chính xác: tiền không được mất hay nhân đôi.

Loại "E-commerce", vì nó chỉ phủ 2 đến 3 mục fintech; điểm mạnh của nó (tìm kiếm, CDN, micro frontend) nằm ở bề rộng và khối lượng giao diện lớn.

Loại "Bán vé concert", vì miền nghiệp vụ nhỏ, khó chia đủ 9 service; kiểu khó của nó là một điểm tải đột biến, cần hạ tầng đo tải đắt.

Về tenant, chọn "Tenant là công ty fintech vận hành một thương hiệu ví riêng". Loại "Tenant là merchant", vì mô hình đó đơn giản hơn nhưng ví, cho vay và eKYC sẽ gượng. Merchant vẫn có trong hệ thống, là cửa hàng nhận thanh toán thuộc một tenant (thiết kế mục 5.1).

Tên dùng trong tài liệu và repo là `wallet-platform`; tên thương hiệu hiển thị là của từng tenant, lấy từ cấu hình (thiết kế mục 5). Cách nhận diện tenant và danh tính người dùng giữa các tenant nằm ở [0016](0016-tenant-by-subdomain-independent-identities.md).

### Consequences

- Good, because mọi mục fintech của yêu cầu gốc có một chỗ trong hệ thống.
- Good, because sổ cái và điều phối thanh toán cho bài toán đúng khi có lỗi giữa chừng, là phần sâu nhất của lõi Java.
- Bad, because ví trắng nhãn yếu ở phần web công khai tải lớn (điểm yếu thiết kế đã chấp nhận).
- Bad, because nó dừng ở mức không có tiền thật lâu hơn hai miền kia: vận hành ví có số dư thật cần giấy phép (thiết kế mục 3.1, mục 5.3). Dự án không dùng tiền thật, dữ liệu cá nhân thật, không mạo danh và không tự nhận được cấp phép (thiết kế mục 2.3).

### Confirmation

- `docs/features/` có một thư mục cho mỗi năng lực nghiệp vụ của ví trắng nhãn (chuyển tiền nội bộ, liên ngân hàng, QR, cho vay, eKYC, mở tenant và các năng lực khác), mỗi thư mục có `feature.yaml`; `docs:check` kiểm phần khai báo của chúng.
- Chặng 1 là lần đầu miền này chạy thật: luồng chuyển tiền nội bộ giữa hai người dùng của một tenant (thiết kế mục 12.2).

## Pros and Cons of the Options

### Ví điện tử trắng nhãn cho fintech

- Good, because đủ 7 mục fintech; mạnh về saga, ACID, event sourcing.
- Bad, because yếu ở web công khai tải lớn; không có tiền thật lâu hơn.

### E-commerce

- Good, because mạnh về tìm kiếm, CDN, micro frontend.
- Bad, because chỉ 2 đến 3 mục fintech; khối lượng giao diện lớn.

### Bán vé concert

- Good, because mạnh về tải đột biến.
- Bad, because miền nghiệp vụ nhỏ, khó chia đủ 9 service; cần hạ tầng đo tải đắt.

### Tenant là công ty fintech

- Good, because ví, cho vay, eKYC thuộc về tenant một cách tự nhiên.
- Bad, because phức tạp hơn mô hình tenant là merchant.

### Tenant là merchant

- Good, because đơn giản hơn.
- Bad, because ví, cho vay và eKYC sẽ gượng.

## More Information

- Thiết kế tổng mục 4.2, cùng mục 2.3, 3.1, 5, 5.1, 5.3: [design.md](../../../changes/00-overall/design.md).
- Thiết kế mục 16 không có nguồn ngoài cho quyết định này; nó dựa trên đối chiếu với danh sách yêu cầu gốc.
