---
title: "Đơn vị 16b: Bộ E2E và kịch bản đăng nhập"
---

## Unit

- Số và tên: 16b, project kịch bản đầu cuối bằng Playwright, với kịch bản đăng nhập.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 16b.
- Nhánh: `stage-1/16b-e2e-scaffold`, tạo từ `main` ở commit `8e2764e` (merge của pull request #39).
- Commit:
  - `test: add playwright project with the login scenario`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 16b`: liên kết pull request.
  - `fix: check every e2e setting and wait for the end of the sign-in`: năm điểm của vòng soát.
  - `fix: keep refused setting values out of the error messages`: hai điểm của vòng soát lại.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/40>. Kết quả CI của commit cuối xem ở pull request #40.

## What changed and why

Một lệnh nay mở trình duyệt thật, đăng nhập vào lát như người dùng `an` và kiểm trang chào: `mise exec -- pnpm nx e2e e2e`. Task 19, 20, 21, 22, 24, 25 và 28 viết kịch bản trên project này.

- **`apps/e2e`**: cấu hình, đọc các biến `E2E_*`, `test` dùng chung, `sampleUser`, `passwordOf`, và kịch bản `seededUserLogsInAndSeesDisplayName_IT02`.
- **Nhãn `@observability`**: với `E2E_OBSERVABILITY=off`, kịch bản mang nhãn được bỏ qua kèm lý do; với `on` thì chạy, và hỏng khi không gọi được bộ quan sát.
- **`check.sh`** chỉ chạy `lint` và `typecheck` của project, không mở trình duyệt.

### Chủ dự án nên xem trước

1. **Không có trace, và không thử lại.** Playwright ghi mật khẩu vào trace và báo cáo mà không che. Lý do, phép thử và cái giá ở [0035](../../../docs/architecture/09-decisions/0035-e2e-runs-and-artifacts.md), trạng thái `proposed`.
2. **`signIn` không gõ mật khẩu như người dùng.** Nó điền, gửi và xoá ô trong một bước, nên không bấm nút của trang đăng nhập. Nút đó hỏng thì kịch bản không thấy.
3. **Lần đăng nhập đầu tiên sau khi bật lát không bị quá giờ** trong ba lần thử trên lát mới. Nguyên nhân của lần quá giờ trước đây vẫn chưa biết. Kịch bản không làm nóng trước và không thử lại, nên nếu gặp lại thì nó hỏng.

### Khác với kế hoạch

| Khác | Lý do |
| --- | --- |
| Thêm `fixtures/sign-in.ts` | Một nơi duy nhất đưa mật khẩu vào trang; kịch bản sau gọi `signIn` |
| Dùng gói `playwright`, không phải `@playwright/test` | Với `@playwright/test`, pnpm nối Playwright vào Next.js, và image của `wallet-web` có thêm Playwright (bằng chứng ở dưới) |
| `E2E_BASE_HOST` và `E2E_GATEWAY_URL` lấy tên máy mặc định từ `tenants.local.yaml` | Cùng giá trị với kế hoạch, không viết cứng tenant trong mã |
| Mã tenant là nhãn đầu tiên của tên máy | Kế hoạch không có biến cho nó; [0016](../../../docs/architecture/09-decisions/0016-tenant-by-subdomain-independent-identities.md) đặt tên máy theo dạng đó ở mọi môi trường |

`apps/e2e` không có script `test` và `coverage-check`. Trang [0028](../../../docs/architecture/09-decisions/0028-test-coverage-gate.md) áp cho gói có `src/`, tức mã của sản phẩm; ở đây chỉ có mã của test, và nó được kiểm bằng chính lần chạy kịch bản. Không kiểm tra nào phải nới.

`check-no-hardcoded-values.sh` không quét phần tenant và người dùng ở `apps/e2e`, vì project không có `src/`. Kịch bản vẫn theo luật: tenant, tên hiển thị và số ví lấy từ file. Chỉ tên đăng nhập `an` được viết trong kịch bản, như kế hoạch nêu.

## Evidence

Mọi lần chạy đều vào ngày 2026-12-29. Đường dẫn tuyệt đối đã bỏ.

Mục không ghi gì thêm thì chạy trên cùng một lát, bật mới với dữ liệu trống, và với mã kịch bản (`fixtures/`, `tests/`, `playwright.config.ts`) của commit `4926565`. Mục dùng mã khác hoặc không dùng lát thì ghi rõ. Sau `4926565`, mã chỉ đổi câu chữ của thông báo lỗi trong `settings.ts`, nên các lần chạy trên lát không làm lại.

### Proof IT-02

```text
$ bash scripts/slice.sh up --all                                  # thoát 0
$ mise exec -- pnpm nx e2e e2e --output-style=static              # thoát 0, lần đăng nhập đầu tiên của lát
  ✓  1 tests\login.spec.ts:6:1 › seededUserLogsInAndSeesDisplayName_IT02 (1.8s)
  1 passed (2.8s)
```

Hai lần chạy tiếp theo cũng đạt, mỗi lần dưới một giây. Trên hai lát mới trước đó, với mã trước commit `224aaee`, lần đầu tiên mất 4,0 và 2,3 giây và cũng đạt.

Kết quả: đạt

### Cookie `Secure` trên `http://alpha.localhost`

Một kịch bản thử, đã xoá, in ra:

```text
browser chromium 161.0.8219.4 http://alpha.localhost:<WALLET_WEB_PORT>
cookie __Host-Http-wallet-session alpha.localhost secure=true httpOnly=true sameSite=Lax
after reload: Xin chào, Nguyễn An
without the session cookie: Chào mừng bạn đến với ví
```

Trình duyệt của Playwright lưu cookie `Secure` và gửi nó lại. Xoá cookie thì trang trở lại chưa đăng nhập, nên kịch bản đăng nhập chỉ đạt khi cookie dùng được.

### Mở trang khác ngay sau `signIn`

Trước vòng soát, `signIn` trả về khi phiên chưa có, và `page.goto('/')` ngay sau đó cho trang chưa đăng nhập (vòng soát gặp 3 trên 3 lần, với mã của `224aaee`). Kịch bản thử, đã xoá, với mã đã sửa:

```text
await signIn(page, settings.tenantId, 'an');
await page.goto('/');

Xin chào, Nguyễn An
  ✓  gotoRightAfterSignIn-1 (646ms)
Xin chào, Nguyễn An
  ✓  gotoRightAfterSignIn-2 (571ms)
Xin chào, Nguyễn An
  ✓  gotoRightAfterSignIn-3 (530ms)
```

### Nhãn `@observability`

Kịch bản thử, đã xoá, gọi một cổng không có ai nghe:

```ts
test('trialNeedsObservability', { tag: '@observability' }, async ({ request }) => {
  await request.get('http://127.0.0.1:9/');
});
```

```text
$ E2E_OBSERVABILITY=off mise exec -- pnpm nx e2e e2e --output-style=static
  ✓  1 tests\login.spec.ts:6:1 › seededUserLogsInAndSeesDisplayName_IT02 (755ms)
  -  2 tests\zz-trial.spec.ts:3:1 › trialNeedsObservability @observability
  1 skipped
  1 passed (1.5s)
thoát 0

Trong báo cáo HTML, mục "Skipped", trang của kịch bản:
  skip: observability is off in this run (E2E_OBSERVABILITY=off)

$ E2E_OBSERVABILITY=on mise exec -- pnpm nx e2e e2e --output-style=static
  ✓  1 tests\login.spec.ts:6:1 › seededUserLogsInAndSeesDisplayName_IT02 (601ms)
  ✘  2 tests\zz-trial.spec.ts:3:1 › trialNeedsObservability @observability (15ms)
    Error: apiRequestContext.get: connect ECONNREFUSED 127.0.0.1:9
  1 failed
  1 passed (1.3s)
thoát 1
```

Lý do bỏ qua chỉ nằm trong báo cáo HTML; cửa sổ dòng lệnh ghi số kịch bản bị bỏ qua.

### Kịch bản có hỏng khi cần hỏng không

| Tình huống | Kết quả |
| --- | --- |
| Chưa có `fixtures/` (trước commit `224aaee`, không dùng lát) | hỏng, thiếu module |
| Sai mật khẩu | hỏng sau 5 giây: `an of alpha must be signed in after the login form was sent`; `error-context.md` có dòng "Tên người dùng hoặc mật khẩu không hợp lệ" của Keycloak, và ô mật khẩu trống |
| `--trace on` (mã của `224aaee`, trang đăng nhập giả, không dùng lát) | hỏng: `Tracing is not allowed here: ...` |

### Giá trị sai dừng trước kịch bản đầu tiên

Chạy với mã sau vòng soát lại, không dùng lát. Mỗi dòng là một lần chạy `playwright test` với một biến sai. Lần nào cũng thoát 1, và không in dòng `Running ... tests`. Mật khẩu trong hai dòng đầu là bịa:

```text
E2E_GATEWAY_URL=http://user:invented-pw-7391@gateway.example
                                            Error: E2E_GATEWAY_URL must be http(s)://<host>[:<port>]
E2E_BASE_HOST=user:invented-pw-7391@alpha.example
                                            Error: E2E_BASE_HOST must be a host name
E2E_SCHEME=ftp-7391                         Error: E2E_SCHEME must be one of: http, https
E2E_BASE_HOST='alpha localhost'             Error: E2E_BASE_HOST must be a host name
E2E_BASE_HOST=alpha:80                      Error: E2E_BASE_HOST must be a host name
E2E_PORT=99999                              Error: E2E_PORT must be a port number or empty
E2E_GATEWAY_URL=nonsense                    Error: E2E_GATEWAY_URL must be http(s)://<host>[:<port>]
E2E_CREDENTIALS_FILE=does/not/exist.env     Error: E2E_CREDENTIALS_FILE: cannot read the file "does/not/exist.env"; "slice.sh up" writes the one of the local slice
E2E_OBSERVABILITY=maybe                     Error: E2E_OBSERVABILITY must be one of: on, off
```

Đã tìm giá trị sai trong toàn bộ đầu ra và trong `.playwright/` của từng lần chạy: chỉ đường dẫn của file mật khẩu được in, và chỉ trong dòng lỗi ở trên.

`lint` và `typecheck` không đọc các biến này: cả hai thoát 0 với `E2E_CREDENTIALS_FILE=does/not/exist.env`, cũng với mã này.

### Luật import

Chạy với `eslint.config.mjs` của commit `4926565`, không dùng lát. Hai file thử, đã xoá, một trong `tests/` và một trong `fixtures/`. `lint` thoát 1:

```text
fixtures/zz-lint-trial.ts
  1:1  error  '@playwright/test' import is restricted from being used. Use playwright/test: ...
tests/zz-lint-trial.spec.ts
  1:1  error  'playwright/test' import is restricted from being used. Import test and expect from ../fixtures/test: ...
  2:1  error  '@playwright/test' import is restricted from being used. Use playwright/test: ...
```

Dòng `import type { Page } from 'playwright/test'` trong cùng file không bị báo.

### Mật khẩu có vào file nào không

Một script tìm mật khẩu trong mọi file dưới `.playwright/` và trong log, kể cả bên trong file nén. Hai bảng dưới dùng trang đăng nhập giả và mật khẩu bịa, không dùng lát. Bảng này chạy với mã của `224aaee`:

| Lần chạy | Nơi có mật khẩu |
| --- | --- |
| Đăng nhập đạt | không |
| `signIn`: sai mật khẩu, máy chủ không trả lời, thiếu ô mật khẩu | không |
| Để so: dùng `fill` rồi kịch bản hỏng, 4 kịch bản | báo cáo HTML ở cả bốn; `error-context.md` ở một, kịch bản kiểm `body` |
| Để so: dùng `fill` với trace, không qua `test` dùng chung | thêm file trace, 4 mục bên trong |

Bảng trên chưa chứng minh việc xoá ô mật khẩu có tác dụng: bỏ dòng `input.value = ''` thì `signIn` vẫn không để lại gì ở các trường hợp đó. Trường hợp phân biệt được là máy chủ trả 204, khi trang đăng nhập còn nguyên. Chạy với mã của `4926565` và một bản chép của `sign-in.ts` bỏ dòng đó:

| Đăng nhập | `signIn` như đã viết | Bỏ dòng xoá ô |
| --- | --- | --- |
| Máy chủ trả 204, `signIn` hỏng | không có | **có** trong `error-context.md` |
| Máy chủ trả 204, rồi một phép kiểm trên `body` hỏng | không có | **có** trong `error-context.md` |
| Máy chủ không trả lời | không có | không có |
| Sai mật khẩu | không có | không có |

Cùng lần chạy đó cho biết `error-context.md` chụp phần nào của trang trong từng trường hợp; bảng ở [0035](../../../docs/architecture/09-decisions/0035-e2e-runs-and-artifacts.md).

Trên lát, sau ba lần chạy đạt với mã của `4926565`: không file nào có mật khẩu của `an`.

### Playwright trong image của `wallet-web`

Trước commit `224aaee`: xem hai image mà `slice.sh up --all` dựng trước và sau khi đổi gói. Từ `224aaee` tới nay `pnpm-lock.yaml` không đổi.

| Gói mà `apps/e2e` khai | Trong image |
| --- | --- |
| `@playwright/test` | có `playwright`, `playwright-core`, `@playwright`; image lớn thêm 19 MB |
| `playwright` (đã chọn) | không có; image bằng kích thước cũ |

### Trình duyệt và ổ đĩa

Hai mục đầu làm trước commit `224aaee`, không dùng lát, khi project còn khai `@playwright/test`. Mục cuối tính cho mọi lần chạy.

- `pnpm install` không tải trình duyệt nào: không gói nào của Playwright có script cài, và thư mục trình duyệt chưa có sau khi cài gói.
- `playwright install chromium --only-shell` tải khoảng 330 MB vào thư mục trong `<tools-dir>`.
- Không tải image container mới. Ổ hệ thống luôn trên mức dừng đặt cho task này, nhưng dưới 35 GB mà thiết kế đòi khi tải image.

### `check.sh`

Từ `4926565`, chạy trước mỗi commit, trên đúng nội dung của commit đó; không dùng lát.

```text
$ bash scripts/check.sh        # thoát 0
== all checks passed
```

### Chưa kiểm

- Linux: lệnh cài trình duyệt và kịch bản chưa chạy ở đó. CI chạy kịch bản từ Task 25.
- `https`, `E2E_PORT` rỗng và lát trên K8s: chưa có môi trường để chạy.

## Sửa sau vòng soát

| Vòng soát thấy | Đã sửa |
| --- | --- |
| README nói giá trị sai nào cũng dừng trước kịch bản đầu tiên, nhưng `E2E_GATEWAY_URL` và `E2E_CREDENTIALS_FILE` không được kiểm | `settings.ts` kiểm cả hai; README nêu điều gì chỉ lộ ra trong kịch bản |
| README và 0035 nói `error-context.md` luôn có cả trang | Ghi rõ từng trường hợp; viết lại lý do không quay video |
| Phép thử không chứng minh việc xoá ô mật khẩu | Thêm trường hợp máy chủ trả 204 |
| `signIn` trả về trước khi có phiên | `signIn` chờ ứng dụng hiện nút "Đăng xuất" |
| Không gì chặn kịch bản import `test` gốc, hay `@playwright/test` quay lại | Luật ESLint; 0035 nêu điều luật không thấy |

Vòng soát lại thấy thêm hai điểm:

| Vòng soát lại thấy | Đã sửa |
| --- | --- |
| Bản ghi nói mọi bằng chứng không đánh dấu đều chạy trên lát, với mã sau vòng soát; vài mục không như vậy | Mỗi mục có câu chung đúng với nó, hoặc ghi riêng mã đã dùng và có dùng lát không |
| `E2E_GATEWAY_URL` kèm mật khẩu bị từ chối, nhưng lỗi in cả địa chỉ, nên mật khẩu vào log của CI | Lỗi của `settings.ts` không in giá trị bị từ chối, trừ đường dẫn của file mật khẩu |

## Docs touched

- `docs/architecture/09-decisions/0035-e2e-runs-and-artifacts.md`: trang mới.
- `docs/how-to/setup-machine.md`: cài trình duyệt vào ổ không phải ổ hệ thống.
- `docs/how-to/run-the-slice.md`: chạy kịch bản trên lát.
- `apps/e2e/README.md`: biến, luật khi viết kịch bản, điều không được tải lên từ CI.
- `CLAUDE.md`: lệnh và bản đồ thư mục.

Trang kiến thức `testing/e2e-testing-playwright` thuộc Task 19.

Nguồn đã tra nằm ở cuối trang 0035 và cuối `setup-machine.md`.

## Self-check questions

1. Kịch bản đăng nhập chứng minh cookie `Secure` dùng được bằng cách nào, dù nó không đọc cookie?
2. Thử lại một lần khi hỏng làm CI bớt đỏ. Nó che mất điều gì?
3. Trace của Playwright chứa mật khẩu ở những chỗ nào? Vì sao thay `fill` bằng cách khác vẫn chưa đủ?
4. Vì sao `workers` là 1, dù kịch bản chạy song song thì nhanh hơn?
5. Vì sao kịch bản cần bộ quan sát phải hỏng khi `E2E_OBSERVABILITY=on` mà không gọi được nó, thay vì tự bỏ qua?
6. Một phụ thuộc chỉ dùng cho test vào được image chạy thật bằng đường nào, và làm sao nhận ra?

## Owner result

Chưa có.

## Review hours

Chưa có.
