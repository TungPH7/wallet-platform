---
title: "Đơn vị 03b: kiểm tra OpenAPI chặn cả cảnh báo"
---

## Unit

- Số và tên: 03b, kiểm tra OpenAPI chặn cả cảnh báo.
- Task trong kế hoạch: không có. Đây là đơn vị thêm, làm theo quyết định của chủ dự án về câu hỏi mở ở [đơn vị 03](03-contracts.md).
- Nhánh: `stage-1/03b-oasdiff-fail-on-warn`, tạo từ `main` ở commit `205d91d` (merge của pull request #22).
- Commit:
  - `fix: fail the openapi check on warnings`: toàn bộ thay đổi và bản ghi này.
  - `docs: record the pull request of stage 1 unit 03b`: liên kết pull request.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/23>. Kết quả CI của commit cuối xem ở pull request #23.

## What changed and why

Bước `contracts: oasdiff breaking` nay hỏng ở cả thay đổi mức `warning`, không chỉ mức `error`: `--fail-on ERR` đổi thành `--fail-on WARN` (chủ dự án quyết ngày 2026-12-26). Lý do và cái giá ở [0010](../../../docs/architecture/09-decisions/0010-load-and-contract-testing-tools.md).

- **Đường cho qua một cảnh báo có chủ ý:** một dòng trong `contracts/openapi/oasdiff-warn-ignore.txt`, có lý do ngay trên dòng đó. File hiện chưa có dòng nào. Cách ghi: [Cho qua một cảnh báo của oasdiff](../../../docs/how-to/run-checks.md#cho-qua-một-cảnh-báo-của-oasdiff).
- **Mức `error` không có đường cho qua.** Không chỗ nào trong repo dùng `--err-ignore`.
- **Luật "chỉ file `.yaml`" của `contracts/openapi/` vẫn giữ**, trừ đúng đường dẫn của file cho qua.

### Lựa chọn khi làm

- Lý do nằm trên cùng dòng, không nằm ở dòng chú thích phía trên: tài liệu oasdiff cho phép dòng có thêm chữ, còn dòng bắt đầu bằng `#` vẫn được so khớp như mọi dòng khác.
- Đơn vị sau dán cảnh báo vào bản ghi trước khi thêm dòng cho qua, vì oasdiff không in cảnh báo đã được cho qua.
- Dòng cũ do đơn vị kế tiếp sửa `contracts/openapi/` xoá, không xoá trong cùng pull request: CI của `main` so với commit xanh gần nhất, nên vẫn cần dòng đó ngay sau khi merge.
- Không thêm test tự động: `check-contracts.sh` chưa có test nào, và kế hoạch chỉ đòi test cho phần bảo vệ dữ liệu hoặc thứ của dự án khác.

## Evidence

Ngày chạy và ngày tra: 2026-12-26. Windows, Git Bash. Nguồn về định dạng file cho qua ghi ở mục "More Information" của 0010.

### Thử trên bản clone tạm

Sửa trên cây làm việc của một bản clone tạm, không commit, với `NX_BASE=205d91d`. Các đoạn dưới lược hai dòng của `notification-v1.yaml` (không đổi, luôn đạt) và dòng trống.

**Mức `warning`: xoá `toWalletNumber` khỏi thân của `POST /v1/transfers`.**

```text
--- script của main (205d91d)
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 0 error, 1 warning, 0 info
warning [request-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API POST /v1/transfers
    removed the request property `toWalletNumber`
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no ERR-level change against 205d91d
exit=0
--- script mới, file cho qua chưa có dòng nào
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 0 error, 1 warning, 0 info
warning [request-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API POST /v1/transfers
    removed the request property `toWalletNumber`
check-contracts: contracts/openapi/wallet-ledger-v1.yaml has an error or an unaccepted warning, or could not be compared with 205d91d
exit=1
--- thêm dòng: POST /v1/transfers removed the request property `toWalletNumber`. Reason: trial (unit 03b).
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No breaking changes to report, but the specs are different.
Run 'oasdiff diff' to see structural differences.
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against 205d91d
exit=0
```

**Một dòng không che cảnh báo khác.**

```text
--- cùng thay đổi, chỉ có dòng không khớp: POST /v1/transfers removed the request property `note`. Reason: trial (unit 03b).
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 0 error, 1 warning, 0 info
warning [request-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API POST /v1/transfers
    removed the request property `toWalletNumber`
check-contracts: contracts/openapi/wallet-ledger-v1.yaml has an error or an unaccepted warning, or could not be compared with 205d91d
exit=1
--- xoá cả toWalletNumber và note, chỉ có dòng của toWalletNumber
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 0 error, 1 warning, 0 info
warning [request-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API POST /v1/transfers
    removed the request property `note`
check-contracts: contracts/openapi/wallet-ledger-v1.yaml has an error or an unaccepted warning, or could not be compared with 205d91d
exit=1
```

**Mức `error`: xoá `balance` khỏi câu trả lời của `GET /v1/wallets/me`.** Có hay không có dòng cho qua thì đầu ra như nhau.

```text
--- file cho qua chưa có dòng nào
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 1 error, 0 warning, 0 info
error [response-required-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API GET /v1/wallets/me
    removed the required property `balance` from the response with the `200` status
check-contracts: contracts/openapi/wallet-ledger-v1.yaml has an error or an unaccepted warning, or could not be compared with 205d91d
exit=1
--- thêm dòng: GET /v1/wallets/me removed the required property `balance` from the response with the `200` status. Reason: trial (unit 03b).
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 1 error, 0 warning, 0 info
error [response-required-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API GET /v1/wallets/me
    removed the required property `balance` from the response with the `200` status
check-contracts: contracts/openapi/wallet-ledger-v1.yaml has an error or an unaccepted warning, or could not be compared with 205d91d
exit=1
```

**Hợp đồng không đổi, và luật về đuôi file.**

```text
--- hợp đồng như ở main
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No changes detected
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against 205d91d
exit=0
--- thêm contracts/openapi/trial.txt
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No changes detected
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against 205d91d
check-contracts: contracts/openapi/trial.txt is not a .yaml file, so it would never be compared; rename or move it
exit=1
```

Hai lần thử thêm: đặt `#` trước dòng khớp thì dòng vẫn có tác dụng (thoát 0); xoá file cho qua thì bước hỏng với `can't process warn ignore file` (thoát 1).

### `check.sh`

Đầu ra rút gọn:

```text
$ bash scripts/check.sh; echo exit=$?
== contracts: oasdiff breaking
check-contracts: ok, contracts/openapi/notification-v1.yaml has no error and no unaccepted warning against origin/main
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against origin/main
 NX  80 tasks: 80 succeeded, 67 cached
docs-tools check: ok, 122 topic and lab pages, 11 features, 52 other pages, 25 generated files up to date
== all checks passed
exit=0
```

### Chưa chạy

- Một cảnh báo thật đi qua CI bằng dòng cho qua: chưa có thay đổi hợp đồng nào cần. Hành vi này mới thử trên bản clone tạm.

## Docs touched

- `docs/architecture/09-decisions/0010-load-and-contract-testing-tools.md`: mức chặn, lý do, đường cho qua, hệ quả, nguồn. Trạng thái giữ `accepted`.
- `docs/how-to/run-checks.md`: dòng của bước, mục "Cho qua một cảnh báo của oasdiff", bảng lỗi.
- `docs/topics/architecture/rest-api.md`: bước kiểm nay chặn cả cảnh báo.
- `changes/stage-1/plan.md`: dòng về `contracts/openapi/` trong "Global Constraints"; hai chỗ của Task 3 ghi thêm rằng mức chặn đã đổi.
- `CLAUDE.md`: bản đồ thư mục.

## Self-check questions

1. oasdiff xếp việc xoá một trường khỏi câu trả lời vào `error`, còn xoá một trường khỏi thân yêu cầu vào `warning`. Vì sao hai việc này khác nhau với bên gọi?
2. Vì sao chỉ có đường cho qua cho `warning` mà không có cho `error`? Cần đổi phá vỡ thật thì làm gì?
3. Một dòng cho qua cũ không được xoá thì có thể gây hại gì, và khi nào?
4. Vì sao phải dán cảnh báo vào bản ghi trước khi thêm dòng cho qua?

## Owner result

Chưa có.

## Review hours

Chưa có.
