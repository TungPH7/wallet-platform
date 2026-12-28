---
title: "0009. Công cụ monorepo: Nx, nối Maven bằng @nx/maven"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 07.

## Context and Problem Statement

Repo chứa service viết bằng năm ngôn ngữ (Java, TypeScript, .NET, Go, Python) và các hợp đồng dùng chung (protobuf, OpenAPI, sự kiện) sinh code cho cả năm. Sửa một hợp đồng phải build và test lại mọi service dùng nó, còn sửa một trang tài liệu thì không được kéo theo build nào. Cần một công cụ biết đồ thị phụ thuộc giữa các dự án, chỉ chạy việc mà một thay đổi chạm tới, và lưu kết quả để không chạy lại việc đã chạy.

Thiết kế tổng mục 7.3.1 đã chọn Nx (chốt ngày 2026-12-11) với điều kiện: chặng 0 phải chạy thử plugin Maven hoặc Gradle của Nx trên Windows với Git Bash trước khi dựng repo, vì tài liệu của Nx không nói gì về Windows. Trang này ghi kết quả lần chạy thử đó (Task 7 của chặng 0) và cách nối Maven vào Nx.

Phạm vi: công cụ điều phối task của cả repo, và cách Nx nhìn thấy các module Maven. Phiên bản Java, Spring Boot và việc chọn Maven hay Gradle nằm ở [0017](0017-java-25-spring-boot-4-maven.md).

## Decision Drivers

- Tự đọc file build của từng ngôn ngữ để dựng đồ thị phụ thuộc, không khai tay rồi giữ đồng bộ tay.
- Chỉ chạy task mà thay đổi chạm tới (`affected`), cả trên máy và trong CI.
- Lưu và dùng lại kết quả task (cache).
- Chạy được trên Windows 10 với Git Bash và trên Linux của CI, cùng một lệnh `bash scripts/check.sh`.
- Có đường lui rõ ràng nếu plugin thay đổi hoặc hỏng.

## Considered Options

- Nx, nối Maven bằng plugin `@nx/maven`
- Turborepo
- Không dùng công cụ monorepo: script gọi thẳng `mvn`, `pnpm` và công cụ của từng ngôn ngữ

Trong phương án Nx, thứ tự thử cho phần Java đã định trước: `@nx/maven`, rồi `@nx/gradle`, rồi `project.json` viết tay gọi `mvn` qua `nx:run-commands`, khai phụ thuộc bằng `implicitDependencies`. Chỉ chuyển sang phương án sau khi phương án trước không đạt năm tiêu chí ở mục Confirmation.

## Decision Outcome

Chọn "Nx, nối Maven bằng plugin `@nx/maven`" (Nx 24.1.1, `@nx/maven` 24.1.1), vì đây là phương án duy nhất tự đọc file build của nhiều ngôn ngữ, và `@nx/maven` đạt cả năm tiêu chí trên Windows và Linux. Đạt trên Windows có một điều kiện: biến `MAVEN_HOME` phải trỏ tới Maven mà mise ghim; `scripts/check.sh` tự đặt biến này. Không cần thử `@nx/gradle` hay `project.json` viết tay.

Bác "Turborepo", vì nó chạy ngôn ngữ khác qua script trong `package.json`, không đọc tham chiếu `.csproj`, và phụ thuộc giữa các dự án không phải JavaScript phải khai tay rồi giữ đồng bộ tay. Turborepo vẫn là lab trên phần JS/TS ở chặng 6.

Bác "Không dùng công cụ monorepo", vì khi đó mỗi script phải tự biết dự án nào phụ thuộc dự án nào và tự lưu kết quả; đó chính là việc của công cụ monorepo.

### Plugin "thử nghiệm" nghĩa là gì với repo này

Tài liệu của Nx ghi: "The `@nx/maven` plugin is currently experimental. Features and APIs may change." Với repo này, những chỗ sau phụ thuộc vào cách plugin làm việc hôm nay; một bản `@nx/maven` mới có thể đổi bất kỳ chỗ nào:

- **Tên dự án.** Plugin đặt tên theo `groupId:artifactId`, ví dụ `dev.walletplatform:build-smoke`. Lệnh nào gọi tên dự án sẽ hỏng nếu cách đặt tên đổi.
- **Tên target.** `scripts/check.sh` chạy target `test` mà plugin suy ra từ pha `test` của Maven. Nếu plugin đổi tên target (hoặc ta bật `targetNamePrefix`), bước Nx của `check.sh` vẫn thoát 0 nhưng không chạy test Java nào. Đây là chỗ nguy hiểm nhất, vì nó hỏng một cách im lặng. Từ đơn vị 13 của chặng 0, trước các bước Nx, `check.sh` chạy `scripts/check-nx-projects.sh`: script đọc các module Maven từ `pom.xml` gốc và thẻ `<module>` (đệ quy), đọc các gói của workspace từ `pnpm -r ls`, rồi đòi mỗi module Maven là dự án Nx có target `test`, và mỗi gói khai script `lint`, `typecheck`, `test` hoặc `build` là dự án Nx có target cùng tên (hỏi bằng `nx show projects --with-target <target> --json`). Thiếu một cặp thì script in tên dự án và target rồi thoát 1. Thử bật `targetNamePrefix` thì script báo thiếu cả ba module, trong khi `nx run-many -t test` in `0 tasks` và thoát 0. Script không bắt được một script bị xoá hay đổi tên ngay trong `package.json`, vì khi đó nguồn để suy ra cũng mất; thay đổi ấy hiện trong diff của pull request. Ngoại lệ là `pact-generate` (từ đơn vị 15 của chặng 1): `pact-verify` của bên phát nêu tên bên nghe, nên script còn một nguồn thứ hai để suy ra và báo khi script đó mất.
- **Đầu vào của task.** `nx affected` của Nx 24 chọn task theo đầu vào (inputs) của nó. Đầu vào của task Maven do plugin suy ra (file `pom.xml`, `src/main`, `src/test`, thư mục `target` của dự án phụ thuộc). Plugin suy ra thiếu thì `affected` bỏ sót test; suy ra thừa thì chạy thừa. Plugin không tính `mise.toml`, nơi ghim bản Java và Maven, nên `nx.json` thêm nó vào đầu vào của mọi task Maven: named input `toolchain`, gắn qua `targetDefaults` với token `"..."` để giữ nguyên đầu vào plugin đã suy ra. Từ đơn vị 06b của chặng 1, khoá là `"*"`, `"package"` và `"test"`, lọc theo executor `@nx/maven:maven`, vì một khoá theo tên executor sẽ thắng khoá theo tên target; `package` và `test` cần thêm goal (xem dưới và [0028](0028-test-coverage-gate.md)). Dự án TypeScript chạy script của `package.json` (executor `nx:run-script`) không có đầu vào khai sẵn, nên Nx chỉ tính file trong thư mục dự án; `nx.json` cho chúng `default` và `^default`, trong đó `default` gồm file của dự án và `sharedGlobals` (`mise.toml`, `tsconfig.base.json`, `eslint.config.mjs`, `.prettierrc.json`, `.editorconfig` ở gốc repo). File cấu hình gốc mới mà công cụ đọc thì phải thêm vào `sharedGlobals`, nếu không `affected` và cache bỏ qua nó.
- **Đầu ra của `generate-sources`.** Plugin chỉ khai `target/nx-build-state.json` là đầu ra của target này, không khai mã mà một plugin Maven khác sinh ra. Đơn vị 03 của chặng 1 đo được: sửa file `.proto` rồi trả lại như cũ thì Nx lấy `generate-sources` từ cache, còn trên đĩa vẫn là mã sinh của lần sửa. Vì vậy `libs/java/contracts-events/project.json` khai thêm đầu vào `contracts/events/` và đầu ra `target/generated-sources/protobuf`. Module Maven nào sinh mã thì phải khai như vậy.
- **Bản `nx-maven-plugin` trong `pom.xml` gốc.** `nx add @nx/maven` thêm `dev.nx.maven:nx-maven-plugin` 0.0.21 vào `pom.xml` gốc; số này phải khớp `@nx/maven` đang cài (`nx migrate` sửa cả hai).
- **Bộ chạy theo lô (batch runner).** Mặc định plugin gom các task Maven vào một tiến trình Java. Trên Windows, khi bộ chạy không tìm thấy thư mục Maven, nó gọi `mvn` bằng `ProcessBuilder` của Java và hỏng (xem mục Confirmation). `check.sh` tránh lỗi này bằng `MAVEN_HOME`. Với hơn một luồng, bộ chạy còn làm mất kết quả của task; xem [Một luồng cho bộ chạy theo lô](#một-luồng-cho-bộ-chạy-theo-lô).
- **Bộ chạy theo lô bỏ qua profile của Maven.** Target `pact-verify` của `wallet-ledger` cần profile `pact-provider`. Khai nó bằng executor `@nx/maven:maven` với `"args": ["-Ppact-provider"]` thì target vẫn xanh, nhưng profile không được bật: 315 test thường chạy, còn test cần chạy thì không. Bộ chạy cho Maven 3 không đọc cờ `-P`, và không báo gì. Vì vậy target này gọi thẳng `mvn` bằng `nx:run-commands`. Nó đặt `JDK_JAVA_OPTIONS` rỗng, vì giới hạn một bộ xử lý chỉ dành cho bộ chạy theo lô. Target mới nào cần profile thì cũng phải làm như vậy (đơn vị 15 của chặng 1).
- **`package` chạy khi các pha trước lấy từ cache.** Plugin nạp lại jar của lần build trước làm kết quả của module, rồi `jar:jar` từ chối ghi đè: `You have to use a classifier to attach supplemental artifacts ...`. Đơn vị 06b của chặng 1 gặp lỗi này, và lần đó mọi lần chạy sau đều hỏng. Dựng lại được ngay trên `main` trước đơn vị đó (`546eda4`): chạy `nx run dev.walletplatform:test-support:package`, rồi chạy lại với `--excludeTaskDependencies --skip-nx-cache`. Đây là lỗi còn mở của Nx (nrwl/nx#38232, đọc ngày 2026-12-26). `nx.json` tránh nó bằng cách thêm `compiler:compile` vào đầu target `package`: Maven đặt lại kết quả của module, và không biên dịch lại khi class đã mới. Cách tránh nêu trong nrwl/nx#38232 đặt việc này trong POM cha; ở đây cách đó làm hỏng `mvn package` gọi thẳng, vì khi ấy `jar` chạy trước `compile`. Gỡ nó khi Nx sửa lỗi.
- **Lần chạy thứ hai trên bản sao mới không lấy được test từ cache.** Mọi pha của một module vừa đọc vừa ghi `target/nx-build-state.json`, mỗi pha một nội dung, nên khoá cache tính ở lần đầu không khớp ở lần sau. Khoá ổn định sau vài lần chạy: người soát đo được tỉ lệ lấy từ cache 42%, 53%, 58%, 97%, 97% ở lần thứ hai tới thứ sáu. Bằng chứng ở bản ghi `changes/stage-1/units/06b-quality-gates-and-ledger-container.md`.
- **Phụ thuộc vào `install`.** Target `test` của một module phụ thuộc target `install` của các module nó cần, nên chạy test qua Nx ghi bản SNAPSHOT của module đó vào kho Maven cục bộ. Task `install` không được cache (`cache: false`).

Đường lui, theo đúng thứ tự đã định: (1) ghim lại `@nx/maven` ở bản cuối còn chạy, (2) chuyển sang `@nx/gradle` (Nx không ghi plugin này là thử nghiệm), (3) bỏ plugin, viết `project.json` cho từng module với target gọi `mvn -pl <module>` qua `nx:run-commands`, khai phụ thuộc bằng `implicitDependencies`, tự khai `inputs` và `outputs`. Gỡ `@nx/maven` gồm: bỏ mục `plugins` trong `nx.json`, bỏ khối `nx-maven-plugin` trong `pom.xml` gốc, bỏ `@nx/maven` khỏi `package.json`, bỏ dòng `MAVEN_HOME` trong `check.sh`, bỏ `scripts/nx-maven.sh` cùng test của nó và cho bước `nx`, bước `coverage` của `check.sh` gọi thẳng Nx, bỏ named input `batchRunner` trong `nx.json`, bỏ `JDK_JAVA_OPTIONS` khỏi `excludedEnvironmentVariables` của Surefire trong POM cha, và cho `scripts/check-nx-projects.sh` biết tên dự án Maven mới (phương án `project.json` vẫn phải có target `test` cho mỗi module). Mã Java không đổi.

### Ba thiết lập của `nx.json` ngoài đồ thị dự án

Thêm ở đơn vị 13 của chặng 0, sau vòng soát cuối chặng:

- **`"neverConnectToCloud": true`.** Repo không dùng Nx Cloud. Trước khi đặt, log CI in một đường dẫn `https://cloud.nx.app/connect/...` mới ở mỗi lần chạy (lần chạy 48916176246 và 48914714591), tức Nx gọi tới Nx Cloud dù repo chưa kết nối. Tài liệu `nx.json` nói thiết lập này làm mọi lần thử kết nối thất bại. Việc nó cũng chặn luôn lời gọi đó thì tài liệu không nói; điều này đọc từ mã của gói `nx` 24.1.1 (hàm `isNxCloudDisabled` trả true khi `NX_NO_CLOUD` là `true` hoặc `neverConnectToCloud` được đặt) và kiểm lại bằng log CI của pull request đơn vị 13 (bản ghi đơn vị 13).
- **`"analytics": false`.** Tài liệu ghi: khi không đặt, Nx hỏi ở lần chạy đầu trong terminal tương tác. Câu hỏi đó có thể dừng `check.sh` chạy tay, và câu trả lời được ghi vào `nx.json` (file đang theo dõi). Schema của `nx.json` trong gói khai trường này kiểu boolean; `false` là không cho Nx thu thập số liệu dùng.
- **`"cacheDirectory": ".nx/cache"`.** Mặc định Nx 24 để cache task ở `~/.nx/<id>/cache` trong thư mục người dùng, dùng chung cho mọi bản checkout của workspace. Đơn vị 12 thấy một bản clone mới vẫn lấy kết quả từ cache chung đó, nên "chạy lạnh" trên máy không thật sự lạnh, và cache nằm trên ổ hệ thống. Đặt cache trong workspace thì nó nằm cùng ổ với repo và đi theo từng bản checkout. Thư mục `.nx/` đã có trong `.gitignore`; markdownlint bỏ qua file git bỏ qua (`"gitignore": true`), kiểm tra an toàn công khai chỉ đọc file đã đưa vào git, `docs-tools` chỉ đọc `docs/`, Prettier và ESLint chỉ chạy trong `tools/docs-tools`. Cache cũ trong thư mục người dùng không bị xoá tự động; chủ dự án tự xoá nếu muốn.

### Thứ tự build khai một lần trong `nx.json`

Thêm ở đơn vị 03 của chặng 1, khi repo có mã sinh đầu tiên. `lint`, `typecheck`, `test` của một project phải chạy sau khi các project nó phụ thuộc đã sinh mã:

- **Gói TypeScript**: khoá `nx:run-script` của `targetDefaults` có `"dependsOn": ["^build"]`, nên mọi script chạy qua Nx, kể cả `build`, chờ `build` của các gói phụ thuộc. Không đặt nó theo tên target, vì khi có cả khoá theo executor lẫn khoá theo tên thì chỉ khoá theo executor được áp. Đã thử: thêm khoá `typecheck` thì `typecheck` của `docs-tools` không có `dependsOn`.
- **Module Maven**: `@nx/maven` đã khai mọi pha phụ thuộc `install` của các module nó cần, nên `nx.json` không thêm gì.
- **Project tự sinh mã cho chính mình** khai thêm trong `package.json` của nó, giữ mặc định bằng `"..."`: `"dependsOn": ["...", "build"]`. Bỏ `"..."` là mất `^build`.
- **File ngoài thư mục project**, như `contracts/`, đưa vào named input `default` của project sinh mã. Project phụ thuộc nó thấy thay đổi qua `^default`.

### Một luồng cho bộ chạy theo lô

Thêm ở đơn vị 11a của chặng 1. Các bước Nx có thể chạy task Maven gọi `scripts/nx-maven.sh`. Script đặt `JDK_JAVA_OPTIONS=-XX:ActiveProcessorCount=1` cho riêng lệnh Nx đó, và kiểm log sau khi chạy.

**Vấn đề.** Kiểm tra `check` hỏng lúc có lúc không ở target `install` của một module không ai sửa: `The packaging plugin for project test-support did not assign a file to the build artifact`. Nguyên nhân gồm hai lỗi của Nx:

1. *Mất kết quả.* Bộ chạy có số luồng bằng số bộ xử lý. Mỗi luồng ghi kết quả của task ra `System.err`, nhưng trong lúc một luồng khác đang chạy Maven thì `System.err` của cả tiến trình bị thay bằng một luồng ghi ra stdout. Kết quả ghi đúng lúc đó không tới Nx. Nx coi task là chưa xong và chạy lại nó trong một lượt mới, dù task đã thành công.
2. *Mất thứ tự.* Khi bỏ task đã xong khỏi đồ thị, Nx bỏ luôn các cạnh đi qua nó. Nếu chỉ kết quả của `test` tới nơi thì ở lượt sau `compile` và `install` của cùng module không còn thứ tự với nhau. `compile` đặt artifact của module về thư mục `target/classes`; `install` chạy sau nó thì hỏng, vì plugin đòi một file. Trạng thái sai còn được ghi vào `target/nx-build-state.json` nên có thể làm hỏng lượt kế tiếp.

Việc chạy lại đã có trong nhiều lần CI xanh trước đó, chỉ là thứ tự tình cờ không gây hại. Từ khi `wallet-ledger` phụ thuộc `contracts-events`, mỗi thay đổi của ledger kéo theo hai chuỗi task chạy song song, và số kết quả bị mất tăng.

**Vì sao một luồng là đủ cho lỗi 1.** Luồng duy nhất chỉ ghi kết quả sau khi lời gọi Maven của nó đã trả lại `System.err`, và không có luồng nào khác đang ở trong Maven. Không kết quả nào mất thì không có lượt chạy lại. Song song cũng không mất gì, vì bộ chạy đã khoá để mỗi lúc chỉ có một lời gọi Maven.

**Các phương án**, đo trên cùng một nhóm 88 task (`install` của `contracts-events` và `platform-support`, không dùng cache):

| Phương án | Kết quả | Thời gian một lần chạy |
| --- | --- | --- |
| Để nguyên | 4 trên 6 lần hỏng ở `install`; lần nào cũng mất kết quả | 275 và 331 giây ở hai lần xanh |
| A. Một luồng (chọn) | 14 lần đều xanh, một lượt, không mất kết quả | 44 đến 56 giây |
| B. Tắt chế độ theo lô, `NX_BATCH_MODE=false` | 2 lần đều xanh | 253 và 264 giây |
| C. Thêm goal `compile` và `jar` vào trước `install` | Không thử: che lỗi, còn task và test vẫn chạy hai lần | |
| D. Chờ Nx sửa | Kiểm tra bắt buộc tiếp tục hỏng ngẫu nhiên | |

Trên CI, ba lần chạy `check` với phương án A đều có một lượt và không mất kết quả; job mất 456 đến 576 giây, so với 604 đến 800 giây ở năm lần xanh ngay trước đó. B là đường lui nếu A không giữ được. Chuyển sang B thì phải bỏ giới hạn một bộ xử lý và phần kiểm giới hạn đó khỏi `nx-maven.sh`: ở B mỗi task là một lệnh `mvn` riêng, chính lệnh đó đọc `JDK_JAVA_OPTIONS`, in dòng nhắc, và phần kiểm làm bước hỏng dù không test nào nhận giới hạn.

**Test không được thấy giới hạn này.** `JDK_JAVA_OPTIONS` được mọi tiến trình `java` con thừa kế, và test đồng thời của ledger trên một bộ xử lý sẽ yếu đi mà không ai biết. Surefire là plugin duy nhất mở tiến trình `java` riêng trong các bước này; POM cha giấu biến bằng `excludedEnvironmentVariables`. Plugin mới có mở `java` riêng (ví dụ Failsafe) thì phải giấu biến như vậy.

**`nx-maven.sh` làm bước hỏng khi:**

- log có dòng kết quả `NX_RESULT:` của một task. Bình thường `@nx/maven` đọc các dòng này từ stderr của bộ chạy và không in chúng, nên dòng nào hiện ra là một kết quả đã mất. Số lượt không dùng làm dấu hiệu, vì khi cache trúng một phần, Nx chạy nhiều lượt mà không mất gì.
- lệnh Nx thoát 0 mà log có dòng `NOTE: Picked up JDK_JAVA_OPTIONS` với giới hạn trên. Trình khởi động `java` luôn in dòng này khi đọc biến. Dòng này không nói là tiến trình nào: ở cách chạy của `check.sh` đó là một tiến trình test, còn với `NX_BATCH_MODE=false` hoặc `NX_VERBOSE_LOGGING=true` thì có thể là Maven hoặc chính bộ chạy theo lô.

Cả hai phần kiểm cần `--output-style=static`. Script đặt cờ này ngay sau tên lệnh của Nx, vì mọi thứ sau `--` của người gọi được chuyển cho task: cờ nằm sau đó thì Nx không in đầu ra và phần kiểm không thấy gì.

`JDK_JAVA_OPTIONS` là đầu vào của mọi task Maven trong `nx.json` (named input `batchRunner`), để kết quả ghi khi chạy tay không có giới hạn không được phát lại trong `check.sh`.

**Chưa sửa được:** lỗi 2. Lỗi này không thuộc nrwl/nx#38232, nên issue đó đóng thì lỗi 2 vẫn có thể còn. Nó đọc được từ mã của gói `nx` (hàm `removeTasksFromTaskGraph`) và dựng lại được trên máy; tìm issue của Nx theo tên hàm đó ngày 2026-12-28 thì không thấy issue còn mở nào. Ép `compile` và `install` của một module vào một lô không có thứ tự thì vẫn hỏng 5 trên 5 lần dù một luồng. Cache trúng một phần cũng tạo ra đồ thị khuyết; 4 lần chạy với cache ấm chưa gặp lỗi.

**Khi nào gỡ:** khi phần mất kết quả (lỗi 1) của nrwl/nx#38232 được sửa và bản có sửa đã cài. Bỏ giới hạn trong `nx-maven.sh`, giữ phần kiểm log, chạy vài lần không cache: log không có `NX_RESULT:` thì gỡ được. Mỗi lần nâng `@nx/maven` cũng phải thử bỏ giới hạn: nếu lỗi còn mà phần kiểm không đỏ thì dạng dòng kết quả đã đổi và phần kiểm phải sửa theo.

### Consequences

- Good, because Nx tự dựng đồ thị từ `pom.xml`: `build-smoke` phụ thuộc `platform-parent` mà không ai phải khai.
- Good, because một thay đổi chỉ ở `docs/` không chạy task Maven nào, còn thay đổi mã Java chạy đúng test của module đó (tiêu chí 4 và 5).
- Good, because test Java dùng chung cache của Nx với các dự án TypeScript.
- Bad, because plugin còn thử nghiệm; mỗi lần nâng Nx phải chạy lại năm tiêu chí.
- Bad, because chạy `pnpm nx ...` bằng tay trên Windows mà không đặt `MAVEN_HOME` thì mọi task Maven hỏng. `check.sh` đặt biến này; chạy tay thì đặt như dòng `MAVEN_HOME=` trong `check.sh`.
- Bad, because ở chế độ theo lô, bộ chạy của plugin tự nạp Maven vào tiến trình của nó, nên không đọc biến `MAVEN_ARGS` và `.mvn/maven.config` (vấn đề mở nrwl/nx#38231). Muốn đổi kho Maven cục bộ cho task chạy qua Nx thì truyền `-Dmaven.repo.local=...` qua `JAVA_TOOL_OPTIONS`; lệnh `mvn` gọi thẳng vẫn đọc `MAVEN_ARGS`.
- Bad, because pha nào của Maven cũng thành một task Nx: chạy `test` của `build-smoke` là 37 task.
- Bad, because để dựng đồ thị dự án, plugin chạy Maven đọc mọi `pom.xml` ở mỗi lần chạy CI, kể cả khi chỉ sửa tài liệu, nên lần chạy nào không có sẵn kho Maven cũng tải POM cha của Spring Boot từ Maven Central. Lần chạy CI đầu tiên của đơn vị 07 hỏng ở bước này vì Maven Central trả `429 Too Many Requests`; chạy lại thì qua. Job `check` vì thế lưu `~/.m2/repository` bằng `actions/cache`, khoá theo hệ điều hành và hash các `pom.xml`. Đổi `pom.xml` thì khoá mới chưa có, `restore-keys` lấy bản cũ gần nhất và Maven chỉ tải phần thiếu. Cache chỉ giảm số lần tải, không bỏ hẳn: lần chạy khi chưa có cache nào cho nhánh, nhánh `main` hay nhánh đích thì vẫn tải đủ.
- Neutral, because bước `mvn spotless:check` của `check.sh` luôn chạy, kể cả khi chỉ sửa tài liệu. Nó không phải task Nx; tiêu chí 5 nói về task Nx.
- Neutral, because `pom.xml` gốc cũng thành một dự án Nx (`dev.walletplatform:wallet-platform`). Đầu vào của các task của nó là các file `pom.xml` và `mise.toml`, nên thay đổi ở `docs/` không chọn task nào của nó.

### Confirmation

Năm tiêu chí của Task 7, chạy với `@nx/maven` 24.1.1 ngày 2026-12-12. Windows: Git Bash, mise, Java Corretto 25.0.5.1.2, Maven 3.9.16. Linux: GitHub Actions `ubuntu-latest` (ảnh `ubuntu-26.04`), cùng các công cụ do mise cài; một job tạm chạy đúng năm lệnh của bảng, và job `check` của hai pull request tạm nhắm vào nhánh của đơn vị này: #6 chỉ sửa một file trong `docs/`, #7 chỉ sửa `BuildInfo.java` (cả hai đã đóng, không merge). Cả hai máy chạy với `MAVEN_HOME` đặt như `scripts/check.sh`. Lệnh và kết quả đầy đủ nằm trong bản ghi đơn vị `changes/stage-0/units/07-java-nx-trial.md`.

| # | Lệnh | Kết quả phải thấy | Windows | Linux |
| --- | --- | --- | --- | --- |
| 1 | `pnpm nx show projects` | Có `build-smoke` và `platform-parent` cạnh `docs-tools` | Đạt: `dev.walletplatform:platform-parent`, `dev.walletplatform:build-smoke`, `docs-tools`, `dev.walletplatform:wallet-platform` | Đạt: cùng bốn dự án |
| 2 | `pnpm nx show project dev.walletplatform:build-smoke`, rồi `pnpm nx run dev.walletplatform:build-smoke:test` | Maven chạy, 1 test qua | Đạt khi có `MAVEN_HOME`: 37 task, `Tests run: 1, Failures: 0`, 4,6 giây. Không có `MAVEN_HOME`: hỏng, `Cannot run program "mvn"` | Đạt: 37 task, `Tests run: 1, Failures: 0`, `Succeeded: 37` |
| 3 | Chạy lại lệnh ở dòng 2 | Kết quả lấy từ cache của Nx | Đạt: `build-smoke:test [existing outputs match the cache, left as is]`, `Cache: 36/37 hit`; task không cache là `platform-parent:install` | Đạt: `build-smoke:test [local cache]`, `Cache: 36/37 hit` |
| 4 | Sửa `BuildInfo.java`, commit; `pnpm nx affected -t test --base=HEAD~1 --head=HEAD` | Test của `build-smoke` chạy; không có task nào của `docs-tools` | Đạt: chỉ `dev.walletplatform:build-smoke` bị ảnh hưởng, test chạy, `Tests run: 1`; không có task `docs-tools` | Đạt: `1 out of 4 test tasks is affected` (`build-smoke:test`), `Tests run: 1`; pull request #7: chỉ chạy `build-smoke:test` và 36 task nó cần |
| 5 | Sửa một file trong `docs/`, commit; cùng lệnh ở dòng 4 | Không có task nào của `build-smoke` chạy | Đạt: `No tasks were run`; `--explain` in `Nothing affected` | Đạt: `Nothing affected.`, `No tasks were run`; pull request #6: bước Nx in `No tasks were run` |

Lỗi gặp ở dòng 2 trên Windows, khi chưa đặt `MAVEN_HOME`: bộ chạy theo lô không tìm được thư mục Maven, chuyển sang gọi `mvn` bằng `ProcessBuilder`; Java trên Windows không tự thêm đuôi `.cmd`, nên không khởi động được `mvn.cmd` mà mise cài. Log của bộ chạy:

```text
[WARN] Could not determine Maven home directory. Set MAVEN_HOME environment variable, maven.home system property, ensure 'mvn' is in PATH, or install Maven wrapper in ~/.m2/wrapper/
[WARN] MAVEN_HOME not found - using slower subprocess execution
[ERROR] Failed to execute Maven via ProcessBuilder: Cannot run program "mvn" (in directory "<repo>"): CreateProcess error=2, The system cannot find the file specified
```

Mã nguồn `@nx/maven` 24.1.1 cho thấy nguyên nhân: `MavenCommandResolver.kt` trả về tên trần `mvn`, và `MavenHomeDiscovery.kt` tìm Maven theo thứ tự `./mvnw`, `maven.home`, `MAVEN_HOME`, Maven 4 trong `~/.m2/wrapper`, `which mvn`. Theo mã nguồn, trên Linux `which mvn` tìm được Maven nên không gặp lỗi này; các lần chạy trên CI đều có `MAVEN_HOME` nên trường hợp không đặt biến chưa được chạy trên Linux. Hai cách tránh đã thử trên Windows: đặt `MAVEN_HOME` (bộ chạy nạp Maven vào tiến trình, 4,6 giây) và tắt chế độ theo lô bằng `NX_BATCH_MODE=false` (mỗi task một lệnh `mvn`, cũng đạt nhưng mất 2 phút 13 giây). Chọn `MAVEN_HOME`.

Nâng Nx hoặc `@nx/maven` thì chạy lại năm tiêu chí trên cả hai máy, và thử lại phần [một luồng](#một-luồng-cho-bộ-chạy-theo-lô).

## Pros and Cons of the Options

### Nx, nối Maven bằng plugin `@nx/maven`

- Good, because có plugin chính thức cho Maven, Gradle và .NET, tự đọc file build để dựng đồ thị.
- Good, because `nx affected` của Nx 24 chọn từng task theo đầu vào của nó, không chọn cả dự án.
- Good, because chung một cơ chế cache cho mọi ngôn ngữ.
- Bad, because `@nx/maven` còn thử nghiệm và có lỗi trên Windows (mục Confirmation).
- Bad, because Go và Python chỉ có plugin cộng đồng (`@nx-go/nx-go`, `@nxlv/python`) hoặc khai lệnh tay.

### Turborepo

- Good, because cấu hình gọn cho phần JS/TS.
- Bad, because chạy ngôn ngữ khác qua script trong `package.json`; không đọc tham chiếu `.csproj`; phụ thuộc giữa các dự án không phải JavaScript phải khai tay và giữ đồng bộ tay.
- Neutral, because hỗ trợ workspace gốc của Rust, Python, Go còn ở mức thử nghiệm.

### Không dùng công cụ monorepo

- Good, because không thêm công cụ nào.
- Bad, because không có `affected` và cache; mỗi CI chạy lại toàn bộ, hoặc script phải tự tính dự án nào bị ảnh hưởng.

## More Information

Nguồn, đọc ngày 2026-12-12:

- Mẫu MADR 4.0.0: <https://adr.github.io/madr/>, bản phát hành mới nhất <https://github.com/adr/madr/releases> (4.0.0, ngày 2024-09-17).
- Thiết kế tổng mục 7.3.1 (`changes/00-overall/design.md`): lý do chọn Nx, giới hạn với Go và Python, yêu cầu chạy thử trên Windows.
- Nx với Maven: <https://nx.dev/docs/technologies/java/maven/introduction>. Câu "The `@nx/maven` plugin is currently experimental. Features and APIs may change."; yêu cầu Java từ 17, Maven từ 3.6.0; "By default, the target names are the Maven phase names"; "A root `pom.xml` at the workspace root is required". Mã nguồn trang: <https://github.com/nrwl/nx/blob/master/astro-docs/src/content/docs/technologies/java/maven/introduction.mdoc>.
- Nx với Java: <https://nx.dev/docs/technologies/java/introduction>. Liệt kê `@nx/gradle` không kèm chữ thử nghiệm, và `@nx/maven` "(experimental, requires Nx 22+)".
- `nx affected` chọn task theo đầu vào: <https://nx.dev/docs/features/ci-features/affected> ("Nx selects a task when your change touches one of its inputs"; Nx 23 trở về trước chọn theo dự án, `affected.legacy` giữ cách cũ).
- Cache của Nx tính hash từ đầu vào của task: <https://nx.dev/docs/features/cache-task-results>.
- Thứ tự ưu tiên của `targetDefaults`, đọc ngày 2026-12-26: <https://nx.dev/docs/reference/nx-json> ("The name-keyed defaults will not apply so specify the full config on the executor key"); `dependsOn` và `"..."`: <https://nx.dev/docs/reference/project-configuration>; named input của project ghi đè `nx.json`: <https://nx.dev/docs/reference/inputs>. Đối chiếu với mã `target-defaults.js` của gói `nx` 24.1.1.
- Đầu vào của task, `namedInputs`, `sharedGlobals`: <https://nx.dev/docs/reference/inputs>. Task không khai `inputs` thì Nx dùng mặc định `default` và `^default`, với `default` là mọi file trong thư mục dự án (`DEFAULT_INPUTS` và `getNamedInputs` trong `dist/src/hasher/task-hasher.js` của gói `nx` 24.1.1).
- `targetDefaults` theo tên executor, ghi đè giá trị plugin suy ra, và token `"..."` để giữ đầu vào plugin đã suy ra rồi thêm vào: <https://nx.dev/docs/reference/nx-json#target-defaults> ("By default, a target default replaces the corresponding value from a matching inferred task ... The spread token (`"..."`) lets a target default contribute to the base value instead of overwriting it.").
- `actions/cache` v6, ví dụ Maven (`path: ~/.m2/repository`, khoá `${{ runner.os }}-maven-${{ hashFiles('**/pom.xml') }}`, `restore-keys`): <https://github.com/actions/cache/blob/main/examples.md#java---maven>. Phạm vi cache: <https://docs.github.com/en/actions/reference/workflows-and-actions/dependency-caching> ("Workflow runs can restore caches created in either the current branch or the default branch"; cache của lần chạy pull request "can only be restored by re-runs of the pull request").
- Biến `NX_BASE`, `NX_HEAD`, `NX_BATCH_MODE`: <https://nx.dev/docs/reference/environment-variables>. Cờ `--batch` và `--explain`: `pnpm nx affected --help` của Nx 24.1.1.
- `@nx/maven` 24.1.1 trên npm, siêu dữ liệu của phiên bản trong registry: <https://registry.npmjs.org/@nx/maven/24.1.1> (tra ngày 2026-12-26; trang web của npm từ chối công cụ kiểm liên kết); bản `nx-maven-plugin` nó ghi vào `pom.xml` là `mavenPluginVersion = '0.0.21'` trong `dist/utils/versions.js` của gói.
- Mã nguồn bộ chạy theo lô ở thẻ 24.1.1: <https://github.com/nrwl/nx/blob/24.1.1/packages/maven/batch-runner/src/main/kotlin/dev/nx/maven/runner/MavenHomeDiscovery.kt>, <https://github.com/nrwl/nx/blob/24.1.1/packages/maven/batch-runner/src/main/kotlin/dev/nx/maven/runner/ProcessBasedMavenExecutor.kt>, <https://github.com/nrwl/nx/blob/24.1.1/packages/maven/shared/src/main/kotlin/dev/nx/maven/shared/MavenCommandResolver.kt>.
- Vấn đề còn mở của `@nx/maven` liên quan: nrwl/nx#38231 (bộ chạy theo lô bỏ qua `.mvn/maven.config` với Maven 3; `JAVA_TOOL_OPTIONS` có tác dụng), nrwl/nx#37863 (`mvnw.cmd` không chạy trên Windows khi đặt `NoDefaultCurrentDirectoryInExePath`), nrwl/nx#38232 và nrwl/nx#36949 (task `package` phát lại từ cache làm hỏng `install`). Lỗi `ProcessBuilder` gọi `mvn` trên Windows chưa thấy vấn đề nào trên GitHub ghi lại.
- Bộ chạy theo lô mất kết quả, đọc ngày 2026-12-28: nrwl/nx#38232 (còn mở, mục "Lost task results in the Maven 3 batch runner") và nrwl/nx#36949 (còn mở, cùng câu báo lỗi, từ cache). Mã nguồn ở thẻ 24.1.1: `MavenInvokerRunner.kt` và `CachingMaven3Invoker.kt` (giống nhánh `master` cùng ngày), `maven-batch.impl.ts`; gói `nx` 24.1.1: `applyFromCacheOrRunBatch` trong `task-orchestrator.js`, `removeTasksFromTaskGraph` trong `utils.js`. Câu báo lỗi: `InstallMojo.java` của `maven-install-plugin` 3.2.0.
- Cờ `-P` trong bộ chạy theo lô, đọc ngày 2026-12-28 ở thẻ 24.1.1: `CachingMaven3Invoker.kt` (phần đọc tham số không có `-P`), `MavenInvokerRunner.kt` (`args` của task được chuyển tới đó). Trang <https://nx.dev/docs/technologies/java/maven/executors> chỉ ghi `args` là "The arguments to pass to the Maven command". Tìm issue của Nx cùng ngày thì chỉ thấy nrwl/nx#38231, về `.mvn/maven.config`. Profile: <https://maven.apache.org/guides/introduction/introduction-to-profiles.html>.
- `JDK_JAVA_OPTIONS` ("the launcher prints a message to stderr as a reminder") và `-XX:ActiveProcessorCount`: <https://docs.oracle.com/en/java/javase/25/docs/specs/man/java.html>. `excludedEnvironmentVariables` của Surefire, từ 3.0.0-M4: <https://maven.apache.org/surefire/maven-surefire-plugin/test-mojo.html>. Đầu vào kiểu `env` của Nx: <https://nx.dev/docs/reference/inputs>. Đọc ngày 2026-12-28.
- Tham chiếu `nx.json`: <https://nx.dev/docs/reference/nx-json>. "To make every attempt to connect the workspace to Nx Cloud fail, set `neverConnectToCloud` to `true`."; "The `analytics` property controls whether Nx collects usage telemetry." và "When not set, Nx prompts you on first run in an interactive terminal."; `cacheDirectory` "defines where the local cache is stored (defaults to `~/.nx/<id>/cache`, shared by every checkout of the workspace)". Schema đi kèm gói, `node_modules/nx/schemas/nx-schema.json` của Nx 24.1.1: `analytics` kiểu `boolean`, "Set this to true to allow Nx to collect usage analytics."; `neverConnectToCloud` "This value does not prevent using Nx Cloud if already connected."
- Biến `NX_NO_CLOUD` ("If set to `true`, prevents Nx Cloud from being used for the current run") và `NX_CACHE_DIRECTORY` (mặc định `~/.nx/<id>/cache`): <https://nx.dev/docs/reference/environment-variables>.
- Mã của gói `nx` 24.1.1: `dist/src/utils/nx-cloud-utils.js` (`isNxCloudDisabled`: `process.env.NX_NO_CLOUD === 'true' || nxJson.neverConnectToCloud`), `dist/src/utils/cache-directory.js` (`cacheDirectory` của `nx.json` được tính từ gốc workspace; `NX_CACHE_DIRECTORY` ghi đè nó).
- Cờ `-t, --withTarget` ("Show only projects that have a specific target") và `--json` của `nx show projects`: `pnpm nx show projects --help` của Nx 24.1.1. Danh sách gói của workspace: `pnpm ls --help` của pnpm 11.8.0 ("`pnpm ls -r --depth -1` lists all projects in a monorepo", `--json`).
- Tham chiếu POM: <https://maven.apache.org/pom.html>. "groupId and version do not need to be explicitly defined if they are inherited from a parent"; `artifactId` nằm trong danh sách "not inherited"; "Modules are projects that this POM lists, and are executed as a group." Trang không quy định thứ tự phần tử, nên `check-nx-projects.sh` đọc tọa độ theo đường dẫn phần tử (`project/artifactId`), không theo vị trí.
- Turborepo với ngôn ngữ khác: <https://turborepo.dev/docs/guides/multi-language> ("Turborepo can run other language toolchains through scripts in `package.json`", "Turborepo does not read `.csproj` references or manage NuGet dependencies", "Keep the `package.json` dependency in sync with the `ProjectReference`").
- `nrwl/nx-set-shas` v5.1.0, commit `e602fada7ad5987b0f7b1905e7a99ea1c661514c`: <https://github.com/nrwl/nx-set-shas/blob/v5.1.0/README.md> (cần `fetch-depth: 0`, quyền `actions: read`, đặt `NX_BASE` và `NX_HEAD` cho các bước sau trong job).
