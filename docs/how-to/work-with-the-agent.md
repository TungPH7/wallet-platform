---
title: "Làm việc cùng agent: chặng, đơn vị review, pull request, số giờ"
---

Trang này mô tả cách chủ dự án và AI coding agent làm việc cùng nhau trong repo: một chặng đi qua những bước nào, một đơn vị review gồm gì và khi nào xong, chủ dự án review một pull request ra sao, và số giờ review được ghi thế nào. Nguồn là thiết kế tổng mục 10 ([design.md](../../changes/00-overall/design.md)) và kế hoạch chặng 0 ([plan.md](../../changes/stage-0/plan.md)). Quy tắc mà agent phải theo trong mỗi phiên nằm ở file hướng dẫn cho agent [CLAUDE.md](../../CLAUDE.md) ở gốc repo.

Toàn bộ code do agent viết. Chủ dự án review và kiểm chứng. Vì vậy thước đo của mục tiêu học là lượng công việc đã được review và giải thích được, không phải lượng code được sinh ra (thiết kế mục 1).

Từ ngày 2026-12-26, agent xây xong mọi chặng rồi chủ dự án mới review theo từng chặng, với một điểm dừng sau chặng 1. Quyết định, các phương án đã xét và cái giá ở [0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md).

## Vòng đời một chặng

Mỗi chặng đi qua năm bước (thiết kế mục 10.2):

| Bước | Làm gì | Để lại gì |
| --- | --- | --- |
| 1. Làm rõ yêu cầu | Agent liệt kê các câu hỏi còn mở của chặng, chọn câu trả lời cho từng câu trong phạm vi thiết kế, rồi làm tiếp, không chờ chủ dự án. Ý kiến của chủ dự án đến ở điểm dừng sau chặng 1, khi review, hoặc bất cứ lúc nào chủ dự án đưa ra | Danh sách câu hỏi và câu trả lời đã chọn, trong `changes/<chặng>/`; câu đáng kể thành trang quyết định `proposed` |
| 2. Thiết kế | Agent viết thiết kế; mọi lựa chọn công nghệ được tra tài liệu chính thức trước khi quyết và ghi nguồn; lựa chọn đáng kể thành trang quyết định `proposed`, và việc xây đi theo trang đó | Thiết kế trong `changes/` (thiết kế tổng: `changes/00-overall/design.md`) |
| 3. Kế hoạch | Agent chia chặng thành các task; mỗi task là một đơn vị review, có bước làm, lệnh kiểm tra và kết quả mong đợi. Kế hoạch được soát độc lập rồi thực hiện, không chờ chủ dự án duyệt | Kế hoạch trong `changes/<chặng>/plan.md` |
| 4. Xây | Các task làm lần lượt: mỗi task một nhánh, một pull request, một bản ghi đơn vị review, vòng soát độc lập và CI trước khi merge. Cuối chặng có vòng soát cho cả chặng | Code, tài liệu, trang quyết định, bản ghi trong `changes/<chặng>/units/`; bản ghi chặng, hướng dẫn học `changes/stage-<n>/study-guide.md`, tag `stage-<n>-built` |
| 5. Review | Chủ dự án học và tự kiểm theo từng chặng, sau khi mọi chặng đã xây | Kết quả tự kiểm và số giờ trong bản ghi đơn vị |

Một chặng "đã xây" khi xong bước 4; nó "đóng" chỉ khi chủ dự án đã review nó (thiết kế mục 10.1).

Lựa chọn đáng kể ở bước 2 hoặc 4 được ghi thành trang quyết định trong [docs/architecture/09-decisions/](../architecture/09-decisions/README.md), theo [0001](../architecture/09-decisions/0001-record-decisions-with-madr.md).

Trang quyết định do agent viết giữ trạng thái `proposed`; chỉ chủ dự án đổi nó sang `accepted` hoặc `rejected`. Trang bị bác về sau thì phần việc liên quan được làm lại lúc đó.

Bản ghi chặng ghi các mốc theo git, việc còn mở, và danh sách quyết định mà phiên điều phối đã đưa ra khi một bước kiểm tra không cho kết quả mong đợi: quyết gì, vì sao, cái giá nếu sai. Số tuần thực tế, số tuần lệch và ngày kết thúc dự kiến mới được tính khi chủ dự án review (thiết kế mục 11.3, [0015](../architecture/09-decisions/0015-no-scope-cuts-when-late.md)).

## Điểm dừng sau chặng 1

Khi chặng 1 đã xây, agent dừng. Chủ dự án chạy demo chuyển tiền và đọc một trang tóm tắt của chặng, khoảng một giờ; đây không phải là review từng task. Chặng 2 không bắt đầu khi chủ dự án chưa nói làm tiếp. Các chặng sau không có điểm dừng như vậy, nhưng agent vẫn dừng và hỏi ở các việc mà thiết kế mục 10.3 liệt kê, ví dụ chi vượt trần AWS hay tài khoản phải đứng tên chủ dự án.

Chủ dự án hỏi tiến độ lúc nào cũng được; phiên điều phối trả lời theo ba trạng thái (đã merge, đã soát độc lập, chủ dự án đã review) và các vấn đề còn mở.

## Một đơn vị review

Một đơn vị review đủ nhỏ để chủ dự án review trong một lần ngồi không quá 2 giờ (thiết kế mục 10.1). Mỗi đơn vị giao kèm:

- Thay đổi gì và vì sao, kèm trang quyết định nếu có lựa chọn đáng kể.
- Bằng chứng nó chạy đúng: kết quả test, số đo, ảnh chụp. Mỗi bằng chứng là lệnh đã chạy và kết quả thật của nó (đầu ra có số đo của máy thì tóm thành kết quả so với ngưỡng); bước nào chưa chạy thì ghi "chưa chạy".
- Cập nhật các trang tài liệu mà nó chạm tới (tính năng, kiến thức, đường đi của yêu cầu).
- Vài câu hỏi kiểu phỏng vấn cho phần kiến thức mới.

Tất cả nằm trong một bản ghi `changes/<chặng>/units/<NN>-<tên-ngắn>.md`, chép từ mẫu [review-unit.md](../../changes/_templates/review-unit.md). Mẫu có tám mục, tên giữ tiếng Anh: `Unit`, `Pull request`, `What changed and why`, `Evidence`, `Docs touched`, `Self-check questions`, `Owner result`, `Review hours`. Agent điền sáu mục đầu; hai mục cuối là của chủ dự án, agent ghi "Chưa có".

Một đơn vị ở trạng thái "Đã xây và kiểm chứng" khi đã merge theo quy tắc merge ở mục dưới. Nó ở trạng thái "Chủ dự án đã review", tức là xong theo thiết kế mục 10.1, khi đủ bốn điều:

1. Qua mọi cổng chất lượng: lint, test, độ phủ test, build. Trong repo hiện nay, cổng chất lượng là `bash scripts/check.sh` thoát 0 trên máy, và hai job `check`, `gitleaks` của CI qua trên commit mới nhất. Độ phủ test của Java là một bước của `check.sh` ([0028](../architecture/09-decisions/0028-test-coverage-gate.md)); TypeScript chưa được đo.
2. Bằng chứng có đủ trong bản ghi.
3. Tài liệu đã cập nhật.
4. Chủ dự án tự trả lời được các câu hỏi tự kiểm.

Merge chưa phải là xong theo nghĩa này, nhưng đơn vị và chặng sau không chờ điều 4 (thiết kế mục 10.3).

## Cách chủ dự án review

Theo thiết kế mục 10.3: agent làm task commit, đẩy nhánh và mở pull request, nhưng không tự merge. Phiên điều phối merge bằng merge commit khi đủ hai điều kiện: vòng soát độc lập kết luận đạt, và hai kiểm tra bắt buộc `check`, `gitleaks` qua trên commit mới nhất. Nhánh `main` được bảo vệ, nên không ai đẩy thẳng lên đó được.

Chủ dự án review theo từng chặng, sau khi mọi chặng đã xây. Với mỗi chặng: checkout tag `stage-<n>-built` để có hệ thống đúng như nó ở chặng đó, rồi theo `changes/stage-<n>/study-guide.md` (thứ tự đọc, chạy gì, đọc bản ghi đơn vị và trang quyết định nào, các câu hỏi tự kiểm). Mọi hướng dẫn học theo cùng một mẫu, [study-guide.md](../../changes/_templates/study-guide.md); hiện có hướng dẫn của [chặng 0](../../changes/stage-0/study-guide.md).

Các bước chủ dự án làm cho mỗi đơn vị mà hướng dẫn học nêu:

1. Đọc mô tả pull request. Mô tả viết bằng tiếng Việt, gồm thay đổi gì, bằng chứng, và mục những điều chủ dự án cần xem trước (chỗ khác với kế hoạch, lựa chọn cần đồng ý).
2. Mở bản ghi đơn vị. Đọc `What changed and why`, rồi đối chiếu `Evidence`: mỗi kết luận "đạt" phải có lệnh và kết quả thật đi kèm, trừ đầu ra có số đo của máy, được tóm thành kết quả so với ngưỡng.
3. Đọc trang quyết định mà đơn vị liên kết, nếu có; xem phần phương án đã loại và lý do loại.
4. Xem kết quả CI trên pull request (`gh pr checks <số>`), hoặc chạy lại `bash scripts/check.sh` trên máy.
5. Trả lời các câu hỏi ở `Self-check questions` mà không nhìn code. Câu nào chưa trả lời được thì đọc lại phần liên quan, hoặc hỏi agent giải thích.
6. Ghi vào `Owner result`: câu nào trả lời được, câu nào chưa, đơn vị đạt hay chưa đạt. Ghi số giờ vào `Review hours`.
7. Với trang quyết định còn `proposed`: chấp nhận hoặc bác. Trang bị bác thì phần việc liên quan được làm lại qua đơn vị mới.

Chỗ sai tìm thấy sau khi merge cũng được sửa qua một pull request mới, vì `main` được bảo vệ.

## Cách ghi số giờ

- Mục `Review hours` của bản ghi đơn vị ghi số giờ review thật của chủ dự án cho đơn vị đó, viết số thập phân với dấu phẩy, ví dụ `1,5`. Chưa review thì ghi "Chưa có"; mọi đơn vị ở trạng thái này cho tới khi chủ dự án review chặng của nó.
- Số giờ là thời gian chủ dự án làm các bước ở mục trên cho đơn vị đó.
- Agent không đoán hay điền thay số giờ.
- Số giờ thật là nguồn để tính lại lịch: khi chủ dự án review, số giờ thực tế cho một đơn vị review được đo và lịch được tính lại (thiết kế mục 11.3). Việc xây không chờ số này.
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

Pull request #2 đã được merge vào `main`. Theo định nghĩa ở mục "Một đơn vị review", đơn vị 04 đã xây và kiểm chứng, và chưa ở trạng thái "Chủ dự án đã review" cho tới khi chủ dự án trả lời ba câu hỏi tự kiểm và ghi kết quả vào bản ghi.
