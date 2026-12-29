---
title: "Cài máy để chạy kiểm tra"
---

Trang này hướng dẫn cài một máy mới (Windows 10 với Git Bash, hoặc Linux) để chạy `bash scripts/check.sh`. Mọi công cụ của dự án (Node, pnpm, Java, Maven, gitleaks, lychee) trừ Docker do mise cài theo đúng phiên bản trong `mise.toml` và `mise.lock`; không dùng bản đã cài sẵn trên máy.

## 1. Cài mise

Windows, trong PowerShell hoặc cmd:

```text
winget install --id jdx.mise --exact
```

Linux:

```bash
curl -fsSL https://mise.run | sh
```

Mở lại cửa sổ dòng lệnh, rồi kiểm tra bằng `mise --version`.

## 2. Đặt nơi lưu công cụ ở ổ không phải ổ hệ thống (chỉ Windows)

Mặc định trên Windows, mise cài công cụ vào `%LOCALAPPDATA%\mise` và để bộ nhớ đệm tải về ở `%TEMP%\mise`, cả hai đều trên ổ hệ thống. Hai biến môi trường `MISE_DATA_DIR` và `MISE_CACHE_DIR` chuyển chúng sang ổ khác.

Chọn một thư mục công cụ trên ổ không phải ổ hệ thống, viết theo kiểu Windows (ký tự ổ, dấu hai chấm, rồi các thư mục cách nhau bằng dấu gạch ngược), và tạo thư mục đó trước nếu nó chưa có. Các lệnh dưới gọi thư mục đó là `<tools-dir>`. Thay `<tools-dir>` bằng đường dẫn đã chọn (giữ dấu ngoặc kép, bỏ dấu ngoặc nhọn), rồi chạy một lần trong PowerShell hoặc cmd:

```text
setx MISE_DATA_DIR "<tools-dir>\mise"
setx MISE_CACHE_DIR "<tools-dir>\mise-cache"
```

`setx` ghi biến vào tài khoản người dùng, nhưng chỉ cửa sổ mở sau đó mới thấy biến mới. Đóng mọi cửa sổ Git Bash rồi mở lại. Terminal trong VS Code nhận biến từ VS Code, nên phải đóng hẳn VS Code rồi mở lại.

Kiểm tra trong Git Bash:

```bash
mise doctor
```

Ở phần `dirs`, dòng `data` phải là `<tools-dir>\mise` và dòng `cache` phải là `<tools-dir>\mise-cache`, với `<tools-dir>` là thư mục đã chọn ở trên.

## 3. Chạy kiểm tra

Bước `c4` của `check.sh` chạy Structurizr trong Docker, nên Docker phải đang chạy: Docker Desktop trên Windows, Docker Engine trên Linux. Docker không do mise cài. Lần chạy đầu, bước này tải image Structurizr ghim trong `scripts/c4.sh`; trên máy phát triển `docker image ls` báo image chiếm 550 MB (đo ngày 2026-12-12). Thiếu Docker thì bước này báo lỗi và dừng, không bỏ qua; xem [Chạy kiểm tra và đọc lỗi](run-checks.md#sơ-đồ-c4).

Ở thư mục gốc của repo:

```bash
bash scripts/check.sh
```

Lần chạy đầu, `mise install --locked` tải đủ các công cụ theo `mise.lock` (khoảng 1,2 GB tính cả bộ nhớ đệm), rồi pnpm cài các gói trong `pnpm-lock.yaml`. Lệnh thoát mã 0 và in dòng `== all checks passed` khi mọi kiểm tra đều qua.

Cache task của Nx nằm trong repo, ở `.nx/cache` (git bỏ qua cả thư mục `.nx/`), vì `nx.json` đặt `cacheDirectory`; mặc định của Nx là một thư mục trong thư mục người dùng, dùng chung cho mọi bản checkout. Mỗi bản clone vì thế có cache riêng, và bản clone mới chạy lạnh thật. Muốn xoá cache thì xoá `.nx/cache`. Nx cũng được đặt để không gọi Nx Cloud và không hỏi về việc thu thập số liệu dùng; lý do ở [0009](../architecture/09-decisions/0009-monorepo-tooling-nx.md).

Khi chạy `mise install` hoặc `mise exec`, mise tự tin cậy file `mise.toml` của repo. Lệnh khác của mise, như `mise use`, có thể báo file chưa được tin cậy; khi đó chạy `mise trust` một lần ở thư mục gốc.

## 4. Cài móc git

`pnpm install` lần đầu tự cài móc git qua gói lefthook. Muốn cài lại thì chạy:

```bash
mise exec -- pnpm exec lefthook install
```

Móc `commit-msg` chạy commitlint để buộc tiêu đề commit theo Conventional Commits. Móc `pre-commit` chạy `scripts/check-public-safety.sh` và gitleaks quét phần đã stage.

File móc do lefthook sinh ra gọi chương trình `lefthook` đầu tiên tìm thấy trên PATH, và chỉ dùng bản trong `node_modules` khi PATH không có. Kiểm tra bằng `command -v lefthook`. Nếu lệnh in ra một đường dẫn ngoài repo, móc đang chạy bản lefthook đó chứ không phải bản ghim trong `package.json`. Khi đó gỡ bản ngoài, hoặc đặt biến `LEFTHOOK_BIN` trỏ tới bản trong `node_modules`, vì file móc kiểm tra biến này trước tiên.

## 5. Cài trình duyệt cho kịch bản đầu cuối

Chỉ cần khi chạy [kịch bản đầu cuối](run-the-slice.md#chạy-kịch-bản-đầu-cuối). `check.sh` không dùng trình duyệt, và `pnpm install` không tải trình duyệt nào.

Mặc định trên Windows, Playwright để trình duyệt trong thư mục người dùng, tức trên ổ hệ thống. Biến `PLAYWRIGHT_BROWSERS_PATH` chuyển chúng sang ổ khác. Với `<tools-dir>` như ở mục 2, chạy một lần trong PowerShell hoặc cmd:

```text
setx PLAYWRIGHT_BROWSERS_PATH "<tools-dir>\playwright-browsers"
```

Mở lại cửa sổ dòng lệnh, rồi ở thư mục gốc của repo:

```bash
mise exec -- pnpm --filter e2e exec playwright install chromium --only-shell
```

Lệnh in thư mục đã tải vào; thư mục đó phải nằm trong `<tools-dir>`. Trình duyệt chiếm khoảng 330 MB. Biến này phải có cả khi chạy kịch bản: thiếu nó thì Playwright tìm ở nơi mặc định và báo chưa có trình duyệt.

Mỗi phiên bản Playwright cần đúng bản trình duyệt của nó. Phiên bản trong `apps/e2e/package.json` đổi thì chạy lại lệnh cài.

Trên Linux, thêm `--with-deps` để cài cả thư viện hệ thống mà trình duyệt cần. Chưa thử trên Linux.

## 6. Lần chạy thành công gần nhất

| Ngày | Máy | Kết quả |
| --- | --- | --- |
| 2026-12-11 | Windows 10 với Git Bash | `bash scripts/check.sh` thoát mã 0 |
| 2026-12-29 | Windows 10 với Git Bash | Cài trình duyệt của Playwright 1.66.1 vào `<tools-dir>`, rồi chạy được kịch bản đăng nhập |

## Nguồn

- Cài mise, lệnh winget và `mise.run`: <https://mise.jdx.dev/installing-mise.html>.
- Thư mục của mise và biến `MISE_DATA_DIR`, `MISE_CACHE_DIR`, giá trị mặc định trên Windows: <https://mise.en.dev/directories.html>.
- `setx` chỉ có tác dụng với cửa sổ mở sau: <https://learn.microsoft.com/en-us/windows-server/administration/windows-commands/setx>, mục Remarks.
- mise tự tin cậy cấu hình khi chạy `mise install` và `mise exec`: `mise trust --help`, đọc ngày 2026-12-11.
- `cacheDirectory` của `nx.json` và vị trí mặc định của cache: <https://nx.dev/docs/reference/nx-json>, đọc ngày 2026-12-12.
- Nơi lưu trình duyệt, `PLAYWRIGHT_BROWSERS_PATH`, `--only-shell`, `--with-deps`: <https://playwright.dev/docs/browsers> và `playwright install --help`, đọc ngày 2026-12-29.
- Thứ tự tìm lefthook và biến `LEFTHOOK_BIN`: file `.git/hooks/pre-commit` do lefthook 2.3.2 sinh ra.
