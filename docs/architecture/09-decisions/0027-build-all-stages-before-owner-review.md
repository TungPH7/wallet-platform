---
title: "0027. Xây xong mọi chặng trước, chủ dự án review theo từng chặng sau"
status: accepted
date: 2026-12-26
decision-makers: chủ dự án
---

## Context and Problem Statement

Tới ngày 2026-12-26, quy tắc của dự án buộc việc xây đi cùng nhịp với việc review: agent không được làm trước quá lượng việc chủ dự án review được trong tuần, kế hoạch mỗi chặng chờ chủ dự án duyệt, và chặng 1 chờ chủ dự án review xong chặng 0. Cần quyết việc xây có tiếp tục chờ review của chủ dự án hay không.

Đây là điều chủ dự án quyết ngày 2026-12-26. Lý do: chủ dự án muốn hệ thống được xây xong trước, rồi review và học theo từng chặng sau.

## Decision Drivers

- Hệ thống được xây xong trước, việc review và học đi sau, theo từng chặng (lý do của chủ dự án).
- Chất lượng kỹ thuật của mỗi task không giảm: test, vòng soát độc lập, CI, bằng chứng.
- Chủ dự án vẫn học được từng chặng đúng như hệ thống ở chặng đó, và tự giải thích được nó (thiết kế mục 2.3 điểm 6).
- Hiểu sai ý chủ dự án phải lộ ra trước khi nhiều chặng xây chồng lên nó.
- Hoá đơn AWS không bất ngờ (thiết kế mục 2.3 điểm 8).

## Considered Options

- (a) Giữ quy tắc trước: chủ dự án review từng đơn vị khi nó xong, agent không đi trước lượng review của tuần
- (b) Xây mọi chặng rồi chủ dự án review, có một điểm dừng sau chặng 1
- (c) Xây mọi chặng rồi chủ dự án review, không có điểm dừng nào

## Decision Outcome

Chosen option: "(b) Xây mọi chặng rồi chủ dự án review, có một điểm dừng sau chặng 1", because nó cho hệ thống được xây xong trước như chủ dự án muốn, và vẫn có một lần chủ dự án nhìn thấy hệ thống chạy trước khi các chặng sau xây lên sổ cái của chặng 1.

Loại "(a) Giữ quy tắc trước", vì việc xây phải chờ review ở từng đơn vị, trái với điều chủ dự án muốn.

Loại "(c) Không có điểm dừng nào", vì một chỗ hiểu sai ý chủ dự án ở chặng 1 chỉ lộ ra khi sáu chặng đã xây lên nó.

### Quy tắc

1. Agent xây mọi chặng (0 đến 7) theo thứ tự, không chờ chủ dự án review đơn vị, duyệt kế hoạch chặng hay nhận trang quyết định.
2. Chủ dự án review (học) theo từng chặng sau khi mọi chặng đã xây. `Owner result` và `Review hours` trong bản ghi đơn vị ghi "Chưa có" cho tới lúc đó.
3. Có hai trạng thái riêng. "Đã xây và kiểm chứng": đơn vị đã merge theo quy tắc merge hiện có (vòng soát độc lập đạt, `check` và `gitleaks` qua trên commit mới nhất). "Chủ dự án đã review": chủ dự án đã học đơn vị và trả lời được các câu hỏi tự kiểm; câu "Một đơn vị xong khi" ở thiết kế mục 10.1 định nghĩa trạng thái này. Một chặng "đã xây" khi mọi task đã merge, vòng soát cuối cho cả chặng đã làm, và bản ghi chặng, hướng dẫn học, tag đã có. Một chặng "đóng" chỉ khi chủ dự án đã review nó. Điều "không có code chủ dự án không giải thích được" (thiết kế mục 2.3) là mục tiêu của đợt học về sau, không phải cổng chặn việc xây.
4. Kỷ luật của từng task không đổi: một nhánh và một pull request mỗi task, test, vòng soát độc lập, CI, bản ghi đơn vị có lệnh và kết quả thật cùng câu hỏi tự kiểm, phiên điều phối merge. Các task làm lần lượt, không song song.
5. Kế hoạch chặng do agent viết, được soát độc lập, rồi thực hiện mà không chờ chủ dự án duyệt. Trang quyết định do agent viết giữ `proposed` và việc xây đi theo nó; chỉ chủ dự án chuyển một trang sang `accepted` hoặc `rejected`. Trang bị bác về sau thì phần việc liên quan được làm lại lúc đó.
6. Còn một điểm dừng: khi chặng 1 đã xây, agent dừng. Chủ dự án chạy demo chuyển tiền và đọc một trang tóm tắt (khoảng một giờ, không phải review từng task). Chặng 2 không bắt đầu khi chủ dự án chưa nói làm tiếp.
7. Cuối mỗi chặng, phiên điều phối tạo tag git `stage-<n>-built` trên `main`, và chặng có hướng dẫn học `changes/stage-<n>/study-guide.md`: thứ tự đọc, chạy gì, đọc bản ghi đơn vị và trang quyết định nào, các câu hỏi tự kiểm. Chủ dự án checkout tag để học hệ thống như nó ở chặng đó.
8. AWS: vẫn chỉ dùng tài khoản IAM quyền hẹp do chủ dự án tạo. Trần của toàn bộ hoá đơn AWS một tháng ở thiết kế mục 7.2 không đổi: 20 USD (chủ dự án xác nhận ngày 2026-12-26). Phiên điều phối báo chủ dự án trước khi buổi dựng đầu tiên bắt đầu, và báo thời gian cùng chi phí thực tế sau mỗi buổi; điều này thay cho việc chủ dự án có mặt ở buổi dựng đầu tiên.
9. Vẫn dừng và hỏi chủ dự án: chi vượt trần; bất cứ điều gì chạm tới bốn điều cấm của sản phẩm; tài khoản phải đứng tên chủ dự án (agent gom lại, ít yêu cầu nhất có thể mỗi chặng); thứ nằm ngoài dự án (dữ liệu Docker của dự án khác, repo khác, cấu hình hệ thống, MCP server); viết lại lịch sử git; đổi bảo vệ nhánh.
10. Khi một bước kiểm tra không cho kết quả mong đợi, agent làm task dừng và báo phiên điều phối, như trước. Phiên điều phối quyết trong phạm vi thiết kế, ghi quyết định, lý do và cái giá nếu sai vào bản ghi đơn vị (lựa chọn đáng kể thì thêm một trang `proposed`), rồi làm tiếp. Bản ghi chặng liệt kê các quyết định này cho chủ dự án. Không bao giờ nới hay bỏ một kiểm tra, không lặng lẽ đổi công cụ.
11. Rút lại: giới hạn ở thiết kế mục 10.3 về việc agent làm trước lượng review của tuần; nhịp không quá 9 đơn vị mỗi tuần của chặng 1 (lựa chọn 16 của kế hoạch) và các điểm dừng theo nhóm task đã thống nhất ngày 2026-12-12; điều kiện chặng 1 chờ chủ dự án review chặng 0 và duyệt kế hoạch chặng 1; điều kiện Task 3 của chặng 1 chờ chủ dự án nhận trang 0025.
12. Số tuần ở thiết kế mục 11.1, 11.2, 11.4 là ước lượng gắn với thời gian review, nay chỉ cho biết thứ tự của các chặng và mốc. Phép đo của mục 11.3 (số giờ review thật cho một đơn vị, lịch tính lại) làm khi chủ dự án review. Chủ dự án hỏi tiến độ lúc nào cũng được; phiên điều phối trả lời theo ba trạng thái (đã merge, đã soát độc lập, chủ dự án đã review) và các vấn đề còn mở. Ngưỡng chỗ trống ổ đĩa ở thiết kế mục 3 vẫn là một cổng.

### Hai chỗ là cách đọc, không phải lời của chủ dự án

**Buổi dựng AWS (điểm 8), cách đọc của người viết.** Lời của chủ dự án về buổi dựng là "không cần tôi approve". Hiểu nó là báo trước buổi đầu và báo lại sau mỗi buổi, không chờ duyệt, là cách đọc của người viết.

**Yêu cầu gửi chủ dự án (điểm 9), cách đọc của phiên điều phối.** "Gom lại, ít yêu cầu nhất có thể mỗi chặng" thay cho câu "một yêu cầu mỗi chặng" của bản đầu trang này, vì ở chặng 1 giá trị của bản ghi NS chỉ có sau khi vùng Route 53 được tạo, nên một yêu cầu không đủ. Ghi ở [đơn vị 15](../../../changes/stage-0/units/15-build-first-mode.md), vòng sửa 1, và ở danh sách quyết định của phiên điều phối trong [bản ghi chặng 0](../../../changes/stage-0/stage-record.md).

### Consequences

- Good, because việc xây không dừng chờ review; các chặng nối tiếp nhau.
- Good, because tag và hướng dẫn học cho chủ dự án học từng chặng đúng như nó lúc đó, không phải đọc ngược từ hệ thống đã hoàn chỉnh.
- Bad, because lỗi thiết kế ở một chặng sớm không được chủ dự án phát hiện trước khi các chặng sau xây lên nó; sửa về sau là sửa cả phần đã xây lên. Vòng soát độc lập và CI bắt được lỗi kỹ thuật, không bắt được "đây không phải điều chủ dự án muốn".
- Bad, because việc xây đi theo các trang `proposed`: một trang bị bác về sau thì phần việc liên quan phải làm lại.
- Bad, because lượng việc chờ chủ dự án review tăng dần tới hết chặng 7.
- Neutral, because điểm dừng sau chặng 1 giới hạn cái giá đầu tiên ở trên chứ không xoá nó: mọi chặng sau xây lên sổ cái của chặng 1, nên đó là chỗ hiểu sai tốn kém nhất; từ chặng 2 không còn điểm dừng nào như vậy.

### Confirmation

- Bản ghi đơn vị và bản ghi chặng cho biết trạng thái thứ nhất (liên kết pull request, kết quả CI, vòng soát) tách khỏi trạng thái thứ hai (`Owner result`, `Review hours`).
- Tag `stage-<n>-built` và file `changes/stage-<n>/study-guide.md` có ở mỗi chặng đã xây. Lúc viết trang này chưa có tag hay hướng dẫn học nào; của chặng 0 là việc của một đơn vị sau.
- Điểm dừng sau chặng 1 và việc báo trước buổi dựng AWS đầu tiên nằm trong kế hoạch chặng 1 (`changes/stage-1/plan.md`, Task 26, 27, 28, 30, 31). Chưa có kiểm tra tự động nào cho các quy tắc này; ngân sách AWS có cảnh báo và hàm chặn từ Task 26.

## Pros and Cons of the Options

### (a) Giữ quy tắc trước

- Good, because chủ dự án phát hiện sớm nhất khi một đơn vị không đúng ý mình, trước khi có gì xây lên nó.
- Good, because lượng việc chờ review luôn nhỏ.
- Bad, because việc xây dừng mỗi khi review chưa kịp.

### (b) Xây mọi chặng, một điểm dừng sau chặng 1

- Good, because hệ thống được xây xong trước, và chủ dự án thấy luồng chuyển tiền chạy trước khi sáu chặng sau xây lên nó.
- Bad, because từ chặng 2 trở đi, chỗ không đúng ý chủ dự án chỉ lộ ra khi review ở cuối.
- Bad, because điểm dừng là một demo và một trang tóm tắt, không phải review từng task, nên nó không bắt được chỗ sai nằm sâu trong một đơn vị.

### (c) Xây mọi chặng, không có điểm dừng nào

- Good, because không có lần chờ nào.
- Bad, because chỗ hiểu sai ở sổ cái của chặng 1 có thể đi tới hết chặng 7 rồi mới lộ ra.

## More Information

- Nguồn: quyết định của chủ dự án ngày 2026-12-26. Không có nguồn ngoài.
- Thiết kế tổng mục 2.3, 7.2, 10.1 đến 10.3, 11.1 đến 11.4, 13, 15, đã sửa theo trang này: [design.md](../../../changes/00-overall/design.md). Bản ghi: [đơn vị 15](../../../changes/stage-0/units/15-build-first-mode.md).
- Trang chịu ảnh hưởng: [0004](0004-local-slices-and-on-demand-aws.md) (buổi dựng đầu tiên), [0015](0015-no-scope-cuts-when-late.md) (lúc đo số giờ review).
- Cách làm hằng ngày: [Làm việc cùng agent](../../how-to/work-with-the-agent.md).
- Số 0025 dành cho Task 1 của chặng 1.
