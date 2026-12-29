# @wallet-platform/platform-support

Phần chung của các service và ứng dụng TypeScript:

- `loadTenants`, `tenantByHost`, `tenantByIssuer`: đọc file tenant và tìm một tenant.
- `statusOf`, `messageFor`: mã trạng thái và câu chữ của một mã lỗi, lấy từ `contracts/errors/error-codes.yaml`. Script `build` đổi file đó thành JSON trong `dist/`, và thư viện nhập nó như một module để công cụ đóng gói (Next.js) mang nó theo.
- `preferredLocale`: chọn `vi` hoặc `en` theo header `Accept-Language`.

Thư viện Java tương ứng là `libs/java/platform-support`.

## Chọn ngôn ngữ: chỗ còn khác bản Java

Mục đích là hai bản chọn giống nhau. Ba kiểu header hiếm được biết là còn khác:

- **Trọng số viết theo kiểu số khác của Java**, như `en;q=5e-1`, `en;q=0.5f`, `en;q=+0.5`. Ở đây header bị coi là sai dạng và ra tiếng Việt; Java đọc được số và ra tiếng Anh.
- **Tên header lặp lại trong giá trị**, như `Accept-Language: en`. Ở đây là sai dạng; Java bỏ qua phần tên.
- **Header vừa từ chối vừa đòi một ngôn ngữ**, như `en;q=0,en`. Ở đây ra tiếng Anh; Java ra tiếng Việt.

Chỉ ngôn ngữ của câu lỗi bị ảnh hưởng, còn mã lỗi thì không.
