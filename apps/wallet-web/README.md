# wallet-web

Ứng dụng ví trên web, viết bằng Next.js. Người dùng đăng nhập qua Keycloak, xem số dư, chuyển tiền cho một ví khác cùng tenant và đọc thông báo, bằng tiếng Việt hoặc tiếng Anh.

Đây là môi trường thử nghiệm: không có tiền thật và không có dữ liệu cá nhân thật. Mọi trang ghi rõ điều đó.

## Đường dẫn

| Đường dẫn                          | Việc                                                                                             |
| ---------------------------------- | ------------------------------------------------------------------------------------------------ |
| `/`, `/en`                         | Trang chủ, tiếng Việt và tiếng Anh. Mọi trang đều có bản `/en/...`                               |
| `/wallet`                          | Số dư và số ví. `?transfer=<mã lệnh>` thêm câu báo của một lệnh vừa chuyển trong chính phiên này |
| `/transfer`                        | Biểu mẫu chuyển tiền                                                                             |
| `/notifications`                   | 20 thông báo mới nhất                                                                            |
| `/auth/login?returnTo=<đường dẫn>` | Chuyển trình duyệt tới trang đăng nhập của tenant                                                |
| `/auth/callback`                   | Keycloak trả trình duyệt về đúng địa chỉ này; `scripts/seed-identity.sh` đăng ký nó              |
| `/sign-in-failed?code=<mã lỗi>`    | Đăng nhập không xong, kèm lý do                                                                  |
| `/health/live`                     | 200 khi tiến trình chạy                                                                          |
| `/health/ready`                    | 200 khi đọc được file tenant; không thì 503                                                      |

Tenant chọn theo header `Host`. Tên máy lạ nhận trang 404, không có tenant mặc định.

## Mã nằm ở đâu

| Thư mục, file   | Việc                                                                                                                                     |
| --------------- | ---------------------------------------------------------------------------------------------------------------------------------------- |
| `src/proxy.ts`  | Chạy trước mọi yêu cầu: kiểm `Origin` khi không phải `GET` hay `HEAD`, tìm tenant, chọn ngôn ngữ. Không có `matcher`, và không được thêm |
| `src/app/`      | Trang, bố cục và Route Handler                                                                                                           |
| `src/auth/`     | Đăng nhập, phiên, đăng xuất. `getSession()` cho biết ai đang đăng nhập                                                                   |
| `src/api/`      | `callApi()` gọi `apiFetch` rồi kiểm câu trả lời; `errorText()` đổi mã lỗi thành câu chữ. `generated/` là kiểu sinh từ hợp đồng           |
| `src/ui/`       | Thành phần dùng ở nhiều trang                                                                                                            |
| `src/gateway/`  | `apiFetch()` gọi cổng API thay cho người dùng                                                                                            |
| `src/security/` | `assertSameOrigin()`                                                                                                                     |
| `src/i18n/`     | Ngôn ngữ theo đường dẫn, và câu chữ ở `messages/vi.json`, `messages/en.json`                                                             |
| `src/tenant/`   | Đọc file tenant                                                                                                                          |

Câu chữ của mã lỗi đến từ `@wallet-platform/platform-support`, không ghi trong `messages/`.

Kiểu của API sinh từ `contracts/openapi/` vào `src/api/generated/`, git bỏ qua. Nx tự sinh trước khi build, kiểm hay test. Chạy tay (sau khi sửa hợp đồng, hoặc khi editor báo thiếu file): `mise exec -- pnpm --filter wallet-web run generate`. Công cụ: [0037](../../docs/architecture/09-decisions/0037-typescript-types-from-openapi.md).

## Chuyển tiền

Khoá chống trùng sinh khi mở biểu mẫu và ở nguyên trong biểu mẫu đó, nên gửi lại bao nhiêu lần tiền cũng chỉ đi một lần. Hết giờ hoặc mất kết nối thì trang nói rằng chưa rõ kết quả, không nói là thất bại. Bảng đầy đủ các trường hợp: [0036](../../docs/architecture/09-decisions/0036-transfer-form-and-unknown-outcomes.md).

Một khi đã chưa rõ, trang giữ lời cảnh báo cho tới khi lệnh thành công hoặc sổ cái báo khoá đã dùng. Một lần gửi sau bị từ chối không chứng minh rằng lần trước chưa đi. Câu trả lời trước quyết định điều này, không phải ô ẩn của biểu mẫu.

Tải lại trang hoặc đổi ngôn ngữ thì mở một biểu mẫu mới, với khoá mới. Sau khi đổi ngôn ngữ, nút quay lại của trình duyệt đưa về biểu mẫu cũ với khoá cũ. Nó chỉ mang theo nội dung và cảnh báo khi trang chưa nhận được câu trả lời chắc chắn (`sent-forms.ts`).

## Khi viết thêm trang

- **Đọc dữ liệu bằng `callApi(path, isExpected)`.** Kiểu sinh ra chỉ có lúc biên dịch, nên `isExpected` phải tự kiểm những gì trang sẽ dùng. Câu trả lời không đọc được thành lỗi chung.
- **Hiện lỗi bằng `errorText(code, locale)`**, không hiện `title`, `detail` hay mã thô. Mã lạ, hoặc thân không theo khuôn dạng lỗi, ra câu của `INTERNAL_ERROR`.
- **Số tiền viết bằng `formatMoney`.**
- **Dẫn giữa các trang có dữ liệu của người dùng bằng thẻ `<a>`.** `Link` có thể hiện lại số dư cũ từ bộ nhớ trình duyệt.
- **`apiFetch(path, init)` là đường duy nhất tới API**, và `callApi` dùng nó. Nó tự thêm tenant, token và ngôn ngữ, và làm mới token. Lỗi trên đường đi cũng là một câu trả lời có `code`, như lỗi của API: `UPSTREAM_TIMEOUT`, `UPSTREAM_UNAVAILABLE`, `DEPENDENCY_TIMEOUT`.
- **Đừng bắt lỗi quanh `apiFetch`.** Không có phiên thì nó gọi `redirect()` của Next.js, và hàm này hoạt động bằng cách ném lỗi.
- **Không dùng `fetch` để gọi cổng:** `fetch` của Node bỏ qua header `Host`.
- **Không `GET` nào được đổi trạng thái:** cookie phiên đi kèm khi một site khác dẫn trình duyệt tới đây. Chỉ có hai ngoại lệ, là hai bước đăng nhập: `/auth/login` ghi cookie của lần đăng nhập, `/auth/callback` mở phiên. `state` canh bước mở phiên: chỉ nhận câu trả lời cho lần đăng nhập mà chính trình duyệt đó đã bắt đầu.
- **Server Action hoặc Route Handler nào đổi trạng thái thì gọi `assertSameOrigin()` ở dòng đầu**, dù `proxy.ts` đã kiểm mọi yêu cầu không phải `GET` hay `HEAD`. Hai bước đăng nhập là `GET` nên không gọi nó; `state` canh như nêu ở trên.
- **Route Handler nằm ngoài `src/app/[locale]/`** không có ngôn ngữ đang chọn; ở đó `apiFetch` dùng tiếng Việt.
- **Dẫn tới `/auth/login` bằng thẻ `<a>`, không bằng `Link`:** `Link` tải trước địa chỉ đó và bắt đầu một lần đăng nhập.

## Phiên

Trình duyệt chỉ giữ một cookie đã mã hoá, trong đó là tên của phiên. Token nằm trong bộ nhớ của tiến trình. Vì vậy khởi động lại là mọi phiên kết thúc, và ứng dụng chạy một bản sao. Lý do và cách đổi: [0034](../../docs/architecture/09-decisions/0034-wallet-web-auth-and-i18n-libraries.md).

Mỗi trình duyệt giữ được năm lần đăng nhập đang mở, ví dụ trong năm thẻ (tab). Mở thêm thì lần cũ nhất phải bắt đầu lại.

Đăng xuất kết thúc phiên ở đây trước, rồi server thu hồi refresh token để Keycloak kết thúc phiên của nó. Keycloak không trả lời thì trang chủ báo rằng lần đăng nhập tới có thể không hỏi mật khẩu.

### Khi Keycloak vừa khởi động

`WALLET_WEB_IDENTITY_TIMEOUT_MS` tính chung cho **mọi** lời gọi tới Keycloak của một lần đăng nhập: đổi mã lấy token, và tải khoá nếu chưa có. Keycloak vừa khởi động có thể trả lời chậm hơn thế. Khi đó người dùng điền đúng mật khẩu mà vẫn thấy trang "Chưa đăng nhập được" với lời báo rằng hệ thống trả lời quá chậm (`DEPENDENCY_TIMEOUT`). Bấm "Đăng nhập lại" là xong, thường không phải điền lại mật khẩu, vì Keycloak đã có phiên.

## Log

Ứng dụng tự ghi các dòng sau. Không dòng nào có token, cookie, nội dung yêu cầu hay tên máy mà trình duyệt gửi lên.

| Dòng                                                                                    | Khi nào                                                                        |
| --------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------ |
| `gateway: UPSTREAM_TIMEOUT: <phương thức> <đường dẫn> after <n> ms`                     | Hết `WALLET_WEB_GATEWAY_TIMEOUT_MS` mà chưa nhận xong câu trả lời của cổng API |
| `gateway: UPSTREAM_UNAVAILABLE (<mã của Node>): <phương thức> <đường dẫn> after <n> ms` | Không nối được tới cổng, hoặc mất kết nối giữa chừng                           |
| `Keycloak: <mã lỗi>`                                                                    | Đăng nhập, làm mới token hoặc đăng xuất không xong                             |
| thông báo lỗi về cấu hình hoặc file tenant                                              | Không khởi động được, hoặc `/health/ready` trả 503                             |

Đường dẫn được ghi không kèm phần sau dấu `?`. Người dùng thấy "Dịch vụ không phản hồi kịp" mà log không có dòng `gateway:` nào thì chính cổng API đã trả 504: chậm ở phía sau cổng.

## Biến cấu hình

Thiếu hoặc sai một biến thì ứng dụng không khởi động, và nêu tên biến.

| Biến môi trường                  | Bắt buộc                  | Nội dung                                                                                                                                |
| -------------------------------- | ------------------------- | --------------------------------------------------------------------------------------------------------------------------------------- |
| `WALLET_WEB_GATEWAY_URL`         | có                        | Địa chỉ nội bộ của cổng API                                                                                                             |
| `WALLETPLATFORM_TENANTS_FILE`    | có                        | File tenant, theo `deploy/tenants/tenants.schema.json`. File hỏng thì ứng dụng chạy nhưng không sẵn sàng                                |
| `WALLET_WEB_PUBLIC_SCHEME`       | có                        | `http` hoặc `https`: phần đầu của địa chỉ mà trình duyệt dùng                                                                           |
| `WALLET_WEB_PUBLIC_PORT`         | không                     | Cổng mà trình duyệt dùng. Trống là cổng mặc định của scheme                                                                             |
| `WALLET_WEB_CLIENT_SECRET`       | có                        | Bí mật của client OIDC, cùng giá trị cho mọi tenant                                                                                     |
| `WALLET_WEB_SESSION_SECRET`      | có                        | Khoá mã hoá cookie, ít nhất 32 ký tự. Đổi khoá thì mọi người phải đăng nhập lại                                                         |
| `WALLET_WEB_GATEWAY_TIMEOUT_MS`  | không, mặc định `5000`    | Giới hạn của một lời gọi tới cổng                                                                                                       |
| `WALLET_WEB_IDENTITY_TIMEOUT_MS` | không, mặc định `2000`    | Giới hạn chung cho mọi lời gọi tới Keycloak của một lần đăng nhập, làm mới token hoặc đăng xuất                                         |
| `WALLET_WEB_SIGN_IN_TIMEOUT_MS`  | không, mặc định `1800000` | Thời gian từ lúc bấm đăng nhập tới lúc điền xong. Bằng `accessCodeLifespanLogin` của realm; realm không đặt thì Keycloak dùng 1800 giây |

## Chạy trong lát

```bash
bash scripts/slice.sh up --all
```

Rồi mở `http://alpha.localhost:<WALLET_WEB_PORT>`. Số cổng ở `deploy/versions.env`.

## Chạy test

Không cần Docker. `test/wallet-web.test.ts` chạy bản build thật, với Keycloak và cổng API giả:

```bash
bash scripts/nx-maven.sh test wallet-web
mise exec -- pnpm nx coverage-check wallet-web --excludeTaskDependencies
```

Lệnh thứ hai so độ phủ của lần chạy test gần nhất với ngưỡng ([0028](../../docs/architecture/09-decisions/0028-test-coverage-gate.md)).

Next.js gửi thống kê sử dụng mỗi lần build. Các script của repo và image đặt `NEXT_TELEMETRY_DISABLED=1` để tắt; gọi `next` hay `pnpm nx build wallet-web` bằng tay thì tự đặt biến này.
