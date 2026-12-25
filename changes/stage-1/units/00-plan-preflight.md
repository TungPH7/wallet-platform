---
title: "Đơn vị 00: soát và sửa kế hoạch chặng 1 trước khi làm"
---

## Unit

- Số và tên: 00, sửa kế hoạch chặng 1 theo kết quả quét mâu thuẫn trước khi giao Task 1.
- Task trong kế hoạch: không có task riêng. Đơn vị này sửa chính `changes/stage-1/plan.md`.
- Nhánh: `stage-1/00-plan-preflight`, tạo từ `main` ở commit `f9c2eae` (merge của pull request #16).
- Các commit: ghi ở mục [Commit và CI](#commit-và-ci).

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/17>. Kết quả CI ở mục [Commit và CI](#commit-và-ci).

## What changed and why

Kế hoạch có 31 task. Mỗi task được giao riêng cho một người làm, người đó chỉ đọc task của mình cùng hai mục "Global Constraints" và "Hợp đồng dùng chung giữa các task". Một lần quét chỉ đọc tài liệu đã tìm các chỗ hai task không khớp nhau, chỗ trái thiết kế và chỗ một task quá lớn để review trong 2 giờ. Đơn vị này kiểm từng phát hiện với kế hoạch rồi sửa vào đúng task sở hữu nó. Không có mã nào được viết; thiết kế, PRD và các trang quyết định không đổi.

### Chủ dự án nên xem trước

1. **Hai chỗ khác thiết kế mục 6.6** (0025 điểm 12, dòng 52 đến 54 của kế hoạch). Ngắt mạch và thử lại có giới hạn lùi sang chặng 3 cho mọi lời gọi ngoài tiến trình chuyển tiếp outbox và bên nghe Kafka. Tiến trình chuyển tiếp thử lại không có số lần tối đa. Cùng điểm đó ghi rằng một message hỏng thì bỏ qua và đếm.
2. **Năm task đã tách** (5, 6, 16, 23, 27), nên chặng 1 có 36 đơn vị thay vì 31. Danh sách ở mục dưới.
3. **Kiểm tra bắt buộc `check` ở Task 25** thành job cuối, chỉ đạt khi kiểm tĩnh, E2E và quét image đều đạt. Nhờ vậy E2E hỏng thì không merge được, mà không phải đổi bảo vệ nhánh. Cái giá: mỗi pull request chờ lâu hơn; Task 25 đo thời gian đó.

### Các task đã tách

| Task | Phần việc |
| --- | --- |
| 5a | Realm Keycloak, theme đăng nhập, file tenant, dữ liệu mẫu, dữ liệu hai tenant cho test |
| 5b | `seed-identity.sh`: người dùng mẫu, mật khẩu, bí mật của client trong Keycloak |
| 6a | Khung service ví và sổ cái, lược đồ, role cơ sở dữ liệu, dữ liệu mẫu |
| 6b | Cổng độ phủ, kiểm giá trị viết cứng, Dockerfile và mục của sổ cái trong lát |
| 16a | Khung ứng dụng ví, hai ngôn ngữ, đăng nhập, đăng xuất |
| 16b | Bộ E2E Playwright và kịch bản đăng nhập |
| 23a | Helm chart của bốn ứng dụng và route của lớp biên |
| 23b | Helm chart của phụ thuộc, việc tạo topic và đăng ký lược đồ, bộ quan sát |
| 27a | Hạ tầng thường trực trên AWS và bộ kiểm tĩnh trên `terraform plan` |
| 27b | Hạ tầng của một buổi dựng, TLS, lần dựng và huỷ thật |

Thứ tự làm: 1, 2, 3, 4, 5a, 5b, 6a, 6b, 7 đến 15, 16a, 16b, 17 đến 22, 23a, 23b, 24, 25, 26, 27a, 27b, 28, 29, 30, 31.

Các task sau vẫn lớn nhưng giữ nguyên. Nếu cần tách thêm, đây là chỗ cắt sạch (chưa áp):

- Task 13: bên nghe và kho dữ liệu; rồi cổng độ phủ của TypeScript.
- Task 20: trace giữa các service phía sau, kể cả qua outbox; rồi span của trình duyệt và đường `/telemetry`.
- Task 21: log và Loki (IT-24); rồi metric, Prometheus và bảng Grafana (IT-25).
- Task 24: cụm, triển khai, kiểm khói, lớp biên, E2E; rồi `disk-usage` và `prune`.
- Task 28: các lệnh `push-images`, `deploy`, `smoke`, `e2e` cùng phần thử được ngoài AWS; rồi buổi dựng thật.

### Từng phát hiện

Cột "Quyết định" là số quyết định của phiên điều phối cho đơn vị này. Cột "Ở đâu" ghi task và số dòng của kế hoạch ở commit đầu tiên của đơn vị.

| ID | Phát hiện, tóm tắt | Quyết định | Ở đâu trong kế hoạch |
| --- | --- | --- | --- |
| F-1 | Task 1 cho đi tiếp khi một kiểm tra hỏng | R17 | Task 1 Step 3 (261) |
| F-2 | Không task nào lo thứ tự build cho mã sinh | R5 | Task 3 (344, 364, 366) |
| F-3 | `seed-identity.sh` không nhận được địa chỉ và file của test | R11 | Hợp đồng dùng chung (186); Task 5b (508, 525) |
| F-4 | Biến mật khẩu không có tên tenant | R8 | Mục "Bí mật" (226); Task 5b (527) |
| F-5 | Không task nào tạo role cơ sở dữ liệu của sổ cái | R8 | Mục "Bí mật" (227, 228); Task 6a (558) |
| F-6 | Thiếu khoá duy nhất cho giao dịch đảo; thiếu cột `note` | R6, R7 | Task 6a (561, 591); Task 7 (696, 722, 723) |
| F-7 | Test của Task 8 cần danh mục lỗi mà Task 9 mới tạo | R1 | Task 8 (758); Task 9 (822) |
| F-8 | Không nói `event-id` lấy từ đâu; thiếu file trong Task 10 | R7 | Task 6a (564); Task 10 (871, 877) |
| F-9 | Lời gọi tới schema registry không có giới hạn thời gian | R19 | Task 11 (923, 938) |
| F-10 | Cổng không có điểm kiểm khoẻ | R10 | Hợp đồng dùng chung (187); Task 12 (964, 987) |
| F-11 | Message hỏng bị bỏ qua, trái 0025 điểm 12 | R18 | 0025 điểm 12 (52 đến 54); Task 13 (1047) |
| F-12 | `notification`, `wallet-web` không có điểm kiểm khoẻ | R10 | Hợp đồng dùng chung (187); Task 13 (1015); Task 16a (1184) |
| F-13 | Test bên phát chạy cả khi chưa có file hợp đồng | R21 | Task 15 (1138, 1146, 1152) |
| F-14 | Bí mật của client và của phiên chưa nối vào `wallet-web` | R8 | Mục "Bí mật" (225, 230); Task 16a (1176) |
| F-15 | Danh sách ngoại lệ `Resource: "*"` nằm trong README | R22 | Task 18 (1322, 1339 đến 1348) |
| F-16 | Yêu cầu gửi chủ dự án thiếu giá trị và sai thứ tự | R22 | Task 18 (1327); Task 26 Step 5 (1851) |
| F-17 | Kịch bản E2E không có địa chỉ của bộ quan sát | R13 | Hợp đồng dùng chung (189); Task 20, 21 |
| F-18 | Task 22 chạy cả kịch bản cần quan sát khi không bật nó | R13 | Task 22 (1534, 1539, 1565) |
| F-19 | Route được kiểm trước khi được tạo | R2 | Task 23a (1578) |
| F-20 | E2E gọi cổng bằng token nhưng không lấy được token | R14 | Task 19 (1394 đến 1400, 1408); Task 10, 12, 13, 14; riêng một phép gọi không token được giữ, xem dưới |
| F-21 | Cụm không có bộ quan sát | R9 | Task 23b (1640); Task 24 Step 4 (1717) |
| F-22 | Cụm không có registry, topic và lược đồ | R9 | Task 23b (1637, 1639) |
| F-23 | Issuer trong cụm thiếu cổng | R9 | Hợp đồng dùng chung (179); Task 23a (1585) |
| F-24 | Mỗi pull request thử không chỉ làm hỏng một job; CI không bỏ qua được kịch bản quan sát | R13, R25 | Task 25 (1771, 1781 đến 1789) |
| F-25 | Mật khẩu của hạ tầng không nằm trong danh sách bí mật | R8 | Mục "Bí mật" (207 đến 233) |
| F-26 | Hàm chặn không thuộc workspace; trạng thái Terraform có trước hàng rào | R23 | Task 26 (1815, 1822); Task 27a Step 5 |
| F-27 | TLS chỉ có trang quyết định, không có bước làm | R24 | Task 18 (1331, 1335); Task 27b (1927 trở đi); Task 28 (2002) |
| F-28 | Image cần chép không có nhãn của commit trên nhánh task | R15 | Task 25 (1762); Task 28 (2000) |
| F-29 | AWS không có ví nào vì không bật dữ liệu mẫu | R16 | Task 28 (1998) |
| F-30 | Volume cũ không khớp mật khẩu mới của bản clone | R16 | Task 4 (395); Task 30 Step 1 (2122) |
| G-1 | Như F-1 | R17 | Task 1 Step 3 (261) |
| G-2 | Test tự ghi tên và nhãn image | R12 | Global Constraints (73); hợp đồng dùng chung (183, 184); Task 6b (654) |
| G-3 | Script shell không có test viết trước | R28 | Global Constraints (83); Task 4 (398) |
| G-4 | Hàm chặn không có cổng độ phủ | R23 | Task 26 (1816, 1838) |
| G-5 | Nơi lưu trạng thái là tài nguyên AWS có trước hàng rào | R23 | Task 26 (1822) |
| G-6 | Như F-25 | R8 | Mục "Bí mật" (207 đến 233) |
| G-7 | Hai dòng hợp đồng khớp nhau | không áp | Không phải lỗi |
| S-1 | Ngắt mạch và thử lại khác thiết kế mục 6.6 | R18 | 0025 điểm 12 (54) |
| S-2 | Ba lời gọi ra ngoài không có giới hạn thời gian | R19 | Task 11 (938); Task 13 (1045, 1046); Task 20 (1463) |
| S-3 | Địa chỉ IP công khai trả lại cuối buổi, khác thiết kế | không áp | Đã nêu ở 0024 và ở bảng "nếu chủ dự án bác" (35) |
| S-4 | CI chưa chứng minh chặn được thay đổi phá vỡ của Protobuf | R25 | Task 25 (1787) |
| S-5 | Các mục Confirmation của 0018, 0019, 0022 có task lo | không áp | Không phải lỗi; dòng của 0019 được giữ ở Task 19 (1398) |
| S-6 | Kiểm khói chỉ có trên AWS | R9 | Hợp đồng dùng chung (192); Task 24 (1689) |
| S-7 | Không task nào tạo `README.md` cạnh mã | R29 | Global Constraints (84); Task 6a, 12, 13, 16a, 16b |
| S-8 | Hướng dẫn học và tag của chặng 0 chưa có | không áp | Hướng dẫn học đã có từ đơn vị 16 của chặng 0; việc này không thuộc kế hoạch chặng 1 |
| L-1 | Câu "chờ chủ dự án nhận" trong PRD | R17 | Task 1 Step 6 (273) |
| L-2 | Tiêu đề "cần chủ dự án soát" | không áp | Chỉ để thông tin, đúng với 0027 |
| L-3 | Giới hạn chi tiêu riêng của phiên điều phối | không áp | Nằm ngoài kế hoạch; trần của kế hoạch vẫn là 20 USD |
| D-1 | E2E và quét image không chặn được merge | R25 | Task 25 (1760) |
| D-2 | Tiêu đề bằng chứng được tính dù chưa đạt | R26 | Global Constraints (82); Task 29 (2068 đến 2072) |
| D-3 | Test về token trong log đạt khi không có log; IT-25 thiếu thông báo | R27 | Task 21 (1509, 1510) |
| D-4 | Đường nhận trace mở ra Internet mà chỉ kiểm `Origin` | R20 | Task 20 (1437, 1458 đến 1463) |
| D-5 | Như F-15 | R22 | Task 18 (1322) |
| D-6 | Hai ngôn ngữ có hai trình đọc cho cùng một file | không áp | Cố ý: dữ liệu có một nguồn, mỗi ngôn ngữ một trình đọc |
| D-7 | CI bỏ qua kịch bản quan sát mà không ai thấy | R13 | Hợp đồng dùng chung (190); Task 16b; Task 25 (1771) |
| O-1 | Như F-7 | R1 | Task 8 (758) |
| O-2 | Như F-19 | R2 | Task 23a (1578) |
| O-3 | Như F-2 | R5 | Task 3 (364, 366) |
| O-4 | Các quyết định về quan sát, TLS, bí mật không có task sớm | R8, R9, R24 | Mục "Bí mật"; Task 23b; Task 27b |
| O-5 | Task 26 đến 28 chờ chủ dự án | R4 | "Trạng thái của kế hoạch này" (21); Task 18 (1318); Task 29 (2066) |
| O-6 | Kiểm tra an toàn công khai có thể bắt đường dẫn của Admin API | R30 | Task 5b Step 2 (519) |

Các việc nhỏ của bảng cặp task (R31): số dư ví nhận ở test biên của Task 8 (776, 782); `createdAt` là `occurred_at` (199, 1053); `package.json` của Task 17 (1276); trang `nginx` ở Task 29 và 30 (2061, 2112). R3 là các task đã tách ở trên.

### `status` và `note` của lệnh chuyển (R6)

- **`note` được lưu**: cột `ledger_transaction.note`, trường của `PostingRequest`, có trong câu trả lời đầu và trong câu trả lời của lần gửi lại. Người dùng nhập được nó, nên bỏ rơi nó mà không báo là một lỗi.
- **`status` bị bỏ khỏi OpenAPI của chặng 1.** PRD không đòi nó, và một lệnh chuyển ở chặng 1 chỉ có một kết quả thành công. Thêm một trường vào câu trả lời về sau là thay đổi tương thích.

### Áp khác câu chữ của quyết định, và phát hiện không còn đúng

- **R14 áp thiếu một điểm, có chủ ý.** R14 đưa mọi kiểm tra mức hệ thống qua trình duyệt. Mục Confirmation của 0019 lại đòi E2E kiểm rằng gọi thẳng cổng mà không có token thì bị từ chối. Trang quyết định là chuẩn, nên Task 19 giữ đúng một phép gọi đó (`gatewayRejectsCallWithoutToken_IT09`); nó không cần token nào.
- **R7, khoá duy nhất** là `(tenant_id, reverses_transaction_id)`, không phải một cột, để đúng quy tắc mọi khoá duy nhất gồm `tenant_id` (0025 điểm 11).
- **S-8 không còn đúng** ở phần hướng dẫn học: đơn vị 16 của chặng 0 đã thêm nó sau commit mà lần quét đọc.
- Không phát hiện nào khác bị xét là sai.

### Lựa chọn thêm của đơn vị này

Các quyết định trên để mở vài chi tiết; kế hoạch cần tên cụ thể nên đơn vị này đã chọn:

- Keycloak lưu dữ liệu ở database riêng trong PostgreSQL của lát (`KEYCLOAK_DB_PASSWORD`).
- Tenant `beta` rời `deploy/tenants/sample-data.yaml` sang `test-fixtures/two-tenants/`, nên lát hằng ngày không thể nạp nhầm nó.
- `seed-identity.sh` đặt cả địa chỉ quay lại của client `wallet-web`, vì địa chỉ đó khác nhau giữa ba môi trường.
- Ba mã lỗi mới: `ORIGIN_NOT_ALLOWED` (403), `PAYLOAD_TOO_LARGE` (413), `UNSUPPORTED_MEDIA_TYPE` (415).
- Thêm `GRAFANA_ADMIN_PASSWORD`, `E2E_PORT`, `E2E_GATEWAY_URL`.
- Bộ kiểm giá trị viết cứng đổi tên thành `check-no-hardcoded-values.sh`, vì nó kiểm cả tham chiếu image.
- Trạng thái Terraform vẫn chuyển lên AWS ở Task 27a, sau khi hàng rào chi phí đã có.
- 0025 điểm 20 sửa một câu sai: lát Compose không có lớp biên, mỗi thành phần mở cổng riêng trên loopback.

## Evidence

Ngày chạy: 2026-12-26, trong Git Bash. Đơn vị này chỉ sửa tài liệu; không lệnh nào của các task trong kế hoạch đã được chạy.

### Tham chiếu task và step

Mọi tham chiếu dạng `Task N` phải có một tiêu đề `### Task N`. Ở các lệnh dưới, `$P` là `changes/stage-1/plan.md`.

```text
$ grep -cE '^### Task ' "$P"
36
$ comm -23 <(grep -oE 'Task [0-9]+[ab]?' "$P" | sort -u) <(grep -oE '^### Task [0-9]+[ab]?' "$P" | sed 's/^### //' | sort -u)
Task 6
$ grep -nE 'Task 6([^0-9ab]|$)' "$P" | cut -d: -f1
633
```

Dòng 633 trích câu cũ của trang 0026 ("Task 6 Step 6") mà Task 6b phải sửa, nên là cố ý. Một script tạm ngoài repo kiểm thêm: các số trong danh sách kiểu "Task 5a, 6a, 9", mọi `Task N Step M` trỏ tới một step có thật, và số step trong mỗi task liền nhau. Kết quả: chỉ dòng 633 không khớp.

### Phụ lục A và B

```text
$ for i in $(seq -w 1 28); do grep -qE "^\| IT-$i \|" "$P" || echo "missing IT-$i"; done
$ grep -cE '^\| IT-[0-9]{2} \|' "$P"
28
$ sed -n '/^## Phụ lục B/,/^## Phụ lục C/p' "$P" | grep -c '^| 12\.2 '
13
```

Cùng script tạm đó đối chiếu từng dòng của phụ lục A với nội dung task: task nào ghi ở đó cũng có một test mang số IT ấy hoặc một tiêu đề `### Proof IT-NN`. Mọi bước ghi tiêu đề đó đều nhắc dòng `Kết quả: đạt`. 13 dòng của phụ lục B gồm 12 gạch đầu dòng về phạm vi của thiết kế mục 12.2 và quy tắc chỉ-ghi-thêm.

### Tên dùng chung

Đã đối chiếu bằng cách đếm mọi tên dạng biến môi trường, tên gói và đường dẫn script (`grep -oE … | sort | uniq -c`) rồi đọc danh sách để tìm hai cách viết của cùng một tên. Không thấy cặp nào. Sau đó đọc lại từng task đã sửa như người sẽ làm nó; lần đọc này sửa thêm tám chỗ, như một dòng `Produces` bị dính vào dòng trước và tham chiếu tới Task 9 đáng ra là Task 8.

### Chỗ chờ chủ dự án

```text
$ grep -nE '(dừng và hỏi|nhờ) chủ dự án' "$P" | cut -d: -f1
76
92
1851
2007
2130
```

Dòng 76 là quy tắc của 0027. Dòng 92, 2007, 2130 là chi vượt trần 20 USD. Dòng 1851 là bấm xác nhận email cảnh báo, việc đứng tên chủ dự án và không chặn các bước kế tiếp. Ngoài ra Task 26, 27b và 28 cần tài khoản IAM, email đã xác nhận và bản ghi NS; cả ba thuộc nhóm tài khoản đứng tên chủ dự án mà 0027 cho phép.

### `check.sh`

Chạy trên cây có mọi sửa của đơn vị, trước commit đầu tiên; sau đó chỉ thêm đoạn kết quả này vào bản ghi. Các dòng `==` và dòng kết quả của từng bước, đầu ra khác lược đi:

```text
$ mise exec -- pnpm docs:gen
docs-tools gen: 0 file(s) written, 25 up to date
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
docs-tools check: ok, 122 topic and lab pages, 11 features, 50 other pages, 25 generated files up to date
== c4: diagrams match the Structurizr model
c4.sh: docs/architecture/c4-views.md matches the model
== docs site: build
  Cache:             1/1 hit (100%)
== all checks passed
exit=0 elapsed=71s
```

## Commit và CI

Các commit, theo thứ tự:

- `a62bd1f` docs: resolve pre-flight conflicts in the stage 1 plan (mọi sửa của kế hoạch và bản ghi này).
- Commit sau: liên kết pull request và kết quả CI vào bản ghi này. Kết quả CI của chính commit đó xem ở trang pull request.

| Commit | Lần chạy CI | `check` | `gitleaks` |
| --- | --- | --- | --- |
| `a62bd1f` | [51832807495](https://github.com/TungPH7/wallet-platform/actions/runs/51832807495) | đạt, 51 giây | đạt, 10 giây |

## Docs touched

- `changes/stage-1/plan.md`: mọi sửa ở trên.
- `changes/stage-1/units/00-plan-preflight.md`: bản ghi này.

## Self-check questions

1. Vì sao tiến trình chuyển tiếp outbox được thử lại không có số lần tối đa, trong khi các lời gọi khác thì không? Điều gì xảy ra với tiền và với thông báo nếu nó bỏ cuộc sau 5 lần?
2. Vì sao một message hỏng được bỏ qua, còn một message gặp lúc MongoDB tắt thì không? Đảo hai cách xử lý thì mỗi cách gây hỏng gì?
3. Vì sao `check` phải là một job cuối chạy cả khi job trước hỏng, thay vì để GitHub bỏ qua nó?
4. Vì sao trạng thái Terraform của hàng rào chi phí nằm ngoài AWS ở lần áp đầu tiên?
5. Buổi dựng AWS dùng image đã có của một commit trên `main` thay vì dựng lại. Việc đó bảo đảm điều gì, và script phải kiểm điều gì để bảo đảm ấy đúng?
6. Một test đạt khi kết quả truy vấn rỗng thì chứng minh được gì? Tìm một ví dụ trong bảng ở trên.
7. Vì sao mã sinh không commit làm một bản checkout sạch hỏng trong khi máy của người viết vẫn đạt?

## Owner result

Chưa có.

## Review hours

Chưa có.
