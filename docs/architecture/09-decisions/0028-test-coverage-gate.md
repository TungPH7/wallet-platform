---
title: "0028. Cổng độ phủ test: JaCoCo cho Java, Vitest với V8 cho TypeScript, một ngưỡng chung"
status: proposed
date: 2026-12-26
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm Task 6b của chặng 1 (`changes/stage-1/plan.md`); chủ dự án chấp nhận hoặc bác.

## Context and Problem Statement

Kế hoạch chặng 1 đòi `check.sh` hỏng khi test chạy qua quá ít mã. Cần chọn công cụ đo, ngưỡng, phạm vi, và cách đo khớp với Nx, nơi test được lưu cache và chỉ chạy khi bị ảnh hưởng.

## Decision Drivers

- Đọc được class file của Java 25 (POM cha ghim).
- Thiếu số đo phải làm hỏng bước, không được qua.
- Test chỉ chạy một lần trong một lần `check.sh`.
- Service mới không lọt khỏi cổng một cách im lặng.

## Considered Options

- JaCoCo, chạy qua target `coverage` của Nx, sau `test`
- JaCoCo theo cách thường dùng: `prepare-agent`, và `check` gắn vào pha `verify`
- Bước riêng chạy lại toàn bộ test bằng `mvn verify`

## Decision Outcome

Chọn "JaCoCo, chạy qua target `coverage` của Nx, sau `test`", vì chỉ cách này vừa chạy test một lần vừa báo lỗi đúng ở bước độ phủ.

### Ngưỡng

| Đơn vị đo | Ngưỡng cho mỗi module |
| --- | --- |
| Dòng | 85% |
| Nhánh | 80% |

- **Vì sao không thấp hơn:** đây là mã giữ tiền. Nhánh không có test thường là nhánh xử lý lỗi, nơi sai sót khó thấy nhất.
- **Vì sao không phải 100%:** có mã không test nào tới được một cách có ích, như `main` hay `catch` của lỗi không xảy ra. Đòi đủ 100% sinh ra test chỉ để lấy số.
- **Ngưỡng nhánh thấp hơn ngưỡng dòng** vì một điều kiện ghép tạo nhiều nhánh, và module nhỏ có ít nhánh nên một nhánh đã đổi vài phần trăm.
- **Không hạ ngưỡng và không loại lớp để qua kiểm tra.** Thiếu thì viết test.

Độ phủ chỉ nói mã nào chưa được chạy. Nó không nói test có kiểm đúng điều cần kiểm hay không.

### Phạm vi

Tính mọi module Java có mã viết tay trong `src/main`. Không tính `contracts-events` (mã sinh, không có `src/main`) và `test-support` (chỉ dùng trong test; ghi ở `WITHOUT_COVERAGE` của `scripts/check-nx-projects.sh`).

### Cách nối vào Maven và Nx

- **Agent gắn thẳng vào `argLine` của Surefire** trong POM cha, không dùng `jacoco:prepare-agent`. Nx chạy mỗi pha của Maven thành một task riêng, nên giá trị mà `prepare-agent` đặt ở pha `initialize` không tới được pha `test`. Đặt nó vào pha `test` cũng không được: Surefire chạy trước (đã thử).
- **`append=false`:** mặc định JaCoCo ghi nối vào file cũ, nên một test đã xoá vẫn được tính.
- **`enforcer:enforce@coverage-data` chạy trước `jacoco:check`.** Khi thiếu file số đo hay thư mục class, `jacoco:check` chỉ in "Skipping" rồi thoát 0.
- **`jacoco.exec` là đầu ra của target `test`**, nên Nx trả nó về cùng kết quả test lấy từ cache. Target `coverage` không bao giờ được cache.
- **Không gắn `check` vào pha `verify`:** test của `wallet-ledger` cần `install` của `platform-support`, tức cả `verify`. Độ phủ thiếu ở thư viện sẽ hỏng ở bước test, không phải bước độ phủ.
- **Module mới** chép target `coverage` và `outputs` của `test` từ `project.json` của `wallet-ledger`. Quên target thì `check-nx-projects.sh` hỏng.

### TypeScript (Task 13 áp)

`@vitest/coverage-v8`, nhà cung cấp mặc định của Vitest, cùng phiên bản với `vitest`. Đặt `coverage.thresholds.lines` và `coverage.thresholds.branches` bằng hai số ở trên. Phải đặt cả `coverage.include`: không có nó, Vitest chỉ tính file được nạp khi chạy test, nên một file không có test nào không kéo số xuống.

### Consequences

- Good, because thiếu số đo, thiếu target, độ phủ thấp đều làm hỏng `check.sh`.
- Good, because bước độ phủ chỉ mất vài giây sau bước test.
- Bad, because `argLine` chỉ có một chỗ: module cần thêm tuỳ chọn JVM cho test phải chép lại phần của agent. Quên thì bước độ phủ hỏng vì thiếu file.
- Bad, because module quên khai `outputs` có thể được kiểm bằng `jacoco.exec` cũ còn trên máy. Trên CI không có file cũ, nên bước hỏng.
- Neutral, because mã thử trong `spikes/` dùng POM cha nên cũng ghi số đo, nhưng không bị kiểm.

### Confirmation

Bước "coverage: java" của `scripts/check.sh`. Ngày 2026-12-26: `wallet-ledger` 96,6% dòng, 100% nhánh; `platform-support` 100% cả hai. Trước khi thêm `YamlNodeTest`, `platform-support` có 71% nhánh và cổng đã chặn. Các lần thử nằm ở bản ghi `changes/stage-1/units/06b-quality-gates-and-ledger-container.md`.

## Pros and Cons of the Options

### JaCoCo qua target `coverage` của Nx

- Good, because dùng lại kết quả test và cache của Nx.
- Bad, because mỗi module có một đoạn khai giống nhau trong `project.json`.

### JaCoCo theo cách thường dùng

- Good, because ít cấu hình, đúng như tài liệu.
- Bad, because không đo được gì khi Nx chạy từng pha, và khi đó `check` vẫn qua.

### Chạy lại test bằng `mvn verify`

- Good, because không phụ thuộc cách Nx chia task.
- Bad, because mọi test, kể cả test bật container, chạy hai lần.

## More Information

Đọc ngày 2026-12-26:

- JaCoCo hỗ trợ chính thức Java 25 từ 0.8.14; bản mới nhất là 0.8.16: <https://www.jacoco.org/jacoco/trunk/doc/changes.html>.
- `jacoco:check`, các đơn vị đo và ngưỡng: <https://www.jacoco.org/jacoco/trunk/doc/check-mojo.html>. Việc bỏ qua khi thiếu file: hàm `canCheckCoverage` trong <https://github.com/jacoco/jacoco/blob/v0.8.16/jacoco-maven-plugin/src/org/jacoco/maven/CheckMojo.java>.
- `argLine`: <https://maven.apache.org/surefire/maven-surefire-plugin/test-mojo.html>. Tuỳ chọn của agent: <https://www.jacoco.org/jacoco/trunk/doc/agent.html>.
- `requireFilesExist`: <https://maven.apache.org/enforcer/enforcer-rules/requireFilesExist.html>.
- Vitest: <https://vitest.dev/guide/coverage.html>, <https://vitest.dev/config/coverage.html>. Chưa chạy thử trong repo.
- Nx với Maven: [0009](0009-monorepo-tooling-nx.md).
