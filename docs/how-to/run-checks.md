---
title: "Chạy kiểm tra và đọc lỗi"
---

Trang này nói cách chạy bộ kiểm tra của repo, mỗi bước kiểm gì, và làm gì khi một bước báo lỗi. Cài máy lần đầu xem [Cài máy để chạy kiểm tra](setup-machine.md). Mọi lệnh dưới đây chạy trong Git Bash hoặc shell Linux; công cụ luôn gọi qua `mise exec --` để dùng đúng phiên bản ghim trong `mise.toml` và `mise.lock`.

## Chạy toàn bộ kiểm tra

```bash
bash scripts/check.sh
```

Script tự chuyển về thư mục gốc của repo, chạy lần lượt từng bước, in `== <tên bước>` trước mỗi bước, và dừng ở bước đầu tiên thất bại (`set -euo pipefail`). Mọi bước qua thì dòng cuối là `== all checks passed` và mã thoát là 0. CI chạy đúng lệnh này trong job `check`.

## Mỗi bước kiểm gì

| Bước | Lệnh | Kiểm gì |
| --- | --- | --- |
| `tools` | `mise install --locked` | Cài công cụ đúng phiên bản trong `mise.toml`, theo `mise.lock`. |
| `dependencies` | `mise exec -- pnpm install --frozen-lockfile` | Cài gói đúng như `pnpm-lock.yaml`; thất bại nếu lockfile không khớp `package.json`. |
| `public safety: self-test` | `bash scripts/check-public-safety.sh --self-test` | Dựng các repo git tạm, mỗi repo một vi phạm, và đòi luật bắt được từng trường hợp; repo sạch phải qua. |
| `public safety: tracked files` | `bash scripts/check-public-safety.sh` | Trong các file git đang theo dõi (bản đã stage): không có `raw-expectiation.txt`, không có `.claude/settings.local.json`, không có đường dẫn thư mục người dùng kiểu Windows, Git Bash, Linux hay macOS, viết hoa hay viết thường. Mỗi vi phạm in một dòng `file: rule`. File chưa `git add` thì chưa được kiểm. Tài khoản được cho qua xem mục [Kiểm tra an toàn công khai](#kiểm-tra-an-toàn-công-khai). |
| `markdown lint` | `mise exec -- pnpm exec markdownlint-cli2 "**/*.md"` | Mọi file `.md` không bị git bỏ qua, kể cả file sinh, theo luật mặc định của markdownlint trừ MD013 (độ dài dòng). Cấu hình ở `.markdownlint-cli2.jsonc`. |
| `nx: every package script and Maven module is an Nx target` | `bash scripts/check-nx-projects.sh` | Nx bỏ qua không báo lỗi một dự án đã mất target (in `No tasks were run` hoặc `0 tasks` rồi thoát 0), nên trước các bước Nx, script này đòi: mỗi module Maven trong `pom.xml` gốc và các thẻ `<module>` (đọc đệ quy) là dự án Nx `groupId:artifactId` có target `test`; mỗi gói của workspace (theo `pnpm -r ls`, trừ gói gốc) khai script `lint`, `typecheck`, `test` hoặc `build` thì là dự án Nx có target cùng tên. Thiếu thì in một dòng cho mỗi cặp dự án và target rồi thoát 1. Ngay trước bước này `check.sh` đặt `MAVEN_HOME`; không đọc được thư mục Maven từ `mise exec -- mvn --version` thì `check.sh` dừng và nói cách kiểm. |
| `nx` | Không có biến `NX_BASE`: `mise exec -- pnpm nx run-many -t lint typecheck test`. Có `NX_BASE` (CI đặt bằng `nrwl/nx-set-shas`): `mise exec -- pnpm nx affected -t lint typecheck test --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"` | Lint, kiểm kiểu và test của các project Nx: `docs-tools` và các module Maven (`dev.walletplatform:build-smoke`, `dev.walletplatform:platform-parent`, `dev.walletplatform:wallet-platform`). Có `NX_BASE` thì chỉ chạy task mà thay đổi kể từ commit đó chạm tới. Cache task của Nx nằm ở `.nx/cache` trong repo (git bỏ qua). Trước bước này script đặt `MAVEN_HOME` theo Maven của mise, vì thiếu biến này thì mọi task Maven qua Nx hỏng trên Windows (xem [0009](../architecture/09-decisions/0009-monorepo-tooling-nx.md)); chạy `pnpm nx` bằng tay trên Windows cũng cần đặt biến này. |
| `java: format check (spotless)` | `mise exec -- mvn -q spotless:check` | Mã Java đúng định dạng google-java-format. Lỗi thì in diff của từng file; sửa bằng `mise exec -- mvn -q spotless:apply`. |
| `docs` | `mise exec -- pnpm docs:check` | Tài liệu trong `docs/`, xem mục dưới. |
| `c4` | `bash scripts/c4.sh check` | Mô hình `docs/architecture/workspace.dsl` hợp lệ, và `docs/architecture/c4-views.md` giống từng byte với file sinh lại từ mô hình. Chạy Structurizr trong image Docker ghim trong script, nên cần Docker đang chạy; xem mục [Sơ đồ C4](#sơ-đồ-c4). |
| `docs site` | Không có `NX_BASE`: `mise exec -- pnpm nx build docs-site`. Có `NX_BASE`: `mise exec -- pnpm nx affected -t build --exclude='*,!docs-site' --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"` | Trang web tài liệu trong `apps/docs-site/` build được từ `docs/`: mọi trang đọc được, liên kết và neo không hỏng, sơ đồ Mermaid được đưa vào. Đầu ra ở `apps/docs-site/build/` (git bỏ qua). Đầu vào của target gồm `docs/**`, nên cache của Nx và `nx affected` thấy mọi thay đổi ở `docs/`; có `NX_BASE` thì bước này chỉ build khi `docs/`, `apps/docs-site/` hoặc file cấu hình chung đổi. Xem mục [Trang web tài liệu](#trang-web-tài-liệu). |

## Kiểm tra an toàn công khai

`scripts/check-public-safety.sh` có ba luật đường dẫn thư mục người dùng: `windows-home-path` (ổ đĩa, thư mục `Users`, tên), `git-bash-home-path` (ổ đĩa viết như một thư mục, thư mục `Users`, tên) và `unix-home-path` (thư mục `home` của Linux hoặc `Users` của macOS, rồi tên). Cả ba bỏ qua chữ hoa chữ thường, và một ký tự của tên là đủ để bị bắt.

Luật `unix-home-path` cho qua đúng ba tài khoản không phải người, ghi trong danh sách `allowed_home_accounts` của script, khi chúng nằm ngay trong thư mục `home` viết thường:

| Tài khoản | Gặp ở đâu |
| --- | --- |
| `node` | Người dùng không phải root của image Node.js chính thức, ví dụ `WORKDIR /home/node/app` |
| `nonroot` | Người dùng không phải root của image distroless gắn thẻ `nonroot` |
| `runner` | Người dùng của máy chạy Linux do GitHub cấp, ví dụ thư mục làm việc `/home/runner/work/...` trong log CI |

Script xét từng dòng: mọi đường dẫn được cho qua trên dòng bị thay bằng dấu cách, rồi luật chạy lại trên phần còn lại. Đường dẫn được cho qua là thư mục `home` viết thường, rồi đúng tên tài khoản (phân biệt hoa thường), và sau tên là hết dòng, dấu cách, dấu nháy, `/` không mở đầu đoạn `..`, hoặc một chuỗi dấu câu (backtick, chấm, phẩy, hai chấm, chấm phẩy, ngoặc đóng) mà sau nó là hết dòng, dấu cách, dấu nháy hoặc `/`. Vì vậy viết hoa khác, tên dài hơn, tên nối tiếp bằng dấu câu rồi chữ, đoạn `..` ngay sau tên, hay cùng tên dưới thư mục `Users` của macOS đều vẫn bị chặn, và một đường dẫn cá nhân cùng dòng, kể cả nối liền bằng dấu hai chấm hay dấu phẩy (ví dụ trong `PATH` hay một bind mount), vẫn bị chặn. Đường dẫn URL bắt đầu bằng thư mục `home` vẫn bị chặn, vì chỉ nhìn chữ thì không tách được nó khỏi đường dẫn tệp: viết các liên kết đó dạng tương đối. Lý do và nguồn của danh sách ở [0026](../architecture/09-decisions/0026-public-safety-check.md). Thêm một tài khoản là sửa script, kèm một ca tự kiểm cho qua và một ca chặn tên gần giống.

## Sinh và kiểm tài liệu

Hai lệnh chạy riêng được, không cần chạy cả bộ:

```bash
mise exec -- pnpm docs:gen
mise exec -- pnpm docs:check
```

Cả hai chạy `tools/docs-tools/src/main.ts`; file này luôn gọi lệnh, không có điều kiện "chỉ chạy khi là file chính" nào có thể khiến cổng kiểm thoát 0 mà không kiểm gì. Test `src/main.test.ts` chạy chính file này trong một tiến trình con.

`docs:gen` đọc phần khai báo đầu các trang rồi ghi lại `docs/STATUS.md` và `README.md` mục lục của `docs/`, các thư mục chính trong đó và từng nhóm kiến thức, xoá file sinh không còn dùng, và không bao giờ ghi đè một file viết tay nằm đúng chỗ một mục lục. File sinh có dòng đầu `<!-- GENERATED by docs-tools. Do not edit. -->`; không sửa tay các file này.

`docs:check` không ghi gì. Nó kiểm:

- Phần khai báo của trang kiến thức (`docs/topics/<nhóm>/<slug>.md`), lab (`docs/labs/<slug>.md`), tính năng (`docs/features/<id>/feature.yaml`), trang quyết định (`docs/architecture/09-decisions/NNNN-*.md`, cần `title` và `status` là một trạng thái của MADR: `proposed`, `accepted`, `rejected`, `deprecated` hoặc `superseded by NNNN`) và trang thường (cần `title`). Mục lục các trang quyết định có một cột trạng thái đọc từ `status`.
- Trang kiến thức nằm đúng thư mục nhóm của trường `group`; không có slug trùng giữa các trang kiến thức và lab; tiêu đề viết ở dạng Unicode NFC; mục cấp hai đầu tiên của trang kiến thức và lab là `## Câu hỏi tự kiểm`; mỗi slug trong `topics` của một tính năng là slug của một trang có thật.
- `docs/_manifest.yaml` chỉ có hai danh sách `topics` và `labs`, và khớp với các trang có trên đĩa.
- Liên kết tương đối trong các trang viết tay trỏ tới file có thật trong repo, đúng cả chữ hoa chữ thường.
- File sinh trên đĩa giống từng byte với thứ `docs:gen` sẽ ghi.

Khi không có lỗi, lệnh in một dòng `docs-tools check: ok, ...` và thoát 0.

## Sơ đồ C4

Sơ đồ C4 sinh từ mô hình Structurizr `docs/architecture/workspace.dsl`. Ba lệnh:

```bash
bash scripts/c4.sh validate   # kiểm cú pháp và tham chiếu của mô hình
bash scripts/c4.sh export     # ghi lại docs/architecture/c4-views.md từ mô hình
bash scripts/c4.sh check      # validate, sinh ra thư mục tạm, so từng byte với file đã commit
```

Cả ba chạy Structurizr trong image Docker có tag ghim trong `scripts/c4.sh`, nên cần Docker đang chạy (Docker Desktop trên Windows). Docker không do mise quản lý, nên script gọi thẳng `docker`. Lần chạy đầu tải image về. Container chạy bằng uid và gid của người gọi, nên trên Linux file nó ghi thuộc về người gọi. `docs/architecture/c4-views.md` là file sinh, có dòng `<!-- GENERATED by scripts/c4.sh. Do not edit. -->` ngay sau phần khai báo: không sửa tay, sửa mô hình rồi chạy `export`.

## Trang web tài liệu

Trang web tài liệu dựng bằng Docusaurus từ chính `docs/` (lý do chọn và cấu hình ở [0014](../architecture/09-decisions/0014-docs-site-tool.md)). Ba lệnh, chạy trong `apps/docs-site/`:

```bash
NO_UPDATE_NOTIFIER=1 mise exec -- pnpm run build     # build vào apps/docs-site/build/
NO_UPDATE_NOTIFIER=1 mise exec -- pnpm run preview   # phục vụ bản build tại http://localhost:3000
NO_UPDATE_NOTIFIER=1 mise exec -- pnpm run dev       # chạy thử, tự tải lại khi sửa trang
```

`NO_UPDATE_NOTIFIER=1` tắt việc Docusaurus hỏi npm có bản mới hơn không; `check.sh` tự đặt biến này. Build lần đầu trên máy mất khoảng 2 phút; chạy lại khi không đổi gì thì Nx lấy kết quả từ cache. Trang chưa được đăng lên mạng.

## Đọc một dòng lỗi

`docs:check` in mỗi lỗi một dòng, đã sắp xếp, rồi thoát 1:

```text
docs/topics/messaging/kafka.md: stage: must be one of 0, 1, 2, 3, 4, 5, 6, 7, got 9
```

Dạng chung là `file: rule: message`. `file` là đường dẫn tính từ gốc repo. `rule` là tên trường bị sai (ví dụ `stage`, `title`) hoặc tên một luật (ví dụ `page-not-in-manifest`, `broken-link`). `message` nói giá trị sai và giá trị được phép.

## Lỗi hay gặp

| Luật | Nghĩa | Cách sửa |
| --- | --- | --- |
| `page-not-in-manifest` | Có trang nhưng slug chưa có trong `docs/_manifest.yaml` | Thêm slug vào danh sách `topics:` hoặc `labs:`. |
| `manifest-missing-page` | Manifest có slug nhưng không có trang hợp lệ mang slug đó | Tạo trang, hoặc sửa lỗi khai báo của trang: trang có lỗi không được tính là có. Xem các dòng lỗi khác của cùng trang. |
| `generated-drift` | File sinh thiếu hoặc khác thứ `docs:gen` sẽ ghi | Chạy `mise exec -- pnpm docs:gen` rồi commit các file nó ghi. |
| `generated-stale` | File mang dấu sinh nhưng không còn được sinh | Chạy `mise exec -- pnpm docs:gen`, lệnh này xoá file đó. |
| `broken-link` | Liên kết trỏ tới file không có | Sửa đường dẫn; đường dẫn tính từ thư mục của file chứa liên kết. Thông báo ghi số dòng và đích của liên kết. |
| `link-outside-repo` | Liên kết trỏ ra ngoài repo | Bỏ liên kết hoặc trỏ tới file trong repo. |
| `group-mismatch` | Trường `group` khác thư mục chứa trang | Chuyển trang sang đúng thư mục nhóm, hoặc sửa `group`. |

Một trang có lỗi khai báo bị bỏ khỏi mục lục và `STATUS.md`, nên lỗi đó thường kéo theo `manifest-missing-page` và vài dòng `generated-drift`. Sửa lỗi khai báo trước, rồi chạy `docs:gen`.

Bước `c4` (`bash scripts/c4.sh check`) thoát 1 khi gặp một trong các lỗi sau:

| Thông báo | Nghĩa | Cách sửa |
| --- | --- | --- |
| `c4.sh: Docker is not reachable` | Không gọi được Docker: Docker Desktop chưa bật, hoặc daemon không chạy | Bật Docker rồi chạy lại. Script không bỏ qua bước này khi thiếu Docker. |
| `c4.sh: ... differs from the model` | Sơ đồ đã commit lệch với mô hình: sửa `workspace.dsl` mà chưa sinh lại, hoặc sửa tay `c4-views.md`. Phía trên thông báo là diff giữa file đã commit và file sinh lại | Chạy `bash scripts/c4.sh export` rồi commit `docs/architecture/c4-views.md`. |
| Dòng `ERROR com.structurizr...` có `at line <n>` | Mô hình sai cú pháp hoặc tham chiếu một định danh không có | Sửa `workspace.dsl` ở dòng được nêu, chạy `bash scripts/c4.sh validate`. |

Bước `docs site` thoát khác 0 khi Docusaurus không build được. Lỗi hay gặp:

| Thông báo | Nghĩa | Cách sửa |
| --- | --- | --- |
| `Broken link ... in ...` | Một liên kết tương đối trong `docs/` không trỏ tới trang nào của trang web và cũng không trỏ tới file trong repo ngoài `docs/` | Sửa đường dẫn; `mise exec -- pnpm docs:check` thường báo cùng lỗi với luật `broken-link`. |
| `Docusaurus found broken links!` hoặc `broken anchors` | Liên kết trỏ tới trang hoặc neo (`#...`) không có trong bản build | Sửa liên kết theo danh sách in kèm; neo là tiêu đề viết thường, khoảng trắng thành `-`. |
| `Duplicate routes found!` | Hai trang có cùng đường dẫn (ví dụ `index.md` cạnh `README.md`) | Đổi tên hoặc gộp một trong hai file. |

Sau khi sửa, chạy lại lệnh của bước hỏng (`mise exec -- pnpm docs:check`, `bash scripts/c4.sh check` hoặc `mise exec -- pnpm nx build docs-site`), rồi `bash scripts/check.sh` trước khi commit.
