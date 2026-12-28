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
- Thiếu số đo, hay chỉ còn số đo của lần chạy trước, phải làm hỏng bước, không được qua.
- Bước độ phủ không chạy lại test, trên máy lẫn trên CI: test của `wallet-ledger` bật container.
- Service mới không lọt khỏi cổng một cách im lặng.

## Considered Options

- JaCoCo, chạy qua target `coverage` của Nx, sau `test`
- JaCoCo theo cách thường dùng: `prepare-agent`, và `check` gắn vào pha `verify`
- Bước riêng chạy lại toàn bộ test bằng `mvn verify`

## Decision Outcome

Chọn "JaCoCo, chạy qua target `coverage` của Nx, sau `test`", vì cách này đo được khi test chạy qua Nx, không chạy lại test, và báo lỗi đúng ở bước độ phủ.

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
- **`enforcer:enforce@coverage-data` chạy trước `jacoco:check`** và đòi `jacoco.exec` có nội dung. Khi thiếu file số đo hay thư mục class, `jacoco:check` chỉ in "Skipping" rồi thoát 0. Quy tắc `requireFilesSize` khai cả `maxsize`, bằng số lớn nhất mà plugin nhận: không khai thì plugin từ chối file trên 10000 byte, mà `jacoco.exec` lớn dần theo số lớp của module. Điều cần bắt chỉ là file rỗng.
- **Target `test` thay `jacoco.exec` cũ bằng một file rỗng trước khi chạy test** (`antrun:run@discard-coverage`, thêm trong `nx.json` cho mọi module). Agent ghi đè file rỗng; test không có agent thì để nguyên nó, và bước độ phủ hỏng. Chỉ xoá file là chưa đủ: khi lấy test từ cache, Nx không xoá một đầu ra mà lần chạy được lưu không có, nên file cũ còn lại (đã thử).
- **`jacoco.exec` là đầu ra của target `test`**, khai một lần trong `nx.json`, nên Nx trả nó về cùng kết quả test lấy từ cache. Target `coverage` không bao giờ được cache.
- **`check.sh` gọi target `coverage` với `--excludeTaskDependencies`.** Bước `nx` ngay trước đã chạy test hoặc lấy từ cache. Không có cờ này, trên bản sao mới Nx chạy lại test: mọi pha Maven của một module vừa đọc vừa ghi cùng một file, `target/nx-build-state.json`, và mỗi pha ghi nội dung khác nhau. Sau lần chạy đầu, file mang nội dung của một pha khác với lúc Nx tính khoá, nên lần chạy thứ hai không khớp khoá từ `compile` trở đi. Không bỏ file này khỏi đầu vào, vì goal của Maven có đọc nó.
- **Gọi target `coverage` bằng tay thì không cần cờ đó**: Nx chạy test trước nếu cần.
- **Không gắn `check` vào pha `verify`:** test của `wallet-ledger` cần `install` của `platform-support`, tức cả `verify`. Độ phủ thiếu ở thư viện sẽ hỏng ở bước test, không phải bước độ phủ.
- **Module mới** chép target `coverage` từ `project.json` của `wallet-ledger`. Quên target thì `check-nx-projects.sh` hỏng.

### TypeScript

`@vitest/coverage-v8`, nhà cung cấp mặc định của Vitest, cùng phiên bản với `vitest`. Hai ngưỡng như của Java: 85% dòng, 80% nhánh.

- **Phạm vi:** mọi gói của workspace có thư mục `src/`, tức cả service của các task sau. Không tính `@wallet-platform/test-support` (chỉ dùng trong test) và `docs-tools` (công cụ của repo, không phải phần của sản phẩm); cả hai ghi ở `WITHOUT_COVERAGE`. `@wallet-platform/contracts-events` là mã sinh, không có `src/`.
- **`coverage.include` nêu `src/**/*.ts`.** Không có nó, Vitest chỉ tính file được nạp khi chạy test, nên một file không có test nào không kéo số xuống.
- **Đo và so ngưỡng là hai bước.** Script `test` ghi số đo vào `.vitest/blob/` (reporter `blob`) và không đặt ngưỡng. Script `coverage-check` đọc lại bằng `vitest run --merge-reports` và so với ngưỡng, không chạy test nào. Nhờ vậy `check.sh` báo test hỏng ở bước `nx`, độ phủ thấp ở bước `coverage: typescript`.
- **Tên target là `coverage-check`, không phải `coverage`**, để bước của Java không gọi nhầm nó.
- **Thiếu số đo thì hỏng:** không có thư mục `.vitest/blob`, `vitest --merge-reports` thoát 1 (đã thử).
- **Gói mới** chép hai script và phần `coverage` của `vitest.config.ts` từ `services/notification`. Quên thì `check-nx-projects.sh` hỏng (đã thử).
- **Mã chạy trong tiến trình con không được tính.** `main.ts` của service vì vậy chỉ có vài dòng.

### Consequences

- Good, because thiếu số đo, số đo cũ, thiếu target, độ phủ thấp đều làm hỏng `check.sh`.
- Good, because bước độ phủ không chạy test nào, kể cả trên bản sao mới.
- Bad, because `argLine` chỉ có một chỗ: module cần thêm tuỳ chọn JVM cho test phải chép lại phần của agent. Quên thì bước độ phủ hỏng và nêu nguyên nhân này.
- Bad, because `mvn test` gọi thẳng, không qua Nx, không thay file cũ. Cổng chỉ đúng khi test chạy qua Nx, như `check.sh` làm.
- Neutral, because contract test của sự kiện không tính vào độ phủ. Nó chạy ở bước riêng, trước bước `nx`; ghi số đo ở đó thì nó có thể thay số đo của các test khác. Vì vậy profile `pact-provider` của `wallet-ledger` không gắn agent của JaCoCo.

### Confirmation

Bước "coverage: java" và "coverage: typescript" của `scripts/check.sh`. Ngày 2026-12-26: `wallet-ledger` 96,6% dòng, 100% nhánh; `platform-support` 100% cả hai. Trước khi thêm `YamlNodeTest`, `platform-support` có 71% nhánh và cổng đã chặn. Các lần thử nằm ở bản ghi `changes/stage-1/units/06b-quality-gates-and-ledger-container.md`.

## Pros and Cons of the Options

### JaCoCo qua target `coverage` của Nx

- Good, because dùng số đo của bước `nx`, và `nx affected` chỉ kiểm module bị ảnh hưởng.
- Bad, because phụ thuộc cách Nx giữ file đầu ra; hai chi tiết ở trên chỉ thấy được khi thử.
- Bad, because mỗi module có một đoạn khai giống nhau trong `project.json`.

### JaCoCo theo cách thường dùng

- Good, because ít cấu hình, đúng như tài liệu.
- Good, because Maven chạy đủ các pha trong một lần, nên không có số đo cũ hay cache để lo.
- Bad, because không đo được gì khi Nx chạy từng pha, và khi đó `check` vẫn qua. Muốn dùng thì phải bỏ Nx khỏi việc chạy test Java.

### Chạy lại test bằng `mvn verify`

- Good, because không phụ thuộc cách Nx chia task, và luôn đo trên lần chạy vừa xong. Đây là cách đơn giản nhất để hiểu.
- Bad, because mọi test, kể cả test bật container, chạy thêm một lần ở mỗi lần `check.sh`. Hiện chỉ có hai module nên phần thêm còn nhỏ; nó lớn dần theo số service.
- Bad, because luôn chạy mọi module, không theo `nx affected`.

## More Information

Đọc ngày 2026-12-26:

- JaCoCo hỗ trợ chính thức Java 25 từ 0.8.14; bản mới nhất là 0.8.16: <https://www.jacoco.org/jacoco/trunk/doc/changes.html>.
- `jacoco:check`, các đơn vị đo và ngưỡng: <https://www.jacoco.org/jacoco/trunk/doc/check-mojo.html>. Việc bỏ qua khi thiếu file: hàm `canCheckCoverage` trong <https://github.com/jacoco/jacoco/blob/v0.8.16/jacoco-maven-plugin/src/org/jacoco/maven/CheckMojo.java>.
- `argLine`: <https://maven.apache.org/surefire/maven-surefire-plugin/test-mojo.html>. Tuỳ chọn của agent: <https://www.jacoco.org/jacoco/trunk/doc/agent.html>.
- `requireFilesExist`, `requireFilesSize`: <https://maven.apache.org/enforcer/enforcer-rules/requireFilesExist.html>, <https://maven.apache.org/enforcer/enforcer-rules/requireFilesSize.html>. Mức 10000 byte khi không khai `maxsize`: hằng `MAXSIZE` trong <https://github.com/apache/maven-enforcer/blob/enforcer-3.6.3/enforcer-rules/src/main/java/org/apache/maven/enforcer/rules/files/RequireFilesSize.java>, thẻ `enforcer-3.6.3`, đọc ngày 2026-12-28.
- Vitest: <https://vitest.dev/guide/coverage.html>, <https://vitest.dev/config/coverage.html>; reporter `blob` và `--merge-reports`: <https://vitest.dev/guide/reporters.html>, đọc ngày 2026-12-28.
- `antrun:run`: <https://maven.apache.org/plugins/maven-antrun-plugin/run-mojo.html>. `--excludeTaskDependencies`: `pnpm nx run-many --help`.
- Nx với Maven: [0009](0009-monorepo-tooling-nx.md).
