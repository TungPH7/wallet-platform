---
title: "Đơn vị 06a: khung, lược đồ và dữ liệu mẫu của sổ cái"
---

## Unit

- Số và tên: 06a, khung, lược đồ và dữ liệu mẫu của sổ cái.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 6a.
- Nhánh: `stage-1/06a-ledger-schema`, tạo từ `main` ở commit `3980909` (merge của pull request #24).
- Commit:
  - `feat: add wallet-ledger service with append-only ledger schema`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 06a`: liên kết pull request.
  - `fix: refuse repeated tenants and cover the ledger rights`: vòng sửa sau soát.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/25>. Kết quả CI của commit cuối xem ở pull request #25.

## What changed and why

Service Java đầu tiên, `wallet-ledger`, khởi động được, tự tạo bảng của sổ cái, mở hai ví mẫu bằng bút toán kép, và trả lời hai điểm kiểm khoẻ. Task 6b đưa nó vào lát, Task 7 thêm mã ghi bút toán.

Đi kèm: hai thư viện Java `platform-support` (đọc file tenant) và `test-support` (image cho test), script `02-ledger.sh` tạo database `ledger` cùng hai role, và hai mật khẩu mới trong `ensure_secrets`. Module tạm `build-smoke` đã xoá.

Giải thích: [PostgreSQL](../../../docs/topics/data/postgresql.md), [Java và Spring Boot](../../../docs/topics/backend-java/java-spring-boot.md), [Integration test](../../../docs/topics/testing/integration-testing.md). Cách chạy: [README của service](../../../services/wallet-ledger/README.md).

### Chủ dự án nên xem trước

1. **Dữ liệu mẫu chỉ nạp được khi cơ sở dữ liệu được tạo.** Bật cờ muộn thì ứng dụng dừng và nói cách tạo lại. Đổi số dư mở đầu trong `sample-data.yaml` sau khi đã nạp thì không có tác dụng và không có cảnh báo nào.
2. **Migration dữ liệu mẫu có trong mọi môi trường**, kể cả nơi tắt dữ liệu mẫu; ở đó nó không làm gì. Lý do ở mục dưới.
3. **Trigger không chặn được người cố ý.** Chủ của bảng tắt được trigger. Nó chặn lỗi vô ý, ví dụ một migration viết nhầm `UPDATE`. Tiến trình của service giữ cả mật khẩu của chủ bảng, vì Flyway chạy trong đó: ai chiếm được tiến trình thì vượt được cả hai lớp chặn. Trang PostgreSQL nói rõ giới hạn này.

### Kết quả tra cứu và cách đã chọn

- **Phiên bản thư viện: không thêm dòng nào vào POM cha.** Flyway 12.11.0, driver PostgreSQL 42.7.14, Testcontainers 2.0.5, SnakeYAML 2.7 đều do Spring Boot 4.2.0 quản lý, và POM cha đã ghim Spring Boot. Ghi thêm số là tạo nguồn thứ hai.
- **Flyway chạy được migration viết bằng Java**, là một bean cài `JavaMigration`. Số và mô tả lấy từ tên lớp (`V3__sample_data`).
- **Cờ tắt sau khi đã chạy.** Flyway bỏ qua khi migration thiếu là số cao nhất, và báo lỗi khi đã có số cao hơn. Task sau sẽ thêm số cao hơn, nên chọn cách "luôn nạp, tự không làm gì khi cờ tắt" của kế hoạch.
- **Cờ bật sau.** Với cách trên, Flyway lặng lẽ không làm gì, vì migration 3 đã được ghi là chạy xong. Ứng dụng tự kiểm lúc khởi động. Kế hoạch viết phép kiểm là "lịch sử không có migration dữ liệu mẫu", nhưng ở đây lịch sử luôn có nó. Phép kiểm vì vậy tìm ví của từng người dùng mẫu, nên bắt được cả việc thêm tenant hay thêm người dùng về sau.
- **Sửa file dữ liệu mẫu.** Migration Java không có checksum, Flyway không chạy lại.
- **Hai tài khoản cơ sở dữ liệu.** Đặt `spring.flyway.user` và `spring.flyway.password` là đủ. `@ServiceConnection` của Spring Boot đưa cùng một tài khoản cho cả hai, nên test không dùng nó.
- **Ryuk của Testcontainers cho Java** có nhãn ghi sẵn trong thư viện (`0.14.0`), không kèm digest. `PinnedCleanupImage` thay nó bằng `RYUK_IMAGE`, qua điểm mở rộng có tài liệu của Testcontainers. Không chép tên image ra nơi thứ hai.

Nguồn và ngày đọc nằm ở cuối ba trang kiến thức.

### Lựa chọn khi làm

- **Khoá ngoại gồm `tenant_id`**, nên bút toán không trỏ sang tenant khác được. Vì vậy `account` và `ledger_transaction` có thêm khoá duy nhất `(tenant_id, id)`.
- **Mỗi tenant có nhiều nhất một `SYSTEM_TEST_FUNDS`**, và chỉ loại đó có `allow_negative` (0025 điểm 2); cơ sở dữ liệu giữ cả hai luật.
- **Trigger chặn cả `TRUNCATE`**, vì lệnh này xoá hàng mà không qua trigger `DELETE`.
- **Đơn vị tiền** nằm ở `walletplatform.currency`, vì `sample-data.yaml` không có trường đó.
- **Ví có số dư mở đầu bằng 0** thì không có giao dịch `OPENING`: lược đồ của file cho phép 0, còn bút toán phải lớn hơn 0.
- **Giới hạn chờ kết nối 3 giây.** Mặc định 30 giây làm `readiness` treo khi PostgreSQL dừng.
- **`YamlNode`** là lớp chung để `TenantDirectory` và dữ liệu mẫu báo lỗi cùng một kiểu: file, rồi trường.

### Test thêm ngoài kế hoạch

- `rowsOfTwoTenantsCannotBeLinked`, `everyTableHasTenant`.
- `sampleDataStaysOnceWhenTheFlagIsSwitchedOffAndOn`, `tenantAddedAfterTheMigrationIsReported`, `failureLeavesNoPartOfTheSampleData`, `walletWithoutOpeningBalanceHasNoTransaction`, `wrongSettingsStopTheStart`.
- `everyFieldIsRequired`, `rejectsAFileOfAnotherShape`, `rejectsTwoTenantsWithOneIdHostOrIssuer`, `byIssuerComparesTheWholeValue`.
- `cleanupContainerRunsThePinnedImage`, `unknownRepositoryFileIsNamed`.

## Evidence

### Test hỏng trước

`secrets.test.sh` trước khi thêm hai tên:

```text
FAIL SECRET_NAMES: declares LEDGER_DB_MIGRATION_PASSWORD
FAIL SECRET_NAMES: declares LEDGER_DB_APP_PASSWORD
secrets.test.sh: 2 failed
```

Test Java chạy khi ứng dụng khởi động được nhưng chưa có migration nào:

```text
Tests run: 10, Failures: 2, Errors: 7 -- in dev.walletplatform.ledger.schema.LedgerSchemaTest
Tests run: 8, Failures: 3, Errors: 5 -- in dev.walletplatform.ledger.schema.SampleDataTest
```

`HealthEndpointsTest` và `everyTableHasTenant` đã qua ở bước này: test thứ nhất không cần bảng, test thứ hai không có bảng nào để kiểm.

### Flyway khi danh sách migration đổi

Một test tạm (đã xoá) gọi Flyway trên PostgreSQL thật:

```text
A1 history 2,3: ok, executed 2
A2 migration 3 (highest) no longer registered: ok, executed 0
A3 migration 3 no longer registered, new migration 4: Validate failed: Detected applied migration not resolved locally: 3.
B1 history 2,4: ok, executed 2
B2 migration 3 registered afterwards: Validate failed: Detected resolved migration not applied to database: 3.
C1 no checksum: ok, executed 1
C2 the same migration again, input changed: ok, executed 0
```

### Test bắt được lỗi

Phá từng chỗ, chạy lại, rồi trả về như cũ:

| Phá | Test hỏng |
| --- | --- |
| Cấp `UPDATE`, `DELETE`, `TRUNCATE` cho `ledger_app` | `ledgerEntryCannotBeUpdatedOrDeleted_IT18` |
| Trigger của `ledger_entry` chỉ còn chặn `TRUNCATE` | `ledgerTriggersRejectChangesForMigrationAccount_IT18` |
| Bỏ phép kiểm dữ liệu mẫu lúc khởi động | `sampleDataFlagChangeOnExistingDatabase`, `tenantAddedAfterTheMigrationIsReported` |
| Bỏ `db` khỏi nhóm `readiness` | `healthEndpointsReportReadiness` |

### Test sau khi xong

```text
$ mise exec -- mvn -pl services/wallet-ledger,libs/java/platform-support,libs/java/test-support -am verify
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.testsupport.ContainerImagesTest
Tests run: 13, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.support.tenants.TenantDirectoryTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.health.HealthEndpointsTest
Tests run: 10, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.schema.LedgerSchemaTest
Tests run: 8, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.schema.SampleDataTest
BUILD SUCCESS
```

### Role và database trên lát

```text
$ bash scripts/slice.sh down --volumes && bash scripts/slice.sh up
(thoát 0 cả hai lệnh)
$ docker exec -u postgres wallet-platform-postgres-1 psql -c "SELECT rolname, rolsuper, rolcreatedb, rolcreaterole FROM pg_roles WHERE rolname !~ '^pg_' ORDER BY 1" -c "SELECT datname, pg_get_userbyid(datdba) AS owner, datacl FROM pg_database WHERE NOT datistemplate ORDER BY 1"
     rolname      | rolsuper | rolcreatedb | rolcreaterole
------------------+----------+-------------+---------------
 keycloak         | f        | f           | f
 ledger_app       | f        | f           | f
 ledger_migration | f        | f           | f
 postgres         | t        | t           | t

 datname  |      owner       |                                datacl
----------+------------------+-----------------------------------------------------------------------
 keycloak | keycloak         | {keycloak=CTc/keycloak}
 ledger   | ledger_migration | {ledger_migration=CTc/ledger_migration,ledger_app=c/ledger_migration}
 postgres | postgres         |
```

### Service chạy trên lát

Jar chạy bằng lệnh trong README của service, nạp `deploy/tenants/sample-data.yaml`:

```text
/actuator/health/liveness   {"status":"UP"} 200
/actuator/health/readiness  {"status":"UP"} 200
/actuator/env               404

 tenant_id |       type        | wallet_number | balance
-----------+-------------------+---------------+----------
 alpha     | SYSTEM_TEST_FUNDS |               | -1200000
 alpha     | USER_WALLET       | 0000000001    |  1000000
 alpha     | USER_WALLET       | 0000000002    |   200000

 version |    description     | type |   installed_by   | success
---------+--------------------+------+------------------+---------
 1       | ledger schema      | SQL  | ledger_migration | t
 2       | append only guards | SQL  | ledger_migration | t
 3       | sample data        | JDBC | ledger_migration | t
```

### Project của Nx

```text
$ mise exec -- pnpm nx show projects --json
["dev.walletplatform:contracts-events","dev.walletplatform:platform-support","dev.walletplatform:platform-parent","@wallet-platform/contracts-events","dev.walletplatform:test-support","dev.walletplatform:wallet-ledger","@wallet-platform/test-support","docs-tools","docs-site","@wallet-platform/deploy","dev.walletplatform:wallet-platform"]
$ bash scripts/check-nx-projects.sh
check-nx-projects: ok, 20 project targets present (6 Maven modules)
```

Sửa file ngoài thư mục project cũng chọn đúng project (`nx show projects --affected --files=<file>`): `deploy/versions.env` chọn cả ba project Java mới, `deploy/postgres/init/02-ledger.sh` chọn `wallet-ledger`.

### Toàn bộ kiểm tra

`bash scripts/check.sh` thoát 0. Các bước đã qua:

```text
== tools: mise install --locked
== dependencies: pnpm install --frozen-lockfile
== public safety: self-test
== public safety: tracked files
== markdown lint
== contracts: buf lint
== contracts: buf breaking
== contracts: oasdiff breaking
== nx: every package script and Maven module is an Nx target
== nx: lint, typecheck, test (all projects)
== java: format check (spotless)
== docs: generated files, manifest and links
== c4: diagrams match the Structurizr model
== docs site: build
== shell: shellcheck
== shell: tests
== all checks passed
```

### Chưa chạy, chưa xác nhận

- PostgreSQL treo mà không đóng kết nối (khác với bị dừng): không có test. Người soát đã thử bằng cách tạm ngưng container: `readiness` trả 503 sau 5,0 giây. Task 8 thêm giới hạn cho câu lệnh.
- Hai giao dịch song song commit ngược thứ tự `seq` của outbox: suy từ cách cột identity gán số, chưa dựng lại bằng test. Task 10 cần xử lý.

### Vòng sửa sau soát

Vòng soát độc lập kết luận: đúng yêu cầu, chất lượng cần sửa (2 lỗi quan trọng, 6 lỗi nhỏ).

| Phát hiện | Sửa |
| --- | --- |
| Trang PostgreSQL nói ứng dụng bị chiếm vẫn không tắt được trigger. Sai: tiến trình giữ cả mật khẩu `ledger_migration` | Giới hạn câu đó ở kết nối của `ledger_app`, nêu điểm yếu và cách bỏ nó. Không đổi mã |
| `cleanupContainerRunsThePinnedImage` vẫn qua khi mất dòng đăng ký trong `META-INF/services` | Test đi qua `ImageNameSubstitutor.instance()` |
| Hai tenant trùng `id` được nhận | `TenantDirectory` từ chối |
| Tenant lặp trong file dữ liệu mẫu bị bỏ qua, không báo | `SampleData` từ chối file |
| Ba luật không có test nào canh | `applicationAccountHasOnlyTheRightsItNeeds`, `everyMissingWalletOfATenantIsReported`, thêm `account_balance` vào `rowsOfTwoTenantsCannotBeLinked` |
| Tài liệu thiếu hai trường hợp | Bỏ người dùng khỏi file mẫu (test `walletOfAUserRemovedFromTheFileStays`); `ALTER TABLE` viết lại bảng không chạy trigger (người soát đã chạy) |

Số dư mở đầu vượt giới hạn của ví vẫn được nạp; Task 7 xử lý, cùng `Money.MAX_AMOUNT`.

Test trước khi sửa mã, chạy bằng lệnh `verify` ở trên:

```text
SampleDataTest.tenantRepeatedInTheFileIsRefused:170
TenantDirectoryTest.rejectsTwoTenantsWithOneIdHostOrIssuer:105
```

Sau khi sửa:

```text
Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.testsupport.ContainerImagesTest
Tests run: 13, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.support.tenants.TenantDirectoryTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.health.HealthEndpointsTest
Tests run: 11, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.schema.LedgerSchemaTest
Tests run: 11, Failures: 0, Errors: 0, Skipped: 0 -- in dev.walletplatform.ledger.schema.SampleDataTest
BUILD SUCCESS
```

Phá từng chỗ rồi trả về như cũ:

| Phá | Test hỏng |
| --- | --- |
| Để trống file đăng ký trong `META-INF/services` | `cleanupContainerRunsThePinnedImage` (nhận `testcontainers/ryuk:some-version`, không có digest) |
| Bỏ khoá ngoại của `account_balance` | `rowsOfTwoTenantsCannotBeLinked` |
| Cấp `DELETE`, `UPDATE` trên `account`, `account_balance`, `outbox_event` cho `ledger_app` | `applicationAccountHasOnlyTheRightsItNeeds` |
| `SampleDataCheck` chỉ xem ví đầu tiên, rồi chỉ xem ví cuối cùng của tenant | `everyMissingWalletOfATenantIsReported`, cả hai lần |

`bash scripts/check.sh` thoát 0 sau khi sửa.

## Docs touched

- `services/wallet-ledger/README.md`: trang mới.
- `docs/topics/data/postgresql.md`, `docs/topics/backend-java/java-spring-boot.md`, `docs/topics/testing/integration-testing.md`: viết nội dung, `build_status: in-progress`.
- `docs/how-to/run-the-slice.md`: cơ sở dữ liệu của sổ cái, dữ liệu mẫu.
- `docs/how-to/run-checks.md`: danh sách project Maven, test bật PostgreSQL.
- `docs/features/wallet-ledger/feature.yaml`: `status: in-progress`; `docs/STATUS.md` sinh lại.
- `CLAUDE.md`: bản đồ thư mục.

## Self-check questions

1. Có hai lớp chặn sửa bút toán. Nêu một lỗi mà lớp quyền bỏ lọt và lớp trigger bắt được.
2. Vì sao mỗi số dư mở đầu là một giao dịch có hai bút toán, thay vì ghi thẳng con số vào ví?
3. Có người đề xuất chỉ đăng ký migration dữ liệu mẫu khi cờ bật. Điều gì hỏng, và hỏng lúc nào?
4. Khoá chống trùng gồm tenant, người gọi và khoá. Bỏ `tenant_id` khỏi khoá đó thì điều gì xảy ra?
5. PostgreSQL dừng. Kubernetes nên làm gì với pod của sổ cái, và hai điểm kiểm khoẻ nói điều đó bằng cách nào?

## Owner result

Chưa có.

## Review hours

Chưa có.
