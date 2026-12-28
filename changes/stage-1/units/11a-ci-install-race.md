---
title: "Đơn vị 11a: CI hỏng ngẫu nhiên ở install"
---

## Unit

- Số và tên: 11a, CI hỏng ngẫu nhiên ở target `install` của Maven. Đơn vị ngoài kế hoạch, phiên điều phối mở ngày 2026-12-28.
- Task trong kế hoạch: không có.
- Nhánh: `stage-1/11a-ci-install-race`, tạo từ `main` ở commit `d62e07c` (merge của pull request #30).
- Commit:
  - `fix: run the maven batch runner of nx with one worker`: toàn bộ thay đổi.
  - `docs: record the ci runs of stage 1 unit 11a`: liên kết pull request và các lần chạy CI.
  - `fix: keep the output of nx visible when task arguments follow`: sửa theo vòng soát độc lập.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/32>. Kết quả CI của commit cuối xem ở pull request #32.

## What changed and why

Kiểm tra bắt buộc `check` hỏng lúc có lúc không, kể cả trên `main`, với câu `The packaging plugin for project <module> did not assign a file to the build artifact`.

**Nguyên nhân.** Hai lỗi của Nx cộng lại; giải thích đầy đủ ở [0009](../../../docs/architecture/09-decisions/0009-monorepo-tooling-nx.md), mục "Một luồng cho bộ chạy theo lô":

1. Bộ chạy Maven của `@nx/maven` dùng nhiều luồng và làm mất kết quả của task đã xong, nên Nx chạy lại chúng.
2. Lượt chạy lại mất thứ tự. Hai task tranh nhau là `compile` và `install` của cùng một module: `compile` đặt artifact về thư mục `target/classes`, `install` chạy ngay sau thì hỏng.

**Thay đổi.**

- `scripts/nx-maven.sh`: chạy Nx với bộ chạy Maven một luồng, và làm bước hỏng khi có kết quả bị mất hoặc khi một tiến trình `java` như tiến trình test báo đã đọc giới hạn một bộ xử lý. `check.sh` gọi script này ở bước `nx` và bước `coverage`.
- POM cha: Surefire giấu `JDK_JAVA_OPTIONS` khỏi tiến trình test.
- `nx.json`: `JDK_JAVA_OPTIONS` là đầu vào của mọi task Maven.
- `scripts/test/nx-maven.test.sh`: test của script.

Chạy trên máy (không có `NX_BASE`), bước `nx` nay in đầu ra của mọi task như trên CI, vì phần kiểm đọc đầu ra đó.

## Evidence

### Từ log CI

Lần chạy 52170481090 (`main`, `d62e07c`) và 52189327776 (pull request #31, `74fa1ef`), log đầy đủ của job:

| | `main` | #31 |
| --- | --- | --- |
| Lượt 1 | 103 task, đều thành công | 118 task, đều thành công |
| Kết quả bị mất ở lượt 1 | 43 | 57 |
| Số task của lượt 2 | 43 | 57 |
| Thứ tự ở lượt 2 | `test-support`: `package`, `compile`, `install` hỏng | `contracts-events`: `package`, `compile`, `install` hỏng |

Dòng ngay trước chỗ hỏng: `[WARNING] Overwriting artifact's file from .../test-support-0.1.0-SNAPSHOT.jar to .../target/classes`.

Vì sao nay mới thấy: trong 45 lần chạy CI đã đọc, 38 lần có lô Maven, và phần lớn các lần xanh cũng có lượt chạy lại. Các lần của đơn vị 09 có 81 task và không mất kết quả nào ở lô chính. Từ đơn vị 10, `wallet-ledger` phụ thuộc `contracts-events`, lô có 103 task trở lên và mất 38 đến 57 kết quả. Quan hệ này suy ra từ log, chưa thử bằng cách gỡ phụ thuộc.

### Trên máy

Bản sao riêng của repo, `run-many -t install -p contracts-events,platform-support --skip-nx-cache` (88 task, có test chạy Keycloak thật, không có test của ledger):

| Cách chạy | Số lần | Kết quả |
| --- | --- | --- |
| Như cũ | 6 | **4 đỏ** với đúng câu lỗi trên; 2 xanh, 275 và 331 giây. Lần nào cũng mất kết quả |
| Ép `compile` và `install` vào một lô không có thứ tự | 5 | **5 đỏ** |
| Như trên, một luồng | 5 | **5 đỏ**: lỗi 2 vẫn còn |
| Một luồng | 14 | 14 xanh, một lượt, 0 kết quả mất, 44 đến 56 giây |
| Một luồng, cache ấm | 4 | 4 xanh, 0 kết quả mất |
| `NX_BATCH_MODE=false` | 2 | 2 xanh, 253 và 264 giây |

Trong 14 lần một luồng, hai lần chạy chồng với lần chạy khác. Ba trong 14 lần dùng đúng thay đổi của đơn vị này; các lần còn lại đặt biến bằng tay.

Phần kiểm của `nx-maven.sh` trên Windows, cùng nhóm 88 task, chạy lại với bản cuối của script (bản ở commit sửa theo vòng soát):

| Biến thể | Mã thoát | Log |
| --- | --- | --- |
| Bỏ giới hạn một luồng, 3 lần | 1, 1, 1 | `lost the results of these tasks`; lượt đầu mất 42, 47, 42 kết quả. Lần 1 và 3 Nx tự báo xanh, chỉ phần kiểm làm đỏ; lần 2 hỏng thật ở `install` |
| Bỏ phần giấu biến trong POM | 1 | `a java process reported that it read -XX:ActiveProcessorCount=1`, 6 dòng `Picked up JDK_JAVA_OPTIONS` |
| Đúng như thay đổi, 3 lần | 0, 0, 0 | một lượt, 0 kết quả mất, 0 dòng `Picked up` |

Bản đầu của script được chạy với cùng ba biến thể và cũng đỏ, đỏ, xanh. Trên Windows đó là bản trước khi sửa dòng ShellCheck báo ở dưới; trên CI là bản ở `c8bf2b2`.

Lời gọi có `--`, `run dev.walletplatform:contracts-events:test --skip-nx-cache -- -Dx=1`:

| Script | POM | Mã thoát | Log |
| --- | --- | --- | --- |
| Bản ở `e3ce8b2` | bỏ phần giấu biến | **0** | không có đầu ra của task, nên phần kiểm không thấy gì |
| Bản cuối | bỏ phần giấu biến | 1 | 2 dòng `Picked up JDK_JAVA_OPTIONS` |
| Bản cuối | đúng như thay đổi | 0 | 37 task, 0 dòng `Picked up` |

`check.sh` không gọi script với `--`, nên các lần chạy CI không bị ảnh hưởng.

Phần kiểm giới hạn cũng làm đỏ một lời gọi không có test, `run dev.walletplatform:platform-parent:validate`, khi đặt `NX_VERBOSE_LOGGING=true` hoặc `NX_BATCH_MODE=false`: dòng nhắc khi đó là của chính bộ chạy hoặc của Maven. Thông báo nay nói đúng điều thấy được, và 0009 ghi việc phải làm nếu chuyển sang `NX_BATCH_MODE=false`.

Cả bộ kiểm tra với bản đầu, hai lần, không chạy gì song song:

```text
$ bash scripts/check.sh   # lần 1, không có cache của task Maven
(118 task Maven trong một lượt, 0 kết quả mất; ledger: Tests run: 356, Failures: 0, Errors: 0, Skipped: 0)
== shell: shellcheck
scripts/nx-maven.sh:25:72: warning: In pipefail mode, the exit code of grep -q/-m/-L is subject to a race. [SC2337]
(mã thoát 123)

$ bash scripts/check.sh   # lần 2, sau khi sửa dòng đó; test Java lấy từ cache
== all checks passed
(mã thoát 0)
```

Sau khi sửa theo vòng soát:

```text
$ bash scripts/test/nx-maven.test.sh   # mới thêm ba ca `--`, script chưa sửa
FAIL a lost result with arguments for the task: exit code 0, expected 1
(7 dòng FAIL, đều ở ba ca có `--`; mã thoát 1)

$ bash scripts/test/nx-maven.test.sh   # bản cuối
nx-maven.test.sh: ok

$ bash scripts/check.sh   # bản cuối; test của ledger lấy từ cache vì không đầu vào Java nào đổi
== all checks passed
(mã thoát 0; 0 kết quả mất)
```

Test của ledger không nhận giới hạn: log lần 1 có 0 dòng `Picked up JDK_JAVA_OPTIONS`. Dòng này sẽ hiện nếu có, vì cùng log có dòng `Picked up JAVA_TOOL_OPTIONS` do chính các tiến trình test in ra cho một biến khác đang đặt trên máy.

### Trên CI

Ba lần chạy `check` trên cùng commit `c8bf2b2`, tức bản đầu của script (lần đầu và hai lần chạy lại để đo), đọc từ log đầy đủ của job. Lần chạy 52201778721:

| Lần | Lượt ở bước `nx` | Kết quả mất | `Picked up JDK_JAVA_OPTIONS` | Ledger | Job `check` |
| --- | --- | --- | --- | --- | --- |
| 1 | 1 (118 task) | 0 | 0 | 356 test qua | xanh, 456 giây |
| 2 | 1 (118 task) | 0 | 0 | 356 test qua | xanh, 508 giây |
| 3 | 1 (118 task) | 0 | 0 | 356 test qua | xanh, 576 giây |

Bước `coverage` chạy một lô riêng 2 task, cũng không mất kết quả; trước thay đổi, lô này mất một kết quả ở cả năm lần xanh nói dưới đây. Năm lần xanh gần nhất của đơn vị 10 và 11, trước thay đổi, mất 604 đến 800 giây.

Phần kiểm trên máy chạy CI: pull request tạm #33 (đã đóng, không merge), lần chạy 52201810883, cùng nhóm 88 task như trên máy:

| Biến thể | Kết quả | Log |
| --- | --- | --- |
| Bỏ giới hạn một luồng | đỏ, như mong đợi | 8 lượt, lượt đầu mất 36 kết quả; mọi task đều thành công, nên không có phần kiểm thì bước này xanh |
| Bỏ phần giấu biến trong POM | đỏ, như mong đợi | 6 dòng `Picked up JDK_JAVA_OPTIONS` từ các tiến trình test |
| Đúng như thay đổi | xanh | 1 lượt, 0 kết quả mất, 0 dòng `Picked up` |

Biến thể thứ hai cũng là đối chứng cho bảng trên: tiến trình test nào nhận giới hạn thì log CI có dòng đó.

### Tiến trình `java` con

Tìm trong mọi `pom.xml` và script: dưới hai bước dùng `nx-maven.sh`, chỉ Surefire mở tiến trình `java` riêng. `antrun`, `enforcer`, `jacoco`, `spring-boot` chạy trong tiến trình Maven; `protoc` và `buf` không phải Java; các container không nhận biến của máy. Repo không dùng Failsafe. `spikes/` nằm ngoài reactor. Structurizr và trang web tài liệu là bước khác, không có biến này.

### Chưa chứng minh

- Ba lần xanh trên CI là ít so với một lỗi ngẫu nhiên. Bằng chứng chính là số kết quả mất bằng 0 và cách bộ chạy một luồng làm việc, không phải số lần xanh.
- Lỗi 2 còn đó, và không thuộc nrwl/nx#38232. Đồ thị khuyết do cache trúng một phần vẫn có thể gây lỗi; 4 lần cache ấm chưa gặp.
- Phần kiểm dựa vào dạng dòng `NX_RESULT:` của `@nx/maven` 24.1.1. Bản mới đổi dạng dòng thì phần kiểm im lặng; 0009 ghi cách thử khi nâng.
- Chưa chạy Nx 24.2.1. Hai file gây lỗi trên nhánh `master` giống bản đang dùng: agent làm đơn vị so ngày 2026-12-28, vòng soát độc lập không kiểm lại. Nguồn `InstallMojo.java` nêu ở 0009 cũng vậy.

## Docs touched

- `docs/architecture/09-decisions/0009-monorepo-tooling-nx.md`: nguyên nhân, các phương án, điều kiện gỡ, nguồn.
- `docs/how-to/run-checks.md`: hai bước đổi lệnh, mục "Chạy Nx với task Maven", thông báo lỗi mới.
- `CLAUDE.md`: lệnh và bản đồ thư mục.

## Self-check questions

1. Task `install` đã thành công ở lượt 1. Vì sao nó còn chạy lần nữa?
2. Kết quả bị mất đi đâu, và vì sao chỉ mất khi có luồng thứ hai?
3. Các pha của một module là một chuỗi. Vì sao ở lượt 2 `compile` có thể chạy sau `package`?
4. Vì sao chạy lại job cho tới khi xanh không phải là cách sửa, và một lần xanh không chứng minh gì?
5. Giới hạn một bộ xử lý mà lọt vào tiến trình test thì hại gì, và làm sao biết nó không lọt?
6. Vì sao `JDK_JAVA_OPTIONS` phải là đầu vào của cache?
7. Vì sao phần kiểm không coi "có lượt thứ hai" là lỗi?

## Owner result

Chưa có.

## Review hours

Chưa có.
