---
title: "Thông báo"
---

Thông báo: đẩy qua trình duyệt, email, hộp thư trong ứng dụng. Đây là năng lực số 10 trong danh sách năng lực nghiệp vụ của thiết kế tổng (mục 5.2). Service phụ trách: `notification`. Tính năng được xây từ chặng 1.

## Đã xây

Khi một lệnh chuyển tiền hoàn tất, service [notification](../../../services/notification/README.md) nghe sự kiện và lưu một thông báo cho người nhận. Người nhận đọc thông báo của mình, mới nhất trước, qua `GET /v1/notifications`, và trên trang `/notifications` của [ứng dụng ví](../../../apps/wallet-web/README.md). Trang hiện 20 thông báo mới nhất, câu chữ theo ngôn ngữ đang chọn.

## Tiêu chí hoàn thành

Tiêu chí hoàn thành được viết khi chặng 1 bắt đầu.
