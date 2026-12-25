---
title: "Đơn vị 15: xây xong mọi chặng trước, sửa bản ghi cũ và liên kết hỏng"
---

## Unit

- Số và tên: 15, ghi cách làm "xây xong trước, review sau" vào thiết kế và quy tắc; sửa bản ghi đã cũ; sửa liên kết ngoài hỏng.
- Task trong kế hoạch: không có task riêng trong `changes/stage-0/plan.md`. Đơn vị này áp quyết định của chủ dự án ngày 2026-12-26.
- Nhánh: `stage-0/15-build-first-mode`, tạo từ `main` ở commit `a39d619` (merge của pull request #14).
- Các commit: ghi ở mục [Commit và CI](#commit-và-ci).

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/15>. Commit và kết quả CI ở mục [Commit và CI](#commit-và-ci).

## What changed and why

### A. Quyết định của chủ dự án ngày 2026-12-26

Trang quyết định [0027](../../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md) ghi đủ 12 điểm, ba phương án đã xét và cái giá của phương án được chọn. Lý do: chủ dự án muốn hệ thống được xây xong trước, rồi review và học theo từng chặng sau. Các file khác sửa theo trang đó:

- Thiết kế tổng: mục 1, 2.3 điểm 6, 3, 7.2, 10.1 đến 10.3, 11.1 đến 11.4, 13, 15, và một dòng trong "Sửa sau khi duyệt". Ngưỡng ổ đĩa, phạm vi, thứ tự chặng và "không cắt gì khi trễ" giữ nguyên.
- `CLAUDE.md` và [Làm việc cùng agent](../../../docs/how-to/work-with-the-agent.md): hai trạng thái, điểm dừng sau chặng 1, tag và hướng dẫn học, các việc vẫn phải hỏi chủ dự án, cách xử lý một kiểm tra không cho kết quả mong đợi.
- Kế hoạch chặng 1: mục trạng thái, lựa chọn 15, 16, 17, 21, Global Constraints (thêm mục "Dừng và báo"), Task 1, 2, 3, 10, 11, 16, 18, 26 đến 31.
- Trang quyết định đã có: ghi chú có ngày trỏ tới 0027 ở 0004, 0015, 0018, 0020.
- arc42 mục 1, 2, 4 và PRD: câu về review và quy tắc mới.

Mẫu `changes/_templates/review-unit.md` không đổi: nó không nói việc nào phải chờ chủ dự án.

**Trần AWS không đổi.** Trần 20 USD mỗi tháng của thiết kế mục 7.2 giữ nguyên, nên giá, phép tính và số buổi của 0024 không đổi. Lần sửa đầu của đơn vị này ghi trần 10 USD, và chủ dự án rút lại cùng ngày.

### B. Bản ghi đã cũ

- [Bản ghi chặng 0](../stage-record.md): đơn vị 13 và 14 đã merge (kèm CI của commit đầu nhánh lúc merge), CI trên `main` sau hai lần merge đó, các mốc thời gian, mục "Chặng 0 chưa đóng" viết lại theo 0027, một dòng đo ổ đĩa ngày 2026-12-26, mục mới "Quyết định của phiên điều phối", dòng của đơn vị này.
- [Bản ghi đơn vị 14](14-generalize-owner-info.md): thêm ba file còn thiếu ở "Docs touched" (theo `git show --stat e61af78`), quy tắc số giờ mỗi tuần ở "Điều 10", số file có lệnh `Get-PSDrive C,D` là bốn, câu cũ về phiên bản mise. Câu "mười chỗ sót nhỏ" bỏ con số: danh sách có tám gạch đầu dòng, vài gạch gộp nhiều chỗ, nên đếm ra chín hay hơn tuỳ cách tách.
- Quy tắc dán lệnh và kết quả ở `CLAUDE.md` và ở Global Constraints của kế hoạch chặng 1 nay trỏ tới ngoại lệ cho số đo của máy.

**Quyết định của phiên điều phối (điểm 10 của 0027), số phiên bản.** Bỏ số phiên bản của phần mềm chỉ cài trên máy (gh, git, mise) khỏi các dòng dẫn nguồn ở kế hoạch chặng 0, 0021, 0023, 0026 và `setup-machine.md`; giữ nguồn là lệnh nào và ngày tra. Lý do: quyết định của chủ dự án ngày 2026-12-12 về thông tin của máy. Cái giá nếu sai: người đọc không biết câu trích đến từ bản nào của công cụ và phải chạy lại lệnh. Ngày tra của 0021 và 0023 nằm ở dòng đầu danh sách nguồn (2026-12-12); 0026 thiếu ngày ở lần sửa đầu, vòng sửa 1 đã thêm.

### C. Workflow `links`

Hai lần chạy theo lịch [49363211021](https://github.com/TungPH7/wallet-platform/actions/runs/49363211021) và [50777465988](https://github.com/TungPH7/wallet-platform/actions/runs/50777465988) hỏng vì cùng 10 liên kết.

- **2 liên kết tới nhánh đã xoá** (bản ghi đơn vị 09 và 10): nay trỏ tới commit đầu nhánh lúc merge.
- **1 liên kết tới npmjs.com** (0009), trang web từ chối công cụ kiểm: thay bằng siêu dữ liệu của đúng phiên bản đó trong registry npm.
- **7 liên kết tài liệu Apicurio 3.4.x** (0020): URL giữ nguyên, vì ngày 2026-12-26 cả bảy trả 200. Header `Last-Modified` của trang mục lục là 2026-12-22, sau cả hai lần chạy hỏng, khớp với việc trang được đăng lại; nguyên nhân 404 trước đó không xác nhận được. Năm câu mà 0020 trích từ tài liệu này vẫn còn (lệnh ở mục Evidence), nên căn cứ của quyết định không đổi. Trang ghi thêm ngày đọc lại.

Không thêm ngoại lệ nào và không sửa workflow. `docs/how-to/run-checks.md` nay ghi ai đọc kết quả hằng tuần.

### Vòng sửa 1, sau vòng soát độc lập

1. **Đầu chặng không chờ chủ dự án.** Thiết kế mục 10.2 và bảng vòng đời ở `work-with-the-agent.md` vẫn bắt đầu mỗi chặng bằng việc trao đổi với chủ dự án, trái với điểm 1 của 0027. Nay agent liệt kê câu hỏi còn mở, chọn câu trả lời trong phạm vi thiết kế, ghi câu đáng kể thành trang `proposed` rồi làm tiếp.
2. **Bỏ cổng thừa ở Task 1 của chặng 1** (quyết định của phiên điều phối). Step 1 từng đòi chặng 0 có hướng dẫn học và tag `stage-0-built`. Nay nó chỉ đọc bản ghi chặng 0; hai điều kiện trước đơn vị này (review chặng 0, duyệt kế hoạch) đã được 0027 rút, nên cổng duy nhất là chỗ trống ổ đĩa ở Step 2. Lý do: quyết định của chủ dự án chỉ bỏ bớt điều kiện của chặng 1; hướng dẫn và tag do một đơn vị riêng làm. Cái giá nếu sai: chặng 1 có thể bắt đầu khi chặng 0 chưa có hướng dẫn học; giá thấp, vì hướng dẫn là tài liệu về phần việc đã merge.
3. **Bằng chứng cho năm câu trích của Apicurio:** thêm lệnh và kết quả ở mục [Liên kết đã sửa](#liên-kết-đã-sửa).
4. **Ngày tra ở 0026:** 2026-12-12. Khi trang được viết (commit `096cbd1`), dòng nguồn về git nằm dưới tiêu đề "Nguồn, đọc ngày 2026-12-12".
5. **Hai yêu cầu gửi chủ dự án ở chặng 1.** Giá trị của bản ghi NS chỉ có sau khi Task 27 tạo vùng Route 53, nên nó và phần cập nhật chính sách IAM (nếu có) là yêu cầu thứ hai; Task 28 kiểm bản ghi NS trước khi dựng. "Một yêu cầu mỗi chặng" ở điểm 9 của 0027, thiết kế mục 10.3 và 15, và `CLAUDE.md` thành "gom lại, ít yêu cầu nhất có thể mỗi chặng". Đây là cách phiên điều phối đọc điểm đó.
6. **Trần AWS về lại 20 USD** ở mọi chỗ lần sửa đầu đã đổi, theo xác nhận của chủ dự án ngày 2026-12-26. 0007, 0024 và trang tính năng chuyển tiền nội bộ về đúng nội dung trên `main`.

### Chủ dự án cần biết

- Một chỗ trong 0027 là cách đọc của người viết: "không cần tôi approve" nghĩa là báo trước buổi đầu và báo lại sau mỗi buổi.
- Hướng dẫn học và tag của chặng 0 chưa có; một đơn vị riêng làm chúng, và chúng không chặn chặng 1.

## Evidence

Ngày chạy: 2026-12-26, Git Bash trên Windows 10, Docker Desktop đang chạy.

### Quy tắc cũ không còn ở phần quy tắc hiện hành

Các lệnh bỏ qua chính bản ghi này (`$X` là `:!changes/stage-0/units/15-build-first-mode.md`).

```text
$ git grep --untracked -c '10 USD' -- . "$X"
changes/00-overall/design.md:1
docs/architecture/09-decisions/0007-kubernetes-on-ec2-then-eks.md:1
docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md:3
$ git grep --untracked -c 'review kịp' -- . "$X"; echo "exit=$?"
exit=1
$ git grep --untracked -c 'chờ chủ dự án duyệt' -- . "$X"
changes/00-overall/design.md:2
changes/stage-0/plan.md:1
changes/stage-0/stage-record.md:1
changes/stage-0/units/12-close-stage.md:1
changes/stage-1/plan.md:1
docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md:2
docs/how-to/work-with-the-agent.md:1
$ git grep --untracked -c 'có mặt' -- . "$X"
changes/00-overall/design.md:2
changes/stage-1/plan.md:1
docs/architecture/09-decisions/0004-local-slices-and-on-demand-aws.md:1
docs/architecture/09-decisions/0006-two-layer-api-gateway.md:1
docs/architecture/09-decisions/0007-kubernetes-on-ec2-then-eks.md:1
docs/architecture/09-decisions/0010-load-and-contract-testing-tools.md:1
docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md:1
docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md:1
docs/architecture/context-map.md:1
$ git grep --untracked -c '9 đơn vị' -- . "$X"
changes/stage-0/units/14-generalize-owner-info.md:2
docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md:1
$ git grep --untracked -c -E '2026\.12\.4|2\.103\.3|2\.52\.0|npmjs\.com/package/@nx|blob/stage-0/' -- . "$X"; echo "exit=$?"
exit=1
```

Giải thích các dòng còn khớp:

- `10 USD`: không dòng nào là trần. Thiết kế và 0007 có giá "0,10 USD" mỗi giờ của control plane EKS. 0024 có mức cảnh báo 50% của trần 20 USD (hai dòng) và giá "0,10 USD" mỗi ngày của ngân sách có hành động (một dòng). Trong chính bản ghi này, cụm đó chỉ có ở câu nói về trần đã rút, ở lệnh tìm và ở phần giải thích này.
- `chờ chủ dự án duyệt`: ở thiết kế, bản ghi chặng 0, kế hoạch chặng 1, 0027 và `work-with-the-agent.md`, cụm này đứng sau chữ "không" hoặc "không phải", hay tả quy tắc cũ ở phần bối cảnh của 0027; kế hoạch chặng 0 và bản ghi đơn vị 12 là lịch sử.
- `có mặt`: dòng "Sửa sau khi duyệt" của thiết kế, dòng cập nhật của 0004 và điểm 8 của 0027 nói quy tắc cũ đã được thay; các dòng khác dùng cụm này theo nghĩa "tồn tại" (mặt gRPC, trang quyết định, mã lỗi).
- `9 đơn vị`: bản ghi đơn vị 14 là lịch sử; 0027 ghi nó đã rút.

### Liên kết đã sửa

```text
$ B=https://www.apicur.io/registry/docs/apicurio-registry/3.4.x
$ for p in index getting-started/assembly-{registry-compatibility-modes,intro-to-registry-rules,installing-registry-docker,confluent-schema-registry-compatibility,registry-sizing-guide,usage-telemetry}; do curl -sI "$B/$p.html" | head -1; done
HTTP/1.1 200 OK
HTTP/1.1 200 OK
HTTP/1.1 200 OK
HTTP/1.1 200 OK
HTTP/1.1 200 OK
HTTP/1.1 200 OK
HTTP/1.1 200 OK
$ curl -sI "$B/index.html" | grep -i last-modified
Last-Modified: Tue, 22 Dec 2026 13:36:45 GMT
$ q() { curl -s "$B/getting-started/assembly-$1.html" | tr '\n' ' ' | sed 's/<[^>]*>//g' | tr -s ' ' | grep -o "$2" | sort -u; }
$ q registry-compatibility-modes 'Where the check cannot prove that a change is compatible, it reports it as incompatible'
Where the check cannot prove that a change is compatible, it reports it as incompatible
$ q intro-to-registry-rules 'does not enforce that rule type'
does not enforce that rule type
$ q installing-registry-docker 'The default embedded H2 configuration is suitable for development and testing only'
The default embedded H2 configuration is suitable for development and testing only
$ q registry-sizing-guide 'Set a memory limit of at least 2Gi'
Set a memory limit of at least 2Gi
$ q usage-telemetry 'disabled by default'
disabled by default
$ curl -sI https://registry.npmjs.org/@nx/maven/24.1.1 | head -1
HTTP/1.1 200 OK
$ R=https://github.com/TungPH7/wallet-platform/blob
$ curl -sI $R/0e4dc2941f54c8467a93e3d4a42e3eab86358c77/docs/architecture/context-map.md | head -1
HTTP/1.1 200 OK
$ curl -sI $R/a821756c86dfba7223c2457e9ab88c1d3af07e9e/docs/architecture/c4-views.md | head -1
HTTP/1.1 200 OK
```

Workflow `links` chạy trên nhánh này ở commit `fc048ed`: đạt, [run 51822895782](https://github.com/TungPH7/wallet-platform/actions/runs/51822895782).

```text
$ gh workflow run links --ref stage-0/15-build-first-mode
$ gh run view 51822895782 --json conclusion --jq .conclusion
success
$ gh run view 51822895782 --log    # bảng tóm tắt của lychee, lược mốc thời gian
Total       | 1098
Successful  | 1098
Timeouts    | 0
Redirected  | 13
Excluded    | 0
Errors      | 0
```

### Chỗ trống ổ đĩa

Dòng ngày 2026-12-26 ở bản ghi chặng là kết quả phiên điều phối đo bằng lệnh ghi ở đó. Đơn vị này không đo lại.

### `check.sh`

Chạy trên cây của commit `fc048ed`, trước khi commit (dòng `==` và dòng kết quả của từng bước; đầu ra khác lược đi). Lần chạy ngay trước đó, khi bản ghi này mới có tiêu đề, build trang web tài liệu thật (`0/1 hit`) và cũng thoát 0.

```text
$ bash scripts/check.sh
== tools: mise install --locked
== dependencies: pnpm install --frozen-lockfile
== public safety: self-test
self-test passed: 54 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
Summary: 0 issues in 0 files
== nx: every package script and Maven module is an Nx target
check-nx-projects: ok, 7 project targets present (3 Maven modules)
== nx: lint, typecheck, test (all projects)
 NX   55 tasks: 55 succeeded, 51 cached
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 50 other pages, 25 generated files up to date
== c4: diagrams match the Structurizr model
c4.sh: docs/architecture/c4-views.md matches the model
== docs site: build
  Cache:             1/1 hit (100%)
== all checks passed
exit=0 elapsed=72s
```

## Commit và CI

Các commit, theo thứ tự:

- `fc048ed` docs: build all stages before owner review and fix stale records (mọi sửa của đơn vị và bản ghi này).
- `f3d69e3` docs: record PR, CI and link check for unit 15 (pull request, kết quả CI và kết quả workflow `links` vào bản ghi này, bản ghi chặng và dòng "Sửa sau khi duyệt" của thiết kế).
- `9439763` docs: apply review fixes for unit 15 (vòng sửa 1).
- Commit sau: kết quả CI của vòng sửa 1 vào bản ghi này.

| Commit | Lần chạy CI | `check` | `gitleaks` |
| --- | --- | --- | --- |
| `fc048ed` | [51822896942](https://github.com/TungPH7/wallet-platform/actions/runs/51822896942) | đạt, 2 phút 17 giây | đạt, 7 giây |
| `f3d69e3` | [51823408502](https://github.com/TungPH7/wallet-platform/actions/runs/51823408502) | đạt, 2 phút 2 giây | đạt, 7 giây |
| `9439763` | [51824887426](https://github.com/TungPH7/wallet-platform/actions/runs/51824887426) | đạt, 2 phút 14 giây | đạt, 7 giây |

Vòng sửa 1: `bash scripts/check.sh` chạy trên cây của `9439763` trước khi commit, dòng cuối `== all checks passed`, `exit=0 elapsed=96s`, trang web tài liệu build thật (`0/1 hit`). Workflow `links` ở `9439763`: đạt, [run 51824887253](https://github.com/TungPH7/wallet-platform/actions/runs/51824887253).

Kết quả CI của commit ghi bảng này xem ở trang pull request.

## Docs touched

- `docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md`: trang mới; mục lục `README.md` sinh lại.
- `changes/00-overall/design.md`, `CLAUDE.md`, `docs/how-to/work-with-the-agent.md`, `changes/stage-1/plan.md`: cách làm mới.
- `docs/architecture/01-introduction-and-goals.md`, `02-architecture-constraints.md`, `04-solution-strategy.md`, `docs/features/prd.md`: câu về review.
- `docs/architecture/09-decisions/0004-…`, `0015-…`, `0018-…`, `0020-…`: ghi chú trỏ tới 0027.
- `docs/architecture/09-decisions/0009-…`, `0020-…`: liên kết ngoài và ngày tra.
- `docs/architecture/09-decisions/0021-…`, `0023-…`, `0026-…`, `docs/how-to/setup-machine.md`, `changes/stage-0/plan.md`: bỏ phiên bản phần mềm của máy.
- `docs/how-to/run-checks.md`: ai đọc kết quả của workflow `links`.
- `changes/stage-0/stage-record.md`, `changes/stage-0/units/09-…`, `10-…`, `14-…`: như mục trên.

## Self-check questions

1. "Đã xây và kiểm chứng" và "Chủ dự án đã review" khác nhau ở điều gì? Nêu một loại lỗi mà vòng soát độc lập và CI bắt được, và một loại chỉ chủ dự án bắt được.
2. Vì sao điểm dừng duy nhất đặt sau chặng 1 mà không sau chặng 4? Nó giới hạn cái giá nào, và không giới hạn cái giá nào?
3. Vì sao học một chặng từ tag `stage-<n>-built` dễ hơn từ `main` khi mọi chặng đã xong?
4. Hàm chặn ngân sách chạy ở 100% của trần. Vì sao nó không thay được việc huỷ sạch sau mỗi buổi dựng?
5. Vì sao liên kết tới một nhánh trên GitHub dễ hỏng còn liên kết tới một commit thì không?

## Owner result

Chưa có.

## Review hours

Chưa có.
