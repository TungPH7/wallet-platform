---
title: "Đơn vị 07: quy ước Java và chạy thử Nx với Maven"
---

## Unit

- Số và tên: 07, quy ước Java và chạy thử Nx với Maven.
- Task trong kế hoạch: `changes/stage-0/plan.md`, Task 7, Step 1 đến Step 8.
- Nhánh: `stage-0/07-java-nx-trial`, tạo từ `main` ở commit `55eaf0f`.
- Commit:
  - `743d36d` build: add Java parent POM and wire Maven into Nx
  - `c757783` docs: record unit 07 PR and CI evidence (liên kết pull request, bằng chứng CI, cột Linux của 0009)
  - commit cập nhật trang hướng dẫn chạy kiểm tra: docs: describe the Nx and Spotless steps of the check script

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/5>, đích là `main`.

Hai pull request tạm, nhắm vào nhánh `stage-0/07-java-nx-trial`, chỉ để lấy bằng chứng tiêu chí 4 và 5 trên Linux; cả hai đã đóng không merge và nhánh của chúng đã xoá: <https://github.com/TungPH7/wallet-platform/pull/6> (chỉ sửa `docs/how-to/run-checks.md`) và <https://github.com/TungPH7/wallet-platform/pull/7> (chỉ sửa `BuildInfo.java`, cộng một workflow tạm chạy đúng năm lệnh của bảng tiêu chí).

## What changed and why

Mục đích: mọi service Java từ chặng 1 kế thừa một bộ quy ước build, và Nx nhìn thấy các module Maven như mọi dự án khác, để `nx affected` và cache của Nx phủ cả Java. Thiết kế tổng mục 7.3.1 đòi chạy thử plugin Maven của Nx trên Windows với Git Bash trước khi dựng repo; đơn vị này là lần chạy thử đó.

- **POM cha `libs/java/platform-parent/pom.xml`** (`dev.walletplatform:platform-parent:0.1.0-SNAPSHOT`, `packaging` là `pom`). Kế thừa `spring-boot-starter-parent` 4.2.0; đặt `java.version` là `25`; bật `maven-enforcer-plugin` (bản 3.6.3 do Spring Boot quản lý) đòi Java từ 25 và Maven từ 3.9; khai `spotless-maven-plugin` 3.12.0 với google-java-format 2.0.0. Lý do chọn từng phiên bản và nguồn: [0017](../../../docs/architecture/09-decisions/0017-java-25-spring-boot-4-maven.md).
- **Module tạm `libs/java/build-smoke`.** Một jar thường, không phải ứng dụng Spring Boot. `BuildInfo.requiredJavaFeatureVersion()` trả về 25; `BuildInfoTest` kiểm giá trị đó và kiểm JVM đang chạy test là Java 25. JUnit và AssertJ lấy phiên bản từ Spring Boot, phạm vi `test`. Module bị xoá khi service Java đầu tiên vào repo.
- **`pom.xml` gốc.** Gom hai module. Khác bản kế hoạch ở một điểm: nó cũng kế thừa POM cha. Lý do: chạy `mvn spotless:apply` từ gốc khi `pom.xml` gốc không khai Spotless thì hai module qua, nhưng chính dự án gốc báo `No plugin found for prefix 'spotless'` và lệnh thoát 1 (lần chạy hỏng đầu tiên của Step 4 dừng ở `build-smoke` nên che mất lỗi này). Kế thừa POM cha thì số phiên bản Spotless chỉ ghi một chỗ. `nx add @nx/maven` thêm khối `dev.nx.maven:nx-maven-plugin` 0.0.21 vào file này.
- **`nx.json`.** Thêm `"plugins": ["@nx/maven"]` (do `nx add` ghi). `@nx/maven` 24.1.1 vào `package.json`, ghim đúng số. Sau vòng soát đầu, thêm đầu vào cho task: named input `toolchain` (`mise.toml`, `mise.lock`) gắn vào mọi task Maven qua `targetDefaults` theo executor `@nx/maven:maven` với `"..."` để giữ đầu vào plugin suy ra; `sharedGlobals` (`toolchain` cùng `tsconfig.base.json`, `eslint.config.mjs`, `.prettierrc.json`, `.editorconfig`) nằm trong `default`, và task chạy script của `package.json` (`nx:run-script`) nhận `default` và `^default`. Trước đó, sửa riêng `mise.toml`, `tsconfig.base.json` hay `eslint.config.mjs` thì `affected` không chọn task nào (xem Evidence, "Đầu vào của task").
- **`scripts/check.sh`.** (1) Đặt `MAVEN_HOME` từ dòng `Maven home:` của `mvn --version`: thiếu biến này thì trên Windows mọi task Maven qua Nx hỏng (xem Evidence, tiêu chí 2). (2) Bước Nx: khi `NX_BASE` có giá trị thì chạy `pnpm nx affected -t lint typecheck test --base="$NX_BASE" --head="${NX_HEAD:-HEAD}"`, ngược lại `pnpm nx run-many -t lint typecheck test`. Target test của Maven tên là `test`, nên không phải thêm tên nào. (3) Bước mới `== java: format check (spotless)` chạy `mvn -q spotless:check`.
- **`.github/workflows/ci.yml`.** Job `check`: thêm `nrwl/nx-set-shas` v5.1.0, ghim bằng commit `e602fada7ad5987b0f7b1905e7a99ea1c661514c`, trước bước chạy script; thêm quyền `actions: read` cho job này (README của action đòi quyền đó để đọc các lần chạy trước); `fetch-depth: 0` đã có từ Task 3. Job `gitleaks`: thêm `GITLEAKS_VERSION: 8.30.1`, cùng bản với `mise.toml` mà hook pre-commit dùng; bản mặc định của `gitleaks-action` v3 là 8.24.3. Tên hai job giữ nguyên. Sau vòng soát đầu, job `check` thêm `actions/cache@v6` lưu `~/.m2/repository` (trừ `dev/walletplatform`, bản SNAPSHOT của chính repo), khoá `${{ runner.os }}-maven-${{ hashFiles('**/pom.xml') }}`, `restore-keys` là `${{ runner.os }}-maven-`, theo ví dụ Maven của action.
- **Hai trang quyết định** theo MADR 4.0.0: [0009](../../../docs/architecture/09-decisions/0009-monorepo-tooling-nx.md) (Nx, `@nx/maven`, nghĩa của "thử nghiệm" với repo này, đường lui) và [0017](../../../docs/architecture/09-decisions/0017-java-25-spring-boot-4-maven.md) (Java 25, Spring Boot 4.2.0, Maven). Cả hai ở trạng thái `proposed`.

Chỗ cần chủ dự án quyết:

1. **Chấp nhận 0009 và 0017**, hay bác.
2. **Điều kiện `MAVEN_HOME` trên Windows.** `@nx/maven` 24.1.1 với cấu hình mặc định hỏng trên Windows: bộ chạy theo lô không tìm thấy thư mục Maven và gọi `mvn` bằng `ProcessBuilder` của Java, mà Java trên Windows không khởi động được `mvn.cmd`. Đặt `MAVEN_HOME` thì đạt cả năm tiêu chí. Lỗi được chẩn đoán từ log và mã nguồn của plugin (dẫn trong 0009); chưa có vấn đề nào trên GitHub ghi lại lỗi này. Vì có cách tránh được ghi trong log của chính plugin và năm tiêu chí đạt, đơn vị này không chuyển sang `@nx/gradle`. Nếu chủ dự án coi điều kiện này là "không đạt", phương án tiếp theo theo thứ tự đã định là `@nx/gradle`.
3. **Kho Maven cục bộ khi chạy qua Nx.** Ở chế độ theo lô, plugin nạp Maven vào tiến trình của nó nên không đọc biến `MAVEN_ARGS` (vấn đề mở nrwl/nx#38231). Muốn đổi kho Maven cục bộ cho task chạy qua Nx thì truyền `-Dmaven.repo.local=...` qua `JAVA_TOOL_OPTIONS`; repo không đặt biến này.
4. **Maven Central trả 429 trong CI.** Mỗi lần chạy CI, kể cả pull request chỉ sửa tài liệu, plugin chạy Maven để dựng đồ thị dự án và tải POM cha của Spring Boot. Lần chạy đầu của pull request này hỏng vì `429 Too Many Requests`; chạy lại thì qua. Sau vòng soát đầu, job `check` lưu kho Maven bằng `actions/cache` (xem Evidence, "Cache kho Maven trong CI"). Cache giảm số lần tải nhưng không bỏ hẳn: lần chạy đầu khi chưa có cache nào dùng được vẫn tải đủ.

## Evidence

Ngày chạy: 2026-12-12. Windows, Git Bash; mọi lệnh công cụ qua `mise exec --`. Đường dẫn của repo trong log được thay bằng `<repo>`.

### Step 2: test thất bại vì chưa có `BuildInfo`

Lần build Maven đầu tiên, kho Maven cục bộ còn trống (28 giây, gồm cả tải thư viện):

```text
$ mise exec -- mvn -q -pl libs/java/build-smoke -am test
[ERROR] COMPILATION ERROR :
[ERROR] /<repo>/libs/java/build-smoke/src/test/java/dev/walletplatform/smoke/BuildInfoTest.java:[10,16] cannot find symbol
  symbol:   variable BuildInfo
  location: class dev.walletplatform.smoke.BuildInfoTest
[ERROR] /<repo>/libs/java/build-smoke/src/test/java/dev/walletplatform/smoke/BuildInfoTest.java:[11,55] cannot find symbol
  symbol:   variable BuildInfo
  location: class dev.walletplatform.smoke.BuildInfoTest
[ERROR] Failed to execute goal org.apache.maven.plugins:maven-compiler-plugin:3.16.0:testCompile (default-testCompile) on project build-smoke: Compilation failure: Compilation failure:
exit=1
```

`BuildInfoTest.java` có thêm một dòng trống giữa import tĩnh và import thường so với bản trong kế hoạch, vì google-java-format đòi như vậy.

### Step 3: có `BuildInfo`, build qua

```text
$ mise exec -- mvn -q verify; echo "exit=$?"
exit=0
$ cat libs/java/build-smoke/target/surefire-reports/*.txt
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.105 s -- in dev.walletplatform.smoke.BuildInfoTest
$ mise exec -- mvn verify | grep -E 'Rule|Tests run|Reactor|SUCCESS'
[INFO] Rule 0: org.apache.maven.enforcer.rules.version.RequireJavaVersion passed
[INFO] Rule 1: org.apache.maven.enforcer.rules.version.RequireMavenVersion passed
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] platform-parent .................................... SUCCESS [  0.362 s]
[INFO] build-smoke ........................................ SUCCESS [  2.555 s]
[INFO] wallet-platform .................................... SUCCESS [  0.001 s]
[INFO] BUILD SUCCESS
```

### Step 4: Spotless bắt dòng thụt lề sai

Sửa dòng `return` trong `BuildInfo.java` từ 4 thành 10 dấu cách. Trong diff của Spotless, mỗi dấu cách hiện thành `·`:

```text
$ mise exec -- mvn -q spotless:check; echo "exit=$?"
[ERROR] Failed to execute goal com.diffplug.spotless:spotless-maven-plugin:3.12.0:check (default-cli) on project build-smoke: The following files had format violations:
[ERROR]     src\main\java\dev\walletplatform\smoke\BuildInfo.java
[ERROR]         @@ -8,6 +8,6 @@
[ERROR]          ··public·static·int·requiredJavaFeatureVersion()·{
[ERROR]         -··········return·REQUIRED_JAVA_FEATURE_VERSION;
[ERROR]         +····return·REQUIRED_JAVA_FEATURE_VERSION;
[ERROR]          ··}
[ERROR] Run 'mvn spotless:apply' to fix these violations.
exit=1
$ mise exec -- mvn -q spotless:apply; echo "exit=$?"
exit=0
$ mise exec -- mvn -q spotless:check; echo "exit=$?"
exit=0
$ diff <bản trước khi sửa> libs/java/build-smoke/src/main/java/dev/walletplatform/smoke/BuildInfo.java && echo "identical to original"
identical to original
```

Chỉ đúng `BuildInfo.java` bị báo. Lần chạy `spotless:apply` đầu tiên, khi `pom.xml` gốc chưa kế thừa POM cha, sửa xong file nhưng thoát 1 với `No plugin found for prefix 'spotless' in the current project` ở dự án gốc; sau khi sửa `pom.xml` gốc, toàn bộ Step 4 được chạy lại và cho kết quả trên. Mỗi lần chạy Spotless trên Java 25 in thêm cảnh báo `sun.misc.Unsafe::staticFieldBase has been called by com.diffplug.spotless.java.ModuleHelper` (ghi trong 0017).

### Step 5: năm tiêu chí trên Windows

`mise exec -- pnpm nx add @nx/maven` cài `@nx/maven` 24.1.1, ghi `"plugins": ["@nx/maven"]` vào `nx.json` và khối `nx-maven-plugin` 0.0.21 vào `pom.xml` gốc (`Added nx-maven-analyzer plugin to root pom.xml`, thoát 0).

Bảng tóm tắt năm tiêu chí; các khối lệnh bên dưới và mục "CI trên Linux" là bằng chứng chi tiết. Mọi lệnh chạy qua `mise exec --`. Cột Linux lấy từ job tạm `criteria` (run [48854078721](https://github.com/TungPH7/wallet-platform/actions/runs/48854078721)) và job `check` của hai pull request tạm.

| # | Lệnh | Kết quả phải thấy | Windows | Linux |
| --- | --- | --- | --- | --- |
| 1 | `pnpm nx show projects` | Có `build-smoke` và `platform-parent` cạnh `docs-tools` | Đạt: `dev.walletplatform:platform-parent`, `dev.walletplatform:build-smoke`, `docs-tools`, `dev.walletplatform:wallet-platform` | Đạt: cùng bốn dự án, [run 48854078721](https://github.com/TungPH7/wallet-platform/actions/runs/48854078721) |
| 2 | `pnpm nx run dev.walletplatform:build-smoke:test` | Maven chạy, 1 test qua | Đạt khi đặt `MAVEN_HOME` (như `check.sh`): 37 task, `Tests run: 1, Failures: 0`, 4,6 giây. Không đặt `MAVEN_HOME` thì hỏng: `Cannot run program "mvn"` | Đạt: `Tests run: 1, Failures: 0`, `Succeeded: 37`, [run 48854078721](https://github.com/TungPH7/wallet-platform/actions/runs/48854078721) |
| 3 | Chạy lại lệnh ở dòng 2 | Kết quả lấy từ cache của Nx | Đạt: `Cache: 36/37 hit`; task không cache là `platform-parent:install` | Đạt: `build-smoke:test [local cache]`, `Cache: 36/37 hit`, [run 48854078721](https://github.com/TungPH7/wallet-platform/actions/runs/48854078721) |
| 4 | Sửa `BuildInfo.java`, commit; `pnpm nx affected -t test --base=HEAD~1 --head=HEAD` | Test của `build-smoke` chạy; không có task `docs-tools` | Đạt: chỉ `build-smoke:test` và các task nó cần, `Tests run: 1`; không có task `docs-tools` | Đạt: `1 out of 4 test tasks is affected`, [run 48854078721](https://github.com/TungPH7/wallet-platform/actions/runs/48854078721); pull request tạm #7, [run 48854078089](https://github.com/TungPH7/wallet-platform/actions/runs/48854078089) |
| 5 | Sửa một file trong `docs/`, commit; cùng lệnh ở dòng 4 | Không có task nào của `build-smoke` chạy | Đạt: `No tasks were run`; `--explain` in `Nothing affected` | Đạt: `Nothing affected.`, `No tasks were run`, [run 48854078721](https://github.com/TungPH7/wallet-platform/actions/runs/48854078721); pull request tạm #6, [run 48854010098](https://github.com/TungPH7/wallet-platform/actions/runs/48854010098) |

Tiêu chí 1:

```text
$ mise exec -- pnpm nx show projects
["dev.walletplatform:platform-parent","dev.walletplatform:build-smoke","docs-tools","dev.walletplatform:wallet-platform"]
```

Plugin đặt tên dự án theo `groupId:artifactId`, và `pom.xml` gốc cũng thành dự án `dev.walletplatform:wallet-platform`.

Tiêu chí 2. `pnpm nx show project dev.walletplatform:build-smoke --json` liệt kê target `test` (executor `@nx/maven:maven`, `phase: test`, goal `surefire:test@default-test`, `dependsOn` gồm `install` của các dự án nó phụ thuộc và `process-test-classes` của chính nó), cùng các target cho từng pha và từng goal (`compile`, `package`, `verify`, `spotless:check`...). Lần chạy đầu, cấu hình mặc định:

```text
$ mise exec -- pnpm nx run dev.walletplatform:build-smoke:test; echo "exit=$?"
 NX   Running 37 tasks with @nx/maven:maven
 NX   37 tasks: 0 succeeded, 1 failed, 36 skipped
✖ nx run dev.walletplatform:platform-parent:validate
exit=1
```

Log của bộ chạy theo lô (trong thư mục cache của Nx):

```text
[WARN] Could not determine Maven home directory. Set MAVEN_HOME environment variable, maven.home system property, ensure 'mvn' is in PATH, or install Maven wrapper in ~/.m2/wrapper/
[WARN] MAVEN_HOME not found - using slower subprocess execution
[INFO] Falling back to system Maven: mvn
[INFO] Executing in <repo>: mvn dev.nx.maven:nx-maven-plugin:apply enforcer:enforce@enforce-java-and-maven dev.nx.maven:nx-maven-plugin:record -pl dev.walletplatform:platform-parent
[ERROR] Failed to execute Maven via ProcessBuilder: Cannot run program "mvn" (in directory "<repo>"): CreateProcess error=2, The system cannot find the file specified
```

Chẩn đoán từ mã nguồn `@nx/maven` 24.1.1 (đường dẫn trong 0009): `MavenHomeDiscovery.kt` tìm thư mục Maven theo `./mvnw`, `maven.home`, `MAVEN_HOME`, Maven 4 trong `~/.m2/wrapper`, rồi `which mvn`; không tìm được thì `ProcessBasedMavenExecutor.kt` gọi tên trần `mvn` (`MavenCommandResolver.kt`), mà `ProcessBuilder` của Java trên Windows không tìm `mvn.cmd`. Hai cách tránh đã thử:

```text
$ NX_BATCH_MODE=false mise exec -- pnpm nx run dev.walletplatform:build-smoke:test
 NX   37 tasks: 37 succeeded
  Run duration:      2m 13s
$ MAVEN_HOME=<thư mục Maven của mise> mise exec -- pnpm nx run dev.walletplatform:build-smoke:test --output-style=static
 NX   Running 37 tasks with @nx/maven:maven
[ThreadedStreamConsumer] INFO org.apache.maven.plugin.surefire.SurefireMojo - Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.107 s -- in dev.walletplatform.smoke.BuildInfoTest
 NX   Successfully ran target test for project dev.walletplatform:build-smoke and 36 tasks it depends on
  Run duration:      4.6s
  Cache:             0/37 hit (0%)
```

Chọn `MAVEN_HOME` (nhanh hơn gần 30 lần, giữ chế độ theo lô giống CI). Mọi lệnh tiếp theo chạy với `MAVEN_HOME` đặt như dòng `MAVEN_HOME=` trong `check.sh`.

Tiêu chí 3, chạy lại đúng lệnh:

```text
$ mise exec -- pnpm nx run dev.walletplatform:build-smoke:test --output-style=static
> nx run dev.walletplatform:build-smoke:test  [existing outputs match the cache, left as is]
 NX   Successfully ran target test for project dev.walletplatform:build-smoke and 36 tasks it depends on
  Run duration:      5.6s
  Cache:             36/37 hit (97%)
```

Task duy nhất chạy lại là `dev.walletplatform:platform-parent:install`, vì plugin đặt `cache: false` cho mọi target `install`.

Tiêu chí 4 và 5 dùng commit tạm cục bộ: một commit gồm mọi thay đổi của đơn vị làm gốc, một commit sửa chú thích của `BuildInfo.java`, một commit sửa một câu trong `docs/how-to/run-checks.md`. Sau khi chạy, cả ba commit được bỏ bằng `git reset`; nhánh đẩy lên không chứa chúng.

```text
$ git log --oneline -1
5dd6e5d chore: temporary edit of BuildInfo for nx affected
$ mise exec -- pnpm nx show projects --affected --base=HEAD~1 --head=HEAD
["dev.walletplatform:build-smoke"]
$ mise exec -- pnpm nx affected -t test --base=HEAD~1 --head=HEAD --output-style=static
 NX   Running target test for project dev.walletplatform:build-smoke and 36 tasks it depends on:
 NX   Running 9 tasks with @nx/maven:maven
[Thread-5] INFO org.apache.maven.plugin.surefire.SurefireMojo - Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
 NX   Successfully ran target test for project dev.walletplatform:build-smoke and 36 tasks it depends on
  Cache:             27/37 hit (73%)
exit=0
$ mise exec -- pnpm nx affected -t test --base=HEAD~2 --head=HEAD~1 --explain   # chạy sau khi có commit tài liệu, nên commit Java là HEAD~1
 NX   1 out of 4 test tasks is affected
  libs/java/build-smoke/src/main/java/dev/walletplatform/smoke/BuildInfo.java:
    - dev.walletplatform:build-smoke:compile
Touching those tasks changes outputs read by 1 test task and 7 tasks it depends on.
  - dev.walletplatform:build-smoke:test
```

Không có task nào của `docs-tools`. Tiêu chí 5:

```text
$ git log --oneline -1
5aac49c chore: temporary docs edit for nx affected
$ mise exec -- pnpm nx show projects --affected --base=HEAD~1 --head=HEAD
["dev.walletplatform:wallet-platform"]
$ mise exec -- pnpm nx affected -t test --base=HEAD~1 --head=HEAD --output-style=static
 NX   No tasks were run
exit=0
$ mise exec -- pnpm nx affected -t test --base=HEAD~1 --head=HEAD --explain
 NX   Nothing affected.
```

Dự án gốc `wallet-platform` sở hữu mọi file không thuộc dự án nào khác, kể cả `docs/`, nên bị coi là bị ảnh hưởng ở mức dự án. Nhưng `nx affected` của Nx 24 chọn từng task theo đầu vào của nó, và đầu vào của các task Maven của dự án gốc chỉ là các file `pom.xml`, nên không task nào chạy.

### Step 6: `bash scripts/check.sh` trên Windows

Không đặt `NX_BASE`, lần đầu sau `mvn clean` và `nx reset` (cache của Nx trống, kho Maven cục bộ đã có thư viện):

```text
$ bash scripts/check.sh; echo "exit=$?"
== tools: mise install --locked
== dependencies: pnpm install --frozen-lockfile
== public safety: self-test
self-test passed: 10 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
Summary: 0 issues in 0 files
== nx: lint, typecheck, test (all projects)
 NX   55 tasks: 55 succeeded
  Run duration:      31.5s
  Cache:             0/55 hit (0%)
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 15 other pages, 25 generated files up to date
== all checks passed
exit=0
```

Tổng 75 giây. Chạy lại ngay: 36 giây, bước Nx 17,9 giây với `Cache: 34/55 hit`; một lần `nx run-many -t lint typecheck test` nữa cho `Cache: 51/55 hit`, bốn task không cache là `platform-parent:install` và ba target của `docs-tools` (đã không cache từ trước đơn vị này, vì `nx.json` không khai cache cho script của `package.json`). Bước Spotless riêng mất khoảng 2,7 giây.

Sau commit `743d36d`, có `NX_BASE` (giống CI trên pull request):

```text
$ NX_BASE=$(git merge-base main HEAD) NX_HEAD=$(git rev-parse HEAD) bash scripts/check.sh; echo "exit=$?"
== nx: lint, typecheck, test (affected since 55eaf0f5ad6774e529f73fa17dcc9aeffb25df7e)
 NX   55 tasks: 55 succeeded, 51 cached
== java: format check (spotless)
== all checks passed
exit=0
$ NX_BASE=$(git rev-parse HEAD) NX_HEAD=$(git rev-parse HEAD) bash scripts/check.sh; echo "exit=$?"
== nx: lint, typecheck, test (affected since 743d36d5f878540de25b26ba8ef1553c20239eb8)
 NX   0 tasks: 0 succeeded
== all checks passed
exit=0
```

Lần đầu mọi task đều bị ảnh hưởng vì `pnpm-lock.yaml` đổi (Nx coi thay đổi lockfile chạm mọi task) và các `pom.xml` mới.

### Spotless trên bản clone mới, không build trước

Clone repo sang thư mục khác, dùng một kho Maven cục bộ trống:

```text
$ git clone --no-local <repo> fresh && cd fresh
$ mise exec -- mvn -q -Dmaven.repo.local=<kho maven trống> spotless:check; echo "exit=$?"
exit=0
$ ls <kho maven trống>/dev
equo
```

Thoát 0 sau 20 giây (gồm cả tải Spotless và google-java-format). Kho trống không có `dev/walletplatform`, tức POM cha không cần `install` trước: Maven tìm nó qua `relativePath` trong reactor. `dev/equo` là thư viện của Spotless. Thư mục clone và kho tạm đã xoá.

### Đầu vào của task: file công cụ và cấu hình gốc

Vòng soát đầu hỏi `affected` có bỏ sót thay đổi ở file công cụ và cấu hình gốc không. Mỗi trường hợp là một commit tạm cục bộ chỉ sửa một file (thêm một dòng chú thích hoặc dòng trống), chạy `mise exec -- pnpm nx affected -t lint typecheck test --base=HEAD~1 --head=HEAD --explain`, rồi xoá commit. Có sáu task đích: `test` của ba dự án Maven, `lint`, `typecheck`, `test` của `docs-tools`.

| File sửa | Trước khi sửa `nx.json` | Sau khi sửa `nx.json` |
| --- | --- | --- |
| `mise.toml` | `Nothing affected.` (sai: bản Java, Maven, Node đổi mà không chạy lại gì) | `6 out of 6 lint, typecheck and test tasks are affected` |
| `tsconfig.base.json` | `Nothing affected.` (sai) | `3 out of 6 ...`: `docs-tools:lint`, `docs-tools:test`, `docs-tools:typecheck` |
| `eslint.config.mjs` | `Nothing affected.` (sai) | `3 out of 6 ...`: `docs-tools:lint`, `docs-tools:test`, `docs-tools:typecheck` |
| `libs/java/platform-parent/pom.xml` | `3 out of 6 ...`: `test` của ba dự án Maven (đúng, không cần sửa) | Như trước |
| `docs/how-to/run-checks.md` | `Nothing affected.` | `Nothing affected.` (không chọn task Maven nào) |
| `BuildInfo.java` | `1 out of 6 ...`: `build-smoke:compile` rồi `build-smoke:test` | Như trước (không chọn task `docs-tools` nào) |

Trích `--explain` sau khi sửa, trường hợp `mise.toml`. Khối này được thay ngày 2026-12-12 ở [đơn vị 13](13-final-review-fixes.md): khối cũ có dòng "touches 3 test tasks and 49 tasks", không khớp với đầu khối (6 trên 6) và danh sách bên dưới, nên không thể là đầu ra của một lần chạy. Lần chạy lại làm đúng cách ở trên, trên một worktree tạm của `main` ở `b9fb9df` (`nx.json` đã có `toolchain`), một commit tạm thêm một dòng chú thích vào `mise.toml`, rồi xoá worktree. Khác lệnh ở trên một chỗ: Nx được gọi bằng `mise exec -- node node_modules/nx/dist/bin/nx.js` thay cho `pnpm nx`, vì worktree mượn `node_modules` của repo và pnpm đòi cài lại; đồ thị và đầu vào không đổi. `NX_DAEMON=false`. Một dòng cảnh báo `DEP0190` của Node ở đầu được lược.

```text
 NX   6 out of 6 lint, typecheck and test tasks are affected

Changing 1 file touches 1 lint task, 1 typecheck task, 4 test tasks and 49 tasks they depend on. Pass --verbose to list each with its reasons.

  mise.toml:
    - dev.walletplatform:build-smoke:test
    - dev.walletplatform:platform-parent:test
    - dev.walletplatform:wallet-platform:test
    - docs-tools:lint
    - docs-tools:test
    - and 1 more typecheck task and 49 tasks it depends on

Touching those tasks changes outputs read by 3 test tasks and 46 tasks they depend on. Pass --verbose to list each with its reasons.
  - dev.walletplatform:build-smoke:test
  - dev.walletplatform:platform-parent:test
  - dev.walletplatform:wallet-platform:test
  - dev.walletplatform:build-smoke:compile
  - dev.walletplatform:build-smoke:generate-resources
  - and 44 more tasks the lint, typecheck and test tasks depend on
```

Dòng "3 test tasks" của khối cũ có lẽ ghép từ đoạn thứ hai ("changes outputs read by 3 test tasks"); điều đó không kiểm lại được.

Nguyên nhân: plugin `@nx/maven` suy ra đầu vào của task Maven chỉ từ các `pom.xml` và thư mục mã của dự án; dự án `docs-tools` không khai `inputs`, nên Nx dùng mặc định là mọi file trong `tools/docs-tools`. `mise.toml` và cấu hình gốc không thuộc dự án nào. Cách sửa và nguồn ghi ở 0009. Đầu vào sau khi sửa, theo `pnpm nx show project dev.walletplatform:build-smoke --json`: target `test` có `"toolchain"` sau các đầu vào plugin suy ra; `docs-tools` có `lint` với `["default","^default"]`.

Cache: chạy `pnpm nx run dev.walletplatform:build-smoke:test --output-style=static` hai lần cho cache ấm (`Cache: 36/37 hit`), thêm một dòng chú thích vào `mise.toml` mà không commit, chạy lại: `Cache: 0/37 hit (0%)`, tức `build-smoke:test` không lấy từ cache. Trả `mise.toml` về như cũ, chạy lại: `build-smoke:test [local cache]`, `Cache: 36/37 hit`.

### Cache kho Maven trong CI

Run <https://github.com/TungPH7/wallet-platform/actions/runs/48860272372>, commit `c2f79c6`. Lần 1 (attempt 1) là lần đầu có bước cache; lần 2 là `gh run rerun` của chính run đó. Trích log job `check`:

```text
# lần 1
Cache not found for input keys: Linux-maven-5080354ce266ae25943dddaf45e23fb43cf6d743a2501129efde641d41ad3b02, Linux-maven-
Sent 32850219 of 32850219 (100.0%), 36.6 MBs/sec
Cache saved with key: Linux-maven-5080354ce266ae25943dddaf45e23fb43cf6d743a2501129efde641d41ad3b02
# lần 2
Received 32850219 of 32850219 (100.0%), 32.9 MBs/sec
Cache restored from key: Linux-maven-5080354ce266ae25943dddaf45e23fb43cf6d743a2501129efde641d41ad3b02
Cache hit occurred on the primary key Linux-maven-5080354ce266ae25943dddaf45e23fb43cf6d743a2501129efde641d41ad3b02, not saving cache.
```

Log không liệt kê file Maven tải về: `check.sh` gọi `mvn -q`, và bộ chạy theo lô của Nx không in dòng `Downloading`. Bằng chứng gián tiếp là thời gian, đo từ mốc giờ trong log:

| Đoạn | Lần 1, kho trống | Lần 2, kho lấy từ cache |
| --- | --- | --- |
| Từ `== nx:` đến `Running 52 tasks` (dựng đồ thị dự án, Maven đọc POM) | 8,1 giây | 2,9 giây |
| Cả bước Nx (từ `== nx:` đến `== java:`) | 23,5 giây | 13,0 giây |
| Bước `spotless:check` (lần 1 phải tải Spotless và google-java-format) | 5,1 giây | 1,9 giây |

Theo tài liệu của GitHub (<https://docs.github.com/en/actions/reference/workflows-and-actions/dependency-caching>): một lần chạy khôi phục được cache tạo ở nhánh hiện tại hoặc nhánh mặc định, và với pull request thì cả nhánh đích ("Workflow runs can restore caches created in either the current branch or the default branch ... If a workflow run is triggered for a pull request, it can also restore caches created in the base branch"); vậy pull request dùng được cache do lần chạy trên `main` lưu. Cache do lần chạy pull request tạo gắn với `refs/pull/.../merge` và "can only be restored by re-runs of the pull request. It cannot be restored by the base branch or other pull requests targeting that base branch." Lần 2 ở trên là một lần chạy lại như vậy.

### CI trên Linux

Pull request #5, run <https://github.com/TungPH7/wallet-platform/actions/runs/48853367315>. Lần chạy đầu của job `check` hỏng ở bước Nx, khi plugin chạy Maven để dựng đồ thị dự án:

```text
== nx: lint, typecheck, test (affected since 55eaf0f5ad6774e529f73fa17dcc9aeffb25df7e)
Creating project graph nodes with @nx/maven
[FATAL] Non-resolvable parent POM for dev.walletplatform:platform-parent:0.1.0-SNAPSHOT: The following artifacts could not be resolved: org.springframework.boot:spring-boot-starter-parent:pom:4.2.0 (absent): Could not transfer artifact org.springframework.boot:spring-boot-starter-parent:pom:4.2.0 from/to central (https://repo.maven.apache.org/maven2): status code: 429, reason phrase: Too Many Requests (429)
##[error]Process completed with exit code 1.
```

Maven Central giới hạn số yêu cầu; không phải lỗi của thay đổi. Chạy lại job (`gh run rerun 48853367315 --failed`) thì qua:

```text
$ gh pr checks 5
check     pass  48s  https://github.com/TungPH7/wallet-platform/actions/runs/48853367315/job/150225433034
gitleaks  pass  8s   https://github.com/TungPH7/wallet-platform/actions/runs/48853367315/job/150225438740
```

Log job `check` (lược mã màu và dấu thời gian):

```text
Image: ubuntu-26.04
NX_BASE and NX_HEAD environment variables have been set for the current Job
  NX_BASE: 55eaf0f5ad6774e529f73fa17dcc9aeffb25df7e
  NX_HEAD: 3fc1c568a2df1f523d6241457ec431bc8c6fab7e
== nx: lint, typecheck, test (affected since 55eaf0f5ad6774e529f73fa17dcc9aeffb25df7e)
 NX   Running targets lint, typecheck, test for 4 projects and 49 tasks they depend on:
✔  nx run dev.walletplatform:platform-parent:install
✔  nx run dev.walletplatform:build-smoke:test
✔  nx run dev.walletplatform:wallet-platform:test
✔  nx run docs-tools:test
✔  nx run docs-tools:lint
✔  nx run docs-tools:typecheck
 NX   Successfully ran targets lint, typecheck, test for 4 projects and 49 tasks they depend on
  Run duration:      16.0s
  Cache:             0/55 hit (0%)
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 15 other pages, 25 generated files up to date
== all checks passed
```

`NX_BASE` là `55eaf0f`, commit của `main` mà nhánh tách ra; `NX_HEAD` là commit gộp thử của pull request. Log job `gitleaks` cho thấy đúng bản:

```text
gitleaks version: 8.30.1
Version to install: 8.30.1 (target directory: /tmp/gitleaks-8.30.1)
gitleaks cmd: gitleaks detect --redact -v --exit-code=2 --report-format=sarif --report-path=results.sarif --log-level=debug --log-opts=--no-merges --first-parent 743d36d5f878540de25b26ba8ef1553c20239eb8^..743d36d5f878540de25b26ba8ef1553c20239eb8
INF 1 commits scanned.
INF no leaks found
```

Job `gitleaks` vẫn hỏng khi có rò rỉ: `GITLEAKS_VERSION` chỉ đổi bản được tải; lệnh quét giữ `--exit-code=2`, và `src/index.js` của action gọi `process.exit(1)` khi mã thoát là 2 (chưa thử bằng một bí mật thật).

Pull request tạm #6 (chỉ sửa `docs/how-to/run-checks.md`), job `check` pass, <https://github.com/TungPH7/wallet-platform/actions/runs/48854010098>:

```text
  NX_BASE: 743d36d5f878540de25b26ba8ef1553c20239eb8
  NX_HEAD: f9b11a5a96edea9d913ef4d32c07466575bf0cf1
== nx: lint, typecheck, test (affected since 743d36d5f878540de25b26ba8ef1553c20239eb8)
 NX   No tasks were run
== java: format check (spotless)
```

`NX_BASE` là đầu nhánh `stage-0/07-java-nx-trial`, vì `nx-set-shas` lấy `merge-base` với nhánh đích của pull request. Không task Nx nào chạy; bước Spotless vẫn chạy vì nó không phụ thuộc `affected`.

Pull request tạm #7 (chỉ sửa `BuildInfo.java`), job `check` pass, <https://github.com/TungPH7/wallet-platform/actions/runs/48854078089>:

```text
  NX_BASE: 743d36d5f878540de25b26ba8ef1553c20239eb8
  NX_HEAD: c6379bfad81b706b29729131e70dd3dd61bc8ff0
== nx: lint, typecheck, test (affected since 743d36d5f878540de25b26ba8ef1553c20239eb8)
 NX   Running target test for project dev.walletplatform:build-smoke and 36 tasks it depends on:
 NX   Running 37 tasks with @nx/maven:maven
✔  nx run dev.walletplatform:build-smoke:test
 NX   Successfully ran target test for project dev.walletplatform:build-smoke and 36 tasks it depends on
  Run duration:      5.0s
  Cache:             0/37 hit (0%)
```

Không có task `docs-tools`. Job tạm `criteria` của #7 chạy đúng năm lệnh của bảng trên Linux, với `MAVEN_HOME` đặt như `check.sh`; tiêu chí 4 và 5 dùng hai commit tạo ngay trong job. Run <https://github.com/TungPH7/wallet-platform/actions/runs/48854078721>, lược các dòng chi tiết của Maven, đường dẫn thư mục home của máy CI thay bằng `~`:

```text
== criterion 1
dev.walletplatform:platform-parent
dev.walletplatform:build-smoke
docs-tools
dev.walletplatform:wallet-platform
== criterion 2
{"executor":"@nx/maven:maven","options":{"phase":"test","goals":["surefire:test@default-test"],"project":"dev.walletplatform:build-smoke"},"dependsOn":[{"target":"install","dependencies":true,"params":"forward"},{"target":"process-test-classes","params":"forward"}]}
 NX   Running 37 tasks with @nx/maven:maven
[INFO] Rule 0: org.apache.maven.enforcer.rules.version.RequireJavaVersion passed
[INFO] Rule 1: org.apache.maven.enforcer.rules.version.RequireMavenVersion passed
[INFO] Installing <repo>/libs/java/platform-parent/pom.xml to ~/.m2/repository/dev/walletplatform/platform-parent/0.1.0-SNAPSHOT/platform-parent-0.1.0-SNAPSHOT.pom
[ThreadedStreamConsumer] INFO org.apache.maven.plugin.surefire.SurefireMojo - Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.068 s -- in dev.walletplatform.smoke.BuildInfoTest
[INFO] Nx Maven Summary
[INFO]   Succeeded: 37
[INFO]   Failed:    0
== criterion 3
> nx run dev.walletplatform:platform-parent:install
> nx run dev.walletplatform:build-smoke:test  [local cache]
Nx read the output from the cache instead of running the command for 36 out of 37 tasks.
  Run duration:      1.7s
  Cache:             36/37 hit (97%)
== criterion 4
 NX   1 out of 4 test tasks is affected
  libs/java/build-smoke/src/main/java/dev/walletplatform/smoke/BuildInfo.java:
    - dev.walletplatform:build-smoke:compile
Touching those tasks changes outputs read by 1 test task and 7 tasks it depends on.
  - dev.walletplatform:build-smoke:test
 NX   Running 9 tasks with @nx/maven:maven
[Thread-3] INFO org.apache.maven.plugin.surefire.SurefireMojo - Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
 NX   Successfully ran target test for project dev.walletplatform:build-smoke and 36 tasks it depends on
  Cache:             27/37 hit (73%)
== criterion 5
docs: trial edit of a docs page
 docs/how-to/run-checks.md | 5 +++--
 NX   Nothing affected.
 NX   No tasks were run
```

### Nguồn đã tra

Mọi nguồn về phiên bản và công cụ nằm trong mục `## More Information` của 0009 và 0017. Thêm cho đơn vị này:

- `MAVEN_ARGS` có từ Maven 3.9.0: <https://maven.apache.org/configure.html>.
- `gitleaks-action` v3: biến `GITLEAKS_VERSION` ("A particular Gitleaks version to use ... Defaults to a hard-coded version number"), README ở <https://github.com/gitleaks/gitleaks-action/blob/v3.0.0/README.md>; bản mặc định 8.24.3 và dòng log `gitleaks version: ...` ở `src/index.js` của thẻ v3.0.0; khi có rò rỉ, gitleaks thoát 2 (`--exit-code=2` trong `src/gitleaks.js`) và action gọi `process.exit(1)`. Bản phát hành 8.30.1 có file `gitleaks_8.30.1_linux_x64.tar.gz` mà action tải: <https://github.com/gitleaks/gitleaks/releases/tag/v8.30.1>.
- Thẻ `v5` và `v5.1.0` của `nrwl/nx-set-shas` cùng trỏ tới commit `e602fada7ad5987b0f7b1905e7a99ea1c661514c` (`gh api repos/nrwl/nx-set-shas/commits/v5.1.0`); thẻ `v3` và `v3.0.0` của `gitleaks/gitleaks-action` cùng trỏ tới `e0c47f4f8be36e29cdc102c57e68cb5cbf0e8d1e`. Trên pull request, action lấy gốc so sánh bằng `git merge-base origin/<nhánh đích> HEAD` (`nx-set-shas.ts` của thẻ v5.1.0).

## Docs touched

- `docs/architecture/09-decisions/0009-monorepo-tooling-nx.md`: mới; cột Linux của bảng năm tiêu chí và hai hệ quả về CI được thêm ở commit ghi bằng chứng.
- `docs/architecture/09-decisions/0017-java-25-spring-boot-4-maven.md`: mới.
- `docs/architecture/09-decisions/README.md`: sinh lại bằng `pnpm docs:gen`.
- `docs/how-to/run-checks.md`: bảng "Mỗi bước kiểm gì" ghi hai nhánh của bước Nx, `MAVEN_HOME`, và bước Spotless mới (thêm khi tự soát, sau commit ghi bằng chứng).
- `changes/stage-0/units/07-java-nx-trial.md`: mới, bản ghi này.

## Self-check questions

1. Bạn sửa một dòng trong `libs/java/build-smoke/src/main/java/.../BuildInfo.java` rồi mở pull request. Kể từng bước CI làm để quyết định chạy test nào: `NX_BASE` đến từ đâu, Nx biết file đó thuộc dự án nào, và vì sao một thay đổi chỉ trong `docs/` làm dự án gốc `wallet-platform` "bị ảnh hưởng" mà vẫn không task Maven nào chạy.
2. Lần chạy thứ hai của `nx run dev.walletplatform:build-smoke:test` lấy kết quả từ cache. Cache đó dựa vào gì để biết kết quả cũ còn dùng được? Nêu một thay đổi làm cache trượt và một thay đổi không làm cache trượt. Vì sao `platform-parent:install` lần nào cũng chạy lại?
3. POM cha giải quyết việc gì mà mỗi service tự khai trong POM của mình thì không giải quyết được? Nếu một máy có Java 21 chạy `mvn verify`, build dừng ở đâu và vì luật nào? Vì sao `pom.xml` gốc cũng kế thừa POM cha?
4. Tài liệu Nx ghi `@nx/maven` là thử nghiệm, và lần chạy thử đã gặp một lỗi trên Windows. Vì sao repo vẫn chấp nhận nó? Nêu một thay đổi của plugin sẽ làm CI vẫn xanh nhưng không còn chạy test Java nào, và đường lui nếu plugin hỏng hẳn.

## Owner result

Chưa có.

## Review hours

Chưa có.
