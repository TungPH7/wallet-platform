---
title: "0036. Biểu mẫu chuyển tiền: khoá chống trùng sống cùng biểu mẫu, kết quả chưa rõ không bị gọi là thất bại"
status: proposed
date: 2026-12-29
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm Task 17 của chặng 1 (`changes/stage-1/plan.md`); chủ dự án chấp nhận hoặc bác.

## Context and Problem Statement

Sổ cái nhận mỗi lệnh chuyển tiền kèm một khoá chống trùng ([0025](0025-transfer-rules-stage-1.md) điểm 7). Ứng dụng ví là bên cấp khoá. Nó phải quyết khoá sinh lúc nào, giữ tới bao giờ, và nói gì với người dùng khi không biết lệnh đã được ghi hay chưa: hết giờ, mất kết nối, lỗi 5xx.

## Decision Drivers

1. Một lần định chuyển tiền thì tiền chỉ đi một lần, kể cả khi bấm hai lần, gửi lại, tải lại trang hay bấm nút quay lại.
2. Trang không nói "thất bại" khi tiền có thể đã đi, và không nói "thành công" khi chưa chắc.
3. Người dùng sửa được lỗi mà không phải nhập lại từ đầu.
4. Không ai tạo được một câu "đã chuyển tiền" giả bằng một liên kết.
5. Biểu mẫu vẫn dùng được khi JavaScript chưa tải xong.

## Considered Options

Khoá:

- Server sinh khi mở biểu mẫu, đặt trong một ô ẩn
- Trình duyệt sinh lúc bấm gửi
- Tính từ nội dung lệnh

Khi chưa rõ kết quả:

- Giữ biểu mẫu và khoá, để người dùng gửi lại
- Server tự gửi lại

Câu báo thành công:

- Lưu kết quả trong phiên ở server, địa chỉ chỉ mang mã lệnh
- Đưa số tiền và số ví vào địa chỉ

## Decision Outcome

Chọn phương án đầu của mỗi nhóm.

### Vòng đời của khoá

Khoá là một UUID ngẫu nhiên, sinh khi trang `/transfer` được dựng. Mỗi lần mở trang là một khoá mới; riêng nút quay lại của trình duyệt có thể đưa về biểu mẫu cũ với khoá cũ (mục dưới). Trong cùng một biểu mẫu, khoá không bao giờ đổi:

| Việc xảy ra | Khoá | Trang hiện gì |
| --- | --- | --- |
| Nhập sai khuôn dạng | giữ, chưa gửi gì tới sổ cái | lỗi cạnh từng ô, giữ nguyên điều đã nhập |
| Sổ cái từ chối (4xx) | giữ | câu của mã lỗi; sửa rồi gửi tiếp được. Đang "chưa rõ" thì cảnh báo ở lại (mục dưới) |
| Hết giờ, mất kết nối, 5xx, hoặc 2xx không đọc được | giữ | "Chưa rõ lệnh chuyển đã được thực hiện hay chưa", nút "Gửi lại" |
| `IDEMPOTENCY_KEY_REUSED` | bỏ, cùng biểu mẫu | lệnh trước đã đi, lệnh vừa gửi thì không; liên kết tới số dư và biểu mẫu mới |
| Thành công (201, hoặc 200 khi sổ cái đã ghi từ trước) | bỏ, cùng biểu mẫu | chuyển tới trang số dư kèm câu báo |

Giữ khoá sau khi bị từ chối là an toàn, vì lệnh bị từ chối không giữ khoá ở sổ cái.

### Khi nào hết "chưa rõ"

Chỉ hai câu trả lời kết thúc nó: thành công, và `IDEMPOTENCY_KEY_REUSED`. Cả hai nghĩa là khoá đã có một lệnh được ghi, nên không lần gửi nào khác của biểu mẫu ghi thêm được nữa.

Một lần gửi sau bị từ chối thì chưa chứng minh gì về lần trước. Sổ cái tra khoá không kèm khoá dòng, và chỉ thấy lệnh đã commit. Lần gửi trước có thể còn nằm ở cổng API, trước sổ cái, hoặc đang chờ khoá số dư, rồi được ghi sau đó. Vòng soát của đơn vị 17 đã gặp điều này hai lần với sổ cái thật.

Mọi câu trả lời có thể gặp khi biểu mẫu đang "chưa rõ":

| Câu trả lời cho lần gửi này | Trang hiện | Cảnh báo | Người dùng làm gì tiếp |
| --- | --- | --- | --- |
| Thành công, 201 hoặc 200 | trang số dư, kèm câu báo; với 200 thì thêm rằng tiền chỉ được chuyển một lần | hết | xong |
| `IDEMPOTENCY_KEY_REUSED` | lệnh trước đã đi, lệnh vừa gửi thì không; biểu mẫu đóng | hết | xem số dư, mở biểu mẫu mới nếu còn muốn chuyển |
| `WALLET_NOT_FOUND`, `SAME_WALLET`, `INSUFFICIENT_FUNDS`, `BALANCE_LIMIT_EXCEEDED` | câu của mã, rồi cảnh báo về lần gửi trước | còn | xem số dư; sửa rồi gửi ở chính biểu mẫu này |
| Lỗi nhập liệu, dù do ứng dụng chặn hay sổ cái trả (`INVALID_*`, `UNSUPPORTED_CURRENCY`) | lỗi cạnh ô, hoặc câu của mã, rồi cảnh báo như trên | còn | như trên |
| `IDEMPOTENCY_KEY_REQUIRED`, `IDEMPOTENCY_KEY_INVALID`, `MALFORMED_BODY`, `PAYLOAD_TOO_LARGE`, `UNSUPPORTED_MEDIA_TYPE`, `NOT_FOUND`, `METHOD_NOT_ALLOWED` | như trên; chỉ gặp khi biểu mẫu bị sửa tay hoặc các service lệch nhau | còn | xem số dư |
| `UNAUTHENTICATED`, `TENANT_MISMATCH`, `UNKNOWN_TENANT_HOST` | câu của mã, rồi cảnh báo như trên | còn | xem số dư ở thẻ mới, đăng nhập lại ở đó nếu được hỏi |
| 4xx không có thân đọc được, hoặc mã lạ | câu lỗi chung, rồi cảnh báo như trên | còn | xem số dư, gửi lại ở biểu mẫu này |
| `UPSTREAM_TIMEOUT`, `UPSTREAM_UNAVAILABLE`, `DEPENDENCY_TIMEOUT`, `INTERNAL_ERROR`, 5xx khác, 2xx không đọc được | "Chưa rõ lệnh chuyển đã được thực hiện hay chưa", kèm câu của mã | còn | bấm "Gửi lại" |
| `ORIGIN_NOT_ALLOWED`: ứng dụng chặn yêu cầu trước khi gửi tới cổng. Biểu mẫu của chính trang không gặp mã này, vì nó gửi về đúng nơi đã mở nó; chỉ trang ở nơi khác mới gặp | nơi khác nhận 403 dạng JSON. Nếu biểu mẫu của trang vẫn nhận câu trả lời đó thì hiện trang "Kết nối bị gián đoạn" | còn | như dòng dưới |
| Không có: trình duyệt mất kết nối với ứng dụng | trang "Kết nối bị gián đoạn" | còn | "Quay lại biểu mẫu": cùng khoá, cùng nội dung, có cảnh báo |
| Phiên của ứng dụng đã hết | trang đăng nhập | mất cùng biểu mẫu | xem số dư trước khi mở biểu mẫu mới |

Khi lần này bị từ chối mà lần trước còn chưa rõ, trang dùng một câu riêng. Nó nói lần vừa rồi không được thực hiện, rồi mới nói về lần trước. Ghép câu lỗi với cảnh báo thường ("hãy bấm Gửi lại") thì khó hiểu: nó bảo gửi lại đúng thứ vừa bị từ chối.

**Trường hợp kẹt.** Người dùng sửa biểu mẫu và cứ bị từ chối thì cảnh báo ở lại mãi. Có hai lối ra:

- sửa cho hợp lệ rồi gửi ở chính biểu mẫu này: kết quả là thành công hoặc `IDEMPOTENCY_KEY_REUSED`, tức có câu trả lời chắc chắn, và tiền không đi quá một lần;
- bỏ ý định chuyển, và xem số dư. Tiền chưa bị trừ thì có thể là lần trước chưa tới nơi. Không có mốc thời gian nào được hứa, nên trang không nói "chưa đi".

**Quay lại biểu mẫu đã gửi.** Nút "Quay lại biểu mẫu" và nút quay lại của trình duyệt đưa về biểu mẫu trống mà server dựng lúc đầu, với khoá cũ. Vì vậy thẻ trình duyệt nhớ điều đã gửi theo khoá, nhưng chỉ khi kết quả của khoá đó còn chưa rõ:

- ghi nhớ lúc bấm gửi, nên câu trả lời không bao giờ về thì vẫn còn nhớ: biểu mẫu trở lại với nội dung và cảnh báo;
- quên khi có câu trả lời không để lại điều gì chưa rõ (nhập sai, sổ cái từ chối khi không có lần gửi nào còn mở, `IDEMPOTENCY_KEY_REUSED`): biểu mẫu trở lại trống, không cảnh báo. Khi còn một lần gửi đang chạy thì chưa quên.

Khoá đã dùng mà biểu mẫu trở lại trống thì vẫn an toàn: gửi nội dung khác lại nhận `IDEMPOTENCY_KEY_REUSED`.

**Action tin điều gì.** Câu trả lời trước (trạng thái mà `useActionState` đưa lại) thắng các ô của biểu mẫu: nó nói còn chưa rõ thì cảnh báo và khoá của lần gửi đó được giữ, dù ô ẩn ghi gì. Cần vậy vì hai lần gửi cùng một lúc mang cùng các ô, nên lần thứ hai không biết lần đầu đã mất câu trả lời; ô ẩn `unresolved` chỉ thêm được cảnh báo, không bỏ được. Cả câu trả lời trước lẫn các ô đều do trình duyệt gửi lên, nên người tự soạn yêu cầu giả cả hai thì bỏ được cảnh báo hoặc đổi khoá, nhưng chỉ trên màn hình và ví của chính mình: người gửi lấy từ phiên, và sổ cái mới là nơi giữ mỗi khoá một lệnh.

### Câu báo thành công nằm trong phiên

Sau khi thành công, server lưu kết quả sổ cái trả về vào phiên (năm lệnh gần nhất) rồi chuyển tới `/wallet?transfer=<mã lệnh>`. Trang số dư chỉ hiện câu báo khi mã đó có trong phiên của chính người xem. Vì là chuyển trang, tải lại chỉ đọc lại số dư, không gửi lại lệnh.

### Kiểm tra nhập liệu ở server

Biểu mẫu tắt kiểm tra của trình duyệt (`noValidate`), vì trình duyệt viết lỗi bằng ngôn ngữ của nó. Server Action kiểm trước khi gọi cổng, dùng câu của danh mục lỗi. Số tiền được so dưới dạng chữ và `BigInt`; nó chỉ thành `number` khi đã chắc không lớn hơn `9007199254740991`. Ghi chú được đếm theo ký tự Unicode như sổ cái, không theo độ dài chuỗi của JavaScript.

### Không trang nào được lưu đệm

Ba trang đọc `headers()` và cookie của yêu cầu, nên Next.js dựng chúng cho từng yêu cầu và gửi `Cache-Control: no-store`. Ứng dụng không bật `cacheComponents`, không dùng `use cache`, và gọi cổng bằng `node:http`, nên không có lớp đệm dữ liệu nào của Next.js xen vào. Liên kết giữa ba trang là thẻ `<a>`, không phải `Link`: `Link` giữ trang đã xem trong bộ nhớ trình duyệt, tức có thể hiện lại số dư và khoá cũ.

### Consequences

- Good, because sổ cái là nơi duy nhất quyết định một lệnh đã đi hay chưa; ứng dụng không đoán.
- Good, because biểu mẫu gửi được cả khi không có JavaScript, với cùng một khoá.
- Bad, because tải lại trang trong lúc chưa rõ thì mất biểu mẫu, và biểu mẫu mới có khoá mới. Đổi ngôn ngữ cũng mở biểu mẫu mới với khoá mới, nhưng bấm nút quay lại ngay sau đó thì biểu mẫu cũ trở lại, cùng khoá, nội dung và cảnh báo. Người dùng phải xem số dư trước khi chuyển lại; câu cảnh báo mở số dư ở thẻ khác vì lý do này.
- Bad, because phiên hết hạn trong lúc chưa rõ thì ứng dụng chuyển tới trang đăng nhập, và biểu mẫu cùng khoá cũng mất.
- Neutral, because trình duyệt mất kết nối khi đang gửi thì trang chỉ biết là "bị gián đoạn". Nút "Quay lại biểu mẫu" đưa về khoá, nội dung và cảnh báo của lần gửi đó, lấy từ bộ nhớ của thẻ trình duyệt. Tải lại trang thì mất.
- Bad, because cảnh báo có thể ở lại dù lần trước thật ra không tới nơi. Rời trang trước khi câu trả lời về rồi bấm quay lại cũng vậy: trang chưa thấy câu trả lời, nên vẫn cảnh báo dù lần gửi đó đã bị từ chối. Ứng dụng chấp nhận báo thừa để không báo thiếu.
- Neutral, because `DEPENDENCY_TIMEOUT` cũng có thể xảy ra trước khi lệnh rời ứng dụng, lúc làm mới token. Nó vẫn bị coi là chưa rõ, vì gửi lại cùng khoá không gây hại.
- Bad, because câu báo thành công mất khi ứng dụng khởi động lại, như mọi thứ trong phiên ([0034](0034-wallet-web-auth-and-i18n-libraries.md)).

### Confirmation

`apps/wallet-web/src/app/[locale]/transfer/transfer.test.ts` và `test/wallet-web.test.ts` (bản build thật, qua HTTP). Kết quả, cùng lần thử trên trình duyệt và trên lát, ở `changes/stage-1/units/17-wallet-web-features.md`.

## Pros and Cons of the Options

### Trình duyệt sinh khoá lúc bấm gửi

- Good, because mở trang mà không gửi thì không sinh khoá thừa.
- Bad, because cần JavaScript; và hai lần bấm có thể thành hai khoá nếu mã giữ khoá sai chỗ.

### Khoá tính từ nội dung lệnh

- Good, because tải lại trang rồi nhập lại đúng nội dung thì vẫn là một khoá.
- Bad, because hai lệnh giống nhau mà người dùng thật sự muốn gửi hai lần sẽ bị gộp làm một.

### Server tự gửi lại

- Good, because nhiều lần gián đoạn ngắn sẽ không tới mắt người dùng.
- Bad, because người dùng chờ lâu hơn giới hạn của một lời gọi, và khi các lần gửi lại đều hỏng thì vẫn phải có đúng câu "chưa rõ" này.

### Số tiền và số ví trong địa chỉ

- Good, because không cần lưu gì ở server.
- Bad, because một liên kết giả sẽ hiện câu "đã chuyển tiền" trên đúng trang của ứng dụng.

## More Information

- Thứ tự tra khoá và kiểm lệnh: `replayOrWrite` trong `TransferService.java` của `services/wallet-ledger`, và [0025](0025-transfer-rules-stage-1.md) điểm 7.
- Đọc ngày 2026-12-29, bản tài liệu đi kèm gói `next` 16.5.3: hướng dẫn lưu đệm khi không bật Cache Components (`caching-without-cache-components`), biểu mẫu (`forms`), Server Actions (`server-actions`).
