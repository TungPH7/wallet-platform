---
title: "Đơn vị 02: khung repo, khoá công cụ, một lệnh kiểm tra"
---

## Unit

- Số và tên: 02, khung repo, khoá công cụ, một lệnh kiểm tra.
- Task trong kế hoạch: `changes/stage-0/plan.md`, Task 2, Step 1 đến Step 13. Step 14 (chủ dự án duyệt danh sách file) xong ngày 2026-12-11. Step 15 (tạo repo công khai) làm ngay sau commit này.
- Nhánh: `main`. Đây là task duy nhất commit thẳng lên `main`, vì trước nó repo chưa có gì để mở pull request.
- Commit: commit gốc của repo, `chore: bootstrap repository skeleton and pinned toolchain`. Trước lần đẩy đầu tiên, commit khung và commit sửa sau review (`fix: catch home paths with spaces and without trailing separator`) được gộp thành một commit theo yêu cầu của chủ dự án. Vì vậy các mã commit xuất hiện trong phần bằng chứng bên dưới là mã cục bộ trước khi gộp và không có trên GitHub.

## Pull request

Không có. Đây là commit gốc của repo, được đẩy thẳng lên `main` khi tạo repo ở Step 15; từ Task 3 mọi thay đổi đi qua pull request.

## What changed and why

- **Khoá công cụ bằng mise.** `mise.toml` ghi đúng sáu phiên bản: Node 24.17.0, pnpm 11.8.0, Java corretto-25.0.5.1.2, Maven 3.9.16, gitleaks 8.30.1, lychee 0.24.2. `mise.lock` ghi đường dẫn tải và checksum cho từng nền tảng, nên `mise install --locked` trên Windows và Linux cài cùng một bản. Mọi lệnh công cụ chạy qua `mise exec --`, không dùng Node, Java hay Maven có sẵn trên PATH của máy, vốn không phải các bản dự án ghim.
- **Gói npm ghim đúng phiên bản.** `package.json` ghi nx 24.1.1, lefthook 2.3.2, @commitlint/cli 21.3.0, @commitlint/config-conventional 21.3.0, markdownlint-cli2 0.24.2, không có dấu `^`. `pnpm-workspace.yaml` dùng `allowBuilds` cho lefthook và nx: pnpm 11 đã bỏ `onlyBuiltDependencies` mà kế hoạch ghi.
- **Một lệnh kiểm tra.** `scripts/check.sh` chạy lần lượt: cài công cụ theo lockfile, cài gói theo lockfile, tự kiểm của kiểm tra an toàn công khai, kiểm tra an toàn công khai, markdownlint. Dừng ở lỗi đầu tiên. Các task sau thêm bước vào cuối file.
- **Kiểm tra an toàn công khai.** `scripts/check-public-safety.sh` đọc các file đã đưa vào git, báo lỗi nếu có file ghi chú riêng của chủ dự án, file cấu hình Claude cục bộ, hoặc đường dẫn thư mục người dùng (kiểu Windows, kiểu Git Bash, kiểu Linux và macOS). Chế độ `--self-test` dựng repo git tạm cho từng trường hợp. Chuỗi vi phạm trong script được ghép lúc chạy, nên script không tự vi phạm luật của chính nó. Sau review vòng 1, luật đường dẫn chỉ cần ký tự đầu tiên của tên người dùng, nên bắt được cả tên có dấu cách và đường dẫn không có dấu phân cách ở cuối; tự kiểm có 10 trường hợp. Hệ quả: tài liệu không được viết đường dẫn mẫu có chỗ giữ tên người dùng, mà phải tả bằng lời.
- **Móc git.** lefthook chạy commitlint ở `commit-msg`, chạy kiểm tra an toàn công khai và `gitleaks git --pre-commit --redact --staged --verbose` ở `pre-commit`.
- **Sửa tài liệu có sẵn để qua markdownlint** (chỉ tắt luật MD013 về độ dài dòng): thêm dấu cách trong dòng phân cách của 25 bảng, bọc 60 URL trần trong `<>`, thêm dòng trống quanh 20 danh sách, ghi ngôn ngữ `text` cho 3 khối code, bỏ tiêu đề H1 trùng với `title` ở đầu `01-disk-gate.md`. Nội dung không đổi; các tiêu đề `### Task N:` của kế hoạch giữ nguyên. Ba dòng ví dụ ở Task 2 Step 3 của kế hoạch được viết lại bằng lời vì chúng chứa đúng dạng đường dẫn mà kiểm tra an toàn công khai chặn.

## Evidence

Ngày chạy: 2026-12-11, Windows 10 với Git Bash. Trong đầu ra của `mise doctor`, thư mục công cụ trên ổ không phải ổ hệ thống được thay bằng `<tools-dir>`.

Step 1, mise và registry. `mise --version` in ra phiên bản mise: mise đã được cài và có trên PATH (phiên bản của bản cài trên máy không ghi ở đây, theo quyết định của chủ dự án ngày 2026-12-12, [đơn vị 14](14-generalize-owner-info.md)).

```text
$ mise registry | grep -E '^(pnpm|maven|gitleaks|lychee) '
gitleaks                      aqua:gitleaks/gitleaks
lychee                        aqua:lycheeverse/lychee cargo:lychee
maven                         aqua:apache/maven vfox:jdx/vfox-maven
pnpm                          aqua:pnpm/pnpm npm:pnpm
$ mise doctor   (phần dirs)
  cache: <tools-dir>\mise-cache
  data: <tools-dir>\mise
  shims: <tools-dir>\mise\shims
```

Step 4, tự kiểm khi script chưa có phần kiểm tra (đỏ):

```text
$ bash scripts/check-public-safety.sh --self-test
FAIL case 1: tracked file named raw-expectiation.txt (expected exit 1)
FAIL case 2: tracked file .claude/settings.local.json (expected exit 1)
FAIL case 3: text file containing a Windows home path (drive, Users, name) (expected exit 1)
FAIL case 4: text file containing a Git Bash home path (...) (expected exit 1)
FAIL case 5: text file containing a Linux or macOS home path (...) (expected exit 1)
PASS case 6: clean repo (exit 0)
self-test FAILED: 5 of 6 cases
exit=1
```

Phần trong ngoặc của case 4 và 5 lúc đó chứa ví dụ đường dẫn; lần chạy đầu của `check.sh` bắt chính hai chuỗi này (`scripts/check-public-safety.sh: unix-home-path`), nên chúng được viết lại bằng lời.

Step 6, tự kiểm sau khi viết phần kiểm tra (xanh):

```text
$ bash scripts/check-public-safety.sh --self-test
PASS case 1: tracked file named raw-expectiation.txt (exit 1)
PASS case 2: tracked file .claude/settings.local.json (exit 1)
PASS case 3: text file containing a Windows home path (drive, Users, name) (exit 1)
PASS case 4: text file containing a Git Bash home path (drive letter, Users, name) (exit 1)
PASS case 5: text file containing a Linux or macOS home path (home or Users, then a name) (exit 1)
PASS case 6: clean repo (exit 0)
self-test passed: 6 cases
exit=0
```

Step 7, phiên bản và lockfile:

```text
$ mise exec -- java -version
openjdk version "25.0.5.1" 2026-11-17 LTS
OpenJDK Runtime Environment Corretto-25.0.5.1.2 (build 25.0.5.1+2-LTS)
$ mise lock --platform windows-x64,linux-x64
→ Targeting 2 platform(s) for ...\mise.lock: linux-x64, windows-x64
mise lock          ✓ 12 targets checked
$ mise lock --check   (các dòng windows-x64 và linux-x64)
  gitleaks@8.30.1 for linux-x64: checksum only
  gitleaks@8.30.1 for windows-x64: checksum only
  java@corretto-25.0.5.1.2 for linux-x64: checksum only
  java@corretto-25.0.5.1.2 for windows-x64: checksum only
  lychee@0.24.2 for linux-x64: checksum only
  lychee@0.24.2 for windows-x64: checksum only
  maven@3.9.16 for linux-x64: checksum only
  maven@3.9.16 for windows-x64: checksum only
  node@24.17.0 for linux-x64: checksum only
  node@24.17.0 for windows-x64: checksum only
  pnpm@11.8.0 for linux-x64: github-attestations
  pnpm@11.8.0 for windows-x64: github-attestations
exit=0
```

`mise use --pin` đã khoá sẵn bảy nền tảng (linux x64 và arm64, bản glibc và musl, macOS x64 và arm64, windows-x64); `mise lock --platform windows-x64,linux-x64` giữ các mục đó. pnpm 11.8.0 không có bản cho macos-x64 (`unsupported_platforms = ["macos-x64"]` trong `mise.lock`). `mise install --locked` mới chạy trên Windows; trên Linux chưa chạy, sẽ chạy ở CI (Task 3).

Step 8:

```text
$ mise exec -- pnpm nx --version
Nx Version:
- Local: v24.1.1
- Global: Not found
```

Step 9, commitlint từ chối tiêu đề sai (đã lược khung trang trí và mã màu của lefthook, giữ nguyên các dòng còn lại):

```text
$ git commit --allow-empty -m "bad message"
┃  commitlint ❯
⧗   --- input ---
bad message
✖   subject may not be empty [subject-empty]
✖   type may not be empty [type-empty]
✖   found 2 problems, 0 warnings
exit=1
```

Step 9, gitleaks từ chối khoá AWS giả. Lần thử đầu, chuỗi giả có chữ số `8`, nằm ngoài bảng ký tự `[A-Z2-7]` của luật `aws-access-token` trong gitleaks 8.30.1, nên gitleaks không bắt và commit thử lọt vào nhánh cục bộ; commit đó đã được bỏ bằng `git reset --soft` về commit gốc, chưa từng được đẩy đi. Lần thử hai dùng `AKIA` cộng 16 ký tự trong `[A-Z2-7]` (lược như trên):

```text
$ git commit -m "test: secret"
public-safety: no violations
10:55PM WRN leaks found: 1
Finding:     aws_access_key_id = REDACTED
RuleID:      aws-access-token
File:        tmp-secret.txt
exit=1
```

Cài theo lockfile thật sự tải về, không chỉ thấy công cụ đã có (gỡ gitleaks rồi cài lại, tắt bộ nhớ đệm tải về):

```text
$ mise uninstall gitleaks@8.30.1
mise ████████████████ 1/1 · removed 1 tool in 8ms
$ MISE_DOWNLOAD_CACHE=false mise install --locked
mise ✓ gitleaks@8.30.1           39.0s  gitleaks_8.30.1_windows_x64.zip
mise ████████████████ 6/6 · installed 1 tool · 5 already installed in 39.0s
exit=0
```

Step 12, toàn bộ kiểm tra (mọi file đã stage):

```text
$ bash scripts/check.sh
== tools: mise install --locked
mise by @jdx – installing 6 tools
mise ⇢ gitleaks@8.30.1           2ms · already installed
mise ⇢ java@corretto-25.0.5.1.2  2ms · already installed
mise ⇢ lychee@0.24.2             0ms · already installed
mise ⇢ maven@3.9.16              0ms · already installed
mise ⇢ node@24.17.0              0ms · already installed
mise ⇢ pnpm@11.8.0               0ms · already installed
mise ████████████████ 6/6 · installed 0 tools · 6 already installed in 8ms
mise all tools are installed
== dependencies: pnpm install --frozen-lockfile
Already up to date
Done in 62ms using pnpm v11.8.0
== public safety: self-test
PASS case 1: tracked file named raw-expectiation.txt (exit 1)
PASS case 2: tracked file .claude/settings.local.json (exit 1)
PASS case 3: text file containing a Windows home path (drive, Users, name) (exit 1)
PASS case 4: text file containing a Git Bash home path (drive letter, Users, name) (exit 1)
PASS case 5: text file containing a Linux or macOS home path (home or Users, then a name) (exit 1)
PASS case 6: clean repo (exit 0)
self-test passed: 6 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
markdownlint-cli2 v0.24.2 (markdownlint v0.42.2)
Finding: **/*.md
Linting: 7 files
Summary: 0 issues in 0 files
== all checks passed
exit=0
```

Các khối ở trên là lần chạy đầu, khi tự kiểm còn 6 trường hợp.

### Sửa sau review, vòng 1

Review chỉ ra: luật cũ đòi tên người dùng không có dấu cách và phải có dấu phân cách ở cuối, nên bỏ lọt đường dẫn có tên thư mục người dùng chứa dấu cách, đường dẫn Windows không có dấu `\` ở cuối, và đường dẫn Linux kết thúc ở dấu nháy. Thêm bốn trường hợp tự kiểm trước, chạy thấy đỏ:

```text
$ bash scripts/check-public-safety.sh --self-test
PASS case 1: tracked file named raw-expectiation.txt (exit 1)
PASS case 2: tracked file .claude/settings.local.json (exit 1)
PASS case 3: text file containing a Windows home path (drive, Users, name) (exit 1)
PASS case 4: text file containing a Git Bash home path (drive letter, Users, name) (exit 1)
PASS case 5: text file containing a Linux or macOS home path (home or Users, then a name) (exit 1)
FAIL case 6: text file containing a Windows home path whose user folder has a space (expected exit 1)
FAIL case 7: text file containing a Git Bash home path whose user folder has a space (expected exit 1)
FAIL case 8: text file containing a Windows home path with no trailing separator (expected exit 1)
FAIL case 9: text file containing a Linux home path that ends at a closing quote (expected exit 1)
PASS case 10: clean repo (exit 0)
self-test FAILED: 4 of 10 cases
exit=1
```

Sau đó đổi luật: sau thư mục `Users` hoặc `home` chỉ cần một ký tự không phải dấu phân cách, dấu nháy hay khoảng trắng. Chạy lại toàn bộ kiểm tra (mọi file đã stage):

```text
$ bash scripts/check.sh
== tools: mise install --locked
mise by @jdx – installing 6 tools
mise ⇢ gitleaks@8.30.1           2ms · already installed
mise ⇢ java@corretto-25.0.5.1.2  2ms · already installed
mise ⇢ lychee@0.24.2             0ms · already installed
mise ⇢ maven@3.9.16              0ms · already installed
mise ⇢ node@24.17.0              0ms · already installed
mise ⇢ pnpm@11.8.0               0ms · already installed
mise ████████████████ 6/6 · installed 0 tools · 6 already installed in 7ms
mise all tools are installed
== dependencies: pnpm install --frozen-lockfile
Already up to date
Done in 58ms using pnpm v11.8.0
== public safety: self-test
PASS case 1: tracked file named raw-expectiation.txt (exit 1)
PASS case 2: tracked file .claude/settings.local.json (exit 1)
PASS case 3: text file containing a Windows home path (drive, Users, name) (exit 1)
PASS case 4: text file containing a Git Bash home path (drive letter, Users, name) (exit 1)
PASS case 5: text file containing a Linux or macOS home path (home or Users, then a name) (exit 1)
PASS case 6: text file containing a Windows home path whose user folder has a space (exit 1)
PASS case 7: text file containing a Git Bash home path whose user folder has a space (exit 1)
PASS case 8: text file containing a Windows home path with no trailing separator (exit 1)
PASS case 9: text file containing a Linux home path that ends at a closing quote (exit 1)
PASS case 10: clean repo (exit 0)
self-test passed: 10 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
markdownlint-cli2 v0.24.2 (markdownlint v0.42.2)
Finding: **/*.md
Linting: 7 files
Summary: 0 issues in 0 files
== all checks passed
exit=0
```

## Docs touched

- `README.md`: mới.
- `docs/how-to/setup-machine.md`: mới.
- `changes/_templates/review-unit.md`: mới.
- `changes/00-overall/design.md`: định dạng bảng, URL, khối code để qua markdownlint.
- `changes/stage-0/plan.md`: như trên, và viết lại ba dòng ví dụ đường dẫn ở Task 2 Step 3.
- `changes/stage-0/units/01-disk-gate.md`: bỏ tiêu đề H1 trùng với `title`.

## Self-check questions

1. `mise.toml` ghi `node = "24.17.0"` chứ không ghi `node = "24"`, và `package.json` ghi `"nx": "24.1.1"` không có `^`. Nếu ghi kiểu lỏng, máy của chủ dự án và máy CI có thể nhận hai bản khác nhau ở thời điểm nào, và một lỗi chỉ xuất hiện trên CI khi đó sẽ trông ra sao? `mise.lock` thêm gì mà `mise.toml` không có?
2. Máy này có sẵn một Java và một Maven trên PATH, không phải các bản dự án ghim, nhưng `mise exec -- java -version` in ra 25. `mise exec` làm gì với PATH để được kết quả đó, và nó khác gì việc tự thêm thư mục công cụ vào PATH của máy? Khi chạy thử móc git, lefthook in một phiên bản cũ hơn bản 2.3.2 mà `package.json` ghim: vì sao, và chuyện này nói gì về việc dựa vào công cụ có sẵn trên PATH?
3. Commit `bad message` bị từ chối với hai lỗi `subject-empty` và `type-empty`. Tiêu đề `chore: bootstrap repository skeleton and pinned toolchain` gồm những phần nào theo Conventional Commits? Về sau ai hoặc công cụ nào đọc phần `type` đó, và để làm gì?

## Owner result

Ngày 2026-12-11 chủ dự án duyệt danh sách file sẽ công khai và chọn giấy phép MIT. Hai yêu cầu kèm theo đã được làm trước khi đẩy: tài liệu không chứa thông tin về chủ dự án, và thông điệp commit không có dòng đồng tác giả hay liên kết phiên làm việc của agent. Phần tự kiểm chưa làm.

## Review hours

Chưa có.
