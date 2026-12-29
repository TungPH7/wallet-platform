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
3. **Lần đăng nhập đầu tiên sau khi bật lát không bị quá giờ** trong hai lần thử trên lát mới. Nguyên nhân của lần quá giờ trước đây vẫn chưa biết. Kịch bản không làm nóng trước và không thử lại, nên nếu gặp lại thì nó hỏng.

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

Chạy ngày 2026-12-29 với mã của commit đầu tiên, trên lát mới, dữ liệu trống. Đường dẫn tuyệt đối đã bỏ.

### Proof IT-02

```text
$ bash scripts/slice.sh up --all                                  # thoát 0
$ mise exec -- pnpm nx e2e e2e --output-style=static              # thoát 0, lần đăng nhập đầu tiên của lát
  ✓  1 tests\login.spec.ts:6:1 › seededUserLogsInAndSeesDisplayName_IT02 (2.3s)
  1 passed (3.3s)
```

Hai lần chạy tiếp theo cũng đạt, mỗi lần dưới một giây. Trên một lát mới khác, trước đó cùng ngày, lần đầu tiên mất 4,0 giây và cũng đạt.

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

### Nhãn `@observability`

Kịch bản thử, đã xoá, gọi một cổng không có ai nghe:

```ts
test('trialNeedsObservability', { tag: '@observability' }, async ({ request }) => {
  await request.get('http://127.0.0.1:9/');
});
```

```text
$ E2E_OBSERVABILITY=off mise exec -- pnpm nx e2e e2e --output-style=static
  ✓  1 tests\login.spec.ts:6:1 › seededUserLogsInAndSeesDisplayName_IT02 (636ms)
  -  2 tests\zz-trial.spec.ts:3:1 › trialNeedsObservability @observability
  1 skipped
  1 passed (1.4s)
thoát 0

Trong báo cáo HTML, mục "Skipped", trang của kịch bản:
  skip: observability is off in this run (E2E_OBSERVABILITY=off)

$ E2E_OBSERVABILITY=on mise exec -- pnpm nx e2e e2e --output-style=static
  ✓  1 tests\login.spec.ts:6:1 › seededUserLogsInAndSeesDisplayName_IT02 (653ms)
  ✘  2 tests\zz-trial.spec.ts:3:1 › trialNeedsObservability @observability (18ms)
    Error: apiRequestContext.get: connect ECONNREFUSED 127.0.0.1:9
  1 failed
  1 passed (1.4s)
thoát 1
```

Lý do bỏ qua chỉ nằm trong báo cáo HTML; cửa sổ dòng lệnh ghi số kịch bản bị bỏ qua.

### Kịch bản có hỏng khi cần hỏng không

| Tình huống | Kết quả |
| --- | --- |
| Chưa có `fixtures/` | hỏng, thiếu module |
| Sai mật khẩu, lát thật | hỏng: tiêu đề là "Đăng nhập vào tài khoản của bạn", không có tên hiển thị |
| `E2E_OBSERVABILITY=maybe` | dừng trước kịch bản đầu tiên: `E2E_OBSERVABILITY must be one of: on, off; got "maybe"` |
| `--trace on` | hỏng: `Tracing is not allowed here: ...` |

### Mật khẩu có vào file nào không

Một script tìm mật khẩu trong mọi file dưới `.playwright/` và trong log, kể cả bên trong file nén. Trang đăng nhập giả, mật khẩu bịa:

| Lần chạy | Nơi có mật khẩu |
| --- | --- |
| Đăng nhập đạt | không |
| `signIn`: sai mật khẩu, máy chủ không trả lời, thiếu ô mật khẩu | không |
| Để so: dùng `fill` rồi kịch bản hỏng | báo cáo HTML, `error-context.md` |
| Để so: dùng `fill` với trace, không qua `test` dùng chung | thêm file trace, 4 mục bên trong |

Với lát thật, sau ba lần chạy đạt: không file nào có mật khẩu của `an`.

### Playwright trong image của `wallet-web`

| Gói mà `apps/e2e` khai | Trong image |
| --- | --- |
| `@playwright/test` | có `playwright`, `playwright-core`, `@playwright`; image lớn thêm 19 MB |
| `playwright` (đã chọn) | không có; image bằng kích thước cũ |

### Trình duyệt và ổ đĩa

- `pnpm install` không tải trình duyệt nào: không gói nào của Playwright có script cài, và thư mục trình duyệt chưa có sau khi cài gói.
- `playwright install chromium --only-shell` tải khoảng 330 MB vào thư mục trong `<tools-dir>`.
- Không tải image container mới. Ổ hệ thống luôn trên mức dừng đặt cho task này, nhưng dưới 35 GB mà thiết kế đòi khi tải image.

### `check.sh`

```text
$ bash scripts/check.sh        # thoát 0
== all checks passed
```

### Chưa kiểm

- Linux: lệnh cài trình duyệt và kịch bản chưa chạy ở đó. CI chạy kịch bản từ Task 25.
- `https`, `E2E_PORT` rỗng và lát trên K8s: chưa có môi trường để chạy.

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
