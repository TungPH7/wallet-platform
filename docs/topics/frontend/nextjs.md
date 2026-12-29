---
title: "Next.js"
type: topic
group: frontend
also_in: []
tier: thin
level: reference
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Micro frontend: React.js, Next.js, Vue, Angular"
---

## Câu hỏi tự kiểm

1. Trình duyệt giữ gì sau khi đăng nhập? Vì sao chép cookie đó sau khi người dùng đăng xuất không dùng được?
2. Vì sao một trang của Next.js không tự lưu được token mới vào cookie? Dự án tránh chuyện đó bằng cách nào?
3. Next.js đã so `Origin` cho Server Action. Vì sao `proxy.ts` vẫn so lại?
4. `fetch` nhận header `Host` mà không báo lỗi. Vì sao cổng API vẫn thấy sai tên máy?
5. Vì sao `/auth/login` phải là thẻ `<a>`, không phải `Link`?
6. Đăng xuất có thể đưa trình duyệt tới Keycloak, hoặc để server gọi Keycloak. Mỗi cách lộ gì và mất gì?
7. Kho phiên được gắn vào `globalThis`. Đặt nó làm biến của module thì hỏng ở đâu?
8. Người dùng bấm "Chuyển tiền" và mạng đứt. Trang phải nói gì, và vì sao gửi lại cùng biểu mẫu không mất tiền lần hai?
9. Trang số dư của người này có thể hiện ra cho người khác không? Chỉ ra từng lớp đệm và lý do nó không giữ trang.

## Next.js ở dự án này

Next.js là framework dựng trên React, có cả phần chạy ở server. Ứng dụng ví `apps/wallet-web` dùng App Router: mỗi thư mục trong `src/app/` là một phần của địa chỉ.

| Thứ | Ở đâu | Chạy khi |
| --- | --- | --- |
| Proxy (trước bản 16 tên là middleware) | [proxy.ts](../../../apps/wallet-web/src/proxy.ts) | Trước mọi yêu cầu |
| Bố cục và trang | [layout.tsx](../../../apps/wallet-web/src/app/[locale]/layout.tsx), [page.tsx](../../../apps/wallet-web/src/app/[locale]/page.tsx) | Dựng HTML ở server cho từng yêu cầu |
| Route Handler | [login](../../../apps/wallet-web/src/app/auth/login/route.ts), [callback](../../../apps/wallet-web/src/app/auth/callback/route.ts), hai điểm kiểm khoẻ | Trả thẳng một `Response` |
| Server Action | [logout.ts](../../../apps/wallet-web/src/auth/logout.ts), [actions.ts](../../../apps/wallet-web/src/app/[locale]/transfer/actions.ts) | Khi biểu mẫu được gửi |
| Client Component | [language-switch.tsx](../../../apps/wallet-web/src/ui/language-switch.tsx), [transfer-form.tsx](../../../apps/wallet-web/src/app/[locale]/transfer/transfer-form.tsx) | Ở server lúc dựng HTML, rồi ở trình duyệt |
| Khởi động | [instrumentation.ts](../../../apps/wallet-web/src/instrumentation.ts) | Một lần, trước khi nhận yêu cầu |

Component mặc định chạy ở server. Chỉ file có `'use client'` mới gửi mã tới trình duyệt, nên token và bí mật chỉ được đọc ở phần server. Gói `server-only` làm bản build hỏng khi một file như vậy lọt sang phía trình duyệt.

## Đăng nhập và đăng xuất

```mermaid
sequenceDiagram
    participant B as Trình duyệt
    participant W as Ứng dụng ví (server)
    participant K as Keycloak
    B->>W: GET /auth/login
    W-->>B: 303 tới issuer, kèm cookie của lần đăng nhập
    B->>K: Đăng nhập
    K-->>B: Về /auth/callback với code
    B->>W: GET /auth/callback
    W->>K: Đổi code lấy token, qua địa chỉ nội bộ
    W-->>B: 303 về trang cũ, kèm cookie phiên
    B->>W: Gửi biểu mẫu đăng xuất
    W->>K: Thu hồi refresh token, qua địa chỉ nội bộ
    W-->>B: Về trang chủ
```

Token ở lại server; cookie chỉ mang tên phiên. Lý do chọn, cùng tiền tố và `SameSite` của cookie: [0034](../../architecture/09-decisions/0034-wallet-web-auth-and-i18n-libraries.md).

Server tự kết thúc phiên ở Keycloak. Đưa trình duyệt tới trang đăng xuất của Keycloak thì phải kèm ID token trong địa chỉ. Keycloak không trả lời thì người dùng vẫn đăng xuất khỏi ứng dụng, và trang chủ nói rõ phần chưa làm được.

## Biểu mẫu và lưu đệm

`useActionState` gửi biểu mẫu tới Server Action và nhận lại trạng thái để hiện: lỗi từng ô, câu báo, và những gì người dùng đã nhập. React xoá các ô sau mỗi lần gửi, nên action phải trả lại giá trị cũ. Với một biểu mẫu dựng sẵn ở server, trình duyệt gửi được cả khi chưa có JavaScript.

Biểu mẫu chuyển tiền giữ một khoá chống trùng từ lúc mở; cách xử lý từng kết quả ở [0036](../../architecture/09-decisions/0036-transfer-form-and-unknown-outcomes.md).

Trang nào đọc `headers()` hoặc cookie thì Next.js dựng cho từng yêu cầu và gửi `Cache-Control: no-store`. Lớp đệm còn lại là bộ nhớ của trình duyệt khi dùng `Link`, nên các trang có số dư dẫn tới nhau bằng thẻ `<a>`.

## Những chỗ dễ sai

- **Trang không ghi được cookie.** Chỉ Server Action, Route Handler và proxy ghi được. Làm mới token xảy ra cả khi dựng trang, nên token không thể nằm trong cookie.
- **Trang, Server Action và Route Handler được đóng gói riêng.** Một biến của module có thể tồn tại nhiều bản trong cùng tiến trình.
- **Server Action là một yêu cầu POST tới chính trang đó.** Ai cũng gửi được, và gửi tới địa chỉ nào cũng được, kể cả địa chỉ của file, nên action phải tự kiểm quyền và `Origin`, còn `proxy.ts` không có `matcher`. Next.js cũng so `Origin`, nhưng trả 500 và cho qua yêu cầu không có header này.
- **`redirect()` trong Server Action khiến Next.js tự tải trang đích**, và lời gọi đó mất `Host`. Ứng dụng chọn tenant theo `Host` nên phải xử lý riêng trường hợp này.
- **`redirect()` và `notFound()` hoạt động bằng cách ném lỗi.** `try/catch` bao quanh sẽ nuốt mất chúng.
- **`fetch` của Node bỏ qua `Host`** mà không báo. `apiFetch` dùng `node:http`.
- **Mất kết nối giữa trình duyệt và ứng dụng làm Server Action ném lỗi ở trình duyệt**, không trả về trạng thái. `error.tsx` của trang chuyển tiền bắt nó, và nói rằng chưa rõ kết quả.
- **Trang 404 do `notFound()` tạo ra** được gửi dưới dạng dữ liệu để trình duyệt dựng. Mã trạng thái đúng là 404, nhưng tìm chữ bằng `curl` thì chỉ thấy trong phần dữ liệu.

## Nguồn

Đọc ngày 2026-12-29:

- Proxy: <https://nextjs.org/docs/app/api-reference/file-conventions/proxy>.
- Server Action: <https://nextjs.org/docs/app/guides/server-actions>, <https://nextjs.org/docs/app/guides/data-security>.
- Biểu mẫu và lưu đệm: <https://nextjs.org/docs/app/guides/forms>, <https://nextjs.org/docs/app/guides/caching-without-cache-components> (đọc bản đi kèm gói `next` 16.5.3).
- Trang không tìm thấy: <https://nextjs.org/docs/app/api-reference/file-conventions/not-found>.
- Khởi động: <https://nextjs.org/docs/app/guides/instrumentation>.
- Việc trả 500 và cho qua khi thiếu `Origin`, việc `fetch` bỏ qua `Host`: đọc mã và chạy thử, ghi ở 0034.
