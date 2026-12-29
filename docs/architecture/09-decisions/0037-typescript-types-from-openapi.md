---
title: "0037. Kiểu TypeScript từ OpenAPI: @hey-api/openapi-ts, chỉ sinh kiểu"
status: proposed
date: 2026-12-29
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm Task 17 của chặng 1 (`changes/stage-1/plan.md`); chủ dự án chấp nhận hoặc bác.

## Context and Problem Statement

Ứng dụng ví gọi hai API có hợp đồng trong `contracts/openapi/`. Viết tay kiểu của yêu cầu và câu trả lời thì chúng lệch dần với hợp đồng. Cần một công cụ sinh kiểu từ hai file đó lúc build.

## Decision Drivers

1. Chạy được với phiên bản TypeScript của workspace.
2. Chỉ sinh kiểu. Ứng dụng đã có `apiFetch`, và một client dùng `fetch` không đặt được `Host` ([0034](0034-wallet-web-auth-and-i18n-libraries.md)).
3. Ít phụ thuộc.

## Considered Options

- `@hey-api/openapi-ts` 0.99.0
- `openapi-typescript` 7.13.0
- `orval` 8.57.0

## Decision Outcome

Chọn `@hey-api/openapi-ts` với một plugin duy nhất, `@hey-api/typescript`. Nó khai hỗ trợ TypeScript 6, và chỉ ghi ra kiểu.

- Script `generate` của `apps/wallet-web` ghi vào `src/api/generated/`, git bỏ qua. Phiên bản khoá đúng một số trong `package.json`, vì công cụ còn ở dạng 0.x.
- Target Nx `generate` khai hai file hợp đồng là đầu vào; `lint`, `typecheck`, `test` và `build` phụ thuộc nó. `slice.sh` dựng ứng dụng không qua Nx, nên tự gọi `generate` trước.
- **Kiểu sinh không kiểm gì lúc chạy.** `src/api/answers.ts` kiểm câu trả lời thật, và từ chối số tiền không phải số nguyên an toàn. `int64` được sinh thành `number`; hợp đồng đã giới hạn số tiền ở `9007199254740991`.

### Consequences

- Good, because đổi hợp đồng theo cách không tương thích thì `typecheck` của ứng dụng hỏng.
- Bad, because `answers.ts` viết tay: thêm một trường bắt buộc vào hợp đồng thì phải tự thêm phép kiểm.
- Bad, because công cụ ở bản 0.x, mỗi lần nâng cấp phải xem lại file sinh.

### Confirmation

Xoá `src/api/generated/`, chạy `typecheck` với `NX_SKIP_NX_CACHE=true`: đạt. Kết quả ở `changes/stage-1/units/17-wallet-web-features.md`.

## Pros and Cons of the Options

### `openapi-typescript`

- Good, because chỉ sinh kiểu, không cần cấu hình.
- Bad, because khai `typescript` `^5.x` là phụ thuộc ngang hàng, không gồm bản 6 mà workspace dùng.

### `orval`

- Good, because sinh được cả client, dữ liệu giả và phép kiểm lúc chạy.
- Bad, because phần lớn các khả năng đó không dùng tới, và kéo theo nhiều gói.

## More Information

Đọc ngày 2026-12-29: <https://heyapi.dev/openapi-ts/configuration>, <https://heyapi.dev/openapi-ts/plugins/typescript>, <https://openapi-ts.dev/cli>; phiên bản và phụ thuộc ngang hàng lấy từ npm. Kiểu sinh cho `int64`: xem file sinh ra.
