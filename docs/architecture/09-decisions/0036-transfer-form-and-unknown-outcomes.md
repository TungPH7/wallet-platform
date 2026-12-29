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

Khoá là một UUID ngẫu nhiên, sinh khi trang `/transfer` được dựng. Mỗi lần mở trang là một khoá mới. Trong cùng một biểu mẫu, khoá không bao giờ đổi:

| Việc xảy ra | Khoá | Trang hiện gì |
| --- | --- | --- |
| Nhập sai khuôn dạng | giữ, chưa gửi gì tới sổ cái | lỗi cạnh từng ô, giữ nguyên điều đã nhập |
| Sổ cái từ chối (4xx) | giữ | câu của mã lỗi; sửa rồi gửi tiếp được |
| Hết giờ, mất kết nối, 5xx, hoặc 2xx không đọc được | giữ | "Chưa rõ lệnh chuyển đã được thực hiện hay chưa", nút "Gửi lại" |
| `IDEMPOTENCY_KEY_REUSED` | bỏ, cùng biểu mẫu | lệnh trước đã đi, lệnh vừa gửi thì không; liên kết tới số dư và biểu mẫu mới |
| Thành công (201, hoặc 200 khi sổ cái đã ghi từ trước) | bỏ, cùng biểu mẫu | chuyển tới trang số dư kèm câu báo |

Giữ khoá sau khi bị từ chối là an toàn, vì lệnh bị từ chối không giữ khoá ở sổ cái.

### Khi nào hết "chưa rõ"

Biểu mẫu mang theo một ô ẩn `unresolved` sau một lần chưa rõ. Câu cảnh báo chỉ mất khi sổ cái đã tra khoá và không thấy: `INSUFFICIENT_FUNDS`, `SAME_WALLET`, `BALANCE_LIMIT_EXCEEDED`, `WALLET_NOT_FOUND`. Sổ cái tra khoá trước rồi mới trả bốn mã này.

Lỗi 400, 401, 403 và lỗi nhập liệu thì không nói gì về lần gửi trước, nên câu cảnh báo ở lại. Ô ẩn này do trình duyệt gửi lên. Sửa nó chỉ đổi câu chữ người dùng tự thấy, không đổi việc tiền đi mấy lần.

### Câu báo thành công nằm trong phiên

Sau khi thành công, server lưu kết quả sổ cái trả về vào phiên (năm lệnh gần nhất) rồi chuyển tới `/wallet?transfer=<mã lệnh>`. Trang số dư chỉ hiện câu báo khi mã đó có trong phiên của chính người xem. Vì là chuyển trang, tải lại chỉ đọc lại số dư, không gửi lại lệnh.

### Kiểm tra nhập liệu ở server

Biểu mẫu tắt kiểm tra của trình duyệt (`noValidate`), vì trình duyệt viết lỗi bằng ngôn ngữ của nó. Server Action kiểm trước khi gọi cổng, dùng câu của danh mục lỗi. Số tiền được so dưới dạng chữ và `BigInt`; nó chỉ thành `number` khi đã chắc không lớn hơn `9007199254740991`. Ghi chú được đếm theo ký tự Unicode như sổ cái, không theo độ dài chuỗi của JavaScript.

### Không trang nào được lưu đệm

Ba trang đọc `headers()` và cookie của yêu cầu, nên Next.js dựng chúng cho từng yêu cầu và gửi `Cache-Control: no-store`. Ứng dụng không bật `cacheComponents`, không dùng `use cache`, và gọi cổng bằng `node:http`, nên không có lớp đệm dữ liệu nào của Next.js xen vào. Liên kết giữa ba trang là thẻ `<a>`, không phải `Link`: `Link` giữ trang đã xem trong bộ nhớ trình duyệt, tức có thể hiện lại số dư và khoá cũ.

### Consequences

- Good, because sổ cái là nơi duy nhất quyết định một lệnh đã đi hay chưa; ứng dụng không đoán.
- Good, because biểu mẫu gửi được cả khi không có JavaScript, với cùng một khoá.
- Bad, because tải lại trang hoặc đổi ngôn ngữ trong lúc chưa rõ thì mất biểu mẫu, và biểu mẫu mới có khoá mới. Người dùng phải xem số dư trước khi chuyển lại; câu cảnh báo mở số dư ở thẻ khác vì lý do này.
- Bad, because phiên hết hạn trong lúc chưa rõ thì ứng dụng chuyển tới trang đăng nhập, và biểu mẫu cùng khoá cũng mất.
- Bad, because trình duyệt mất kết nối khi đang gửi thì trang chỉ biết là "bị gián đoạn". Nút "Quay lại biểu mẫu" đưa về đúng khoá cũ, nhưng các ô trống lại.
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

- Thứ tự tra khoá và kiểm lệnh: `services/wallet-ledger`, và [0025](0025-transfer-rules-stage-1.md) điểm 7.
- Đọc ngày 2026-12-29, bản tài liệu đi kèm gói `next` 16.5.3: hướng dẫn lưu đệm khi không bật Cache Components (`caching-without-cache-components`), biểu mẫu (`forms`), Server Actions (`server-actions`).
