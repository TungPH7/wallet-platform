# Thiết kế tổng: nền tảng ví điện tử trắng nhãn đa tenant

- Ngày viết: 2026-12-11
- Trạng thái: chủ dự án đã duyệt ngày 2026-12-11
- Sửa sau khi duyệt (lấy từ `git log -p -- changes/00-overall/design.md`; ngày giờ UTC của commit):
  - 2026-12-11, mục 10.3: người merge pull request đổi từ "chỉ chủ dự án" sang agent merge khi vòng soát đạt và CI qua, theo quyết định của chủ dự án cùng ngày. Commit `0454c01`, ghi quyết định khi đóng đơn vị 03 (đi trong pull request #2).
  - 2026-12-11, mục 10.3: viết lại thành "agent làm task không tự merge; phiên điều phối merge bằng merge commit" khi hai kiểm tra `check`, `gitleaks` qua. Mục 9.2 điểm 12: tình trạng bảo trì của Material for MkDocs, theo nguồn. Commit `7040f0d`, đơn vị 08.
  - 2026-12-12, mục 9.2 điểm 4: "khoảng 12 nhóm" thành "15 nhóm". Mục 9.3, dòng "Kiến trúc hệ thống": công cụ đổi từ MCP server sang Structurizr CLI chạy trong Docker qua `scripts/c4.sh`. Commit `18cd892`, đơn vị 12.
  - Việc hạ ngưỡng chỗ trống của ổ chứa dữ liệu Docker từ 40 GB xuống 35 GB (mục 3 và mục 13 điều 19, theo quyết định của chủ dự án ngày 2026-12-11, [bản ghi đơn vị 01](../stage-0/units/01-disk-gate.md)) đã có trong commit đầu tiên `0da6b4f`, nên lịch sử git không chứa bản trước đó. Việc gỡ thông tin về chủ dự án khỏi thiết kế cũng không hiện trong lịch sử git: không commit nào sau `0da6b4f` làm việc này.
  - 2026-12-12, mục 3 (dòng "Thời gian" và đoạn "Mức cần có"), mục 4.4 (câu "Chọn A vì …"), mục 13 điều 19: số giờ mỗi tuần thay bằng quỹ giờ mỗi tuần của chủ dự án, có hạn và được giữ ngoài repo; ổ đĩa gọi theo vai trò (ổ hệ thống, ổ chứa dữ liệu Docker) thay cho ký tự ổ; các ngưỡng giữ nguyên. Theo quyết định của chủ dự án cùng ngày. Commit `2dc6982`, đơn vị 14 ([bản ghi](../stage-0/units/14-generalize-owner-info.md)).
  - 2026-12-26, mục 1, 2.3 điểm 6, 3, 7.2, 10.1, 10.2, 10.3, 11.1 đến 11.4, 13 (điểm 21, thêm điểm 25), 15: agent xây xong mọi chặng rồi chủ dự án mới review theo từng chặng, với một điểm dừng sau chặng 1; chủ dự án được báo trước buổi dựng đầu tiên thay cho việc phải có mặt; số tuần chỉ còn cho biết thứ tự. Theo quyết định của chủ dự án cùng ngày ([0027](../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md)). Commit `fc048ed`, và commit `9439763` (vòng sửa 1: trần hoá đơn AWS về lại 20 USD ở mục 3, 7.2 và 13 điểm 14, 23, sau khi `fc048ed` ghi 10 USD; bỏ điểm 25 của `fc048ed` về cách đọc trần 10 USD nên điểm 26 thành điểm 25; mục 10.2, đầu chặng agent tự chọn câu trả lời cho câu hỏi còn mở thay cho việc trao đổi với chủ dự án; mục 10.3 và 15, yêu cầu gửi chủ dự án là ít nhất có thể mỗi chặng thay cho một yêu cầu mỗi chặng), đơn vị 15 ([bản ghi](../stage-0/units/15-build-first-mode.md)).
- Phạm vi tài liệu: thiết kế tổng cho cả dự án, và chi tiết cho chặng 0 và chặng 1. Các chặng sau có thiết kế riêng khi tới lượt.
- Nguồn yêu cầu gốc: `raw-expectiation.txt`, file làm việc không nằm trong repo công khai.

Trong tài liệu này, phần ghi "đã chốt" là điều chủ dự án đã quyết trong buổi trao đổi. Phần ghi "lựa chọn của người viết" là điều tôi tự quyết và chủ dự án chưa xác nhận riêng; danh sách đầy đủ nằm ở mục 13.

---

## 1. Ý định và lý do

Dự án xây một hệ thống cỡ doanh nghiệp theo kế hoạch 5 tháng, nhằm ba việc:

1. Làm chỗ học có hệ thống về backend, hệ phân tán, hạ tầng và vận hành, sâu nhất ở Java và hệ phân tán trong miền fintech.
2. Có một dự án mẫu để tham khảo cho các dự án sau.
3. Minh hoạ việc dùng AI coding agent một cách có kỷ luật trong toàn bộ vòng đời phát triển.

Toàn bộ code do agent viết. Chủ dự án review và kiểm chứng. Vì vậy thước đo của mục tiêu học là lượng công việc đã được review và giải thích được, không phải lượng code được sinh ra. Từ ngày 2026-12-26, việc xây và việc chủ dự án review là hai trạng thái riêng (mục 10.1), và tiến độ được báo theo cả hai (mục 11.3).

Phần kiến thức ở mức kiến trúc giải pháp và vận hành chuyên sâu trong yêu cầu gốc được ghi nhận là hướng đi dài hạn, không phải mục tiêu của kế hoạch 5 tháng này (đã chốt).

## 2. Mục tiêu, ngoài phạm vi, điều không được làm

### 2.1 Mục tiêu

- Một nền tảng ví điện tử trắng nhãn chạy được, gồm 9 service và 4 ứng dụng giao diện như mục 6.
- Lõi Java (cổng API, ví và sổ cái, điều phối thanh toán) đạt mức production: đúng khi có lỗi giữa chừng, có test các tầng, có số đo tải, có quan sát đầy đủ.
- Mỗi mục trong `raw-expectiation.txt` có một chỗ trong hệ thống hoặc trong tài liệu, kèm trạng thái (mục 8).
- Tài liệu đủ để sau này quay lại biết bắt đầu từ đâu, cần ôn chỗ nào, và hiểu toàn hệ thống (mục 9).
- Thiết kế sẵn đường để sau này cho tiền thật chạy qua mà không phải viết lại phần lõi (mục 5.3).

### 2.2 Ngoài phạm vi

- Ứng dụng mobile. Thông báo đẩy gửi qua trình duyệt.
- Kết nối thật tới Napas, Citad, CIC, ngân hàng hoặc cơ sở dữ liệu dân cư.
- Chạy nhiều vùng (multi-region).
- Chứng minh tải ở quy mô hàng triệu người dùng. Số đo tải được thực hiện trên hạ tầng nhỏ và báo cáo đúng như đo được.
- Làm sâu cả năm ngôn ngữ backend và bốn framework giao diện.
- Dựng thường trực mọi công cụ trùng vai (ví dụ cả Jenkins lẫn CircleCI).

### 2.3 Điều không được làm

Những điều sau làm dự án thất bại dù về kỹ thuật nó vẫn chạy:

1. **Tiền thật.** Số dư ví chỉ là số liệu thử. Không nạp, rút với tài khoản ngân hàng thật.
2. **Dữ liệu cá nhân thật.** eKYC chỉ chạy trên dữ liệu giả. Bản demo công khai dùng tài khoản tạo sẵn, không mở đăng ký.
3. **Mạo danh.** Bộ giả lập không dùng tên, logo hay giao diện của ngân hàng và Napas thật trên bản công khai.
4. **Tự nhận là dịch vụ được cấp phép.** Mọi giao diện công khai ghi rõ đây là môi trường thử nghiệm.
5. **Đi tắt kiểu demo:** tài khoản viết cứng, bỏ qua xác thực, tenant viết cứng trong code.
6. **Code mà chủ dự án không giải thích được.** Đây là mục tiêu của đợt chủ dự án review sau khi hệ thống được xây xong: phần việc chưa qua tự kiểm thì chưa ở trạng thái "Chủ dự án đã review" (mục 10.1). Nó không phải cổng chặn việc xây.
7. **Tài liệu lệch với code,** hoặc trạng thái ghi tay ở nhiều nơi.
8. **Hoá đơn AWS bất ngờ.** Không dựng hạ tầng AWS khi chưa có cảnh báo ngân sách và lệnh huỷ sạch.
9. **Cắt phạm vi để kịp hạn.** Ưu tiên là kiến thức, không phải xong sớm. Nếu trễ thì các mốc lùi theo, phạm vi giữ nguyên (mục 11.3).
10. **Chép quyết định từ các repo tham khảo** mà không kiểm chứng độc lập.

## 3. Ràng buộc

| Ràng buộc | Giá trị |
| --- | --- |
| Thời gian | Kế hoạch 22 tuần; quỹ giờ mỗi tuần của chủ dự án có hạn và được giữ ngoài repo. Đây là ước lượng, không phải hạn cứng (mục 11.3) |
| Người làm | Agent viết toàn bộ code; chủ dự án review theo từng chặng sau khi mọi chặng được xây xong (mục 10.3) |
| Máy phát triển | Một máy Windows 10. Không chạy cả hệ thống cùng lúc trên máy: mỗi lát làm việc nằm trong khoảng 8 GB RAM cho container |
| Môi trường làm việc | Windows gốc, dùng Git Bash. Container là Linux chạy qua Docker Desktop. CI chạy Linux |
| Ngân sách AWS | 20 USD mỗi tháng. Không giả định có free tier hay credit |
| Repo | Công khai trên GitHub (đã chốt). Mọi thứ trong repo ai cũng đọc được, kể cả ghi chú học |
| Tên miền | Dự án dùng một tên miền con của một tên miền có sẵn (mục 7.2) |
| Pháp lý | Dự án không thuộc tổ chức nào có giấy phép trung gian thanh toán |
| Ngôn ngữ | Tài liệu và trao đổi bằng tiếng Việt; code và comment bằng tiếng Anh |

Hệ quả của giới hạn RAM: không bao giờ chạy cả hệ thống cùng lúc trên máy. Mỗi "lát" (nhóm service chạy cùng nhau khi làm việc) phải nằm trong khoảng 8 GB RAM cho container.

Con số 8 GB là mức hướng dẫn, không phải giới hạn cứng. Nếu luồng của chặng 1 cùng bộ quan sát không vừa trên K8s trên máy, người xây được chạy bộ quan sát bằng Docker Compose bên ngoài cụm hoặc dùng chế độ một tiến trình của từng công cụ.

Chỗ trống ổ đĩa: agent đo chỗ trống trước khi bắt đầu chặng 0 (đã chốt). Agent không tự dọn hay chuyển dữ liệu Docker; việc đó do chủ dự án làm.

Mức cần có (ước tính của người viết, chưa đo): ổ chứa dữ liệu Docker còn ít nhất 35 GB trống, và ổ hệ thống còn ít nhất 15 GB trống. Ngưỡng 35 GB thay cho ước tính ban đầu 40 GB theo quyết định của chủ dự án ngày 2026-12-11. Lý do cần ổ hệ thống: kho tải về của Maven, npm, NuGet, Go và pip mặc định nằm trong thư mục người dùng trên ổ hệ thống. Chặng 0 đo dung lượng thật sau khi kéo đủ image của chặng 1 và ghi lại, kèm lệnh dọn định kỳ.

Mọi script của dự án phải chạy được cả trong Git Bash trên Windows lẫn trên Linux của CI (lựa chọn của người viết).

### 3.1 Bối cảnh pháp lý

Đây là bức tranh định hướng thiết kế, không phải tư vấn pháp lý.

- Vận hành ví điện tử, cổng thanh toán, thu hộ chi hộ cần giấy phép của Ngân hàng Nhà nước theo Nghị định 52/2024/NĐ-CP. Chỉ tổ chức mới được cấp.
- Thông tư 64/2024/TT-NHNN chỉ cho ngân hàng mở API cho bên thứ ba là ngân hàng hoặc tổ chức trung gian thanh toán. Chuẩn kỹ thuật của thông tư (REST, JSON, OAuth 2.0, TLS 1.2 trở lên, chữ ký JWS) là công khai và làm theo được.
- Cho vay ngang hàng và chấm điểm tín dụng thật nằm trong cơ chế thử nghiệm của Nghị định 94/2025/NĐ-CP, dành cho công ty.
- Luật Bảo vệ dữ liệu cá nhân số 91/2025/QH15 có hiệu lực từ 2026-01-01.
- Chưa xác minh: có thể đã có sửa đổi trong năm 2026 cho Nghị định 52 và Nghị định 94. Kết luận dưới đây không phụ thuộc vào con số cụ thể trong các văn bản đó.

Kết luận: pháp luật ràng buộc việc vận hành dịch vụ với tiền thật và khách hàng thật, không ràng buộc việc viết phần mềm nền tảng. Dự án giữ đúng các điều ở mục 2.3 thì không vướng.

## 4. Các cách tiếp cận đã xét

### 4.1 Độ rộng và độ sâu

| Cách | Mô tả | Đánh đổi |
| --- | --- | --- |
| **A. Lõi sâu, vệ tinh mỏng (đã chốt)** | Lõi Java đạt mức production. Mỗi ngôn ngữ khác một service mỏng có lý do thật. Công cụ trùng vai chỉ làm lab kèm so sánh | Các service vệ tinh không sâu |
| B. Phủ đều mọi mục | Mọi mục làm ngang nhau | Không mục nào sâu, khó trả lời khi bị hỏi xoáy |
| C. Chỉ stack lõi | Chỉ Java, PostgreSQL, Kafka, Redis, K8s, AWS | Mất bài toán ghép nhiều ngôn ngữ trong một hệ thống |

Chọn A vì yêu cầu gốc đòi sâu ở Java và hệ phân tán, còn mục đích "dự án mẫu" cần phần ghép nhiều ngôn ngữ.

### 4.2 Miền nghiệp vụ

| Miền | Phủ danh sách | Kiểu khó |
| --- | --- | --- |
| **Ví trắng nhãn cho fintech (đã chốt)** | Đủ 7 mục fintech (eKYC, ví, QR, Napas và Citad, open banking, cho vay, payment platform); mạnh về saga, ACID, event sourcing; khớp nhất với yêu cầu gốc | Độ chính xác: tiền không được mất hay nhân đôi |
| E-commerce | Mạnh về tìm kiếm, CDN, micro frontend; chỉ 2 đến 3 mục fintech | Bề rộng, khối lượng giao diện lớn |
| Bán vé concert | Mạnh về tải đột biến; miền nghiệp vụ nhỏ, khó chia đủ 9 service | Một điểm rất khó, cần hạ tầng đo tải đắt |

Trong ví trắng nhãn, tenant là công ty fintech vận hành một thương hiệu ví riêng, không phải merchant (đã chốt). Mô hình tenant là merchant (kiểu cổng thanh toán) đơn giản hơn nhưng ví, cho vay và eKYC sẽ gượng.

Điểm yếu đã chấp nhận: ví trắng nhãn yếu ở phần web công khai tải lớn, và dừng ở mức không có tiền thật lâu hơn hai miền kia.

### 4.3 Nơi chạy

| Cách | Mô tả | Đánh đổi |
| --- | --- | --- |
| **A. Máy chạy từng lát, AWS dựng theo đợt rồi huỷ (đã chốt)** | Hằng ngày chỉ bật nhóm service đang làm. Tới mốc thì Terraform dựng cả hệ thống trên AWS rồi huỷ | Không có môi trường chạy thường trực |
| B. AWS chạy thường trực | Giống vận hành thật nhất | Vượt xa ngân sách |
| C. Chỉ chạy trên máy | Không tốn tiền | Không bao giờ thấy cả hệ thống chạy; phần AWS chưa kiểm chứng |

### 4.4 Thứ tự xây

| Cách | Mô tả | Đánh đổi |
| --- | --- | --- |
| **A. Một luồng tiền xuyên suốt trước, rồi mở rộng (đã chốt)** | Bốn tuần đầu làm một luồng chuyển tiền đi qua mọi tầng thật. Sau đó mỗi chặng thêm một năng lực | Giai đoạn đầu mọi tầng đều mỏng, phải quay lại làm dày |
| B. Hạ tầng trước, service sau | Tháng đầu chỉ dựng nền | 4 đến 6 tuần không có luồng nghiệp vụ; hạ tầng thiết kế khi chưa có nhu cầu thật |
| C. Lõi Java một khối trước, tách service sau | Sâu về Java sớm nhất | Phần hệ phân tán và vận hành đến muộn, dễ bị cắt khi hết giờ |

Chọn A vì với quỹ giờ mỗi tuần có hạn, rủi ro lớn nhất là tới tháng thứ ba vẫn chưa có gì chạy trọn vẹn. A cũng là cách duy nhất để từ khi hết tháng thứ ba của dự án đã có một hệ thống trình bày được, trong khi vẫn xây tiếp.

### 4.5 Thời hạn

Kế hoạch xây 5 tháng. Mốc trình bày được đầu tiên là khi xong chặng 3, theo kế hoạch là hết tháng thứ ba của dự án (đã chốt).

Hạn 5 tháng không cứng (chủ dự án quyết ngày 2026-12-11, thay cho quyết định trước đó là hạn cứng và cắt phạm vi khi trễ). Ưu tiên là kiến thức. Khi trễ, phạm vi giữ nguyên và các mốc lùi theo.

## 5. Sản phẩm

Tên dùng trong tài liệu và repo: `wallet-platform` (đã chốt). Tên thương hiệu hiển thị là của từng tenant, lấy từ cấu hình.

### 5.1 Các vai

| Vai | Là ai | Dùng giao diện nào |
| --- | --- | --- |
| Người vận hành nền tảng | Chủ nền tảng | Trang vận hành (Angular) |
| Nhân viên của tenant | Người của công ty fintech thuê nền tảng | Trang quản trị tenant (React) |
| Người dùng ví | Khách hàng cuối của tenant | Ứng dụng ví trên web (Next.js) |
| Merchant | Cửa hàng nhận thanh toán, thuộc một tenant | Cổng merchant (Vue) |
| Bên thứ ba | Ứng dụng ngoài truy cập dữ liệu theo sự đồng ý của người dùng | API mở |
| Đối tác bên ngoài | Ngân hàng, mạng chuyển mạch, nhà cung cấp eKYC | Bộ giả lập |

### 5.2 Năng lực nghiệp vụ

1. Mở tenant, cấu hình phí, hạn mức, thương hiệu.
2. Mở tài khoản người dùng và eKYC.
3. Ví và sổ cái: số dư, bút toán kép, giữ tiền, hạn mức.
4. Chuyển tiền nội bộ giữa hai ví trong cùng tenant.
5. Chuyển tiền liên ngân hàng qua bộ giả lập mạng chuyển mạch.
6. Thanh toán QR cho merchant.
7. Đối soát cuối ngày và báo cáo.
8. Cho vay: hồ sơ, chấm điểm, giải ngân, lịch trả, tính lãi.
9. API mở cho bên thứ ba theo chuẩn kỹ thuật của Thông tư 64.
10. Thông báo: đẩy qua trình duyệt, email, hộp thư trong ứng dụng.
11. Chấm điểm rủi ro giao dịch và trợ lý AI cho nhân viên vận hành.

### 5.3 Ba nấc đưa vào dùng thật

| Nấc | Nội dung | Ai làm được | Trong 5 tháng |
| --- | --- | --- | --- |
| 1 | Nền tảng đầy đủ chạy với bộ giả lập, cộng một kết nối tới sandbox của một nhà cung cấp thanh toán thật | Cá nhân | Xây |
| 2 | Tiền thật đi qua cổng thanh toán có giấy phép vào thẳng tài khoản ngân hàng của người bán; hệ thống không giữ tiền | Có thể là cá nhân, tuỳ điều kiện nhà cung cấp (chưa xác minh) | Chỉ thiết kế sẵn đường |
| 3 | Ví có số dư thật, do tenant có giấy phép vận hành | Cần công ty hoặc đối tác có giấy phép | Chỉ thiết kế sẵn đường |

Ba yêu cầu thiết kế để lên nấc sau không phải viết lại (đã chốt):

- Mỗi đối tác bên ngoài đứng sau một lớp chuyển đổi riêng. Bộ giả lập, sandbox và kết nối thật thay được cho nhau bằng cấu hình.
- Phần tuân thủ làm thật: nhật ký kiểm toán không sửa được, mã hoá dữ liệu cá nhân, ghi nhận sự đồng ý, đối soát cuối ngày, cô lập dữ liệu giữa các tenant.
- Không đi tắt kiểu demo; có sao lưu, khôi phục và quy trình xử lý sự cố.

## 6. Kiến trúc

### 6.1 Bản đồ service (đã chốt)

```text
 Next.js (ví người dùng)   React (quản trị tenant)   Vue (merchant)   Angular (vận hành)
            └──────────────────────┬──────────────────────┘
                              [1] Cổng API ── Keycloak
                                   │
                              [5] BFF (GraphQL)
                                   │ gRPC
      ┌──────────────┬─────────────┼──────────────┬───────────────┐
 [2] Ví và sổ cái  [3] Điều phối  [4] Cho vay   [8] Quản trị    [9] eKYC, rủi ro, AI
     PostgreSQL        thanh toán     Oracle        tenant, merchant
                       Axon                         MySQL
                         │ gRPC
                  [7] Kết nối ngân hàng ── TCP ── bộ giả lập mạng chuyển mạch và ngân hàng

 Kafka: mọi service phát và nghe sự kiện  ──▶  [6] Thông báo (MongoDB, RabbitMQ)
```

| # | Service | Ngôn ngữ, dữ liệu | Việc nó làm | Độ sâu | Chặng |
| --- | --- | --- | --- | --- | --- |
| 1 | Cổng API | Java (Spring Cloud Gateway), Redis | Xác thực token, nhận diện tenant, giới hạn tần suất, ngắt mạch | Sâu | 1 |
| 2 | Ví và sổ cái | Java, PostgreSQL | Số dư, bút toán kép, giữ tiền, hạn mức | Sâu nhất | 1, 2 |
| 3 | Điều phối thanh toán | Java, Axon | Chuyển tiền liên ngân hàng, QR; saga và bù trừ khi lỗi | Sâu | 3 |
| 4 | Cho vay | Java, Oracle | Hồ sơ vay, lịch trả, tính lãi, chạy lô cuối ngày | Vừa | 7 |
| 5 | BFF | NestJS, GraphQL | Gom dữ liệu cho các giao diện, gọi lõi qua gRPC | Mỏng | 6 |
| 6 | Thông báo | NestJS, MongoDB, RabbitMQ | Nghe sự kiện Kafka, gửi thông báo đẩy và email, thử lại khi lỗi | Mỏng | 1 |
| 7 | Kết nối ngân hàng | Go, TCP và gRPC | Nói chuyện với bộ giả lập qua TCP | Mỏng | 3 |
| 8 | Quản trị tenant, merchant, đối soát | .NET, MySQL | Mở tenant, cấu hình phí, merchant, báo cáo đối soát | Mỏng | 6 |
| 9 | Mở tài khoản, eKYC, rủi ro, AI | Python | Luồng eKYC, chấm điểm gian lận và tín dụng, trợ lý AI | Mỏng | 5 |

Lý do chọn ngôn ngữ cho service vệ tinh: NestJS vì các mục KafkaJS, grpc-js và bộ OpenTelemetry cho Node trong yêu cầu gốc thuộc về đây. Go vì giữ nhiều kết nối TCP dài và xử lý đồng thời cao. Python vì hệ sinh thái AI. .NET có lý do yếu nhất: giữ để có bài toán ghép thêm một stack; chủ dự án đã biết điều này và đồng ý giữ.

Cổng API gồm hai lớp (đã chốt ngày 2026-12-11, nguồn ở mục 16):

- Cổng ứng dụng là Spring Cloud Gateway. Logic ở cổng của hệ thống này là logic nghiệp vụ (đối chiếu tenant từ tên miền với token, giới hạn tần suất theo tenant), nên viết bằng Java và có test. Các phương án đã xét và loại làm cổng chính: Kong (cộng đồng báo bản mã nguồn mở ngừng phát hành image từ 3.10, chưa thấy thông báo chính thức), Apache APISIX (logic riêng viết bằng Lua), Envoy Gateway (logic nghiệp vụ phải đẩy ra service ngoài), AWS API Gateway (không chạy được trên máy).
- Lớp biên của cụm K8s dùng Gateway API, không dùng Ingress kiểu cũ: ingress-nginx đã ngừng bảo trì từ tháng 3 năm 2026. Bản cài Gateway API chọn ở chặng 1.
- Apache APISIX là lab ở chặng 7, khi API mở cần quản lý bên thứ ba và hạn ngạch, kèm trang so sánh với Spring Cloud Gateway.

Các giao diện nào là lâu dài (lựa chọn của người viết):

- REST qua cổng API là hợp đồng công khai lâu dài của các service lõi, có phiên bản và có kiểm tra phá tương thích ngay từ chặng 1. API mở ở chặng 7 xây trên chính nó. Cổng API chuyển REST thẳng tới service, và chuyển GraphQL tới BFF.
- BFF (chặng 6) là một bên dùng thêm, phục vụ giao diện, gọi lõi qua gRPC. Trước chặng 6, giao diện gọi REST.
- Service lõi có mặt gRPC từ chặng 3, khi service điều phối thanh toán cần gọi sổ cái.
- Chuyển tiền nội bộ luôn là một thao tác của riêng service ví và sổ cái, trong một giao dịch cơ sở dữ liệu, kể cả sau chặng 3. Service điều phối thanh toán chỉ lo các luồng có nhiều bên tham gia. Sự tương phản này có chủ ý: nó cho thấy khi nào không cần saga.

Trước chặng 5 và 6, tenant và người dùng được nạp sẵn bằng dữ liệu mẫu qua migration, không viết cứng trong code.

Thành phần dùng sẵn: Keycloak, Kafka, Axon Server, Redis, bộ Grafana.

Bộ giả lập đối tác: mạng chuyển mạch và ngân hàng (chặng 3), nhà cung cấp eKYC (chặng 5). Mỗi bộ phải chủ động gây được lỗi: trễ, hết giờ, trả lời trùng, trả lời sai thứ tự, mất kết nối.

### 6.2 Giao tiếp

| Kiểu | Dùng ở đâu |
| --- | --- |
| REST | Từ bên ngoài vào cổng API; API mở |
| GraphQL | Giữa giao diện và BFF |
| gRPC | Gọi đồng bộ giữa các service nội bộ |
| Kafka | Sự kiện bất đồng bộ giữa các service |
| TCP | Chỉ giữa service kết nối ngân hàng và bộ giả lập |
| RabbitMQ | Chỉ bên trong service thông báo, làm hàng đợi việc gửi có thử lại |

Hợp đồng giao tiếp (đặc tả API, lược đồ sự kiện, file protobuf) nằm trong repo, có phiên bản, sinh code cho từng ngôn ngữ, và CI kiểm tra thay đổi có phá tương thích không. Định dạng lược đồ sự kiện để người xây chọn ở chặng 1.

Ghi sự kiện ra Kafka phải nguyên tử với giao dịch cơ sở dữ liệu sinh ra nó (mẫu outbox hoặc tương đương).

### 6.3 Dữ liệu

- Mỗi service sở hữu cơ sở dữ liệu của mình. Không service nào đọc thẳng cơ sở dữ liệu của service khác.
- Sổ cái dùng bút toán kép. Bất biến bắt buộc: tổng nợ bằng tổng có trong mỗi giao dịch; số dư không âm trừ khi tài khoản được phép; cùng một yêu cầu gửi lại nhiều lần chỉ ghi một lần.
- Cô lập tenant: mặc định dùng chung lược đồ với cột tenant và Row-Level Security của PostgreSQL. Phương án lược đồ riêng cho mỗi tenant được so sánh trong một trang quyết định ở chặng 2.
- Sổ cái dùng ACID thuần trên PostgreSQL. Điều phối thanh toán dùng event sourcing với Axon. Hai kiểu đặt cạnh nhau có chủ ý, để so sánh.

### 6.4 Định danh và phân quyền

Keycloak lo đăng nhập, SSO, OAuth2 và OIDC, vai trò và quyền. Mô hình tenant trong Keycloak (một realm dùng tính năng tổ chức, hay mỗi tenant một realm) để người xây chọn ở chặng 1 sau khi tra tài liệu, ghi thành trang quyết định.

Hai điều về tenant mà mô hình trên phải thoả (lựa chọn của người viết):

- Mỗi tenant có tên miền con và thương hiệu riêng trên ứng dụng ví. Tenant được xác định từ tên miền của yêu cầu và phải khớp với thông tin tenant trong token; không khớp thì từ chối. Trên máy dùng tên miền con của `localhost`. Trên AWS, tenant nằm dưới tên miền con dành cho dự án, dạng `<tenant>.<tên miền con của dự án>.<tên miền gốc>` (mục 7.2).
- Danh tính người dùng độc lập giữa các tenant. Cùng một người ở hai tenant là hai tài khoản không liên quan, vì mỗi tenant là một công ty riêng với khách hàng riêng. Mọi khoá duy nhất trong sổ cái đều gồm mã tenant.

### 6.5 Giao diện

Next.js làm khung chính và ứng dụng ví. React, Vue, Angular là các phần được nhúng vào. Cách ghép (Module Federation, multi-zones hay cách khác) để người xây chọn ở chặng 6. Yêu cầu: đăng nhập một lần dùng chung, bộ token thiết kế dùng chung.

### 6.6 Yêu cầu xuyên suốt

- Mọi lời gọi ra ngoài service có giới hạn thời gian, thử lại có giới hạn, và ngắt mạch.
- Mọi lệnh ghi tiền nhận một khoá chống trùng do bên gọi cấp.
- Một yêu cầu mang cùng một mã trace qua mọi service, kể cả qua Kafka.
- Giao diện và thông báo lỗi của API hỗ trợ đa ngôn ngữ (tiếng Việt, tiếng Anh) ngay từ đầu.
- Không có bí mật trong repo.

## 7. Nền tảng và vận hành

### 7.1 Môi trường

| Môi trường | Chạy gì | Khi nào |
| --- | --- | --- |
| Lát trên máy (Docker Compose) | Nhóm service đang làm và phụ thuộc trực tiếp | Hằng ngày |
| K8s trên máy | Một lát, triển khai bằng Helm | Khi kiểm chứng việc đóng gói và triển khai |
| AWS dựng theo đợt | Cả hệ thống | Tại các mốc: đo tải, diễn tập sự cố, quay bằng chứng |

Mỗi lát bật bằng một lệnh. Phiên bản công cụ được khoá. Mỗi hướng dẫn chạy ghi ngày gần nhất nó được chạy thành công.

### 7.2 AWS trong ngân sách 20 USD

- 20 USD là toàn bộ hoá đơn AWS của một tháng, gồm cả các khoản tồn tại thường trực (ECR, vùng Route 53, S3, địa chỉ IP công khai). Cảnh báo ở 50% và 80%; hàm chặn ngân sách chạy ở 100%. Phần chưa tiêu không cộng dồn sang tháng sau (lựa chọn của người viết).
- K8s trên AWS đi hai bước (đã chốt ngày 2026-12-11):
  - Chặng 1 đến 3: bản phân phối K8s gọn nhẹ tự cài trên EC2. Giai đoạn đầu cần ít thành phần để học K8s từ nền, và môi trường này giống môi trường trên máy. Nó cũng dùng thẳng EC2, EBS, Security Group, Elastic IP, Systems Manager trong yêu cầu gốc.
  - Từ chặng 4: môi trường AWS chuyển sang EKS như một phần chính thức, kèm trang so sánh hai cách. Lý do: EKS là thứ các công ty dùng AWS chạy thật.
  - Phí control plane của EKS là 0,10 USD mỗi cụm mỗi giờ khi phiên bản K8s còn trong hỗ trợ chuẩn, và 0,60 USD khi sang hỗ trợ mở rộng. Dựng rồi huỷ theo đợt thì khoản này nằm trong 20 USD; luôn dùng phiên bản còn trong hỗ trợ chuẩn. Tài liệu AWS chỉ ghi việc tạo cụm mất "vài phút"; thời gian dựng và huỷ thật được đo ở chặng 4.
  - Mục tiêu học là dùng K8s làm nền chạy ứng dụng, không phải quản trị cụm ở mức kubeadm.
- Không có bản demo chạy thường trực. Bằng chứng là bản ghi demo và trang tài liệu.
- Kafka, PostgreSQL, Redis chạy trong cụm. Không dùng dịch vụ managed đắt tiền.
- Dịch vụ AWS dùng thật: S3 và CloudFront (phát file tĩnh của giao diện và trang tài liệu), ECR, Route 53, SES (email), CloudWatch, Systems Manager, Lambda (hàm chặn ngân sách: tự huỷ tài nguyên khi cảnh báo ngân sách kích hoạt).
- Oracle chỉ chạy trên máy.
- Trước lần dựng đầu tiên phải có: cảnh báo ngân sách, lệnh huỷ sạch đã thử, và bảng tính chi phí mỗi giờ theo bảng giá hiện hành. Mọi con số chi phí nêu trong buổi trao đổi là ước tính thô chưa kiểm.
- Mỗi buổi dựng ghi lại thời gian và chi phí thực tế.
- Tên miền: dùng một tên miền con của một tên miền có sẵn (đã chốt). Tên miền con này được uỷ quyền cho một vùng Route 53 bằng bản ghi NS đặt ở nơi đang quản lý tên miền gốc; tên miền gốc và các bản ghi khác của nó không bị đụng tới. Vùng Route 53 tồn tại thường trực nên phí của nó tính vào 20 USD. Chứng chỉ TLS dạng wildcard chỉ phủ một cấp tên miền con, nên tenant phải nằm ngay dưới tên miền con của dự án. Tên miền là giá trị cấu hình, không viết cứng trong code hay Terraform.
- Ai chạy (đã chốt): agent chạy lệnh dựng và huỷ bằng một tài khoản IAM quyền hẹp do chủ dự án tạo. Phiên điều phối báo chủ dự án trước khi buổi dựng đầu tiên bắt đầu, và báo thời gian cùng chi phí thực tế sau mỗi buổi dựng; không buổi nào phải chờ chủ dự án duyệt khi còn trong trần (quyết ngày 2026-12-26; đây là cách người viết đọc câu "không cần tôi approve" của chủ dự án). Thông tin đăng nhập nằm trên máy phát triển, không vào repo.

### 7.3 CI/CD

- Đường chính: GitHub Actions, chỉ build và test phần bị ảnh hưởng, có Gitleaks, Trivy, SonarQube (đã chốt ngày 2026-12-11). Lý do: repo công khai trên GitHub chạy được mà không cần máy chủ CI; việc triển khai do ArgoCD lo nên công cụ CI chỉ build, test và đẩy image.
- Triển khai lên K8s theo GitOps bằng ArgoCD từ chặng 4. Trước đó triển khai bằng Helm.
- Jenkins là pipeline đầy đủ thứ hai ở chặng 4, không phải lab chạy một lần (đã chốt): Jenkins chạy trên K8s, mỗi lần build một pod, đủ các bước như đường chính kể cả quét bảo mật. Lý do: khảo sát JetBrains 2026 xếp Jenkins thứ ba trong tổ chức sau GitHub Actions và GitLab CI, và phân tích năm 2025 của họ ghi nhận ở doanh nghiệp lớn GitHub Actions chưa thay được Jenkins. Jenkins bật khi cần, không chạy thường trực.
- CircleCI là lab: cùng pipeline viết lại, chạy một lần, so sánh.

### 7.3.1 Monorepo

Nx là công cụ monorepo chính; Turborepo là lab trên phần JS/TS ở chặng 6, kèm trang so sánh (đã chốt ngày 2026-12-11).

- Lý do: hợp đồng dùng chung (protobuf, OpenAPI, sự kiện) sinh code cho năm ngôn ngữ, nên sửa một hợp đồng phải build và test lại mọi service dùng nó. Nx có plugin chính thức cho Gradle, Maven và .NET, tự đọc file build để dựng đồ thị phụ thuộc. Turborepo chạy ngôn ngữ khác qua script trong `package.json`; tài liệu của nó ghi rõ không đọc tham chiếu `.csproj` và phụ thuộc phải khai tay, giữ đồng bộ tay.
- Giới hạn của Nx: Go và Python chỉ có plugin cộng đồng (`@nx-go/nx-go`, `@nxlv/python`) hoặc khai lệnh tay.
- Chặng 0 phải chạy thử plugin Maven hoặc Gradle của Nx trên Windows với Git Bash trước khi dựng repo. Trang tài liệu của Nx không nói gì về Windows.

### 7.4 Quan sát

- Đường chính: OpenTelemetry gửi về Prometheus (metric), Loki (log), Tempo (trace), xem trên Grafana.
- Yêu cầu gốc ghi Promtail. Promtail đã hết vòng đời ngày 2026-03-02 và không còn được bảo trì; Grafana chỉ định Grafana Alloy thay thế. Dự án dùng Alloy.
- ELK và Datadog là lab.

### 7.5 Hạ tầng bằng code

Terraform là chính, thêm Terragrunt ở chặng 4 để tách môi trường. CloudFormation là lab với một stack nhỏ.

### 7.6 Kiểm thử

Unit, integration (cơ sở dữ liệu và Kafka thật trong container), contract (giữa các service và cho sự kiện), E2E bằng Playwright, đo tải. Cypress và Selenium là lab.

Công cụ đo tải: k6 (đã chốt ngày 2026-12-11). Kịch bản viết bằng JS/TS; gRPC nằm trong mô-đun lõi `k6/net/grpc`; Kafka qua phần mở rộng `xk6-kafka`; số đo đẩy về Prometheus qua remote write nên xem được cạnh metric của hệ thống trên Grafana. Chạy phân tán trên K8s bằng k6-operator. Hai điểm phải tính tới: đầu ra remote write còn ở trạng thái thử nghiệm, và khi chạy phân tán thì ngưỡng không được tính gộp giữa các runner.

Công cụ contract test, mỗi loại hợp đồng một công cụ (đã chốt ngày 2026-12-11):

| Hợp đồng | Công cụ | Kiểm gì |
| --- | --- | --- |
| REST giữa các service | Pact, kèm Pact Broker tự chạy và lệnh `can-i-deploy` trong pipeline | Điều bên gọi mong đợi có được bên cung cấp đáp ứng không; chặn triển khai nếu chưa có kết quả xác minh |
| Sự kiện Kafka | Pact cho message, cộng chế độ tương thích của schema registry | Sự kiện mới có phá bên nghe không. Pact kiểm nội dung message mà không cần Kafka chạy |
| gRPC | `buf breaking` và `buf lint` | Thay đổi protobuf có phá tương thích không. Bắt đầu với nhóm luật `FILE` |
| REST công khai | oasdiff | Đặc tả OpenAPI có thay đổi phá vỡ không; `--fail-on WARN` làm CI báo lỗi ở cả mức `warning` lẫn `error` (chủ dự án quyết ngày 2026-12-26) |

Chọn Pact thay vì Spring Cloud Contract vì hệ thống có năm ngôn ngữ; tài liệu của Pact khuyên cân nhắc Spring Cloud Contract khi mọi service đều là Spring. Schema registry nào (Confluent hay Apicurio) và chế độ tương thích nào chọn ở chặng 1.

### 7.7 Chi phí ngoài AWS

Trợ lý AI ở chặng 5 là một tính năng của sản phẩm: service Python gọi API của một mô hình ngôn ngữ khi chạy. Khoản này tính tiền theo lượng dùng và tách khỏi chi phí của agent viết code.

- Dùng Claude API (đã chốt). Khoá API nằm ngoài repo.
- Nhà cung cấp mô hình đứng sau một lớp chuyển đổi, như mọi đối tác bên ngoài khác. Test và CI dùng bản giả, không gọi API thật.
- Trần chi cho lời gọi thật: 5 USD cho cả dự án, đặt thành hạn mức chi ở phía nhà cung cấp nếu có (lựa chọn của người viết).
- Mô hình chọn ở chặng 5 theo bảng giá lúc đó.

## 8. Bảng bao phủ danh sách công nghệ

Mỗi mục trong `raw-expectiation.txt` được đăng ký thành một trang trong `docs/topics/` hoặc `docs/labs/` ngay ở chặng 0, kèm trạng thái. Phân loại ban đầu:

| Mức | Nghĩa | Các mục |
| --- | --- | --- |
| Sâu | Dùng thật trong lõi, có test, số đo, trang quyết định | Java Spring Boot, system design, hệ phân tán, API gateway, PostgreSQL, Kafka, EKS, Jenkins, Keycloak và OAuth2/OIDC/SSO, event sourcing và CQRS, Axon Framework và Axon Server, saga, gRPC, Redis, DDD, TDD, monorepo, đa tenant, SaaS, K8s, Helm, ArgoCD, Terraform, GitHub Actions cùng Gitleaks, Trivy, SonarQube, OpenTelemetry, Prometheus, Grafana, Loki, Tempo, ACID, indexing, replication, nhất quán cuối, circuit breaker, cân bằng tải, co giãn ngang, bốn tầng test, Playwright, ví điện tử, payment platform, chuyển tiền liên ngân hàng, quy trình làm việc với agent |
| Mỏng | Có một chỗ dùng thật trong hệ thống | NestJS, .NET, Go, Python, Next.js, React, Vue, Angular, micro frontend, GraphQL, MySQL, MongoDB, Oracle, RabbitMQ, TCP, KafkaJS, grpc-js, các gói OpenTelemetry cho Node, công cụ đẩy log, Terragrunt, Nginx, Linux server, các dịch vụ AWS ở mục 7.2, sharding, consistent hashing, eKYC, thanh toán QR, cho vay, open banking, thông báo đẩy, tích hợp LLM |
| Lab | Chạy một lần, có trang so sánh với công cụ chính | CircleCI, ELK, Datadog, Podman, OpenShift, Red Hat (ảnh nền UBI), CloudFormation, Cypress, Selenium, Turborepo, Apache APISIX |
| Giải thích | Trang kiến thức kèm một thí nghiệm nhỏ | Consensus, định lý CAP, đánh đổi monolith và microservices, Citad |

Phân loại này được chỉnh khi thiết kế từng chặng.

## 9. Tổ chức tài liệu (đã chốt)

### 9.1 Cấu trúc

```text
README.md                  lối vào duy nhất: bản đồ đọc và trạng thái hiện tại
docs/
  architecture/            theo arc42, sơ đồ C4 viết bằng code
    06-runtime-view/       đường đi của từng yêu cầu qua hệ thống, kèm ảnh trace thật
    09-decisions/          các quyết định theo mẫu MADR
    12-glossary.md         bảng thuật ngữ
  features/                mỗi tính năng nghiệp vụ một thư mục
    <tên>/feature.yaml     trạng thái, service liên quan, kiến thức liên quan
    <tên>/README.md        nó làm gì, checklist tiêu chí hoàn thành
  topics/<nhóm>/<mục>.md   mỗi mục kiến thức một trang, câu hỏi tự kiểm ở đầu
  how-to/                  bật hệ thống, dựng và huỷ AWS, xử lý sự cố
  reference/               API, sự kiện, cấu hình; phần lớn sinh tự động
  labs/                    so sánh các công cụ trùng vai
  interview/               câu hỏi kiểu phỏng vấn theo chủ đề
  STATUS.md                sinh tự động, không sửa tay
changes/                   lưu trữ theo chặng: thiết kế, kế hoạch, bằng chứng
services/<tên>/README.md   tài liệu nằm cạnh code: cách chạy, cấu trúc bên trong
```

Tên thư mục bằng tiếng Anh, nội dung bằng tiếng Việt.

### 9.2 Quy tắc

1. Tài liệu trong `docs/` mô tả hệ thống như nó đang là. Thứ tự xây chỉ là lịch sử, nằm trong `changes/`.
2. Tính năng và kiến thức là hai danh mục riêng, liên kết chéo.
3. Mỗi thư mục trong `docs/` có `README.md` làm mục lục, sinh tự động từ phần khai báo ở đầu mỗi file.
4. `topics/` chia thư mục con theo nhóm chính, 15 nhóm. Chủ đề thuộc nhiều nhóm thì khai nhóm phụ và mục lục liệt kê ở cả các nhóm đó.
5. Mỗi trang kiến thức khai ở đầu file: nhóm, mức (cốt lõi hay tham khảo), trạng thái xây, trạng thái học, ngày ôn gần nhất. Trạng thái xây và trạng thái học tách riêng.
6. Trạng thái chỉ ghi ở một nơi. `STATUS.md` và các mục lục do script gom, và CI báo lỗi nếu chúng lệch với nguồn.
7. Trang kiến thức mở đầu bằng câu hỏi tự kiểm, lời giải thích nằm sau.
8. Mỗi quyết định đáng kể có một trang ghi cả phương án đã loại và lý do loại.
9. Tài liệu trỏ tới đường dẫn code cụ thể; CI báo lỗi khi đường dẫn không còn.
10. Sửa tài liệu trong cùng thay đổi với code.
11. File làm việc (prompt, trao đổi, bản nháp) không nằm trong `docs/`.
12. Một trang web tài liệu có thanh bên và tìm kiếm toàn văn dựng từ chính các file này. Công cụ chọn ở chặng 0. Material for MkDocs đã ngừng phát triển tính năng và ở chế độ bảo trì: chỉ còn sửa lỗi nghiêm trọng và lỗ hổng bảo mật tới ngày 2027-05-05, khi bảo trì kết thúc, tức là trước khi dự án xong (mục 11.4); vì vậy loại.

### 9.3 Sơ đồ

Nguồn sơ đồ là text trong repo. Sơ đồ sinh được từ thứ thật thì sinh, không vẽ tay. Mỗi loại kiến thức dùng chuẩn ký hiệu của nó.

| Loại | Chuẩn | Công cụ | Từ chặng |
| --- | --- | --- | --- |
| Kiến trúc hệ thống | C4 | Structurizr DSL, kiểm và xuất bằng Structurizr CLI chạy trong Docker qua `scripts/c4.sh` | 0 |
| Luồng gọi giữa service | UML sequence | Mermaid | 0 |
| Vòng đời giao dịch, khoản vay | UML state | Mermaid | 1 |
| Lược đồ cơ sở dữ liệu | ER | tbls sinh từ cơ sở dữ liệu thật trong CI | 1 |
| Sự kiện và API | AsyncAPI, OpenAPI | EventCatalog | 4 |
| Hạ tầng AWS | Icon chính thức của AWS | draw.io, qua MCP server chính thức | 4 |
| Quy trình nghiệp vụ | BPMN | Chưa chọn | 5 |
| Bản đồ miền nghiệp vụ | Context map | Chưa chọn | 0 |

tbls không liệt kê Oracle trong các cơ sở dữ liệu nó hỗ trợ (có yêu cầu hỗ trợ ở issue số 155 của dự án). Công cụ vẽ lược đồ cho service cho vay chọn ở chặng 7 sau khi tra. Ba chặng đầu chỉ dùng Mermaid, Structurizr và tbls. Chưa cài MCP server nào; việc cài cần chủ dự án đồng ý.

## 10. Cách làm việc

### 10.1 Đơn vị review

Công việc được chia thành các đơn vị review: mỗi đơn vị đủ nhỏ để chủ dự án review trong một lần ngồi không quá 2 giờ. Mỗi đơn vị giao kèm:

- Thay đổi gì và vì sao, kèm trang quyết định nếu có lựa chọn đáng kể.
- Bằng chứng nó chạy đúng: kết quả test, số đo, ảnh chụp.
- Cập nhật các trang tài liệu mà nó chạm tới (tính năng, kiến thức, đường đi của yêu cầu).
- Vài câu hỏi kiểu phỏng vấn cho phần kiến thức mới.

Một đơn vị xong khi: qua mọi cổng chất lượng (lint, test, độ phủ test, build), bằng chứng có đủ, tài liệu đã cập nhật, và chủ dự án tự trả lời được các câu hỏi.

Từ ngày 2026-12-26 có hai trạng thái riêng ([0027](../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md)):

- **Đã xây và kiểm chứng:** đơn vị đã merge theo quy tắc merge ở mục 10.3 (vòng soát độc lập đạt, `check` và `gitleaks` qua trên commit mới nhất).
- **Chủ dự án đã review:** chủ dự án đã học đơn vị và trả lời được các câu hỏi tự kiểm. Câu "Một đơn vị xong khi" ở trên định nghĩa trạng thái này.

Một chặng là "đã xây" khi mọi task của nó đã merge, vòng soát cuối cho cả chặng đã làm, và bản ghi chặng, hướng dẫn học `changes/stage-<n>/study-guide.md` cùng tag `stage-<n>-built` đã có. Một chặng "đóng" chỉ khi chủ dự án đã review nó.

Mỗi đơn vị để lại một bản ghi trong `changes/<chặng>/`: số giờ review thực tế, kết quả tự kiểm, liên kết tới thay đổi. Hai mục đầu ghi "Chưa có" cho tới khi chủ dự án review. Bản ghi này có từ đơn vị đầu tiên, vì nó là nguồn để tính số giờ review (mục 11.3) và là một phần của bộ bằng chứng về quy trình làm việc với agent. Bản ghi phiên làm việc thô của agent không đưa vào repo (lựa chọn của người viết).

### 10.2 Quy trình với agent

Mỗi chặng đi qua: làm rõ yêu cầu, thiết kế, kế hoạch, xây, review. Từ ngày 2026-12-26, đầu mỗi chặng agent liệt kê các câu hỏi còn mở, chọn câu trả lời cho từng câu trong phạm vi thiết kế, ghi câu đáng kể thành trang quyết định `proposed`, rồi làm tiếp; ý kiến của chủ dự án đến ở điểm dừng sau chặng 1, khi review, hoặc bất cứ lúc nào chủ dự án đưa ra. Kế hoạch của chặng do agent viết, được soát độc lập rồi thực hiện mà không chờ chủ dự án duyệt; bước review của chủ dự án làm theo từng chặng sau khi mọi chặng đã xây (mục 10.3). Thiết kế và kế hoạch của chặng lưu trong `changes/<chặng>/`.

Khi một bước kiểm tra không cho kết quả mong đợi, agent làm task dừng và báo phiên điều phối. Phiên điều phối quyết trong phạm vi thiết kế, ghi quyết định, lý do và cái giá nếu sai vào bản ghi đơn vị (lựa chọn đáng kể thì thêm một trang quyết định `proposed`), rồi làm tiếp. Bản ghi chặng liệt kê các quyết định này cho chủ dự án. Không bao giờ nới hay bỏ một kiểm tra, không lặng lẽ đổi công cụ.

Cuối mỗi chặng, phiên điều phối tạo tag git `stage-<n>-built` trên `main`, và chặng có hướng dẫn học `changes/stage-<n>/study-guide.md`: thứ tự đọc, chạy gì, đọc bản ghi đơn vị và trang quyết định nào, các câu hỏi tự kiểm. Chủ dự án checkout tag để học hệ thống đúng như nó ở chặng đó.

Mọi lựa chọn công nghệ phải được tra tài liệu chính thức trước khi quyết. Quy trình này được viết thành tài liệu ở chặng 0 và là một phần của bộ bằng chứng.

### 10.3 Quyền của agent

Đã chốt:

- Agent xây mọi chặng (0 đến 7) theo thứ tự, không chờ chủ dự án review đơn vị, duyệt kế hoạch chặng hay nhận trang quyết định. Chủ dự án review theo từng chặng sau khi mọi chặng đã xây (chủ dự án quyết ngày 2026-12-26, thay cho quy tắc trước đó giới hạn việc của agent theo lượng chủ dự án review được mỗi tuần; [0027](../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md)). Các task làm lần lượt, không song song.
- Có một điểm dừng: khi chặng 1 đã xây, agent dừng. Chủ dự án chạy demo chuyển tiền và đọc một trang tóm tắt (khoảng một giờ, không phải review từng task). Chặng 2 không bắt đầu khi chủ dự án chưa nói làm tiếp.
- Trang quyết định do agent viết giữ trạng thái `proposed` và việc xây đi theo nó; chỉ chủ dự án chuyển một trang sang `accepted` hoặc `rejected`. Trang bị bác về sau thì phần việc liên quan được làm lại lúc đó.
- Agent được commit, đẩy nhánh và mở pull request. Agent làm task không tự merge. Phiên điều phối merge pull request bằng merge commit khi đủ hai điều kiện: vòng soát độc lập kết luận đạt, và hai kiểm tra bắt buộc `check`, `gitleaks` qua trên commit mới nhất (chủ dự án quyết ngày 2026-12-11, thay cho quy tắc trước đó là chỉ chủ dự án merge). Chủ dự án review và tự kiểm về sau, theo từng chặng, dựa trên hướng dẫn học và bản ghi đơn vị review.
- Agent được cài công cụ phát triển (ví dụ Terraform, Helm, K8s trên máy) vào ổ không phải ổ hệ thống mà không hỏi từng lần, và báo lại đã cài gì.

Giới hạn (lựa chọn của người viết):

- Nhánh chính được bảo vệ: không đẩy thẳng, phải qua pull request và CI.
- Agent không đụng tới thứ nằm ngoài dự án khi chưa hỏi: dữ liệu Docker, repo khác, cấu hình hệ thống, MCP server.
- Trên AWS, agent chỉ dùng tài khoản IAM quyền hẹp ở mục 7.2.

Vẫn phải dừng và hỏi chủ dự án (chủ dự án quyết ngày 2026-12-26):

- chi vượt trần ở mục 7.2;
- bất cứ điều gì chạm tới bốn điều cấm của sản phẩm (mục 2.3 điểm 1 đến 4);
- tài khoản phải đứng tên chủ dự án; agent gom chúng lại, ít yêu cầu nhất có thể cho mỗi chặng;
- thứ nằm ngoài dự án: dữ liệu Docker của dự án khác, repo khác, cấu hình hệ thống, MCP server;
- viết lại lịch sử git;
- đổi bảo vệ nhánh.

### 10.4 Phân bổ giờ

Khoảng 60% cho Java lõi, hệ phân tán và cơ sở dữ liệu; 25% cho K8s, ArgoCD, Terraform, quan sát và AWS; 15% cho giao diện và các service vệ tinh.

## 11. Lộ trình (đã chốt)

### 11.1 Các chặng

| Chặng | Tuần | Xây gì |
| --- | --- | --- |
| 0. Nền móng | 1 | Repo, monorepo, quy ước, quy trình làm việc với agent, khung tài liệu và script sinh mục lục, CI tối thiểu, PRD và bản đồ nghiệp vụ |
| 1. Một luồng xuyên suốt | 2 đến 5 | Chuyển tiền nội bộ qua Keycloak, cổng API, ví và sổ cái, Kafka, thông báo, giao diện Next.js tối thiểu. Chạy trên K8s trên máy, có log, metric, trace. Một lần dựng thử trên AWS |
| 2. Sổ cái làm sâu | 6 đến 9 | Bút toán kép đầy đủ, khoá và mức cô lập, chống ghi trùng, index và tối ưu truy vấn, phân vùng, bản sao đọc, Redis, cô lập tenant, đo tải. Xác thực bổ sung khi chuyển tiền. Nhật ký kiểm toán chống sửa cho thao tác tiền |
| 3. Chuyển tiền liên ngân hàng | 10 đến 13 | Điều phối thanh toán bằng Axon, service Go nối bộ giả lập, ngắt mạch, thử lại, bù trừ, đối soát, diễn tập sự cố |
| 4. Nền tảng làm dày | 14 đến 16 | ArgoCD, pipeline đủ các bước quét bảo mật, Terraform hoàn chỉnh, chuyển môi trường AWS sang EKS, pipeline Jenkins đầy đủ chạy trên K8s, tự co giãn, cảnh báo, sao lưu và khôi phục. Các lab: CircleCI, ELK, Datadog, Podman, OpenShift |
| 5. Mở tài khoản và eKYC | 17 đến 18 | Service Python: luồng eKYC, chấm điểm rủi ro, trợ lý AI, mã hoá và ghi nhận đồng ý. Thông báo đẩy và email, có hàng đợi thử lại bằng RabbitMQ |
| 6. Merchant và QR | 19 đến 20 | Service .NET, thanh toán QR, kết nối sandbox của một nhà cung cấp thanh toán, BFF GraphQL, micro frontend với React, Vue, Angular. Nhật ký kiểm toán cho thao tác quản trị. Lab Turborepo trên phần JS/TS |
| 7. Cho vay và API mở | 21 đến 22 | Service cho vay trên Oracle, API mở theo chuẩn Thông tư 64. Lab Apache APISIX |

Số tuần ở bảng trên được ước lượng trước khi thêm các việc ngày 2026-12-11 (EKS và pipeline Jenkins ở chặng 4, lab Turborepo ở chặng 6, lab APISIX ở chặng 7). Các chặng đó sẽ dài hơn con số ghi trong bảng; số tuần mới được tính lại khi chủ dự án review, theo mục 11.3.

Từ ngày 2026-12-26, số tuần ở mục 11.1, 11.2 và 11.4 chỉ còn cho biết thứ tự của các chặng và các mốc. Chúng là ước lượng gắn với thời gian review của chủ dự án, và việc xây không còn chờ review (mục 10.3).

### 11.2 Các mốc

Số tuần trong bảng cho biết thứ tự (mục 11.1); mỗi mốc gắn với việc xong chặng tương ứng.

| Mốc | Có trong tay |
| --- | --- |
| Cuối tuần 5 | Hệ thống chạy trọn một luồng để demo |
| Cuối tuần 13 (hết tháng thứ ba của dự án) | Lõi Java đã sâu, có số đo tải và báo cáo diễn tập sự cố. Hệ thống trình bày được ra bên ngoài |
| Cuối tuần 22 | Đủ 9 service và các lab |

Bộ bằng chứng ở mốc tuần 13: README và tài liệu kiến trúc đọc được từ bên ngoài, các trang quyết định có chiều sâu, báo cáo đo tải, ít nhất ba báo cáo diễn tập sự cố, một bản ghi demo, bộ câu hỏi kiểu phỏng vấn trong `docs/interview/`.

### 11.3 Khi trễ

Không cắt gì khi trễ (đã chốt ngày 2026-12-11). Mọi chặng, mọi service và mọi lab ở mục 8 đều được làm. Chặng nào trễ thì các chặng sau và các mốc ở mục 11.2 lùi theo đúng số tuần đó. Mốc ở cuối tuần 13 gắn với việc xong chặng 3, không gắn với ngày.

Để việc lùi luôn nhìn thấy được:

- Số tuần mỗi chặng là ước lượng chưa có số đo. Khi chủ dự án review, đo số giờ thực tế cho một đơn vị review và tính lại lịch.
- Số tuần thực tế, số tuần lệch và ngày kết thúc dự kiến mới của cả dự án cũng được tính lúc đó và ghi vào `changes/<chặng>/`. Lúc xây xong một chặng, bản ghi chặng ghi các mốc theo git.
- Chủ dự án hỏi tiến độ lúc nào cũng được. Phiên điều phối trả lời theo ba trạng thái (đã merge, đã soát độc lập, chủ dự án đã review) và các vấn đề còn mở.
- Ngưỡng chỗ trống ổ đĩa ở mục 3 vẫn là một cổng: dưới ngưỡng thì dừng.

Bên trong chặng 0 và 1, khi trễ thì các việc sau được làm muộn hơn theo thứ tự dưới đây; không việc nào bị bỏ (lựa chọn của người viết):

1. Trang web tài liệu: lùi tới chặng 4. Các file markdown và mục lục sinh tự động vẫn phải có.
2. Nội dung các trang kiến thức ở chặng 0: chỉ cần trang đăng ký có khai báo đầu file, nội dung viết khi chặng liên quan chạm tới.
3. Bản dịch tiếng Anh đầy đủ của giao diện: cơ chế đa ngôn ngữ phải có, chuỗi dịch có thể bổ sung sau.
4. Lần dựng thử trên AWS: lùi tối đa một tuần sang đầu chặng 2.

Không lùi: luồng chuyển tiền chạy trọn trên máy với trace liền, test các tầng, Helm và K8s trên máy, CI. K8s là phần nền mà mọi chặng sau dựa vào nên không được đẩy ra sau.

### 11.4 Ngày bắt đầu và Tết

Các ngày dưới đây là ước lượng lúc viết thiết kế, không còn là lịch của việc xây (mục 11.1).

Tuần 1 bắt đầu khi tài liệu này được duyệt và chỗ trống ổ đĩa đã đạt mức ở mục 3. Nếu tuần 1 là tuần của ngày 2026-12-14 thì tuần 13 kết thúc ngày 2027-03-14 và tuần 22 kết thúc ngày 2027-05-16.

Tết 2027 (mùng 1 là ngày 2027-02-06) rơi vào hai tuần cuối của chặng 2. Kế hoạch không cộng thêm tuần cho Tết (lựa chọn của người viết). Nếu số giờ thực tế của hai tuần đó hụt thì các mốc lùi theo, như mục 11.3.

## 12. Chi tiết chặng 0 và chặng 1

### 12.1 Chặng 0: nền móng (tuần 1)

Phải có khi kết thúc:

- Docker lưu dữ liệu ở ổ có đủ chỗ trống.
- `raw-expectiation.txt` nằm trong `.gitignore` và không lên repo công khai (đã chốt). Bảng bao phủ ở mục 8 và các trang đăng ký trong `docs/` là bản công khai của danh sách đó.
- Repo git công khai trên GitHub với cấu trúc monorepo dùng Nx, nhánh chính được bảo vệ. Kết quả chạy thử plugin Maven hoặc Gradle của Nx trên Windows được ghi thành trang quyết định; nếu không chạy được thì trang đó nêu phương án thay và chủ dự án quyết.
- Phiên bản mọi công cụ được khoá; quy ước commit, định dạng, lint cho từng ngôn ngữ sẽ dùng ở chặng 1.
- File hướng dẫn cho agent ở gốc repo và tài liệu quy trình làm việc (mục 10), kèm mẫu đơn vị review.
- Khung `docs/` theo mục 9, script sinh mục lục và `STATUS.md`, kiểm tra liên kết trong CI.
- Mỗi mục của `raw-expectiation.txt` đã có trang đăng ký trong `topics/` hoặc `labs/` với trạng thái ban đầu.
- PRD phiên bản đầu, bản đồ miền nghiệp vụ, bảng thuật ngữ.
- Mục 1 đến 4 của tài liệu kiến trúc, sơ đồ C4 mức bối cảnh và mức container.
- CI tối thiểu: lint, kiểm tra tài liệu, Gitleaks.
- Công cụ dựng trang tài liệu đã chọn.

Tiêu chí xong: clone mới về và chạy một lệnh thì mọi kiểm tra qua; `STATUS.md` liệt kê đủ mọi mục của yêu cầu gốc.

### 12.2 Chặng 1: một luồng xuyên suốt (tuần 2 đến 5)

Luồng: người dùng của một tenant đăng nhập, chuyển tiền cho một người dùng khác cùng tenant, người nhận thấy thông báo.

Phạm vi:

- Keycloak với một tenant và hai người dùng nạp sẵn.
- Cổng API: xác thực token, nhận diện tenant.
- Ví và sổ cái: bút toán kép tối thiểu, khoá chống trùng, giao dịch nguyên tử, ghi sự kiện theo mẫu outbox.
- Kafka với một loại sự kiện có lược đồ.
- Service thông báo: nghe sự kiện, lưu thông báo, đưa ra cho giao diện.
- Giao diện Next.js: đăng nhập, xem số dư, chuyển tiền, xem thông báo; tiếng Việt và tiếng Anh.
- Test: unit, integration với cơ sở dữ liệu và Kafka thật trong container, một contract test cho sự kiện, một kịch bản E2E.
- Quan sát: một trace liền từ trình duyệt qua cổng, sổ cái, Kafka tới thông báo; log gắn mã trace; một bảng theo dõi tần suất, lỗi, độ trễ.
- Đóng gói: ảnh container, Helm chart, chạy trên K8s trên máy; một lệnh bật lát làm việc hằng ngày.
- CI: build và test phần bị ảnh hưởng, Gitleaks, Trivy, đẩy ảnh lên registry.
- AWS: cảnh báo ngân sách; Terraform dựng mạng, K8s trên EC2 và triển khai; kiểm tra khói; huỷ; ghi lại thời gian và chi phí.
- Tài liệu: trang tính năng chuyển tiền nội bộ, trang đường đi của yêu cầu, các trang kiến thức cho mục mới chạm tới, hướng dẫn bật lát, dựng và huỷ AWS.

Chưa làm ở chặng 1: BFF, giới hạn tần suất và ngắt mạch ở cổng, hạn mức, giữ tiền, xác thực bổ sung khi chuyển tiền, ArgoCD, thông báo đẩy và email. Service thông báo ở chặng 1 chỉ cần MongoDB; RabbitMQ vào ở chặng 5.

Các bút toán sổ cái là chỉ-ghi-thêm ngay từ chặng 1: không sửa, không xoá, sai thì ghi bút toán đảo.

Tiêu chí xong: kịch bản E2E qua trên máy và trên AWS; gửi lại cùng một lệnh chuyển tiền hai lần chỉ trừ tiền một lần; tắt service thông báo giữa chừng rồi bật lại thì thông báo vẫn tới; trace liền hiển thị trên Tempo; chi phí buổi dựng AWS nằm trong ngân sách.

## 13. Lựa chọn của người viết, cần chủ dự án soát

Không điểm nào dưới đây chặn việc xây (mục 10.3). Chủ dự án soát khi review; điểm bị bác thì phần việc liên quan được làm lại.

1. (Đã chốt sau khi hỏi) Tên `wallet-platform`.
2. (Đã chốt sau thảo luận) Cổng ứng dụng là Spring Cloud Gateway, lớp biên dùng Gateway API, APISIX là lab ở chặng 7 (mục 6.1).
3. (Đã chốt sau thảo luận) K8s gọn nhẹ trên EC2 ở chặng 1 đến 3, chuyển sang EKS từ chặng 4 (mục 7.2).
4. (Đã chốt sau thảo luận) GitHub Actions là CI chính; Jenkins là pipeline đầy đủ thứ hai ở chặng 4 (mục 7.3).
5. (Đã chốt sau thảo luận) Nx là công cụ monorepo chính, Turborepo là lab; chặng 0 chạy thử plugin Maven hoặc Gradle của Nx trên Windows (mục 7.3.1).
6. (Đã chốt sau thảo luận) Đo tải bằng k6; contract test bằng Pact, buf, schema registry và oasdiff (mục 7.6).
7. Vùng AWS: Singapore.
8. Kết nối sandbox nhà cung cấp thanh toán đặt ở chặng 6.
9. Lambda dùng làm hàm chặn ngân sách.
10. Các quy ước làm việc: tra tài liệu chính thức trước mọi quyết định công nghệ, đa ngôn ngữ bắt buộc, không viết cứng giá trị, luôn viết test, luôn qua cổng chất lượng.
11. Nếu Axon vướng giấy phép hoặc không vừa RAM ở chặng 3: tự cài event sourcing và saga trên PostgreSQL và Kafka, và hạ Axon xuống thành lab.
12. REST qua cổng API là hợp đồng lâu dài; chuyển tiền nội bộ không đi qua service điều phối thanh toán (mục 6.1).
13. Tenant xác định theo tên miền con; danh tính người dùng độc lập giữa các tenant (mục 6.4).
14. 20 USD là toàn bộ hoá đơn tháng; dùng bản phân phối K8s gọn nhẹ; không có bản demo chạy thường trực (mục 7.2).
15. Xác thực bổ sung khi chuyển tiền và nhật ký kiểm toán chống sửa đặt ở chặng 2; thông báo đẩy, email và RabbitMQ đặt ở chặng 5; nhật ký thao tác quản trị đặt ở chặng 6 (mục 11.1).
16. Thứ tự lùi bên trong chặng 0 và 1 (mục 11.3).
17. Script chạy được trên cả Git Bash và Linux; 8 GB cho một lát là mức hướng dẫn (mục 3).
18. Mỗi đơn vị review để lại bản ghi số giờ và kết quả tự kiểm; không đưa bản ghi phiên thô của agent vào repo (mục 10.1).
19. Mức chỗ trống cần có: 35 GB ở ổ chứa dữ liệu Docker và 15 GB ở ổ hệ thống. Đây là ước tính, chưa đo (mục 3). Ngưỡng ban đầu 40 GB được hạ xuống 35 GB theo quyết định của chủ dự án ngày 2026-12-11.
20. Ba giới hạn thêm cho agent: nhánh chính được bảo vệ, không đụng thứ ngoài dự án khi chưa hỏi, AWS chỉ qua tài khoản IAM quyền hẹp (mục 10.3).
21. Kế hoạch không cộng thêm tuần cho Tết; hụt giờ thì các mốc lùi (mục 11.4). Số tuần lệch và ngày kết thúc dự kiến mới được tính khi chủ dự án review (mục 11.3).
22. Trần 5 USD cho lời gọi Claude API ở chặng 5; test dùng bản giả (mục 7.7).
23. Tenant nằm ngay dưới tên miền con của dự án; vùng Route 53 tồn tại thường trực và tính vào 20 USD (mục 7.2).
24. (Đã chốt sau khi hỏi) `raw-expectiation.txt` nằm trong `.gitignore` (mục 12.1).
25. Cách đọc câu "không cần tôi approve" của chủ dự án với AWS: phiên điều phối báo trước buổi dựng đầu tiên và báo thời gian, chi phí sau mỗi buổi, không chờ duyệt (mục 7.2).

Các mục 2 đến 6 đã được chủ dự án chốt ngày 2026-12-11 sau khi thảo luận. Các mục còn lại chủ dự án chưa xác nhận riêng.

## 14. Để lại cho người xây, phải xác minh khi tới chặng

- Phiên bản Java, Spring Boot và công cụ build.
- Mô hình tenant trong Keycloak.
- Định dạng lược đồ sự kiện và cách kiểm tra tương thích.
- Phiên bản Axon Framework, điều kiện giấy phép và nhu cầu RAM của Axon Server.
- Bản phân phối K8s gọn nhẹ dùng cả trên máy và trên EC2.
- Bản cài Gateway API cho lớp biên.
- Schema registry và chế độ tương thích cho sự kiện.
- Cách ghép micro frontend.
- Công cụ dựng trang tài liệu.
- Công cụ vẽ lược đồ cho Oracle, vì tbls không liệt kê Oracle.
- Plugin Maven hoặc Gradle của Nx có chạy được trên Windows với Git Bash không.
- Nhà cung cấp sandbox thanh toán nào nhận đăng ký của cá nhân.
- Bảng giá AWS hiện hành cho mọi tài nguyên trước khi dựng.
- Terraform hay OpenTofu.
- SES ở chế độ sandbox chỉ gửi tới địa chỉ đã xác minh; kiểm tra xem như vậy có đủ cho dự án không.
- Nơi đang quản lý tên miền gốc có cho đặt bản ghi NS cho tên miền con không.

## 15. Việc còn chờ chủ dự án

Tám câu hỏi của bản trước đã được trả lời ngày 2026-12-11 và ghi vào các mục 3, 5, 7.2, 7.7, 10.3, 11.4. Còn một việc, không chặn việc duyệt tài liệu này; nó thuộc loại tài khoản phải đứng tên chủ dự án (mục 10.3), nên agent gom vào yêu cầu đầu tiên của chặng 1:

| Việc | Chặn gì | Hạn |
| --- | --- | --- |
| Chủ dự án tạo tài khoản IAM quyền hẹp theo danh sách quyền agent đưa | Lần dựng AWS ở chặng 1 | Trước hành động đầu tiên trên AWS của chặng 1 |

## 16. Nguồn đã tra cho các quyết định ngày 2026-12-11

Quy tắc của dự án: mọi điều nêu trong tài liệu phải được tra trước và kèm nguồn; nói một thứ là đạt thì phải kèm bằng chứng.

| Quyết định | Nguồn |
| --- | --- |
| Cổng API | <https://dzone.com/articles/evaluating-apache-apisix-vs-spring-cloud-gateway> ; <https://github.com/Kong/kong/discussions/14405> ; <https://discuss.konghq.com/t/is-opensource-support-for-kong-ceased/13529> |
| Lớp biên Gateway API | <https://www.kubernetes.io/blog/2025/11/11/ingress-nginx-retirement/> ; <https://www.kubernetes.io/blog/2026/01/29/ingress-nginx-statement/> |
| EKS | <https://aws.amazon.com/eks/pricing/> ; <https://docs.aws.amazon.com/eks/latest/userguide/create-cluster.md> |
| CI | <https://www.jetbrains.com/pages/state-of-cicd2026/> ; <https://blog.jetbrains.com/teamcity/2025/10/the-state-of-cicd/> |
| Monorepo | <https://nx.dev/docs/features/multi-language-support> ; <https://nx.dev/blog/nx-22-release> ; <https://turborepo.dev/docs/guides/multi-language> |
| Đo tải | <https://grafana.com/docs/k6/latest/using-k6/protocols/grpc/> ; <https://github.com/grafana/xk6-kafka> ; <https://grafana.com/docs/k6/latest/results-output/real-time/prometheus-remote-write/> ; <https://github.com/grafana/k6-operator> |
| Contract test | <https://docs.pact.io/getting_started/comparisons> ; <https://docs.pact.io/pact_broker/can_i_deploy> ; <https://docs.pact.io/university/message-pact-async/step2> ; <https://buf.build/docs/breaking/> ; <https://docs.confluent.io/platform/current/schema-registry/fundamentals/schema-evolution.html> ; <https://github.com/Tufin/oasdiff> |
| Promtail | <https://grafana.com/docs/alloy/latest/set-up/migrate/from-promtail/> |
| tbls và Oracle | <https://github.com/k1LoW/tbls> ; <https://github.com/k1LoW/tbls/issues/155> |
