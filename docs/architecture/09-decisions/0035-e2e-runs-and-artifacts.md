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
| `fill`, kịch bản hỏng khi ô còn giá trị | **có**, trong tên của bước | **có**, khi ô nằm trong phần được chụp | **có**, trong yêu cầu gửi đi và bản chụp trang |
| `signIn` của project: sai mật khẩu, máy chủ không trả lời, máy chủ trả 204 nên trang đăng nhập còn nguyên, thiếu ô mật khẩu | không | không | không chạy được với trace |

`error-context.md` không phải lúc nào cũng có cả trang. Theo mã của bản 1.66.1 và các lần thử:

| Kịch bản hỏng ở | Phần được chụp | Có mật khẩu khi dùng `fill` |
| --- | --- | --- |
| `expect(locator)`, phần tử có trên trang nhưng sai | chỉ phần tử đó | chỉ khi ô nằm trong phần tử, ví dụ `body` |
| `expect(locator)` mà không tìm thấy phần tử, và `expect(page)` | cả trang | có |
| Thao tác quá giờ, kịch bản quá giờ, `expect` trên một giá trị thường | cả trang | có |
| Trang đang chờ máy chủ trả lời | không có gì | không |

Ngoài ra, khi `request` của Playwright không nối được tới máy chủ, thông báo lỗi in mọi header đã gửi, kể cả `Cookie` và `Authorization`. Thông báo này ra cả log của CI.

### Cấu hình

| Thứ | Giá trị | Lý do |
| --- | --- | --- |
| Thử lại (`retries`) | 0 | Lần thử thứ hai đạt sẽ che lỗi lúc có lúc không |
| Số kịch bản cùng lúc (`workers`) | 1 | Mọi kịch bản dùng chung số dư của một lát, và kịch bản về sau sẽ dừng cả container |
| Trace | tắt; `fixtures/test.ts` làm hỏng lần chạy có `--trace` | Bảng trên |
| Video | tắt | Khi hỏng đã có thông báo lỗi, và thường có ảnh cùng nội dung trang (bảng trên). Trường hợp thiếu cả hai là máy chủ không trả lời; khi đó video cũng chỉ cho thấy trang đứng yên. Chưa thử xem video có để lộ gì không |
| Ảnh màn hình | chỉ khi hỏng | Ô mật khẩu trống lúc đó |
| Thông tin git (`captureGitInfo`) | tắt | Trên CI mặc định là bật, và báo cáo khi đó có tên, email của người commit |

`signIn` điền mật khẩu, gửi biểu mẫu và xoá ô trong cùng một bước, rồi chờ ứng dụng hiện nút "Đăng xuất". Trình duyệt chép dữ liệu của biểu mẫu trước khi `requestSubmit()` trả về, nên xoá ô không đổi gì trong yêu cầu gửi đi.

### Gói `playwright`, không phải `@playwright/test`

`@playwright/test` chỉ xuất lại `playwright/test`. Next.js khai `@playwright/test` là phụ thuộc ngang hàng tuỳ chọn. Có gói đó ở bất kỳ đâu trong workspace thì pnpm nối nó vào Next.js, và lần dựng thử cho thấy Playwright nằm trong image chạy thật của `wallet-web`. Với `playwright` thì không. Đã thử gỡ bằng `overrides` với giá trị `-`: pnpm 11.8.0 vẫn nối.

### Consequences

- Good, because báo cáo tải lên từ CI không chứa mật khẩu, và không phụ thuộc vào một bước dọn.
- Good, because một lần hỏng luôn hiện là hỏng.
- Bad, because không có trace khi hỏng. Người tìm lỗi có thông báo lỗi, ảnh màn hình, và nội dung trang; phần sau có thể chỉ là một phần tử. Máy chủ không trả lời thì không có ảnh lẫn nội dung trang, chỉ còn thông báo lỗi và log của lát.
- Bad, because `signIn` không gõ phím như người dùng và không bấm nút của trang đăng nhập: nó gọi `requestSubmit()`. Nút hỏng thì kịch bản này không thấy.
- Bad, because luật về `fill` và header là quy ước. Không kiểm tra nào chặn một kịch bản mới làm sai.
- Bad, because luật của ESLint chỉ thấy câu `import` và `export ... from`. Nó không thấy: gói `@playwright/test` được thêm vào một `package.json` mà không ai import; `import()` và `require()`; mã ngoài `apps/e2e`; một fixture xuất lại `test` gốc; và dòng tắt luật bằng comment.

### Confirmation

`fixtures/test.ts` từ chối trace. `apps/e2e/eslint.config.mjs`, chạy trong `check.sh`, từ chối `@playwright/test` ở mọi file của project, và từ chối `playwright/test` trong `tests/` trừ `import type`. `retries`, `workers` và các mục còn lại nằm trong `apps/e2e/playwright.config.ts`. Kết quả các lần thử ở `changes/stage-1/units/16b-e2e-scaffold.md`.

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
- Nội dung của `error-context.md`: `lib/errorContext.js`, và `_takePageSnapshot`, `didFinishTest` trong `lib/index.js` của gói `playwright` 1.66.1. Header trong thông báo lỗi: `lib/coreBundle.js` của `playwright-core` 1.66.1.
- Thống kê sử dụng: tài liệu đã đọc không nói Playwright gửi, và tìm chữ "telemetry" trong mã của hai gói trên không ra kết quả nào. Không có gì để tắt.
- Phụ thuộc ngang hàng tuỳ chọn: <https://pnpm.io/settings/peer-dependencies>; `overrides`: <https://pnpm.io/settings/dependency-resolution>.
- Luật `no-restricted-imports` với `allowTypeImports`: <https://eslint.org/docs/latest/rules/no-restricted-imports>; từ ESLint 9.37 luật này hiểu `import type`: <https://typescript-eslint.io/rules/no-restricted-imports/>.
- Phiên và cookie của ứng dụng: [0034](0034-wallet-web-auth-and-i18n-libraries.md).
