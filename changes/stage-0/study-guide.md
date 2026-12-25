---
title: "Hướng dẫn học chặng 0: nền móng"
---

Lối vào chặng 0 cho người chưa thấy phần việc nào của nó. Hướng dẫn nêu thứ tự, mục đích, điều cần để ý và lệnh cần chạy; phần giải thích nằm ở bản ghi đơn vị và trang quyết định mà nó liên kết tới. Vì sao học theo cách này: [0027](../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md).

Kết quả ghi cạnh mỗi lệnh là kết quả thật khi chạy trên nhánh của [đơn vị 16](units/16-study-guide.md) ngày 2026-12-26, trừ lệnh ghi "chưa chạy".

## Chặng này xây gì

Chặng 0 chưa có service nào và chưa có dòng code nghiệp vụ nào. Nó dựng nền để các chặng sau xây lên: một repo mà máy phát triển và CI chạy cùng một lệnh kiểm tra, một bộ tài liệu được máy kiểm, và một bản mô tả sản phẩm cùng kiến trúc đủ rõ để viết kế hoạch chặng 1.

Cuối chặng có những thứ trước đó chưa có:

- Repo công khai, công cụ khoá phiên bản bằng mise, một lệnh `bash scripts/check.sh`, móc git, CI và nhánh `main` được bảo vệ.
- `tools/docs-tools`: chương trình TypeScript kiểm phần khai báo của tài liệu, sinh mục lục và `STATUS.md`. 122 trang kiến thức và lab đã đăng ký; nội dung của chúng chưa viết.
- POM cha cho mọi service Java, và Nx nhìn thấy các module Maven.
- `CLAUDE.md`, quy trình làm việc với agent, các trang quyết định.
- PRD, bảng thuật ngữ, bản đồ miền nghiệp vụ, arc42 mục 1 đến 4, sơ đồ C4 sinh từ mô hình.
- Trang web tài liệu dựng từ `docs/`.
- Kế hoạch chặng 1.

## Lấy đúng trạng thái của chặng

Lấy repo về, nếu chưa có:

```bash
git clone https://github.com/TungPH7/wallet-platform.git
cd wallet-platform
```

Tag `stage-0-built` do phiên điều phối tạo trên merge commit của đơn vị 16, sau khi đơn vị này được merge. Hướng dẫn được viết trước lúc đó, nên lệnh checkout tag dưới đây là **chưa chạy**.

```bash
git fetch origin --tags
git checkout stage-0-built     # chưa chạy: tag chưa có lúc viết
```

Sau lệnh thứ hai, git báo `HEAD` tách rời (detached): đứng ở đúng một commit, không trên nhánh nào. Đọc, chạy và sửa thử thoải mái ở đó; bỏ mọi sửa thử bằng `git restore .`. Về lại `main`:

```bash
git switch main
```

Lần đầu trên một máy, cài theo [Cài máy để chạy kiểm tra](../../docs/how-to/setup-machine.md). Docker phải đang chạy. Rồi chạy một lệnh:

```bash
bash scripts/check.sh
```

Kết quả: dòng cuối là `== all checks passed`, mã thoát 0. Mỗi bước kiểm gì và cách đọc lỗi ở [Chạy kiểm tra và đọc lỗi](../../docs/how-to/run-checks.md). Chặng 0 không có hệ thống nào để bật; thứ duy nhất mở được trên trình duyệt là trang web tài liệu ([buổi 9](#buổi-9-trang-web-tài-liệu)).

Buổi 2 và buổi 12 dùng `gh` (GitHub CLI). mise không cài nó: cài theo trang chính thức <https://cli.github.com/>, rồi đăng nhập bằng `gh auth login` (chưa chạy khi viết: máy viết hướng dẫn đã đăng nhập sẵn); `gh auth status` thoát 0 là đã đăng nhập.

**Xem trên GitHub thì chọn đúng tag.** GitHub mặc định hiện nhánh `main`, và `main` có thể đã chứa các chặng sau. Chọn tag `stage-0-built` trong ô chọn nhánh của trang repo; hai trang cần xem trên GitHub ở buổi 7 và 8 đã liên kết thẳng tới tag.

## Các buổi học

Chặng có 16 đơn vị, chia thành 13 buổi. Buổi sau chỉ cần các buổi trước.

| Buổi | Đơn vị | Nội dung |
| --- | --- | --- |
| 1 | 01, 02 | Khung repo, khoá công cụ, một lệnh kiểm tra |
| 2 | 03 | CI và bảo vệ nhánh |
| 3 | 04 | docs-tools: đọc và kiểm phần khai báo |
| 4 | 05, 06 | docs-tools: sinh mục lục; đăng ký 122 trang |
| 5 | 07 | Java, Maven và Nx |
| 6 | 08 | Quy trình với agent và các trang quyết định nền |
| 7 | 09 | PRD, thuật ngữ, bản đồ miền |
| 8 | 10 | arc42 và sơ đồ C4 |
| 9 | 11 | Trang web tài liệu |
| 10 | 12 | Bảy quyết định công nghệ cho chặng 1 |
| 11 | 13 | Kiểm tra cũng có thể sai: vòng soát cuối chặng |
| 12 | 14, 15 | Repo công khai và cách làm "xây trước, học sau" |
| 13 | 16 | Nhìn lại cả chặng: việc còn mở, quyết định chờ |

Mỗi buổi nhắm tới một lần ngồi không quá 2 giờ (thiết kế mục 10.1). Mức đó chưa được đo: chưa đơn vị nào có số giờ review thật. Quá giờ thì dừng ở ranh giới một đơn vị hoặc một trang quyết định và học tiếp lần sau. Buổi 6, 10, 11 và 12 có nhiều chữ để đọc nhất, nên phần "Đọc" của chúng nói rõ đọc mục nào.

Cách làm mỗi buổi:

- Đọc bản ghi đơn vị ở `What changed and why` trước, rồi mở code. Mục `Evidence` để đối chiếu khi nghi ngờ, không cần đọc hết.
- Bản ghi là lịch sử: nó tả đơn vị lúc được merge. Đơn vị sau có thể đã đổi thứ đó; các chỗ đã đổi mà dễ gây nhầm được nói ở từng buổi.
- Xong buổi thì làm phần "Ghi lại" theo [Cách chủ dự án review](../../docs/how-to/work-with-the-agent.md#cách-chủ-dự-án-review) và [Cách ghi số giờ](../../docs/how-to/work-with-the-agent.md#cách-ghi-số-giờ). Buổi có nhiều đơn vị thì chia số giờ cho từng đơn vị. Ghi trên một nhánh tạo từ `main`, không ghi trên tag, rồi đưa vào `main` qua pull request, vì `main` được bảo vệ.

Các lệnh dưới đây chạy ở gốc repo, trong Git Bash hoặc shell Linux.

### Buổi 1: khung repo, khoá công cụ, một lệnh kiểm tra

- **Mục tiêu:** giải thích được vì sao hai máy khác nhau chạy `check.sh` cho cùng kết quả, và cái gì chặn một commit sai.
- **Đơn vị:** [01](units/01-disk-gate.md), [02](units/02-repo-skeleton.md).
- **Đọc, theo thứ tự:**
  1. [README.md](../../README.md) và thiết kế tổng mục 1, 2 ([design.md](../00-overall/design.md)): sản phẩm là gì và bốn điều cấm của nó. Các buổi sau đều dựa vào đây.
  2. Bản ghi 01: vì sao chỗ trống ổ đĩa là một cổng, và ngưỡng đã đổi thế nào.
  3. Bản ghi 02, rồi [mise.toml](../../mise.toml) và [mise.lock](../../mise.lock): một file ghi phiên bản, file kia ghi thêm gì.
  4. [0013](../../docs/architecture/09-decisions/0013-pin-toolchain-with-mise.md): vì sao không dùng công cụ có sẵn trên máy.
  5. [scripts/check.sh](../../scripts/check.sh): để ý `set -euo pipefail` và thứ tự các bước. Các bước Nx, Java, tài liệu, C4 và trang web đến từ những buổi sau.
  6. [lefthook.yml](../../lefthook.yml) và [scripts/check-public-safety.sh](../../scripts/check-public-safety.sh): đọc ba luật và cách tự kiểm dựng repo tạm. Buổi 11 quay lại script này.
- **Chạy:**

  ```text
  $ mise exec -- node --version
  v24.17.0
  $ echo "bad message" | mise exec -- pnpm exec commitlint
  ✖   subject may not be empty [subject-empty]
  ✖   type may not be empty [type-empty]
  ✖   found 2 problems, 0 warnings        (thoát 1)
  $ echo "docs: add study guide" | mise exec -- pnpm exec commitlint
  (không in gì, thoát 0)
  $ bash scripts/check-public-safety.sh --self-test | tail -1
  self-test passed: 54 cases
  $ bash scripts/check-public-safety.sh
  public-safety: no violations
  ```

  Bản ghi 02 nói 10 trường hợp tự kiểm; 44 trường hợp còn lại đến từ đơn vị 13.
- **Câu hỏi tự kiểm:** [đơn vị 02](units/02-repo-skeleton.md#self-check-questions). Bản ghi 01 không có câu hỏi.
- **Ghi lại:** `Owner result` và `Review hours` của 02. Bản ghi 01 viết trước khi có mẫu nên thiếu hai mục này: thêm chúng ở cuối file.

### Buổi 2: CI và bảo vệ nhánh

- **Mục tiêu:** giải thích được một thay đổi phải qua những gì mới vào được `main`, và vì sao CI không tự liệt kê bước kiểm tra.
- **Đơn vị:** [03](units/03-ci.md).
- **Đọc, theo thứ tự:**
  1. Bản ghi 03: để ý commit cố ý làm hỏng để chứng minh CI bắt được lỗi, và phần làm sau khi merge ở `Owner result`.
  2. [ci.yml](../../.github/workflows/ci.yml): `permissions`, action ghim bằng mã commit, và việc job `check` chỉ gọi một script. Hai bước `actions/cache` và `nx-set-shas` là của buổi 5.
  3. [links.yml](../../.github/workflows/links.yml): vì sao kiểm liên kết ngoài không chặn merge.
  4. [0008](../../docs/architecture/09-decisions/0008-github-actions-with-jenkins-second-pipeline.md): GitHub Actions là đường chính, Jenkins vào ở chặng 4.
- **Chạy** (cần `gh`, đăng nhập bằng tài khoản có quyền quản trị repo):

  ```text
  $ gh api 'repos/{owner}/{repo}/branches/main/protection' --jq '.required_status_checks.contexts, .required_status_checks.strict, .enforce_admins.enabled, .allow_force_pushes.enabled'
  ["check","gitleaks"]
  true
  true
  false
  $ gh pr checks 15
  check     pass  1m45s
  gitleaks  pass  7s
  ```

  Đầu ra thật của lệnh thứ hai có thêm liên kết tới từng job.
- **Câu hỏi tự kiểm:** [đơn vị 03](units/03-ci.md#self-check-questions).
- **Ghi lại:** `Owner result` (đã có phần về merge, thêm phần tự kiểm) và `Review hours` của 03.

### Buổi 3: docs-tools, đọc và kiểm phần khai báo

- **Mục tiêu:** giải thích được một trang tài liệu bị từ chối khi nào và thông báo lỗi được tạo ra ở đâu.
- **Đơn vị:** [04](units/04-docs-tools-frontmatter.md).
- **Đọc, theo thứ tự:**
  1. [0011](../../docs/architecture/09-decisions/0011-documentation-structure.md): vì sao trạng thái chỉ ghi ở một nơi. Đây là lý do tồn tại của cả công cụ.
  2. Bản ghi 04: ba chỗ khác với kế hoạch, nhất là vì sao TypeScript không ở bản mới nhất.
  3. [types.ts](../../tools/docs-tools/src/types.ts): kiểu được suy ra từ danh sách giá trị, nên hai thứ không lệch nhau được.
  4. [frontmatter.ts](../../tools/docs-tools/src/frontmatter.ts): BOM, CRLF, và cách giữ số dòng lỗi đúng theo file.
  5. [validate.ts](../../tools/docs-tools/src/validate.ts) cạnh [validate.test.ts](../../tools/docs-tools/src/validate.test.ts): mỗi luật một `Issue`; đọc test để biết từng luật bắt gì.
- **Chạy:**

  ```text
  $ mise exec -- pnpm --filter docs-tools exec vitest run src/frontmatter.test.ts src/validate.test.ts
   Test Files  2 passed (2)
        Tests  35 passed (35)
  ```

  Bản ghi 04 nói 31 test; bốn test còn lại được thêm sau đơn vị này.
- **Câu hỏi tự kiểm:** [đơn vị 04](units/04-docs-tools-frontmatter.md#self-check-questions).
- **Ghi lại:** `Owner result` và `Review hours` của 04.

### Buổi 4: docs-tools, sinh mục lục; đăng ký 122 trang

- **Mục tiêu:** giải thích được vì sao file sinh trên Windows và Linux giống nhau từng byte, và tìm được chỗ của bất kỳ công nghệ nào trong yêu cầu gốc.
- **Đơn vị:** [05](units/05-docs-tools-generate.md), [06](units/06-register-topics.md).
- **Đọc, theo thứ tự:**
  1. Bản ghi 05, rồi [scan.ts](../../tools/docs-tools/src/scan.ts): vị trí của file quyết định loại trang.
  2. [render.ts](../../tools/docs-tools/src/render.ts): tìm mọi chỗ sắp xếp và nối đường dẫn; đó là chỗ hai hệ điều hành có thể lệch nhau.
  3. [links.ts](../../tools/docs-tools/src/links.ts): vì sao phải so tên file đúng chữ hoa chữ thường.
  4. [cli.ts](../../tools/docs-tools/src/cli.ts): `check` không ghi gì, `gen` không ghi đè file viết tay.
  5. Bản ghi 06 (đọc `What changed and why`, lướt bảng đối chiếu), rồi [_manifest.yaml](../../docs/_manifest.yaml), [STATUS.md](../../docs/STATUS.md) và một trang bất kỳ như [kafka.md](../../docs/topics/messaging/kafka.md): đối chiếu cùng một slug ở ba nơi.
- **Chạy:** làm hỏng một file sinh rồi để công cụ bắt.

  ```text
  $ mise exec -- pnpm --filter docs-tools exec vitest run
   Test Files  7 passed (7)
        Tests  93 passed (93)
  $ mise exec -- pnpm docs:check
  docs-tools check: ok, 122 topic and lab pages, 11 features, 50 other pages, 25 generated files up to date
  $ echo "sửa tay" >> docs/how-to/README.md
  $ mise exec -- pnpm docs:check
  docs/how-to/README.md: generated-drift: differs from what `pnpm docs:gen` writes; run it and commit the result
  (thoát 1)
  $ mise exec -- pnpm docs:gen
  wrote docs/how-to/README.md
  docs-tools gen: 1 file(s) written, 24 up to date
  $ git status --short
  (không in gì: file đã về như cũ)
  ```

- **Câu hỏi tự kiểm:** [đơn vị 05](units/05-docs-tools-generate.md#self-check-questions), [đơn vị 06](units/06-register-topics.md#self-check-questions).
- **Ghi lại:** `Owner result` và `Review hours` của 05 và 06.

### Buổi 5: Java, Maven và Nx

- **Mục tiêu:** giải thích được Nx quyết định chạy test nào, lấy kết quả cũ từ cache khi nào, và POM cha lo việc gì cho mọi service Java sau này.
- **Đơn vị:** [07](units/07-java-nx-trial.md).
- **Đọc, theo thứ tự:**
  1. Bản ghi 07: `What changed and why`, rồi bảng năm tiêu chí.
  2. [platform-parent/pom.xml](../../libs/java/platform-parent/pom.xml) và [pom.xml](../../pom.xml) gốc: kế thừa, enforcer, Spotless; vì sao POM gốc cũng kế thừa POM cha.
  3. [nx.json](../../nx.json): `namedInputs` và `targetDefaults`, tức là thay đổi nào làm cache trượt.
  4. [0009](../../docs/architecture/09-decisions/0009-monorepo-tooling-nx.md), mục Decision Outcome: "thử nghiệm" nghĩa là gì với repo này, và đường lui.
  5. [0017](../../docs/architecture/09-decisions/0017-java-25-spring-boot-4-maven.md): vì sao Java 25 mà không phải 27.
- **Chạy:** lệnh đầu cần cho mọi lệnh `nx` chạy tay trên Windows.

  ```text
  $ export MAVEN_HOME="$(mise exec -- mvn --version | sed -n 's/^Maven home: //p' | tr -d '\r')"
  $ mise exec -- pnpm nx show projects
  ["dev.walletplatform:platform-parent","dev.walletplatform:build-smoke","docs-tools","docs-site","dev.walletplatform:wallet-platform"]
  $ mise exec -- mvn verify | grep -E 'Rule|Tests run|BUILD'
  [INFO] Rule 0: org.apache.maven.enforcer.rules.version.RequireJavaVersion passed
  [INFO] Rule 1: org.apache.maven.enforcer.rules.version.RequireMavenVersion passed
  [INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
  [INFO] BUILD SUCCESS
  $ mise exec -- pnpm nx run dev.walletplatform:build-smoke:test
   NX   37 tasks: 37 succeeded, 36 cached
  ```

  Lần chạy lệnh cuối đầu tiên trên một bản clone mới có ít task lấy từ cache hơn; chạy lại lần hai thì ra 36 trên 37. Task không bao giờ lấy từ cache là gì, và vì sao, là một câu hỏi tự kiểm.
- **Câu hỏi tự kiểm:** [đơn vị 07](units/07-java-nx-trial.md#self-check-questions).
- **Ghi lại:** `Owner result` và `Review hours` của 07; chấp nhận hay bác 0009 và 0017.

### Buổi 6: quy trình với agent và các trang quyết định nền

- **Mục tiêu:** nêu được quyết định nền của sản phẩm cùng phương án đã loại của từng quyết định, và giải thích được ai được làm gì trong repo này.
- **Đơn vị:** [08](units/08-agent-workflow-adrs.md).
- **Đọc, theo thứ tự:**
  1. [0001](../../docs/architecture/09-decisions/0001-record-decisions-with-madr.md) và [mẫu 0000](../../docs/architecture/09-decisions/0000-template.md): cách đọc một trang quyết định.
  2. Đọc kỹ bốn trang mà câu hỏi tự kiểm hỏi tới: [0006](../../docs/architecture/09-decisions/0006-two-layer-api-gateway.md), [0007](../../docs/architecture/09-decisions/0007-kubernetes-on-ec2-then-eks.md), [0010](../../docs/architecture/09-decisions/0010-load-and-contract-testing-tools.md), [0015](../../docs/architecture/09-decisions/0015-no-scope-cuts-when-late.md).
  3. Chỉ đọc mục Decision Outcome của [0002](../../docs/architecture/09-decisions/0002-domain-white-label-wallet.md), [0003](../../docs/architecture/09-decisions/0003-deep-java-core-thin-satellites.md), [0004](../../docs/architecture/09-decisions/0004-local-slices-and-on-demand-aws.md), [0005](../../docs/architecture/09-decisions/0005-one-money-flow-first.md), [0016](../../docs/architecture/09-decisions/0016-tenant-by-subdomain-independent-identities.md).
  4. [CLAUDE.md](../../CLAUDE.md) và [Làm việc cùng agent](../../docs/how-to/work-with-the-agent.md): hai trang này đã được sửa ở đơn vị 15, nên khác với điều bản ghi 08 tả. Lý do của bản hiện tại ở buổi 12.
  5. Bản ghi 08: bảng nguồn (quyết định nào do chủ dự án chốt, quyết định nào của người viết) và bảng đối chiếu (nguồn nào chưa mở được).
- **Chạy:**

  ```text
  $ grep -l '^status: proposed' docs/architecture/09-decisions/0*.md | wc -l
  12
  $ git log --format=%B | grep -ciE '^(co-authored-by|claude-session):'
  0
  ```

- **Câu hỏi tự kiểm:** [đơn vị 08](units/08-agent-workflow-adrs.md#self-check-questions). Câu 5 trả lời theo hai trạng thái của thiết kế mục 10.1 hiện hành.
- **Ghi lại:** `Owner result` và `Review hours` của 08.

### Buổi 7: PRD, thuật ngữ, bản đồ miền

- **Mục tiêu:** giải thích được chuyển tiền nội bộ phải thoả điều gì, và vì sao hệ thống chia thành chín ngữ cảnh.
- **Đơn vị:** [09](units/09-prd-glossary-context-map.md).
- **Đọc, theo thứ tự:**
  1. Thiết kế tổng mục 5.3 ([design.md](../00-overall/design.md)): ba nấc đưa vào dùng thật và yêu cầu thay đối tác bằng cấu hình; câu hỏi tự kiểm 2 dựa vào đây.
  2. [prd.md](../../docs/features/prd.md): 28 tiêu chí `IT-01` đến `IT-28` là hợp đồng của chặng 1; đọc cả mục "Thiết kế chưa quyết".
  3. [internal-transfer/README.md](../../docs/features/internal-transfer/README.md): cùng các tiêu chí đó ở dạng danh sách đánh dấu.
  4. [context-map.md](../../docs/architecture/context-map.md): đọc sơ đồ, rồi bảng quan hệ kèm nguồn. Để thấy sơ đồ đã vẽ, mở [file này trên GitHub ở tag](https://github.com/TungPH7/wallet-platform/blob/stage-0-built/docs/architecture/context-map.md).
  5. [12-glossary.md](../../docs/architecture/12-glossary.md): tra khi gặp từ lạ; để ý tên tiếng Anh nào còn ghi "đề xuất".
  6. [0012](../../docs/architecture/09-decisions/0012-diagram-tooling.md): mất gì khi vẽ bằng Mermaid.
  7. Bản ghi 09: bốn lựa chọn của người viết.
- **Chạy:** hai con số phải bằng nhau.

  ```text
  $ grep -cE '^\| IT-[0-9]+ ' docs/features/prd.md
  28
  $ grep -c '^- \[ \] IT-' docs/features/internal-transfer/README.md
  28
  ```

- **Câu hỏi tự kiểm:** [đơn vị 09](units/09-prd-glossary-context-map.md#self-check-questions).
- **Ghi lại:** `Owner result` và `Review hours` của 09; chấp nhận hay bác 0012.

### Buổi 8: arc42 và sơ đồ C4

- **Mục tiêu:** đi được đường của một lệnh chuyển tiền trên sơ đồ container, và giải thích được vì sao sơ đồ không thể lệch với mô hình.
- **Đơn vị:** [10](units/10-arc42-c4.md).
- **Đọc, theo thứ tự:**
  1. arc42 [mục 1](../../docs/architecture/01-introduction-and-goals.md), [mục 2](../../docs/architecture/02-architecture-constraints.md), [mục 3](../../docs/architecture/03-context-and-scope.md): mục tiêu chất lượng, ràng buộc, hệ thống ngoài. Các trang này ngắn.
  2. [c4-views.md](../../docs/architecture/c4-views.md), mở [trên GitHub ở tag](https://github.com/TungPH7/wallet-platform/blob/stage-0-built/docs/architecture/c4-views.md) để thấy sơ đồ đã vẽ: view `SystemContext` trước, `Containers` sau (phải phóng to mới đọc được).
  3. [workspace.dsl](../../docs/architecture/workspace.dsl): thuộc tính `stage` của container, và chú thích ở các chỗ cố ý không vẽ.
  4. [scripts/c4.sh](../../scripts/c4.sh): `check` sinh ra thư mục tạm rồi so từng byte; vì sao có `--user`.
  5. [mục 4](../../docs/architecture/04-solution-strategy.md): một dòng cho mỗi quyết định, dùng để ôn buổi 6.
  6. Bản ghi 10: danh sách "Thiết kế để ngỏ, mô hình để trống".
- **Chạy:** cần Docker đang chạy.

  ```text
  $ bash scripts/c4.sh check
  c4.sh: docs/architecture/c4-views.md matches the model
  $ echo "sửa tay" >> docs/architecture/c4-views.md
  $ bash scripts/c4.sh check
  -sửa tay
  c4.sh: docs/architecture/c4-views.md differs from the model: run 'bash scripts/c4.sh export' and commit the result
  (thoát 1)
  $ git restore docs/architecture/c4-views.md
  ```

- **Câu hỏi tự kiểm:** [đơn vị 10](units/10-arc42-c4.md#self-check-questions).
- **Ghi lại:** `Owner result` và `Review hours` của 10.

### Buổi 9: trang web tài liệu

- **Mục tiêu:** giải thích được vì sao chọn Docusaurus, và lựa chọn đó dựa trên một luật đặt sau khi đã thấy kết quả.
- **Đơn vị:** [11](units/11-docs-site.md).
- **Đọc, theo thứ tự:**
  1. [0014](../../docs/architecture/09-decisions/0014-docs-site-tool.md), Decision Outcome và bảng "Mười ô"; bỏ qua Pros and Cons ở lần đọc đầu.
  2. Bản ghi 11, mục [Luật đọc kết quả](units/11-docs-site.md#luật-đọc-kết-quả): đây là điều cần chủ dự án chấp nhận riêng.
  3. [docusaurus.config.js](../../apps/docs-site/docusaurus.config.js): đối chiếu từng tuỳ chọn với lý do ở 0014.
  4. [apps/docs-site/package.json](../../apps/docs-site/package.json), phần `nx`: vì sao `docs/**` là đầu vào.
- **Chạy:** lệnh thứ hai giữ terminal; mở `http://localhost:3000`, thử tìm `sổ cái`, rồi dừng bằng Ctrl+C.

  ```text
  $ mise exec -- pnpm nx build docs-site
   NX   1 task: 1 succeeded, 1 cached
  $ NO_UPDATE_NOTIFIER=1 mise exec -- pnpm --filter docs-site run preview
  [SUCCESS] Serving "build" directory at: http://localhost:3000/
  $ curl -s -o /dev/null -w '%{http_code}\n' http://localhost:3000/architecture/c4-views     # ở terminal khác
  200
  ```

  Lần build đầu trên một bản clone mới không có cache nên lâu hơn và không ghi `1 cached`. Phần tìm kiếm trên trình duyệt chưa chạy lại ở đơn vị 16; kết quả tìm được ghi ở bản ghi 11.
- **Câu hỏi tự kiểm:** [đơn vị 11](units/11-docs-site.md#self-check-questions).
- **Ghi lại:** `Owner result` và `Review hours` của 11; chấp nhận hay bác 0014 cùng ba luật đọc kết quả.

### Buổi 10: bảy quyết định công nghệ cho chặng 1

- **Mục tiêu:** giải thích được bảy lựa chọn mà chặng 1 xây theo, và điều gì ở mỗi lựa chọn chưa được kiểm chứng lúc chọn.
- **Đơn vị:** [12](units/12-close-stage.md).
- **Đọc, theo thứ tự:** với mỗi trang, chỉ đọc Decision Outcome và Consequences; mở Pros and Cons khi một câu hỏi tự kiểm cần tới.
  1. [0018](../../docs/architecture/09-decisions/0018-keycloak-realm-per-tenant.md) rồi [0019](../../docs/architecture/09-decisions/0019-ui-login-through-nextjs-server.md): token mang tenant thế nào, và ai giữ token.
  2. [0020](../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md): để ý phần "Câu hỏi cho chủ dự án" và điều kiện phải thử ở đầu chặng 1.
  3. [0021](../../docs/architecture/09-decisions/0021-lightweight-kubernetes-k3s-and-k3d.md) rồi [0022](../../docs/architecture/09-decisions/0022-gateway-api-traefik-bundled-with-k3s.md): trang sau dựa vào trang trước.
  4. [0023](../../docs/architecture/09-decisions/0023-terraform-for-infrastructure-as-code.md): đọc phần giấy phép.
  5. [0024](../../docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md): ví dụ một buổi 4 giờ, và chỗ đề xuất khác thiết kế về địa chỉ IPv4.
  6. Bản ghi 12: hai lần chạy trên bản clone mới, và "Đầu vào cho kế hoạch chặng 1".
  7. [Kế hoạch chặng 1](../stage-1/plan.md): chỉ đọc phần mở đầu và bảng "Nếu chủ dự án bác".
- **Chạy:** kiểm tiêu chí "`STATUS.md` liệt kê đủ mọi mục của yêu cầu gốc".

  ```text
  $ grep -oE '^\s+- [a-z0-9-]+' docs/_manifest.yaml | sed 's/.*- //' | while read -r s; do grep -q "\`$s\`" docs/STATUS.md || echo "MISSING $s"; done
  (không in gì: không thiếu slug nào)
  $ grep 'Tổng cộng' docs/STATUS.md
  Tổng cộng 122 trang: 111 trang kiến thức và 11 lab.
  ```

  Bản ghi 12 nói cache của Nx dùng chung giữa các bản clone; từ đơn vị 13 mỗi bản clone có cache riêng.
- **Câu hỏi tự kiểm:** [đơn vị 12](units/12-close-stage.md#self-check-questions). Có 13 câu; làm theo từng trang vừa đọc thay vì để dồn cuối buổi.
- **Ghi lại:** `Owner result` và `Review hours` của 12; chấp nhận hay bác từng trang 0018 đến 0024.

### Buổi 11: kiểm tra cũng có thể sai

- **Mục tiêu:** kể được ba cách một kiểm tra báo xanh mà không kiểm gì, và cách repo chặn từng cách.
- **Đơn vị:** [13](units/13-final-review-fixes.md).
- **Đọc, theo thứ tự:**
  1. Bản ghi 13, các phát hiện F1 đến F4 và F7, rồi "Vòng soát lại" (vòng hai) và "vòng ba". Bỏ qua F5, F6 và F8: chúng sửa câu chữ của bản ghi và của kế hoạch chặng 1.
  2. [main.ts](../../tools/docs-tools/src/main.ts) và [main.test.ts](../../tools/docs-tools/src/main.test.ts): lối vào cũ có thể thoát 0 mà không làm gì.
  3. [check-nx-projects.sh](../../scripts/check-nx-projects.sh): lấy danh sách "phải có" từ POM và từ pnpm, không từ Nx.
  4. [0026](../../docs/architecture/09-decisions/0026-public-safety-check.md), rồi đọc lại [check-public-safety.sh](../../scripts/check-public-safety.sh): hai lần thử danh sách cho qua đều để lọt.
  5. [0009](../../docs/architecture/09-decisions/0009-monorepo-tooling-nx.md), mục "Ba thiết lập của `nx.json` ngoài đồ thị dự án".
- **Chạy:**

  ```text
  $ bash scripts/check-nx-projects.sh
  check-nx-projects: ok, 7 project targets present (3 Maven modules)
  $ mise exec -- pnpm --filter docs-tools exec vitest run src/main.test.ts
   Test Files  1 passed (1)
        Tests  3 passed (3)
  ```

- **Câu hỏi tự kiểm:** [đơn vị 13](units/13-final-review-fixes.md#self-check-questions). **Câu 4 đã cũ:** nó hỏi về danh sách cho qua `node`, `nonroot`, `runner`, thứ đã bị gỡ ở vòng ba của chính đơn vị đó. Trả lời thay bằng: vì sao danh sách đó bị gỡ.
- **Ghi lại:** `Owner result` và `Review hours` của 13; chấp nhận hay bác 0026.

### Buổi 12: repo công khai và cách làm "xây trước, học sau"

- **Mục tiêu:** giải thích được điều gì không được vào repo công khai, và cách làm hiện tại đánh đổi điều gì lấy điều gì.
- **Đơn vị:** [14](units/14-generalize-owner-info.md), [15](units/15-build-first-mode.md).
- **Đọc, theo thứ tự:**
  1. Bản ghi 14: bảy điểm của quyết định và mục "Chủ dự án cần biết"; lướt danh sách file.
  2. [0027](../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md): đọc trọn trang, nhất là hai chỗ là cách đọc và phần Consequences.
  3. Thiết kế tổng mục 7.2 ([design.md](../00-overall/design.md)): trần 20 USD, các mức cảnh báo và hàm chặn ngân sách; câu hỏi tự kiểm 4 của đơn vị 15 dựa vào đây.
  4. Bản ghi 15: mục A, C và "Vòng sửa 1"; bỏ qua mục B và phần Evidence.
- **Chạy:**

  ```text
  $ gh run list --workflow links --limit 3
  completed  success  links  links  stage-0/15-build-first-mode  workflow_dispatch  51824887253
  completed  success  links  links  stage-0/15-build-first-mode  workflow_dispatch  51823402143
  completed  success  links  links  stage-0/15-build-first-mode  workflow_dispatch  51822895782
  ```

  Đây là đầu ra ngày 2026-12-26; danh sách đổi theo từng tuần, và kết quả lần mới nhất không đoán trước được. Lịch sử để đối chiếu: hai lần chạy theo lịch trên `main` hỏng ([49363211021](https://github.com/TungPH7/wallet-platform/actions/runs/49363211021), [50777465988](https://github.com/TungPH7/wallet-platform/actions/runs/50777465988)); đơn vị 15 sửa liên kết; ba lần chạy tay ở trên, trên nhánh của đơn vị đó, đạt. Lần mới nhất hỏng thì mở log bằng `gh run view <số> --log` để xem liên kết nào.
- **Câu hỏi tự kiểm:** [đơn vị 14](units/14-generalize-owner-info.md#self-check-questions), [đơn vị 15](units/15-build-first-mode.md#self-check-questions).
- **Ghi lại:** `Owner result` và `Review hours` của 14 và 15.

### Buổi 13: nhìn lại cả chặng

- **Mục tiêu:** nói được chặng 0 để lại những việc nào còn mở, quyết định nào chờ, và cần gì để chặng "đóng".
- **Đơn vị:** [16](units/16-study-guide.md).
- **Đọc, theo thứ tự:**
  1. [Bản ghi chặng 0](stage-record.md): đọc trọn; nó gom mọi việc còn mở của các buổi trước.
  2. Hai mục [Quyết định chờ chủ dự án](#quyết-định-chờ-chủ-dự-án) và [Việc còn mở](#việc-còn-mở-và-điều-chưa-kiểm-được) của hướng dẫn này: đối chiếu với những gì đã chấp nhận hay bác ở các buổi trước.
  3. Bản ghi 16 và [mẫu hướng dẫn học](../_templates/study-guide.md): các chặng sau dùng cùng hình dạng này.
- **Chạy:** đếm bản ghi còn mục "Chưa có" ở phần của chủ dự án.

  ```text
  $ for f in changes/stage-0/units/*.md; do sed -n '/^## Owner result/,$p' "$f" | grep -q '^Chưa có' && echo "$f"; done | wc -l
  15
  ```

  Lúc viết là 15: mọi đơn vị trừ 01, vì bản ghi 01 không có hai mục đó. Trên tag con số này không đổi; chạy trên nhánh ghi kết quả học thì nó giảm dần về 0.
- **Câu hỏi tự kiểm:** [đơn vị 16](units/16-study-guide.md#self-check-questions).
- **Ghi lại:** `Owner result` và `Review hours` của 16; rồi làm mục [Sau khi học xong chặng](#sau-khi-học-xong-chặng).

## Quyết định chờ chủ dự án

### Trang còn `proposed`

Danh sách đầy đủ, kèm các lựa chọn nhỏ hơn của người viết từng đơn vị, ở [Chủ dự án cần quyết](stage-record.md#chủ-dự-án-cần-quyết). Bảng này chỉ nói phải làm lại gì nếu bác. Nó tính phần của chặng 0 và kế hoạch chặng 1; các chặng xây sau có thể đã dựa thêm vào cùng trang, xem hướng dẫn học của chúng. Chặng 0 không có code nào theo các trang 0018 đến 0024; số Task ở bảy dòng đó là của [kế hoạch chặng 1](../stage-1/plan.md), chi tiết ở dòng cùng số trong bảng ở phần mở đầu của nó.

| Trang | Bác thì làm lại gì |
| --- | --- |
| [0009](../../docs/architecture/09-decisions/0009-monorepo-tooling-nx.md) Nx và `@nx/maven` | `nx.json`, các bước Nx của `check.sh` và CI, `check-nx-projects.sh`, khối plugin trong `pom.xml` gốc. Mã Java không đổi. Đường lui có thứ tự ở chính trang đó |
| [0012](../../docs/architecture/09-decisions/0012-diagram-tooling.md) bản đồ miền bằng Mermaid | Vẽ lại sơ đồ của `context-map.md` bằng công cụ khác; nội dung quan hệ giữ được |
| [0014](../../docs/architecture/09-decisions/0014-docs-site-tool.md) Docusaurus | Thay `apps/docs-site/` và bước `docs site` của `check.sh`. Các trang trong `docs/` giữ nguyên vì không trang nào sửa theo Docusaurus |
| [0017](../../docs/architecture/09-decisions/0017-java-25-spring-boot-4-maven.md) Java 25, Spring Boot 4.2.0, Maven | POM cha và module thử; mọi service Java kế thừa POM cha phải build và test lại. Bỏ Maven thì mở lại cả 0009 |
| [0018](../../docs/architecture/09-decisions/0018-keycloak-realm-per-tenant.md) mỗi tenant một realm Keycloak | Task 5, 9, 12 và phần xác thực của Task 14 |
| [0019](../../docs/architecture/09-decisions/0019-ui-login-through-nextjs-server.md) phía server của Next.js đăng nhập và giữ token | Task 16, 17, phần trình duyệt của Task 20, các kiểm tra phiên ở Task 19 |
| [0020](../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md) sự kiện Protobuf, Confluent Schema Registry | Bác định dạng: Task 2, 3, 10, 13, 15. Lùi registry sang chặng 3: bỏ Task 11, Task 10 dùng serializer không có registry |
| [0021](../../docs/architecture/09-decisions/0021-lightweight-kubernetes-k3s-and-k3d.md) k3s trên EC2, k3d trên máy | Task 24, 27 |
| [0022](../../docs/architecture/09-decisions/0022-gateway-api-traefik-bundled-with-k3s.md) Traefik có sẵn trong k3s làm lớp biên | Phần lớp biên của Task 23, 24, 28 |
| [0023](../../docs/architecture/09-decisions/0023-terraform-for-infrastructure-as-code.md) Terraform | Đổi công cụ ở Task 26, 27, 28 |
| [0024](../../docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md) máy t3a.xlarge ở Singapore, trả địa chỉ IPv4 cuối mỗi buổi | Bác loại máy: biến loại máy ở Task 27, bảng chi phí ở Task 18. Giữ địa chỉ IPv4 cả tháng: Task 18, 27, 28 |
| [0026](../../docs/architecture/09-decisions/0026-public-safety-check.md) an toàn công khai, không có danh sách cho qua | Ba luật và tự kiểm của `check-public-safety.sh`. Muốn có danh sách cho qua thì phải chứng minh nó không để lọt, điều hai lần thử chưa làm được |

### Quyết định của phiên điều phối

Nội dung, lý do và cái giá nếu sai ở [Quyết định của phiên điều phối](stage-record.md#quyết-định-của-phiên-điều-phối). Bác thì làm lại gì:

1. Bỏ số phiên bản phần mềm của máy khỏi dòng dẫn nguồn: chạy lại các lệnh `--help` để ghi lại phiên bản; không đụng tới code.
2. Hướng dẫn học và tag không chặn chặng 1: không có gì để làm lại khi tag đã có.
3. "Gom lại, ít yêu cầu nhất có thể mỗi chặng": sửa câu này ở 0027, thiết kế mục 10.3 và 15, `CLAUDE.md`, và cách kế hoạch chặng 1 chia hai yêu cầu.

Ba quyết định sớm hơn của phiên điều phối nằm trong bản ghi đơn vị và trang quyết định, không nằm trong danh sách trên:

- Hai chỗ khác câu chữ kế hoạch ở [đơn vị 10](units/10-arc42-c4.md#unit) (vị trí dòng đánh dấu file sinh, ảnh chụp để ngoài repo): bác thì sửa `c4.sh` và docs-tools, hoặc chụp lại ảnh.
- Ba luật đọc kết quả ở [đơn vị 11](units/11-docs-site.md#luật-đọc-kết-quả): bác thì 0014 mở lại.
- Gỡ danh sách cho qua ở [đơn vị 13](units/13-final-review-fixes.md#vòng-soát-lại-lần-hai-vòng-ba): như dòng 0026 ở bảng trên.

## Việc còn mở và điều chưa kiểm được

- [Việc nhỏ còn mở sau vòng soát cuối](stage-record.md#việc-nhỏ-còn-mở-sau-vòng-soát-cuối): danh sách của bản ghi chặng, mỗi dòng một việc kèm chỗ trong repo.
- [Thiết kế chưa quyết](../../docs/features/prd.md#thiết-kế-chưa-quyết) trong PRD, và danh sách "Thiết kế để ngỏ, mô hình để trống" ở [đơn vị 10](units/10-arc42-c4.md#what-changed-and-why).
- **Độ phủ test chưa được đo.** Thiết kế mục 10.1 coi nó là một cổng chất lượng, nhưng `check.sh` chưa có bước nào ([Một đơn vị review](../../docs/how-to/work-with-the-agent.md#một-đơn-vị-review)).
- **Dung lượng image của chặng 1 chưa đo**, dù thiết kế mục 3 giao việc đó cho chặng 0; một phần chỗ trống ổ hệ thống từng mất cũng chưa rõ nguồn ([Chỗ trống ổ đĩa](stage-record.md#chỗ-trống-ổ-đĩa)).
- **Một số nguồn chưa đối chiếu được**, trong đó có câu về ngưỡng của k6 khi chạy phân tán: bảng ở [đơn vị 08](units/08-agent-workflow-adrs.md#đối-chiếu-nguồn-của-thiết-kế-mục-16).
- **Bảy trang 0018 đến 0024 dựa trên tài liệu, chưa chạy thử lúc viết.** Mục Confirmation của mỗi trang ghi chặng 1 phải kiểm gì.
- **Workflow `links` sau khi sửa liên kết mới chạy trên nhánh của đơn vị 15**; lúc viết hướng dẫn, lần chạy theo lịch gần nhất trên `main` vẫn là lần hỏng ngày 2026-12-21. Nguyên nhân bảy liên kết Apicurio từng trả 404 không xác nhận được ([đơn vị 15](units/15-build-first-mode.md#c-workflow-links)).
- **Liên kết trong `changes/` không có kiểm tra tự động.** Liên kết của hướng dẫn này được kiểm bằng lệnh ghi ở [đơn vị 16](units/16-study-guide.md#liên-kết-trong-changes).
- **Mức 2 giờ của mỗi buổi học là ước lượng**, chưa ai học thử.

## Sau khi học xong chặng

Chủ dự án ghi, qua một pull request vào `main`:

1. Trong từng bản ghi đơn vị: `Owner result` và `Review hours`, như phần "Ghi lại" của mỗi buổi.
2. Trong từng trang quyết định đã xét: `status` thành `accepted` hoặc `rejected`, rồi chạy `mise exec -- pnpm docs:gen` để mục lục cập nhật. Trang bị bác thì phần việc liên quan được làm lại qua đơn vị mới.
3. Trong [bản ghi chặng](stage-record.md): cột `Owner result` và `Review hours` của bảng đơn vị, và năm mục ở [Các mục của thiết kế 11.3](stage-record.md#các-mục-của-thiết-kế-113). Công thức đã ghi sẵn ở đó; số giờ thực tế cho một đơn vị là tổng `Review hours` chia cho số đơn vị.

Chặng 0 chuyển từ "đã xây" sang "đóng" khi chủ dự án đã review nó: học hết 16 đơn vị và trả lời được các câu hỏi tự kiểm (thiết kế mục 10.1). Khi đó sửa mục [Chặng 0 chưa đóng](stage-record.md#chặng-0-chưa-đóng) và ghi ngày đóng, vì ngày đó là đầu vào của số tuần thực tế. Việc chặng 0 chưa đóng không chặn chặng nào.
