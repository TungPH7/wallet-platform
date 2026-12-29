---
title: "Đơn vị 17: Ứng dụng ví: số dư, chuyển tiền, thông báo"
---

## Unit

- Số và tên: 17, ba trang của ứng dụng ví: số dư, chuyển tiền nội bộ, thông báo.
- Task trong kế hoạch: `changes/stage-1/plan.md`, Task 17.
- Nhánh: `stage-1/17-wallet-web-features`, tạo từ `main` ở commit `1f4b440` (merge của pull request #40).
- Commit:
  - `feat: add balance, transfer and notification pages`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 17`: liên kết pull request.
  - `fix: keep the warning about an open transfer until its key is settled`: sửa sau vòng soát.
  - `fix: forget a sent transfer form once its outcome is known`: sửa sau vòng soát lại.
  - `fix: let no form field end an open transfer attempt`: sửa tiếp cùng loại lỗi đó.
  - `docs: correct when a sent transfer form comes back`: sửa câu chữ của bản ghi này và README.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/41>. Kết quả CI của commit cuối xem ở pull request #41.

## What changed and why

Người dùng mẫu nay chuyển được tiền cho nhau bằng trình duyệt, và người nhận thấy thông báo.

- **`/wallet`** hiện số dư và số ví, và câu báo của lệnh vừa chuyển.
- **`/transfer`** là biểu mẫu chuyển tiền: số ví nhận, số tiền, ghi chú tuỳ chọn.
- **`/notifications`** hiện 20 thông báo mới nhất, câu dựng từ tham số theo ngôn ngữ đang chọn.
- **Kiểu của API** sinh từ hai file OpenAPI, không commit. `slice.sh` dựng ứng dụng không qua Nx nên nay tự gọi script `generate` trước khi dựng.

Hai trang quyết định mới, trạng thái `proposed`: [0036](../../../docs/architecture/09-decisions/0036-transfer-form-and-unknown-outcomes.md) (khoá chống trùng và kết quả chưa rõ), [0037](../../../docs/architecture/09-decisions/0037-typescript-types-from-openapi.md) (công cụ sinh kiểu).

### Chủ dự án nên xem trước

1. **Hết giờ hay mất kết nối thì trang không nói "thất bại".** Nó nói chưa rõ kết quả và cho gửi lại cùng biểu mẫu; khoá không đổi nên tiền không đi lần hai. Lời cảnh báo ở lại cho tới khi thành công hoặc sổ cái báo khoá đã dùng, kể cả khi lần gửi sau bị từ chối.
2. **Tải lại trang hoặc đổi ngôn ngữ trong lúc chưa rõ thì mở biểu mẫu mới, với khoá mới.** Phiên hết hạn đúng lúc ấy thì cũng mất biểu mẫu và khoá đó. Người dùng phải xem số dư trước khi chuyển lại. Riêng khi đổi ngôn ngữ, nút quay lại của trình duyệt đưa biểu mẫu cũ trở lại, cùng khoá và cảnh báo.
3. **Câu báo thành công nằm trong phiên ở server**, không nằm trong địa chỉ, để không ai tạo được câu "đã chuyển tiền" giả bằng một liên kết.

### Khác với kế hoạch

| Khác | Lý do |
| --- | --- |
| Sửa thêm `scripts/slice.sh` và test của nó | Kiểu sinh không commit, nên trên bản chép sạch `up --all` sẽ không dựng được ứng dụng |
| Sửa `src/auth/session-store.ts`, thêm `src/auth/receipts.ts` | Giữ kết quả của lệnh vừa chuyển trong phiên |
| Kiểm nhập liệu chạy ở Server Action, không ở trình duyệt | "Trước khi gửi" là trước khi gửi tới cổng API; câu lỗi lấy từ danh mục, đúng ngôn ngữ đang chọn |
| Thêm `yaml` vào phụ thuộc phát triển của ứng dụng | Test đọc thẳng `contracts/errors/error-codes.yaml` |

## Evidence

### Sinh kiểu

```text
$ rm -r apps/wallet-web/src/api/generated
$ NX_SKIP_NX_CACHE=true mise exec -- pnpm nx run wallet-web:typecheck      # thoát 0
> nx run @wallet-platform/platform-support:build
> nx run wallet-web:generate
> nx run wallet-web:build
> nx run wallet-web:typecheck
Successfully ran target typecheck for project wallet-web and 3 tasks it depends on
```

### Test

```text
$ mise exec -- pnpm nx run-many -t lint typecheck test build -p wallet-web      # thoát 0
Tests  115 passed (115)     dòng 98,62%, nhánh 91,51%
$ mise exec -- pnpm nx coverage-check wallet-web --excludeTaskDependencies      # thoát 0
```

- 11 test mà kế hoạch nêu tên đều có. `transferFormShowsNewBalanceAfterSuccess_IT04`, `transferFormCreatesOneIdempotencyKeyPerSubmission_IT15` và `pagesAreNotCachedAcrossUsers` chạy **bản build thật** qua HTTP, với Keycloak và cổng API giả; các test khác gọi thẳng trang và action.
- Test được viết và chạy hỏng trước khi có trang: bốn file test hỏng vì chưa có trang, `receipts` và bản build. Bước `generate` của `slice.sh` cũng có test hỏng trước.

### Test có bắt được lỗi không

Mười hai lần, mỗi lần bỏ một luật, chạy test của biểu mẫu và của `apiFetch` rồi hoàn nguyên. Chạy trên mã cuối. Cả mười hai đều bị bắt:

| Luật bị bỏ | Test hỏng |
| --- | --- |
| `assertSameOrigin` trong action (proxy vẫn kiểm) | `submitTransferFromForeignOriginIsRejected` |
| 5xx và câu trả lời hỏng là "chưa rõ" | `everyAnswerThatLeavesTheOutcomeOpenSaysSo_IT16`, `retryAfterNetworkErrorReusesTheKey_IT16` |
| Một lần gửi bị từ chối không xoá trạng thái "chưa rõ" | `aRefusalWithCode...SaysNothingAboutTheAttemptBefore_IT16`, `noOtherAnswerEndsAnOpenOutcome_IT16` |
| Như trên, nhưng chỉ bỏ cho bốn mã của sổ cái (đúng lỗi mà vòng soát thấy) | như trên |
| Biểu mẫu quay lại sau khi mất kết nối có cảnh báo | `aFormThatWasSentComesBackAsUnresolvedWithItsFields_IT16`, `aFormIsRememberedWhileItsOutcomeIsOpen_IT16` |
| Câu trả lời trước nói còn chưa rõ thì ô của biểu mẫu không bỏ được cảnh báo | `aFormThatClaimsNothingIsOpenKeepsTheWarning_IT16` |
| Như trên, với khoá | `anOpenAttemptKeepsItsKeyWhateverTheFormSends_IT15` |
| Biểu mẫu đã có kết quả chắc chắn thì được quên | `aFormIsForgottenOnceItsOutcomeIsKnown_IT16` |
| Biểu mẫu còn chưa rõ thì không bị quên | `aFormIsRememberedWhileItsOutcomeIsOpen_IT16` |
| `apiFetch` ghi một dòng khi hết giờ | `aCallWithoutAnAnswerLeavesOneLineInTheLog` |
| Giữ nguyên khoá sau mỗi câu trả lời | nhiều test, có `retryAfterNetworkErrorReusesTheKey_IT16` |
| Đếm ghi chú theo ký tự Unicode | `noteIsSentAndLimitedTo140Characters` |

### Trình duyệt với cổng API giả

Chromium, bản build của mã cuối. Cổng giả ghi lại từng lệnh nó nhận:

| Tình huống | Kết quả |
| --- | --- |
| Nhập `1.5`, rồi sửa | không gửi gì; các ô giữ nguyên điều đã nhập |
| Bấm gửi hai lần liền nhau | một lệnh |
| Sổ cái đã ghi nhưng câu trả lời mất, bấm "Gửi lại" | cùng khoá; số dư giảm một lần; trang nói tiền chỉ được chuyển một lần |
| Như trên nhưng sửa số tiền trước khi gửi lại | `IDEMPOTENCY_KEY_REUSED`; biểu mẫu đóng, có liên kết tới số dư và biểu mẫu mới |
| Tải lại trang số dư, bấm nút quay lại sau khi thành công | không lệnh nào được gửi; biểu mẫu trống, khoá mới |
| Trình duyệt mất kết nối khi đang gửi | trang nói chưa rõ kết quả; "Quay lại biểu mẫu" giữ khoá, nội dung và cảnh báo; gửi lại thì xong |
| Câu trả lời mất, sửa số ví, sổ cái từ chối | câu của mã lỗi, kèm cảnh báo về lần gửi trước; cùng khoá |
| Mất cookie phiên khi biểu mẫu đang mở | tới trang đăng nhập; không lệnh nào được gửi |

Gửi, đổi sang tiếng Anh, rồi bấm nút quay lại. Mỗi dòng là một biểu mẫu mới; "same key" so với khoá trước khi rời trang:

```text
1.5 refused, nothing sent                          | warning false | button Chuyển tiền | same key true  | amount ""
refused by the ledger, nothing open                | warning false | button Chuyển tiền | same key true  | amount ""
key reused                                         | warning false | button Chuyển tiền | same key true  | amount ""
answer lost behind the application                 | warning true  | button Gửi lại     | same key true  | amount "1000"
answer lost, then a refusal                        | warning true  | button Gửi lại     | same key true  | amount "1000"
connection of the browser lost                     | warning true  | button Gửi lại     | same key true  | amount "1000"
refused, then sent again and the connection lost   | warning true  | button Gửi lại     | same key true  | amount "700"
1.5, left before the answer came                   | warning true  | button Gửi lại     | same key true  | amount "1.5"
```

Trên mã trước lần sửa này, ba dòng đầu có cảnh báo và nút "Gửi lại". Dòng cuối là báo thừa được chấp nhận: người dùng rời trang trước khi câu trả lời về, nên trang chưa thấy nó (0036). Sau khi chuyển thành công, nút quay lại đưa về biểu mẫu trống với khoá mới.

Hai lần gửi trong cùng một lúc (script bấm nút hai lần trước khi nút bị khoá), lần đầu mất câu trả lời, lần sau bị từ chối. Và một biểu mẫu "chưa rõ" bị sửa hai ô ẩn (`unresolved` thành `false`, khoá thành khoá khác) rồi gửi:

```text
trước khi sửa
  two submits at one instant   sent 2                | refusal true | warning false | button Chuyển tiền | same key true
  hidden fields changed        keys sent equal false | refusal true | warning false | button Chuyển tiền | same key false
sau khi sửa
  two submits at one instant   sent 2                | refusal true | warning true  | button Gửi lại     | same key true
  hidden fields changed        keys sent equal true  | refusal true | warning true  | button Gửi lại     | same key true
```

Bấm đúp chuột thật thì chỉ gửi một lần, nên người dùng khó gặp trường hợp đầu.

Khi trình duyệt nhận 403 `ORIGIN_NOT_ALLOWED` thay cho câu trả lời của action, trang hiện "Kết nối bị gián đoạn". Câu trả lời đó do script đặt vào, vì biểu mẫu của chính trang không nhận được nó.

### Lưu đệm

`pagesAreNotCachedAcrossUsers`: hai phiên mở xen kẽ ba trang, mỗi phiên chỉ thấy số liệu của mình, và mọi câu trả lời có `Cache-Control: no-store`. Không có cấu hình nào được bật thêm: ba trang đọc `headers()` và cookie nên Next.js dựng chúng cho từng yêu cầu; `cacheComponents` tắt, không có `use cache`, và cổng được gọi bằng `node:http` nên không qua lớp đệm của `fetch`.

### Trên lát

**Mọi kết quả trên lát dưới đây, kể cả các mục Proof, là của mã ở commit `52cbd0e`.** Sau đó ba lần sửa theo vòng soát làm đổi ba chỗ trong ứng dụng: trạng thái "chưa rõ" của biểu mẫu chuyển tiền, việc biểu mẫu đã gửi trở lại với hay không với cảnh báo, và dòng log của `apiFetch`. Luồng trên lát **chưa được chạy lại** với mã cuối: mỗi lần `up --all` để lại các image cũ trên ổ hệ thống, và phiên điều phối quyết không bật lát ở cả ba lần sửa. Phần đã đổi được chứng minh bằng test và bằng trình duyệt với cổng API giả ở trên.

Lát mới, dữ liệu trống. Kiểu sinh bị xoá trước khi bật, như trên bản chép sạch. Chromium, mỗi người dùng một ngữ cảnh trình duyệt riêng, điều khiển bằng một script Playwright.

```text
$ bash scripts/slice.sh up --all                     # thoát 0
$ E2E_OBSERVABILITY=off mise exec -- pnpm nx e2e e2e --output-style=static     # thoát 0
seededUserLogsInAndSeesDisplayName_IT02 (688ms)      1 passed
```

Kịch bản E2E và fixture không phải sửa.

**Trang dữ liệu đầu tiên trên lát mới bị quá giờ.** Đăng nhập xong sau khoảng 0,5 giây, nhưng lần đọc số dư đầu tiên hiện "Dịch vụ không phản hồi kịp" (câu của `UPSTREAM_TIMEOUT`), tức quá 5 giây. Lần gọi kế tiếp thì được. Log của cổng API và của sổ cái không có dòng nào về yêu cầu đó, nên chưa rõ chậm ở đâu. Không giới hạn nào bị đổi, không thêm bước tự thử lại.

Lượt chuyển đầu tiên trên lát mới, số dư mở đầu của `an` là 1.000.000 và của `binh` là 200.000 (IT-01):

| Bước | Kết quả |
| --- | --- |
| `an` chuyển 1.000 cho `0000000002`, có ghi chú | trình duyệt ở `alpha.localhost`, trang số dư: "Đã chuyển 1.000 ₫ tới ví 0000000002", 999.000 ₫ |
| Tải lại trang, đổi sang `/en`, bấm quay lại | số dư vẫn 999.000 ₫ |
| Đăng nhập `binh` ở ngữ cảnh khác | 201.000 ₫, một dòng thông báo |
| `binh` mở địa chỉ câu báo của `an` | không hiện câu báo nào |

Trang số dư của `an` trước lượt đó là trang bị quá giờ ở trên. Vì vậy phép đo trước và sau được làm lại, ở Proof IT-04.

Với sổ cái thật:

| Tình huống | Kết quả |
| --- | --- |
| Chuyển `9007199254740991` | sổ cái nhận và từ chối vì số dư không đủ; `9007199254740992` bị chặn trước khi gửi |
| Chuyển cho chính mình, cho ví không có | đúng câu của mã lỗi, ở cả hai ngôn ngữ |
| Tạm dừng `wallet-ledger`, gửi 2.000, cho chạy lại, bấm "Gửi lại" | "Chưa rõ lệnh chuyển đã được thực hiện hay chưa"; lần sau báo tiền chỉ được chuyển một lần; số dư từ 999.000 còn 997.000 |
| Như trên với 3.000, nhưng sửa thành 4.000 trước khi gửi lại | `IDEMPOTENCY_KEY_REUSED`; chỉ 3.000 đã đi, số dư 994.000 |

### Proof IT-03

```text
an, /wallet        "Số dư của bạn 994.000 ₫ Số ví của bạn: 0000000001"
an, /en/wallet     "Your balance ₫999,000 Your wallet number: 0000000001"   (ở lượt đầu)
```

Kết quả: đạt

### Proof IT-04

```text
trước:  an 994.000 ₫ | binh 206.000 ₫ | 3 thông báo
an chuyển 1.000 cho 0000000002
        POST /transfer 200, rồi trình duyệt tự tải GET /wallet 200 ở alpha.localhost
sau:    an 993.000 ₫ | binh 207.000 ₫ | 4 thông báo
```

Kết quả: đạt

### Proof IT-05

```text
binh, /notifications      "Bạn đã nhận 1.000 ₫ từ ví 0000000001. 10:50 29 thg 12, 2026"
binh, /en/notifications   "You received ₫1,000 from wallet 0000000001. Dec 29, 2026, 10:50 AM"
```

Kết quả: đạt

### Proof IT-06

Phần của ứng dụng ví: `apiErrorCodeIsShownInActiveLanguage_IT06` đi qua mọi mã của `error-codes.yaml` ở cả hai ngôn ngữ, trên cả ba trang và biểu mẫu. Trên lát:

```text
/transfer      "Số dư không đủ để thực hiện lệnh chuyển."
/en/transfer   "The balance is too low for this transfer."
```

Kết quả: đạt

### Proof IT-16

Phần của ứng dụng ví: hai lần gửi quanh lúc `wallet-ledger` bị tạm dừng, ở bảng trên. Biểu mẫu giữ cùng một khoá, số dư chỉ giảm một lần, và `binh` chỉ có một thông báo 2.000.

Kết quả: đạt

Sau đó lát được gỡ cùng dữ liệu.

## Sửa sau vòng soát

| Vòng soát thấy | Đã sửa |
| --- | --- |
| Trang bỏ cảnh báo "chưa rõ" khi lần gửi sau bị từ chối, trong lúc lần trước còn có thể được ghi. Người soát gặp hai lần trên lát: sổ cái thật bị giữ khoá số dư, lần gửi sau nhận "Không tìm thấy ví.", rồi 5.000 của lần đầu vẫn đi | Cảnh báo ở lại cho tới khi thành công hoặc `IDEMPOTENCY_KEY_REUSED`; có câu riêng cho trường hợp lần này bị từ chối; bảng đầy đủ ở 0036 |
| "Quay lại biểu mẫu" sau khi mất kết nối đưa về biểu mẫu không có cảnh báo | Biểu mẫu trở lại với cảnh báo, và cả nội dung đã gửi |
| Một dòng chú thích trong `slice.sh` chưa được xuống dòng | Đã xuống dòng |
| Hai trang đầu trên lát mới bị quá giờ mà log không có dòng nào (người soát lặp lại được) | `apiFetch` ghi một dòng khi hết giờ hoặc mất kết nối. Nguyên nhân chậm vẫn chưa rõ; không đổi giới hạn, không tự thử lại |
| Vòng soát lại: biểu mẫu chắc chắn chưa chuyển tiền (nhập `1.5`) lại hiện "chưa rõ" sau khi đổi ngôn ngữ và bấm quay lại | Biểu mẫu chỉ được nhớ khi trang chưa nhận được câu trả lời chắc chắn; 0036 ghi luật này, giới hạn khi đổi ngôn ngữ, và `ORIGIN_NOT_ALLOWED` |
| Tự tìm ra khi sửa điểm trên: hai lần gửi cùng một lúc, lần đầu mất câu trả lời, lần sau bị từ chối thì mất cảnh báo; sửa ô ẩn cũng bỏ được cảnh báo và đổi được khoá | Action xét cả câu trả lời trước, và nó thắng các ô của biểu mẫu |

Test được viết trước, chạy hỏng trên mã cũ (7 test và một file chưa có mã), rồi mới sửa:

- `aRefusalWithCode...SaysNothingAboutTheAttemptBefore_IT16`, cho từng mã trong bốn mã;
- `noOtherAnswerEndsAnOpenOutcome_IT16`: mọi mã của danh mục;
- `aFormThatWasSentComesBackAsUnresolvedWithItsFields_IT16`;
- `aFormThatComesBackKeepsItsKeyAndFields_IT16` trên bản build thật;
- `aCallWithoutAnAnswerLeavesOneLineInTheLog`.

Ở lần sửa sau vòng soát lại, hai test cũng hỏng trước: `aFormIsForgottenOnceItsOutcomeIsKnown_IT16`, `aFormIsRememberedWhileItsOutcomeIsOpen_IT16`. Lần sửa tiếp theo cũng vậy: `aFormThatClaimsNothingIsOpenKeepsTheWarning_IT16`, `anOpenAttemptKeepsItsKeyWhateverTheFormSends_IT15`.

**Phần không có test tự động.** Test kiểm luật nhớ và quên trong `sent-forms.ts`, và biểu mẫu mở ra thế nào theo luật đó. Hai chỗ nối trong `transfer-form.tsx` thì cần trình duyệt thật: ghi nhớ lúc bấm gửi, và quên khi câu trả lời đã về mà không còn lần gửi nào đang chạy. Chỉ lần thử với Chromium ở trên kiểm chúng; hỏng ở đó thì `check.sh` không báo.

### `check.sh`

```text
$ bash scripts/check.sh        # thoát 0
== all checks passed
```

## Docs touched

- `docs/architecture/09-decisions/0036-transfer-form-and-unknown-outcomes.md`, `0037-typescript-types-from-openapi.md`: trang mới.
- `docs/features/internal-transfer/`, `docs/features/notifications/`: đã xây gì; trạng thái và danh sách service, topic.
- `docs/topics/frontend/nextjs.md`: biểu mẫu, lưu đệm, thêm hai câu hỏi.
- `docs/how-to/run-the-slice.md`: thử trọn luồng.
- `apps/wallet-web/README.md`, `CLAUDE.md`.

`docs/architecture/06-runtime-view/` chưa đổi: trang đường đi của chuyển tiền thuộc một task sau của kế hoạch.

## Self-check questions

1. Vì sao khoá chống trùng sinh khi mở biểu mẫu, không phải khi bấm gửi? Đổi lại thì mất gì?
2. Sổ cái trả 504. Tiền đã đi hay chưa? Trang nên nói gì, và vì sao gửi lại là an toàn?
3. Sau một lần 504, người dùng gửi lại và nhận `INSUFFICIENT_FUNDS`. Vì sao vẫn chưa biết lần đầu đã đi hay chưa? Hai câu trả lời nào cho biết chắc?
4. Hai lần gửi cùng khoá nhưng khác số tiền. Lệnh nào được thực hiện?
5. Vì sao câu "đã chuyển tiền" không lấy số tiền từ địa chỉ của trang?
6. `9007199254740993` đi qua `JSON.parse` thành số nào? Ứng dụng chặn điều đó ở những chỗ nào?
7. `proxy.ts` đã kiểm `Origin`. Vì sao `submitTransfer` vẫn kiểm lại, và test nào chứng minh phép kiểm đó có tác dụng?
8. Kiểu sinh từ OpenAPI nói `balance: number`. Vì sao vẫn phải kiểm câu trả lời lúc chạy?

## Owner result

Chưa có.

## Review hours

Chưa có.
