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
- Task 28: các lệnh `push-images`, `deploy`, `smoke`, `e2e` cùng phần thử được ngoài AWS (Step 2); rồi buổi dựng thật (từ Step 3).

### Từng phát hiện

Cột "Quyết định" là số quyết định của phiên điều phối cho đơn vị này. Cột "Ở đâu" ghi task và số dòng của kế hoạch ở commit đầu tiên của đơn vị (`a62bd1f`); số dòng sau vòng soát ở mục [Vòng soát](#vòng-soát).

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

## Vòng soát

Vòng soát độc lập đọc commit `0443aa6` và nêu 4 phát hiện mức Important, 16 mức Minor. Cả hai mươi được sửa trên cùng nhánh. Số dòng dưới đây là của kế hoạch sau khi sửa.

| ID | Phát hiện, tóm tắt | Đã đổi gì | Ở đâu trong kế hoạch |
| --- | --- | --- | --- |
| I-1 | Bước Pact đứng sau bước Nx, nên `relayPublishesProtobufWithHeaders_IT20` hỏng trước và bước Pact không bao giờ được chứng minh | Bước Pact đứng trước bước Nx `lint typecheck test`; nêu nó phụ thuộc gì và không phụ thuộc target `test`; lần thử nêu đúng bước phải hỏng | Task 15 (1151, 1158, 1173, 1177) |
| I-2 | Thay đổi `.proto` phá vỡ bị báo bằng lỗi biên dịch, không phải `buf breaking` | Ba kiểm hợp đồng đứng trước mọi bước Nx; comment đầu `check.sh` được sửa ở Task 3; quy tắc thứ tự ghi một lần ở hợp đồng dùng chung | Hợp đồng dùng chung (197); Task 3 (374, 380) |
| I-3 | Quy tắc cấm direct access grant chỉ được kiểm trên file, trong khi Keycloak có thể tự thêm client có nó | Tra tài liệu và đo trên container; test đọc mọi client của realm đang chạy qua Admin API; client tự thêm có grant bật thì khai trong file realm với grant tắt | Global Constraints (86); Task 5a (451, 462, 483, 498); Task 12 (1010); Task 19 (1421); phụ lục C (2324) |
| I-4 | Test tự kiểm của lớp điều khiển bị tính là kịch bản E2E | Target riêng `e2e-control`; Task 19 chạy bản Compose, Task 24 thêm và chạy bản `k8s`; Task 24 và 28 nêu target được chạy | Task 16b (1261); Task 19 (1396, 1403, 1407, 1436); Task 24 (1713, 1726, 1756, 1759); Task 28 (2063) |
| Minor 1 | Lời gọi Admin API đầu tiên nằm ở Task 5a, không phải 5b | Chạy kiểm tra an toàn công khai sớm ở cả 5a, 5b và 9 | Task 5a (471); Task 5b (531); Task 9 (860) |
| Minor 2 | Trivy và `helm lint` thiếu giá trị bắt buộc của chart | Tra cách Trivy xử lý; truyền giá trị; 23a và 23b chứng minh một lỗi cài sẵn trong chart bị bắt | Task 22 (1560); Task 23a (1600, 1624, 1642); Task 23b (1658, 1664, 1690) |
| Minor 3 | `global.observability.*` được dùng trước khi được định nghĩa | Định nghĩa và test phần ứng dụng ở 23a; 23b chỉ dựng chart `observability` | Hợp đồng dùng chung (194); Task 23a (1605, 1634); Task 23b (1662, 1684) |
| Minor 4 | `deploy_slice` không nhận được từng giá trị rời | File values sinh lúc chạy trong `deploy/.secrets/`, đứng cuối | Hợp đồng dùng chung (196); Task 24 (1713); Task 28 (2029) |
| Minor 5 | Namespace của cụm không có tên | `wallet-platform`, tạo bởi `deploy_slice` và `tls` | Hợp đồng dùng chung (195); Task 24 (1714); Task 27b (1962) |
| Minor 6 | Không rõ image nào được dựng trên `main`, và image tới job đẩy bằng cách nào | `main` dựng và quét cả bốn; pull request chỉ phần bị ảnh hưởng; chuyển qua tệp đính kèm của lần chạy | Task 25 (1786, 1790, 1795) |
| Minor 7 | `notification` thoát mà không ai bật lại | Chính sách khởi động lại khi thoát khác 0, và bước kiểm nó | Task 13 (1023, 1032, 1050, 1087) |
| Minor 8 | `up` và `status` không biết container chạy một lần | Quy ước nhãn; mã 0 là xong, mã khác 0 làm `up` hỏng; `slice.sh` vào Files của Task 10 | Task 4 (401); Task 10 (884, 890, 918); Task 11 (931, 956) |
| Minor 9 | Giới hạn của câu lệnh không bắt được mạng chậm | Hai cấu hình: `statement-timeout` ở máy chủ, `socket-timeout` ở phía service; mỗi cái một test | Task 8 (769, 773, 798, 799) |
| Minor 10 | Dữ liệu thử không tạo được token hết hạn, thiếu audience, issuer lạ | Mở rộng dữ liệu hai tenant một lần; các test nêu biến thể chúng dùng | Hợp đồng dùng chung (183, 184); Task 5a (445, 453, 477); Task 9 (834, 844 đến 846, 856); Task 12 (990); Task 14 (1122) |
| Minor 11 | Metric không có API, và không có chuỗi dữ liệu khi chưa có lỗi | Metrics API của OpenTelemetry; cộng 0 cho từng `reason` lúc khởi động | Task 13 (1031, 1049, 1066); Task 21 (1532) |
| Minor 12 | `push-images` bỏ sót file ảnh hưởng tới image | Thêm `deploy/versions.env`, `.dockerignore`, và file chưa được theo dõi | Task 28 (2028) |
| Minor 13 | Danh sách file thiếu | Thêm POM vào Task 8, 9, 12; `helm-inputs.sh` vào cây thư mục | 158; Task 8 (758); Task 9 (829); Task 12 (973) |
| Minor 14 | Bảng "nếu chủ dự án bác" thiếu task | 0018 thêm Task 6a, 23a; 0020 thêm deserializer của Task 13 | 29, 31 |
| Minor 15 | Câu "bốn test đầu" trái với trường hợp đúng giới hạn | Nói theo yêu cầu bị từ chối | Task 20 (1477) |
| Minor 16 | Lệnh của Task 28 không có bước viết và thử trước khi tốn tiền | Step 2 mới, chạy hết trên máy; các step sau đánh số lại, tham chiếu sửa theo | Task 28 (2037 đến 2048, 2057 đến 2085); Task 27b (2005) |

### Lựa chọn của lần sửa này

- **Hai kiểm tra có thể cho kết quả mà kế hoạch chưa biết.** Keycloak có tự thêm client có grant bật hay không (I-3), và Trivy có lặng lẽ bỏ qua chart thiếu giá trị hay không (Minor 2), đều chưa được chạy thử. Kế hoạch bắt Task 5a và 23a đo và ghi, thay vì chép điều chưa kiểm.
- **Realm `master` nằm ngoài quy tắc của I-3**, vì Keycloak tự tạo nó, `seed-identity.sh` cần tài khoản quản trị ở đó, và lớp biên không mở nó.
- **Token hết hạn** lấy từ một client thử có token sống 1 giây, không phải từ việc chỉnh đồng hồ hay tự ký token.
- **Image tới job đẩy** qua tệp đính kèm của lần chạy, không dựng lại: thứ được đẩy đúng là thứ đã quét. Dung lượng cho phép thì Task 25 tra.
- **`socket-timeout` mặc định 3 giây**, dài hơn 2 giây của `statement-timeout`, để khi máy chủ còn trả lời thì lỗi rõ hơn của máy chủ tới trước.
- **Các bước không phải kiểm hợp đồng** vẫn nối vào cuối `check.sh`; chỉ bốn kiểm hợp đồng đứng trước Nx.

### Tự kiểm sau khi sửa

Số dòng trong các lệnh này là của kế hoạch sau khi sửa; các lệnh ở mục [Evidence](#evidence) là của `a62bd1f`. `$P` vẫn là `changes/stage-1/plan.md`. Lệnh thứ hai thay cho phần kiểm step của script tạm, để chạy lại được từ bản ghi.

```text
$ comm -23 <(grep -oE 'Task [0-9]+[ab]?' "$P" | sort -u) <(grep -oE '^### Task [0-9]+[ab]?' "$P" | sed 's/^### //' | sort -u)
Task 6
$ comm -23 <(grep -oE 'Task [0-9]+[ab]? Step [0-9]+' "$P" | sort -u) <(awk '/^### Task /{sub(/:$/,"",$3); t=$3} /^- \[ \] \*\*Step /{s=$5; sub(/:.*/,"",s); print "Task " t " Step " s}' "$P" | sort -u)
Task 6 Step 6
$ grep -nE 'Task 6([^0-9ab]|$)' "$P" | cut -d: -f1
643
$ for i in $(seq -w 1 28); do grep -qE "^\| IT-$i \|" "$P" || echo "missing IT-$i"; done
$ grep -cE '^\| IT-[0-9]{2} \|' "$P"
28
$ sed -n '/^## Phụ lục B/,/^## Phụ lục C/p' "$P" | grep -c '^| 12\.2 '
13
$ grep -nE '(dừng và hỏi|nhờ) chủ dự án' "$P" | cut -d: -f1 | tr '\n' ' '
76 92 1879 2035 2169
$ grep -nE 'test-token-client\.json|noDeployedRealmAllows' "$P"
```

Dòng 643 vẫn là câu trích cố ý của trang 0026. Lệnh cuối tìm hai tên cũ đã đổi và không thấy gì. Tên dùng chung được liệt kê bằng ba lệnh dưới rồi đọc bằng mắt; không thấy hai cách viết của cùng một tên:

```bash
grep -oE '\b[A-Z][A-Z0-9]+(_[A-Z0-9]+)+\b' "$P" | sort | uniq -c
grep -oE 'scripts/(lib/)?[a-z0-9-]+\.sh' "$P" | sort | uniq -c
grep -oE '(global|walletLedger|apiGateway|walletplatform)(\.[A-Za-z-]+)+' "$P" | sort | uniq -c
```

`check.sh`, chạy trên cây có mọi sửa của vòng soát; sau lần chạy này chỉ thêm đoạn kết quả dưới đây, rồi chạy lại một lần trước khi commit. Các bước giống lần chạy ở mục Evidence; chỉ giữ vài dòng kết quả:

```text
$ mise exec -- pnpm docs:gen
docs-tools gen: 0 file(s) written, 25 up to date
$ bash scripts/check.sh
public-safety: no violations
Summary: 0 issues in 0 files
docs-tools check: ok, 122 topic and lab pages, 11 features, 50 other pages, 25 generated files up to date
== all checks passed
exit=0 elapsed=71s
```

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
- `0443aa6` docs: record PR and CI for unit 00 (liên kết pull request và kết quả CI của `a62bd1f`).
- `docs: apply review fixes for the stage 1 plan`: hai mươi sửa của vòng soát. Đây là commit cuối; kết quả CI của nó xem ở pull request #17.

| Commit | Lần chạy CI | `check` | `gitleaks` |
| --- | --- | --- | --- |
| `a62bd1f` | [51832807495](https://github.com/TungPH7/wallet-platform/actions/runs/51832807495) | đạt, 51 giây | đạt, 10 giây |
| `0443aa6` | [51833137293](https://github.com/TungPH7/wallet-platform/actions/runs/51833137293) | đạt, 1 phút 6 giây | đạt, 6 giây |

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
8. `check.sh` dừng ở lỗi đầu tiên. Vì sao điều đó buộc các kiểm hợp đồng phải đứng trước bước Nx, dù mọi bước đều được chạy khi không có lỗi?

## Owner result

Chưa có.

## Review hours

Chưa có.
