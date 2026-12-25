---
title: "0015. Khi trễ: không cắt phạm vi, các mốc lùi theo"
status: accepted
date: 2026-12-26
decision-makers: chủ dự án
---

Cập nhật 2026-12-26: theo [0027](0027-build-all-stages-before-owner-review.md), việc xây không còn chờ chủ dự án review, nên số tuần chỉ cho biết thứ tự của các chặng và mốc; số giờ review thật, số tuần lệch và ngày kết thúc dự kiến mới được tính khi chủ dự án review, không phải sau chặng 1 hay cuối mỗi chặng. Điều không cắt phạm vi giữ nguyên.

## Context and Problem Statement

Kế hoạch xây là 5 tháng, 22 tuần, với quỹ giờ mỗi tuần của chủ dự án có hạn và được giữ ngoài repo; số tuần của mỗi chặng là ước lượng chưa có số đo (thiết kế mục 3, 11.3). Số tuần ở bảng chặng còn được ước lượng trước khi thêm các việc ngày 2026-12-11 (EKS và pipeline Jenkins ở chặng 4, lab Turborepo ở chặng 6, lab APISIX ở chặng 7), nên các chặng đó sẽ dài hơn bảng (thiết kế mục 11.1). Cần quyết làm gì khi một chặng trễ: giữ hạn và bỏ bớt việc, hay giữ việc và lùi hạn.

Đây là điều chủ dự án quyết ngày 2026-12-11, thay cho quyết định trước đó là hạn cứng và cắt phạm vi khi trễ (thiết kế mục 4.5; mục 11.3 ghi "đã chốt ngày 2026-12-11"). Thứ tự làm muộn bên trong chặng 0 và 1 là lựa chọn của người viết (mục 11.3, mục 13 điểm 16).

## Decision Drivers

- Ưu tiên của dự án là kiến thức, không phải xong sớm (thiết kế mục 2.3 điểm 9).
- Mỗi mục của yêu cầu gốc có một chỗ trong hệ thống hoặc tài liệu (thiết kế mục 2.1, mục 8).
- Việc lùi phải luôn nhìn thấy được, không âm thầm.
- Phần nền mà mọi chặng sau dựa vào không bị đẩy ra sau.

## Considered Options

- Không cắt phạm vi; chặng trễ thì các chặng sau và các mốc lùi theo
- Hạn 5 tháng cứng; cắt phạm vi khi trễ

Phương án thứ hai là quyết định trước đó của chủ dự án, được thay ngày 2026-12-11 (thiết kế mục 4.5).

## Decision Outcome

Chosen option: "Không cắt phạm vi; chặng trễ thì các chặng sau và các mốc lùi theo", because ưu tiên là kiến thức, không phải xong sớm; mọi chặng, mọi service và mọi lab ở thiết kế mục 8 đều được làm.

Loại "Hạn 5 tháng cứng; cắt phạm vi khi trễ", vì cắt phạm vi để kịp hạn là một trong các điều làm dự án thất bại dù về kỹ thuật nó vẫn chạy (thiết kế mục 2.3 điểm 9). Chủ dự án đã thay quyết định này ngày 2026-12-11.

Cụ thể (thiết kế mục 11.3):

- Chặng nào trễ thì các chặng sau và các mốc ở mục 11.2 lùi theo đúng số tuần đó. Mốc ở cuối tuần 13 gắn với việc xong chặng 3, không gắn với ngày.
- Sau chặng 1, đo số giờ thực tế cho một đơn vị review và tính lại các chặng sau. (Từ ngày 2026-12-26: đo khi chủ dự án review, [0027](0027-build-all-stages-before-owner-review.md).)
- Cuối mỗi chặng ghi số tuần thực tế, số tuần lệch, và ngày kết thúc dự kiến mới của cả dự án vào `changes/<chặng>/`. (Từ ngày 2026-12-26: tính khi chủ dự án review; bản ghi cuối chặng ghi các mốc theo git, [0027](0027-build-all-stages-before-owner-review.md).)

Bên trong chặng 0 và 1, khi trễ thì các việc sau được làm muộn hơn theo thứ tự này; không việc nào bị bỏ:

1. Trang web tài liệu: lùi tới chặng 4. Các file markdown và mục lục sinh tự động vẫn phải có.
2. Nội dung các trang kiến thức ở chặng 0: chỉ cần trang đăng ký có khai báo đầu file, nội dung viết khi chặng liên quan chạm tới.
3. Bản dịch tiếng Anh đầy đủ của giao diện: cơ chế đa ngôn ngữ phải có, chuỗi dịch có thể bổ sung sau.
4. Lần dựng thử trên AWS: lùi tối đa một tuần sang đầu chặng 2.

Không lùi: luồng chuyển tiền chạy trọn trên máy với trace liền, test các tầng, Helm và K8s trên máy, CI. K8s là phần nền mà mọi chặng sau dựa vào nên không được đẩy ra sau.

Thứ tự xây theo luồng, lý do có mốc ở tuần 13: [0005](0005-one-money-flow-first.md).

### Consequences

- Good, because mọi mục của yêu cầu gốc vẫn được làm; không có phần nào lặng lẽ biến mất.
- Good, because số tuần lệch được ghi ở mỗi chặng, nên ngày kết thúc dự kiến luôn được cập nhật.
- Bad, because ngày kết thúc dự án không cố định; các mốc có thể lùi nhiều lần.
- Bad, because mốc trình bày được ở tuần 13 có thể đến muộn hơn tháng thứ ba của dự án.

### Confirmation

- Số giờ review thật của mỗi đơn vị được ghi ở mục `Review hours` của bản ghi đơn vị trong `changes/<chặng>/units/` (mẫu `changes/_templates/review-unit.md`), là nguồn để tính lại lộ trình sau chặng 1.
- Bản ghi đóng chặng 0 (`changes/stage-0/stage-record.md`, Task 12 của kế hoạch chặng 0) là lần đầu ghi số tuần thực tế và số tuần lệch. Chưa có file này.
- `docs/STATUS.md` liệt kê mọi trang đăng ký của yêu cầu gốc; một mục bị cắt sẽ thấy ở đó. `docs:check` đòi mỗi slug trong `docs/_manifest.yaml` có trang, và mỗi trang có slug trong manifest.

## Pros and Cons of the Options

### Không cắt phạm vi, mốc lùi theo

- Good, because giữ ưu tiên kiến thức; mọi mục đều được làm.
- Bad, because không có ngày kết thúc cố định.

### Hạn cứng, cắt phạm vi khi trễ

- Good, because ngày kết thúc cố định.
- Bad, because cắt phạm vi để kịp hạn, trái thiết kế mục 2.3 điểm 9.

## More Information

- Thiết kế tổng mục 4.5, 11.3, cùng mục 2.3, 11.1, 11.2, 13: [design.md](../../../changes/00-overall/design.md).
- Thiết kế mục 16 không có nguồn ngoài cho quyết định này.
