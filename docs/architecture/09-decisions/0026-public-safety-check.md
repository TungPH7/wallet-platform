---
title: "0026. Kiểm tra an toàn công khai: luật đường dẫn thư mục người dùng và danh sách tài khoản được cho qua"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 13 của chặng 0.

## Context and Problem Statement

Repo công khai, và file được theo dõi không được chứa thông tin về chủ dự án, kể cả đường dẫn thư mục người dùng trên máy (`CLAUDE.md`, mục Ràng buộc chung). `scripts/check-public-safety.sh` (đơn vị 02 của chặng 0) chặn các đường dẫn đó trong mọi file đã đưa vào git, bằng ba luật: `windows-home-path`, `git-bash-home-path`, `unix-home-path`. Trang này ghi lại hình dạng của ba luật sau vòng soát cuối chặng 0, vì trước đó lựa chọn này chỉ nằm trong script và trong bản ghi đơn vị 02.

Vòng soát cuối chặng 0 thấy hai chỗ hở. Thứ nhất, luật `unix-home-path` chặn mọi thư mục ngay dưới thư mục home của Linux, kể cả tài khoản mà image container và máy chạy CI tạo sẵn: một `WORKDIR` trong Dockerfile của image Node, thư mục home của image distroless, hay log CI dán vào bản ghi đơn vị, đều là nội dung bình thường của chặng 1. Thứ hai, luật `git-bash-home-path` và `unix-home-path` phân biệt chữ hoa chữ thường, nên một thư mục người dùng viết chữ thường lọt qua. Phán quyết của vòng soát: sửa cho chính xác hơn, không nới, và phải chứng minh được điều đó bằng tự kiểm.

## Decision Drivers

- Không đường dẫn thật nào của một người mà script bắt được trước khi sửa lại lọt qua sau khi sửa.
- Nội dung bình thường của chặng 1 (Dockerfile, log CI) không bị chặn chỉ vì nhắc tới tài khoản của image hay máy chạy CI.
- Mỗi trường hợp được cho qua và mỗi trường hợp bị chặn có một ca tự kiểm.
- Chạy được trong Git Bash trên Windows và trên Linux của CI, không cần `git grep -P` (PCRE chỉ có khi git được build kèm thư viện đó).

## Considered Options

- Danh sách ngắn tên tài khoản không phải người, so khớp đúng từng chữ với thư mục người dùng trong thư mục home của Linux
- Giữ luật như cũ, không cho qua gì
- Đánh dấu cho qua ngay trên dòng (ví dụ một chú thích đặt cạnh đường dẫn)

## Decision Outcome

Chọn "Danh sách ngắn tên tài khoản", vì nó cho qua đúng ba tài khoản chặng 1 sẽ gặp mà không mở thêm lối nào cho tên người.

- Cả ba luật bỏ qua chữ hoa chữ thường (`git grep -i`): Windows và hệ tệp mặc định của macOS coi chữ hoa và chữ thường là cùng một thư mục.
- `allowed_home_accounts` trong script giữ ba tên: `node` (người dùng không phải root của image Node.js chính thức), `nonroot` (người dùng không phải root của image distroless gắn thẻ `nonroot`), `runner` (người dùng của máy chạy Linux do GitHub cấp; thư mục làm việc của job nằm trong home của nó). Một chỗ khớp của `unix-home-path` chỉ được cho qua khi thư mục cha đúng là `home` chữ thường của Linux và thư mục người dùng đúng bằng một trong ba tên, chỉ bỏ dấu câu ở cuối (dấu chấm, phẩy, hai chấm, chấm phẩy, ngoặc đóng, dấu backtick của đoạn mã). Viết hoa khác, tên dài hơn, tên nối thêm bằng dấu chấm, hay cùng tên nhưng dưới thư mục người dùng của macOS: vẫn bị chặn. Mỗi chỗ khớp được xét riêng, nên một đường dẫn cá nhân nằm cùng dòng với một đường dẫn được cho qua vẫn bị chặn.
- Đường dẫn URL bắt đầu bằng cùng tên thư mục (ví dụ thuộc tính liên kết của HTML) vẫn bị chặn: chỉ nhìn chữ thì không tách được nó khỏi một đường dẫn tệp, vì một thuộc tính HTML và một phép gán biến shell trông giống nhau. Viết các liên kết đó dạng tương đối.
- Luật `windows-home-path` và `git-bash-home-path` không có danh sách cho qua.

Bác "Giữ luật như cũ", vì chặng 1 sẽ phải viết lại Dockerfile và log CI chỉ để né một luật không nhắm vào chúng, và luật vẫn hở với chữ thường.

Bác "Đánh dấu cho qua ngay trên dòng", vì dấu đó đặt được cạnh bất kỳ đường dẫn nào, kể cả đường dẫn thật của một người.

### Consequences

- Good, because Dockerfile của image Node hay distroless và log của máy chạy GitHub không còn làm hỏng `check.sh`.
- Good, because thư mục người dùng viết chữ thường hay chữ hoa đều bị bắt.
- Bad, because bỏ qua chữ hoa chữ thường cũng chặn một đường dẫn API đứng đầu bằng thư mục `users` sau dấu cách (ví dụ một dòng ghi phương thức HTTP rồi tới đường dẫn bắt đầu bằng thư mục đó); đường dẫn có tiền tố như `/api/` hay `/v1/` thì không bị chặn, vì ký tự đứng trước là chữ hoặc số.
- Bad, because thêm một tài khoản vào danh sách là một thay đổi của script, phải kèm ca tự kiểm và nguồn.

### Confirmation

`bash scripts/check-public-safety.sh --self-test` là một bước của `scripts/check.sh` và chạy trong job `check` của CI. Tự kiểm có 25 ca: 9 ca vi phạm có từ trước vẫn phải thoát 1, repo sạch thoát 0, 5 ca biến thể chữ hoa chữ thường thoát 1, 4 ca tài khoản được cho qua thoát 0, 6 ca tên trông như tên người đứng cạnh, chứa, hoặc viết khác hoa thường của tài khoản được cho qua thoát 1. Trước khi sửa luật, chính bộ tự kiểm này hỏng 8 trên 25 ca (bản ghi `changes/stage-0/units/13-final-review-fixes.md`).

## Pros and Cons of the Options

### Danh sách ngắn tên tài khoản

- Good, because cho qua đúng những gì đã kể tên, so khớp nguyên tên.
- Bad, because mỗi tài khoản mới phải sửa script.

### Giữ luật như cũ

- Good, because không đổi gì.
- Bad, because chặn nội dung không chứa thông tin cá nhân, và hở với chữ thường.

### Đánh dấu cho qua ngay trên dòng

- Good, because linh hoạt.
- Bad, because ai cũng đặt được dấu cạnh một đường dẫn thật.

## More Information

Nguồn, đọc ngày 2026-12-12:

- Image Node.js chính thức: <https://github.com/nodejs/docker-node/blob/main/docs/BestPractices.md> ("The node images provide the `node` user with uid 1000 for such purpose."; ví dụ dùng thư mục làm việc `app` trong home của `node`).
- Image distroless: <https://github.com/GoogleContainerTools/distroless/blob/main/common/variables.bzl> (`USERS = ["root", "nonroot"]`, `NONROOT = 65532`) và <https://github.com/GoogleContainerTools/distroless/blob/main/common/BUILD.bazel> (dòng passwd của `nonroot` có `"home"` là thư mục `nonroot` trong home của Linux).
- Máy chạy GitHub: <https://docs.github.com/en/actions/reference/workflows-and-actions/variables> (`GITHUB_WORKSPACE`: "For example, `/home/runner/work/my-repo-name/my-repo-name`.").
- Cờ của `git grep` (`-i`, `-o`, `-z`, `--cached`, `-I`): phần hướng dẫn mà git 2.52.0 in ra khi gọi `git grep` không kèm mẫu tìm.
- Hướng dẫn chạy kiểm tra: [Chạy kiểm tra và đọc lỗi](../../how-to/run-checks.md).
