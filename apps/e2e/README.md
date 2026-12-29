# e2e

Kịch bản đầu cuối, viết bằng Playwright: mở trình duyệt thật và dùng ứng dụng ví như một người dùng, trên một lát đang chạy. Hiện có một kịch bản, đăng nhập.

Đây là môi trường thử nghiệm: không có tiền thật và không có dữ liệu cá nhân thật.

## Chạy

1. Cài trình duyệt một lần: [Cài máy](../../docs/how-to/setup-machine.md#5-cài-trình-duyệt-cho-kịch-bản-đầu-cuối).
2. Bật lát: `bash scripts/slice.sh up --all`.
3. Chạy mọi kịch bản:

```bash
mise exec -- pnpm nx e2e e2e
```

Lệnh thoát khác 0 khi một kịch bản hỏng. `check.sh` chỉ chạy `lint` và `typecheck` của project này, nên nó không cần trình duyệt hay lát.

Thêm `--output-style=static` để thấy từng kịch bản trong cửa sổ dòng lệnh. Báo cáo nằm ở `.playwright/report/`:

```bash
mise exec -- pnpm --filter e2e exec playwright show-report .playwright/report
```

## Mã nằm ở đâu

| File                      | Việc                                                                                         |
| ------------------------- | -------------------------------------------------------------------------------------------- |
| `playwright.config.ts`    | Cấu hình: một kịch bản mỗi lúc, không thử lại, nơi ghi báo cáo                               |
| `fixtures/test.ts`        | `test` và `expect` cho mọi kịch bản; xử lý nhãn `@observability`; từ chối chạy khi bật trace |
| `fixtures/sign-in.ts`     | `signIn(page, tenantId, username)`                                                           |
| `fixtures/credentials.ts` | `sampleUser(tenantId, username)`: tên hiển thị, số ví; `passwordOf(tenantId, username)`      |
| `fixtures/settings.ts`    | Đọc các biến `E2E_*`                                                                         |
| `tests/`                  | Kịch bản                                                                                     |

## Khi viết thêm kịch bản

- **Import `test` và `expect` từ `fixtures/test.ts`**, không từ `playwright/test`. Thiếu nó thì nhãn không có tác dụng và trace không bị chặn. `lint` bắt lỗi này trong `tests/`; `import type` từ `playwright/test` thì được.
- **Đăng nhập bằng `signIn`.** Nó chỉ trả về khi ứng dụng đã hiện nút "Đăng xuất", nên ngay sau đó mở trang nào cũng được. Không đăng nhập được thì nó làm hỏng kịch bản sau giới hạn chờ của `expect`, 5 giây.
- **Đừng đưa kết quả của `passwordOf`** cho `fill`, `expect` hay tên của một bước (mục dưới).
- **Tenant lấy từ `settings.tenantId`**, số ví và tên hiển thị lấy từ `sampleUser`. Không viết cứng chúng.
- **Kịch bản cần bộ quan sát** mang nhãn `@observability`:

  ```ts
  test('traceReachesTempo', { tag: '@observability' }, async ({ page }) => {});
  ```

  Với `E2E_OBSERVABILITY=off`, nó được ghi là "skipped", kèm lý do `observability is off in this run (E2E_OBSERVABILITY=off)`. Với `on`, nó chạy, và hỏng khi không gọi được bộ quan sát.

- **Không thử lại.** Kịch bản lúc đạt lúc hỏng thì tìm nguyên nhân.
- **Tên test có số tiêu chí của PRD**, dạng `_IT02`.

## Mật khẩu không được vào báo cáo

Playwright không che giá trị bí mật. Đã thử với một mật khẩu bịa, phiên bản 1.66.1:

| Nơi ghi                                                                     | Có mật khẩu khi                                                                      |
| --------------------------------------------------------------------------- | ------------------------------------------------------------------------------------ |
| Báo cáo HTML                                                                | dùng `fill`: tên của bước chứa giá trị                                               |
| `error-context.md`, ghi khi kịch bản hỏng (cũng nằm trong báo cáo)          | ô mật khẩu còn giá trị và nằm trong phần được chụp (bảng dưới)                       |
| Trace                                                                       | mọi lần đăng nhập: nội dung yêu cầu gửi đi chứa mật khẩu. Trace cũng ghi mọi cookie  |
| Log và báo cáo, khi `request` hay `page.request` không nối được tới máy chủ | header gửi đi có bí mật: Playwright in mọi header, kể cả `Cookie` và `Authorization` |

`error-context.md` chụp nội dung trang dưới dạng chữ. Chụp bao nhiêu thì tuỳ kịch bản hỏng ở đâu:

| Hỏng ở                                                               | Phần được chụp                             |
| -------------------------------------------------------------------- | ------------------------------------------ |
| `expect(locator)`, phần tử có trên trang nhưng sai                   | chỉ phần tử đó                             |
| `expect(locator)` mà không tìm thấy phần tử, và `expect(page)`       | cả trang                                   |
| Thao tác quá giờ, kịch bản quá giờ, `expect` trên một giá trị thường | cả trang                                   |
| Trang đang chờ máy chủ trả lời                                       | không có gì, và cũng không có ảnh màn hình |

Vì vậy:

- `signIn` điền, gửi rồi xoá ô mật khẩu trong một bước. Mật khẩu không vào tên bước, và không còn trên trang khi kịch bản hỏng.
- Trace tắt, và `fixtures/test.ts` làm hỏng lần chạy có `--trace`.
- Video tắt. Ảnh màn hình chỉ chụp khi hỏng. `signIn` hỏng vì sai mật khẩu thì có cả ảnh lẫn nội dung cả trang; hỏng vì máy chủ không trả lời thì chỉ có thông báo lỗi, và phải đọc log của lát.

Mọi thứ Playwright ghi ra nằm trong `.playwright/`, git bỏ qua. Khi tải báo cáo của CI lên:

- chỉ tải `.playwright/report/`;
- không tải trace, file `storageState` (chứa cookie của phiên), file mật khẩu;
- không ghi mật khẩu, token hay cookie bằng `console.log` hoặc `testInfo.attach`.

Kịch bản gọi thẳng một địa chỉ với cookie hay `Authorization` thì bắt lỗi của lời gọi và ném một lỗi khác, không kèm thông báo gốc.

## Gói npm

Project khai `playwright` và import từ `playwright/test`, không dùng `@playwright/test`. Hai gói chạy cùng một mã. Next.js nhận `@playwright/test` làm phụ thuộc tuỳ chọn, nên khi gói đó có trong workspace thì pnpm đưa cả Playwright vào image của `wallet-web`. `lint` từ chối mọi `import` từ `@playwright/test`.

## Biến

| Biến                   | Mặc định                                          | Nội dung                                                                |
| ---------------------- | ------------------------------------------------- | ----------------------------------------------------------------------- |
| `E2E_SCHEME`           | `http`                                            | `http` hoặc `https`                                                     |
| `E2E_BASE_HOST`        | tên máy trong `deploy/tenants/tenants.local.yaml` | Tên máy của tenant. Nhãn đầu tiên là mã tenant                          |
| `E2E_PORT`             | `WALLET_WEB_PORT` của `deploy/versions.env`       | Cổng của ứng dụng ví. Chuỗi rỗng là cổng mặc định của scheme            |
| `E2E_GATEWAY_URL`      | tên máy như trên, cổng `API_GATEWAY_PORT`         | Địa chỉ công khai của cổng API. Đổi `E2E_BASE_HOST` thì đặt cả biến này |
| `E2E_CREDENTIALS_FILE` | `deploy/compose/.env.local`                       | File mật khẩu. Đường dẫn tương đối tính từ thư mục gốc của repo         |
| `E2E_OBSERVABILITY`    | `on`                                              | `off` khi môi trường không có bộ quan sát                               |

Giá trị sai khuôn dạng, hoặc file mật khẩu không đọc được, thì lần chạy dừng trước kịch bản đầu tiên. Thông báo lỗi nêu tên biến và khuôn dạng đúng, không in giá trị đã đặt, vì một địa chỉ có thể kèm mật khẩu. Riêng đường dẫn của file mật khẩu được in. Hai trường hợp chỉ lộ ra trong kịch bản:

- giá trị đúng khuôn dạng nhưng không có gì ở địa chỉ đó: lỗi nối mạng, nêu địa chỉ;
- file mật khẩu đọc được nhưng thiếu mật khẩu của người dùng: lỗi nêu tên file và tên mật khẩu còn thiếu.
