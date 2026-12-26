---
title: "0026. Kiểm tra an toàn công khai: luật đường dẫn thư mục người dùng không phân biệt hoa thường, không có danh sách cho qua"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 13 của chặng 0.

## Context and Problem Statement

Repo công khai, và file được theo dõi không được chứa thông tin về chủ dự án, kể cả đường dẫn thư mục người dùng trên máy (`CLAUDE.md`, mục Ràng buộc chung). `scripts/check-public-safety.sh` (đơn vị 02 của chặng 0) chặn các đường dẫn đó trong mọi file đã đưa vào git, bằng ba luật: `windows-home-path`, `git-bash-home-path`, `unix-home-path`. Trước trang này, lựa chọn đó chỉ nằm trong script và trong bản ghi đơn vị 02.

Vòng soát cuối chặng 0 nêu hai điều. Thứ nhất, luật `git-bash-home-path` và `unix-home-path` phân biệt chữ hoa chữ thường, nên một thư mục người dùng viết chữ thường lọt qua. Thứ hai, luật `unix-home-path` chặn mọi thư mục ngay dưới thư mục home của Linux, kể cả thư mục home của tài khoản mà image container và máy chạy CI tạo sẵn (người dùng `node` của image Node.js chính thức, `nonroot` của image distroless, `runner` của máy chạy GitHub). Chặng 1 sẽ có Dockerfile và log CI nhắc tới các thư mục đó.

Đơn vị 13 thử cho qua ba tài khoản đó bằng một danh sách trong script, qua hai phiên bản. Cả hai đều để lọt đường dẫn của một người mà script ở commit `b9fb9df` chặn được:

- Phiên bản 1 xét từng chỗ khớp của luật và cắt dấu câu ở cuối tên được cho qua. Lọt: đường dẫn cá nhân nối liền sau đường dẫn được cho qua bằng dấu hai chấm, phẩy, chấm phẩy, ngoặc đóng hoặc backtick (dạng danh sách `PATH` hay bind mount), và đường dẫn đi ngược lên bằng đoạn `..` ngay sau tên được cho qua.
- Phiên bản 2 xét từng dòng: thay đường dẫn được cho qua bằng dấu cách rồi chạy luật trên phần còn lại. Lọt: đường dẫn cá nhân nằm sau một đoạn đi ngược lên mà phiên bản này không nhận ra, gồm đoạn `..` đứng sau một đoạn `.`, sau một đoạn rỗng, sau một hay nhiều thư mục con; `..` viết bằng dấu gạch ngược hay mã hoá URL; tên được cho qua nối với dấu chấm hoặc dấu phẩy rồi mới tới `..`. Phiên bản này cũng cho qua một liên kết HTML trỏ vào thư mục home của tài khoản được cho qua.

Vấn đề: chặn được chữ hoa chữ thường mà không để lọt đường dẫn nào luật cũ chặn được, và quyết định có cho qua thư mục home của tài khoản dịch vụ hay không.

## Decision Drivers

- Script sau khi sửa phải chặn mọi chuỗi mà script ở commit `b9fb9df` chặn.
- Mỗi chuỗi phải bị chặn có một ca tự kiểm, kể cả các dạng `..` đã lọt qua hai phiên bản trên.
- Chạy được trong Git Bash trên Windows và trên Linux của CI.

## Considered Options

- Luật như ở commit `b9fb9df`, thêm không phân biệt hoa thường, không có danh sách cho qua
- Danh sách tài khoản được cho qua, sửa thêm lần nữa
- Đánh dấu cho qua ngay trên dòng (ví dụ một chú thích đặt cạnh đường dẫn)

## Decision Outcome

Chọn "Luật như ở commit `b9fb9df`, thêm không phân biệt hoa thường, không có danh sách cho qua", vì đó là phương án duy nhất đã chứng minh được là không để lọt gì luật cũ chặn.

- Ba luật giữ nguyên biểu thức ở commit `b9fb9df`; `git-bash-home-path` và `unix-home-path` thêm `git grep -i` (`windows-home-path` đã có từ trước). Windows và hệ tệp mặc định của macOS coi chữ hoa và chữ thường là cùng một thư mục.
- Không có danh sách cho qua: mọi thư mục ngay dưới thư mục home của Linux hay thư mục người dùng của macOS đều bị chặn, kể cả thư mục home của tài khoản dịch vụ.
- Việc có cho qua thư mục home của tài khoản dịch vụ hay không được để lại tới Dockerfile đầu tiên (kế hoạch chặng 1, Task 6b Step 4). Kết quả ngày 2026-12-26: không cho qua và không đổi luật. Dockerfile và mục Compose của `wallet-ledger` không cần đường dẫn home nào: thư mục làm việc nằm trong `/opt`, container chạy bằng một số uid không có tài khoản, nên không có thư mục home. Mọi cơ chế cho qua sau này phải chứng minh bằng tự kiểm rằng mọi ca phải bị chặn của script vẫn bị chặn, kể cả các dạng `..` ở trên.

Bác "Danh sách tài khoản được cho qua", vì hai phiên bản đều để lọt đường dẫn của một người, và mỗi lần sửa chỉ bịt những dạng đã biết.

Bác "Đánh dấu cho qua ngay trên dòng", vì dấu đó đặt được cạnh bất kỳ đường dẫn nào, kể cả đường dẫn thật của một người.

### Consequences

- Good, because thư mục người dùng viết chữ thường hay chữ hoa đều bị bắt, và không đường dẫn nào luật cũ chặn lại lọt qua.
- Bad, because Dockerfile, file Compose hay log CI nhắc nguyên văn thư mục home của tài khoản dịch vụ sẽ làm `check.sh` hỏng ; phải mô tả các đường dẫn đó bằng lời hoặc tránh viết nguyên văn. Dockerfile đầu tiên (Task 6b của chặng 1) làm được như vậy.

### Confirmation

`bash scripts/check-public-safety.sh --self-test` là một bước của `scripts/check.sh` và chạy trong job `check` của CI. Tự kiểm có 54 ca, mọi ca vi phạm đều phải thoát 1 và repo sạch thoát 0: 9 ca vi phạm và 1 ca repo sạch có từ đơn vị 02, 5 ca biến thể chữ hoa chữ thường, 7 ca thư mục home của tài khoản dịch vụ (trước đây là ca được cho qua, nay phải bị chặn), 6 ca tên trông như tên người đứng cạnh hoặc chứa tên tài khoản dịch vụ, 8 ca đường dẫn cá nhân nối liền sau đường dẫn của tài khoản dịch vụ, 8 ca dạng khác của đường dẫn home, 10 ca đường dẫn cá nhân sau đoạn đi ngược lên và liên kết HTML. Đầu ra của các lần chạy ở bản ghi `changes/stage-0/units/13-final-review-fixes.md`.

## Pros and Cons of the Options

### Luật như cũ, thêm không phân biệt hoa thường

- Good, because đơn giản, và mọi chuỗi luật cũ chặn vẫn bị chặn.
- Bad, because chặn cả thư mục home của tài khoản dịch vụ, vốn không chứa thông tin cá nhân.

### Danh sách tài khoản được cho qua

- Good, because Dockerfile và log CI không phải viết khác đi.
- Bad, because chỉ nhìn chữ thì phải hiểu đủ mọi cách viết đường dẫn (đoạn `.`, `..`, đoạn rỗng, dấu gạch ngược, mã hoá URL) mới không để lọt; hai lần thử đều không đủ.

### Đánh dấu cho qua ngay trên dòng

- Good, because linh hoạt.
- Bad, because ai cũng đặt được dấu cạnh một đường dẫn thật.

## More Information

Nguồn của ba tài khoản dịch vụ đã xét, đọc ngày 2026-12-12:

- Image Node.js chính thức: <https://github.com/nodejs/docker-node/blob/main/docs/BestPractices.md> ("The node images provide the `node` user with uid 1000 for such purpose."; ví dụ dùng thư mục làm việc `app` trong home của `node`).
- Image distroless: <https://github.com/GoogleContainerTools/distroless/blob/main/common/variables.bzl> (`USERS = ["root", "nonroot"]`, `NONROOT = 65532`) và <https://github.com/GoogleContainerTools/distroless/blob/main/common/BUILD.bazel> (dòng passwd của `nonroot` có `"home"` là thư mục `nonroot` trong home của Linux).
- Máy chạy GitHub: <https://docs.github.com/en/actions/reference/workflows-and-actions/variables> (ví dụ của `GITHUB_WORKSPACE` là thư mục `work/my-repo-name/my-repo-name` trong home của tài khoản `runner`).
- Cờ của `git grep` (`-i`, `-l`, `--cached`, `-I`): phần hướng dẫn mà git in ra khi gọi `git grep` không kèm mẫu tìm, đọc ngày 2026-12-12.
- Hướng dẫn chạy kiểm tra: [Chạy kiểm tra và đọc lỗi](../../how-to/run-checks.md).
