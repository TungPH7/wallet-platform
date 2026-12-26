---
title: "PRD phiên bản 1: nền tảng ví điện tử trắng nhãn"
---

Tài liệu yêu cầu sản phẩm (PRD) phiên bản 1, viết ngày 2026-12-12. Trang này viết lại [thiết kế tổng](../../changes/00-overall/design.md) dưới dạng yêu cầu sản phẩm và không thêm phạm vi nào: mỗi khối ghi mục thiết kế làm nguồn ngay cạnh nó. Chỗ nào một PRD thường có mà thiết kế chưa nói tới thì ghi "thiết kế chưa quyết", và mọi chỗ như vậy được gom ở mục cuối. Từ ngày 2026-12-26, tiêu chí nào cần một giá trị mà thiết kế để mở thì ghi giá trị của trang quyết định [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md), kèm "theo 0025 điểm N"; trang đó còn ở trạng thái `proposed` và việc xây đi theo nó ([0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md)).

Trạng thái xây của từng tính năng không ghi ở đây mà ở `feature.yaml` của tính năng đó, gom trong [STATUS.md](../STATUS.md). Thuật ngữ dùng trong trang này được định nghĩa ở [bảng thuật ngữ](../architecture/12-glossary.md); các ngữ cảnh nghiệp vụ và quan hệ giữa chúng ở [bản đồ miền nghiệp vụ](../architecture/context-map.md).

## Vấn đề và người dùng

Nguồn: thiết kế mục 4.2, 5, 5.1.

`wallet-platform` là nền tảng ví điện tử trắng nhãn đa tenant. Tenant là một công ty fintech vận hành một thương hiệu ví riêng, không phải merchant ([0002](../architecture/09-decisions/0002-domain-white-label-wallet.md)). Các tenant dùng chung một nền tảng, với dữ liệu cô lập giữa các tenant (mục 5.3, 6.3); tên thương hiệu hiển thị là của từng tenant, lấy từ cấu hình (mục 5), và mỗi tenant có tên miền con riêng (mục 6.4). Kiểu khó chính của miền này là độ chính xác: tiền không được mất hay nhân đôi.

Sản phẩm là môi trường thử nghiệm: không có tiền thật, không có dữ liệu cá nhân thật (mục "Ngoài phạm vi và điều không được làm" bên dưới).

Các vai (thiết kế mục 5.1):

| Vai | Là ai | Dùng giao diện nào |
| --- | --- | --- |
| Người vận hành nền tảng | Chủ nền tảng | Trang vận hành (Angular) |
| Nhân viên của tenant | Người của công ty fintech thuê nền tảng | Trang quản trị tenant (React) |
| Người dùng ví | Khách hàng cuối của tenant | Ứng dụng ví trên web (Next.js) |
| Merchant | Cửa hàng nhận thanh toán, thuộc một tenant | Cổng merchant (Vue) |
| Bên thứ ba | Ứng dụng ngoài truy cập dữ liệu theo sự đồng ý của người dùng | API mở |
| Đối tác bên ngoài | Ngân hàng, mạng chuyển mạch, nhà cung cấp eKYC | Bộ giả lập |

Thiết kế không ghi vai nào dùng năng lực nào ở bảng dưới; việc đó viết vào tiêu chí của từng tính năng khi chặng của nó bắt đầu.

## Năng lực nghiệp vụ

Nguồn: thiết kế mục 5.2. Mỗi năng lực có một thư mục tính năng gồm `feature.yaml` (trạng thái, chặng, service, kiến thức liên quan) và `README.md` (tiêu chí hoàn thành).

| # | Năng lực (câu chữ của thiết kế) | Thư mục tính năng |
| --- | --- | --- |
| 1 | Mở tenant, cấu hình phí, hạn mức, thương hiệu | [tenant-onboarding](tenant-onboarding/README.md) |
| 2 | Mở tài khoản người dùng và eKYC | [user-onboarding-ekyc](user-onboarding-ekyc/README.md) |
| 3 | Ví và sổ cái: số dư, bút toán kép, giữ tiền, hạn mức | [wallet-ledger](wallet-ledger/README.md) |
| 4 | Chuyển tiền nội bộ giữa hai ví trong cùng tenant | [internal-transfer](internal-transfer/README.md) |
| 5 | Chuyển tiền liên ngân hàng qua bộ giả lập mạng chuyển mạch | [interbank-transfer](interbank-transfer/README.md) |
| 6 | Thanh toán QR cho merchant | [qr-payment](qr-payment/README.md) |
| 7 | Đối soát cuối ngày và báo cáo | [reconciliation](reconciliation/README.md) |
| 8 | Cho vay: hồ sơ, chấm điểm, giải ngân, lịch trả, tính lãi | [lending](lending/README.md) |
| 9 | API mở cho bên thứ ba theo chuẩn kỹ thuật của Thông tư 64 | [open-api](open-api/README.md) |
| 10 | Thông báo: đẩy qua trình duyệt, email, hộp thư trong ứng dụng | [notifications](notifications/README.md) |
| 11 | Chấm điểm rủi ro giao dịch và trợ lý AI cho nhân viên vận hành | [risk-and-ai-assistant](risk-and-ai-assistant/README.md) |

Phiên bản 1 chỉ viết câu chuyện người dùng và tiêu chí chấp nhận cho năng lực số 4, vì chặng 1 xây nó (thiết kế mục 11.1, 12.2). Tiêu chí của mười năng lực còn lại được viết khi chặng của từng năng lực bắt đầu, như ghi trong `README.md` của chúng.

## Chuyển tiền nội bộ: câu chuyện người dùng và tiêu chí chấp nhận

Nguồn: thiết kế mục 12.2 (luồng, phạm vi, "Tiêu chí xong"), cùng các câu ở mục 6 và mục 2.3 nói về luồng này. Thư mục tính năng: [internal-transfer](internal-transfer/README.md), nơi các tiêu chí dưới đây được chép thành danh sách ô đánh dấu với cùng số.

Luồng (thiết kế mục 12.2): người dùng của một tenant đăng nhập, chuyển tiền cho một người dùng khác cùng tenant, người nhận thấy thông báo.

### Câu chuyện người dùng

- **US-1.** Là người dùng ví của một tenant, tôi đăng nhập vào ứng dụng ví và xem số dư ví của mình.
- **US-2.** Là người dùng ví, tôi chuyển tiền từ ví của mình sang ví của một người dùng khác cùng tenant.
- **US-3.** Là người nhận, tôi thấy thông báo trong ứng dụng ví khi có tiền chuyển tới.

Câu chuyện người dùng không ghi vế "để làm gì", vì thiết kế không nêu mục đích của người dùng ngoài chính luồng ở trên.

### Tiêu chí chấp nhận

Mỗi tiêu chí ứng với một câu của thiết kế, ghi ở cột Nguồn. Test của chặng 1 trích số tiêu chí (ví dụ `IT-12`). "Ví gửi" là ví của người chuyển, "ví nhận" là ví của người nhận.

#### Luồng của người dùng

| Số | Tiêu chí | Nguồn |
| --- | --- | --- |
| IT-01 | Có sẵn một tenant (`alpha`) và hai người dùng ví của tenant đó (`an`, `binh`), nạp bằng dữ liệu mẫu (Keycloak và migration); không có tenant hay tài khoản nào viết cứng trong code. Mỗi người dùng nạp sẵn có một ví; số dư mở đầu là 1.000.000 đồng (`an`) và 200.000 đồng (`binh`), lấy từ file dữ liệu mẫu và ghi bằng một giao dịch `OPENING` (theo [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 3 và 4). | 12.2 "Keycloak với một tenant và hai người dùng nạp sẵn"; 6.1 "tenant và người dùng được nạp sẵn bằng dữ liệu mẫu qua migration, không viết cứng trong code"; 2.3 điểm 5 |
| IT-02 | Người dùng ví nạp sẵn đăng nhập được vào ứng dụng ví Next.js qua Keycloak. | 12.2 luồng "người dùng của một tenant đăng nhập"; 12.2 giao diện "đăng nhập" |
| IT-03 | Sau khi đăng nhập, người dùng thấy số dư ví của chính mình. Điều kiện trước: người dùng nạp sẵn có một ví với số dư mở đầu ghi ở IT-01 (theo [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 3). | 12.2 giao diện "xem số dư" |
| IT-04 | Người dùng A chuyển một số tiền không lớn hơn số dư cho người dùng B cùng tenant: lệnh thành công, số dư ví gửi giảm và số dư ví nhận tăng đúng bằng số tiền chuyển. Điều kiện trước: ví của A có số dư lớn hơn 0; số dư mở đầu ghi ở IT-01 (theo [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 3). | 12.2 luồng "chuyển tiền cho một người dùng khác cùng tenant"; 5.2 điểm 4 |
| IT-05 | Sau khi lệnh ở IT-04 thành công, service thông báo nghe sự kiện, lưu thông báo, và người nhận thấy thông báo đó trong ứng dụng ví. | 12.2 luồng "người nhận thấy thông báo"; 12.2 "Service thông báo: nghe sự kiện, lưu thông báo, đưa ra cho giao diện"; 12.2 giao diện "xem thông báo" |
| IT-06 | Giao diện ứng dụng ví và thông báo lỗi của API hiển thị được bằng tiếng Việt và tiếng Anh. | 6.6 "Giao diện và thông báo lỗi của API hỗ trợ đa ngôn ngữ (tiếng Việt, tiếng Anh) ngay từ đầu"; 12.2 giao diện "tiếng Việt và tiếng Anh" |
| IT-07 | Ứng dụng ví ghi rõ đây là môi trường thử nghiệm. | 2.3 điểm 4 "Mọi giao diện công khai ghi rõ đây là môi trường thử nghiệm" |
| IT-08 | Ở chặng 1, ứng dụng ví không có chức năng đăng ký; các tài khoản đăng nhập được là các tài khoản nạp sẵn. | 12.2 "Keycloak với một tenant và hai người dùng nạp sẵn"; 12.2 giao diện chỉ gồm "đăng nhập, xem số dư, chuyển tiền, xem thông báo"; 2.3 điểm 2 "Bản demo công khai dùng tài khoản tạo sẵn, không mở đăng ký". Mở tài khoản là năng lực số 2, ở chặng 5 (mục 11.1) |

#### Xác thực và tenant

| Số | Tiêu chí | Nguồn |
| --- | --- | --- |
| IT-09 | Lệnh chuyển tiền không có token hợp lệ bị cổng API từ chối và không tới service ví và sổ cái. | 12.2 "Cổng API: xác thực token"; 2.3 điểm 5 "bỏ qua xác thực" |
| IT-10 | Cổng API xác định tenant từ tên miền của yêu cầu; nếu tenant đó không khớp tenant trong token thì yêu cầu bị từ chối. | 6.4 "Tenant được xác định từ tên miền của yêu cầu và phải khớp với thông tin tenant trong token; không khớp thì từ chối"; 12.2 "Cổng API: ... nhận diện tenant" |
| IT-11 | Ví nhận phải thuộc cùng tenant với ví gửi; lệnh chuyển sang ví của tenant khác không ghi gì vào sổ cái. Điều kiện trước: có một tenant thứ hai có ví; tenant đó (`beta`) chỉ là dữ liệu của test tích hợp và E2E, lát hằng ngày không nạp nó (theo [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 5). | 5.2 điểm 4 "giữa hai ví trong cùng tenant"; 6.4 "Danh tính người dùng độc lập giữa các tenant" |

#### Sổ cái

| Số | Tiêu chí | Nguồn |
| --- | --- | --- |
| IT-12 | Lệnh chuyển số tiền lớn hơn số dư ví gửi bị từ chối: không có bút toán nào được ghi, số dư hai ví không đổi. | 6.3 "số dư không âm trừ khi tài khoản được phép" |
| IT-13 | Mỗi lệnh chuyển tiền thành công ghi các bút toán kép mà tổng nợ bằng tổng có. | 6.3 "tổng nợ bằng tổng có trong mỗi giao dịch"; 12.2 "bút toán kép tối thiểu" |
| IT-14 | Lệnh chuyển tiền là một thao tác của riêng service ví và sổ cái, trong một giao dịch cơ sở dữ liệu, không đi qua service điều phối thanh toán; lỗi xảy ra giữa chừng thì không còn bút toán nào của lệnh đó và số dư hai ví không đổi. | 6.1 "Chuyển tiền nội bộ luôn là một thao tác của riêng service ví và sổ cái, trong một giao dịch cơ sở dữ liệu"; 12.2 "giao dịch nguyên tử" |
| IT-15 | Lệnh chuyển tiền mang một khoá chống trùng do bên gọi cấp. Lệnh thiếu khoá bị từ chối với mã 400 `IDEMPOTENCY_KEY_REQUIRED` (theo [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 7). | 6.6 "Mọi lệnh ghi tiền nhận một khoá chống trùng do bên gọi cấp"; 12.2 "khoá chống trùng" |
| IT-16 | Gửi cùng một lệnh chuyển tiền (cùng khoá chống trùng) hai lần thì ví gửi chỉ bị trừ tiền một lần và sổ cái chỉ có một bộ bút toán cho lệnh đó. Gửi lại một lệnh đã ghi thì nhận kết quả đã lưu, mã 200. Lệnh bị từ chối, hoặc hỏng mà chưa được ghi, không giữ khoá: gửi lại cùng khoá thì lệnh được xét lại từ đầu (theo [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 7). | 12.2 tiêu chí xong "gửi lại cùng một lệnh chuyển tiền hai lần chỉ trừ tiền một lần"; 6.3 "cùng một yêu cầu gửi lại nhiều lần chỉ ghi một lần" |
| IT-17 | Mọi khoá duy nhất trong sổ cái, kể cả khoá chống trùng, gồm mã tenant: cùng một giá trị khoá ở hai tenant khác nhau là hai lệnh độc lập. Điều kiện trước: có một tenant thứ hai, như ở IT-11. | 6.4 "Mọi khoá duy nhất trong sổ cái đều gồm mã tenant" |
| IT-18 | Bút toán đã ghi không bị sửa hay xoá; sai thì sửa bằng bút toán đảo. | 12.2 "Các bút toán sổ cái là chỉ-ghi-thêm ngay từ chặng 1: không sửa, không xoá, sai thì ghi bút toán đảo" |

#### Sự kiện và thông báo

| Số | Tiêu chí | Nguồn |
| --- | --- | --- |
| IT-19 | Sự kiện của lệnh chuyển tiền được ghi theo mẫu outbox, nguyên tử với giao dịch cơ sở dữ liệu: lệnh đã ghi thì sự kiện tới Kafka; lệnh bị huỷ giữa chừng thì không có sự kiện. | 6.2 "Ghi sự kiện ra Kafka phải nguyên tử với giao dịch cơ sở dữ liệu sinh ra nó (mẫu outbox hoặc tương đương)"; 12.2 "ghi sự kiện theo mẫu outbox" |
| IT-20 | Sự kiện chuyển tiền là một loại sự kiện có lược đồ; lược đồ nằm trong repo và có phiên bản. | 12.2 "Kafka với một loại sự kiện có lược đồ"; 6.2 "Hợp đồng giao tiếp (... lược đồ sự kiện ...) nằm trong repo, có phiên bản" |
| IT-21 | Có một contract test cho sự kiện chuyển tiền, CI chạy nó, và CI báo lỗi khi sự kiện không còn đúng hợp đồng mà service thông báo dựa vào. Kiểm tra tương thích bằng schema registry không thuộc tiêu chí này (mục Thiết kế chưa quyết). | 12.2 Test "một contract test cho sự kiện"; 12.2 "CI: build và test phần bị ảnh hưởng"; 7.6 dòng "Sự kiện Kafka" (Pact cho message) |
| IT-22 | Tắt service thông báo giữa chừng rồi bật lại thì thông báo của lệnh chuyển tiền vẫn tới người nhận. | 12.2 tiêu chí xong "tắt service thông báo giữa chừng rồi bật lại thì thông báo vẫn tới" |

#### Quan sát

| Số | Tiêu chí | Nguồn |
| --- | --- | --- |
| IT-23 | Một lệnh chuyển tiền tạo một trace liền từ trình duyệt qua cổng API, sổ cái, Kafka tới service thông báo, và trace đó hiển thị trên Tempo. | 12.2 tiêu chí xong "trace liền hiển thị trên Tempo"; 12.2 quan sát; 6.6 "Một yêu cầu mang cùng một mã trace qua mọi service, kể cả qua Kafka" |
| IT-24 | Log của các service trên luồng gắn mã trace của yêu cầu. | 12.2 quan sát "log gắn mã trace" |
| IT-25 | Có một bảng theo dõi tần suất, lỗi và độ trễ của luồng. | 12.2 quan sát "một bảng theo dõi tần suất, lỗi, độ trễ" |

#### Kiểm thử và chạy thật

| Số | Tiêu chí | Nguồn |
| --- | --- | --- |
| IT-26 | Có test unit, test integration với cơ sở dữ liệu và Kafka thật trong container, một contract test cho sự kiện, và một kịch bản E2E. | 12.2 "Test: unit, integration với cơ sở dữ liệu và Kafka thật trong container, một contract test cho sự kiện, một kịch bản E2E" |
| IT-27 | Kịch bản E2E qua trên máy và trên AWS. | 12.2 tiêu chí xong "kịch bản E2E qua trên máy và trên AWS" |
| IT-28 | Chi phí buổi dựng AWS để chạy IT-27 nằm trong ngân sách 20 USD của tháng đó. | 12.2 tiêu chí xong "chi phí buổi dựng AWS nằm trong ngân sách"; 7.2 "20 USD là toàn bộ hoá đơn AWS của một tháng" |

### Không thuộc tiêu chí của chuyển tiền nội bộ ở chặng 1

Thiết kế mục 12.2 ghi rõ chặng 1 chưa làm: BFF, giới hạn tần suất và ngắt mạch ở cổng, hạn mức, giữ tiền, xác thực bổ sung khi chuyển tiền, ArgoCD, thông báo đẩy và email. Vì vậy không có tiêu chí nào về hạn mức, giữ tiền hay xác thực bổ sung. Xác thực bổ sung khi chuyển tiền thuộc chặng 2 (mục 11.1); hạn mức và giữ tiền là việc của service ví và sổ cái, xây ở chặng 1 và 2 (mục 6.1), nhưng thiết kế chưa ghi chặng nào làm chúng. Các việc còn lại trong phạm vi chặng 1 mà không phải hành vi của tính năng (ảnh container, Helm chart, K8s trên máy, CI với Gitleaks và Trivy, Terraform, tài liệu) thuộc kế hoạch chặng 1, không thuộc trang này.

## Ba nấc đưa vào dùng thật

Nguồn: thiết kế mục 5.3.

| Nấc | Nội dung | Ai làm được | Trong 5 tháng |
| --- | --- | --- | --- |
| 1 | Nền tảng đầy đủ chạy với bộ giả lập, cộng một kết nối tới sandbox của một nhà cung cấp thanh toán thật | Cá nhân | Xây |
| 2 | Tiền thật đi qua cổng thanh toán có giấy phép vào thẳng tài khoản ngân hàng của người bán; hệ thống không giữ tiền | Có thể là cá nhân, tuỳ điều kiện nhà cung cấp (chưa xác minh) | Chỉ thiết kế sẵn đường |
| 3 | Ví có số dư thật, do tenant có giấy phép vận hành | Cần công ty hoặc đối tác có giấy phép | Chỉ thiết kế sẵn đường |

Ba yêu cầu để lên nấc sau không phải viết lại phần lõi (thiết kế mục 5.3, đã chốt):

- Mỗi đối tác bên ngoài đứng sau một lớp chuyển đổi riêng. Bộ giả lập, sandbox và kết nối thật thay được cho nhau bằng cấu hình.
- Phần tuân thủ làm thật: nhật ký kiểm toán không sửa được, mã hoá dữ liệu cá nhân, ghi nhận sự đồng ý, đối soát cuối ngày, cô lập dữ liệu giữa các tenant.
- Không đi tắt kiểu demo; có sao lưu, khôi phục và quy trình xử lý sự cố.

## Ngoài phạm vi và điều không được làm

Ngoài phạm vi (thiết kế mục 2.2):

- Ứng dụng mobile. Thông báo đẩy gửi qua trình duyệt.
- Kết nối thật tới Napas, Citad, CIC, ngân hàng hoặc cơ sở dữ liệu dân cư.
- Chạy nhiều vùng (multi-region).
- Chứng minh tải ở quy mô hàng triệu người dùng. Số đo tải được thực hiện trên hạ tầng nhỏ và báo cáo đúng như đo được.
- Làm sâu cả năm ngôn ngữ backend và bốn framework giao diện.
- Dựng thường trực mọi công cụ trùng vai.

Điều không được làm (thiết kế mục 2.3). Vi phạm một điều là dự án thất bại dù về kỹ thuật nó vẫn chạy. Bốn điều đầu là điều cấm của sản phẩm:

1. **Tiền thật.** Số dư ví chỉ là số liệu thử. Không nạp, rút với tài khoản ngân hàng thật.
2. **Dữ liệu cá nhân thật.** eKYC chỉ chạy trên dữ liệu giả. Bản demo công khai dùng tài khoản tạo sẵn, không mở đăng ký.
3. **Mạo danh.** Bộ giả lập không dùng tên, logo hay giao diện của ngân hàng và Napas thật trên bản công khai.
4. **Tự nhận là dịch vụ được cấp phép.** Mọi giao diện công khai ghi rõ đây là môi trường thử nghiệm.
5. **Đi tắt kiểu demo:** tài khoản viết cứng, bỏ qua xác thực, tenant viết cứng trong code.
6. **Code mà chủ dự án không giải thích được.** Đây là mục tiêu của đợt chủ dự án review sau khi hệ thống được xây xong, không phải cổng chặn việc xây (thiết kế mục 2.3 điểm 6).
7. **Tài liệu lệch với code,** hoặc trạng thái ghi tay ở nhiều nơi.
8. **Hoá đơn AWS bất ngờ.** Không dựng hạ tầng AWS khi chưa có cảnh báo ngân sách và lệnh huỷ sạch.
9. **Cắt phạm vi để kịp hạn.** Nếu trễ thì các mốc lùi theo, phạm vi giữ nguyên (thiết kế mục 11.3).
10. **Chép quyết định từ các repo tham khảo** mà không kiểm chứng độc lập.

## Yêu cầu xuyên suốt

Nguồn: thiết kế mục 6.6. Áp dụng cho mọi năng lực.

- Mọi lời gọi ra ngoài service có giới hạn thời gian, thử lại có giới hạn, và ngắt mạch.
- Mọi lệnh ghi tiền nhận một khoá chống trùng do bên gọi cấp.
- Một yêu cầu mang cùng một mã trace qua mọi service, kể cả qua Kafka.
- Giao diện và thông báo lỗi của API hỗ trợ đa ngôn ngữ (tiếng Việt, tiếng Anh) ngay từ đầu.
- Không có bí mật trong repo.

## Thiết kế chưa quyết

Những điều một PRD thường có mà thiết kế chưa nói tới. Trang này không tự quyết; mỗi điều được quyết ở chặng cần nó, ghi vào thiết kế của chặng hoặc một trang quyết định, rồi trang này cập nhật theo.

- Chỉ số thành công của sản phẩm (số tenant, số người dùng, số giao dịch). Thiết kế đo mục tiêu học bằng lượng việc đã được review (mục 1) và báo tiến độ theo ba trạng thái (mục 11.3), không đặt chỉ số sản phẩm.
- Ngưỡng hiệu năng (độ trễ, thông lượng). Thiết kế chỉ nói số đo tải làm trên hạ tầng nhỏ và báo cáo đúng như đo được (mục 2.2).
- Ví mẫu và số dư ban đầu của hai người dùng nạp sẵn: mỗi người có mấy ví, và số dư đầu tiên đến từ đâu. Mục 12.2 nạp sẵn một tenant và hai người dùng nhưng không nhắc ví hay số dư; giao diện chặng 1 không có chức năng nạp tiền (mục 12.2), và mục 2.3 điểm 1 cấm nạp, rút với tài khoản ngân hàng thật. IT-01, IT-03 và IT-04 ghi giá trị đề xuất ở [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 3 và 4 (`proposed`; việc xây đi theo nó, trang quyết định [0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md)).
- Tenant thứ hai chỉ là dữ liệu của test (fixture) hay được nạp sẵn như tenant thứ nhất. Mục 12.2 chỉ nạp sẵn một tenant; IT-11 và IT-17 cần tenant thứ hai, và IT-11 ghi giá trị đề xuất ở [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 5 (`proposed`; việc xây đi theo nó, trang quyết định [0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md)).
- Kiểm tra tương thích của lược đồ sự kiện bằng schema registry và chế độ tương thích. Mục 6.2 đòi CI kiểm tra thay đổi hợp đồng có phá tương thích không; mục 7.6 ghi schema registry và chế độ tương thích chọn ở chặng 1; mục 14 để lại cho người xây "Định dạng lược đồ sự kiện và cách kiểm tra tương thích" và "Schema registry và chế độ tương thích cho sự kiện". Mục 12.2 không đưa việc này vào phạm vi chặng 1, nên nó không là tiêu chí của chặng 1; IT-21 chỉ đòi contract test.
- Đơn vị tiền, số chữ số thập phân, số tiền nhỏ nhất và lớn nhất của một lệnh chuyển. Đề xuất ở [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 1 (`proposed`; việc xây đi theo nó, trang quyết định [0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md)).
- Phí của chuyển tiền nội bộ. Năng lực số 1 cấu hình phí cho tenant, nhưng thiết kế không nói chuyển tiền nội bộ có phí hay không; IT-04 viết theo phạm vi chặng 1, nơi phí không được nhắc tới. Đề xuất ở [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 1 (`proposed`; việc xây đi theo nó, trang quyết định [0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md)).
- Chặng nào làm hạn mức và giữ tiền (mục 6.1 ghi service ví và sổ cái ở chặng 1 và 2; mục 11.1 không nhắc hai việc này).
- Giá trị hạn mức, và loại tài khoản nào được phép có số dư âm (mục 6.3 chỉ ghi "trừ khi tài khoản được phép"). Loại tài khoản được phép âm: đề xuất ở [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 2 (`proposed`; việc xây đi theo nó, trang quyết định [0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md)). Giá trị hạn mức chưa có đề xuất.
- Lệnh gửi lại lần hai (IT-16) nhận lại kết quả gì; lệnh thiếu khoá chống trùng (IT-15) được xử lý thế nào. Hai tiêu chí ghi giá trị đề xuất ở [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 7 (`proposed`; việc xây đi theo nó, trang quyết định [0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md)).
- Có cho chuyển tiền tới chính ví của mình không. Đề xuất ở [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 8 (`proposed`; việc xây đi theo nó, trang quyết định [0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md)).
- Nội dung thông báo gửi người nhận, và người gửi có nhận thông báo không. Đề xuất ở [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 10 (`proposed`; việc xây đi theo nó, trang quyết định [0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md)).
- Ở chặng 1, những lời gọi nào phải có giới hạn thời gian, thử lại và ngắt mạch theo mục 6.6, khi mục 12.2 lùi ngắt mạch ở cổng sang chặng sau. Đề xuất ở [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 12 (`proposed`; việc xây đi theo nó, trang quyết định [0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md)).
- Cô lập tenant bằng Row-Level Security (mục 6.3) có từ chặng 1 hay từ chặng 2, nơi mục 11.1 ghi "cô lập tenant". Đề xuất ở [0025](../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 11 (`proposed`; việc xây đi theo nó, trang quyết định [0027](../architecture/09-decisions/0027-build-all-stages-before-owner-review.md)).
- Thời gian lưu giữ dữ liệu giao dịch và thông báo.
- Yêu cầu về trợ năng (accessibility) của các giao diện.
