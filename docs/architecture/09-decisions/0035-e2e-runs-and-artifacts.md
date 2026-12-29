---
title: "0035. Kịch bản đầu cuối: không thử lại, không ghi trace, mật khẩu không vào báo cáo"
status: proposed
date: 2026-12-29
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm Task 16b của chặng 1 (`changes/stage-1/plan.md`), riêng việc không thử lại là quyết định của phiên điều phối; chủ dự án chấp nhận hoặc bác.

## Context and Problem Statement

Kế hoạch đã chọn Playwright cho kịch bản đầu cuối. Bảy task sau viết kịch bản trên cùng project `apps/e2e`, và CI sẽ tải báo cáo lên khi hỏng. Repo công khai, nên người ngoài có thể đọc báo cáo đó. Cần quyết: kịch bản hỏng thì có chạy lại không, và Playwright được ghi lại những gì.

## Decision Drivers

- Mật khẩu của người dùng mẫu và cookie của phiên không nằm trong báo cáo hay log.
- Lỗi lúc có lúc không phải lộ ra. Đã có một lần đăng nhập đầu tiên sau khi bật lát bị quá giờ mà chưa rõ nguyên nhân.
- Báo cáo đủ để tìm nguyên nhân khi hỏng trên CI.

## Considered Options

- Không trace; đăng nhập bằng một hàm chung không để lại mật khẩu
- Ghi trace khi hỏng, dùng `fill`, rồi xoá mật khẩu khỏi báo cáo trước khi tải lên
- Ghi trace khi hỏng và coi báo cáo là bí mật

## Decision Outcome

Chosen option: "Không trace; đăng nhập bằng một hàm chung không để lại mật khẩu", because mật khẩu không được ghi ra ngay từ đầu, nên không có bước dọn nào để quên.

Loại phương án xoá sau, vì trace là file nén chứa nhiều định dạng: sót một chỗ là lộ. Loại phương án coi báo cáo là bí mật, vì ai xem được pull request của một repo công khai thì cũng cần đọc được lý do hỏng.

### Playwright ghi mật khẩu ở đâu

Playwright không có chức năng che giá trị bí mật, và người bảo trì đã từ chối thêm. Thử ngày 2026-12-29 với phiên bản 1.66.1, một trang đăng nhập giả và một mật khẩu bịa, rồi tìm mật khẩu đó trong mọi file ghi ra, kể cả bên trong file nén:

| Cách làm | Báo cáo HTML | `error-context.md` | Trace |
| --- | --- | --- | --- |
| `fill`, kịch bản hỏng khi ô còn giá trị | **có**, trong tên của bước | **có**, trong nội dung trang | **có**, trong yêu cầu gửi đi và bản chụp trang |
| `signIn` của project: sai mật khẩu, máy chủ không trả lời, thiếu ô mật khẩu | không | không | không chạy được với trace |

Ngoài ra, khi `request` của Playwright không nối được tới máy chủ, thông báo lỗi in mọi header đã gửi, kể cả `Cookie` và `Authorization`. Thông báo này ra cả log của CI.

### Cấu hình

| Thứ | Giá trị | Lý do |
| --- | --- | --- |
| Thử lại (`retries`) | 0 | Lần thử thứ hai đạt sẽ che lỗi lúc có lúc không |
| Số kịch bản cùng lúc (`workers`) | 1 | Mọi kịch bản dùng chung số dư của một lát, và kịch bản về sau sẽ dừng cả container |
| Trace | tắt; `fixtures/test.ts` làm hỏng lần chạy có `--trace` | Bảng trên |
| Video | tắt | Ảnh và nội dung trang lúc hỏng đã đủ |
| Ảnh màn hình | chỉ khi hỏng | Ô mật khẩu trống lúc đó |
| Thông tin git (`captureGitInfo`) | tắt | Trên CI mặc định là bật, và báo cáo khi đó có tên, email của người commit |

`signIn` điền mật khẩu, gửi biểu mẫu và xoá ô trong cùng một bước. Trình duyệt chép dữ liệu của biểu mẫu trước khi `requestSubmit()` trả về, nên xoá ô không đổi gì trong yêu cầu gửi đi.

### Gói `playwright`, không phải `@playwright/test`

`@playwright/test` chỉ xuất lại `playwright/test`. Next.js khai `@playwright/test` là phụ thuộc ngang hàng tuỳ chọn. Có gói đó ở bất kỳ đâu trong workspace thì pnpm nối nó vào Next.js, và lần dựng thử cho thấy Playwright nằm trong image chạy thật của `wallet-web`. Với `playwright` thì không. Đã thử gỡ bằng `overrides` với giá trị `-`: pnpm 11.8.0 vẫn nối.

### Consequences

- Good, because báo cáo tải lên từ CI không chứa mật khẩu, và không phụ thuộc vào một bước dọn.
- Good, because một lần hỏng luôn hiện là hỏng.
- Bad, because không có trace khi hỏng: phải dựa vào ảnh, nội dung trang, thông báo lỗi và log của lát.
- Bad, because `signIn` không gõ phím như người dùng và không bấm nút của trang đăng nhập: nó gọi `requestSubmit()`. Nút hỏng thì kịch bản này không thấy.
- Bad, because luật về `fill` và header là quy ước. Không kiểm tra nào chặn một kịch bản mới làm sai.

### Confirmation

`fixtures/test.ts` từ chối trace. `retries`, `workers` và các mục còn lại nằm trong `apps/e2e/playwright.config.ts`. Kết quả các lần thử ở `changes/stage-1/units/16b-e2e-scaffold.md`.

## Pros and Cons of the Options

### Không trace, đăng nhập bằng một hàm chung

- Good, because không có gì phải dọn.
- Bad, because mất công cụ tìm lỗi tốt nhất của Playwright.

### Trace khi hỏng, rồi xoá mật khẩu

- Good, because giữ được trace.
- Bad, because phải sửa file nén, và cookie của phiên cũng phải xoá.

### Trace khi hỏng, báo cáo là bí mật

- Good, because không cần mã riêng cho đăng nhập.
- Bad, because báo cáo của repo công khai không giữ kín được.

## More Information

Đọc ngày 2026-12-29:

- Trace, video, ảnh và mặc định của chúng: <https://playwright.dev/docs/api/class-testoptions>. Trace ghi gì: <https://playwright.dev/docs/trace-viewer>.
- Không che giá trị bí mật: <https://github.com/microsoft/playwright/issues/19992>, <https://github.com/microsoft/playwright/issues/35144>.
- `retries`, `workers`, `captureGitInfo`: <https://playwright.dev/docs/api/class-testconfig>.
- Nhãn, bỏ qua kèm lý do, fixture tự động: <https://playwright.dev/docs/test-annotations>, <https://playwright.dev/docs/api/class-testinfo>, <https://playwright.dev/docs/test-fixtures>.
- Nội dung của `error-context.md`: `lib/errorContext.js` của gói `playwright` 1.66.1. Header trong thông báo lỗi: `lib/coreBundle.js` của `playwright-core` 1.66.1.
- Thống kê sử dụng: tài liệu đã đọc không nói Playwright gửi, và tìm chữ "telemetry" trong mã của hai gói trên không ra kết quả nào. Không có gì để tắt.
- Phụ thuộc ngang hàng tuỳ chọn: <https://pnpm.io/settings/peer-dependencies>; `overrides`: <https://pnpm.io/settings/dependency-resolution>.
- Phiên và cookie của ứng dụng: [0034](0034-wallet-web-auth-and-i18n-libraries.md).
