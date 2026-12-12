---
title: "Làm việc cùng agent: chặng, đơn vị review, pull request, số giờ"
---

Trang này mô tả cách chủ dự án và AI coding agent làm việc cùng nhau trong repo: một chặng đi qua những bước nào, một đơn vị review gồm gì và khi nào xong, chủ dự án review một pull request ra sao, và số giờ review được ghi thế nào. Nguồn là thiết kế tổng mục 10 ([design.md](../../changes/00-overall/design.md)) và kế hoạch chặng 0 ([plan.md](../../changes/stage-0/plan.md)). Quy tắc mà agent phải theo trong mỗi phiên nằm ở file hướng dẫn cho agent [CLAUDE.md](../../CLAUDE.md) ở gốc repo.

Toàn bộ code do agent viết. Chủ dự án review và kiểm chứng. Vì vậy thước đo tiến độ là lượng công việc đã được review và giải thích được, không phải lượng code được sinh ra (thiết kế mục 1).

## Vòng đời một chặng

Mỗi chặng đi qua năm bước (thiết kế mục 10.2):

| Bước | Làm gì | Để lại gì |
| --- | --- | --- |
| 1. Trao đổi | Chủ dự án và agent làm rõ yêu cầu của chặng; câu hỏi còn mở được ghi lại | Câu trả lời của chủ dự án, ghi vào thiết kế |
| 2. Thiết kế | Agent viết thiết kế; mọi lựa chọn công nghệ được tra tài liệu chính thức trước khi quyết và ghi nguồn; chủ dự án duyệt | Thiết kế trong `changes/` (thiết kế tổng: `changes/00-overall/design.md`) |
| 3. Kế hoạch | Agent chia chặng thành các task; mỗi task là một đơn vị review, có bước làm, lệnh kiểm tra và kết quả mong đợi | Kế hoạch trong `changes/<chặng>/plan.md` |
| 4. Xây | Mỗi task một nhánh, một pull request, một bản ghi đơn vị review | Code, tài liệu, trang quyết định, bản ghi trong `changes/<chặng>/units/` |
| 5. Review | Vòng soát độc lập, CI, rồi chủ dự án tự kiểm từng đơn vị | Kết quả tự kiểm và số giờ trong bản ghi đơn vị |

Lựa chọn đáng kể ở bước 2 hoặc 4 được ghi thành trang quyết định trong [docs/architecture/09-decisions/](../architecture/09-decisions/README.md), theo [0001](../architecture/09-decisions/0001-record-decisions-with-madr.md).

Cuối mỗi chặng, agent ghi số tuần thực tế, số tuần lệch và ngày kết thúc dự kiến mới của cả dự án vào `changes/<chặng>/` (thiết kế mục 11.3, [0015](../architecture/09-decisions/0015-no-scope-cuts-when-late.md)).

## Một đơn vị review

Một đơn vị review đủ nhỏ để chủ dự án review trong một lần ngồi không quá 2 giờ (thiết kế mục 10.1). Mỗi đơn vị giao kèm:

- Thay đổi gì và vì sao, kèm trang quyết định nếu có lựa chọn đáng kể.
- Bằng chứng nó chạy đúng: kết quả test, số đo, ảnh chụp. Mỗi bằng chứng là lệnh đã chạy và kết quả thật của nó (đầu ra có số đo của máy thì tóm thành kết quả so với ngưỡng); bước nào chưa chạy thì ghi "chưa chạy".
- Cập nhật các trang tài liệu mà nó chạm tới (tính năng, kiến thức, đường đi của yêu cầu).
- Vài câu hỏi kiểu phỏng vấn cho phần kiến thức mới.

Tất cả nằm trong một bản ghi `changes/<chặng>/units/<NN>-<tên-ngắn>.md`, chép từ mẫu [review-unit.md](../../changes/_templates/review-unit.md). Mẫu có tám mục, tên giữ tiếng Anh: `Unit`, `Pull request`, `What changed and why`, `Evidence`, `Docs touched`, `Self-check questions`, `Owner result`, `Review hours`. Agent điền sáu mục đầu; hai mục cuối là của chủ dự án, agent ghi "Chưa có".

Một đơn vị xong khi đủ bốn điều (thiết kế mục 10.1):

1. Qua mọi cổng chất lượng: lint, test, độ phủ test, build. Trong repo hiện nay, cổng chất lượng là `bash scripts/check.sh` thoát 0 trên máy, và hai job `check`, `gitleaks` của CI qua trên commit mới nhất. Độ phủ test chưa được đo: `check.sh` chưa có bước nào cho nó.
2. Bằng chứng có đủ trong bản ghi.
3. Tài liệu đã cập nhật.
4. Chủ dự án tự trả lời được các câu hỏi tự kiểm.

Merge chưa phải là xong: việc chưa được chủ dự án review không được tính là xong (thiết kế mục 10.3).

## Cách chủ dự án review một pull request

Theo thiết kế mục 10.3: agent làm task commit, đẩy nhánh và mở pull request, nhưng không tự merge. Phiên điều phối merge bằng merge commit khi đủ hai điều kiện: vòng soát độc lập kết luận đạt, và hai kiểm tra bắt buộc `check`, `gitleaks` qua trên commit mới nhất. Chủ dự án review và tự kiểm sau khi merge, dựa trên bản ghi đơn vị. Nhánh `main` được bảo vệ, nên không ai đẩy thẳng lên đó được.

Các bước chủ dự án làm cho mỗi đơn vị:

1. Đọc mô tả pull request. Mô tả viết bằng tiếng Việt, gồm thay đổi gì, bằng chứng, và mục những điều chủ dự án cần xem trước (chỗ khác với kế hoạch, lựa chọn cần đồng ý).
2. Mở bản ghi đơn vị. Đọc `What changed and why`, rồi đối chiếu `Evidence`: mỗi kết luận "đạt" phải có lệnh và kết quả thật đi kèm, trừ đầu ra có số đo của máy, được tóm thành kết quả so với ngưỡng.
3. Đọc trang quyết định mà đơn vị liên kết, nếu có; xem phần phương án đã loại và lý do loại.
4. Xem kết quả CI trên pull request (`gh pr checks <số>`), hoặc chạy lại `bash scripts/check.sh` trên máy.
5. Trả lời các câu hỏi ở `Self-check questions` mà không nhìn code. Câu nào chưa trả lời được thì đọc lại phần liên quan, hoặc hỏi agent giải thích.
6. Ghi vào `Owner result`: câu nào trả lời được, câu nào chưa, đơn vị đạt hay chưa đạt. Ghi số giờ vào `Review hours`.

Chỗ sai tìm thấy sau khi merge cũng được sửa qua một pull request mới, vì `main` được bảo vệ.

## Cách ghi số giờ

- Mục `Review hours` của bản ghi đơn vị ghi số giờ review thật của chủ dự án cho đơn vị đó, viết số thập phân với dấu phẩy, ví dụ `1,5`. Chưa review thì ghi "Chưa có".
- Số giờ là thời gian chủ dự án làm các bước ở mục trên cho đơn vị đó.
- Agent không đoán hay điền thay số giờ.
- Số giờ thật là nguồn để tính lại lộ trình: sau chặng 1, số giờ thực tế cho một đơn vị review được đo và các chặng sau được tính lại (thiết kế mục 11.3).
- Bản ghi phiên làm việc thô của agent không đưa vào repo (thiết kế mục 10.1); bản ghi đơn vị là phần bằng chứng về quy trình.

## Ví dụ thật: đơn vị 04

Đơn vị 04 là Task 4 của kế hoạch chặng 0: nửa đầu của `tools/docs-tools`, đọc và kiểm tra phần khai báo đầu file. Bản ghi: [04-docs-tools-frontmatter.md](../../changes/stage-0/units/04-docs-tools-frontmatter.md). Pull request: <https://github.com/TungPH7/wallet-platform/pull/2>.

Đơn vị này có đủ các phần ở trên:

- **Nhánh và commit.** Nhánh `stage-0/04-docs-tools-frontmatter`, tạo từ `stage-0/03-ci` vì pull request #1 chưa được merge; commit chính `95f1eb2` feat(docs-tools): parse and validate document front matter. Mô tả pull request ghi nó "xếp chồng trên #1" và sẽ đổi đích sang `main` sau khi #1 được merge.
- **Thay đổi và vì sao.** Bản ghi liệt kê từng file (`types.ts`, `frontmatter.ts`, `validate.ts`, cấu hình, bước mới trong `check.sh`), rồi "Ba chỗ khác với câu chữ của task, mỗi chỗ có lý do": TypeScript ghim ở 6.0.3 thay vì `latest` (7.0.2) vì `typescript-eslint` từ chối nạp; thêm `@eslint/js@10.0.1`; `allowBuilds.esbuild: false`.
- **Bằng chứng.** Mỗi bước có lệnh và kết quả: test viết trước chạy đỏ (`Error: Cannot find module './frontmatter'`), rồi xanh (`Tests  5 passed (5)`); toàn bộ `Tests  31 passed (31)`; `bash scripts/check.sh` thoát 0; CI trên Linux `check pass` và `gitleaks pass` ở commit `95f1eb2`. Bản ghi còn có lần "phá thử" mã để chứng minh các test ngoài task bắt được lỗi thật.
- **Điều chủ dự án cần xem.** Mô tả pull request có mục "Chủ dự án cần xem" gồm năm điểm, mở đầu bằng "TypeScript ghim ở 6.0.3, không phải 7.0.2 (`latest`)... Đây là quyết định cần chủ dự án đồng ý".
- **Câu hỏi tự kiểm.** Ba câu: vì sao tách `build_status` và `learn_status`; NFC và NFD khác nhau thế nào khi so sánh và sắp xếp tiêu đề; vì sao trạng thái chỉ ghi ở một nơi.
- **Kết quả tự kiểm và số giờ.** `Owner result` và `Review hours` đều ghi "Chưa có".

Pull request #2 đã được merge vào `main`. Theo định nghĩa ở mục "Một đơn vị review", đơn vị 04 chưa xong cho tới khi chủ dự án trả lời ba câu hỏi tự kiểm và ghi kết quả vào bản ghi.
