---
title: "0013. Khoá phiên bản công cụ bằng mise và mise.lock"
status: accepted
date: 2026-12-11
decision-makers: chủ dự án
---

## Context and Problem Statement

Thiết kế tổng yêu cầu "Phiên bản công cụ được khoá" (mục 7.1) và "Phiên bản mọi công cụ được khoá" khi kết thúc chặng 0 (mục 12.1). Repo được chạy trên hai loại máy: Windows 10 với Git Bash (máy phát triển) và Linux (CI), và mọi script phải chạy được trên cả hai (mục 3). Nếu mỗi máy dùng công cụ cài sẵn, Node, Java hay Maven có thể khác bản giữa hai máy, và một lỗi chỉ xuất hiện ở một bên sẽ khó lần ra. Cần một cách cài đúng một bản cho mọi công cụ dòng lệnh của repo trên cả hai hệ.

Yêu cầu khoá phiên bản nằm trong thiết kế được chủ dự án duyệt ngày 2026-12-11; thiết kế không ghi nó là "đã chốt" riêng, cũng không liệt kê nó ở mục 13. Việc chọn mise là của kế hoạch chặng 0 (`changes/stage-0/plan.md`, Task 2, và dòng "Mọi lệnh công cụ chạy qua `mise exec -- <lệnh>`" trong phần Global Constraints của kế hoạch). Task 2 làm xong ngày 2026-12-11; cùng ngày chủ dự án duyệt danh sách file của Task 2 trước khi repo được công khai (bản ghi `changes/stage-0/units/02-repo-skeleton.md`, mục Owner result).

## Decision Drivers

- Cùng một bản cho mỗi công cụ trên Windows với Git Bash và trên Linux của CI.
- Không phụ thuộc vào công cụ cài sẵn trên máy.
- Bản cài được kiểm bằng checksum, không tải lại một thứ khác cùng tên.
- CI cài công cụ bằng chính file cấu hình mà máy phát triển dùng.
- Một chỗ ghi phiên bản cho mỗi loại công cụ.

## Considered Options

- mise, với `mise.toml` ghi phiên bản đầy đủ và `mise.lock` ghi đường dẫn tải và checksum cho từng nền tảng
- Dùng công cụ cài sẵn trên mỗi máy, không khoá

Phương án thứ hai do người viết trang này nêu ra: đó là điều thiết kế mục 7.1, 12.1 và phần Global Constraints của kế hoạch chặng 0 ("Không phụ thuộc vào công cụ cài sẵn trên máy") lập luận chống. Kế hoạch không ghi công cụ khoá phiên bản nào khác đã được xét.

## Decision Outcome

Chosen option: "mise, với `mise.toml` và `mise.lock`", because một file cấu hình khoá mọi công cụ dòng lệnh của repo, `mise.lock` ghi đường dẫn tải và checksum cho từng nền tảng nên `mise install --locked` trên Windows và Linux cài cùng một bản, và CI cài công cụ từ đúng file đó.

Loại "Dùng công cụ cài sẵn, không khoá", vì bản cài sẵn mỗi máy một khác và đổi theo thời gian, trái yêu cầu khoá phiên bản của thiết kế mục 7.1 và 12.1.

Cách repo dùng mise:

- `mise.toml` bật `lockfile = true` và ghi phiên bản đầy đủ của tám công cụ: buf, gitleaks, Java (Corretto), lychee, Maven, Node, oasdiff, pnpm (buf và oasdiff thêm ở đơn vị 03 của chặng 1; oasdiff không có trong registry của mise nên cài từ bản phát hành trên GitHub bằng backend `github:`).
- `mise.lock` ghi đường dẫn tải và checksum cho các nền tảng, gồm `windows-x64` và `linux-x64` (`mise lock --platform windows-x64,linux-x64`).
- Mọi lệnh công cụ chạy qua `mise exec -- <lệnh>`; `scripts/check.sh` bắt đầu bằng `mise install --locked`.
- CI dùng `jdx/mise-action` (ghim bằng mã commit đầy đủ, kèm comment `v5`) để cài mise và các công cụ trong repo.
- Gói npm ghim đúng phiên bản (không có `^`) trong `package.json` và `pnpm-lock.yaml`; công cụ npm mà cả gốc lẫn một gói workspace cùng khai, và thư viện mà từ hai gói workspace trở lên cùng dùng, thì ghim ở mục `catalog` của `pnpm-workspace.yaml`, còn `package.json` ghi `catalog:`; thư viện và plugin Java ghim trong các `pom.xml` ([0017](0017-java-25-spring-boot-4-maven.md)). mise khoá công cụ dòng lệnh, không khoá các gói đó.

Phiên bản cụ thể chỉ ghi ở `mise.toml`, `mise.lock`, `package.json`, `pnpm-workspace.yaml` và các `pom.xml`; trang này không chép lại số phiên bản để không bị cũ.

### Consequences

- Good, because máy phát triển và CI chạy cùng một bản công cụ; lệch phiên bản thành lỗi khi cài, không thành lỗi lạ lúc chạy.
- Good, because `mise install --locked` từ chối cài khi `mise.lock` thiếu mục cho công cụ đó, nên lockfile thiếu bị bắt ở CI.
- Bad, because mỗi máy phải cài mise trước, và trên Windows nên chuyển nơi lưu công cụ sang ổ có đủ chỗ ([Cài máy để chạy kiểm tra](../../how-to/setup-machine.md)).
- Bad, because nâng một công cụ gồm sửa `mise.toml` và chạy lại `mise lock` cho mọi nền tảng.
- Neutral, because bản pnpm đang ghim không có bản cho `macos-x64` (`unsupported_platforms` trong `mise.lock`, ghi nhận ở Task 2); dự án chỉ chạy trên Windows và Linux.

### Confirmation

- `bash scripts/check.sh` chạy `mise install --locked` ở bước đầu tiên, trên máy và trong job `check` của CI.
- Kết quả thật của Task 2 (bản ghi `changes/stage-0/units/02-repo-skeleton.md`, ngày 2026-12-11): `mise exec -- java -version` in `Corretto-25.0.5.1.2`; `mise lock --check` liệt kê đủ sáu công cụ cho cả `windows-x64` và `linux-x64` và thoát 0; gỡ gitleaks rồi chạy `MISE_DOWNLOAD_CACHE=false mise install --locked` thì mise tải lại đúng `gitleaks_8.30.1_windows_x64.zip` và thoát 0; `bash scripts/check.sh` thoát 0 với dòng `6/6 · installed 0 tools · 6 already installed`.
- Trên Linux, lần chạy đầu ở CI của Task 3: `jdx/mise-action` in `Detected a mise lock file, running mise install --locked` và cài đủ sáu công cụ theo các mục `linux-x64` của `mise.lock` (bản ghi `changes/stage-0/units/03-ci.md`). Từ đó job `check` chạy nó ở mỗi pull request.

## Pros and Cons of the Options

### mise, với `mise.toml` và `mise.lock`

- Good, because một công cụ khoá cả Node, pnpm, Java, Maven, gitleaks và lychee trên Windows và Linux.
- Good, because lockfile có checksum cho từng nền tảng.
- Good, because có action của chính dự án mise cho GitHub Actions (`jdx/mise-action`).
- Bad, because thêm một công cụ mà mỗi người phải cài trước.

### Dùng công cụ cài sẵn, không khoá

- Good, because không phải cài gì thêm.
- Bad, because bản trên máy phát triển và trên CI có thể khác nhau, và đổi khi máy được cập nhật.
- Bad, because không có checksum; không biết bản đang chạy có đúng là bản mong đợi.

## More Information

Nguồn của kế hoạch chặng 0 (Phụ lục B) cho mise: <https://mise.jdx.dev/installing-mise.html> ; <https://mise.jdx.dev/cli/exec.html> ; <https://mise.jdx.dev/dev-tools/mise-lock.html> ; <https://mise.jdx.dev/continuous-integration.html> ; <https://mise.jdx.dev/lang/java.html>.

Các câu dùng trong trang này, đọc ngày 2026-12-12:

- `mise.lock` "records the exact versions that the requests in `mise.toml` resolved to"; với aqua và GitHub, nó ghi "A URL per platform and a checksum where the release provides one or mise can compute it"; "`mise install --locked` fails instead of resolving a version when the lockfile has no matching entry"; `lockfile = true` trong `[settings]` làm mise tạo lockfile và giữ nó cập nhật; `mise lock --platform` thêm hoặc làm mới mục cho các nền tảng được nêu: <https://mise.jdx.dev/dev-tools/mise-lock.html>.
- `mise exec` "Loads the tools and [env] from your config into one child process without changing the current shell", và tự cài công cụ còn thiếu trừ khi tắt `exec_auto_install` hoặc `auto_install`: <https://mise.jdx.dev/cli/exec.html>.
- `jdx/mise-action` "installs mise and the tools declared in the checked-out repository" và mặc định lưu cache các công cụ đó: <https://mise.jdx.dev/continuous-integration.html>.
- Thư mục của mise và biến `MISE_DATA_DIR`, `MISE_CACHE_DIR`: xem phần nguồn của [Cài máy để chạy kiểm tra](../../how-to/setup-machine.md).

Thiết kế tổng mục 3, 7.1, 12.1: [design.md](../../../changes/00-overall/design.md). Kế hoạch chặng 0, Task 2: [plan.md](../../../changes/stage-0/plan.md).
