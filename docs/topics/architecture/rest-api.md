---
title: "REST API"
type: topic
group: architecture
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "REST API cho external clients"
---

## Câu hỏi tự kiểm

1. Người dùng bấm "Chuyển tiền", mạng đứt trước khi câu trả lời về. Ứng dụng ví phải gửi lại thế nào để tiền không bị trừ hai lần?
2. Vì sao gửi lại một lệnh đã ghi trả 200, còn lần đầu trả 201?
3. Vì sao số tiền có giới hạn 9007199254740991 dù cột trong cơ sở dữ liệu là số nguyên 64 bit?
4. Vì sao số ví là chuỗi, không phải số?
5. Thêm một trường vào câu trả lời và thêm một trường bắt buộc vào yêu cầu: cái nào phá bên gọi cũ? Vì sao?
6. Ví nhận ở tenant khác: trả 403 hay 404? Mỗi cách để lộ điều gì?
7. Vì sao bên gọi nên so `code` của lỗi, không so `title`?

## REST ở dự án này

REST là giao thức từ bên ngoài vào cổng API. Hợp đồng viết trước mã, dạng OpenAPI 3.0:

| File | Thao tác |
| --- | --- |
| [wallet-ledger-v1.yaml](../../../contracts/openapi/wallet-ledger-v1.yaml) | `GET /v1/wallets/me`, `POST /v1/transfers` |
| [notification-v1.yaml](../../../contracts/openapi/notification-v1.yaml) | `GET /v1/notifications` |

[wallet-ledger](../../../services/wallet-ledger/README.md) trả lời hai thao tác của ví; test của nó so từng câu trả lời với file hợp đồng. [Cổng API](api-gateway.md) chuyển yêu cầu tới từng service. [notification](../../../services/notification/README.md) trả lời `GET /v1/notifications`, và test của nó cũng so với hợp đồng. Mọi thao tác cần access token ([Multi-tenant](multi-tenant.md)).

## Tài nguyên, phương thức, mã trạng thái

Đường dẫn gọi tên tài nguyên (`/v1/transfers`), phương thức nói hành động:

- **`GET`** chỉ đọc, gọi lại bao nhiêu lần cũng không đổi gì trên máy chủ.
- **`POST`** tạo mới và theo chuẩn HTTP không idempotent: gọi hai lần có thể tạo hai lệnh. Chuyển tiền là `POST`, nên phải tự thêm cơ chế chống trùng.

Ví của người gọi nằm ở `/v1/wallets/me`. Danh tính lấy từ token, nên đường dẫn không có mã ví để người gọi thử đổi sang ví của người khác.

Mã trạng thái cho biết loại kết quả, `code` cho biết lý do cụ thể:

| Mã | Ở lệnh chuyển tiền nghĩa là |
| --- | --- |
| 201 | Lệnh vừa được ghi |
| 200 | Lệnh này đã ghi trước đó, đây là kết quả cũ |
| 400 | Yêu cầu sai dạng: thiếu trường, số tiền không hợp lệ |
| 401, 403 | Chưa xác thực; token của tenant khác |
| 404 | Không có ví nhận trong tenant này |
| 422 | Đúng dạng nhưng nghiệp vụ từ chối: không đủ tiền |
| 5xx | Lỗi phía hệ thống; không biết chắc lệnh đã ghi hay chưa |

Ví ở tenant khác cũng trả 404, giống ví không tồn tại. Trả 403 là xác nhận rằng ví đó có thật.

## Gửi lại mà không trừ tiền hai lần

Bên gọi tự sinh một khoá và gửi trong header `Idempotency-Key`. Gửi lại thì dùng đúng khoá đó.

| Lần đầu | Gửi lại cùng khoá |
| --- | --- |
| Đã ghi, cùng nội dung | 200, kết quả cũ, header `Idempotent-Replayed: true` |
| Đã ghi, khác nội dung | 422 `IDEMPOTENCY_KEY_REUSED` |
| Bị từ chối, hoặc hỏng mà chưa ghi | Xét lại từ đầu |

Chỉ lệnh đã ghi mới giữ khoá. Khi mất kết nối đúng lúc commit, lệnh có thể đã ghi, nên bên gọi không đoán: gửi lại cùng khoá là an toàn trong cả hai trường hợp. Lý do chọn ở [0025](../../architecture/09-decisions/0025-transfer-rules-stage-1.md) điểm 7.

"Cùng nội dung" là cùng số ví nhận, số tiền, đơn vị tiền và ghi chú. Service so bằng một mã băm lưu cùng giao dịch. Ghi chú được lấy đúng từng ký tự: thêm một dấu cách là nội dung khác. Thứ tự các trường và khoảng trắng của JSON thì không ảnh hưởng.

## Kiểu dữ liệu trong JSON

- **Số tiền** là số nguyên, tối đa 2^53 − 1. JavaScript đọc số của JSON thành số thực 64 bit, và vượt mức đó thì mất chính xác. Không dùng số thực cho tiền: `1.0` và `1e3` cũng bị từ chối, và service đọc số tiền mà không đi qua số thực.
- **Số ví** là chuỗi 10 chữ số, vì số 0 ở đầu phải được giữ.
- **`note`** vắng mặt khi lệnh không có ghi chú, không phải `null`.
- **Thời điểm** theo dạng `date-time` của OpenAPI.

## Lỗi có một dạng chung

Lỗi do mã của cổng và của service trả là `application/problem+json` (RFC 9457): `type`, `title`, `status`, `detail`, cộng trường riêng `code`. `title` và `detail` đổi theo `Accept-Language`; `code` thì ổn định, nên chương trình so `code`. Mã mới có thể xuất hiện, nên bên gọi cần một nhánh cho mã lạ.

Ngoại lệ: yêu cầu sai tới mức máy chủ web của cổng từ chối thì nhận 400, 414 hoặc 431 với thân rỗng, không có `code` ([API gateway](api-gateway.md#yêu-cầu-mà-máy-chủ-web-từ-chối)). Vì vậy bên gọi phải chịu được một lỗi không có thân.

Mã, mã trạng thái và câu chữ hai ngôn ngữ nằm trong một file: [error-codes.yaml](../../../contracts/errors/error-codes.yaml). Vài điểm của sổ cái, khi gọi thẳng tới nó:

- **Lỗi không mong đợi** chỉ trả `INTERNAL_ERROR`. Tên bảng, tên lớp, câu SQL chỉ có trong log.
- **Đường dẫn không có** trả 404 `NOT_FOUND`, khác với 404 `WALLET_NOT_FOUND` của lệnh chuyển. **Phương thức không có** trả 405 `METHOD_NOT_ALLOWED`, kèm header `Allow`.
- **Lỗi khác của bên gọi** mà danh mục không có mã riêng, như header quá dài, trả 400 `MALFORMED_BODY`. RFC 9110 mục 15 cho bên gọi coi mọi mã 4xx lạ như 400.
- **Yêu cầu sai tới mức Tomcat từ chối**, như `%zz` trong đường dẫn, cũng nhận cùng dạng lỗi. Qua cổng thì hai loại yêu cầu này, header quá dài và `%zz`, không tới sổ cái: cổng từ chối trước, theo ngoại lệ ở trên. Riêng khi dòng đầu của yêu cầu đã hỏng, Tomcat không đọc tới header nên câu trả lời luôn bằng tiếng Việt.
- **Header `Accept` bị bỏ qua**, câu trả lời luôn là JSON. Nếu trả 406 sau khi đã ghi, bên gọi sẽ thấy lỗi cho một lệnh thành công.
- **Trường lạ trong thân yêu cầu bị bỏ qua**; trường lặp hai lần thì bị từ chối, vì không biết bên gọi muốn giá trị nào.

## Đổi API mà không làm hỏng bên gọi

Phiên bản nằm trong đường dẫn (`/v1`). Trong cùng một phiên bản chỉ được đổi theo hướng tương thích:

| Thay đổi | Bên gọi cũ |
| --- | --- |
| Thêm trường vào câu trả lời | Vẫn chạy, nếu nó bỏ qua trường lạ |
| Thêm trường tuỳ chọn vào yêu cầu | Vẫn chạy |
| Thêm trường bắt buộc vào yêu cầu | Hỏng: nó không gửi trường đó |
| Xoá trường khỏi câu trả lời | Hỏng, nếu nó đọc trường đó |

Vì vậy hợp đồng chưa có trường `status` của lệnh chuyển: chặng 1 chỉ có một kết quả thành công, và thêm trường đó về sau là thay đổi tương thích.

[scripts/check-contracts.sh](../../../scripts/check-contracts.sh) so mỗi file OpenAPI với bản ở nhánh gốc bằng oasdiff và dừng `check.sh` ở thay đổi mức `error` hoặc `warning`. Mức `warning` là thay đổi mà chỉ đọc đặc tả thì không biết chắc có làm hỏng bên gọi hay không, ví dụ xoá một trường khỏi thân yêu cầu. Thay đổi mức này mà có chủ ý thì [được cho qua bằng một dòng kèm lý do](../../how-to/run-checks.md#cho-qua-một-cảnh-báo-của-oasdiff); mức `error` thì không.

Mỗi hợp đồng là một file tự đủ: `$ref` chỉ trỏ vào chính file đó, còn `$ref` tới một URL hay một file khác làm hỏng bước kiểm. Nếu cho phép, nội dung sau URL có thể đổi và làm hỏng bên gọi mà file hợp đồng không đổi dòng nào. Tên file chỉ gồm chữ cái không dấu, chữ số, dấu chấm, gạch dưới, gạch nối, và có đuôi `.yaml`.

## Nguồn

Đọc ngày 2026-12-26:

- RFC 9110 mục 9.2 (phương thức an toàn và idempotent), mục 15 (mã trạng thái): <https://www.rfc-editor.org/rfc/rfc9110>.
- RFC 9457, Problem Details: <https://www.rfc-editor.org/rfc/rfc9457>.
- RFC 8259 mục 6, độ chính xác của số trong JSON: <https://www.rfc-editor.org/rfc/rfc8259#section-6>.
- OpenAPI 3.0.3: <https://spec.openapis.org/oas/v3.0.3.html>.
- oasdiff, cách xếp mức thay đổi: <https://github.com/oasdiff/oasdiff/blob/main/docs/WHAT-IS-BREAKING.md>; nghĩa của từng mức: <https://github.com/oasdiff/oasdiff/blob/v1.46.0/docs/BREAKING-CHANGES.md>.
