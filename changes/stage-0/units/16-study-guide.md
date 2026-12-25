---
title: "Đơn vị 16: hướng dẫn học chặng 0, chặng 0 đã xây"
---

## Unit

- Số và tên: 16, mẫu hướng dẫn học, hướng dẫn học của chặng 0, trạng thái của chặng 0.
- Task trong kế hoạch: không có task riêng trong `changes/stage-0/plan.md`. Đơn vị này làm phần còn thiếu của trạng thái "đã xây" theo [0027](../../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md) điểm 3 và 7.
- Nhánh: `stage-0/16-study-guide`, tạo từ `main` ở commit `b08da08` (merge của pull request #15).
- Các commit: ghi ở mục [Commit và CI](#commit-và-ci).

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/16>. Commit và kết quả CI ở mục [Commit và CI](#commit-và-ci).

## What changed and why

- **[Mẫu hướng dẫn học](../../_templates/study-guide.md).** Chủ dự án học từng chặng về sau, không có mặt lúc xây, nên mỗi chặng cần một lối vào có cùng hình dạng. Sáu mục, mỗi mục một dòng hướng dẫn.
- **[Hướng dẫn học chặng 0](../study-guide.md).** 16 đơn vị chia thành 13 buổi, mỗi đơn vị trong đúng một buổi, buổi sau chỉ cần buổi trước. Cách chia:
  - Đi từ thứ chạy được (01 đến 07) tới thứ để đọc (08 đến 12), rồi tới các đơn vị sửa (13 đến 16), vì đơn vị sửa chỉ có nghĩa khi đã biết thứ được sửa.
  - Đơn vị nặng đứng riêng (07, 08, 10, 11, 12, 13); đơn vị nên học cùng nhau thì ghép (01 với 02, 05 với 06, 14 với 15). Đơn vị 16 đi với việc đọc lại cả bản ghi chặng, thành buổi cuối.
  - Buổi 6, 10, 11, 12 nói rõ đọc mục nào, để vừa mức 2 giờ. Mức đó là ước lượng.
- **Chỗ bản ghi cũ không còn khớp với code** được nói ở đúng buổi, thay vì sửa lịch sử: số ca tự kiểm ở đơn vị 02, số test ở đơn vị 04, cache dùng chung ở đơn vị 12, và câu hỏi tự kiểm 4 của đơn vị 13 (hỏi về danh sách cho qua đã bị gỡ).
- **[Bản ghi chặng](../stage-record.md).** Đơn vị 15 đã merge kèm CI trên `main`; dòng của đơn vị này; chặng 0 "đã xây" kể từ khi có tag trên merge commit của đơn vị này, không phải "đóng"; thêm quyết định "gom lại, ít yêu cầu nhất có thể mỗi chặng" vào danh sách của phiên điều phối.
- **Hai chỗ sửa từ vòng soát đơn vị 15.** Dòng "Sửa sau khi duyệt" của [thiết kế](../../00-overall/design.md) thêm commit `9439763` và mọi điều nó đổi trong thiết kế. 0027 nay nói có hai chỗ là cách đọc: một của người viết, một của phiên điều phối.
- **Ngoài danh sách việc được giao, để tài liệu không lệch nhau.** Kế hoạch chặng 1, Task 30 Step 5, từng ghi hướng dẫn học "gom" câu hỏi tự kiểm; mẫu mới liên kết tới câu hỏi chứ không chép, nên dòng đó nay trỏ tới mẫu. [Làm việc cùng agent](../../../docs/how-to/work-with-the-agent.md) thêm liên kết tới mẫu và hướng dẫn.

### Vòng sửa 1, sau vòng soát độc lập

1. **Câu nói về merge và tag** viết lại để đúng cả trước và sau khi merge, vì cây mà tag trỏ tới chính là cây của merge commit: bản ghi chặng nêu quy tắc và chỗ kiểm, không nêu tình trạng lúc viết.
2. **Xem trên GitHub ở tag, không ở `main`:** một câu chung trong hướng dẫn và trong mẫu; hai trang có sơ đồ liên kết thẳng tới tag. Hai liên kết đó trả 404 cho tới khi tag có.
3. **Bảng quyết định chờ:** 0018 đến 0024 mỗi trang một dòng.
4. **Buổi 12 cũ chia đôi:** đơn vị 14, 15 và 0027 ở buổi 12; đơn vị 16 và bản ghi chặng ở buổi 13. Đơn vị 13 vốn đã đứng riêng ở buổi 11.
5. **Lệnh clone, và `gh`** cần cho buổi 2 và 12.
6. **Danh sách đọc:** thêm thiết kế mục 5.3 (buổi 7) và 7.2 (buổi 12).
7. **Thiết kế, dòng "Sửa sau khi duyệt":** thêm việc trần AWS về lại 20 USD.
8. **Workflow `links`:** hướng dẫn nêu cách xem và lịch sử, không hứa kết quả.

### Chủ dự án cần biết

- Lúc viết, tag `stage-0-built` chưa có. Phiên điều phối tạo nó trên merge commit của đơn vị này; kiểm bằng `git ls-remote --tags origin`.
- Bản ghi đơn vị 01 không có mục `Owner result` và `Review hours`; hướng dẫn nói chủ dự án thêm hai mục đó khi học.
- Kết quả học ghi trên nhánh tạo từ `main`, không ghi trên tag. Đây là hệ quả của việc `main` được bảo vệ; 0027 không nói rõ điều này.

## Evidence

Ngày chạy: 2026-12-26, Git Bash trên Windows 10, Docker Desktop đang chạy.

### Lệnh của hướng dẫn học

Mọi lệnh ở phần "Chạy" của 13 buổi đã chạy trên nhánh này; kết quả nằm cạnh lệnh trong [hướng dẫn](../study-guide.md), đã lược mốc thời gian, mã màu và dòng thông báo của Java. Bốn điều chưa chạy:

- `git checkout stage-0-built`: lúc chạy, tag chưa có (`git ls-remote --tags origin` không in dòng nào).
- `gh auth login`: máy đã đăng nhập sẵn (`gh auth status` thoát 0).
- Tìm kiếm trên trang web tài liệu bằng trình duyệt; trang chỉ được gọi bằng `curl` (mã 200).
- `gh api` đọc bảo vệ nhánh đã chạy, nhưng việc đẩy thẳng lên `main` bị từ chối thì không thử lại; bằng chứng ở [đơn vị 03](03-ci.md#owner-result).

### Mỗi đơn vị nằm trong đúng một buổi

```text
$ grep '^- \*\*Đơn vị:' changes/stage-0/study-guide.md | grep -oE 'units/[0-9]{2}' | sort | uniq -c | awk '{print $2"="$1}' | tr '\n' ' '
units/01=1 units/02=1 units/03=1 units/04=1 units/05=1 units/06=1 units/07=1 units/08=1 units/09=1 units/10=1 units/11=1 units/12=1 units/13=1 units/14=1 units/15=1 units/16=1
```

### Liên kết trong changes

`docs:check` không đọc `changes/`. Lệnh dưới lấy mọi liên kết tương đối của năm file mà đơn vị này viết hoặc sửa trong `changes/` và kiểm file đích có thật:

```text
$ files="changes/_templates/study-guide.md changes/stage-0/study-guide.md changes/stage-0/stage-record.md changes/stage-0/units/16-study-guide.md changes/00-overall/design.md"
$ for f in $files; do grep -oE '\]\([^)# ]+' "$f" | sed 's/^..//' | grep -vE '^(https?|mailto):' | sort -u | while read -r l; do test -e "$(dirname "$f")/$l" && echo ok || echo "MISSING $f -> $l"; done; done | sort | uniq -c
    132 ok
```

Neo (`#...`) được kiểm bằng một script `node` tạm, không vào repo: script tính neo của mọi tiêu đề ở file đích theo cách của GitHub (viết thường, bỏ dấu câu, khoảng trắng thành `-`) rồi so với liên kết.

```text
anchors checked: 48, bad: 0
```

### `check.sh`

Vòng sửa 1: `docs:gen` và `check.sh` chạy lại trước khi commit; `check.sh` thoát 0, dòng cuối `== all checks passed`. Khối dưới là của lần chạy đầu.

`mise exec -- pnpm docs:gen` in `0 file(s) written, 25 up to date`. `check.sh` chạy trên cây của commit đầu, khi các khối đầu ra của bản ghi này chưa dán; sau khi dán nó được chạy lại trước khi commit và cũng thoát 0. Dòng `==` và dòng kết quả của từng bước:

```text
$ bash scripts/check.sh
== tools: mise install --locked
== dependencies: pnpm install --frozen-lockfile
== public safety: self-test
self-test passed: 54 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
Summary: 0 issues in 0 files
== nx: every package script and Maven module is an Nx target
check-nx-projects: ok, 7 project targets present (3 Maven modules)
== nx: lint, typecheck, test (all projects)
 NX   55 tasks: 55 succeeded, 51 cached
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 50 other pages, 25 generated files up to date
== c4: diagrams match the Structurizr model
c4.sh: docs/architecture/c4-views.md matches the model
== docs site: build
  Cache:             0/1 hit (0%)
== all checks passed
exit=0 elapsed=93s
```

## Commit và CI

Các commit, theo thứ tự:

- `dcf41e8` docs: add study guide template and stage 0 study guide (mọi sửa của đơn vị và bản ghi này).
- `a7b8ba7` docs: fix link check command in unit 16 record (lệnh kiểm liên kết ở bản đầu tự khớp với chính dòng lệnh dán trong bản ghi và báo một `MISSING` giả; đổi cách viết `sed` rồi chạy lại, 132 liên kết đạt).
- `4c451e4` docs: record PR and CI for unit 16 (pull request và kết quả CI vào bản ghi này và bản ghi chặng).
- Commit cuối, docs: apply review fixes for unit 16 (vòng sửa 1).

| Commit | Lần chạy CI | `check` | `gitleaks` |
| --- | --- | --- | --- |
| `a7b8ba7` | [51827252520](https://github.com/TungPH7/wallet-platform/actions/runs/51827252520) | đạt, 1 phút 54 giây | đạt, 8 giây |
| `4c451e4` | [51827727712](https://github.com/TungPH7/wallet-platform/actions/runs/51827727712) | đạt, 2 phút 11 giây | đạt, 5 giây |

Hai commit đầu được đẩy cùng lúc, nên CI chỉ chạy trên commit thứ hai. Kết quả CI của commit cuối xem ở [pull request #16](https://github.com/TungPH7/wallet-platform/pull/16).

## Docs touched

- `changes/_templates/study-guide.md`, `changes/stage-0/study-guide.md`: mới.
- `changes/stage-0/stage-record.md`, `changes/00-overall/design.md`, `changes/stage-1/plan.md`: như mục trên.
- `docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md`: mục về các cách đọc.
- `docs/how-to/work-with-the-agent.md`: liên kết tới mẫu và hướng dẫn.
- `CLAUDE.md`: bản đồ thư mục.

## Self-check questions

1. Sau khi đơn vị này merge và có tag, chặng 0 "đã xây" nhưng chưa "đóng". Mỗi trạng thái cần những điều kiện nào, và ai làm cho từng điều kiện thành đúng?
2. Vì sao học từ tag mà ghi kết quả trên `main`? Điều gì xảy ra với một commit tạo khi `HEAD` đang tách rời ở tag?
3. Hướng dẫn liên kết tới câu hỏi tự kiểm thay vì chép lại. Câu hỏi 4 của đơn vị 13 cho thấy lợi và hại của cách này ở chỗ nào?
4. Bạn bác một trang `proposed` khi học chặng 0, lúc mọi chặng đã xây. Tìm phần phải làm lại ở đâu, và vì sao bảng trong hướng dẫn chặng 0 không đủ để trả lời?
5. Vì sao một bản ghi đơn vị cũ không được sửa cho khớp với code hôm nay, còn trang trong `docs/` thì phải khớp?

## Owner result

Chưa có.

## Review hours

Chưa có.
