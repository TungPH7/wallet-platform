---
title: "Đơn vị 08: hướng dẫn cho agent, quy trình làm việc, và các trang quyết định từ thiết kế"
---

## Unit

- Số và tên: 08, hướng dẫn cho agent, quy trình làm việc, và các trang quyết định từ thiết kế.
- Task trong kế hoạch: `changes/stage-0/plan.md`, Task 8, Step 1 đến Step 6.
- Nhánh: `stage-0/08-agent-workflow-adrs`, tạo từ `main` ở commit `e11c5d9`.
- Commit:
  - `041c81f` docs: add agent guide, workflow and decision records from the design
  - `0e80fe9` docs: record unit 08 PR and CI evidence
  - commit sửa sau review: docs: align design merge rule and Material for MkDocs status with sources

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/8>, đích là `main`.

## What changed and why

- **`CLAUDE.md` ở gốc repo**, file hướng dẫn cho agent, đọc ở đầu mỗi phiên (119 dòng). Gồm: sản phẩm trong ba câu; mọi dòng của phần Global Constraints trong kế hoạch chặng 0, trừ dòng liệt kê phiên bản được thay bằng chỉ dẫn tới `mise.toml`, `mise.lock`, `package.json` và các `pom.xml` để file không bị cũ khi nâng phiên bản; bốn điều cấm ở thiết kế mục 2.3 (tiền thật, dữ liệu cá nhân thật, mạo danh, tự nhận được cấp phép); quyền của agent và ba giới hạn ở thiết kế mục 10.3, gồm ai merge và khi nào; các lệnh; bản đồ thư mục khớp `git ls-files` hôm nay, thư mục dự kiến ghi riêng; quy trình một đơn vị review; danh sách trang đọc tiếp. File nằm ngoài `docs/` nên không cần phần khai báo.
- **`docs/how-to/work-with-the-agent.md`.** Vòng đời một chặng (trao đổi, thiết kế, kế hoạch, xây, review), đơn vị review gồm gì và khi nào xong (thiết kế mục 10.1), cách chủ dự án review một pull request theo quy tắc merge hiện hành (thiết kế mục 10.3), cách ghi số giờ, và ví dụ thật lấy từ đơn vị 04 với liên kết tới bản ghi và pull request #2. Trang nói rõ cổng "độ phủ test" của mục 10.1 chưa được đo trong `check.sh`, và đơn vị 04 chưa xong theo định nghĩa vì chủ dự án chưa ghi kết quả tự kiểm.
- **`docs/architecture/09-decisions/0000-template.md`.** Mẫu MADR 4.0.0 với các mục mà Task 8 Step 1 liệt kê, mỗi mục một dòng gợi ý tiếng Việt. Tiêu đề "0000. Mẫu trang quyết định (không phải một quyết định)" để mục lục sinh ra không nhầm nó với một quyết định.
- **Mười ba trang quyết định** 0001 đến 0008, 0010, 0011, 0013, 0015, 0016. Mỗi trang ghi lại một quyết định đã có trong thiết kế tổng, không đặt ra quyết định mới. Phần khai báo: `status: accepted`, `date: 2026-12-11` (ngày chủ dự án duyệt thiết kế), `decision-makers: chủ dự án`. Mục Context nói rõ quyết định do chủ dự án chốt hay là lựa chọn của người viết được duyệt cùng tài liệu. Các trang 0006, 0007, 0008, 0010, 0016 và phần chưa xây của 0004, 0005 viết là quyết định kèm chặng sẽ xây, không mô tả mã chưa có. Mục `### Confirmation` chỉ nêu kiểm tra có thật trong repo; chỗ chưa có thì ghi chặng sẽ kiểm lần đầu.
- **Dòng "Chosen option".** Hai trang có sẵn (0009, 0017) viết "Chọn ... vì ..."; các trang mới viết `Chosen option: "...", because ...` như mẫu ở Step 1 của Task 8, giống cách repo giữ nguyên `Good, because` và `Bad, because`. Không sửa 0009 và 0017.
- **Phương án do người viết trang nêu.** Khi thiết kế chỉ ghi phương án được chọn, trang thêm phương án mà chính câu chữ của thiết kế lập luận chống, và ghi rõ đó là cách trình bày của người viết trang. Trang 0010 không làm vậy cho phần đo tải: thiết kế không nhắc công cụ đo tải nào khác, nên trang ghi rõ là không có phương án bị loại cho k6, thay vì tự đặt ra một lý do.
- **Đối chiếu nguồn.** Nguồn ở thiết kế mục 16 được chép vào trang liên quan; ngày 2026-12-12 đọc lại những trang mở được và ghi kết quả đối chiếu ngay trong trang (xem phần Evidence). Nguồn ở mục 16 không mâu thuẫn với thiết kế; một câu không có nguồn ở mục 16 thì sai (Material for MkDocs, dòng dưới). Một câu của thiết kế chưa tìm được nguồn (ngưỡng của k6 không tính gộp khi chạy phân tán); trang 0010 giữ câu đó và ghi là chưa có nguồn.
- **Sửa thiết kế mục 10.3 (sau review).** Câu cũ "Agent merge pull request khi đủ hai điều kiện" lệch với quy tắc đang áp dụng ở phần Global Constraints của kế hoạch. Câu đó được viết lại theo đúng quy tắc: agent làm task không tự merge; phiên điều phối merge bằng merge commit khi vòng soát độc lập đạt và `check`, `gitleaks` qua trên commit mới nhất. `CLAUDE.md` và trang hướng dẫn đã nói đúng điều này, nên không phải sửa.
- **Sửa thiết kế mục 9.2 điểm 12 (sau review).** Câu cũ "Material for MkDocs đã hết hạn bảo trì" sai. Thông báo chính thức (<https://squidfunk.github.io/mkdocs-material/blog/2025/11/05/zensical/>, đọc ngày 2026-12-12) ghi dự án ở chế độ bảo trì, đã ngừng phát triển tính năng, chỉ sửa lỗi nghiêm trọng và lỗ hổng bảo mật "through May 5, 2027". Câu mới trong thiết kế và trong 0011 ghi đúng như vậy. Lý do loại vẫn đứng, vì bảo trì kết thúc trước khi dự án xong.

Bảng nguồn của từng trang:

| Trang | Mục thiết kế | Chủ dự án chốt hay người viết | Phương án do người viết trang nêu |
| --- | --- | --- | --- |
| 0001 | 9.1, 9.2 điểm 8 | Chốt (mục 9) | Chỉ ghi trong `changes/`; khung không có mục phương án |
| 0002 | 4.2 | Chốt | Không |
| 0003 | 4.1 | Chốt | Không |
| 0004 | 4.3, 7.2 | Chốt (4.3, tên miền, ai chạy); người viết (20 USD toàn hoá đơn, Lambda, không demo thường trực, Route 53) | Không |
| 0005 | 4.4 | Chốt | Không |
| 0006 | 6.1 | Chốt ngày 2026-12-11 | Không (thiết kế nêu Kong, APISIX, Envoy Gateway, AWS API Gateway, ingress-nginx) |
| 0007 | 7.2 | Chốt ngày 2026-12-11 | EKS từ chặng 1; chỉ bản gọn nhẹ; kubeadm |
| 0008 | 7.3 | Chốt ngày 2026-12-11 | Jenkins làm đường chính; Jenkins chỉ là lab |
| 0010 | 7.6 | Chốt ngày 2026-12-11 | Không (Spring Cloud Contract có trong thiết kế); đo tải không có phương án bị loại |
| 0011 | 9.1, 9.2 | Chốt (mục 9) | Chia theo chặng; trạng thái ghi tay |
| 0013 | 7.1, 12.1 và Task 2 của kế hoạch | Yêu cầu khoá trong thiết kế đã duyệt; chọn mise ở kế hoạch | Dùng công cụ cài sẵn |
| 0015 | 4.5, 11.3 | Chốt ngày 2026-12-11; thứ tự lùi trong chặng 0 và 1 là của người viết | Không (hạn cứng là quyết định cũ) |
| 0016 | 6.4 | Người viết | Một tên miền chung; danh tính dùng chung |

## Evidence

Ngày chạy: 2026-12-12. Máy cục bộ: Windows 10, Git Bash. Mọi lệnh công cụ chạy qua `mise exec --`.

### Sinh mục lục và kiểm tài liệu

```text
$ mise exec -- pnpm docs:gen
wrote docs/architecture/09-decisions/README.md
wrote docs/how-to/README.md
docs-tools gen: 2 file(s) written, 23 up to date
exit=0
$ mise exec -- pnpm docs:check
docs-tools check: ok, 122 topic and lab pages, 11 features, 30 other pages, 25 generated files up to date
exit=0
```

Mục lục `docs/architecture/09-decisions/README.md` sau khi sinh liệt kê 16 trang: `0000-template.md`, mười ba trang mới, `0009` và `0017`.

### Mỗi trang quyết định có mục phương án đã xét

```text
$ grep -L "## Considered Options" docs/architecture/09-decisions/0*.md
(không in gì)
```

### Mục thiết kế được dẫn có thật

Lấy mọi số mục sau chữ "mục" trong `CLAUDE.md`, trang hướng dẫn và các trang quyết định mới, rồi tìm tiêu đề tương ứng trong `changes/00-overall/design.md`:

```text
ok 1 ok 2.1 ok 2.2 ok 2.3 ok 3 ok 3.1 ok 4.1 ok 4.2 ok 4.3 ok 4.4 ok 4.5 ok 5 ok 5.1 ok 5.3 ok 6.1 ok 6.2 ok 6.3 ok 6.4 ok 7.1 ok 7.2 ok 7.3 ok 7.6 ok 8 ok 9 ok 9.1 ok 9.2 ok 10 ok 10.1 ok 10.2 ok 10.3 ok 11.1 ok 11.2 ok 11.3 ok 12.1 ok 12.2 ok 13 ok 14 ok 16
```

### Không có thông tin về chủ dự án, không có đường dẫn máy

Tìm trong 16 file mới các chuỗi: đường dẫn ổ đĩa và thư mục người dùng, thư mục công cụ của máy, tên tài khoản, và các từ về lịch làm việc, kinh nghiệm, tài khoản. Kết quả còn lại sau khi sửa: dòng ràng buộc "không chứa thông tin về chủ dự án" của `CLAUDE.md`, các câu về mốc "tuần 5", "tuần 13" của lộ trình, và địa chỉ pull request #2 trong trang hướng dẫn (địa chỉ repo công khai, giống các bản ghi đơn vị trước). Ba câu dùng chữ "kinh nghiệm" trong 0007 và 0008 đã được viết lại theo câu chữ của thiết kế. `scripts/check-public-safety.sh` với mọi file đã stage: `public-safety: no violations`.

Mọi file mới ở dạng Unicode NFC và dùng LF (kiểm bằng `node`, so `t === t.normalize("NFC")` và tìm ký tự `\r`): không file nào bị báo.

### Đối chiếu nguồn của thiết kế mục 16

Đọc ngày 2026-12-12; kết quả chi tiết nằm trong mục More Information của từng trang.

| Nguồn | Kết quả |
| --- | --- |
| Trang giá EKS | Khớp: `$0.10 per cluster per hour`, `$0.60 per cluster per hour` khi hỗ trợ mở rộng |
| Trang tạo cụm EKS (`create-cluster.md`) | Không mở được (kết nối bị ngắt); câu "vài phút" chưa đối chiếu |
| Bài ingress-nginx ngày 2025-11-11 | Khớp: "In March 2026, Ingress NGINX maintenance will be halted" |
| Thảo luận Kong số 14405 | Khớp: chưa có phản hồi chính thức |
| Trang so sánh của Pact | Khớp: Spring Cloud Contract dễ tích hợp hơn khi gắn với JVM, nhất là Spring |
| `can-i-deploy` | Khớp: mã thoát 0 khi có kết quả xác minh thành công, 1 khi không |
| k6 gRPC, remote write | Khớp: `k6/net/grpc` là mô-đun lõi; remote write "This is an experimental module" |
| k6-operator README, trang chạy phân tán của k6 | Không nói về ngưỡng khi chạy phân tán; câu của thiết kế chưa có nguồn |
| `buf breaking` | Khớp: nhóm `FILE` chặt nhất và là mặc định |
| oasdiff | Khớp: `--fail-on ERR` thoát mã 1 khi có lỗi; `Tufin/oasdiff` chuyển hướng sang `oasdiff/oasdiff` |
| Hai bài của JetBrains | Mã 403 với công cụ đọc tự động; chưa đối chiếu |
| Trang schema evolution của Confluent | Không mở được; chưa đối chiếu |
| MADR | Khớp với các mục của mẫu và giá trị `status` |
| Thông báo của Material for MkDocs (không có ở mục 16; đọc sau review) | **Lệch**: thiết kế ghi "đã hết hạn bảo trì", trang ghi chế độ bảo trì, sửa lỗi nghiêm trọng tới 2027-05-05. Đã sửa thiết kế mục 9.2 điểm 12 và 0011 |
| Tài liệu mise (`mise-lock`, `exec`, CI) | Dùng cho trang 0013, có trích dẫn |

### Toàn bộ kiểm tra (Step 5)

Mọi file đã stage, trước khi viết phần này của bản ghi. Lược mã màu, dòng `[INFO]` của Maven, và bốn dòng cảnh báo `sun.misc.Unsafe` của Spotless (cùng cảnh báo đã ghi ở 0017; dòng gốc chứa đường dẫn kho Maven của máy).

```text
$ mise exec -- pnpm docs:gen && bash scripts/check.sh
docs-tools gen: 0 file(s) written, 25 up to date
== tools: mise install --locked
mise ████████████████ 6/6 · installed 0 tools · 6 already installed in 20ms
mise all tools are installed
== dependencies: pnpm install --frozen-lockfile
Already up to date
== public safety: self-test
self-test passed: 10 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
Linting: 190 files
Summary: 0 issues in 0 files
== nx: lint, typecheck, test (all projects)
 NX   55 tasks: 55 succeeded, 51 cached
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 30 other pages, 25 generated files up to date
== all checks passed
exit=0
```

### CI trên Linux (commit `041c81f`)

```text
$ gh pr checks 8 --watch
check     pass  27s  https://github.com/TungPH7/wallet-platform/actions/runs/48866263475/job/150270280622
gitleaks  pass  7s   https://github.com/TungPH7/wallet-platform/actions/runs/48866263475/job/150270281240
exit=0
```

Run: <https://github.com/TungPH7/wallet-platform/actions/runs/48866263475>. Log job `check` (lược mã màu và dòng thời gian):

```text
== markdown lint
Linting: 190 files
Summary: 0 issues in 0 files
== nx: lint, typecheck, test (affected since e11c5d90f55b9895cec53e2e8e4ba5f79a0e63a9)
 NX   No tasks were run
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 30 other pages, 25 generated files up to date
== all checks passed
```

Thay đổi chỉ gồm file markdown, nên `nx affected` không chọn task nào.

## Docs touched

- `CLAUDE.md`: mới.
- `docs/how-to/work-with-the-agent.md`: mới.
- `docs/architecture/09-decisions/0000-template.md` và mười ba trang quyết định: mới.
- `docs/architecture/09-decisions/README.md`, `docs/how-to/README.md`: sinh lại bằng `docs:gen`.
- `changes/stage-0/units/08-agent-workflow-adrs.md`: mới, bản ghi này.
- `changes/00-overall/design.md`: mục 10.3 (ai merge) và mục 9.2 điểm 12 (Material for MkDocs) viết lại sau review, như ở phần What changed and why.

## Self-check questions

1. Trang 0006: cổng ứng dụng là Spring Cloud Gateway. Nêu lý do loại từng phương án Kong, Apache APISIX, Envoy Gateway và AWS API Gateway. Vì sao logic ở cổng của hệ thống này được coi là logic nghiệp vụ, và APISIX quay lại dự án ở chặng nào, với vai gì?
2. Trang 0007: vì sao không dùng EKS ngay từ chặng 1, và vì sao không ở lại với bản phân phối gọn nhẹ trên EC2 mãi? Phí control plane của EKS đổi thế nào khi phiên bản K8s rời hỗ trợ chuẩn, và trang yêu cầu gì để tránh khoản đó?
3. Trang 0010: vì sao chọn Pact mà không chọn Spring Cloud Contract? Trong hệ thống như thế nào thì Spring Cloud Contract là lựa chọn hợp hơn? Vì sao trang không ghi phương án bị loại nào cho k6?
4. Trang 0015: phương án "hạn cứng, cắt phạm vi khi trễ" bị loại vì sao? Khi chặng 2 trễ ba tuần thì mốc ở tuần 13 đổi thế nào, và việc lùi đó được ghi ở đâu?
5. Một đơn vị review xong khi nào? Pull request #2 của đơn vị 04 đã được merge; đơn vị 04 đã xong chưa, và còn thiếu điều gì?

## Owner result

Chưa có.

## Review hours

Chưa có.
