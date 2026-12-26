---
title: "Ví điện tử (e-wallet)"
type: topic
group: fintech
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Ví điện tử"
---

## Câu hỏi tự kiểm

1. Ví nhận 300 đồng. Đó là ghi nợ hay ghi có, và vì sao?
2. Số dư đã có thể tính từ bút toán. Vì sao vẫn lưu nó ở một bảng riêng, và cái giá là gì?
3. Tài khoản `SYSTEM_TEST_FUNDS` âm 1.200.000 đồng. Con số đó nói điều gì?
4. Chuyển nhầm tiền thì sửa thế nào? Khi nào việc sửa đó không làm được?
5. Người dùng bấm gửi hai lần vì mạng chậm. Điều gì ngăn việc trừ tiền hai lần?

## Ví ở dự án này

Ví điện tử giữ số dư của người dùng và cho họ chuyển tiền đi. Ở đây số dư chỉ là số liệu thử, không có tiền thật.

Ví không phải một con số có thể sửa. Nó là một tài khoản trong sổ cái, và mọi thay đổi số dư đều có bút toán giải thích.

Phần lõi ghi sổ là [LedgerPostingService](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/posting/LedgerPostingService.java). Lệnh chuyển tiền là [TransferService](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/transfer/TransferService.java), gọi qua `POST /v1/transfers` ([REST API](../architecture/rest-api.md)).

## Bút toán kép

Mỗi giao dịch có ít nhất hai dòng, và tổng nợ bằng tổng có. An chuyển 150.000 đồng cho Bình:

| Tài khoản | Nợ (`DEBIT`) | Có (`CREDIT`) |
| --- | --- | --- |
| Ví An | 150.000 | |
| Ví Bình | | 150.000 |

Số dư bằng tổng có trừ tổng nợ. Với đơn vị vận hành, số dư ví là khoản họ **nợ người dùng**, nên ví nhận tiền là ghi có.

Tổng số dư của mọi tài khoản trong một tenant vì vậy luôn bằng 0. Lệch khỏi 0 là có lỗi, và kiểm được điều đó mà không cần so với hệ thống nào khác.

## Hai loại tài khoản

| Loại | Của ai | Số dư |
| --- | --- | --- |
| `USER_WALLET` | Một người dùng | Từ 0 tới 9.007.199.254.740.991 |
| `SYSTEM_TEST_FUNDS` | Tenant, một tài khoản | Được âm, không có giới hạn trên |

Tiền thử cũng phải từ đâu đó tới. Số dư mở đầu là giao dịch `OPENING`: ghi nợ `SYSTEM_TEST_FUNDS`, ghi có ví. Tài khoản hệ thống âm đúng bằng số tiền thử đang nằm trong các ví.

Giới hạn trên là số nguyên lớn nhất mà mọi bên đọc JSON hiểu đúng ([0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 1), ghi một chỗ trong mã: [Money](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/posting/Money.java).

## Luật khi ghi

- Mọi dòng thuộc cùng một tenant. Tài khoản của tenant khác được trả lời như tài khoản không tồn tại.
- Một tài khoản có thể có nhiều dòng. Luật số dư áp cho **kết quả cuối** của giao dịch, không cho từng dòng.
- Tiền là số nguyên 64 bit từ đầu tới cuối. Phép cộng vượt 64 bit thì báo lỗi, không quay vòng.

Số dư được lưu ở `account_balance` và cập nhật trong cùng giao dịch với bút toán. Nhờ vậy đọc số dư không phải cộng cả lịch sử, và có một hàng để khoá khi hai lệnh tới cùng lúc. Cái giá: hai nơi phải khớp nhau. Test so chúng sau khi ghi; chưa có tác vụ nào so chúng khi hệ thống chạy.

Cách ghi đúng khi nhiều lệnh tới cùng lúc: [ACID transactions](../data/acid-transactions.md).

## Khoá chống trùng

Bên gọi gửi kèm mỗi lệnh một khoá. Một bộ (tenant, người gọi, khoá) có nhiều nhất một giao dịch, do khoá duy nhất của cơ sở dữ liệu giữ.

Chỉ lệnh đã ghi mới giữ khoá. Lệnh bị từ chối vì thiếu tiền thì gửi lại được bằng đúng khoá đó (0025 điểm 7).

Gửi lại một lệnh đã ghi thì nhận đúng kết quả cũ, kể cả khi ví đã hết tiền. Cùng khoá mà khác nội dung thì bị từ chối.

## Chuyển cho ai

| Người nhận | Kết quả |
| --- | --- |
| Ví khác cùng tenant | Chuyển được |
| Chính ví của mình | `SAME_WALLET` |
| Ví của tenant khác, hoặc không có | `WALLET_NOT_FOUND`, hai trường hợp trả lời giống hệt nhau |

## Sửa sai bằng giao dịch đảo

Bút toán không bao giờ bị sửa hay xoá. `reverse` ghi một giao dịch `REVERSAL` trỏ tới giao dịch gốc, với các dòng đổi chiều.

| Trường hợp | Kết quả |
| --- | --- |
| Đảo một giao dịch lần thứ hai, bằng khoá khác | `AlreadyReversedException` |
| Gọi lại bằng cùng khoá | `DuplicateIdempotencyKeyException`, như mọi lệnh gửi lại |
| Người nhận đã tiêu số tiền | `InsufficientFundsException`: lệnh đảo cũng không được làm ví âm |
| Đảo một giao dịch `OPENING` | Được |
| Đảo một giao dịch `REVERSAL` | `TransactionNotReversibleException`. Muốn khôi phục thì ghi lại lệnh chuyển |
| Giao dịch của tenant khác, hoặc không có | `TransactionNotFoundException` |

## Nguồn

- [Thiết kế tổng](../../../changes/00-overall/design.md) mục 6.3 và [0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md).
- Vì sao hệ thống thanh toán dùng ghi nợ và ghi có: TigerBeetle, <https://docs.tigerbeetle.com/concepts/debit-credit/>, đọc ngày 2026-12-26.
