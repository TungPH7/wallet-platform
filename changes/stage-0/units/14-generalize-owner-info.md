---
title: "Đơn vị 14: viết lại thông tin gắn với chủ dự án và máy thành dạng chung"
---

## Unit

- Số và tên: 14, viết lại thông tin gắn với chủ dự án và máy thành dạng chung.
- Task trong kế hoạch: không có task riêng trong `changes/stage-0/plan.md`. Đơn vị này áp quyết định của chủ dự án cho điều 9 của mục "Chủ dự án cần quyết" trong [bản ghi chặng](../stage-record.md#chủ-dự-án-cần-quyết).
- Nhánh: `stage-0/14-generalize-owner-info`, tạo từ `main` ở commit `eaa22fd` (merge của pull request #13).
- Các commit: ghi ở mục [Commit và CI](#commit-và-ci).

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/14>. Commit và kết quả CI ở mục [Commit và CI](#commit-và-ci).

## What changed and why

### Quyết định của chủ dự án (2026-12-12)

1. `LICENSE` giữ nguyên: dòng bản quyền giữ tên chủ dự án.
2. Không file được theo dõi nào ghi số giờ mỗi tuần chủ dự án làm cho dự án, hay một cặp số tính ra được số đó. Số tuần của kế hoạch giữ nguyên; thời gian mỗi tuần gọi là quỹ giờ mỗi tuần của chủ dự án, có hạn và được giữ ngoài repo. Mức 2 giờ cho một đơn vị review, tỉ lệ ở thiết kế mục 10.4 và mục `Review hours` là quy tắc của dự án và giữ nguyên.
3. Mức bộ nhớ hay ngưỡng mà dự án dùng làm cổng giữ nguyên, viết như yêu cầu của dự án. Mô tả máy có gì (tổng bộ nhớ, các ổ và dung lượng của chúng) bị bỏ hoặc thành yêu cầu không kèm con số của máy.
4. Phiên bản phần mềm tình cờ có trên máy (không phải bản dự án ghim) bị bỏ số phiên bản.
5. Đường dẫn thật của thư mục công cụ thay bằng lời ("thư mục công cụ trên ổ không phải ổ hệ thống") và, trong lệnh, chỗ giữ `<tools-dir>` trong dấu code.
6. Số đo ổ đĩa và Docker của máy thay bằng kết quả so với ngưỡng; lệnh đã chạy và ngưỡng của thiết kế giữ nguyên; ổ gọi theo vai trò (ổ hệ thống, ổ chứa dữ liệu Docker).
7. Lịch sử git không viết lại.

### Từng nhóm và file đã sửa

- **Nhóm 2, số giờ mỗi tuần.**
  - `changes/00-overall/design.md`: mục 3, dòng "Thời gian" bỏ số giờ mỗi tuần và tổng số giờ, giữ 22 tuần; mục 4.4, câu "Chọn A vì …" (yêu cầu ghi là mục 5; câu này nằm ở mục 4.4) thay số giờ bằng "quỹ giờ mỗi tuần có hạn". Mục 11 không có số giờ mỗi tuần: 11.3 tính lại theo số giờ thực tế cho một đơn vị review, 11.4 nói "số giờ thực tế của hai tuần đó hụt" mà không có con số; giữ nguyên.
  - `docs/architecture/02-architecture-constraints.md`: dòng "Thời gian", như thiết kế.
  - `docs/architecture/09-decisions/0005-one-money-flow-first.md`: ba câu (Context, Decision Drivers, Decision Outcome).
  - `docs/architecture/09-decisions/0003-deep-java-core-thin-satellites.md`: câu ghi tổng số giờ của kế hoạch (cùng với 22 tuần thì tính ra số giờ mỗi tuần); thay bằng "kế hoạch 22 tuần và quỹ giờ mỗi tuần có hạn". Chỗ này không có trong danh sách của điều 9; tìm được khi grep.
  - `docs/architecture/09-decisions/0015-no-scope-cuts-when-late.md`: câu đầu của Context. Cũng tìm được khi grep.
  - `changes/stage-0/plan.md`: câu so tổng giờ review của 12 task với số giờ một tuần; nay nói chặng 0 có thể dài hơn một tuần nếu tổng đó vượt quỹ giờ mỗi tuần. Tìm được khi grep.
  - `changes/stage-1/plan.md`: lựa chọn 16 giữ "mỗi tuần không quá 9 đơn vị", lý do là mức 2 giờ cho một đơn vị (thiết kế mục 10.1) và quỹ giờ mỗi tuần của chủ dự án giữ ngoài repo.
- **Nhóm 3, bộ nhớ và ổ của máy.** Thiết kế mục 3, xét từng câu:
  - Dòng "Máy phát triển": "Một máy Windows 10" là ràng buộc của dự án (hệ điều hành mà mọi script phải chạy được), giữ; "mỗi lát làm việc nằm trong khoảng 8 GB RAM cho container" là mức của dự án cho một lát, giữ.
  - "Hệ quả của giới hạn RAM: …" và "Con số 8 GB là mức hướng dẫn …": yêu cầu đặt cho lát, không có con số của máy, giữ.
  - "Chỗ trống ổ đĩa: agent đo …": quy tắc, giữ.
  - "Mức cần có …": ngưỡng 35 GB, 15 GB và việc hạ từ 40 GB giữ; ký tự ổ của ổ hệ thống (ba chỗ) đổi thành "ổ hệ thống".
  - Mục 3 ở commit gốc không còn câu nào tả tổng bộ nhớ hay dung lượng ổ của máy.
  - Cùng loại sửa ở mục 13 điều 19 (ký tự ổ thành "ổ hệ thống"), và dòng mới trong danh sách "Sửa sau khi duyệt" ở đầu thiết kế.
  - `docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md`: một câu gọi ổ bằng ký tự; nay là "ổ chứa dữ liệu Docker".
- **Nhóm 4, phiên bản phần mềm có trên máy.**
  - `changes/stage-0/units/02-repo-skeleton.md`: dòng "Ngày chạy" bỏ số phiên bản Git Bash, thành "Windows 10 với Git Bash"; câu cuối mục "Khoá công cụ bằng mise" và câu hỏi tự kiểm 2 bỏ số phiên bản của Node, Java, Maven có sẵn trên PATH, thành "một Java và một Maven trên PATH, không phải các bản dự án ghim"; câu hỏi 2 cũng bỏ số phiên bản của lefthook có sẵn trên PATH, thành "một phiên bản cũ hơn bản `package.json` ghim".
  - `changes/stage-0/units/10-arc42-c4.md`: dòng "Máy cục bộ" bỏ số phiên bản Git Bash và Docker, thành "Windows 10 với Git Bash, Docker Desktop"; dòng nguồn của `pwd -W` bỏ số phiên bản và kiến trúc của bash (tìm được khi grep).
  - `changes/stage-0/units/01-disk-gate.md`: bỏ phiên bản server Docker của máy (bảng đối chiếu và đầu ra của `docker info`).
  - `docs/how-to/setup-machine.md`: bảng "Lần chạy thành công gần nhất" bỏ số phiên bản Git Bash.
  - Các bản ghi khác chỉ ghi "Windows 10, Git Bash" không kèm phiên bản, giữ nguyên. Phiên bản do dự án ghim (`mise.toml`, `package.json`, POM, tag image) không đổi. Phiên bản của chính mise, gh và git ở các dòng dẫn nguồn còn lại sau đơn vị này và được gỡ ở [đơn vị 15](15-build-first-mode.md).
- **Nhóm 5, đường dẫn thư mục công cụ.**
  - `docs/how-to/setup-machine.md`: mục 2 đổi tên thành "Đặt nơi lưu công cụ ở ổ không phải ổ hệ thống"; người đọc chọn một thư mục trên ổ không phải ổ hệ thống, viết theo kiểu Windows, thay `<tools-dir>` trong hai lệnh `setx` và trong dòng kiểm `mise doctor`.
  - `changes/stage-0/units/02-repo-skeleton.md`: ba dòng `mise doctor` dùng `<tools-dir>`, kèm một câu nói chỗ giữ thay cho gì.
  - `changes/stage-0/plan.md`: Task 2 Step 1, tiêu đề bỏ ký tự ổ, lệnh `setx` dùng `<tools-dir>`, thêm một câu nói chọn thư mục.
- **Nhóm 6, số đo ổ đĩa và Docker.**
  - `changes/stage-0/units/01-disk-gate.md`: bỏ đầu ra của `Get-PSDrive` (giữ lệnh), kích thước file dữ liệu của Docker, các con số của `docker system df` (giữ lệnh), cột "Đo được" và khoảng cách tới ngưỡng; thay bằng kết quả so với ngưỡng và một câu nói số đo giữ ngoài repo theo quyết định ngày 2026-12-12. Quyết định của chủ dự án ở đơn vị 01 viết lại không có con số của máy: chủ dự án chấp nhận mức đo được, dưới ngưỡng 40 GB lúc đó, và ngưỡng được hạ xuống 35 GB.
  - `changes/stage-0/stage-record.md`: dòng đơn vị 01 của bảng; mục "Chỗ trống ổ đĩa" (bỏ đầu ra của lệnh, bảng số đo theo ký tự ổ và đầu ra `docker system df`, thay bằng bảng kết quả so với ngưỡng theo vai trò của ổ; kết luận giữ: điều kiện chỗ trống của chặng 0 không đạt, chủ dự án dọn); gạch đầu dòng "Ổ … hết chỗ nhanh" ở mục "Chặng 0 cho thấy …" (bỏ hai số đo, giữ hướng: từ trên cả hai ngưỡng xuống dưới cả hai ngưỡng trong một ngày).
  - `changes/stage-0/units/12-close-stage.md`: mục "Chỗ trống ổ đĩa" bỏ số đo, giữ kết luận dưới ngưỡng.
  - Giữ: lệnh đo (kể cả `Get-PSDrive C,D`, là lệnh đã chạy), ngưỡng của thiết kế, kích thước image Structurizr mà dự án kéo và dung lượng công cụ mise tải về trong `setup-machine.md` (thứ của dự án, không phải chỗ trống của máy), kích thước cache Nx trong bản ghi đơn vị 13 (thứ của repo), giá AWS trong 0024.
- **Điều 8, bản ghi chặng.** Điều 9 của "Chủ dự án cần quyết" thay câu hỏi bằng quyết định ngày 2026-12-12: giữ gì, viết lại gì (năm nhóm, kèm file), lịch sử git không viết lại, trỏ tới bản ghi này. Mục đó không có quy ước riêng cho điều đã quyết, nên điều 9 được đánh dấu "Đã quyết" tại chỗ; số thứ tự các điều khác không đổi. Thêm dòng 14 vào bảng đơn vị.
- **Điều 9, kế hoạch chặng 1.** Global Constraints, mục "Số đo của máy": thành quy tắc đã quyết; bỏ "cách ngưỡng bao nhiêu" (cùng với ngưỡng thì tính ra số đo); thêm đường dẫn thật của thư mục công cụ vào danh sách không bao giờ ghi; số đo chủ dự án cần thì báo ngoài repo. Task 1 Step 2: dưới ngưỡng thì ghi ổ nào dưới ngưỡng nào, số đo báo ngoài repo. Task 24, phần Produces của `slice.sh disk-usage`: in kết quả so chỗ trống với ngưỡng, không in con số chỗ trống, để đầu ra dán được vào bản ghi. Các bước khác ("đo bộ nhớ", "đo ổ đĩa", kích thước image của dự án, tổng dung lượng của dự án) đã trỏ về mục này, giữ nguyên.
- **Điều 10, `CLAUDE.md`.** Thêm một dòng vào "Ràng buộc chung": số đo của máy và đường dẫn thật của thư mục công cụ không ghi vào file được theo dõi; bản ghi nêu mức dùng của dự án và kết quả so với ngưỡng; chỗ giữ trong dấu code; số giờ mỗi tuần của chủ dự án chỉ được viết là quỹ giờ mỗi tuần có hạn, giữ ngoài repo (thêm ở vòng sửa sau vòng soát); dòng bản quyền trong `LICENSE` là nơi duy nhất có tên chủ dự án.

### Chủ dự án cần biết

- **Lịch sử git giữ văn bản cũ.** Mọi chỗ đã gỡ vẫn đọc được trong các commit trước của repo công khai; theo quyết định, lịch sử không được viết lại.
- **Lệnh đo chỗ trống vẫn ghi hai ký tự ổ** (`Get-PSDrive C,D`) ở bốn file: kế hoạch chặng 0, bản ghi đơn vị 01, bản ghi chặng và chính bản ghi này, vì quyết định giữ lệnh đã chạy. Lệnh cho biết máy có hai ổ đó, không kèm con số nào.
- **Lựa chọn 16 của kế hoạch chặng 1** giữ "không quá 9 đơn vị mỗi tuần" cùng mức 2 giờ cho một đơn vị; hai điều đó cho một chặn dưới của quỹ giờ mỗi tuần, không cho chính quỹ đó.
- **Kết quả so với ngưỡng cũng hé lộ một khoảng.** Ví dụ quyết định ở đơn vị 01: đạt theo ngưỡng 35 GB và dưới ngưỡng 40 GB. Đó là hệ quả của việc ghi kết quả so với hai ngưỡng của thiết kế, không phải một số đo.

## Evidence

Ngày chạy: 2026-12-12, Git Bash trên Windows 10. Mọi lệnh công cụ qua `mise exec --`. Các lệnh tìm dưới đây chỉ in tên file và số dòng khớp (`git grep -c`) hoặc không in gì; mẫu tìm viết ở dạng chung, không chứa con số đã gỡ.

### Tìm lại sau khi sửa

Chạy trên cây làm việc của nhánh, kể cả file chưa theo dõi (`--untracked`), sau khi viết bản ghi này:

```text
$ git grep --untracked -c -E '[0-9]+ giờ (mỗi|một|của một) tuần|[0-9]+ giờ trong kế hoạch|giờ[/]tuần|hours? (per|a) week'; echo "exit=$?"
exit=1
$ git grep --untracked -c -E '\b[A-Za-z]:\\[A-Za-z]'; echo "exit=$?"
exit=1
$ git grep --untracked -c -E '(ổ|Ổ) (đĩa )?[CD]\b'; echo "exit=$?"
exit=1
$ git grep --untracked -c -E '^[CD] +[0-9]|[0-9]+\.[0-9]+GB|ext4\.vhdx.*byte|^(Images|Containers|Local Volumes|Build Cache) +[0-9]|server=[0-9]' -- changes docs CLAUDE.md README.md; echo "exit=$?"
exit=1
$ git grep --untracked -c -E 'Git Bash [0-9]|bash [0-9]\.[0-9]|Java [0-9]+ và (một )?Maven [0-9]|Node [0-9]+, Java [0-9]+|lefthook in .v[0-9]'; echo "exit=$?"
exit=1
```

`exit=1` của `git grep` nghĩa là không file nào khớp. Mẫu số đo GB dạng có dấu phẩy thập phân không nằm trong lệnh thứ tư vì nó khớp với giá AWS của 0024 và dung lượng công cụ mise tải về trong `setup-machine.md`, cả hai được giữ; lần chạy riêng của mẫu đó:

```text
$ git grep --untracked -c -E '[0-9]+,[0-9]+ GB' -- changes docs CLAUDE.md README.md
docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md:2
docs/how-to/setup-machine.md:1
```

Lệnh đo chỗ trống còn ở ba file, như quyết định cho phép; dòng thứ tư là bản ghi này (lệnh tìm ở mục này và ở mục "Sửa sau vòng soát", và mục "Chủ dự án cần biết"). Đầu ra dưới đây là của lần chạy lại ở vòng sửa sau vòng soát:

```text
$ git grep --untracked -c 'Get-PSDrive C,D'
changes/stage-0/plan.md:1
changes/stage-0/stage-record.md:1
changes/stage-0/units/01-disk-gate.md:1
changes/stage-0/units/14-generalize-owner-info.md:4
```

Năm mẫu đầu chạy trên commit gốc `eaa22fd`, để thấy chúng bắt được đúng các chỗ đã sửa (chỉ đếm, theo thứ tự lệnh ở trên):

```text
$ for p in <năm mẫu ở trên>; do echo "-- mẫu"; git grep -c -E "$p" eaa22fd | sed 's/^eaa22fd://'; done
-- mẫu 1 (số giờ mỗi tuần)
changes/00-overall/design.md:2
changes/stage-0/plan.md:1
docs/architecture/02-architecture-constraints.md:1
docs/architecture/09-decisions/0003-deep-java-core-thin-satellites.md:1
docs/architecture/09-decisions/0005-one-money-flow-first.md:3
docs/architecture/09-decisions/0015-no-scope-cuts-when-late.md:1
-- mẫu 2 (đường dẫn có ký tự ổ)
changes/stage-0/plan.md:1
changes/stage-0/units/02-repo-skeleton.md:3
docs/how-to/setup-machine.md:3
-- mẫu 3 (ký tự ổ dùng để tả ổ)
changes/00-overall/design.md:2
changes/stage-0/plan.md:2
changes/stage-0/stage-record.md:4
changes/stage-0/units/01-disk-gate.md:5
changes/stage-0/units/12-close-stage.md:1
docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md:1
docs/how-to/setup-machine.md:2
-- mẫu 4 (đầu ra đo ổ đĩa và Docker)
changes/stage-0/stage-record.md:6
changes/stage-0/units/01-disk-gate.md:8
-- mẫu 5 (phiên bản phần mềm có trên máy)
changes/stage-0/units/02-repo-skeleton.md:3
changes/stage-0/units/10-arc42-c4.md:2
docs/how-to/setup-machine.md:1
```

Lệnh thật in nguyên mẫu sau `--`; ở đây thay bằng số thứ tự và tên mẫu cho gọn. Mẫu 1 chạy lại trên commit gốc sau khi đổi dấu gạch chéo trong nhánh "giờ, gạch chéo, tuần" của mẫu thành một lớp ký tự (để mẫu không tự khớp với bản ghi này) cho cùng sáu file.

### Kiểm tra an toàn công khai và markdownlint với chỗ giữ

```text
$ bash scripts/check-public-safety.sh
public-safety: no violations
```

markdownlint chạy trong `check.sh` (dòng `Summary: 0 issues in 0 files` ở dưới). Chỗ giữ `<tools-dir>` chỉ nằm trong dấu code hoặc khối code, nên luật MD033 (HTML trong dòng) không bắt, và trang web tài liệu không hiểu nó là thẻ HTML.

### `check.sh`

Chạy trên cây làm việc của nhánh trước commit đầu, khi mọi file của đơn vị đã có (dòng `==` và dòng kết quả của từng bước; đầu ra khác lược đi):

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
docs-tools check: ok, 122 topic and lab pages, 11 features, 49 other pages, 25 generated files up to date
== c4: diagrams match the Structurizr model
c4.sh: docs/architecture/c4-views.md matches the model
== docs site: build
  Cache:             0/1 hit (0%)
== all checks passed
exit=0 elapsed=276s
```

Bước build trang web tài liệu chạy thật (không lấy từ cache), nên trang có chỗ giữ `<tools-dir>` (`docs/how-to/setup-machine.md`) được dựng lại và không lỗi.

## Commit và CI

Pull request: <https://github.com/TungPH7/wallet-platform/pull/14>.

Các commit, theo thứ tự:

- `2dc6982` docs: generalize owner and machine details in tracked files (mọi sửa của đơn vị và bản ghi này).
- `9a8547d` docs: record PR and CI for unit 14 (pull request và kết quả CI vào bản ghi này, bản ghi chặng và dòng "Sửa sau khi duyệt" của thiết kế).
- `e61af78` docs: apply review fixes for unit 14 (mục [Sửa sau vòng soát](#sửa-sau-vòng-soát)).
- Commit sau: ghi kết quả CI của `e61af78` vào bản ghi này và bản ghi chặng.

| Commit | Lần chạy CI | `check` | `gitleaks` |
| --- | --- | --- | --- |
| `2dc6982` | [48943506653](https://github.com/TungPH7/wallet-platform/actions/runs/48943506653) | đạt, 2 phút 1 giây | đạt, 6 giây |
| `9a8547d` | [48944015656](https://github.com/TungPH7/wallet-platform/actions/runs/48944015656) | đạt, 2 phút 1 giây | đạt, 8 giây |
| `e61af78` | [48949273127](https://github.com/TungPH7/wallet-platform/actions/runs/48949273127) | đạt, 2 phút 22 giây | đạt, 7 giây |

```text
$ gh pr checks 14 --watch
gitleaks  pass  6s  https://github.com/TungPH7/wallet-platform/actions/runs/48943506653/job/150533798491
check  pass  2m1s  https://github.com/TungPH7/wallet-platform/actions/runs/48943506653/job/150533798196
```

Dấu tab giữa các cột của `gh pr checks` được thay bằng dấu cách để qua markdownlint.

`bash scripts/check.sh` trên cây của `9a8547d`, trước khi đẩy: thoát 0 sau 111 giây, `public-safety: no violations`, markdownlint `Summary: 0 issues in 0 files`, `55 tasks: 55 succeeded, 51 cached`, dòng cuối `== all checks passed`. `check.sh` của `e61af78` ở mục "Sửa sau vòng soát". Kết quả CI của commit ghi bảng này xem ở trang pull request.

## Sửa sau vòng soát

Vòng soát độc lập ở commit `9a8547d` kết luận quyết định đã được áp và không gỡ nhầm thứ cần giữ, nhưng tìm một bằng chứng không lặp lại được và các chỗ sót nhỏ liệt kê dưới đây.

- **Bằng chứng không lặp lại được.** Lệnh tìm số giờ mỗi tuần ở mục Evidence ghi `exit=1`, nhưng ở `9a8547d` nó khớp một dòng của chính bản ghi này: câu giải thích về mẫu 1 (viết sau lần chạy lệnh tìm) chứa nguyên văn chuỗi mà mẫu bắt. Câu đó nay tả thay đổi bằng lời; mọi lệnh tìm của bản ghi được chạy lại, kết quả ở dưới. Mô tả pull request được sửa theo.
- **Chỗ sót đã sửa:**
  - Bản ghi đơn vị 13: kích thước và số file của cache Nx cũ, kích thước bản Nx trong thư mục tạm và số mục của thư mục đó, tất cả nằm trong thư mục người dùng, thay bằng lời so sánh (cache cũ không đổi, không có gì mới dưới thư mục người dùng); kích thước cache trong repo giữ. Thêm một ghi chú ở F5b rằng danh sách theo số dòng ở điều 9 đã được thay bằng quyết định ngày 2026-12-12.
  - Bản ghi đơn vị 01 và bản ghi chặng: lần đo hai ghi "Đạt", bỏ lời tả khoảng cách tới ngưỡng.
  - `CLAUDE.md` và Global Constraints của kế hoạch chặng 1 (mục "Số đo của máy", nơi liệt kê điều không bao giờ ghi vào file được theo dõi): thêm quy tắc số giờ mỗi tuần chỉ được viết là quỹ giờ mỗi tuần có hạn, giữ ngoài repo.
  - Bản ghi chặng: "chưa review đơn vị 04 đến 13" thành "04 đến 14" (đơn vị 14 cũng chưa được review); câu mở đầu của "Chủ dự án cần quyết" giữ phạm vi 01 đến 13 của danh sách gốc và thêm rằng bản ghi đơn vị 14 không để lại điều chờ quyết mới.
  - Kế hoạch chặng 0, Task 1 Step 3: viết lại thành ghi lệnh và kết quả so với ngưỡng, thay cho câu "dán nguyên kết quả" rồi đảo lại trong ngoặc.
  - `setup-machine.md` mục 2: bỏ câu "mise tạo thư mục khi cài" (không có nguồn), thay bằng bảo người đọc tạo thư mục trước; bảng "Lần chạy thành công gần nhất" bỏ cột phiên bản mise.
  - Bản ghi đơn vị 02: bỏ đầu ra của `mise --version`, thay bằng một câu nói mise đã được cài và có trên PATH. Phiên bản mise còn ở ba chỗ nó là nguồn của một kết quả `--help` hay `mise registry` (0021, 0023, mục Nguồn của `setup-machine.md`); câu ở mục "Từng nhóm" phía trên nói phiên bản mise không đổi là đúng với lúc đó, nay chỉ còn đúng với ba chỗ này. ([Đơn vị 15](15-build-first-mode.md) gỡ nốt ba chỗ này và sửa câu đó.)
  - Mẫu bản ghi đơn vị và `work-with-the-agent.md` (hai chỗ): đòi kết quả thật của lệnh, trừ đầu ra có số đo của máy, được tóm thành kết quả so với ngưỡng.

Lệnh tìm chạy lại trên cây làm việc sau khi viết mục này (nội dung đúng như commit sửa):

```text
$ git grep --untracked -c -E '[0-9]+ giờ (mỗi|một|của một) tuần|[0-9]+ giờ trong kế hoạch|giờ[/]tuần|hours? (per|a) week'; echo "exit=$?"
exit=1
$ git grep --untracked -c -E '\b[A-Za-z]:\\[A-Za-z]'; echo "exit=$?"
exit=1
$ git grep --untracked -c -E '(ổ|Ổ) (đĩa )?[CD]\b'; echo "exit=$?"
exit=1
$ git grep --untracked -c -E '^[CD] +[0-9]|[0-9]+\.[0-9]+GB|ext4\.vhdx.*byte|^(Images|Containers|Local Volumes|Build Cache) +[0-9]|server=[0-9]' -- changes docs CLAUDE.md README.md; echo "exit=$?"
exit=1
$ git grep --untracked -c -E 'Git Bash [0-9]|bash [0-9]\.[0-9]|Java [0-9]+ và (một )?Maven [0-9]|Node [0-9]+, Java [0-9]+|lefthook in .v[0-9]'; echo "exit=$?"
exit=1
$ git grep --untracked -c -E '[0-9]+,[0-9]+ GB' -- changes docs CLAUDE.md README.md
docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md:2
docs/how-to/setup-machine.md:1
$ git grep --untracked -c 'Get-PSDrive C,D'
changes/stage-0/plan.md:1
changes/stage-0/stage-record.md:1
changes/stage-0/units/01-disk-gate.md:1
changes/stage-0/units/14-generalize-owner-info.md:4
```

Số lần khớp của bản ghi này gồm cả lệnh chép lại ở mục này; đầu ra ở mục Evidence đã được cập nhật theo lần chạy lại.

Hai lệnh mới cho các chỗ sót, mỗi lệnh chạy trên cây làm việc rồi trên `9a8547d`:

```text
$ git grep --untracked -c -E 'HOME/\.nx/[^ ]+ +[0-9]+KB|có [0-9]+ mục|khoảng [0-9]+ MB|gần ngưỡn[g]' -- changes/stage-0; echo "exit=$?"
exit=1
$ git grep -c -E '<cùng mẫu>' 9a8547d -- changes/stage-0
9a8547d:changes/stage-0/stage-record.md:1
9a8547d:changes/stage-0/units/01-disk-gate.md:1
9a8547d:changes/stage-0/units/13-final-review-fixes.md:9
$ git grep --untracked -c '2026\.12\.4'
docs/architecture/09-decisions/0021-lightweight-kubernetes-k3s-and-k3d.md:1
docs/architecture/09-decisions/0023-terraform-for-infrastructure-as-code.md:1
docs/how-to/setup-machine.md:1
$ git grep -c '2026\.12\.4' 9a8547d
9a8547d:changes/stage-0/units/02-repo-skeleton.md:1
9a8547d:docs/architecture/09-decisions/0021-lightweight-kubernetes-k3s-and-k3d.md:1
9a8547d:docs/architecture/09-decisions/0023-terraform-for-infrastructure-as-code.md:1
9a8547d:docs/how-to/setup-machine.md:2
```

Mẫu `khoảng [0-9]+ MB` chỉ chạy trên `changes/stage-0`, vì ở `docs/` và kế hoạch chặng 1 nó khớp kích thước image và file giá AWS, là thứ của dự án.

`check.sh` chạy lại trên cây làm việc của vòng sửa, trước commit sửa (dòng `==` và dòng kết quả của từng bước; đầu ra khác lược đi):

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
docs-tools check: ok, 122 topic and lab pages, 11 features, 49 other pages, 25 generated files up to date
== c4: diagrams match the Structurizr model
c4.sh: docs/architecture/c4-views.md matches the model
== docs site: build
  Cache:             0/1 hit (0%)
== all checks passed
exit=0 elapsed=184s
```

## Docs touched

- `CLAUDE.md`: một dòng mới ở "Ràng buộc chung", gồm cả quy tắc về số giờ mỗi tuần.
- `changes/_templates/review-unit.md` và `docs/how-to/work-with-the-agent.md`: ngoại lệ cho đầu ra có số đo của máy.
- `changes/stage-0/units/13-final-review-fixes.md`: kích thước cache Nx trong thư mục người dùng, ghi chú ở F5b.
- `changes/00-overall/design.md`: mục 3, 4.4, 13 điều 19; dòng mới trong "Sửa sau khi duyệt".
- `changes/stage-0/plan.md`: câu về giờ review của 12 task; Task 1 Step 1 và Step 3; Task 2 Step 1.
- `changes/stage-0/stage-record.md`: dòng đơn vị 01 và dòng đơn vị 14 của bảng; mục "Chỗ trống ổ đĩa"; một gạch đầu dòng ở "Chặng 0 cho thấy …"; điều 9 của "Chủ dự án cần quyết".
- `changes/stage-0/units/01-disk-gate.md`, `02-repo-skeleton.md`, `10-arc42-c4.md`, `12-close-stage.md`: như mục trên.
- `changes/stage-1/plan.md`: Global Constraints, Task 1 Step 2, Task 24 (Produces của `disk-usage`), lựa chọn 16.
- `docs/architecture/02-architecture-constraints.md`, `docs/architecture/09-decisions/0003-…`, `0005-…`, `0015-…`, `0020-…`: như mục trên.
- `docs/how-to/setup-machine.md`: mục 2 và bảng "Lần chạy thành công gần nhất".
- `mise exec -- pnpm docs:gen`: `docs-tools gen: 0 file(s) written, 25 up to date` (không trang nào đổi tiêu đề hay trạng thái).

## Self-check questions

1. Một cổng chất lượng ghi "đạt, trên ngưỡng 15 GB" thay cho số đo. Bằng chứng đó đủ cho điều gì, và thiếu cho điều gì (ví dụ khi cần biết chỗ trống đang giảm nhanh tới đâu để quyết dọn)? Số đo thật đi đâu theo quy tắc mới?
2. Gỡ một chuỗi khỏi file hiện hành không xoá nó khỏi repo công khai. Nêu hai cách người ngoài vẫn đọc được văn bản cũ, và vì sao viết lại lịch sử một repo đã có pull request đã merge lại tốn kém.
3. Vì sao chỗ giữ `<tools-dir>` phải nằm trong dấu code, xét cả markdownlint lẫn trang web tài liệu đọc `.md` theo CommonMark?
4. "Một lát chạy trong khoảng 8 GB bộ nhớ" ở lại, còn tổng bộ nhớ của máy thì không. Phân biệt hai loại con số đó; và vì sao "cách ngưỡng bao nhiêu" cũng phải bỏ dù nó không phải số đo trực tiếp?

## Owner result

Chưa có.

## Review hours

Chưa có.
