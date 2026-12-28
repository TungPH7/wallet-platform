---
title: "Đơn vị 15: contract test cho sự kiện chuyển tiền"
---

## Unit

- Số và tên: 15, contract test cho sự kiện chuyển tiền.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 15.
- Nhánh: `stage-1/15-event-contract-test`, tạo từ `main` ở commit `5756ffa` (merge của pull request #36).
- Commit:
  - `test: add message contract test for transfer events`: toàn bộ thay đổi và bản ghi này.
  - `build: declare that the ledger depends on the notification contract`: phụ thuộc giữa hai project trong Nx.
  - `docs: record the pull request of stage 1 unit 15`: liên kết pull request và kết quả CI.
  - `fix: fail when the consumer contract would not be regenerated`: vòng sửa 1, xem mục [Vòng sửa 1](#vòng-sửa-1).
  - `ci: restore an older pact plugin cache when the exact key misses`: xem mục [Cache plugin của Pact trên CI](#cache-plugin-của-pact-trên-ci).
  - `docs: correct the log lines of a failed pact plugin download`: vòng sửa 2, cùng mục.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/37>. Kết quả CI của commit cuối xem ở pull request #37.

Pull request thử của IT-21: <https://github.com/TungPH7/wallet-platform/pull/38>, đã đóng, không merge; nhánh thử đã xoá.

## What changed and why

`check.sh` và CI nay kiểm rằng sự kiện mà sổ cái tạo ra có đủ những gì service thông báo đọc. Trước đây một mapper quên gán `recipient_subject` vẫn qua `buf breaking`, vì file `.proto` không đổi.

- **Bên nghe viết hợp đồng.** Target `pact-generate` của `notification` chạy test trong `test/contract/` và ghi file hợp đồng vào `pacts/`.
- **Bên phát được kiểm với hợp đồng.** Target `pact-verify` của `wallet-ledger` lấy message từ `TransferCompletedMapper` thật.
- **Bước mới của `check.sh`** đứng sau các bước hợp đồng và trước test của các service, nên lỗi được báo bằng tên trường.
- **Đã gỡ** mã thử `spikes/pact-protobuf/` và job CI `pact-protobuf-spike`.

Cách hoạt động ở trang [Contract test](../../../docs/topics/testing/contract-testing.md).

### Chủ dự án nên xem trước

1. **`@nx/maven` bỏ qua profile của Maven mà không báo.** Lần chạy đầu của `pact-verify` xanh, nhưng nó đã chạy 315 test thường và không chạy test hợp đồng. Target này nay gọi thẳng `mvn`. Ai thêm target cần profile cũng phải làm như vậy ([0009](../../../docs/architecture/09-decisions/0009-monorepo-tooling-nx.md)).
2. **Hợp đồng nêu dạng của `currency` và `from_wallet_number`**, không chỉ đòi khác rỗng. Service thông báo trả hai giá trị này cho ứng dụng ví, và API của nó đã hứa đúng hai dạng đó.
3. **Bước mới chạy cả test của ba thư viện Java**, vì Nx cài thư viện trước khi dùng. Nó cũng cần Docker, và bước `nx` sau đó có thể chạy lại chính các test này: khoá cache của task Maven chưa ổn định ở lần chạy thứ hai (0009).

### Cơ chế đã dùng

| Phần | Cách làm |
| --- | --- |
| Loại test hợp đồng khỏi `mvn verify` và target `test` | Lớp test mang `@Tag("pact-provider")`; `pom.xml` của `wallet-ledger` đặt `excludedGroups` của Surefire |
| Chỉ chạy test hợp đồng | Profile `pact-provider` đặt `groups`, bỏ `excludedGroups`, và đặt `failIfNoTests` |
| Target của Nx | Khai trong `project.json`, bằng `nx:run-commands`; không dùng cache |
| Thứ tự | `pact-verify` phụ thuộc `process-test-classes` của chính nó và `pact-generate` của `notification` |
| Danh sách project bị ảnh hưởng | `wallet-ledger` khai `implicitDependencies` tới `notification`. Không có nó, Nx vẫn chọn đúng `pact-verify`, nhưng `nx show projects --affected` chỉ kể `notification`. Số task của `test` (103), `package` (105) và `pact-verify` (106) không đổi khi thêm |
| Độ phủ | Profile bỏ agent của JaCoCo, nên không đụng tới `jacoco.exec`. Các lần chạy khác giữ nguyên |
| Mất target | `check-nx-projects.sh` hỏng khi `pact-generate` hoặc `pact-verify` biến mất, và khi `pact-verify` không còn phụ thuộc `pact-generate` (từ vòng sửa 1) |
| `@types/express` | Phụ thuộc lúc phát triển của `notification`: file kiểu của `@pact-foundation/pact` nạp kiểu của `express`, ví dụ `src/dsl/verifier/proxy/messages.d.ts` |

**Hàm thật nhận message ở bên nghe** là `TransferEventsConsumer.handleEvent`. Đây là hàm hẹp nhất nhận sự kiện đã giải mã. Hàm phía trước nó cần phần đầu do schema registry thêm vào, mà Pact không tạo ra; phần đó do `notification-service.spec.ts` kiểm.

**Target `test` của `notification` không chạy test hợp đồng.** Test này cần plugin mà Pact tải từ GitHub, còn target `test` không nên hỏng vì một lần tải. 195 test cũ và độ phủ giữ nguyên.

`TransferCompletedMapper` chỉ dùng được trong gói của nó. Test lấy sự kiện qua lớp `TransferEvents` trong mã test, nên mã chạy thật không đổi.

### Đã tra

Ngày 2026-12-28:

| Điều | Nguồn |
| --- | --- |
| Biểu thức `matching(regex, '…', '…')` | <https://github.com/pact-foundation/pact-plugins/blob/main/docs/matching-rule-definition-expressions.md> |
| Message lồng khai bằng một map các trường | README của <https://github.com/pact-foundation/pact-protobuf-plugin>; `src/protobuf/mod.rs` ở thẻ `v-0.8.1` |
| Trường vắng mặt được so theo giá trị mặc định | `src/matching.rs`, cùng thẻ |
| `groups`, `excludedGroups`, `failIfNoTests` | <https://maven.apache.org/surefire/maven-surefire-plugin/test-mojo.html>, <https://maven.apache.org/surefire/maven-surefire-plugin/examples/junit-platform.html> |
| Profile đổi được thuộc tính và cấu hình plugin | <https://maven.apache.org/guides/introduction/introduction-to-profiles.html> |
| Bộ chạy theo lô không đọc `-P` | Mã nguồn `@nx/maven` 24.1.1, liên kết ở 0009 |
| Task bị ảnh hưởng khi đầu ra của task nó phụ thuộc đổi | <https://nx.dev/docs/features/ci-features/affected> |

## Evidence

Chạy trên Windows với Git Bash. Mỗi bằng chứng thuộc một commit:

| Bằng chứng | Mã đã chạy |
| --- | --- |
| Khi không có file hợp đồng; theo đồ thị của Nx; các lần sửa mapper trên máy | Trước commit `5282eba`; sau đó mapper, hai test hợp đồng và cấu hình Maven không đổi |
| Sửa hợp đồng làm chạy lại bên phát; `check.sh`; CI của pull request #37 | `b9f4518`, có thêm `implicitDependencies` |
| CI của pull request thử #38 | `b9f4518` cộng một thay đổi: mapper không gán `recipient_subject` |

### Khi không có file hợp đồng

```text
$ mise exec -- mvn -q -pl services/wallet-ledger -am verify                     # thoát 0
  số lần TransferCompletedProviderPactTest xuất hiện trong log: 0
$ mvn --activate-profiles pact-provider ... surefire:test@default-test          # thoát 1
  NoPactsFoundException: No Pact files were found to verify
$ mvn --activate-profiles pact-provider ... -Dgroups=none surefire:test@...     # thoát 1
  No tests were executed!
```

### Theo đồ thị của Nx

```text
$ bash scripts/nx-maven.sh affected -t pact-verify --base=origin/main           # thoát 0
> nx run notification:pact-generate
> nx run dev.walletplatform:wallet-ledger:pact-verify
  a completed transfer
    generates a message which
      has a matching body (OK)
      has matching metadata (OK)
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
  số lần target test của wallet-ledger hay notification chạy: 0
```

File hợp đồng sinh lại giống từng byte với lần trước. `target/jacoco.exec` không đổi qua ba lần chạy profile.

### Proof IT-21

Trên máy, mỗi lần sửa `TransferCompletedMapper` một chỗ, chạy `pact-verify`, rồi hoàn nguyên:

| Sửa | Kết quả |
| --- | --- |
| Không gán `recipient_subject` | Hỏng: `$.recipient_subject Expected '' to match '.+'` |
| Không gán `event_id` | Hỏng: `$.event_id Expected '' to match '.+'` |
| Không gán `tenant_id` | Hỏng: `$.tenant_id Expected '' to match '.+'` |
| `amount` âm | Hỏng: `$.amount Expected -150000 to match '^[1-9][0-9]*$'` |
| Không gán số giây của `occurred_at` | Hỏng: `$.occurred_at.seconds Expected 0 to match '^[1-9][0-9]*$'` |
| Không sửa gì | Đạt |

Trên CI, pull request thử #38 chỉ bỏ dòng gán `recipient_subject`. Job `check` hỏng, `gitleaks` đạt: [lần chạy 52338640077](https://github.com/TungPH7/wallet-platform/actions/runs/52338640077).

```text
== contracts: buf lint
== contracts: buf breaking
== contracts: oasdiff breaking
== nx: every package script and Maven module is an Nx target
== contract: provider verifies the consumer pact
✅ > nx run notification:pact-generate
❌ > nx run dev.walletplatform:wallet-ledger:pact-verify
      has a matching body (FAILED)
    1.1) body: $.recipient_subject Expected '' to match '.+'
[ERROR] Tests run: 1, Failures: 1, Errors: 0, Skipped: 0
##[error]Process completed with exit code 1.
```

`check.sh` dừng ở lỗi đầu tiên, nên mọi bước đứng trước bước hợp đồng, kể cả `buf breaking`, đã đạt.

Kết quả: đạt

### Sửa hợp đồng làm chạy lại bên phát

Một commit tạm chỉ sửa test của bên nghe, so với `b9f4518`, không giữ lại:

```text
$ mise exec -- pnpm nx show projects --affected --base=<b9f4518> --head=HEAD
["notification","dev.walletplatform:wallet-ledger"]
$ bash scripts/nx-maven.sh affected -t pact-verify --base=<b9f4518> --head=HEAD   # thoát 0
  notification:pact-generate và dev.walletplatform:wallet-ledger:pact-verify đều chạy
```

### Bản checkout sạch và thứ tự bước

CI là bản checkout sạch. Trên `b9f4518`, `check` và `gitleaks` đều đạt: [lần chạy 52338610278](https://github.com/TungPH7/wallet-platform/actions/runs/52338610278).

```text
== contracts: oasdiff breaking
== nx: every package script and Maven module is an Nx target
== contract: provider verifies the consumer pact
✅ > nx run notification:pact-generate
✅ > nx run dev.walletplatform:wallet-ledger:pact-verify
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
== nx: lint, typecheck, test (affected since 5756ffac3c3f6852e3da207c5aad0c2f12d43b08)
✅ > nx run dev.walletplatform:wallet-ledger:test
✅ > nx run notification:test
== all checks passed
```

Target `test` của hai service không xuất hiện trong bước hợp đồng. Trong bước đó có test của ba thư viện Java (2, 6 và 189 test); bước `nx` lấy lại kết quả của chúng từ cache của Nx, không chạy lại. Bước hợp đồng mất 2 phút 39 giây trên CI.

Hai điều lần chạy này không chứng minh:

- Kế hoạch ghi `NX_SKIP_NX_CACHE=true`, còn CI không đặt biến này. Các task của bước hợp đồng vẫn chạy thật, vì đó là bước đầu tiên chạy task của Nx và log không ghi lần đọc cache nào trước bước `nx`.
- CI khôi phục cache Maven của lần chạy trước, nên việc tải lại mọi gói Maven chưa được kiểm. Cache plugin của Pact thì chưa có khi lần chạy bắt đầu.

### Kiểm tra trên máy

`bash scripts/check.sh` thoát 0 trên `b9f4518`, dòng cuối `== all checks passed`. Số test đếm ở lần chạy đầu của nhánh: `wallet-ledger` 315, `notification` 195 (độ phủ dòng 97,81%, nhánh 94,54%), `platform-support` 189, `api-gateway` 71.

Trước commit tài liệu cuối, một lần chạy `check.sh` hỏng ở `notification:test` và `@wallet-platform/deploy:test`, cả hai với cùng một lỗi:

```text
Keycloak did not start: URL /health/ready not accessible after 180000ms
```

Từ `b9f4518` tới lần đó chỉ có tài liệu đổi. Chạy riêng từng target, mỗi target hai lần, thì đều đạt (195 và 29 test); chạy lại cả `check.sh` thì thoát 0. Không đổi giới hạn thời gian hay test nào. Nguyên nhân có khả năng nhất là máy bận khi container khởi động; chưa đo để xác nhận.

### Vòng sửa 1

Vòng soát độc lập kết luận contract test đạt yêu cầu, và nêu một lỗi quan trọng cùng ba lỗi nhỏ.

**Lỗi quan trọng: mất script `pact-generate` mà không ai báo.** Bản ghi này và `CLAUDE.md` nói `check-nx-projects.sh` bắt được, nhưng script vẫn thoát 0. Nay nó đọc phụ thuộc của `pact-verify` từ Nx và đòi bên nghe được nêu ở đó có `pact-generate`. Chạy với Nx thật, mỗi lần bỏ một chỗ rồi hoàn nguyên:

```text
$ bash scripts/check-nx-projects.sh                                  # không bỏ gì, thoát 0
check-nx-projects: ok, 40 checks of project targets passed (7 Maven modules)
$ bash scripts/check-nx-projects.sh                                  # bỏ script pact-generate, thoát 1
check-nx-projects: Nx has no project "notification" with the target "pact-generate" (the target pact-verify of dev.walletplatform:wallet-ledger depends on it)
$ bash scripts/check-nx-projects.sh                                  # bỏ phụ thuộc của pact-verify, thoát 1
check-nx-projects: the target "pact-verify" of "dev.walletplatform:wallet-ledger" depends on no target "pact-generate"; name the consumer in its dependsOn
check-nx-projects: no target "pact-verify" depends on "pact-generate" of "notification"; its contract would not be verified
$ bash scripts/check-nx-projects.sh                                  # trả lại cả hai, thoát 0
```

`scripts/test/check-nx-projects.test.sh` giữ luật này bằng 9 trường hợp. Chạy với bản script trước khi sửa thì 5 trường hợp hỏng.

**Hợp đồng cũ còn trên đĩa có được đem kiểm không?**

| Tình huống | Kết quả |
| --- | --- |
| Hợp đồng cũ trên đĩa, test của bên nghe không đổi | Sinh lại trước, rồi mới kiểm. File trở về đúng nội dung |
| Hợp đồng cũ trên đĩa, test của bên nghe đổi | Sinh lại theo test mới, rồi mới kiểm |
| Hợp đồng cũ trên đĩa, script `pact-generate` bị bỏ | Kiểm với hợp đồng cũ và **đạt**. Đây là chỗ luật mới chặn |

**Ba lỗi nhỏ:**

- Plugin của Pact không được ghim bằng checksum: ghi ở [0020](../../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md) và `run-checks.md`.
- Giới hạn 120 giây của test bên nghe nay đọc từ `TEST_PACT_PLUGIN_DOWNLOAD_TIMEOUT_MS`, mặc định không đổi. Đặt `1` thì test hết giờ, đặt `2s` thì báo sai dạng.
- `@types/express`: xem bảng "Cơ chế đã dùng".

Bước hợp đồng vẫn chạy cả hai bên:

```text
$ bash scripts/nx-maven.sh run-many -t pact-verify                   # thoát 0
> nx run notification:pact-generate
> nx run dev.walletplatform:wallet-ledger:pact-verify
      has a matching body (OK)
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
```

### Cache plugin của Pact trên CI

Trên commit `943ac98`, `check` hỏng ở lần chạy thứ nhất và đạt ở lần thứ hai, cùng một commit: [lần chạy 52357302500](https://github.com/TungPH7/wallet-platform/actions/runs/52357302500). Nguyên nhân:

1. Khoá cache tính từ nội dung test hợp đồng. Vòng sửa 1 sửa test đó, nên cache cũ không được dùng dù plugin không đổi.
2. Pact phải tải plugin lúc test chạy, và GitHub trả 503. Test hỏng sau nửa giây với `Unexpected end of JSON input`.

Sửa: bước cache có thêm `restore-keys` với phần đầu `${{ runner.os }}-pact-plugins-`. Không thêm chạy lại tự động vào test, vì nó che một test không ổn định. Một bước cài riêng có giới hạn số lần thử để lại cho Task 25. Dấu hiệu nhận ra lỗi tải nằm ở `docs/how-to/run-checks.md`.

Vòng sửa 2 chỉ sửa chữ của dấu hiệu đó. Dòng `will try auto install it: ...` có hai phần cuối, lấy từ log thật: `Plugin directory "..." does not exist` (lần chạy hỏng ở trên, chưa có thư mục) và `Plugin protobuf:0.8.1 was not found (in $HOME/.pact/plugins or $PACT_PLUGIN_DIR)` (lần thử nâng phiên bản dưới đây, thư mục chỉ có bản 0.8.0).

Đã tra ngày 2026-12-29:

| Điều | Nguồn |
| --- | --- |
| Không có khoá đúng thì lấy cache mới nhất có phần đầu khớp | <https://docs.github.com/en/actions/reference/workflows-and-actions/dependency-caching> |
| Khớp một phần không tính là trúng; job đạt thì cache được lưu lại dưới khoá mới | Cùng trang; README và `src/saveImpl.ts` của <https://github.com/actions/cache>, thẻ `v6` |
| Pull request chỉ thấy cache của chính nó và của nhánh gốc; cache không dùng 7 ngày thì bị xoá; cả repo tối đa 10 GB theo mặc định | Cùng trang của GitHub |
| Plugin trên đĩa dùng được khi phiên bản không thấp hơn bản test nêu; có nhiều bản thì lấy bản cao nhất | `plugin_manager.rs` và `utils.rs` của <https://github.com/pact-foundation/pact-plugins>, nhánh `main` |

Khi phiên bản plugin nêu trong test đổi, chạy thử trên máy với thư mục plugin riêng:

| Trên đĩa | Test nêu | Kết quả |
| --- | --- | --- |
| Không có gì | 0.8.0 | Tải 0.8.0 |
| 0.8.0 | 0.8.1 | Tải 0.8.1 đặt cạnh 0.8.0; hợp đồng ghi 0.8.1 |
| 0.8.1 | 0.8.0 | Không tải, **dùng 0.8.1 mà không báo**; hợp đồng ghi 0.8.1 |

- **Nâng phiên bản** thì đúng, nhưng thư mục giữ cả bản cũ. Mỗi lần nâng thêm khoảng 10 MB trên đĩa; một cache một phiên bản hiện khoảng 4 MB nén. Mỗi lần sửa test hợp đồng cũng tạo một cache mới. Không có gì tự dọn thư mục; tổng các cache bị chặn bởi giới hạn của GitHub ở trên.
- **Hạ phiên bản** thì phải đổi phần đầu của khoá trong `ci.yml`, nếu không CI vẫn dùng bản mới hơn. Chú thích ở bước đó nói điều này.
- **Còn lại:** lần chạy đầu của `main` sau khi merge vẫn phải tải, vì `main` không thấy cache của pull request. Lần tải đó hỏng thì chạy lại job.

`bash scripts/check.sh` chạy trên đúng cây file của mỗi commit trước khi commit, và phải thoát 0 thì mới commit.

## Docs touched

- `docs/topics/testing/contract-testing.md`: viết nội dung trang.
- `docs/how-to/run-checks.md`: bước mới, mục "Contract test của sự kiện".
- `docs/architecture/09-decisions/0009-monorepo-tooling-nx.md`: bộ chạy theo lô bỏ qua profile.
- `docs/architecture/09-decisions/0010-load-and-contract-testing-tools.md`, `0020-event-schema-protobuf-confluent-registry.md`: kết quả kiểm; `0028-test-coverage-gate.md`: contract test không tính vào độ phủ.
- `services/notification/README.md`, `services/wallet-ledger/README.md`, `CLAUDE.md`.
- Sinh lại: `docs/STATUS.md` và các mục lục.

## Self-check questions

1. Mapper bỏ trống `recipient_subject`. Vì sao `buf breaking` và schema registry đều không thấy, còn Pact thì thấy?
2. Vì sao hợp đồng không nhắc tới `transfer_id`?
3. Vì sao biểu thức của `amount` cần `^` và `$`, còn `.+` thì không?
4. Một target của Nx xanh có chứng minh rằng test bạn nghĩ tới đã chạy không? Kiểm bằng cách nào?
5. Vì sao thiếu file hợp đồng phải làm hỏng bước này, thay vì bỏ qua?
6. Service thông báo bắt đầu đọc `transfer_id` mà không ai sửa hợp đồng. Test nào hỏng?
7. Vì sao bước này đứng trước bước chạy test của các service?

## Owner result

Chưa có.

## Review hours

Chưa có.
