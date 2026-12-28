---
title: "Chạy kiểm tra và đọc lỗi"
---

Trang này nói cách chạy bộ kiểm tra của repo, mỗi bước kiểm gì, và làm gì khi một bước báo lỗi. Cài máy lần đầu xem [Cài máy để chạy kiểm tra](setup-machine.md). Mọi lệnh dưới đây chạy trong Git Bash hoặc shell Linux; công cụ luôn gọi qua `mise exec --` để dùng đúng phiên bản ghim trong `mise.toml` và `mise.lock`.

## Chạy toàn bộ kiểm tra

```bash
bash scripts/check.sh
```

Script tự chuyển về thư mục gốc của repo, chạy lần lượt từng bước, in `== <tên bước>` trước mỗi bước, và dừng ở bước đầu tiên thất bại (`set -euo pipefail`). Mọi bước qua thì dòng cuối là `== all checks passed` và mã thoát là 0. CI chạy đúng lệnh này trong job `check`.

Liên kết ra ngoài repo không nằm trong `check.sh`: workflow `.github/workflows/links.yml` kiểm chúng hằng tuần và không chặn merge. Phiên điều phối đọc kết quả của nó khi đóng việc xây của một chặng.

## Mỗi bước kiểm gì

| Bước | Lệnh | Kiểm gì |
| --- | --- | --- |
| `tools` | `mise install --locked` | Cài công cụ đúng phiên bản trong `mise.toml`, theo `mise.lock`. |
| `dependencies` | `mise exec -- pnpm install --frozen-lockfile` | Cài gói đúng như `pnpm-lock.yaml`; thất bại nếu lockfile không khớp `package.json`. |
| `public safety: self-test` | `bash scripts/check-public-safety.sh --self-test` | Dựng các repo git tạm, mỗi repo một vi phạm, và đòi luật bắt được từng trường hợp; repo sạch phải qua. |
| `public safety: tracked files` | `bash scripts/check-public-safety.sh` | Trong các file git đang theo dõi (bản đã stage): không có `raw-expectiation.txt`, không có `.claude/settings.local.json`, không có đường dẫn thư mục người dùng kiểu Windows, Git Bash, Linux hay macOS, viết hoa hay viết thường. Mỗi vi phạm in một dòng `file: rule`. File chưa `git add` thì chưa được kiểm. Không có danh sách cho qua, xem mục [Kiểm tra an toàn công khai](#kiểm-tra-an-toàn-công-khai). |
| `markdown lint` | `mise exec -- pnpm exec markdownlint-cli2 "**/*.md"` | Mọi file `.md` không bị git bỏ qua, kể cả file sinh, theo luật mặc định của markdownlint trừ MD013 (độ dài dòng). Cấu hình ở `.markdownlint-cli2.jsonc`. |
| `contracts: buf lint` | `bash scripts/check-contracts.sh lint` | File `.proto` trong `contracts/events/` theo nhóm luật `STANDARD` của buf. Cấu hình ở `contracts/buf.yaml`. Bước này cũng cần nhánh gốc: trước khi chạy, cả ba bước `contracts` từ chối liên kết tượng trưng và submodule trong `contracts/`, ở thay đổi đang làm và ở nhánh gốc. |
| `contracts: buf breaking` | `bash scripts/check-contracts.sh buf-breaking` | Hợp đồng sự kiện không phá tương thích so với nhánh gốc, nhóm luật `FILE`. Xem mục [Hợp đồng và nhánh gốc](#hợp-đồng-và-nhánh-gốc). |
| `contracts: oasdiff breaking` | `bash scripts/check-contracts.sh oasdiff` | Mỗi file trong `contracts/openapi/` không có thay đổi mức `error` hay `warning` so với nhánh gốc, và không file nào bị xoá. Cảnh báo có chủ ý được cho qua bằng một dòng trong `oasdiff-warn-ignore.txt`, xem mục [Cho qua một cảnh báo của oasdiff](#cho-qua-một-cảnh-báo-của-oasdiff). Thư mục được liệt kê cả thư mục con. Tên file và thư mục con chỉ gồm chữ cái không dấu, chữ số, dấu chấm, gạch dưới, gạch nối, và file có đuôi `.yaml`; tên khác làm hỏng bước. Endpoint ở mọi mức `x-stability-level` đều được so. File cấu hình của oasdiff (`.oasdiff.*`, `oasdiff.*`) ở gốc repo cũng làm hỏng bước, vì nó che được lỗi. Mỗi hợp đồng là một file tự đủ: `$ref` tới URL hay tới file khác làm hỏng bước, kể cả ở file mới. |
| `nx: every package script and Maven module is an Nx target` | `bash scripts/check-nx-projects.sh` | Nx bỏ qua không báo lỗi một dự án đã mất target (in `No tasks were run` hoặc `0 tasks` rồi thoát 0), nên trước các bước Nx, script này đòi: mỗi module Maven trong `pom.xml` gốc và các thẻ `<module>` (đọc đệ quy) là dự án Nx `groupId:artifactId` có target `test`, và có thêm target `coverage` khi có `src/main` (trừ `test-support`), target `pact-verify` khi `pom.xml` của nó có profile `pact-provider`; `pact-verify` phụ thuộc target `pact-generate` của ít nhất một project, và mỗi project nó nêu có target đó; gói có script `pact-generate` thì được một `pact-verify` nêu tên; gói của workspace có thư mục `src/` có target `coverage-check` (trừ các gói kể trong `WITHOUT_COVERAGE` của script); mỗi gói của workspace (theo `pnpm -r ls`, trừ gói gốc) khai script `lint`, `typecheck`, `test`, `build` hoặc `pact-generate` thì là dự án Nx có target cùng tên. Thiếu thì in một dòng cho mỗi cặp dự án và target rồi thoát 1. Ngay trước bước này `check.sh` đặt `MAVEN_HOME`; không đọc được thư mục Maven từ `mise exec -- mvn --version` thì `check.sh` dừng và nói cách kiểm. |
| `contract: provider verifies the consumer pact` | Không có `NX_BASE`: `bash scripts/nx-maven.sh run-many -t pact-verify`. Có `NX_BASE`: `bash scripts/nx-maven.sh affected -t pact-verify --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"` | Sự kiện mà `wallet-ledger` tạo ra có đủ những gì `notification` đọc. Nx chạy test hợp đồng của bên nghe trước để sinh file hợp đồng, rồi mới xác minh ở bên phát. Bước này không chạy target `test` của hai service đó, nhưng chạy test của các thư viện Java mà `wallet-ledger` cần, vì Nx cài chúng trước; vì vậy nó cũng cần Docker. Xem mục [Contract test của sự kiện](#contract-test-của-sự-kiện). |
| `nx` | Không có biến `NX_BASE`: `bash scripts/nx-maven.sh run-many -t lint typecheck test`. Có `NX_BASE` (CI đặt bằng `nrwl/nx-set-shas`): `bash scripts/nx-maven.sh affected -t lint typecheck test --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"`. Script in đầu ra của mọi task, để log cho thấy test nào đã chạy; xem [Chạy Nx với task Maven](#chạy-nx-với-task-maven) | Lint, kiểm kiểu và test của các project Nx: `docs-tools`, `@wallet-platform/contracts-events`, `@wallet-platform/platform-support`, `@wallet-platform/test-support`, `@wallet-platform/deploy`, `notification`, `wallet-web` (được build trước, vì test của nó chạy bản build thật) và các module Maven (`dev.walletplatform:contracts-events`, `dev.walletplatform:platform-parent`, `dev.walletplatform:platform-support`, `dev.walletplatform:test-support`, `dev.walletplatform:wallet-ledger`, `dev.walletplatform:wallet-platform`). Có `NX_BASE` thì chỉ chạy task mà thay đổi kể từ commit đó chạm tới. Cache task của Nx nằm ở `.nx/cache` trong repo (git bỏ qua). Trước bước này script đặt `MAVEN_HOME` theo Maven của mise, vì thiếu biến này thì mọi task Maven qua Nx hỏng trên Windows (xem [0009](../architecture/09-decisions/0009-monorepo-tooling-nx.md)); chạy bằng tay xem [Chạy Nx với task Maven](#chạy-nx-với-task-maven). |
| `java: format check (spotless)` | `mise exec -- mvn -q spotless:check` | Mã Java đúng định dạng google-java-format. Lỗi thì in diff của từng file; sửa bằng `mise exec -- mvn -q spotless:apply`. |
| `docs` | `mise exec -- pnpm docs:check` | Tài liệu trong `docs/`, xem mục dưới. |
| `c4` | `bash scripts/c4.sh check` | Mô hình `docs/architecture/workspace.dsl` hợp lệ, và `docs/architecture/c4-views.md` giống từng byte với file sinh lại từ mô hình. Chạy Structurizr trong image Docker ghim trong script, nên cần Docker đang chạy; xem mục [Sơ đồ C4](#sơ-đồ-c4). |
| `docs site` | Không có `NX_BASE`: `mise exec -- pnpm nx build docs-site`. Có `NX_BASE`: `mise exec -- pnpm nx affected -t build --exclude='*,!docs-site' --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"` | Trang web tài liệu trong `apps/docs-site/` build được từ `docs/`: mọi trang đọc được, liên kết và neo không hỏng, sơ đồ Mermaid được đưa vào. Đầu ra ở `apps/docs-site/build/` (git bỏ qua). Đầu vào của target gồm `docs/**`, nên cache của Nx và `nx affected` thấy mọi thay đổi ở `docs/`; có `NX_BASE` thì bước này chỉ build khi `docs/`, `apps/docs-site/` hoặc file cấu hình chung đổi. Xem mục [Trang web tài liệu](#trang-web-tài-liệu). |
| `shell: shellcheck` | `git ls-files -z -- '*.sh' \| xargs -0 mise exec -- shellcheck --format=gcc` | Mọi file `.sh` git đang theo dõi, theo luật mặc định của ShellCheck. File chưa `git add` thì chưa được kiểm. Cấu hình ở `.shellcheckrc`. Xem mục [Script shell](#script-shell). |
| `shell: tests` | `bash scripts/test/<tên>.test.sh`, lần lượt từng file | `secrets.test.sh`: hàm sinh mật khẩu `ensure_secrets` giữ nguyên giá trị đã có, sinh mật khẩu cho từng người dùng mẫu, chỉ chủ file đọc được file (kể cả file có sẵn), và không để lại file tạm; phần quyền file in `SKIP` khi hệ thống file không giữ quyền (Git Bash trên Windows). `slice.test.sh`: mọi lời gọi Docker của `slice.sh` chỉ nhắm vào project `wallet-platform`, kể cả khi shell có các biến `COMPOSE_*` trỏ đi nơi khác; và không file nào khác trong repo gọi `docker compose`, trừ file có trong danh sách cho phép của test. `up` nạp Keycloak bằng đúng đầu vào của lát, kể cả khi shell có biến `SEED_*` khác. Test tìm theo chữ nên không thấy: lời gọi viết trên nhiều dòng, ghép từ biến, hay do một thư viện thực hiện; lời gọi trong file Markdown. Không cần Docker: test dùng một `docker` giả ghi lại lời gọi. Cùng file kiểm `up` chỉ bật hạ tầng, `up --all` dựng service trước khi gọi Compose và dừng khi dựng hỏng, và `down`, `status`, `logs` thấy cả container của service; service có `package.json` được dựng bằng pnpm, với đúng các cờ mà image cần, dù nằm trong `services/` hay `apps/`. Nó cũng kiểm `up` chờ container khoẻ và container chạy một lần kết thúc với mã 0, hỏng ngay khi một container hỏng, nêu tên container chạy một lần đã hỏng cả khi chính Compose báo lỗi vì nó, và dừng khi hết giờ. `nx-maven.test.sh`: `nx-maven.sh` giữ mã thoát của Nx, và hỏng khi log có kết quả bị mất hoặc có tiến trình `java` báo đã đọc giới hạn một bộ xử lý, kể cả khi lời gọi có `--`; test dùng một `mise` giả. `check-nx-projects.test.sh`: các luật về hợp đồng của `check-nx-projects.sh` hỏng khi mất script, mất target hoặc mất phụ thuộc giữa `pact-verify` và `pact-generate`; test dùng một `mise` giả và một workspace nhỏ. `check-no-hardcoded-values.test.sh`: những gì bước `source` phải bắt, phải cho qua, và phải từ chối khi thiếu đầu vào; `node:fs` là lệnh nạp module còn `node:24` là image. |
| `coverage: java` | Không có `NX_BASE`: `bash scripts/nx-maven.sh run-many -t coverage --excludeTaskDependencies`. Có `NX_BASE`: `bash scripts/nx-maven.sh affected -t coverage --excludeTaskDependencies --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"` | Độ phủ test của mỗi module Java có mã chạy thật không dưới ngưỡng. Dùng số đo mà bước `nx` để lại trong `target/`, không chạy test nào. Chạy bằng tay thì bỏ `--excludeTaskDependencies`, để Nx biên dịch và chạy test trước; giữ cờ này thì mã vừa sửa có thể được báo đạt theo số đo cũ. `check.sh` dùng được cờ vì bước `nx` của nó vừa chạy test. Xem mục [Độ phủ test](#độ-phủ-test). |
| `coverage: typescript` | Không có `NX_BASE`: `mise exec -- pnpm nx run-many -t coverage-check --excludeTaskDependencies --output-style=static`. Có `NX_BASE`: `mise exec -- pnpm nx affected -t coverage-check --excludeTaskDependencies --output-style=static --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"` | Như bước trên, cho mỗi gói TypeScript có mã chạy thật. Dùng số đo mà bước `nx` để lại trong `.vitest/` của gói. Xem mục [Độ phủ test](#độ-phủ-test). |
| `source: no hard-coded tenant or image` | `bash scripts/check-no-hardcoded-values.sh` | Mã không ghi thẳng tenant, người dùng mẫu hay image container. Xem mục [Giá trị viết cứng](#giá-trị-viết-cứng). |

## Chạy Nx với task Maven

Mọi lệnh Nx có thể chạy task Maven (`test`, `install`, `coverage`...) đi qua script, thay cho `pnpm nx`:

```bash
# Windows: đặt MAVEN_HOME trước
export MAVEN_HOME="$(mise exec -- mvn --version | sed -n 's/^Maven home: //p' | tr -d '\r')"
bash scripts/nx-maven.sh run-many -t test
```

Script đặt `JDK_JAVA_OPTIONS=-XX:ActiveProcessorCount=1` cho lệnh đó. Không có nó, bộ chạy Maven của Nx làm mất kết quả của một số task, Nx chạy lại chúng không đúng thứ tự, và `install` có thể hỏng ngẫu nhiên ([0009](../architecture/09-decisions/0009-monorepo-tooling-nx.md)). Gọi thẳng `pnpm nx` thì tự đặt cả hai biến. Test không bị giới hạn: Surefire giấu biến này khỏi tiến trình test.

## Contract test của sự kiện

```bash
bash scripts/nx-maven.sh run dev.walletplatform:wallet-ledger:pact-verify   # sinh hợp đồng rồi xác minh
mise exec -- pnpm nx run notification:pact-generate                         # chỉ sinh hợp đồng
```

Hợp đồng nằm ở `services/notification/pacts/` (git bỏ qua). Cách hoạt động: trang [Contract test](../topics/testing/contract-testing.md).

Lần đầu, Pact tải plugin Protobuf từ GitHub về `.pact/plugins` trong thư mục người dùng. Muốn để nó ở nơi khác thì đặt biến `PACT_PLUGIN_DIR` trước khi chạy. CI giữ thư mục này giữa các lần chạy. Repo chỉ nêu phiên bản thấp nhất của plugin, không ghim checksum ([0020](../architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md), mục Consequences).

Tải plugin không được thì bước này hỏng dù hợp đồng không sai. Log có các dòng này, theo thứ tự:

```text
WARN  ... Could not load plugin manifest from disk, will try auto install it: ...
WARN  ... Was not able to load index from GitHub - Error: ...
ERROR ... Could not load plugin - ...
SyntaxError: Unexpected end of JSON input
```

Dòng đầu đứng một mình là bình thường: Pact đang tải plugin. Cuối dòng đó nêu lý do: `Plugin directory "..." does not exist` khi chưa có thư mục plugin, hoặc `Plugin protobuf:<phiên bản> was not found (...)` khi có thư mục mà không có bản đủ mới, ví dụ sau khi nâng phiên bản. Khi có đủ các dòng, chạy lại job (`gh run rerun <mã lần chạy> --failed`); trên máy thì chạy lại lệnh. Không sửa hợp đồng, không thêm chạy lại tự động vào test. Vẫn hỏng thì xem GitHub có đang lỗi không, và trên máy thì xem thư mục plugin nêu ở trên có ghi được không.

| Thông báo | Nghĩa | Cách sửa |
| --- | --- | --- |
| `body: $.recipient_subject Expected '' to match '.+'` | Sự kiện của bên phát thiếu một trường mà bên nghe cần, hoặc trường có giá trị sai dạng | Sửa bên phát. Chỉ sửa hợp đồng khi bên nghe thật sự không cần điều đó nữa |
| `the target "pact-verify" of ... depends on no target "pact-generate"`, hoặc `Nx has no project ... with the target "pact-generate"` | Bước `nx: every package script...`: `pact-verify` sẽ chạy mà không sinh lại hợp đồng, nên có thể kiểm với file cũ trên đĩa | Trả lại script `pact-generate` của bên nghe, hoặc phụ thuộc trong `project.json` của bên phát |
| `NoPactsFoundException` | Không có file hợp đồng | Chạy bằng Nx như trên, không gọi thẳng profile Maven |
| `No tests were executed!` | Không test nào mang nhãn `pact-provider` | Trả lại nhãn cho lớp test của bên phát |
| Test `transferCompletedConsumerContract_IT21` hỏng, log không có dòng `ERROR ... Could not load plugin - ...` | Bên nghe không xử lý được message có đúng các trường trong hợp đồng: nó vừa cần thêm một trường | Thêm trường vào hợp đồng, rồi xem bên phát có đạt không |

## Test chạy container thật

Test của `@wallet-platform/test-support` và `@wallet-platform/deploy` bật Keycloak thật, test của `dev.walletplatform:test-support` bật Keycloak thật, test của `dev.walletplatform:wallet-ledger` bật PostgreSQL, Keycloak, Kafka và schema registry thật, test của `dev.walletplatform:api-gateway` bật Keycloak thật, test của `notification` bật Kafka, schema registry, MongoDB và Keycloak thật, đều bằng Testcontainers. Vì vậy bước `nx` cần Docker đang chạy. Thiếu Docker thì test hỏng, không bị bỏ qua. Lần đầu nó tải image.

Testcontainers bật thêm một container phụ tên `testcontainers-ryuk-<mã>` (`RYUK_IMAGE` trong `deploy/versions.env`). Nó xoá các container của lần chạy test khi tiến trình test kết thúc mà chưa tự dọn. Nó chỉ xoá thứ mang nhãn phiên của chính lần chạy đó, rồi tự thoát.

Giới hạn thời gian của test là biến môi trường (test Java chỉ đọc biến cuối), tính bằng mili giây; máy chậm thì tăng:

| Biến | Mặc định | Giới hạn |
| --- | --- | --- |
| `TEST_DOCKER_ANSWER_TIMEOUT_MS` | 20000 | Chờ Docker trả lời |
| `TEST_IMAGE_PULL_TIMEOUT_MS` | 300000 | Phần dành cho việc tải image |
| `TEST_PACT_PLUGIN_DOWNLOAD_TIMEOUT_MS` | 120000 | Cả contract test của bên nghe, gồm lần tải plugin của Pact |
| `TEST_KEYCLOAK_START_TIMEOUT_MS` | 180000; test Java: 900000 | Từ lúc container chạy tới lúc Keycloak sẵn sàng |

## Độ phủ test

Mỗi module Java và mỗi gói TypeScript có mã chạy thật phải có ít nhất 85% dòng và 80% nhánh được test chạy qua. Lý do và phạm vi: [0028](../architecture/09-decisions/0028-test-coverage-gate.md). Xem dòng nào của module Java chưa được chạy:

```bash
bash scripts/check.sh
# hoặc chỉ bước này, cần MAVEN_HOME; không thêm --excludeTaskDependencies:
bash scripts/nx-maven.sh run-many -t coverage
# rồi mở <module>/target/site/jacoco/index.html
```

Với gói TypeScript, bảng in ra khi chạy test có cột `Uncovered Line #s`:

```bash
mise exec -- pnpm nx test notification
```

| Thông báo | Nghĩa | Cách sửa |
| --- | --- | --- |
| `Rule violated for bundle <module>: branches covered ratio is 0.71, but expected minimum is 0.80` | Quá ít mã được test chạy qua | Viết test. Không hạ ngưỡng, không loại lớp |
| `Rule violated`, mà `target/site/jacoco/index.html` của module kể một lớp không còn mã nguồn, ví dụ sau khi đổi nhánh | Nx lấy `compile` từ cache nhưng không xoá file class cũ trong `target/classes` | `mise exec -- mvn -q clean`, rồi chạy lại |
| `<module>: the last test run recorded no coverage` | Lần chạy test gần nhất không ghi số đo. Số đo của lần trước nữa không được dùng thay | Module chưa có test: viết test. Module tự đặt `argLine` của Surefire: thêm lại phần của agent như trong `libs/java/platform-parent/pom.xml` |
| `Nx has no project "<module>" with the target "coverage"` | Module có `src/main` mà chưa vào cổng | Chép target `coverage` từ `services/wallet-ledger/project.json` |
| `ERROR: Coverage for lines (<số>%) does not meet global threshold (85%)` | Như dòng đầu, ở gói TypeScript | Viết test. Không hạ ngưỡng, không loại file |
| `ENOENT ... .vitest/blob` | Gói TypeScript chưa có số đo nào | Chạy test của gói trước, bằng script `test` của nó |
| `Nx has no project "<gói>" with the target "coverage-check"` | Gói có `src/` mà chưa vào cổng | Chép hai script `test`, `coverage-check` và `vitest.config.ts` từ `services/notification/` |

## Giá trị viết cứng

`scripts/check-no-hardcoded-values.sh` đọc các giá trị từ chính file sở hữu chúng ở mỗi lần chạy, rồi tìm trong mã:

| Tìm gì | Lấy từ | Tìm ở đâu |
| --- | --- | --- |
| `id`, `host` của tenant; `id`, `walletNumber` của người dùng mẫu | `deploy/tenants/`, `test-fixtures/two-tenants/` | Mã chạy thật: `src/main/` của service và thư viện, `src/` của project Node trừ `*.spec.ts`, `*.test.ts` |
| Tên image đứng trước nhãn hoặc digest | `deploy/versions.env` | `services/`, `libs/`, `apps/`, `deploy/test/`, kể cả test |

- Giá trị chỉ tính khi đứng thành một từ: `alpha` trong `alphabet` hay `alpha_id` thì không, trong `alpha.localhost` hay trong một chú thích thì có.
- Mỗi lần gặp in `file:dòng:nội dung`, thoát 1. Thoát 2 nghĩa là không kiểm được, ví dụ thiếu file đầu vào.
- Sửa bằng cách đọc giá trị từ cấu hình; trong test đọc image bằng `ContainerImages.get(...)` hoặc `containerImage(...)`. Không có danh sách cho qua.
- Không thấy được: giá trị ghép từ nhiều phần, tên image và nhãn viết ở hai chuỗi rời, chữ hoa chữ thường khác đi, giá trị dính liền sau một mã định dạng như `%n`.
- Một ngoại lệ, chỉ cho image tên `node`: `'node:<module>'` trong nháy đơn hoặc nháy kép, với `<module>` đúng là tên một module có sẵn của Node (`'node:fs'`, `"node:fs/promises"`), được coi là lệnh nạp module. Danh sách module lấy từ chính Node mà `mise.toml` ghim. Mọi chữ khác sau `node:` vẫn bị báo. Vì vậy có thêm một thứ không thấy được: image viết là `node:<tên module có sẵn>`, ví dụ `'node:test'`. Image chính thức của Node không có nhãn nào như vậy (tra Docker Hub ngày 2026-12-28).
- Bắt nhầm đã biết: `postgres:5432` (tên máy và cổng) trông như image có nhãn. Địa chỉ đó cũng là cấu hình, nên đưa ra khỏi mã.

## Hợp đồng và nhánh gốc

Ba bước `contracts` đứng trước mọi bước Nx. `check.sh` dừng ở lỗi đầu tiên, nên một thay đổi phá hợp đồng phải được chính bước hợp đồng báo, không phải lỗi biên dịch mà nó gây ra. Vì cùng lý do, bước contract test của sự kiện đứng trước bước `nx`. Bước mới khác của `check.sh` thì nối vào cuối.

- **Nhánh gốc** là `NX_BASE` khi biến này có (CI), không thì `origin/main`. Trên máy, `origin/main` là bản của lần `git fetch` gần nhất. Nhánh đang làm cũ hơn `origin/main` thì hợp đồng mới trên `main` trông như bị xoá: đưa `main` vào nhánh rồi chạy lại.
- **Hợp đồng chưa có ở nhánh gốc** thì bước in `SKIPPED` kèm lý do, không in `ok`.
- **Mã sinh** từ `contracts/events/` không commit. `libs/java/contracts-events` sinh lớp Java trong `mvn`, `libs/ts/contracts-events` sinh TypeScript bằng script `build`. Nx chạy hai bước đó trước `typecheck` và `test` của project dùng chúng; quy tắc khai thứ tự ở [0009](../architecture/09-decisions/0009-monorepo-tooling-nx.md).

### Cho qua một cảnh báo của oasdiff

Chỉ dùng khi thay đổi mức `warning` là chủ ý. Thay đổi mức `error` không có cách cho qua.

1. Chạy `bash scripts/check-contracts.sh oasdiff` và dán đầu ra vào bản ghi đơn vị. Làm trước bước 2, vì cảnh báo đã được cho qua thì oasdiff không in nữa.
2. Thêm vào cuối `contracts/openapi/oasdiff-warn-ignore.txt` một dòng cho mỗi cảnh báo: nơi thay đổi, đúng câu mô tả oasdiff in ra, rồi lý do và số đơn vị, viết bằng tiếng Anh. Nơi thay đổi là phần oasdiff in sau `in API` (phương thức và đường dẫn), hoặc sau `in` (`components/securitySchemes`). Lý do nằm trên chính dòng đó, sau câu mô tả, không nằm ở một dòng chú thích riêng:

   ```text
   POST /v1/transfers removed the request property `note`. Reason: <why this is safe> (unit <NN>).
   components/securitySchemes the component security scheme `bearerAuth` OpenID Connect url changed from `<old>` to `<new>`. Reason: <why this is safe> (unit <NN>).
   ```

   Script không kiểm lý do: dòng thiếu lý do vẫn có hiệu lực. Người soát pull request kiểm mỗi dòng mới có lý do và chỉ chứa một câu mô tả, vì một dòng chứa nhiều câu mô tả thì cho qua tất cả.

3. Chạy lại lệnh ở bước 1: thoát 0.

Cách oasdiff so khớp:

- Mỗi dòng được so riêng, không phân biệt hoa thường. Dòng khớp khi chứa trọn câu mô tả và nơi thay đổi.
- Với thay đổi của một endpoint, nơi thay đổi là phương thức kèm đường dẫn. Đường dẫn là từ đầu tiên của dòng bắt đầu bằng `/`, nên đặt phương thức và đường dẫn ở đầu dòng.
- Bốn luật `api-security-component-*` không có phương thức và đường dẫn. Dòng cần có chữ `components`; chỉ có câu mô tả thì không khớp.
- Không có ký hiệu chú thích: dòng bắt đầu bằng `#` vẫn được so khớp.
- Dòng không khớp thay đổi nào thì không có tác dụng và cũng không được báo.

Một dòng chỉ có hiệu lực trong thay đổi thêm nó: script chỉ đưa cho oasdiff những dòng mà nhánh gốc chưa có. Sau khi merge, dòng đó ở lại làm nhật ký và không cho qua gì nữa. Cùng cảnh báo xuất hiện lần sau thì thêm một dòng mới, với lý do và số đơn vị của lần đó. Không sửa chữ các dòng cũ, vì dòng đã sửa được tính là dòng mới.

### Khi nhánh gốc có mục bị từ chối

Thay đổi thêm một liên kết, một submodule hay một tên file không được phép thì hỏng ngay, nên mục đó không vào được `main` qua CI. Nếu nó vẫn vào `main` bằng cách khác, mọi pull request sau đó đều hỏng, kể cả pull request gỡ nó: CI so với `main`, nơi mục đó còn nằm. Không nới kiểm tra để thoát ra. Cách làm:

1. Mở pull request chỉ gỡ mục đó.
2. Trên máy, chạy cả bộ kiểm tra với nhánh gốc là commit cuối cùng của `main` trước khi có mục đó, rồi dán đầu ra vào pull request: `NX_BASE=<commit> bash scripts/check.sh`.
3. Chủ dự án quyết việc merge. `main` đòi `check` xanh với mọi người, kể cả quản trị viên, nên việc này cần chủ dự án tạm đổi bảo vệ nhánh rồi đặt lại.

Sau khi merge, CI của `main` so với commit xanh gần nhất, là commit trước khi có mục đó, nên tự xanh lại.

## Kiểm tra an toàn công khai

`scripts/check-public-safety.sh` có ba luật đường dẫn thư mục người dùng: `windows-home-path` (ổ đĩa, thư mục `Users`, tên), `git-bash-home-path` (ổ đĩa viết như một thư mục, thư mục `Users`, tên) và `unix-home-path` (thư mục `home` của Linux hoặc `Users` của macOS, rồi tên). Cả ba bỏ qua chữ hoa chữ thường, và một ký tự của tên là đủ để bị bắt.

Không có danh sách cho qua: thư mục home của tài khoản mà image container và máy chạy CI tạo sẵn (ví dụ người dùng `node` của image Node.js chính thức, `nonroot` của image distroless, `runner` của máy chạy GitHub) cũng bị chặn như mọi thư mục người dùng khác. Viết các đường dẫn đó bằng lời, hoặc tránh viết nguyên văn. Đơn vị 13 đã thử cho qua ba tài khoản đó và cả hai lần thử đều để lọt đường dẫn của một người. Dockerfile đầu tiên của repo không cần đường dẫn nào như vậy, nên luật giữ nguyên. Lý do ở [0026](../architecture/09-decisions/0026-public-safety-check.md).

## Sinh và kiểm tài liệu

Hai lệnh chạy riêng được, không cần chạy cả bộ:

```bash
mise exec -- pnpm docs:gen
mise exec -- pnpm docs:check
```

Cả hai chạy `tools/docs-tools/src/main.ts`; file này luôn gọi lệnh, không có điều kiện "chỉ chạy khi là file chính" nào có thể khiến cổng kiểm thoát 0 mà không kiểm gì. Test `src/main.test.ts` chạy chính file này trong một tiến trình con.

`docs:gen` đọc phần khai báo đầu các trang rồi ghi lại `docs/STATUS.md` và `README.md` mục lục của `docs/`, các thư mục chính trong đó và từng nhóm kiến thức, xoá file sinh không còn dùng, và không bao giờ ghi đè một file viết tay nằm đúng chỗ một mục lục. File sinh có dòng đầu `<!-- GENERATED by docs-tools. Do not edit. -->`; không sửa tay các file này.

`docs:check` không ghi gì. Nó kiểm:

- Phần khai báo của trang kiến thức (`docs/topics/<nhóm>/<slug>.md`), lab (`docs/labs/<slug>.md`), tính năng (`docs/features/<id>/feature.yaml`), trang quyết định (`docs/architecture/09-decisions/NNNN-*.md`, cần `title` và `status` là một trạng thái của MADR: `proposed`, `accepted`, `rejected`, `deprecated` hoặc `superseded by NNNN`) và trang thường (cần `title`). Mục lục các trang quyết định có một cột trạng thái đọc từ `status`.
- Trang kiến thức nằm đúng thư mục nhóm của trường `group`; không có slug trùng giữa các trang kiến thức và lab; tiêu đề viết ở dạng Unicode NFC; mục cấp hai đầu tiên của trang kiến thức và lab là `## Câu hỏi tự kiểm`; mỗi slug trong `topics` của một tính năng là slug của một trang có thật.
- `docs/_manifest.yaml` chỉ có hai danh sách `topics` và `labs`, và khớp với các trang có trên đĩa.
- Liên kết tương đối trong các trang viết tay trỏ tới file có thật trong repo, đúng cả chữ hoa chữ thường.
- File sinh trên đĩa giống từng byte với thứ `docs:gen` sẽ ghi.

Khi không có lỗi, lệnh in một dòng `docs-tools check: ok, ...` và thoát 0.

## Sơ đồ C4

Sơ đồ C4 sinh từ mô hình Structurizr `docs/architecture/workspace.dsl`. Ba lệnh:

```bash
bash scripts/c4.sh validate   # kiểm cú pháp và tham chiếu của mô hình
bash scripts/c4.sh export     # ghi lại docs/architecture/c4-views.md từ mô hình
bash scripts/c4.sh check      # validate, sinh ra thư mục tạm, so từng byte với file đã commit
```

Cả ba chạy Structurizr trong image Docker có tag ghim trong `scripts/c4.sh`, nên cần Docker đang chạy (Docker Desktop trên Windows). Docker không do mise quản lý, nên script gọi thẳng `docker`. Lần chạy đầu tải image về. Container chạy bằng uid và gid của người gọi, nên trên Linux file nó ghi thuộc về người gọi. `docs/architecture/c4-views.md` là file sinh, có dòng `<!-- GENERATED by scripts/c4.sh. Do not edit. -->` ngay sau phần khai báo: không sửa tay, sửa mô hình rồi chạy `export`.

## Script shell

Mỗi lỗi của bước `shell: shellcheck` là một dòng `file:dòng:cột: mức: thông báo [SCnnnn]`; mọi mức đều làm hỏng bước. Ý nghĩa từng mã ở `https://www.shellcheck.net/wiki/SCnnnn`.

Script điều phối không có unit test, trừ các phần bảo vệ dữ liệu hoặc bảo vệ thứ của dự án khác; test của các phần đó nằm ở `scripts/test/` và chạy ở bước `shell: tests`.

Sửa script, không tắt luật cho cả file. Một chỗ buộc phải bỏ qua thì ghi ngay trên lệnh đó, kèm lý do:

```bash
# shellcheck disable=SC2016 # the backticks are Markdown code marks in the page.
```

Bước này dùng `--format=gcc` vì trên Windows định dạng mặc định dừng với `commitBuffer: invalid argument` khi in một dòng mã có chữ tiếng Việt.

## Trang web tài liệu

Trang web tài liệu dựng bằng Docusaurus từ chính `docs/` (lý do chọn và cấu hình ở [0014](../architecture/09-decisions/0014-docs-site-tool.md)). Ba lệnh, chạy trong `apps/docs-site/`:

```bash
NO_UPDATE_NOTIFIER=1 mise exec -- pnpm run build     # build vào apps/docs-site/build/
NO_UPDATE_NOTIFIER=1 mise exec -- pnpm run preview   # phục vụ bản build tại http://localhost:3000
NO_UPDATE_NOTIFIER=1 mise exec -- pnpm run dev       # chạy thử, tự tải lại khi sửa trang
```

`NO_UPDATE_NOTIFIER=1` tắt việc Docusaurus hỏi npm có bản mới hơn không; `check.sh` tự đặt biến này. Build lần đầu trên máy mất khoảng 2 phút; chạy lại khi không đổi gì thì Nx lấy kết quả từ cache. Trang chưa được đăng lên mạng.

## Đọc một dòng lỗi

`docs:check` in mỗi lỗi một dòng, đã sắp xếp, rồi thoát 1:

```text
docs/topics/messaging/kafka.md: stage: must be one of 0, 1, 2, 3, 4, 5, 6, 7, got 9
```

Dạng chung là `file: rule: message`. `file` là đường dẫn tính từ gốc repo. `rule` là tên trường bị sai (ví dụ `stage`, `title`) hoặc tên một luật (ví dụ `page-not-in-manifest`, `broken-link`). `message` nói giá trị sai và giá trị được phép.

## Lỗi hay gặp

| Luật | Nghĩa | Cách sửa |
| --- | --- | --- |
| `page-not-in-manifest` | Có trang nhưng slug chưa có trong `docs/_manifest.yaml` | Thêm slug vào danh sách `topics:` hoặc `labs:`. |
| `manifest-missing-page` | Manifest có slug nhưng không có trang hợp lệ mang slug đó | Tạo trang, hoặc sửa lỗi khai báo của trang: trang có lỗi không được tính là có. Xem các dòng lỗi khác của cùng trang. |
| `generated-drift` | File sinh thiếu hoặc khác thứ `docs:gen` sẽ ghi | Chạy `mise exec -- pnpm docs:gen` rồi commit các file nó ghi. |
| `generated-stale` | File mang dấu sinh nhưng không còn được sinh | Chạy `mise exec -- pnpm docs:gen`, lệnh này xoá file đó. |
| `broken-link` | Liên kết trỏ tới file không có | Sửa đường dẫn; đường dẫn tính từ thư mục của file chứa liên kết. Thông báo ghi số dòng và đích của liên kết. |
| `link-outside-repo` | Liên kết trỏ ra ngoài repo | Bỏ liên kết hoặc trỏ tới file trong repo. |
| `group-mismatch` | Trường `group` khác thư mục chứa trang | Chuyển trang sang đúng thư mục nhóm, hoặc sửa `group`. |

Một trang có lỗi khai báo bị bỏ khỏi mục lục và `STATUS.md`, nên lỗi đó thường kéo theo `manifest-missing-page` và vài dòng `generated-drift`. Sửa lỗi khai báo trước, rồi chạy `docs:gen`.

Bước `public safety: tracked files` có một lần bắt nhầm đã biết:

| Thông báo | Nghĩa | Cách sửa |
| --- | --- | --- |
| `<file>: unix-home-path`, mà dòng bị bắt là đường dẫn tài nguyên người dùng của Keycloak Admin API | Đoạn `users` đứng sau một chỗ giữ (ký tự `}`) trông như thư mục người dùng của macOS. Không có danh sách cho qua ([0026](../architecture/09-decisions/0026-public-safety-check.md)) | Ghép đường dẫn từ từng đoạn: `adminPath(...)` trong `deploy/test/admin-api.ts`, `realm_url` trong `scripts/seed-identity.sh`. Đường dẫn thư mục người dùng thật thì xoá khỏi file, không viết lại cho lọt |

Khi `coverage: java` hỏng, dòng `Rule violated for bundle` nêu đúng module dưới ngưỡng; danh sách `Failed tasks` của Nx có thể kể thêm module vẫn đạt.

Bước `nx` hoặc `coverage: java` hỏng với `You have to use a classifier to attach supplemental artifacts`: lỗi của Nx, `nx.json` đã có cách tránh ([0009](../architecture/09-decisions/0009-monorepo-tooling-nx.md)). Gặp lại thì chạy `mise exec -- mvn -q clean`, rồi `mise exec -- pnpm nx reset`, rồi chạy lại (đã thử với `nx.json` chưa có cách tránh: chạy lại thì đạt).

Bước `nx` hoặc `coverage: java` hỏng vì bộ chạy Maven:

| Thông báo | Nghĩa | Cách sửa |
| --- | --- | --- |
| `nx-maven.sh: the batch runner of @nx/maven lost the results of these tasks` | Một số task đã chạy hai lần, dù mọi task có thể đều xanh | Không chạy lại cho qua. Xem `@nx/maven` vừa được nâng hay giới hạn trong `nx-maven.sh` vừa đổi; sửa xong thì `mise exec -- pnpm nx reset` |
| `nx-maven.sh: a java process reported that it read -XX:ActiveProcessorCount=1` | Một tiến trình `java` đã nhận giới hạn. Nếu là tiến trình test thì test chạy trên một bộ xử lý, nên test đồng thời yếu đi | Đang đặt `NX_BATCH_MODE=false` hay `NX_VERBOSE_LOGGING=true` thì đó có thể là Maven hoặc bộ chạy theo lô: bỏ biến rồi chạy lại. Không thì giữ `JDK_JAVA_OPTIONS` trong `excludedEnvironmentVariables` của Surefire ở `libs/java/platform-parent/pom.xml`, và ở module tự đặt lại mục đó |
| `did not assign a file to the build artifact` | `compile` và `install` của một module chạy sai thứ tự | Chạy bằng `pnpm nx` thì chuyển sang `scripts/nx-maven.sh`. Đã dùng script thì đây là đường hỏng chưa sửa được nêu ở [0009](../architecture/09-decisions/0009-monorepo-tooling-nx.md): giữ log và báo |

Test chạy container thật hỏng với `Docker is not reachable (...)` khi Docker chưa bật hoặc không trả lời: bật Docker rồi chạy lại.

Ba bước `contracts` hỏng khi:

| Thông báo | Nghĩa | Cách sửa |
| --- | --- | --- |
| `Previously present field "8" with name "amount" on message ... was deleted.` | `buf breaking`: một trường của sự kiện bị xoá. Thêm `reserved` không làm nó qua | Giữ trường. Cần phá vỡ thật thì thêm một phiên bản mới của gói (`v2`) cạnh bản cũ. |
| `error [<luật>] at contracts/openapi/...` | `oasdiff`: thay đổi làm hỏng bên gọi đang theo đặc tả cũ | Đổi sang thay đổi tương thích, hoặc thêm một phiên bản API mới. |
| `warning [<luật>] at contracts/openapi/...` | `oasdiff`: thay đổi có thể làm hỏng bên gọi, đặc tả không đủ để biết chắc | Đổi sang thay đổi tương thích. Nếu là chủ ý thì [ghi một dòng cho qua](#cho-qua-một-cảnh-báo-của-oasdiff). |
| `... oasdiff-warn-ignore.txt is missing` | File cho qua bị xoá hay đổi tên | Trả lại file. Không có cảnh báo nào cần cho qua thì file vẫn phải có. |
| `... holds an entry that is not a regular file` | Trong `contracts/` có liên kết tượng trưng hoặc submodule. Cả ba bước đều từ chối, vì git không liệt kê gì phía sau nó | `in the working tree` hoặc `in the index`: thay bằng file hoặc thư mục thường. `at <gốc>`: xem [Khi nhánh gốc có mục bị từ chối](#khi-nhánh-gốc-có-mục-bị-từ-chối). |
| `encountered disallowed external reference` hoặc `external $ref not allowed` | `oasdiff`: hợp đồng có `$ref` tới URL hay file khác | Đưa schema vào chính file đó, dùng `$ref: '#/components/...'`. |
| `oasdiff cannot load the new contract ...` | Hợp đồng mới không đọc được; lý do ở dòng phía trên | Sửa file theo lý do đó. |
| `git attribute not allowed: ...` | File cho qua bị gán thuộc tính git `ident`, `filter` hoặc `working-tree-encoding`, làm dòng cũ trông như dòng mới | Bỏ thuộc tính đó khỏi file. |
| `oasdiff would read its options from ...` | Ở gốc repo có file cấu hình của oasdiff | Xoá hoặc chuyển file đi. Tuỳ chọn của oasdiff chỉ đặt trong `scripts/check-contracts.sh`. |
| `name not allowed in ...` | `oasdiff`: tên trong `contracts/openapi/` có ký tự ngoài chữ cái không dấu, chữ số, dấu chấm, gạch dưới, gạch nối, hoặc không có đuôi `.yaml` | Đổi tên, hoặc chuyển file ra khỏi thư mục. Tên đó nằm ở nhánh gốc thì xem [Khi nhánh gốc có mục bị từ chối](#khi-nhánh-gốc-có-mục-bị-từ-chối). |
| `... is in <gốc> but was removed` | Một file OpenAPI bị xoá hay đổi tên | Trả lại file; nếu nhánh cũ hơn `main` thì đưa `main` vào. |
| `the base revision ... is not in this clone` | Bản clone nông hoặc chưa fetch | `git fetch origin main`. |

Bước `c4` (`bash scripts/c4.sh check`) thoát 1 khi gặp một trong các lỗi sau:

| Thông báo | Nghĩa | Cách sửa |
| --- | --- | --- |
| `c4.sh: Docker is not reachable` | Không gọi được Docker: Docker Desktop chưa bật, hoặc daemon không chạy | Bật Docker rồi chạy lại. Script không bỏ qua bước này khi thiếu Docker. |
| `c4.sh: ... differs from the model` | Sơ đồ đã commit lệch với mô hình: sửa `workspace.dsl` mà chưa sinh lại, hoặc sửa tay `c4-views.md`. Phía trên thông báo là diff giữa file đã commit và file sinh lại | Chạy `bash scripts/c4.sh export` rồi commit `docs/architecture/c4-views.md`. |
| Dòng `ERROR com.structurizr...` có `at line <n>` | Mô hình sai cú pháp hoặc tham chiếu một định danh không có | Sửa `workspace.dsl` ở dòng được nêu, chạy `bash scripts/c4.sh validate`. |

Bước `docs site` thoát khác 0 khi Docusaurus không build được. Lỗi hay gặp:

| Thông báo | Nghĩa | Cách sửa |
| --- | --- | --- |
| `Broken link ... in ...` | Một liên kết tương đối trong `docs/` không trỏ tới trang nào của trang web và cũng không trỏ tới file trong repo ngoài `docs/` | Sửa đường dẫn; `mise exec -- pnpm docs:check` thường báo cùng lỗi với luật `broken-link`. |
| `Docusaurus found broken links!` hoặc `broken anchors` | Liên kết trỏ tới trang hoặc neo (`#...`) không có trong bản build | Sửa liên kết theo danh sách in kèm; neo là tiêu đề viết thường, khoảng trắng thành `-`. |
| `Duplicate routes found!` | Hai trang có cùng đường dẫn (ví dụ `index.md` cạnh `README.md`) | Đổi tên hoặc gộp một trong hai file. |

Sau khi sửa, chạy lại lệnh của bước hỏng (`mise exec -- pnpm docs:check`, `bash scripts/c4.sh check` hoặc `mise exec -- pnpm nx build docs-site`), rồi `bash scripts/check.sh` trước khi commit.
