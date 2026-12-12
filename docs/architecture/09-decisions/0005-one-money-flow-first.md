---
title: "0005. Thứ tự xây: một luồng tiền xuyên suốt trước, rồi mở rộng"
status: accepted
date: 2026-12-11
decision-makers: chủ dự án
---

## Context and Problem Statement

Kế hoạch dài 22 tuần, với quỹ giờ mỗi tuần của chủ dự án có hạn và được giữ ngoài repo (thiết kế mục 3). Có thể xây theo tầng (hạ tầng trước), theo chiều sâu một khối (lõi Java trước), hoặc theo luồng (một luồng đi qua mọi tầng trước). Thứ tự xây quyết định khi nào có một hệ thống chạy trọn vẹn để trình bày, và phần nào dễ bị dồn về cuối.

Đây là điều chủ dự án đã chốt: thiết kế tổng mục 4.4 ghi "đã chốt" cho cách A.

## Decision Drivers

- Rủi ro lớn nhất với quỹ giờ mỗi tuần có hạn là tới tháng thứ ba vẫn chưa có gì chạy trọn vẹn.
- Có một hệ thống trình bày được từ khi hết tháng thứ ba của dự án, trong khi vẫn xây tiếp (mốc tuần 13, thiết kế mục 11.2).
- Hạ tầng được thiết kế khi đã có nhu cầu thật.
- Phần hệ phân tán và vận hành không bị dồn về cuối.

## Considered Options

- A. Một luồng tiền xuyên suốt trước, rồi mở rộng
- B. Hạ tầng trước, service sau
- C. Lõi Java một khối trước, tách service sau

## Decision Outcome

Chosen option: "A. Một luồng tiền xuyên suốt trước, rồi mở rộng", because với quỹ giờ mỗi tuần có hạn, rủi ro lớn nhất là tới tháng thứ ba vẫn chưa có gì chạy trọn vẹn, và A là cách duy nhất để từ khi hết tháng thứ ba của dự án đã có một hệ thống trình bày được, trong khi vẫn xây tiếp.

Loại "B. Hạ tầng trước, service sau", vì 4 đến 6 tuần không có luồng nghiệp vụ nào, và hạ tầng được thiết kế khi chưa có nhu cầu thật.

Loại "C. Lõi Java một khối trước, tách service sau", vì phần hệ phân tán và vận hành đến muộn, dễ bị cắt khi hết giờ; dù đây là cách sâu về Java sớm nhất.

Cách A cụ thể: bốn tuần đầu (chặng 1) làm một luồng chuyển tiền nội bộ đi qua mọi tầng thật: Keycloak, cổng API, ví và sổ cái, Kafka, thông báo, giao diện Next.js tối thiểu, chạy trên K8s trên máy, có log, metric, trace, và một lần dựng thử trên AWS. Sau đó mỗi chặng thêm một năng lực (thiết kế mục 11.1, 12.2). Khi trễ thì phạm vi giữ nguyên và mốc lùi theo: [0015](0015-no-scope-cuts-when-late.md).

### Consequences

- Good, because từ cuối tuần 5 đã có một luồng chạy trọn để demo (mốc ở thiết kế mục 11.2).
- Good, because mọi tầng (CI, đóng gói, K8s, quan sát, AWS) có nhu cầu thật từ chặng 1.
- Bad, because giai đoạn đầu mọi tầng đều mỏng, phải quay lại làm dày ở các chặng sau (đánh đổi thiết kế đã ghi).
- Bad, because chặng 1 dài và có nhiều thứ phải chạy cùng lúc, nên cần thứ tự lùi rõ ràng khi trễ (thiết kế mục 11.3).

### Confirmation

Chưa có kiểm tra nào trong repo; chặng 0 chỉ dựng nền móng. Kiểm ở cuối chặng 1 theo tiêu chí xong của thiết kế mục 12.2: kịch bản E2E qua trên máy và trên AWS; gửi lại cùng một lệnh chuyển tiền hai lần chỉ trừ tiền một lần; tắt service thông báo giữa chừng rồi bật lại thì thông báo vẫn tới; trace liền hiển thị trên Tempo; chi phí buổi dựng AWS nằm trong ngân sách.

## Pros and Cons of the Options

### A. Một luồng tiền xuyên suốt trước, rồi mở rộng

- Good, because sớm có hệ thống chạy trọn để trình bày.
- Bad, because mọi tầng mỏng lúc đầu, phải quay lại làm dày.

### B. Hạ tầng trước, service sau

- Good, because tháng đầu chỉ tập trung dựng nền.
- Bad, because 4 đến 6 tuần không có luồng nghiệp vụ; hạ tầng thiết kế khi chưa có nhu cầu thật.

### C. Lõi Java một khối trước, tách service sau

- Good, because sâu về Java sớm nhất.
- Bad, because phần hệ phân tán và vận hành đến muộn, dễ bị cắt khi hết giờ.

## More Information

- Thiết kế tổng mục 4.4, cùng mục 11.1, 11.2, 12.2: [design.md](../../../changes/00-overall/design.md).
- Thiết kế mục 16 không có nguồn ngoài cho quyết định này.
