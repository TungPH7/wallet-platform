---
title: "Đơn vị 06b: cổng độ phủ, kiểm giá trị viết cứng, sổ cái chạy trong lát"
---

## Unit

- Số và tên: 06b, cổng độ phủ, kiểm giá trị viết cứng, sổ cái chạy trong lát.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 6b.
- Nhánh: `stage-1/06b-quality-gates-and-ledger-container`, tạo từ `main` ở commit `546eda4` (merge của pull request #25).
- Commit:
  - `build: add coverage and hard-coded value gates, run the ledger in the slice`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 06b`: liên kết pull request.
  - `fix: refuse an old coverage result and stop rerunning the tests`: vòng sửa sau soát.
  - `docs: explain how to run the coverage step by hand`: ba điểm nhỏ của lần soát lại, chỉ sửa tài liệu.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/26>. Kết quả CI của commit cuối xem ở pull request #26.

## What changed and why

- **`check.sh` có hai bước mới.** "coverage: java" hỏng khi test chạy qua quá ít mã của một module Java. "source: no hard-coded tenant or image" hỏng khi mã ghi thẳng tenant, người dùng mẫu hay image container.
- **`bash scripts/slice.sh up --all`** dựng `wallet-ledger` rồi chạy nó trong container cùng hạ tầng. `up` như cũ chỉ bật hạ tầng.

Lý do chọn công cụ và ngưỡng: [0028](../../../docs/architecture/09-decisions/0028-test-coverage-gate.md). Cách dùng: [Chạy kiểm tra](../../../docs/how-to/run-checks.md), [Chạy lát trên máy](../../../docs/how-to/run-the-slice.md).

### Chủ dự án nên xem trước

1. **Ngưỡng 85% dòng, 80% nhánh cho mỗi module** (0028) là lựa chọn của người viết. Cùng ngưỡng sẽ áp cho TypeScript ở Task 13.
2. **Container của sổ cái giữ cả mật khẩu của chủ database**, vì Flyway chạy trong service. Chạy không phải root không thay đổi điều đó.
3. **`nx.json` có cách tránh một lỗi còn mở của Nx** ([0009](../../../docs/architecture/09-decisions/0009-monorepo-tooling-nx.md)). Không có nó, `check.sh` trên máy có lúc hỏng mãi cho tới khi xoá cache.

### Lựa chọn khi làm

- **Agent JaCoCo gắn thẳng vào `argLine`.** Cách thường dùng, `prepare-agent`, không ghi được số đo khi Nx chạy, và khi đó `jacoco:check` vẫn thoát 0. Bước độ phủ vì vậy đòi lần chạy test gần nhất phải ghi số đo trước khi so ngưỡng.
- **`check-nx-projects.sh` đòi target `coverage`** ở mọi module có `src/main`, để service mới không lọt khỏi cổng.
- **`check-no-hardcoded-values.sh` thoát 2 khi không có gì để so**: thiếu file, file sai khuôn, không có mã để quét.
- **Luật an toàn công khai giữ nguyên** (0026): Dockerfile không cần đường dẫn home nào.
- **`JAVA_BASE_IMAGE`** là image chính thức của Amazon Corretto, cùng bản Java với `mise.toml`, loại headless. Digest tìm bằng lệnh ghi đầu `deploy/versions.env`. Nguồn: <https://hub.docker.com/_/amazoncorretto>, đọc ngày 2026-12-26.
- **Sổ cái không mở cổng ra máy.** Chưa có gì ngoài lát cần gọi nó.
- **Mục của `services.yaml` trùng tên thư mục trong `services/`**, nên `slice.sh` không cần danh sách riêng. Mục không dựng được thì `up --all` dừng.

## Evidence

### Test hỏng trước

- `check-no-hardcoded-values.test.sh` viết trước script: 132 phép so hỏng, script chưa có (mã thoát 127).
- `slice.test.sh` với các trường hợp của `up --all`: 11 phép so hỏng trước khi sửa `slice.sh`.
- Bước độ phủ, lần đầu có số đo, hỏng vì mã có sẵn. Đơn vị này thêm `YamlNodeTest`, không hạ ngưỡng:

```text
Rule violated for bundle platform-support: branches covered ratio is 0.71, but expected minimum is 0.80
```

### Độ phủ từng module

| Module | Dòng | Nhánh |
| --- | --- | --- |
| `wallet-ledger` | 115/119 (96,6%) | 26/26 |
| `platform-support` | 57/57 (trước: 53/57) | 28/28 (trước: 20/28) |

`libs/java/test-support` chỉ chứa hàm cho test nên không có cổng. `contracts-events` chỉ có mã sinh, không có `src/main`.

### Bước độ phủ không báo đạt khi thiếu số đo

| Việc làm | Kết quả |
| --- | --- |
| Chạy lại, test lấy từ cache | Đạt, có số đo |
| Xoá `jacoco.exec`, chạy lại target `coverage` | Nx trả file từ cache, đạt |
| Số đo cũ, thiếu số đo, module không có test | Thoát 1, xem [vòng sửa sau soát](#vòng-sửa-sau-soát) |
| Đổi tên target `coverage` của một module | `check-nx-projects.sh` thoát 1, nêu tên module |

### Proof IT-01

Mỗi lần: sửa một chỗ trên nhánh thử ở máy, chạy `bash scripts/check.sh`, rồi trả lại như cũ. Nhánh thử không được đẩy và đã xoá.

Thêm vào `wallet-ledger` một lớp không có test, thoát 1:

```text
== coverage: java
[WARNING] Rule violated for bundle wallet-ledger: lines covered ratio is 0.75, but expected minimum is 0.85
```

Thêm `static final String TRIAL = "alpha";` vào `LedgerApplication.java`, thoát 1:

```text
== source: no hard-coded tenant or image
A tenant or sample user in production code; read it from the tenants file or the sample data file:
services/wallet-ledger/src/main/java/dev/walletplatform/ledger/LedgerApplication.java:11:  static final String TRIAL = "alpha";
```

Đổi `"alpha"` thành `"alphabet"`, cả `check.sh` thoát 0:

```text
== source: no hard-coded tenant or image
check-no-hardcoded-values: ok, 16 values and 6 images not found in the code
```

Thêm `static final String TRIAL = "postgres:18.7";` vào `HealthEndpointsTest`, thoát 1:

```text
== source: no hard-coded tenant or image
A container image named in the code; read it from deploy/versions.env:
services/wallet-ledger/src/test/java/dev/walletplatform/ledger/health/HealthEndpointsTest.java:16:  static final String TRIAL = "postgres:18.7";
```

Kết quả: đạt

### Sổ cái chạy trong lát

`bash scripts/slice.sh up --all && bash scripts/slice.sh status` trên lát mới: thoát 0, cả năm container `healthy`. Số dư hỏi bằng `psql` trong container PostgreSQL:

```text
 tenant_id |       type        | wallet_number | balance
-----------+-------------------+---------------+----------
 alpha     | SYSTEM_TEST_FUNDS |               | -1200000
 alpha     | USER_WALLET       | 0000000001    |  1000000
 alpha     | USER_WALLET       | 0000000002    |   200000
```

- Bộ nhớ của container `wallet-ledger` khi vừa khoẻ, chưa có tải: 192,6 MiB, giới hạn 512 MiB.
- Tiến trình chạy bằng uid 10001, không ghi được vào thư mục ứng dụng.
- Tìm chín tên và giá trị bí mật trong cấu hình và lịch sử của image: không thấy.
- Đổi số ví trong dữ liệu mẫu rồi `up --all` trên lát cũ: thoát 1, nêu `wallet-ledger exited`; log nói `Sample data is on, but the database has no wallet 0000000002`.

### Lỗi của Nx gặp khi làm

Lần chạy `check.sh` đầy đủ đầu tiên hỏng ở `test-support:package`, và mọi lần chạy Nx sau đó cũng hỏng. Cùng trạng thái thư mục build, chỉ đổi `nx.json`:

```text
$ mise exec -- pnpm nx run dev.walletplatform:test-support:package --excludeTaskDependencies --skip-nx-cache
nx.json cũ:  thoát 1, You have to use a classifier to attach supplemental artifacts to the project instead of replacing them
nx.json mới: thoát 0
```

Sau khi sửa, ba vòng `mvn package`, `nx run-many -t test`, `nx run-many -t coverage` đều thoát 0. Cách khởi đầu lỗi nằm ở [vòng sửa sau soát](#vòng-sửa-sau-soát). Cách tránh đầu tiên, đặt trong POM cha, đã bỏ vì làm hỏng `mvn package` gọi thẳng.

### Toàn bộ kiểm tra

`bash scripts/check.sh` thoát 0. Hai bước cuối:

```text
== coverage: java
== source: no hard-coded tenant or image
check-no-hardcoded-values: ok, 16 values and 6 images not found in the code
== all checks passed
```

### Chưa chạy, chưa xác nhận

- POM cha đổi cũng chạm tới `spikes/pact-protobuf`, chỉ được kiểm bằng job CI `pact-protobuf-spike`.
- Ngưỡng cho TypeScript chưa có mã để áp; Task 13 dựng nó.
- Khi một module dưới ngưỡng, Nx có thể kể thêm module khác vào danh sách hỏng (lần thử trên kể cả `platform-support`, vốn đạt). Dòng `Rule violated` nêu đúng module.

### Vòng sửa sau soát

Vòng soát độc lập kết luận: chưa đạt ở điều "thiếu số đo thì phải hỏng", chất lượng cần sửa (2 lỗi quan trọng, 4 lỗi nhỏ).

| Phát hiện | Sửa |
| --- | --- |
| Cổng độ phủ đạt nhờ `jacoco.exec` của lần chạy trước | Target `test` thay file cũ bằng file rỗng trước khi chạy test; bước độ phủ từ chối file rỗng |
| "Test chỉ chạy một lần" sai trên CI và trên bản sao mới | Bước độ phủ gọi Nx với `--excludeTaskDependencies`; 0028 cân lại các phương án |
| `"\ngamma"` lọt khỏi bước giá trị viết cứng | Mã thoát như `\n`, `\t`, `\u000a` được tính là ranh giới của từ |
| Bước khôi phục lỗi của Nx không ghi là đã thử hay chưa | Đã thử, đạt; ghi cách khởi đầu lỗi |
| `slice.test.sh` không thấy khi `slice.sh` mất `package` hoặc `--also-make` | Test đòi cả hai |
| Thừa dấu cách ở trang quyết định 0026 | Bỏ |

**Số đo cũ.** `platform-support` tự đặt `argLine` là `-Xmx256m`, nên agent không chạy; `jacoco.exec` của lần trước còn trên đĩa; không `mvn clean`:

```text
$ mise exec -- pnpm nx run dev.walletplatform:platform-support:coverage
trước khi sửa: thoát 0, All coverage checks have been met
sau khi sửa:   thoát 1, platform-support: the last test run recorded no coverage (target/jacoco.exec is empty or missing). Either no test ran, or the module sets its own Surefire argLine without the JaCoCo agent of platform-parent.
```

Các trường hợp khác, sau khi sửa:

| Trường hợp | Thoát |
| --- | --- |
| Mất agent, chạy lại, test lấy từ cache | 1 |
| Trả agent về, test lấy từ cache | 0 |
| Mất agent lần nữa, test lấy từ cache trong khi trên đĩa là số đo tốt | 1 |
| Xoá `jacoco.exec`, chỉ chạy target `coverage` | 1 |
| Module không có test | 1 |

Cách sửa đầu tiên chỉ xoá file cũ. Nó để lọt trường hợp thứ ba: Nx không xoá đầu ra mà lần chạy trong cache không có.

**Test chạy lại.** So khoá cache của từng task giữa hai lần chạy trên bản sao mới. Task đầu tiên lệch khoá là `test-support:compile`; trong các đầu vào của nó chỉ nhóm chứa `target/nx-build-state.json` đổi, và trong nhóm đó không file mã nguồn nào đổi. Mọi pha Maven vừa đọc vừa ghi file này: sau `test-compile` nó mang đường dẫn thư viện của test, sau `package` nó mang tên jar. Bỏ nó khỏi đầu vào thì Nx không còn thấy một file mà goal có đọc, nên nguyên nhân được giữ và bước độ phủ được sửa. Trên bản sao mới, kho Maven trống:

```text
nx run-many -t test                                  thoát 0, Cache: 0/111 hit
nx run-many -t coverage --excludeTaskDependencies    thoát 0, chạy 2 task coverage, không chạy test
nx run-many -t coverage                              thoát 0, Cache: 26/83 hit, chạy lại 3 module test
```

Cờ `--excludeTaskDependencies` chỉ dành cho `check.sh`, ngay sau bước `nx`. Chạy bằng tay thì bỏ cờ, để test chạy trước.

`nx affected` với bảy file thử: module nào được chọn cho `coverage` thì cũng được chọn cho `test`, nên bước `nx` đứng trước luôn có số đo của nó.

**Mã thoát trong chuỗi.** Năm trường hợp mới hỏng trước khi sửa, đạt sau khi sửa. `"dir\\ngamma"` (dấu gạch ngược thật, rồi từ `ngamma`) vẫn được cho qua.

**`slice.test.sh`.** Đổi `package` thành `validate`: `the build lacks package`. Bỏ `--also-make`: `the build lacks --also-make`. Cả hai lần test thoát 1; đã trả `slice.sh` về như cũ.

**Lỗi của Nx, trên bản sao của `main` ở `546eda4`:**

```text
nx run dev.walletplatform:test-support:package                                              thoát 0
nx run dev.walletplatform:test-support:package --excludeTaskDependencies --skip-nx-cache    thoát 1, You have to use a classifier ...
mvn -q clean; nx reset; nx run-many -t test                                                 thoát 0
```

Vậy `main` đã có lỗi này trước đơn vị 06b.

## Docs touched

- `docs/architecture/09-decisions/0028-test-coverage-gate.md`: trang mới.
- `docs/architecture/09-decisions/0026-public-safety-check.md`: kết quả của việc để lại tới Dockerfile đầu tiên.
- `docs/architecture/09-decisions/0009-monorepo-tooling-nx.md`: lỗi của target `package` và cách tránh.
- `docs/how-to/run-checks.md`, `docs/how-to/run-the-slice.md`, `docs/how-to/work-with-the-agent.md`, `services/wallet-ledger/README.md`.
- `CLAUDE.md`: lệnh và bản đồ thư mục.

## Self-check questions

1. `jacoco:check` thoát 0 khi thiếu file số đo. Vì sao điều đó nguy hiểm hơn là hỏng, và ở đây cái gì chặn nó?
2. Độ phủ 100% nói gì và không nói gì về chất lượng của test?
3. Vì sao target `coverage` không được cache, còn `test` thì được?
4. Chạy `up` rồi `up --all` trên một lát mới thì có dữ liệu mẫu. Trường hợp nào `up --all` hỏng vì dữ liệu mẫu, và vì sao service chọn dừng thay vì tự nạp?
5. Container chạy bằng một uid không có tài khoản. Nó chặn được gì, và không chặn được gì khi tiến trình giữ mật khẩu của chủ database?

## Owner result

Chưa có.

## Review hours

Chưa có.
