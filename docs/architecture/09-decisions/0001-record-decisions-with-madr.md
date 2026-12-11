---
title: "0001. Ghi quyết định đáng kể thành trang riêng theo mẫu MADR"
status: accepted
date: 2026-12-11
decision-makers: chủ dự án
---

## Context and Problem Statement

Dự án dài nhiều chặng, toàn bộ code do agent viết và chủ dự án review. Sau vài tháng, câu hỏi "vì sao chọn cái này mà không chọn cái kia" phải trả lời được bằng tài liệu, không bằng trí nhớ; người đọc từ bên ngoài cũng cần thấy chiều sâu của các quyết định (bộ bằng chứng ở mốc tuần 13, thiết kế tổng mục 11.2). Cần một cách ghi quyết định cố định cho cả repo.

Thiết kế tổng mục 9.2 điểm 8: "Mỗi quyết định đáng kể có một trang ghi cả phương án đã loại và lý do loại." Mục 9.1 đặt các trang này ở `docs/architecture/09-decisions/` "theo mẫu MADR". Cả mục 9 là phần chủ dự án đã chốt trong buổi trao đổi (thiết kế ghi "đã chốt" ở tiêu đề mục 9).

## Decision Drivers

- Ghi được cả phương án đã loại và lý do loại, không chỉ phương án được chọn (mục 9.2 điểm 8).
- Quyết định đang có hiệu lực nằm trong `docs/`, nơi mô tả hệ thống như nó đang là; lịch sử xây nằm trong `changes/` (mục 9.2 điểm 1).
- Trạng thái của mỗi trang ghi ở một nơi, trong phần khai báo đầu file (mục 9.2 điểm 6), để mục lục sinh tự động được.
- Mọi trang theo cùng một khung, để người đọc biết tìm lý do ở đâu.

## Considered Options

- Mỗi quyết định một trang trong `docs/architecture/09-decisions/`, theo mẫu MADR 4.0.0
- Chỉ ghi quyết định trong tài liệu thiết kế và kế hoạch của từng chặng trong `changes/`
- Mỗi quyết định một trang, theo một khung chỉ có bối cảnh, quyết định và hệ quả, không có mục phương án đã xét

Hai phương án sau do người viết trang này nêu ra từ chính các quy tắc ở thiết kế mục 9.2; thiết kế không liệt kê chúng thành phương án.

## Decision Outcome

Chosen option: "Mỗi quyết định một trang trong `docs/architecture/09-decisions/`, theo mẫu MADR 4.0.0", because mẫu MADR có sẵn mục `Considered Options` và `Pros and Cons of the Options` cho phương án đã loại, có phần khai báo đầu file cho trạng thái, và trang nằm trong `docs/` nên mô tả quyết định đang có hiệu lực.

Loại "Chỉ ghi trong tài liệu thiết kế và kế hoạch của từng chặng", vì `changes/` là lưu trữ lịch sử theo chặng (mục 9.2 điểm 1); một quyết định bị thay ở chặng sau sẽ còn nằm rải rác trong tài liệu cũ, và không có một chỗ cho biết quyết định nào đang có hiệu lực.

Loại "Khung không có mục phương án đã xét", vì nó không ghi được phương án đã loại và lý do loại, điều mục 9.2 điểm 8 đòi.

Quy ước của repo:

- Tên file `NNNN-<tên-ngắn-tiếng-anh>.md`, số tăng dần, không dùng lại. Mẫu nằm ở [0000-template.md](0000-template.md).
- Tên mục giữ nguyên tiếng Anh như MADR; nội dung bằng tiếng Việt.
- Phần khai báo có `title`, `status`, `date`, `decision-makers`; `decision-makers` ghi vai, không ghi tên người.
- Mục `### Confirmation` nói cách biết quyết định đang được tuân theo; mục `## More Information` ghi nguồn đã tra.
- Trang ghi lại một quyết định đã có trong thiết kế thì nói rõ đó là điều chủ dự án đã chốt hay lựa chọn của người viết được duyệt cùng tài liệu.

### Consequences

- Good, because người đọc tìm thấy mọi quyết định ở một thư mục, có mục lục sinh tự động.
- Good, because phương án đã loại được ghi lại, nên lần sau có người đề xuất lại thì đã có sẵn lý do.
- Bad, because thêm việc viết: mỗi lựa chọn đáng kể tốn một trang, kể cả khi đã nằm trong thiết kế.
- Neutral, because "đáng kể" do người viết và chủ dự án cùng xét; không có kiểm tra máy nào bắt một quyết định thiếu trang.

### Confirmation

- `mise exec -- pnpm docs:check` (bước cuối của `bash scripts/check.sh`, chạy trong job `check` của CI) đòi mọi trang trong `docs/` có `title` và đòi `docs/architecture/09-decisions/README.md` khớp với thứ `docs:gen` sinh ra từ các trang.
- Mỗi trang có mục `## Considered Options`: kiểm bằng `grep -L "## Considered Options" docs/architecture/09-decisions/0*.md`, lệnh không in file nào. Đây là lệnh chạy tay khi review, chưa nằm trong `check.sh`.
- Bản ghi đơn vị review liên kết trang quyết định của đơn vị đó (mục `What changed and why`, thiết kế mục 10.1).

## Pros and Cons of the Options

### Mỗi quyết định một trang theo MADR 4.0.0

- Good, because có mục riêng cho phương án đã xét và ưu nhược của từng phương án.
- Good, because phần khai báo đầu file (`status`, `date`, `decision-makers`) có sẵn trong mẫu.
- Bad, because mẫu dài; trang cho quyết định nhỏ có thể thấy nặng.

### Chỉ ghi trong tài liệu thiết kế và kế hoạch của chặng

- Good, because không thêm file nào; lý do nằm ngay cạnh bối cảnh của chặng.
- Bad, because quyết định đang có hiệu lực lẫn với lịch sử; phải đọc mọi chặng mới biết điều gì còn đúng.

### Khung chỉ có bối cảnh, quyết định và hệ quả

- Good, because ngắn hơn MADR.
- Bad, because không có chỗ cho phương án đã loại, trái mục 9.2 điểm 8.

## More Information

- Thiết kế tổng mục 9.1 và 9.2 điểm 1, 6, 8: [design.md](../../../changes/00-overall/design.md).
- Mẫu MADR 4.0.0: <https://adr.github.io/madr/> (đọc ngày 2026-12-12). Mẫu có các mục `Context and Problem Statement`, `Considered Options`, `Decision Outcome` và các mục tuỳ chọn `Decision Drivers`, `Consequences`, `Confirmation`, `Pros and Cons of the Options`, `More Information`; phần khai báo gồm `status`, `date`, `decision-makers`, `consulted`, `informed`, đều tuỳ chọn. Bản phát hành 4.0.0: <https://github.com/adr/madr/releases>.
- Cấu trúc tài liệu nói chung: [0011](0011-documentation-structure.md).
