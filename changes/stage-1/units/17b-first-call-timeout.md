---
title: "Đơn vị 17b: lời gọi đầu tiên trên lát mới quá giờ"
---

## Unit

- Số và tên: 17b, lời gọi đầu tiên trên lát mới quá giờ.
- Task trong kế hoạch: không có; đơn vị thêm ngày 2026-12-29, giữa đơn vị 17a và Task 18, vì Task 19 (kịch bản đầu cuối, không tự thử lại) sẽ gặp lỗi này.
- Nhánh: `stage-1/17b-first-call-timeout`.
- Commit: xem danh sách commit của pull request.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/43>

## What changed and why

Đơn vị này tìm nguyên nhân. Chỉ tài liệu đổi, không dòng mã nào đổi.

**Nguyên nhân gồm hai phần, xảy ra cùng lúc:**

1. **Trong repo:** `api-gateway` và `wallet-ledger` báo sẵn sàng trước khi đường đi của yêu cầu đầu tiên được chuẩn bị. Khoá của Keycloak, client HTTP và bộ phân giải tên của cổng chỉ được nạp ở yêu cầu đầu tiên. Máy rảnh thì cả đường mất khoảng 0,5 đến 1,3 giây.
2. **Ngoài repo:** trong vài phút sau khi image mới được dựng, máy bận tới mức cùng việc đó mất hơn 5 giây, là giới hạn của `wallet-web`. Trong khoảng này Docker Desktop phân tích các image vừa dựng (tiến trình `docker-scout`). Đây là lời giải thích mạnh nhất, nhưng chưa được tách riêng: xem "Chưa chứng minh được".

**Chủ dự án cần xem trước:** bốn cách xử lý ở mục "Lựa chọn còn mở". Chưa cách nào được làm. Cách A đổi nghĩa của "sẵn sàng", nên cần một quyết định.

## Evidence

Mọi lần chạy ngày 2026-12-29, trên một máy. Bộ nhớ trống trước mỗi lần chạy trên lát mới đều đạt ngưỡng của đơn vị.

### Bật và tắt triệu chứng

Mỗi dòng là ba lần mở trang `/wallet` liền nhau sau khi đăng nhập, tính bằng mili giây.

| Lần chạy | Điều kiện | Lần 1 | Lần 2 | Lần 3 |
| --- | --- | --- | --- | --- |
| 1 | lát mới, image mới, gọi ngay khi `up` trả về | **5145, quá giờ** | 2973 | 144 |
| 2 | như lần 1, chờ 5 phút rồi mới gọi | 778 | 52 | 55 |
| 3 | lát mới, không dựng image, gọi ngay | 733 | 78 | 76 |
| 4 | như lần 1 | 2911 | 157 | 89 |
| 5 | như lần 1, cả bốn image mới | **5270, quá giờ** | **5141, quá giờ** | **5167, quá giờ** |
| 5, tiếp | cùng lát, việc phân tích đã xong, hai service Java khởi động lại | 1311 | 91 | 85 |
| 6 | lát đang chạy, dựng lại cả bốn image, gọi ngay | 4157 | 90 | 91 |
| 6, tiếp | cùng lát, việc phân tích đã xong, hai service Java khởi động lại | 811 | 80 | 73 |

Lần 6 bắt đầu với ngưỡng bộ nhớ thấp hơn năm lần trước. Ở lần này, bản ghi tiến trình có `docker-scout` trong suốt ba lần gọi đầu, và không còn nó trước ba lần gọi sau.

### Chỗ mất thời gian

`wallet-web` ghi, ở lần 1 và cả ba lần gọi của lần 5:

```text
gateway: UPSTREAM_TIMEOUT: GET /v1/wallets/me after 5002 ms
```

Đường đi của yêu cầu đầu tiên ở lần 1, theo log của cổng:

| Bước trong `api-gateway` | Mất |
| --- | --- |
| Nhận yêu cầu tới khi gửi lời gọi lấy khoá | 2,67 giây |
| Keycloak trả khoá | 0,07 giây |
| Kiểm token, chọn route | 0,4 giây |
| Nạp client HTTP | 0,9 giây |
| Chuẩn bị phân giải tên | 0,55 giây |

Cổng nối được tới `wallet-ledger` đúng lúc `wallet-web` bỏ cuộc, nên sổ cái chưa nhận yêu cầu. Vì vậy trước đây log của nó không có dòng nào. Lần gọi thứ hai qua cổng trong 0,1 giây, rồi `wallet-ledger` mất 2,65 giây cho phần chuẩn bị của chính nó. Keycloak, phân giải tên và PostgreSQL đều trả lời nhanh.

### Giả thuyết đã thử

Lát đang chạy, hai service Java vừa khởi động lại, đo lần gọi đầu:

| Giả thuyết | Thử | Kết quả | Kết luận |
| --- | --- | --- | --- |
| JVM vừa khởi động là đủ | máy rảnh | 535 ms | sai |
| CPU trong máy ảo của Docker bận | số vòng lặp bận gấp đôi số lõi | 952 ms | một mình nó không đủ |
| Ít bộ nhớ trống | một chương trình giữ bộ nhớ | 554 ms, so với 510 ms | một mình nó không đủ |
| Docker bận đọc image ra | hai vòng `docker save` | 583 ms | không thấy ảnh hưởng; tải có thể chưa đủ lâu |

### "Sẵn sàng" hôm nay nghĩa là gì

| Container | Điểm kiểm khoẻ kiểm gì | Chưa kiểm |
| --- | --- | --- |
| `api-gateway` | ứng dụng đã khởi động | khoá của Keycloak, đường tới service phía sau |
| `wallet-ledger` | ứng dụng đã khởi động, có cơ sở dữ liệu | khoá của Keycloak |
| `wallet-web`, `notification` | `/health/ready` của chính nó | thời gian của yêu cầu đầu tiên |

### Chưa chứng minh được

- Việc phân tích image chưa bao giờ được tắt riêng: nó là cài đặt của cả máy. Tác động khác của lần dựng (bộ nhớ bị đẩy ra đĩa, Docker còn bận) vẫn có thể góp phần.
- Lần 4 có image mới mà không quá giờ: khoảng bận làm lỗi dễ xảy ra, không làm nó chắc chắn xảy ra.
- Ở lần 5, bản ghi tiến trình dừng trước ba lần gọi. `docker-scout` được thấy trước và sau chúng.
- Phép thử tiếp theo: tắt mục cài đặt, chạy `up --all` hai lần trên lát mới với image mới, gọi ngay.

### Lựa chọn còn mở

| Cách | Được gì | Giá |
| --- | --- | --- |
| A. Hai service Java nạp khoá và client HTTP lúc khởi động, xong mới báo sẵn sàng | "Sẵn sàng" đúng nghĩa; yêu cầu đầu tiên không còn phần chuẩn bị | Keycloak thành điều kiện để khởi động hoặc để sẵn sàng; phải tránh biến nó thành một yêu cầu làm nóng |
| B. Chủ máy tắt việc phân tích image ngầm | Có thể bỏ được khoảng bận | Là cài đặt của cả máy; chưa thử |
| C. Chạy kịch bản đầu cuối khi việc phân tích đã xong | Không đổi mã | Thêm một bước cho người chạy; dễ quên |
| D. Mã không đổi thì không sinh image mới (jar và lớp `node_modules` lặp lại được) | Chạy lại không có gì để phân tích; mỗi lần dựng nhỏ đi | Sửa cách dựng của nhiều gói; không giúp khi mã đổi thật |

Tăng giới hạn, tự thử lại, chờ cố định và yêu cầu làm nóng không được xét, theo đề bài.

### Phần còn mở của đơn vị 17a: thay container đang chạy

Lần 6: một dòng của `api-gateway` được đổi khi lát đang chạy, rồi `up --all`. Thay đổi đó đã hoàn lại, không commit.

```text
$ bash scripts/slice.sh up --all        # thoát 0
slice.sh: removed 4 old images and 9 build cache records of wallet-platform
```

So mã trước và sau:

- **Image**: bốn image cũ, đều của dự án, đã mất, kể cả image mà bốn container bị thay đang chạy. Bốn image mới có mặt.
- **Bộ đệm build**: chín bản ghi mất, đều dựng trên `WORKDIR /opt/wallet-platform/<tên>`. Chín bản ghi mới.
- **Container**: bốn service được thay. Một container tạm `testcontainers-ryuk` của lần test ở dự án khác cũng không còn; loại này tự kết thúc khi lần test của nó xong, và `slice.sh` không có lệnh nào nhắm tới nó.
- **Volume và mạng**: không đổi.

Chỗ trống trên ổ hệ thống xuống dưới ngưỡng dừng sau khi `up` đã trả về, trong khoảng việc phân tích đang chạy; lát được tắt ngay khi thấy.

### Kiểm tra của repo

Hai lần thoát 1, mỗi lần một test khác quá giới hạn 5 giây của Vitest: `twoTenantKeycloakIssuesTokens` của `@wallet-platform/test-support`, rồi `apiErrorCodeIsShownInActiveLanguage_IT06` của `wallet-web`. Mỗi test đó đạt ở các lần khác; riêng test của `wallet-web` mất hơn 4 giây cả khi đạt, nên luôn sát giới hạn khi chạy cùng mọi kiểm tra khác. Đơn vị này không đổi mã nào; máy bận là lời giải thích có khả năng nhất, chưa được chứng minh. Không giới hạn nào được nới; mọi kiểm tra được chạy lại nguyên vẹn khi máy rảnh hơn:

```text
$ bash scripts/check.sh        # thoát 0
== all checks passed
```

Kết quả CI của commit cuối xem ở pull request #43.

## Docs touched

- `docs/how-to/run-the-slice.md`: mục "Khi trang đầu tiên báo quá giờ"; hai dòng lần chạy gần nhất.

## Self-check questions

1. Vì sao log của `wallet-ledger` không có dòng nào về yêu cầu đã quá giờ?
2. Điểm kiểm khoẻ `readiness` của `api-gateway` đạt nghĩa là gì, và không hứa điều gì?
3. Lần chạy 3 khác lần 1 ở đúng một điều. Điều gì, và nó loại được những giả thuyết nào?
4. Vì sao nạp khoá lúc khởi động có thể làm hệ thống kém bền hơn khi Keycloak hỏng?
5. "Hai việc xảy ra cùng lúc" khác "việc này gây ra việc kia" ở đâu, và phép thử nào còn thiếu ở đây?

## Owner result

Chưa có.

## Review hours

Chưa có.
