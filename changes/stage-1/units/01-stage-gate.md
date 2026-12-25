---
title: "Đơn vị 01: cổng vào chặng 1 và quy ước của lệnh chuyển"
---

## Unit

- Số và tên: 01, cổng vào chặng 1 và quy ước của lệnh chuyển.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 1.
- Nhánh: `stage-1/01-stage-gate`, tạo từ `main` ở commit `eb9a25c` (merge của pull request #17).
- Commit:
  - `996b5f6` ci: try alpha.localhost with curl, Node and Java (script và job tạm của Step 3).
  - `docs: record stage 1 gate and transfer rules`: gỡ script và job tạm, thêm trang 0025, PRD, trang tính năng và bản ghi này.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/18>. Kết quả CI của commit cuối xem ở pull request #18.

## What changed and why

Đơn vị này không thêm mã chạy thật. Nó làm ba việc mà các task sau dựa vào:

1. **Cổng ổ đĩa đạt.** Đo lại, cả hai ổ trên ngưỡng của thiết kế mục 3.
2. **Tên máy `alpha.localhost` dùng được** từ `curl`, Node và Java, trên cả Windows và Linux của CI, không phải sửa file hosts. Lát trên máy dùng tên này để nhận diện tenant.
3. **Trang quyết định [0025](../../../docs/architecture/09-decisions/0025-transfer-rules-stage-1.md)** chốt 22 điểm mà thiết kế và PRD để mở, trạng thái `proposed`. PRD và trang tính năng trỏ tới nó; giá trị chưa chép vào tiêu chí (Task 3 làm).

### Chủ dự án nên xem trước

1. **0025 điểm 12: hai chỗ khác thiết kế mục 6.6.** Ngắt mạch và thử lại có giới hạn lùi sang chặng 3 cho đa số lời gọi; tiến trình chuyển tiếp outbox thử lại không có số lần tối đa.
2. **0025 điểm 7: hai chỗ khác bản nháp IETF về `Idempotency-Key`.** Giá trị khoá viết trần, không có dấu ngoặc kép; gửi lại khi lần đầu chưa xong thì chờ kết quả thay vì nhận 409. Kế hoạch đã chọn như vậy nhưng chưa nêu đây là chỗ khác.
3. **0025 điểm 20: khởi đầu bằng `SameSite=Lax`**, trong khi RFC 10017 khuyên `Strict`. Task 16a quyết sau khi tra.

### Bản ghi chặng 0 (Step 1)

Đọc [bản ghi chặng 0](../../stage-0/stage-record.md). Chặng 0 đã xây, chưa đóng. Việc còn mở:

- Chủ dự án chưa review đơn vị 04 đến 16; đơn vị 02 và 03 chưa có phần tự kiểm.
- Các việc nhỏ ở mục "Việc nhỏ còn mở sau vòng soát cuối" của bản ghi đó.
- Đo dung lượng ổ đĩa thật sau khi kéo đủ image của chặng 1 và ghi lệnh dọn định kỳ (thiết kế mục 3): chặng 0 chưa làm, đơn vị này cũng không làm vì chưa có image nào của chặng 1.

### Trang quyết định đang chờ (Step 4)

Chủ dự án chưa quyết trang nào trong các trang 0009, 0012, 0014, 0017, 0018, 0019, 0020, 0021, 0022, 0023, 0024 và 0026. Tất cả giữ `proposed` và việc xây đi theo chúng ([0027](../../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md)). Không trạng thái nào bị đổi.

### Dòng của "Thiết kế chưa quyết" không trỏ tới 0025

- *Schema registry và chế độ tương thích*: đề xuất nằm ở [0020](../../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md), không ở 0025.
- *Chặng nào làm hạn mức và giữ tiền*: 0025 điểm 1 chỉ nói chặng 1 không có hạn mức, không nói chặng nào làm.
- *Giá trị hạn mức*: chưa có đề xuất; cùng dòng đó, phần loại tài khoản được phép âm trỏ tới điểm 2.
- *Chỉ số thành công, ngưỡng hiệu năng, thời gian lưu giữ dữ liệu, trợ năng*: chưa có đề xuất.

### Điều 22 điểm không nói tới

Không tự thêm vào 0025; ghi ở đây để task liên quan và chủ dự án biết.

- **Lệnh bị từ chối có giữ khoá chống trùng không.** Ví dụ lệnh thiếu số dư, rồi gửi lại cùng khoá sau khi ví đã có tiền. Điểm 7 chỉ nói về lần đầu thành công. Task 8 cần nêu rõ.
- **Giới hạn 140 ký tự của `note`** chỉ có ở Task 3 và Task 8 của kế hoạch.

## 22 điểm của 0025

Để chủ dự án đánh dấu khi review. Task 2 và Task 3 không chờ việc này. Cột "Task" là các task của kế hoạch chặng 1 dùng điểm đó.

| Điểm | Nội dung | Task | Nhận hay sửa |
| --- | --- | --- | --- |
| 1 | Chỉ VND, số nguyên đồng, từ 1 tới 2^53 − 1; không phí, không hạn mức | 3, 6a, 7, 8, 13, 17 | Chưa có |
| 2 | `SYSTEM_TEST_FUNDS` là loại tài khoản duy nhất được âm | 6a, 7 | Chưa có |
| 3 | Mỗi người một ví; số dư mở đầu là giao dịch `OPENING` | 5a, 6a, 8, 19 | Chưa có |
| 4 | Tenant `alpha`, người dùng `an` và `binh`; mật khẩu sinh lúc chạy | 5a, 5b, 6a, 16b | Chưa có |
| 5 | Tenant `beta` chỉ là dữ liệu của test | 5a, 5b, 6a, 8, 9, 12, 14, 24, 28 | Chưa có |
| 6 | Người nhận chỉ định bằng số ví 10 chữ số | 3, 5a, 6a, 8, 10, 13, 17 | Chưa có |
| 7 | `Idempotency-Key` bắt buộc; gửi lại trả kết quả lần đầu | 3, 6a, 7, 8, 17, 19 | Chưa có |
| 8 | Chuyển tới chính ví của mình bị từ chối | 8 | Chưa có |
| 9 | Ví ở tenant khác và ví không tồn tại cho cùng câu trả lời 404 | 8 | Chưa có |
| 10 | Chỉ người nhận có thông báo; lưu tham số, không lưu câu chữ | 13, 14, 17 | Chưa có |
| 11 | Cột `tenant_id` và khoá duy nhất gồm tenant; Row-Level Security ở chặng 2 | 6a, 7, 8, 9, 13, 14 | Chưa có |
| 12 | Mọi lời gọi có giới hạn thời gian; thử lại chỉ ở outbox và bên nghe (khác thiết kế) | 8, 9, 10, 11, 12, 13, 14, 16a, 20 | Chưa có |
| 13 | Outbox là tác vụ định kỳ, một tiến trình, giữ thứ tự | 6a, 10, 11, 20 | Chưa có |
| 14 | File hợp đồng trao qua bước build; Pact Broker ở chặng 3 | 2, 15 | Chưa có |
| 15 | Trang `nginx` lùi sang chặng 4 | 29, 30 | Chưa có |
| 16 | Các task làm lần lượt; một điểm dừng khi chặng 1 đã xây | mọi task | Chưa có |
| 17 | Trình duyệt tạo span đầu tiên, gửi qua đường cùng tên miền | 20 | Chưa có |
| 18 | Image ở registry của GitHub; ECR chỉ trong buổi dựng | 18, 25, 26, 27a, 27b, 28 | Chưa có |
| 19 | Gọi nội bộ bằng địa chỉ cấu hình, giữ `Host` của tenant | 5a, 6a, 9, 12, 14, 16a, 23a | Chưa có |
| 20 | Cookie phiên `SameSite=Lax`; so `Origin` cho yêu cầu đổi trạng thái | 5b, 16a, 16b, 17, 19, 20, 23a, 28 | Chưa có |
| 21 | Cấu hình tenant và dữ liệu mẫu, mỗi thứ một nguồn | 5a, 5b, 6a, 6b, 14, 16a, 16b, 23a, 24, 28 | Chưa có |
| 22 | Một danh mục mã lỗi, hai ngôn ngữ | 8, 9, 12, 14, 16a, 17 | Chưa có |

## Evidence

Ngày chạy: 2026-12-26.

### Ổ đĩa (Step 2)

```text
powershell -NoProfile -Command "Get-PSDrive C,D | Select-Object Name,@{n='FreeGB';e={[math]::Round($_.Free/1GB,1)}}"
```

| Ổ | Ngưỡng (thiết kế mục 3) | Kết quả |
| --- | --- | --- |
| Ổ hệ thống | 15 GB | Đạt |
| Ổ chứa dữ liệu Docker (cũng là ổ hệ thống) | 35 GB | Đạt |

File `ext4.vhdx` của Docker Desktop vẫn nằm trên ổ hệ thống, nên một ổ chịu cả hai ngưỡng. Số đo ghi ngoài repo.

### Tên máy `alpha.localhost` (Step 3)

Script tạm xem ở commit `996b5f6`, thư mục `spikes/localhost-names/`. Nó mở một máy chủ HTTP ở một cổng trống của `127.0.0.1`, rồi gọi bằng `curl`, `fetch` của Node và `HttpClient` của Java. Mỗi cách chỉ được `ok` khi thân trả về đúng bằng header `Host` mà máy chủ nhận, `alpha.localhost:<cổng>`.

Git Bash trên Windows:

```text
$ bash spikes/localhost-names/run.sh; echo exit=$?
platform: MINGW64_NT-10.0-19045
ok   curl host=alpha.localhost:60413
ok   node host=alpha.localhost:60413
ok   java host=alpha.localhost:60413
exit=0
```

Linux của CI (image `ubuntu-26.04`), job `localhost-names` của [lần chạy 51835691858](https://github.com/TungPH7/wallet-platform/actions/runs/51835691858/job/160254510761):

```text
platform: Linux
ok   curl host=alpha.localhost:35143
ok   node host=alpha.localhost:35143
ok   java host=alpha.localhost:35143
```

File hosts của máy không có dòng nào đang bật cho `localhost`, và không bị sửa. RFC 6761 mục 6.3 (<https://www.rfc-editor.org/rfc/rfc6761#section-6.3>, đọc ngày 2026-12-26) nói thư viện phân giải tên nên trả địa chỉ loopback cho mọi tên dưới `.localhost`.

Trên Windows, Node phân giải tên này ra `::1` trước rồi mới tới `127.0.0.1`. Máy chủ thử chỉ nghe ở `127.0.0.1` mà cả ba cách vẫn nối được. Lần thử này không gồm trình duyệt (Task 16b).

### Diff và `check.sh` (Step 7)

Chạy trên cây có mọi thay đổi của đơn vị; sau lần chạy này chỉ thêm đoạn kết quả dưới đây, rồi chạy lại một lần trước khi commit. Các dòng `==` và dòng kết quả của từng bước, đầu ra khác lược đi:

```text
$ mise exec -- pnpm docs:gen
docs-tools gen: 1 file(s) written, 24 up to date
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
  Cache:             51/55 hit (93%)
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 51 other pages, 25 generated files up to date
== c4: diagrams match the Structurizr model
c4.sh: docs/architecture/c4-views.md matches the model
== docs site: build
  Cache:             0/1 hit (0%)
== all checks passed
exit=0 elapsed=94s
```

Script và job tạm không còn trong diff so với `main`:

```text
$ git diff --cached --name-only origin/main
changes/stage-1/units/01-stage-gate.md
docs/architecture/09-decisions/0025-transfer-rules-stage-1.md
docs/architecture/09-decisions/README.md
docs/features/internal-transfer/README.md
docs/features/prd.md
```

## Docs touched

- `docs/architecture/09-decisions/0025-transfer-rules-stage-1.md`: trang mới; mục lục `README.md` cùng thư mục sinh lại.
- `docs/features/prd.md`: IT-01, IT-03, IT-04, IT-11 và mười dòng của "Thiết kế chưa quyết" trỏ tới điểm tương ứng của 0025. IT-15, IT-16, IT-17 không đổi.
- `docs/features/internal-transfer/README.md`: bốn tiêu chí đó sửa theo PRD.
- `changes/stage-1/units/01-stage-gate.md`: bản ghi này.

## Self-check questions

1. Vì sao giới hạn số tiền là 2^53 − 1 mà không phải số lớn nhất của kiểu 64 bit? Thành phần nào đọc sai nếu vượt mức đó?
2. Số dư mở đầu của `an` đến từ đâu? Vì sao không ghi thẳng 1.000.000 vào cột số dư?
3. Bên gọi gửi một lệnh chuyển rồi mất kết nối trước khi nhận câu trả lời. Nó phải làm gì tiếp, và nhận mã trạng thái nào trong từng trường hợp?
4. Vì sao ví của tenant khác và ví không tồn tại phải cho cùng một câu trả lời?
5. Một message hỏng thì bỏ qua, một message gặp lúc MongoDB tắt thì không. Đảo hai cách xử lý thì mỗi cách gây hỏng gì?
6. `SameSite` không ngăn được `beta` gửi yêu cầu giả tới `alpha`. Vì sao, và kiểm `Origin` bù chỗ đó thế nào?
7. Vì sao container của ứng dụng ví không gọi được cổng bằng tên `alpha.localhost`?

## Owner result

Chưa có.

## Review hours

Chưa có.
