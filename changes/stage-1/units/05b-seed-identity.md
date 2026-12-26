---
title: "Đơn vị 05b: nạp người dùng mẫu và bí mật vào Keycloak"
---

## Unit

- Số và tên: 05b, nạp người dùng mẫu và bí mật vào Keycloak.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 5b.
- Nhánh: `stage-1/05b-seed-identity`, tạo từ `main` ở commit `2792937` (merge của pull request #23).
- Commit:
  - `feat: seed sample users and client secret into keycloak`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 05b`: liên kết pull request.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/24>. Kết quả CI của commit cuối xem ở pull request #24.

## What changed and why

`slice.sh up` nay kết thúc bằng một Keycloak dùng được: hai người dùng mẫu `an`, `binh` có mật khẩu, và client `wallet-web` có bí mật cùng địa chỉ quay lại. Trước đó realm trống, nên không ai đăng nhập được. Việc này nằm trong script riêng, `scripts/seed-identity.sh`, để k3d (Task 24) và AWS (Task 28) dùng lại.

`ensure_secrets` sinh thêm `WALLET_WEB_CLIENT_SECRET` và một mật khẩu cho mỗi người dùng mẫu. Nó cũng đặt quyền 600 cho file bí mật có sẵn, việc còn lại từ vòng soát của Task 4.

Giải thích: [Keycloak](../../../docs/topics/identity-security/keycloak.md). Cách dùng: [Chạy lát trên máy](../../../docs/how-to/run-the-slice.md).

### Chủ dự án nên xem trước

1. **Địa chỉ quay lại sau đăng nhập là `<gốc công khai>/*`.** Đường dẫn chính xác do thư viện đăng nhập của Task 16a quyết. Task đó nên thu hẹp dấu `*` thành đúng đường dẫn. Sau đăng xuất thì chỉ nhận đúng trang chủ.
2. **Đổi mật khẩu trong file bí mật không đổi mật khẩu trong Keycloak.** Script chỉ đặt mật khẩu cho người chưa có. Đây là cách các mật khẩu khác của lát đã hoạt động.
3. **Trang form_post nay mở được ở loopback**, xem mục [Trang form_post](#trang-form_post-trên-lát-đã-nạp).

### Quyết định của phiên điều phối

**Đường dẫn của Keycloak Admin API được ghép từ từng đoạn.** Quyết ngày 2026-12-26; chủ dự án có thể đổi.

- *Việc xảy ra:* bản nháp của test có đường dẫn tài nguyên người dùng viết liền sau một chỗ giữ. Luật `unix-home-path` của `check-public-safety.sh` bắt dòng đó.
- *Quyết định:* test chỉ tới tài nguyên người dùng qua `adminPath(...)` của `deploy/test/admin-api.ts`; script qua `realm_url`. Kiểm tra an toàn công khai, tự kiểm của nó và luật giữ nguyên.
- *Lý do:* dòng bị bắt không phải đường dẫn thư mục người dùng, nên mục đích của luật không bị chạm tới. Trang [0026](../../../docs/architecture/09-decisions/0026-public-safety-check.md) đã định cách xử lý: không danh sách cho qua, không đánh dấu trên dòng, và không viết nguyên văn chuỗi như vậy khi chưa có chính sách cho qua.
- *Phương án bị bác:* bỏ qua dấu gạch chéo đứng ngay sau `}`. Nó để lọt một đường dẫn thư mục người dùng thật viết sau dấu ngoặc đóng, thứ luật đang bắt được.
- *Cái giá nếu sai:* cách viết các lời gọi này bị một luật về chữ ràng buộc. File sau này viết liền đường dẫn như vậy sẽ lại hỏng kiểm tra, và người viết phải dùng hàm ghép.

**Mang sang các task gọi Admin API (16a, 19, 24, 28):** tới một tài nguyên người dùng thì dùng `adminPath` (TypeScript) hoặc `realm_url` (shell), không viết liền đường dẫn.

### Lựa chọn khi làm

- **Người dùng tạo bằng nhập từng phần.** Lời gọi tạo người dùng bỏ qua `id` gửi lên, nhập từng phần thì giữ. File nhập không có mật khẩu, nằm trong thư mục tạm dưới `deploy/.secrets/` (git bỏ qua) và bị xoá khi script kết thúc.
- **Người dùng đã có thì không nhập lại.** Script tìm theo tên trước, rồi nhập người còn thiếu với `ifResourceExists: FAIL`. `SKIP` che việc `id` khác; `OVERWRITE` xoá người dùng cùng mật khẩu và phiên. Người cùng tên mà khác `id` thì script dừng.
- **Bí mật đi vào `curl` qua đầu vào chuẩn,** vì tham số dòng lệnh hiện trong danh sách tiến trình.
- **Mọi biến bí mật được kiểm trước lời gọi đầu tiên.** Thiếu thì dừng và nêu tên, chưa đổi gì.
- **`yq` đọc cả YAML lẫn JSON,** nên không cần thêm `jq`.
- **`slice.test.sh` thay `seed-identity.sh` và `mise` bằng bản giả.** Nó kiểm lời gọi Docker, còn `seed-identity.sh` không gọi Docker. Test nay cũng kiểm `up` gọi script nạp đúng một lần với đúng file bí mật.

### Test thêm ngoài kế hoạch

- `adminPathEncodesEachSegment`, `adminPathKeepsASegmentInItsPlace`: đoạn được mã hoá, và đoạn chứa `/`, `.` hay `..` không thoát khỏi vị trí của nó.
- `firstRunSucceedsAndPrintsNoSecret`.
- `disabledClientsStayDisabled`: việc nạp không bật lại ba client đã tắt.
- `userWithAnotherIdStopsTheScript`.
- `secrets.test.sh`: mật khẩu của người dùng mẫu, hai người dùng trùng tên biến, thiếu file dữ liệu mẫu, quyền của file có sẵn.

## Evidence

Ngày chạy và ngày tra: 2026-12-26. Windows, Git Bash, trừ khi ghi khác.

### Tra tài liệu (Step 1)

Keycloak đọc ở nhãn `26.8.4` (commit `25276df`), phiên bản đang ghim. Liên kết cố định của các file mã nguồn ở [trang Keycloak](../../../docs/topics/identity-security/keycloak.md), mục Nguồn.

| Câu hỏi | Trả lời | Nguồn |
| --- | --- | --- |
| Tạo người dùng có nhận `id` không | Không: `createUser` không đọc `id` | `UsersResource.java`; tài liệu đã đọc không nói |
| Nhập từng phần có giữ `id` không | Có: chỉ sinh `id` khi thiếu | `UsersPartialImport.java`; test `sampleUsersComeFromSampleDataFile_IT01` |
| Người dùng đã có khi nhập lại | `FAIL`, `SKIP`, `OVERWRITE` | Server Administration Guide, "Admin CLI"; `AbstractPartialImport.java` |
| Đặt mật khẩu | `PUT` tới `reset-password` với `type`, `value`, `temporary` | như trên, và `UserResource.java` |
| Đổi bí mật của client | cập nhật client với `secret` | như trên, "Updating the current secret for a specific client" |
| Địa chỉ quay lại | `redirectUris`, dấu `*` chỉ ở cuối; sau đăng xuất là thuộc tính `post.logout.redirect.uris`, trống thì dùng `redirectUris` | "Basic settings"; `RedirectUtils.java`, `OIDCAdvancedConfigWrapper.java`, `OIDCConfigAttributes.java` |
| Token quản trị sống bao lâu | 60 giây ở realm `master` | `ApplianceBootstrap.java` |
| Công cụ đọc YAML | `yq` có trong registry của mise (`aqua:mikefarah/yq`) | `mise registry`; <https://github.com/mikefarah/yq> |
| `curl` đọc thiết lập từ đầu vào chuẩn | `--config -` | `curl --manual` |

### An toàn công khai (Step 2)

```text
$ bash scripts/check-public-safety.sh        (bản nháp đầu tiên, đã git add)
deploy/test/seed-identity.test.ts: unix-home-path
public-safety: 1 violation(s)
$ bash scripts/check-public-safety.sh        (sau khi ghép đường dẫn từ từng đoạn)
public-safety: no violations
```

### Test hỏng trước, rồi đạt (Step 3)

Khi chưa có `seed-identity.sh`: `Tests 7 failed | 1 passed (8)`, lỗi `bash: scripts/seed-identity.sh: No such file or directory`. `disabledClientsStayDisabled` đạt ngay, vì nó giữ một điều đã đúng. `adminPath`: `Tests 2 failed (2)`, `adminPath is not a function`.

Lần chạy đầu với script có một test hỏng: nó đoán mã trạng thái 401 cho mật khẩu sai, còn Keycloak trả 400. Test nay kiểm lỗi `invalid_grant` với mô tả `Invalid user credentials`, chặt hơn một mã trạng thái. Sau đó:

```text
 ✓ test/admin-api.test.ts > adminPathEncodesEachSegment
 ✓ test/admin-api.test.ts > adminPathKeepsASegmentInItsPlace
 ✓ test/seed-identity.test.ts > firstRunSucceedsAndPrintsNoSecret
 ✓ test/seed-identity.test.ts > realmsIsolateUsersWithTheSameEmail
 ✓ test/seed-identity.test.ts > sampleUsersComeFromSampleDataFile_IT01
 ✓ test/seed-identity.test.ts > seedIdentityIsIdempotent
 ✓ test/seed-identity.test.ts > clientSecretAndRedirectComeFromInputs
 ✓ test/seed-identity.test.ts > disabledClientsStayDisabled
 ✓ test/seed-identity.test.ts > missingSecretStopsTheScript
 ✓ test/seed-identity.test.ts > userWithAnotherIdStopsTheScript
      Tests  10 passed (10)
```

Cài thử một lỗi, cho script luôn đặt lại mật khẩu: `seedIdentityIsIdempotent` hỏng vì thời điểm ghi mật khẩu đổi. Đã hoàn nguyên.

### Proof IT-01

Phạm vi: người dùng đến từ dữ liệu mẫu và token mang đúng danh tính. Phần sổ cái và giao diện thuộc các task sau.

`sampleUsersComeFromSampleDataFile_IT01` đạt: `iss` bằng `issuer` của `alpha` trong file tenant, `sub` bằng `id` của `an` trong file dữ liệu mẫu, `aud` chứa `wallet-api`.

Kết quả: đạt

### Quyền của file bí mật

Git Bash trên NTFS không giữ quyền file nên phần này in `SKIP` ở đó. Đã chạy `secrets.test.sh` trên Linux, trong một container tạm từ image PostgreSQL đang ghim, với `yq` bản Linux cùng phiên bản và một script thế chỗ `mise`:

```text
(trước khi sửa)
FAIL permissions, complete 0644 file: only the owner can read it afterwards
(sau khi sửa: 55 PASS, không FAIL, không SKIP)
PASS permissions, complete 0644 file: succeeds
PASS permissions, complete 0644 file: only the owner can read it afterwards
PASS permissions, complete 0644 file: the content stays
```

### Trên lát (Step 5)

```text
$ bash scripts/slice.sh up; echo exit=$?        (dữ liệu trống)
secrets: generated WALLET_WEB_CLIENT_SECRET in deploy/compose/.env.local
secrets: generated SAMPLE_PASSWORD_ALPHA_AN in deploy/compose/.env.local
secrets: generated SAMPLE_PASSWORD_ALPHA_BINH in deploy/compose/.env.local
seed-identity: alpha: created user an
seed-identity: alpha: set the password of an
seed-identity: alpha: created user binh
seed-identity: alpha: set the password of binh
seed-identity: alpha: set the secret and the return addresses of wallet-web under http://alpha.localhost:13000/
seed-identity: ready: alpha. The values are in deploy/compose/.env.local under these names: (bốn tên)
exit=0
$ bash scripts/slice.sh up; echo exit=$?        (lần hai)
seed-identity: ready: alpha. The values are in deploy/compose/.env.local under these names: (bốn tên)
exit=0
```

Xoá mật khẩu của `binh` qua Admin API, như khi một lần chạy bị ngắt giữa chừng, rồi chạy lại script: nó chỉ in `set the password of binh`.

Đăng nhập trọn vẹn qua `wallet-web`, bằng một script HTTP: trang đăng nhập, gửi tên và mật khẩu của `an`, chuyển hướng về `http://alpha.localhost:13000/callback` kèm mã, đổi mã lấy token bằng bí mật của client và PKCE. Token có `sub` đúng `id` của `an` và `name` là `Nguyễn An`. Đăng xuất về `http://alpha.localhost:13000/` được nhận; về `/other` thì trả 400. Đây là việc đơn vị 05a ghi là chưa chạy được.

Bộ nhớ của lát: Keycloak 647 MiB, MongoDB 394 MiB, Kafka 343 MiB, PostgreSQL 90 MiB, tổng khoảng 1.474 MiB; đạt ngân sách 8 GB. Task không thêm container hay image nào.

### Trang form_post trên lát đã nạp

Từ khi `wallet-web` có địa chỉ quay lại, trang viết cứng của Keycloak mở được qua client này ở loopback. Đã thử trên lát, và điều `keycloak.md` nói là đúng; câu văn chuyển từ dự báo sang hiện tại.

| Yêu cầu | Trả về |
| --- | --- |
| `response_mode=form_post`, `form_post.jwt`, `prompt=none`; `GET` và `POST` | 200, trang form_post, không có dòng thông báo |
| cùng chế độ trong `request`: không ký, ký HS256, mã hoá; `GET` và `POST` | như trên |
| `form_post` không `prompt` | trang đăng nhập có dòng thông báo; đăng nhập xong thì là trang form_post |
| `client_data`, đã đăng nhập: `authenticate`, `required-action`, `registration`, `reset-credentials` (chỉ thử `GET`) | 200, trang form_post |
| `client_data`, chưa đăng nhập: `authenticate` | 400, có dòng thông báo |
| `form_post` qua sáu client còn lại của `alpha` | 400 hoặc 403, có dòng thông báo |

Task này không xử lý trang đó. Chủ dự án đã quyết ngày 2026-12-26 rằng lớp biên từ chối nó (Task 23a, kiểm ở Task 24); trước đó không gì mở ra ngoài loopback. Các test của đơn vị 05a về trang này không đổi và vẫn đạt.

### Quét bí mật

```text
$ mise exec -- gitleaks dir deploy --redact
leaks found: 7
```

Cả bảy là luật `generic-api-key` trong `deploy/compose/.env.local`, file git bỏ qua. Không có phát hiện nào ở file khác.

### Toàn bộ kiểm tra

```text
$ bash scripts/check.sh; echo exit=$?
slice.test.sh: ok, every Docker call is limited to the project wallet-platform
== all checks passed
exit=0
```

### Dọn dẹp

`bash scripts/slice.sh down --volumes` thoát 0; không còn container nào của task, và danh sách volume của Docker giống từng dòng với trước khi bật lát.

### Chưa chạy, chưa xác nhận

- Đăng nhập bằng trình duyệt thật: cần ứng dụng ví (Task 16a, 16b). Ở đây chỉ chạy bằng script HTTP.
- Đích `k3d` và `aws`: thuộc Task 24 và Task 28; script từ chối chúng.

## Docs touched

- `docs/topics/identity-security/keycloak.md`: cách nạp người dùng và bí mật; đường tới trang form_post; nguồn.
- `docs/how-to/run-the-slice.md`: người dùng mẫu, lỗi mới của `up`.
- `docs/how-to/run-checks.md`: lần bắt nhầm của `unix-home-path` và cách sửa.
- `docs/architecture/09-decisions/0018-keycloak-realm-per-tenant.md`: điểm đầu của mục Confirmation nay có test.
- `changes/stage-1/plan.md`: `SEED_HTTP_TIMEOUT_SECONDS` ở dòng "Đầu vào của `seed-identity.sh`".
- `CLAUDE.md`: lệnh mới và bản đồ thư mục.

## Self-check questions

1. Vì sao `id` của người dùng mẫu phải giữ nguyên qua mọi môi trường? Ai khác dùng giá trị đó?
2. Script chạy lại mà không đặt lại mật khẩu. Nếu nó đặt lại cùng giá trị thì người dùng thấy gì khác, và vì sao vẫn tránh?
3. Vì sao `SKIP` và `OVERWRITE` đều không hợp cho việc nạp này?
4. Địa chỉ quay lại rộng hơn cần thiết thì kẻ tấn công lợi dụng được gì? PKCE che được phần nào?
5. Vì sao mật khẩu không được đưa vào `curl` bằng tham số dòng lệnh?

## Owner result

Chưa có.

## Review hours

Chưa có.
