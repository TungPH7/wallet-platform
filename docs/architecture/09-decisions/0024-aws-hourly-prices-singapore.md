---
title: "0024. Bảng giá theo giờ cho buổi dựng AWS ở Singapore, máy t3a.xlarge"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 12. Mọi giá ở trang này đọc từ bảng giá công khai của AWS ngày 2026-12-12; chưa có buổi dựng nào, nên chưa có hoá đơn thật để đối chiếu.

Cập nhật 2026-12-26: [0027](0027-build-all-stages-before-owner-review.md) hạ trần hoá đơn AWS một tháng từ 20 USD xuống 10 USD. Các con số tính theo 20 USD dưới đây là của trần lúc viết; phép tính theo trần hiện hành ở mục [Tính lại với trần 10 USD](#tính-lại-với-trần-10-usd). Giá và lựa chọn của trang không đổi. Việc xây đi theo đề xuất của trang (trả địa chỉ IPv4 cuối mỗi buổi) mà không chờ chủ dự án nhận.

## Context and Problem Statement

Thiết kế mục 7.2 đòi, trước lần dựng AWS đầu tiên, "bảng tính chi phí mỗi giờ theo bảng giá hiện hành", cùng cảnh báo ngân sách và lệnh huỷ sạch đã thử. Ngân sách là 20 USD cho toàn bộ hoá đơn một tháng, kể cả các khoản thường trực (ECR, vùng Route 53, S3, địa chỉ IP công khai); cảnh báo ở 50% và 80%, hàm chặn ngân sách chạy ở 100%. Mục 14 để lại cho người xây "bảng giá AWS hiện hành cho mọi tài nguyên trước khi dựng". Vùng AWS là Singapore (thiết kế mục 13 điểm 7, một lựa chọn của người viết thiết kế đang chờ chủ dự án soát).

Chặng 1 dựng (thiết kế mục 12.2): cảnh báo ngân sách; Terraform dựng mạng, K8s trên EC2 và triển khai; kiểm tra khói; huỷ; ghi lại thời gian và chi phí. K8s chặng 1 đến 3 là bản phân phối gọn nhẹ trên EC2, dùng EC2, EBS, Security Group, Elastic IP, Systems Manager ([0007](0007-kubernetes-on-ec2-then-eks.md)); đề xuất bản phân phối là k3s ([0021](0021-lightweight-kubernetes-k3s-and-k3d.md)). Kafka, PostgreSQL, Redis chạy trong cụm. Dịch vụ AWS dùng thật theo mục 7.2: S3, CloudFront, ECR, Route 53, SES, CloudWatch, Systems Manager, Lambda (hàm chặn ngân sách).

Trang này chọn cỡ máy EC2 cho buổi dựng chặng 1 và ghi bảng giá của mọi tài nguyên mà mục 7.2 và 12.2 nêu. CloudFront và SES chưa dùng ở chặng 1 (mục 12.2 không nêu; SES đi với email, mục 12.2 ghi email chưa làm ở chặng 1), EKS thuộc chặng 4; ba khoản này không có giá ở trang này và phải tra trước chặng dùng chúng.

## Decision Drivers

1. Máy đủ RAM cho cả lát chặng 1 cộng bộ quan sát, mà thiết kế mục 3 ước khoảng 8 GB cho container, cộng phần của k3s và hệ điều hành.
2. Chạy được ảnh container x86-64 mà CI và máy phát triển đang build, không phải build thêm cho arm64.
3. Chi phí một buổi dựng nhỏ đủ để nhiều buổi trong tháng nằm dưới 20 USD, kể cả khoản thường trực.
4. Mọi giá có nguồn, có đơn vị, đọc trong ngày; con số nào không đọc được thì ghi là chưa xác nhận.

## Considered Options

Máy EC2 Linux theo giá on-demand ở Asia Pacific (Singapore), các loại 16 GiB RAM:

- t3a.xlarge (4 vCPU, 16 GiB, x86-64 AMD, máy có tín dụng CPU)
- t3.xlarge (4 vCPU, 16 GiB, x86-64 Intel, máy có tín dụng CPU)
- t4g.xlarge (4 vCPU, 16 GiB, arm64 Graviton, máy có tín dụng CPU)
- m7i.xlarge (4 vCPU, 16 GiB, x86-64, không dùng tín dụng CPU)

Các loại 8 GiB (t3.large 0,1056 USD mỗi giờ; t3a.large 0,0944; t4g.large 0,0848; m7i.large 0,1260) và 4 GiB (t3.medium 0,0528) rẻ hơn, nhưng 8 GiB chỉ bằng phần container ước của một lát, chưa tính k3s và hệ điều hành (yếu tố 1), nên không xét làm phương án chính. r7i.large (2 vCPU, 16 GiB) giá 0,1596 USD mỗi giờ, đắt hơn t3a.xlarge và ít vCPU hơn.

## Decision Outcome

Chosen option: "t3a.xlarge", because nó là máy x86-64 16 GiB rẻ nhất trong các loại đã so (0,1888 USD mỗi giờ), chạy thẳng ảnh x86-64 (yếu tố 2), và một buổi 4 giờ theo ví dụ dưới đây tốn 0,9921 USD nếu trả địa chỉ IPv4 cuối buổi, hoặc 0,9721 USD cộng 3,60 USD mỗi tháng nếu giữ địa chỉ cả tháng (yếu tố 3).

Đây là đề xuất, chủ dự án chấp nhận hoặc bác. Ba điều chưa xác nhận:

- 16 GiB có đủ cho lát chặng 1 trên k3s hay không chưa đo; số đo của lát trên máy ở chặng 1 ([0021](0021-lightweight-kubernetes-k3s-and-k3d.md), mục Confirmation) là căn cứ.
- Chế độ tín dụng CPU mặc định của T3a khi chạy lâu ở tải cao chưa xác nhận: tài liệu EC2 trên docs.aws.amazon.com không mở được lúc đọc. Trang giá EC2 ghi phí tín dụng vượt cho T2 và T3 ở chế độ Unlimited là 0,05 USD mỗi vCPU-giờ cho Linux, không nhắc T3a trong câu trích. Vì vậy Terraform phải đặt chế độ tín dụng rõ ràng (`standard`: không có phí vượt, máy bị giới hạn CPU khi hết tín dụng), không dựa vào mặc định.
- Thuế không có trong giá; bảng giá ghi giá trước thuế.

Trang còn đề xuất một điều **khác thiết kế**: địa chỉ IPv4 công khai được trả lại cuối mỗi buổi dựng, cùng các tài nguyên khác của buổi, chứ không giữ thường trực. Thiết kế mục 7.2 liệt kê "địa chỉ IP công khai" trong các khoản thường trực mỗi tháng (cùng ECR, vùng Route 53, S3). Lý do đề xuất:

- Chi phí: một địa chỉ giữ cả tháng tốn 0,005 USD mỗi giờ × 720 giờ = 3,60 USD mỗi tháng, tức 18% của ngân sách 20 USD; giá áp cả khi địa chỉ để không (bảng giá, nguồn (4)).
- Trong thiết kế mục 7.2 và 12.2 không có điều gì nói chặng 1 cần một địa chỉ cố định giữa hai buổi dựng: mục 7.2 ghi "Không có bản demo chạy thường trực".

Hệ quả: mỗi buổi dựng máy nhận một địa chỉ mới, nên mọi thứ trỏ tới địa chỉ cũ phải được trỏ lại trong buổi đó. Thứ đã biết là bản ghi DNS của tên miền con dự án trong vùng Route 53 (thiết kế mục 7.2); Terraform phải ghi lại bản ghi này mỗi buổi. Thời gian để bản ghi mới có hiệu lực với người dùng, và ảnh hưởng tới việc cấp hoặc dùng lại chứng chỉ TLS, chưa tra; chặng 1 xác nhận ở buổi dựng đầu.

**Câu hỏi cho chủ dự án:** trả địa chỉ IPv4 công khai cuối mỗi buổi (đề xuất của trang này, khác thiết kế mục 7.2), hay giữ một địa chỉ cả tháng như thiết kế ghi. Số liệu của hai cách ở mục "Ví dụ một buổi dựng 4 giờ".

Loại "t3.xlarge", vì giống t3a.xlarge về vCPU và RAM nhưng đắt hơn (0,2112 so với 0,1888 USD mỗi giờ). Nó là phương án thay nếu loại AMD có vấn đề.

Loại "t4g.xlarge" dù rẻ nhất (0,1696 USD mỗi giờ), vì nó là arm64: mọi ảnh của mọi service phải build thêm cho arm64 (yếu tố 2), và việc mọi ảnh bên thứ ba dùng trong lát có bản arm64 chưa kiểm.

Loại "m7i.xlarge" (0,2520 USD mỗi giờ), vì đắt hơn t3a.xlarge một phần ba; lợi ích là không có tín dụng CPU nên hiệu năng ổn định. Nó là phương án nếu buổi dựng đầu cho thấy máy t3a bị giới hạn CPU.

### Bảng giá

Giá on-demand, vùng Asia Pacific (Singapore), đơn vị USD, đọc ngày 2026-12-12. Cột nguồn trỏ tới mục More Information.

| Tài nguyên | Giá | Đơn vị | Ghi chú | Nguồn |
| --- | --- | --- | --- | --- |
| EC2 t3a.xlarge, Linux | 0,1888 | USD mỗi giờ | tính theo giây, tối thiểu 60 giây | (1), (2) |
| EC2 t3.xlarge, Linux | 0,2112 | USD mỗi giờ | | (1) |
| EC2 t4g.xlarge, Linux | 0,1696 | USD mỗi giờ | arm64 | (1) |
| EC2 m7i.xlarge, Linux | 0,2520 | USD mỗi giờ | | (1) |
| Tín dụng CPU vượt, T2 và T3, chế độ Unlimited, Linux | 0,05 | USD mỗi vCPU-giờ | T3a chưa xác nhận | (2) |
| EBS gp3, dung lượng | 0,096 | USD mỗi GB-tháng | tính theo giây; ví dụ của AWS dùng tháng 30 ngày | (3) |
| EBS gp3, IOPS vượt mức nền 3 000 | 0,006 | USD mỗi IOPS-tháng | không dùng nếu giữ mức nền | (3) |
| EBS snapshot | 0,05 | USD mỗi GB-tháng | chỉ khi tạo snapshot | (3) |
| Địa chỉ IPv4 công khai, đang dùng hoặc để không (gồm Elastic IP) | 0,005 | USD mỗi giờ mỗi địa chỉ | | (4) |
| Route 53, vùng được lưu trữ, 25 vùng đầu | 0,50 | USD mỗi vùng mỗi tháng | không chia theo phần tháng; tính lúc tạo và ngày đầu mỗi tháng; xoá trong 12 giờ sau khi tạo thì không tính | (5) |
| Route 53, truy vấn DNS, 1 tỉ truy vấn đầu | 0,40 | USD mỗi triệu truy vấn | truy vấn tới bản ghi Alias miễn phí | (5) |
| ECR, lưu ảnh | 0,10 | USD mỗi GB-tháng | truyền dữ liệu giữa ECR và EC2 cùng vùng miễn phí | (6) |
| S3 Standard, 50 TB đầu | 0,025 | USD mỗi GB-tháng | | (7) |
| Truyền dữ liệu ra Internet, 10 TB đầu mỗi tháng | 0,12 | USD mỗi GB | dòng giá ghi "beyond the global free tier"; mức miễn phí chưa tra | (8) |
| CloudWatch Logs, nạp nhật ký (lớp Standard) | 0,70 | USD mỗi GB | | (9) |
| CloudWatch Logs, lưu nhật ký | 0,03 | USD mỗi GB-tháng | | (9) |
| CloudWatch, cảnh báo (độ phân giải chuẩn) | 0,10 | USD mỗi cảnh báo mỗi tháng | | (9) |
| CloudWatch, chỉ số tuỳ chỉnh, 10 000 đầu | 0,30 | USD mỗi chỉ số mỗi tháng | | (9) |
| Lambda, yêu cầu | 0,0000002 | USD mỗi yêu cầu | | (10) |
| Lambda, thời gian chạy, mức 1 | 0,0000166667 | USD mỗi GB-giây | | (10) |
| Systems Manager, Session Manager và Run Command trên EC2 | 0 | | "No additional charges for usage on Amazon EC2 instances" | (11) |
| Systems Manager, Parameter Store, tham số chuẩn | 0 | | tương tác API thông lượng cao 0,05 USD mỗi 10 000 lần | (11) |
| AWS Budgets, theo dõi và thông báo | 0 | | | (12) |
| AWS Budgets, ngân sách có hành động | 0 cho 62 ngân-sách-ngày đầu, sau đó 0,10 | USD mỗi ngân-sách-ngày | trang giá: hai ngân sách có hành động đầu tiên miễn phí mỗi tháng | (12) |
| VPC, subnet, Security Group | không có dòng giá trong bảng giá VPC | | việc chúng miễn phí chưa xác nhận từ tài liệu | (4) |

### Ví dụ một buổi dựng 4 giờ

Giả định (không phải số đo): một máy t3a.xlarge chạy 4 giờ; một ổ gp3 50 GB tồn tại 4 giờ; một địa chỉ IPv4 công khai gắn với máy trong 4 giờ; 1 GB dữ liệu ra Internet; 0,1 GB nhật ký nạp vào CloudWatch; không có snapshot; huỷ sạch cuối buổi.

| Khoản | Phép tính | USD |
| --- | --- | --- |
| EC2 | 0,1888 × 4 | 0,7552 |
| EBS gp3 | 0,096 × 50 × 4 / 720 (trang này dùng tháng 30 ngày, 720 giờ, như ví dụ của trang EBS) | 0,0267 |
| IPv4 công khai (chỉ tính ở đây khi địa chỉ được trả cuối buổi, cách (a) dưới đây) | 0,005 × 4 | 0,0200 |
| Dữ liệu ra | 0,12 × 1 | 0,1200 |
| Nhật ký CloudWatch | 0,70 × 0,1 | 0,0700 |
| Lambda (hàm chặn ngân sách, 20 lần, 128 MB, 5 giây mỗi lần) | 0,0000002 × 20 + 0,0000166667 × 0,128 × 5 × 20 | 0,0002 |
| Cộng một buổi, có dòng IPv4 | | 0,9921 |
| Cộng một buổi, không có dòng IPv4 | 0,9921 − 0,0200 | 0,9721 |

Khoản thường trực mỗi tháng, giả định: một vùng Route 53 (0,50 USD); 3 GB ảnh trong ECR (3 × 0,10 = 0,30 USD); 1 GB trong S3, ví dụ state của Terraform (1 × 0,025 = 0,025 USD). Cộng 0,825 USD mỗi tháng, chưa tính địa chỉ IPv4.

Với ngân sách 20 USD: cảnh báo 50% ở 10 USD, cảnh báo 80% ở 16 USD, hàm chặn ở 20 USD. Số buổi làm tròn xuống. Hai cách giữ địa chỉ IPv4:

| | (a) Trả địa chỉ cuối mỗi buổi (đề xuất) | (b) Giữ một địa chỉ cả tháng (thiết kế mục 7.2) |
| --- | --- | --- |
| Khoản thường trực mỗi tháng | 0,825 USD | 0,825 + 0,005 × 720 = 0,825 + 3,60 = 4,425 USD |
| Một buổi 4 giờ | 0,9921 USD (có dòng IPv4 0,0200 USD) | 0,9721 USD (địa chỉ đã tính trong khoản thường trực) |
| Số buổi trước cảnh báo 50% (10 USD) | (10 − 0,825) / 0,9921 = 9,175 / 0,9921 ≈ 9,25, tức 9 buổi | (10 − 4,425) / 0,9721 = 5,575 / 0,9721 ≈ 5,73, tức 5 buổi |
| Số buổi trước mức 100% (20 USD) | (20 − 0,825) / 0,9921 = 19,175 / 0,9921 ≈ 19,33, tức 19 buổi | (20 − 4,425) / 0,9721 = 15,575 / 0,9721 ≈ 16,02, tức 16 buổi |

Tháng 31 ngày có 744 giờ; khi đó cách (b) tốn 0,005 × 744 = 3,72 USD cho địa chỉ, nên con số ở trên là của tháng 30 ngày, khớp cách tính EBS của trang này.

Nếu máy chạy ở chế độ Unlimited và dùng hết 4 vCPU suốt 4 giờ, phí tín dụng vượt không vượt quá 4 × 0,05 × 4 = 0,80 USD mỗi buổi (giới hạn trên, chưa trừ mức nền), theo giá T3 vì giá T3a chưa xác nhận.

### Tính lại với trần 10 USD

Tính ngày 2026-12-26 từ chính các con số ở trên (giá đọc ngày 2026-12-12, chưa đọc lại). Cảnh báo 50% ở 5 USD, cảnh báo 80% ở 8 USD, hàm chặn ở 10 USD. Một buổi dựng 4 giờ cộng khoản thường trực của cả tháng nằm trong trần ở cả hai cách:

| | (a) Trả địa chỉ cuối mỗi buổi (đề xuất) | (b) Giữ một địa chỉ cả tháng |
| --- | --- | --- |
| Khoản thường trực cộng một buổi | 0,825 + 0,9921 = 1,8171 USD | 4,425 + 0,9721 = 5,3971 USD |
| Còn lại dưới 10 USD | 8,1829 USD | 4,6029 USD |
| Số buổi trước cảnh báo 50% (5 USD) | (5 − 0,825) / 0,9921 ≈ 4,21, tức 4 buổi | (5 − 4,425) / 0,9721 ≈ 0,59, tức 0 buổi |
| Số buổi trước cảnh báo 80% (8 USD) | (8 − 0,825) / 0,9921 ≈ 7,23, tức 7 buổi | (8 − 4,425) / 0,9721 ≈ 3,68, tức 3 buổi |
| Số buổi trước mức 100% (10 USD) | (10 − 0,825) / 0,9921 ≈ 9,25, tức 9 buổi | (10 − 4,425) / 0,9721 ≈ 5,73, tức 5 buổi |

Với cách (b), riêng địa chỉ IPv4 là 36% của trần, và ngay buổi đầu tiên đã vượt cảnh báo 50%. Phép tính chưa gồm thuế và dùng các giả định của ví dụ 4 giờ ở trên.

### Khoản vẫn tính tiền nếu không huỷ

- Máy EC2 đang chạy: theo giây. Ổ EBS và địa chỉ IPv4 gắn với máy tính theo thời gian chúng tồn tại, kể cả khi máy không chạy (ví dụ của trang EBS tính theo thời gian ổ được cấp; địa chỉ IPv4 để không vẫn có giá).
- Ổ EBS và snapshot: theo dung lượng, tới khi xoá.
- Địa chỉ IPv4 công khai và Elastic IP: 0,005 USD mỗi giờ kể cả khi để không, tới khi trả lại. Với cách (a) đây là khoản của buổi dựng, phải trả lại khi huỷ; với cách (b) nó là khoản thường trực như thiết kế mục 7.2 ghi.
- Nhật ký đã lưu trong CloudWatch: theo GB-tháng, tới khi xoá hoặc hết hạn lưu.
- Ảnh trong ECR, đối tượng trong S3: theo GB-tháng (khoản thường trực, thiết kế mục 7.2).
- Vùng Route 53: 0,50 USD mỗi tháng, tính trọn tháng ngay khi tạo (khoản thường trực).
- Cảnh báo CloudWatch, chỉ số tuỳ chỉnh: theo tháng, tới khi xoá.

Lệnh huỷ của chặng 1 phải xoá mọi khoản trên trừ khoản thường trực, và kiểm tra sau khi huỷ phải liệt kê được rằng không còn máy, ổ, snapshot nào, và không còn địa chỉ IP nào với cách (a) hoặc chỉ còn đúng một địa chỉ đã giữ với cách (b).

### Consequences

- Good, because có một bảng giá có nguồn cho mọi tài nguyên của buổi dựng chặng 1, đúng điều kiện trước lần dựng đầu của thiết kế mục 7.2.
- Good, because ví dụ cho thấy ngân sách đủ cho 19 buổi 4 giờ mỗi tháng (9 buổi trước cảnh báo 50%) nếu trả địa chỉ IPv4 cuối mỗi buổi, hoặc 16 buổi (5 buổi trước cảnh báo 50%) nếu giữ một địa chỉ cả tháng, với các giả định đã nêu.
- Bad, because cách (a) khác danh sách khoản thường trực của thiết kế mục 7.2, và mỗi buổi phải trỏ lại bản ghi DNS tới địa chỉ mới; ảnh hưởng tới DNS và chứng chỉ TLS chưa xác nhận.
- Bad, because giá thay đổi; trang này chỉ đúng với bảng giá đọc ngày 2026-12-12, và phải đọc lại trước mỗi buổi dựng đầu của một chặng.
- Bad, because thiết kế nói hàm chặn ngân sách là Lambda chạy khi cảnh báo ngân sách kích hoạt, nhưng không nói cảnh báo gọi Lambda qua đường nào (ví dụ qua SNS); giá của đường đó chưa có trong bảng. Chặng 1 phải chọn và tra giá.
- Bad, because nếu Terraform tạo thêm tài nguyên mà thiết kế không nêu (ví dụ NAT gateway, bộ cân bằng tải), bảng này không có giá của chúng; phải thêm trước khi dựng.
- Đổi sau này: đổi cỡ máy là đổi một biến Terraform; chỉ cần tính lại dòng EC2 của ví dụ.

### Confirmation

Chưa có kiểm tra nào trong repo. Chặng 1 kiểm:

- Trước buổi dựng đầu: cảnh báo ngân sách 50% và 80% và hàm chặn ở 100% đã có (thiết kế mục 7.2); bảng giá này được đọc lại, giá nào đổi thì sửa trang.
- Terraform đặt loại máy và chế độ tín dụng CPU bằng biến; `terraform plan` hiện đúng loại máy.
- Sau mỗi buổi: ghi thời gian và chi phí thực tế (thiết kế mục 7.2) và so với ví dụ ở trên. Chi phí thực đọc từ trang Billing của tài khoản; bản ghi đơn vị ghi rõ thời điểm đọc, vì số liệu có thể chưa đủ ngay sau buổi dựng (độ trễ cụ thể chưa tra).
- Sau lệnh huỷ: liệt kê máy, ổ, snapshot, địa chỉ IP trong vùng; không còn cái nào ngoài khoản thường trực (với cách (b), đúng một địa chỉ IP).
- Ở buổi dựng đầu, với cách (a): bản ghi DNS của tên miền con dự án trỏ tới địa chỉ mới của máy sau `terraform apply`; ghi lại thời gian từ lúc ghi bản ghi tới lúc kiểm tra khói gọi được qua tên miền, và việc chứng chỉ TLS có phải cấp lại không.

## Pros and Cons of the Options

### t3a.xlarge

- Good, because 16 GiB, x86-64, rẻ nhất trong các loại x86-64 16 GiB đã so.
- Bad, because máy có tín dụng CPU; chế độ mặc định và giá tín dụng vượt cho T3a chưa xác nhận.

### t3.xlarge

- Good, because cùng cỡ, giá tín dụng vượt cho T3 có trên trang giá.
- Bad, because đắt hơn t3a.xlarge 0,0224 USD mỗi giờ.

### t4g.xlarge

- Good, because rẻ nhất trong bốn phương án.
- Bad, because arm64; phải build ảnh đa kiến trúc cho mọi service.

### m7i.xlarge

- Good, because không có tín dụng CPU, hiệu năng ổn định.
- Bad, because đắt nhất trong bốn phương án.

## More Information

Nguồn, đọc ngày 2026-12-12. Trang giá EC2 và EBS hiển thị giá bằng bộ chọn vùng; giá được đọc từ file JSON mà chính các trang đó tải từ máy chủ của AWS, và từ bảng giá tải về của AWS Price List (file theo vùng). File giá EC2 toàn bộ (khoảng 356 MB) không được tải.

1. Giá EC2 on-demand, Linux, Singapore: <https://b0.p.awsstatic.com/pricing/2.0/meteredUnitMaps/ec2/USD/current/ec2-ondemand-without-sec-sel/Asia%20Pacific%20(Singapore)/Linux/index.json> (file của trang <https://aws.amazon.com/ec2/pricing/on-demand/>; ngày xuất bản 2026-12-11T17:48:25Z). Giá đọc được: t3.medium 0,0528; t3.large 0,1056; t3a.large 0,0944; t4g.large 0,0848; m7i.large 0,1260; r7i.large 0,1596; t3.xlarge 0,2112; t3a.xlarge 0,1888; t4g.xlarge 0,1696; m7g.xlarge 0,2040; m7i.xlarge 0,2520 USD mỗi giờ.
2. Trang giá EC2 on-demand: <https://aws.amazon.com/ec2/pricing/on-demand/> ("pay for compute capacity by the hour or second (minimum of 60 seconds)"; "Each partial instance-hour consumed will be billed per-second for Linux"; "For T2 and T3 instances in Unlimited mode, CPU Credits are charged at: $0.05 per vCPU-Hour for Linux, RHEL and SLES"). Trang không nói máy T3 khởi động ở chế độ nào theo mặc định. Tài liệu chế độ Unlimited trên docs.aws.amazon.com không mở được lúc đọc (kết nối bị đóng), nên chế độ mặc định chưa xác nhận.
3. Giá EBS: <https://b0.p.awsstatic.com/pricing/2.0/meteredUnitMaps/ec2/USD/current/ebs.json> (file của trang <https://aws.amazon.com/ebs/pricing/>; ngày xuất bản 2026-12-11T17:48:25Z): "Storage General Purpose gp3 GB Mo" 0,096; gp2 0,12; "Provisioned EBS IOPS gp3 Volumes per IOPS Mo" 0,006; "Storage Snapshot Amazon S3 GB Mo" 0,05. Cách tính theo giây: ví dụ trên trang EBS ("you provision a 2,000 GB volume for 12 hours (43,200 seconds) in a 30-day month"), và mức nền "3,000 IOPS in the free baseline performance".
4. AWS Price List, Amazon VPC, file vùng ap-southeast-1 (phiên bản 20261210175546): `APS1-PublicIPv4:InUseAddress` "$0.005 per In-use public IPv4 address per hour"; `APS1-PublicIPv4:IdleAddress` "$0.005 per Idle public IPv4 address per hour". Không có dòng giá cho VPC, subnet hay Security Group. Tài liệu VPC trên docs.aws.amazon.com không mở được lúc đọc. Chỉ mục: <https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonVPC/current/region_index.json>.
5. AWS Price List, Amazon Route 53, file `aws-other` (phiên bản 20261210175529): "HostedZone" "$0.50 per Hosted Zone for the first 25 Hosted Zones"; "DNS-Queries" "$0.40 per 1,000,000 queries for the first 1 Billion queries"; "Queries to Alias records are free of charge". Trang <https://aws.amazon.com/route53/pricing/>: "The monthly Standard hosted zone prices listed above are not prorated for partial months"; "A hosted zone is charged at the time it is created and on the first day of each subsequent month"; "To allow testing, a hosted zone that is deleted within 12 hours of creation is not charged".
6. AWS Price List, Amazon ECR, file vùng ap-southeast-1 (phiên bản 20261210175457): `APS1-TimedStorage-ByteHrs` "$0.10 per GB-month of data storage". Trang <https://aws.amazon.com/ecr/pricing/>: truyền dữ liệu giữa ECR và dịch vụ khác trong cùng vùng, trong đó có EC2, miễn phí.
7. AWS Price List, Amazon S3, file vùng ap-southeast-1 (phiên bản 20261210175531): `APS1-TimedStorage-ByteHrs` "$0.025 per GB - first 50 TB / month of storage used".
8. AWS Price List, AWS Data Transfer, file vùng ap-southeast-1 (phiên bản 20261210232859): `APS1-DataTransfer-Out-Bytes` "$0.120 per GB - first 10 TB / month data transfer out beyond the global free tier".
9. AWS Price List, Amazon CloudWatch, file vùng ap-southeast-1 (phiên bản 20261211174547): "$0.70 per GB custom log data ingested in Standard log class"; "$0.03 per GB-mo of log storage"; "$0.10 per alarm metric month (standard resolution)"; "$0.30 per metric-month for the first 10,000 metrics".
10. AWS Price List, AWS Lambda, file vùng ap-southeast-1 (phiên bản 20261210235912): `APS1-Request` 0,0000002 USD mỗi yêu cầu; `APS1-Lambda-GB-Second` mức 1 0,0000166667 USD mỗi GB-giây.
11. Trang <https://aws.amazon.com/systems-manager/pricing/>: Session Manager và Run Command "No additional charges for usage on Amazon EC2 instances"; tham số chuẩn của Parameter Store không tính phí thêm, tương tác API thông lượng cao "$0.05 per 10,000 Parameter Store API interactions". AWS Price List, AWS Systems Manager, file vùng ap-southeast-1 (phiên bản 20261210175440) có cùng dòng 0,05 USD mỗi 10 000 lần.
12. Trang <https://aws.amazon.com/aws-cost-management/aws-budgets/pricing/>: "You can monitor and receive notifications on your budgets free of charge"; "Your first two action-enabled budgets are free (regardless of the number of actions you configure per budget) per month", sau đó 0,10 USD mỗi ngày cho mỗi ngân sách có hành động. AWS Price List, AWS Budgets (phiên bản 20260911124529): `ActionEnabledBudgetsUsage` 0 USD cho 62 ngân-sách-ngày đầu, 0,10 USD mỗi ngân-sách-ngày sau đó.

File của AWS Price List lấy theo đường dẫn trong `https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/<dịch vụ>/current/region_index.json`, rồi mở file của vùng ap-southeast-1 (với Route 53, file `aws-other`).

Quyết định liên quan: [0004](0004-local-slices-and-on-demand-aws.md), [0007](0007-kubernetes-on-ec2-then-eks.md), [0021](0021-lightweight-kubernetes-k3s-and-k3d.md), [0023](0023-terraform-for-infrastructure-as-code.md). Thiết kế tổng mục 3, 7.2, 12.2, 13, 14: [design.md](../../../changes/00-overall/design.md).
