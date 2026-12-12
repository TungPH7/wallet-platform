---
title: "Đơn vị 12: đóng chặng 0 và trang quyết định cho chặng 1"
---

## Unit

- Số và tên: 12, đóng chặng 0.
- Task trong kế hoạch: `changes/stage-0/plan.md`, Task 12, Step 1 đến Step 4. Step 5 (kế hoạch chặng 1) không thuộc phần việc này: phiên điều phối thêm kế hoạch chặng 1 vào cùng pull request sau.
- Nhánh: `stage-0/12-close-stage`, tạo từ `main` ở commit `4909813`.
- Các commit, theo thứ tự:
  - `18cd892` docs: add stage 0 record and stage 1 decision records (nội dung).
  - `56c3113` docs: record PR and CI for unit 12 (bản ghi này và bản ghi chặng: pull request, CI). Commit này được tạo dù `check.sh` trên máy thoát 1, vì lệnh gộp commit vào sau `check.sh` mà không xét mã thoát; nó được đẩy lên và CI hỏng (mục Pull request). Lỗi: dòng `gh pr checks` dán vào có ký tự tab, markdownlint báo MD010.
  - `2229a28` docs: replace tabs in unit 12 CI output (đổi tab thành dấu cách; `check.sh` thoát 0 trước khi commit).
  - `7c9c12d` docs: record CI of the tab fix for unit 12 (bản ghi này: danh sách commit và CI).
  - `feac0df` docs: add stage 1 plan (kế hoạch chặng 1, của phiên điều phối).
  - `d980704` docs: fix IP standing cost and owner decision list for unit 12 (sửa theo vòng soát 1: 0024, bản ghi chặng, bản ghi này).
  - `1a1ccad` docs: revise stage 1 plan after review (kế hoạch chặng 1 sửa sau vòng soát của nó, của phiên điều phối; sửa cả một dòng của bản ghi này).
- Pull request #12 merge lúc 2026-12-12T01:57:44Z ở đầu nhánh `1a1ccad`, merge commit `b9fb9df` (`gh pr view 12`). Hai mục trên được bổ sung ngày 2026-12-12 ở [đơn vị 13](13-final-review-fixes.md), theo vòng soát cuối chặng 0.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/12>

CI trên commit `18cd892`: `check` đạt (2 phút 0 giây), `gitleaks` đạt (11 giây), [run 48905820059](https://github.com/TungPH7/wallet-platform/actions/runs/48905820059).

```text
$ gh pr checks 12 --watch --interval 15
check  pass  2m0s  https://github.com/TungPH7/wallet-platform/actions/runs/48905820059/job/150408332767
gitleaks  pass  11s  https://github.com/TungPH7/wallet-platform/actions/runs/48905820059/job/150408333040
```

CI trên commit `56c3113`: `check` hỏng, [run 48906145752](https://github.com/TungPH7/wallet-platform/actions/runs/48906145752):

```text
$ gh run view 48906145752 --log-failed | grep MD010
changes/stage-0/units/12-close-stage.md:22:6 error MD010/no-hard-tabs Hard tabs [Column: 6]
changes/stage-0/units/12-close-stage.md:22:11 error MD010/no-hard-tabs Hard tabs [Column: 11]
```

CI trên commit `2229a28`: `check` đạt (1 phút 53 giây), `gitleaks` đạt (7 giây), [run 48906276515](https://github.com/TungPH7/wallet-platform/actions/runs/48906276515).

Kế hoạch chặng 1 do phiên điều phối viết và thêm vào cùng pull request này ở một commit sau: [changes/stage-1/plan.md](../../stage-1/plan.md), 31 đơn vị review chia theo bốn tuần, chờ chủ dự án duyệt.

## What changed and why

- **Step 1, tiêu chí xong của chặng 0 trên bản clone mới.** Clone repo công khai vào một thư mục thử ngoài repo và chạy `bash scripts/check.sh` không đặt `NX_BASE`. Hai lần chạy, cả hai thoát 0 (mục Evidence). Lần một lấy 51 trên 55 task của Nx và bước build trang tài liệu từ cache của Nx, vì Nx 24.1.1 lưu cache theo người dùng, dùng chung giữa mọi bản clone của cùng repo trên một máy. Lần hai clone lại và đặt `NX_SKIP_NX_CACHE=true` để mọi task chạy thật. Đây là phát hiện về chất lượng bằng chứng, không phải lỗi.
- **Step 2, `STATUS.md` phủ đủ yêu cầu gốc.** Chạy lại vòng lặp của Task 6 trên `docs/_manifest.yaml` và `docs/STATUS.md` hiện tại: không thiếu slug nào, 122 slug.
- **Step 3, [`changes/stage-0/stage-record.md`](../stage-record.md).** Mỗi đơn vị một dòng; các mục của thiết kế 11.3 (mục nào phụ thuộc giờ của chủ dự án hay ngày đóng chặng thì ghi "chưa tính được", kèm lý do và công thức); mục "Chặng 0 chưa đóng"; số đo ổ đĩa; danh sách điều chủ dự án cần quyết; những điều chặng 0 cho thấy làm thay đổi các chặng sau.
- **Step 4, bảy trang quyết định 0018 đến 0024**, trạng thái `proposed`, ngày 2026-12-12. Mỗi trang có các phương án kèm ưu nhược có nguồn, phần Confirmation là kiểm tra cụ thể của chặng 1, và mục More Information ghi mọi nguồn cùng ngày đọc. Không trang nào nói phương án được chọn đã được kiểm chứng; điều chưa xác nhận được ghi rõ trong trang.
  - [0018](../../../docs/architecture/09-decisions/0018-keycloak-realm-per-tenant.md), mô hình tenant trong Keycloak. Phương án: mỗi tenant một realm; một realm với Organizations. Đề xuất: **mỗi tenant một realm**; cổng API nhận diện tenant theo issuer của token.
  - [0019](../../../docs/architecture/09-decisions/0019-ui-login-through-nextjs-server.md), đường đăng nhập của giao diện. Phương án: phía server của Next.js làm OAuth client (mẫu BFF của RFC 10017); cổng API làm OAuth client (`oauth2Login()` và `TokenRelay`); trình duyệt làm client công khai (`keycloak-js`). Đề xuất: **phía server của Next.js**, token không tới trình duyệt.
  - [0020](../../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md), lược đồ sự kiện và schema registry. Phương án: Protobuf, Avro, JSON Schema; Confluent, Apicurio; các chế độ tương thích. Đề xuất: **Protobuf, Confluent Schema Registry, `BACKWARD_TRANSITIVE`**, với điều kiện chạy thử `pact-js` với plugin Protobuf ở đầu chặng 1 (dự phòng: JSON Schema). Trang ghi thiết kế tự mâu thuẫn về chặng của registry (mục 7.6, 12.2, 14 và 0010) và để chủ dự án chọn chặng.
  - [0021](../../../docs/architecture/09-decisions/0021-lightweight-kubernetes-k3s-and-k3d.md), bản phân phối K8s gọn nhẹ. Phương án: k3s và k3d; kind; minikube; MicroK8s. Đề xuất: **k3s trên EC2, k3d trên máy**, cùng phiên bản k3s.
  - [0022](../../../docs/architecture/09-decisions/0022-gateway-api-traefik-bundled-with-k3s.md), bản cài Gateway API ở lớp biên. Phương án: Traefik có sẵn trong k3s; Envoy Gateway; NGINX Gateway Fabric. Đề xuất: **Traefik có sẵn trong k3s**; trang ghi điểm chưa khớp giữa bản Traefik đi kèm k3s và bản có báo cáo conformance cho Gateway API v1.7.0.
  - [0023](../../../docs/architecture/09-decisions/0023-terraform-for-infrastructure-as-code.md), Terraform hay OpenTofu. Đề xuất: **Terraform**, vì danh sách kỹ năng ghi tên nó và điều khoản dùng thêm của BUSL 1.1 cho phép việc dùng ở đây; OpenTofu là lựa chọn thay nếu chủ dự án đặt nặng giấy phép mã nguồn mở.
  - [0024](../../../docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md), bảng giá theo giờ ở Singapore. Phương án: t3a.xlarge, t3.xlarge, t4g.xlarge, m7i.xlarge. Đề xuất: **t3a.xlarge** (0,1888 USD mỗi giờ), đặt chế độ tín dụng CPU rõ ràng. Trang đề xuất trả địa chỉ IPv4 công khai cuối mỗi buổi, khác danh sách khoản thường trực của thiết kế mục 7.2, và hỏi chủ dự án. Ví dụ, nếu trả địa chỉ mỗi buổi: một buổi 4 giờ 0,9921 USD, khoản thường trực 0,825 USD mỗi tháng, 9 buổi trước cảnh báo 50% và 19 buổi trước mức 100%. Nếu giữ một địa chỉ cả tháng (tháng 30 ngày, 720 giờ): một buổi 0,9721 USD, khoản thường trực 4,425 USD mỗi tháng, 5 buổi trước cảnh báo 50% và 16 buổi trước mức 100%.
  - Không lựa chọn nào trong bảy lựa chọn đã được thiết kế hay một trang quyết định chốt sẵn. Thiết kế mục 7.5 ghi "Terraform là chính" nhưng mục 14 để ngỏ "Terraform hay OpenTofu"; 0023 ghi rõ chỗ này.
- **[`docs/architecture/04-solution-strategy.md`](../../../docs/architecture/04-solution-strategy.md).** Thêm bảy dòng theo đúng dạng các dòng có sẵn: một câu quyết định và liên kết. Yêu cầu của phiên điều phối là đánh dấu trạng thái đề xuất "như các dòng của 0009 và 0017"; các dòng đó không ghi trạng thái (đầu trang ghi trạng thái nằm ở trang quyết định), nên các dòng mới cũng không ghi. Trạng thái `proposed` nằm ở phần khai báo của từng trang.
- **`mise exec -- pnpm docs:gen`** sinh lại `docs/architecture/09-decisions/README.md`.

### Ba chỗ sửa theo yêu cầu của phiên điều phối

1. `changes/00-overall/design.md` mục 9.2 điều 4: "khoảng 12 nhóm" thành "15 nhóm" (đếm: 15 thư mục trong `docs/topics/` và 15 giá trị `group:` khác nhau).
2. `changes/00-overall/design.md` mục 9.3, dòng "Kiến trúc hệ thống": cột công cụ "Structurizr DSL, qua MCP server chính thức" thành "Structurizr DSL, kiểm và xuất bằng Structurizr CLI chạy trong Docker qua `scripts/c4.sh`". Câu "Chưa cài MCP server nào; việc cài cần chủ dự án đồng ý." giữ nguyên.
3. `changes/stage-0/plan.md`: thêm một ghi chú ở đầu Phụ lục A: Task 6 đăng ký 111 trang kiến thức và 122 trang tổng cộng, liên kết tới [bản ghi đơn vị 06](06-register-topics.md). Các dòng 110 và 121 khác của kế hoạch giữ nguyên.

### Câu chữ cũ thấy được, không sửa

- [0012](../../../docs/architecture/09-decisions/0012-diagram-tooling.md) chép lại bảng của thiết kế mục 9.3, trong đó dòng C4 vẫn là "Structurizr DSL, qua MCP server chính thức", nay khác thiết kế đã sửa.
- Kế hoạch chặng 0 còn ghi 110 trang kiến thức và 121 trang ở Task 6 Step 2 (dòng 645), Task 6 Step 5 (dòng 685) và tiêu đề Phụ lục A (dòng 1021) (giữ nguyên theo yêu cầu; ghi chú mới ở đầu Phụ lục A giải thích).
- Thiết kế mục 3 ghi "Chặng 0 đo dung lượng thật sau khi kéo đủ image của chặng 1 và ghi lại, kèm lệnh dọn định kỳ"; kế hoạch chặng 0 không có bước này và chặng 0 không làm ([stage-record.md](../stage-record.md)).
- [0010](../../../docs/architecture/09-decisions/0010-load-and-contract-testing-tools.md) ghi trang tiến hoá lược đồ của Confluent không mở được lúc đối chiếu; lần này mở được, và 0020 dẫn nội dung của nó.
- Gói `kafkajs`, client Kafka phổ biến cho Node, có bản mới nhất 2.2.4 phát hành 2023-02-27 (registry npm, đọc ngày 2026-12-12). Đây là quan sát cho việc chọn client Kafka của service thông báo ở chặng 1, chưa có trang quyết định nào nói về nó.

## Đầu vào cho kế hoạch chặng 1

Phương án đề xuất của từng trang, mỗi trang một dòng (tất cả đang chờ chủ dự án):

- 0018: mỗi tenant một realm Keycloak; cổng API giữ danh sách issuer tin cậy và đối chiếu issuer với tenant của tên miền con.
- 0019: ứng dụng ví Next.js là client bảo mật; phía server giữ token, trình duyệt chỉ có cookie phiên `HttpOnly`, `Secure`, `SameSite`.
- 0020: sự kiện chuyển tiền là message Protobuf; `buf breaking` trong CI; Confluent Schema Registry với `BACKWARD_TRANSITIVE`; lần thử `pact-js` với plugin Protobuf ở đầu chặng.
- 0021: k3d trên máy, k3s trên EC2, cùng phiên bản k3s ghim.
- 0022: bật nhà cung cấp Gateway API của Traefik có sẵn trong k3s; `Gateway` với listener wildcard, `HTTPRoute` tới Spring Cloud Gateway.
- 0023: Terraform, khoá phiên bản bằng mise, `fmt` và `validate` trong CI.
- 0024: máy t3a.xlarge ở Singapore, chế độ tín dụng CPU đặt rõ; địa chỉ IPv4 công khai trả lại cuối mỗi buổi (chờ chủ dự án, câu hỏi 5); đọc lại bảng giá trước buổi dựng đầu.

Câu hỏi cho chủ dự án, mỗi câu kèm một mặc định đề xuất (mặc định là của người viết bản ghi, chưa được duyệt):

1. **Mở ví và số dư cho hai người dùng nạp sẵn** ([PRD](../../../docs/features/prd.md), IT-01, IT-03, IT-04). Mặc định: mỗi người dùng nạp sẵn có một ví; số dư mở đầu được ghi bằng một bộ bút toán kép từ một tài khoản hệ thống của tenant dành cho tiền thử, nạp bằng migration dữ liệu mẫu, không ghi thẳng con số số dư. Lý do: sổ cái chỉ-ghi-thêm và tổng nợ bằng tổng có ngay từ chặng 1 (thiết kế mục 12.2, 6.3). Số tiền là giá trị của dữ liệu mẫu, không viết cứng trong code.
2. **Tenant thứ hai là dữ liệu của test hay dữ liệu nạp sẵn** ([PRD](../../../docs/features/prd.md), IT-11, IT-17). Mặc định: dữ liệu của test, tạo trong test tích hợp và E2E (realm Keycloak thứ hai và dữ liệu sổ cái của nó); lát hằng ngày chỉ nạp một tenant như mục 12.2 ghi.
3. **Schema registry thuộc chặng nào** ([0020](../../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md)). Mặc định: chạy từ chặng 1, vì chuyển sang dùng registry về sau là đổi định dạng message trên topic. Phương án khác: chặng 1 chỉ dùng `buf breaking` và Pact, registry vào ở chặng 3.
4. **Đường đăng nhập của giao diện** ([0019](../../../docs/architecture/09-decisions/0019-ui-login-through-nextjs-server.md)). Mặc định: phía server của Next.js làm OAuth client, như 0019.
5. **Địa chỉ IPv4 công khai: trả cuối mỗi buổi hay giữ cả tháng** ([0024](../../../docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md)). Thiết kế mục 7.2 xếp địa chỉ IP công khai vào khoản thường trực. Mặc định: trả cuối mỗi buổi, vì giữ cả tháng tốn 0,005 × 720 = 3,60 USD (18% ngân sách) và thiết kế không nêu điều gì ở chặng 1 cần địa chỉ cố định giữa hai buổi; đổi lại, mỗi buổi phải trỏ lại bản ghi DNS, và ảnh hưởng tới DNS và chứng chỉ TLS chặng 1 xác nhận.

## Evidence

### Step 1: bản clone mới, lần một (có cache của Nx)

Commit được clone: `49098133d32f434b64646802534bb05b1f1e00c1`, "Merge pull request #11 from TungPH7/stage-0/11-docs-site" (đầu `main` lúc chạy). Thư mục thử nằm ngoài repo; đường dẫn của nó được thay bằng `<thư mục thử>`.

```text
$ start=$(date +%s); date -u +%Y-%m-%dT%H:%M:%SZ
2026-12-11T23:45:49Z
$ git clone https://github.com/TungPH7/wallet-platform.git <thư mục thử>
$ cd <thư mục thử> && git log -1 --format='%H %s'
49098133d32f434b64646802534bb05b1f1e00c1 Merge pull request #11 from TungPH7/stage-0/11-docs-site
$ unset NX_BASE; bash scripts/check.sh > fresh-check.log 2>&1; echo "exit=$? elapsed=$(( $(date +%s) - start ))s"
exit=0 elapsed=80s
```

Các dòng `==` của `fresh-check.log`, theo thứ tự, và dòng kết quả của từng bước:

```text
== tools: mise install --locked
== dependencies: pnpm install --frozen-lockfile
== public safety: self-test
self-test passed: 10 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
Linting: 204 files
Summary: 0 issues in 0 files
== nx: lint, typecheck, test (all projects)
 NX   55 tasks: 55 succeeded, 51 cached
  Cache:             51/55 hit (93%)
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 41 other pages, 25 generated files up to date
== c4: diagrams match the Structurizr model
c4.sh: docs/architecture/c4-views.md matches the model
== docs site: build
 NX   1 task: 1 succeeded, 1 cached
  Cache:             1/1 hit (100%)
== all checks passed
```

Thời gian 80 giây gồm cả lần clone. Bản clone mới vẫn lấy kết quả từ cache: Nx lưu cache ở thư mục dùng chung `~/.nx/<id>/cache`, với `<id>` định danh workspace; trong mã của Nx 24.1.1 (`dist/src/utils/workspace-id.js` và `dist/src/utils/cache-directory.js` của gói `nx`), mã này tính từ `domain/slug` của remote git, nên mọi bản clone của cùng repo trên cùng máy dùng chung một cache. Nguồn: trang biến môi trường của Nx, <https://nx.dev/docs/reference/environment-variables>, đọc ngày 2026-12-12 (`NX_CACHE_DIRECTORY`: "The cache for task outputs is stored in a shared `~/.nx/<id>/cache` directory by default, where the id identifies the workspace"; `NX_SKIP_NX_CACHE`: "Rerun the tasks even when the results are available in the cache"). Vì vậy chạy lần hai.

### Step 1: bản clone mới, lần hai (không dùng cache của Nx)

```text
$ start=$(date +%s); date -u +%Y-%m-%dT%H:%M:%SZ
2026-12-11T23:49:18Z
$ rm -rf <thư mục thử>; git clone https://github.com/TungPH7/wallet-platform.git <thư mục thử>
$ cd <thư mục thử> && git log -1 --format='%H %s'
49098133d32f434b64646802534bb05b1f1e00c1 Merge pull request #11 from TungPH7/stage-0/11-docs-site
$ unset NX_BASE; NX_SKIP_NX_CACHE=true bash scripts/check.sh > fresh-check-nocache.log 2>&1; echo "exit=$? elapsed=$(( $(date +%s) - start ))s"
exit=0 elapsed=206s
```

```text
== tools: mise install --locked
mise ████████████████ 6/6 · installed 0 tools · 6 already installed in 10ms
== dependencies: pnpm install --frozen-lockfile
Done in 12.1s using pnpm v11.8.0
== public safety: self-test
self-test passed: 10 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
Linting: 204 files
Summary: 0 issues in 0 files
== nx: lint, typecheck, test (all projects)
 NX   55 tasks: 55 succeeded
  Run duration:      15.4s
  Cache:             Skipped (--skip-nx-cache)
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 41 other pages, 25 generated files up to date
== c4: diagrams match the Structurizr model
c4.sh: docs/architecture/c4-views.md matches the model
== docs site: build
 NX   1 task: 1 succeeded
  Run duration:      2m 19s
  Cache:             Skipped (--skip-nx-cache)
== all checks passed
```

Lần này mọi task của Nx và bước build trang tài liệu chạy thật. Hai điều vẫn dùng lại thứ có sẵn trên máy, không phải cache của Nx: công cụ của mise đã cài (6 công cụ "already installed") và gói của pnpm lấy từ kho chung của pnpm. Bước `java: format check` in cảnh báo `sun.misc.Unsafe` của thư viện Spotless trên Java 25; bước vẫn qua. Kết luận Step 1: tiêu chí xong của chặng 0 (`check.sh` thoát 0 trên bản clone mới) đạt ở cả hai lần.

### Step 2: `STATUS.md` phủ đủ yêu cầu gốc

Chạy trên nhánh này, cùng vòng lặp của Task 6:

```text
$ grep -oE '^\s+- [a-z0-9-]+' docs/_manifest.yaml | sed 's/.*- //' | while read -r s; do grep -q "\`$s\`" docs/STATUS.md || echo "MISSING $s"; done; echo "exit=$?"
exit=0
$ grep -oE '^\s+- [a-z0-9-]+' docs/_manifest.yaml | wc -l
122
$ grep 'Tổng cộng' docs/STATUS.md
Tổng cộng 122 trang: 111 trang kiến thức và 11 lab.
```

Không in dòng `MISSING` nào: cả 122 slug có trong `docs/STATUS.md`. Bảng đối chiếu mục của yêu cầu gốc với slug nằm ở [bản ghi đơn vị 06](06-register-topics.md); `docs/_manifest.yaml` không đổi từ đơn vị 06.

Đếm nhóm cho chỗ sửa thứ nhất:

```text
$ ls -d docs/topics/*/ | wc -l
15
$ grep -h '^group:' docs/topics/*/*.md | sort -u | wc -l
15
```

### Chỗ trống ổ đĩa

Lệnh, kết quả và đối chiếu với ngưỡng ở [stage-record.md](../stage-record.md), mục "Chỗ trống ổ đĩa": ổ hệ thống, cũng là ổ chứa dữ liệu Docker, dưới cả hai ngưỡng 15 GB và 35 GB; cổng chỗ trống của chặng 1 không đạt. Số đo được giữ ngoài repo theo quyết định của chủ dự án ngày 2026-12-12 ([đơn vị 14](14-generalize-owner-info.md)).

### Kiểm tra trên nhánh

Chạy trước commit đầu tiên của nhánh, khi mọi file của đơn vị đã có:

```text
$ bash scripts/check.sh
exit=0 elapsed=101s
```

```text
== tools: mise install --locked
== dependencies: pnpm install --frozen-lockfile
== public safety: self-test
self-test passed: 10 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
Linting: 213 files
Summary: 0 issues in 0 files
== nx: lint, typecheck, test (all projects)
 NX   55 tasks: 55 succeeded, 51 cached
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 48 other pages, 25 generated files up to date
== c4: diagrams match the Structurizr model
c4.sh: docs/architecture/c4-views.md matches the model
== docs site: build
 NX   1 task: 1 succeeded
  Run duration:      36.6s
== all checks passed
```

Trang web tài liệu build được với bảy trang quyết định mới (bước `docs site: build` không lấy từ cache vì `docs/` đổi).

### Sửa theo vòng soát 1

Vòng soát độc lập của đơn vị này nêu hai điểm Important; cả hai được sửa.

1. **0024 bỏ địa chỉ IP công khai khỏi khoản thường trực mà không nói.** Thiết kế mục 7.2 xếp "địa chỉ IP công khai" vào khoản thường trực mỗi tháng; 0024 tính địa chỉ theo buổi và để khoản thường trực 0,825 USD không có nó, nên số "khoảng 19 buổi" chỉ đúng với cách tính đó. Đã sửa [0024](../../../docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md):
   - Mục Decision Outcome nói rõ việc trả địa chỉ cuối mỗi buổi là đề xuất khác thiết kế mục 7.2, lý do (3,60 USD mỗi tháng; thiết kế không nêu điều gì ở chặng 1 cần địa chỉ cố định giữa hai buổi), hệ quả (mỗi buổi trỏ lại bản ghi DNS; ảnh hưởng tới DNS và chứng chỉ TLS ghi là chặng 1 xác nhận), và câu hỏi cho chủ dự án.
   - Mục ví dụ có bảng hai cách. Tháng 30 ngày, 720 giờ, như cách tính EBS của trang. (a) Trả địa chỉ mỗi buổi: thường trực 0,825 USD mỗi tháng; một buổi 0,9921 USD; trước cảnh báo 50%: (10 − 0,825) / 0,9921 ≈ 9,25, tức 9 buổi; trước 100%: (20 − 0,825) / 0,9921 ≈ 19,33, tức 19 buổi. (b) Giữ một địa chỉ cả tháng: thường trực 0,825 + 0,005 × 720 = 4,425 USD mỗi tháng; một buổi 0,9921 − 0,0200 = 0,9721 USD; trước cảnh báo 50%: (10 − 4,425) / 0,9721 ≈ 5,73, tức 5 buổi; trước 100%: (20 − 4,425) / 0,9721 ≈ 16,02, tức 16 buổi.
   - Mục khoản vẫn tính tiền, Consequences và Confirmation theo hai cách.
   - Bản ghi này: dòng 0024 ở mục What changed and why, dòng 0024 ở mục đầu vào, và câu hỏi 5 cho chủ dự án. [04-solution-strategy.md](../../../docs/architecture/04-solution-strategy.md) không ghi con số nên không đổi.
2. **Danh sách "Chủ dự án cần quyết" của [bản ghi chặng](../stage-record.md) thiếu.** Đã đọc lại bản ghi đơn vị 01 đến 11 và mục "Thiết kế chưa quyết" của PRD. Danh sách nay có một mục cho mỗi đơn vị có danh sách gửi chủ dự án (05, 07, 09, 10, 11, kèm 0009, 0012, 0014, 0017), một mục cho PRD (gồm "chặng nào làm hạn mức và giữ tiền"), và câu hỏi về địa chỉ IPv4 ở mục đầu vào của chặng 1. Đơn vị 04, 06, 08 không có danh sách gửi chủ dự án, nên không có mục.

Kiểm tra sau khi sửa, trước commit:

```text
$ bash scripts/check.sh
exit=0 elapsed=177s
== tools: mise install --locked
== dependencies: pnpm install --frozen-lockfile
== public safety: self-test
== public safety: tracked files
== markdown lint
Linting: 214 files
Summary: 0 issues in 0 files
== nx: lint, typecheck, test (all projects)
 NX   55 tasks: 55 succeeded, 51 cached
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 48 other pages, 25 generated files up to date
== c4: diagrams match the Structurizr model
c4.sh: docs/architecture/c4-views.md matches the model
== docs site: build
== all checks passed
```

CI của các commit sau, bổ sung ngày 2026-12-12 ở đơn vị 13 từ `gh run view <run> --json jobs`:

| Commit | `check` | `gitleaks` | Lần chạy |
| --- | --- | --- | --- |
| `7c9c12d` | đạt | đạt | [run 48906678205](https://github.com/TungPH7/wallet-platform/actions/runs/48906678205) |
| `feac0df` | đạt | đạt | [run 48908592434](https://github.com/TungPH7/wallet-platform/actions/runs/48908592434) |
| `d980704` | đạt (106 giây) | đạt (6 giây) | [run 48911091158](https://github.com/TungPH7/wallet-platform/actions/runs/48911091158) |
| `1a1ccad` | đạt (132 giây) | đạt (9 giây) | [run 48914714591](https://github.com/TungPH7/wallet-platform/actions/runs/48914714591) |

## Docs touched

- `docs/architecture/09-decisions/0018-keycloak-realm-per-tenant.md` đến `0024-aws-hourly-prices-singapore.md`: bảy trang mới.
- `docs/architecture/09-decisions/README.md`: sinh lại.
- `docs/architecture/04-solution-strategy.md`: bảy dòng mới.
- `changes/00-overall/design.md`: mục 9.2 điều 4, mục 9.3 dòng "Kiến trúc hệ thống".
- `changes/stage-0/plan.md`: ghi chú ở đầu Phụ lục A.
- `changes/stage-0/stage-record.md`: mới.
- `changes/stage-0/units/12-close-stage.md`: bản ghi này.
- `CLAUDE.md`: hai dòng của bản đồ thư mục cho `changes/stage-0/stage-record.md` và `changes/stage-1/plan.md` (commit `feac0df`).
- `changes/stage-1/plan.md`: mới (commit `feac0df`, sửa ở `1a1ccad`), của phiên điều phối.

## Self-check questions

1. Trong Keycloak, "mỗi tenant một realm" và "một realm có Organizations" khác nhau thế nào ở chỗ: cùng một email đăng ký ở hai tenant thì có bao nhiêu tài khoản? Cổng API biết tenant của token bằng cách nào trong mỗi cách?
2. Vì sao cổng API phải giữ một danh sách issuer tin cậy, thay vì đọc issuer trong token rồi tự tải khoá của issuer đó?
3. RFC 10017 xếp ba mẫu cho ứng dụng trình duyệt theo thứ tự nào về an toàn? Mẫu BFF bảo vệ được gì khi kẻ tấn công chạy được mã trong trang, và không bảo vệ được gì?
4. Chữ "BFF" trong thiết kế (service NestJS GraphQL ở chặng 6) và mẫu "Backend for Frontend" trong RFC 10017 có phải là một không?
5. `BACKWARD`, `BACKWARD_TRANSITIVE`, `FORWARD` khác nhau thế nào? Với `BACKWARD_TRANSITIVE`, nâng bên phát hay bên nghe trước?
6. `buf breaking` và chế độ tương thích của schema registry kiểm cùng một điều ở hai chỗ khác nhau: chỗ nào, lúc nào? Nếu chỉ có một trong hai thì mất gì?
7. Vì sao chạy thử `pact-js` với plugin Protobuf phải làm ở đầu chặng 1, trước khi viết service?
8. k3d và k3s khác nhau thế nào? "Cùng bản phân phối ở hai phía" giống nhau tới đâu và khác nhau ở đâu?
9. Lớp biên Gateway API và Spring Cloud Gateway mỗi lớp làm gì? Vì sao lớp biên phải chuyển nguyên header `Host`?
10. Báo cáo conformance của Gateway API nói gì và không nói gì về bản Traefik đi kèm k3s?
11. Giấy phép BUSL 1.1 của Terraform cấm gì? Dự án này có rơi vào điều cấm đó không?
12. Một buổi dựng AWS 4 giờ tốn bao nhiêu theo 0024, và khoản nào vẫn tính tiền nếu lệnh huỷ quên một tài nguyên?
13. Máy T3 ở chế độ Unlimited và chế độ standard khác nhau thế nào về hiệu năng và về hoá đơn?

## Owner result

Chưa có.

## Review hours

Chưa có.
