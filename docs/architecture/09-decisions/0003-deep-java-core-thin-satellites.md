---
title: "0003. Độ sâu: lõi Java đạt mức production, service vệ tinh mỏng"
status: accepted
date: 2026-12-11
decision-makers: chủ dự án
---

## Context and Problem Statement

Danh sách yêu cầu gốc gồm năm ngôn ngữ backend, bốn framework giao diện và nhiều công cụ trùng vai. Với kế hoạch 22 tuần và quỹ giờ mỗi tuần có hạn của chủ dự án (thiết kế mục 3), không thể làm mọi mục sâu như nhau. Cần quyết chỗ nào sâu, chỗ nào mỏng, và công cụ trùng vai được xử lý thế nào.

Đây là điều chủ dự án đã chốt: thiết kế tổng mục 4.1 ghi "đã chốt" cho cách A.

## Decision Drivers

- Yêu cầu gốc đòi sâu ở Java và hệ phân tán.
- Mục đích "dự án mẫu" cần bài toán ghép nhiều ngôn ngữ trong một hệ thống.
- Trả lời được khi bị hỏi xoáy về phần mình đã làm.
- Không dựng thường trực mọi công cụ trùng vai (thiết kế mục 2.2).

## Considered Options

- A. Lõi sâu, vệ tinh mỏng
- B. Phủ đều mọi mục
- C. Chỉ stack lõi (Java, PostgreSQL, Kafka, Redis, K8s, AWS)

## Decision Outcome

Chosen option: "A. Lõi sâu, vệ tinh mỏng", because yêu cầu gốc đòi sâu ở Java và hệ phân tán, còn mục đích "dự án mẫu" cần phần ghép nhiều ngôn ngữ.

Loại "B. Phủ đều mọi mục", vì khi mọi mục làm ngang nhau thì không mục nào sâu, khó trả lời khi bị hỏi xoáy.

Loại "C. Chỉ stack lõi", vì mất bài toán ghép nhiều ngôn ngữ trong một hệ thống.

Cụ thể, theo thiết kế:

- Lõi Java (cổng API, ví và sổ cái, điều phối thanh toán) đạt mức production: đúng khi có lỗi giữa chừng, có test các tầng, có số đo tải, có quan sát đầy đủ (mục 2.1).
- Mỗi ngôn ngữ khác là một service mỏng có lý do thật (mục 6.1): NestJS vì các mục KafkaJS, grpc-js và bộ OpenTelemetry cho Node thuộc về đây; Go vì giữ nhiều kết nối TCP dài và xử lý đồng thời cao; Python vì hệ sinh thái AI; .NET có lý do yếu nhất, giữ để có bài toán ghép thêm một stack, và chủ dự án đã biết điều này và đồng ý giữ.
- Công cụ trùng vai chỉ làm lab, chạy một lần, kèm trang so sánh với công cụ chính (mục 8, mức "Lab").

Phiên bản Java, Spring Boot và công cụ build cho lõi nằm ở [0017](0017-java-25-spring-boot-4-maven.md); công cụ monorepo nối các ngôn ngữ ở [0009](0009-monorepo-tooling-nx.md).

### Consequences

- Good, because phần sâu nhất (sổ cái, điều phối thanh toán) có đủ thời gian để làm đúng và đo được.
- Good, because hệ thống vẫn có bài toán ghép năm ngôn ngữ qua gRPC, Kafka, GraphQL và TCP.
- Bad, because các service vệ tinh không sâu (đánh đổi thiết kế đã ghi).
- Bad, because năm ngôn ngữ nghĩa là năm bộ công cụ build, lint và test phải khoá phiên bản và chạy trong CI.

### Confirmation

- Bảng bao phủ ở thiết kế mục 8 xếp mỗi mục của yêu cầu gốc vào một mức (`deep`, `thin`, `lab`, `explain`). Mỗi trang đăng ký trong `docs/topics/` và `docs/labs/` khai mức đó ở trường `tier`; `docs:check` từ chối giá trị ngoài bốn mức này.
- Độ sâu của lõi được kiểm lần đầu ở chặng 1 (test các tầng, trace liền) và chặng 2 (số đo tải của sổ cái), thiết kế mục 11.1.

## Pros and Cons of the Options

### A. Lõi sâu, vệ tinh mỏng

- Good, because sâu đúng chỗ yêu cầu gốc đòi, vẫn giữ bài toán ghép nhiều ngôn ngữ.
- Bad, because service vệ tinh không sâu.

### B. Phủ đều mọi mục

- Good, because mọi mục được làm như nhau.
- Bad, because không mục nào sâu, khó trả lời khi bị hỏi xoáy.

### C. Chỉ stack lõi

- Good, because ít công cụ nhất, tập trung nhất.
- Bad, because mất bài toán ghép nhiều ngôn ngữ trong một hệ thống.

## More Information

- Thiết kế tổng mục 4.1, cùng mục 2.1, 2.2, 6.1, 8: [design.md](../../../changes/00-overall/design.md).
- Thiết kế mục 16 không có nguồn ngoài cho quyết định này.
