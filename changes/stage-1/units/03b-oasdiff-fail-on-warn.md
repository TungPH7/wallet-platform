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
  - `fix: close the ways around the openapi check`: script, và phần đầu của file cho qua.
  - `docs: describe the limits of accepted openapi warnings`: thiết kế mục 7.6, 0010, hướng dẫn và bản ghi này.
  - `fix: close symlink, external ref and file name gaps in the openapi check`: vòng sửa 1, cả script và tài liệu.
  - `fix: refuse submodules and odd file names in the openapi check`: vòng sửa 2, cả script và tài liệu.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/23>. Kết quả CI của commit cuối xem ở pull request #23.

## What changed and why

Bước `contracts: oasdiff breaking` nay hỏng ở cả thay đổi mức `warning`, không chỉ mức `error`: `--fail-on ERR` đổi thành `--fail-on WARN` (chủ dự án quyết ngày 2026-12-26). Lý do và cái giá ở [0010](../../../docs/architecture/09-decisions/0010-load-and-contract-testing-tools.md).

- **Đường cho qua một cảnh báo có chủ ý:** một dòng trong `contracts/openapi/oasdiff-warn-ignore.txt`, có lý do ngay trên dòng đó. File hiện chưa có dòng nào. Cách ghi: [Cho qua một cảnh báo của oasdiff](../../../docs/how-to/run-checks.md#cho-qua-một-cảnh-báo-của-oasdiff).
- **Mức `error` không có đường cho qua.** Riêng việc xoá thứ đã đánh dấu `deprecated` ở một thay đổi trước thì oasdiff không coi là lỗi, xem 0010. Không chỗ nào trong repo dùng `--err-ignore`.
- **Luật "chỉ file `.yaml`" của `contracts/openapi/` vẫn giữ**, trừ đúng đường dẫn của file cho qua, và thêm tập ký tự được phép trong tên.
- **Mỗi hợp đồng OpenAPI là một file tự đủ,** không có `$ref` ra ngoài file.

### Lựa chọn khi làm

- Lý do nằm trên cùng dòng, không nằm ở dòng chú thích phía trên: tài liệu oasdiff cho phép dòng có thêm chữ, còn dòng bắt đầu bằng `#` vẫn được so khớp như mọi dòng khác.
- Đơn vị sau dán cảnh báo vào bản ghi trước khi thêm dòng cho qua, vì oasdiff không in cảnh báo đã được cho qua.
- Một dòng chỉ có hiệu lực trong thay đổi thêm nó: script chỉ đưa cho oasdiff những dòng nhánh gốc chưa có. Hợp đồng và file cho qua so với cùng một nhánh gốc, nên CI của `main` ngay sau khi merge vẫn thấy dòng đó là mới.
- Script từ chối chạy khi có file cấu hình của oasdiff ở gốc repo. Kiểm tra này nằm ở đây, không nằm ở `check-public-safety.sh`, để thấy cả file chưa `git add`.
- Không thêm test tự động: `check-contracts.sh` chưa có test nào, và kế hoạch chỉ đòi test cho phần bảo vệ dữ liệu hoặc thứ của dự án khác.

## Evidence

Ngày chạy và ngày tra: 2026-12-26. Windows, Git Bash. Nguồn về định dạng file cho qua ghi ở mục "More Information" của 0010.

### Thử trên bản clone tạm

Phần này chạy với script ở commit `b4eb341`. Script sau đó được sửa thêm, xem "Vòng sửa theo phiên điều phối".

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

### Vòng sửa theo phiên điều phối

Ngày 2026-12-26, trước vòng soát độc lập, phiên điều phối giao ba việc: chặn đường che lỗi qua file cấu hình của oasdiff, làm dòng cho qua hết hiệu lực sau khi merge, và sửa thiết kế mục 7.6 cho khớp. "Script trước" là bản ở commit `e0d1f2d`. Đầu ra lược như phần trên.

**File cấu hình che được lỗi.** Thay đổi thử: xoá `balance` khỏi câu trả lời, mức `error`, `NX_BASE=205d91d`.

| Cấu hình | Script trước | Script mới |
| --- | --- | --- |
| Không có | `exit=1` | `exit=1` |
| `.oasdiff.yaml` có `err-ignore` | `exit=0` | `exit=1`, từ chối chạy |
| `oasdiff.yaml` có `severity-levels` hạ luật xuống `info` | `exit=0` | `exit=1`, từ chối chạy |
| `.oasdiff.env`, đuôi không có trong tài liệu | `exit=1`: oasdiff đọc file rồi báo sai cú pháp | `exit=1`, từ chối chạy |
| `OASDIFF_CONFIG` trỏ tới file có `err-ignore` | `exit=0` | `exit=1`, oasdiff báo lỗi `balance` |
| Như trên, biến đặt ở mục `[env]` của `mise.toml` | `exit=0` | `exit=1`, oasdiff báo lỗi `balance` |

```text
--- script trước, .oasdiff.yaml chứa: err-ignore: trial-errs.txt
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No breaking changes to report, but the specs are different.
Run 'oasdiff diff' to see structural differences.
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against 205d91d
exit=0
--- script mới, cùng file
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: oasdiff would read its options from ./.oasdiff.yaml, which can hide breaking changes; remove it
exit=1
--- script mới, export OASDIFF_CONFIG=../conf.yaml chứa: err-ignore: errs.txt
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 1 error, 0 warning, 0 info
error [response-required-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API GET /v1/wallets/me
    removed the required property `balance` from the response with the `200` status
check-contracts: contracts/openapi/wallet-ledger-v1.yaml has an error or an unaccepted warning, or could not be compared with 205d91d
exit=1
```

Gỡ riêng bước từ chối, giữ `--config` trỏ tới file rỗng: `.oasdiff.yaml` không còn tác dụng, `exit=1`. Hai lớp chặn độc lập với nhau.

**Dòng cho qua chỉ có hiệu lực trong thay đổi thêm nó.** Thay đổi thử: xoá `toWalletNumber`, mức `warning`. Nhánh gốc là hai commit tạm trong bản clone thử: một commit có file cho qua chưa có dòng nào, một commit có sẵn dòng của `toWalletNumber`.

```text
--- (i) dòng mới, nhánh gốc bc518cb chưa có nó
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No breaking changes to report, but the specs are different.
Run 'oasdiff diff' to see structural differences.
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against bc518cb
exit=0
--- (ii) dòng đã có ở nhánh gốc, cùng thay đổi: script trước
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No breaking changes to report, but the specs are different.
Run 'oasdiff diff' to see structural differences.
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against 36c496e
exit=0
--- (ii) như trên: script mới
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 0 error, 1 warning, 0 info
warning [request-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API POST /v1/transfers
    removed the request property `toWalletNumber`
check-contracts: contracts/openapi/wallet-ledger-v1.yaml has an error or an unaccepted warning, or could not be compared with cc2706b
exit=1
--- (iii) dòng cũ của toWalletNumber ở nhánh gốc, thay đổi mới xoá note: script mới
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 0 error, 1 warning, 0 info
warning [request-property-removed] at contracts/openapi/wallet-ledger-v1.yaml
  in API POST /v1/transfers
    removed the request property `note`
check-contracts: contracts/openapi/wallet-ledger-v1.yaml has an error or an unaccepted warning, or could not be compared with cc2706b
exit=1
```

Các trường hợp biên, script mới:

| Trường hợp | Kết quả |
| --- | --- |
| Nhánh gốc chưa có file cho qua (`205d91d`), thêm dòng khớp | `exit=0` |
| Dòng cũ đổi kiểu xuống dòng sang CRLF | `exit=1`, vẫn là dòng cũ |
| Cùng cảnh báo lần hai, thêm dòng mới có lý do riêng | `exit=0` |
| Thay đổi mức `error`, thêm dòng khớp | `exit=1` |
| `git show` hỏng khi đọc file ở nhánh gốc (giả lập) | `exit=1`, `could not read ... at cc2706b` |
| File cho qua bị xoá | `exit=1`, `... is missing` |
| Hợp đồng không đổi | `exit=0` |

Mười một lần thử này cho cùng mã thoát trên Linux: chạy trong một container tạm Ubuntu 24.04 (awk là mawk), với bản oasdiff 1.46.0 cho Linux và một `mise` giả chỉ gọi lại công cụ. Ở cả hai bên không còn thư mục tạm nào sau khi chạy.

**`#` không phải chú thích.** Dòng mới dưới đây vẫn cho qua cảnh báo:

```text
--- thêm dòng: # POST /v1/transfers removed the request property `toWalletNumber`. Reason: trial (unit 03b).
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No breaking changes to report, but the specs are different.
Run 'oasdiff diff' to see structural differences.
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against bc518cb
exit=0
```

### Vòng sửa 1

Vòng soát độc lập ngày 2026-12-26 nêu ba lỗi quan trọng và năm lỗi nhỏ. Cả tám đã sửa. "Script trước" là bản ở commit `329176c`.

| Điểm | Lỗi | Sửa |
| --- | --- | --- |
| 1 | Liên kết tượng trưng trong `contracts/` che hợp đồng và giữ dòng cho qua cũ còn hiệu lực | Cả ba bước từ chối liên kết ở cây làm việc và ở nhánh gốc. Submodule khi đó chỉ bị từ chối ở nhánh gốc, xem vòng sửa 2 |
| 2 | `$ref` tới URL: nội dung sau URL hỏng mà bước vẫn đạt | `--allow-external-refs=false`. Hợp đồng mới cũng được nạp thử, để không vào `main` rồi mới hỏng |
| 3 | Quy tắc so khớp viết sai cho bốn luật `api-security-component-*` | Sửa trong hướng dẫn, 0010 và phần đầu của file cho qua |
| 4 | Hợp đồng có tên file ngoài ASCII bị coi là mới, và xoá nó không bị báo | Đọc danh sách file bằng `git ls-tree -z` |
| 5 | Thuộc tính git `ident` làm dòng cho qua cũ trông như mới | Từ chối `ident`, `filter`, `working-tree-encoding` trên file cho qua |
| 6 | Hướng dẫn ghi lý do là bắt buộc nhưng script không kiểm | Ghi rõ người soát kiểm, và một dòng có thể cho qua nhiều cảnh báo |
| 7 | 0010 không nêu việc xoá sau khi đánh dấu `deprecated` | Nêu trong 0010, kèm nguồn |
| 8 | Bản ghi không nói lần thử file cấu hình chỉ chạy trên Windows | Đã chạy cả trên Linux, cùng mã thoát |

Chạy lại 69 trường hợp của vòng soát và 13 trường hợp mới, với cả hai script, trong một container tạm Ubuntu 24.04 (mawk, oasdiff 1.46.0, một `mise` giả chỉ gọi lại công cụ) và trong Git Bash. Mã thoát dưới đây là của Linux:

| Trường hợp | Script trước | Script mới |
| --- | --- | --- |
| File cho qua là liên kết, dòng cũ | 0 | 1 |
| `contracts` thành liên kết, hợp đồng không đổi | 0 | 1 |
| `contracts` là liên kết ở nhánh gốc, rồi xoá `balance` | 0 | 1 |
| Một hợp đồng thành liên kết | 0 | 1 |
| Liên kết chỉ có ở nhánh gốc, xoá `balance` | 0 | 1 |
| Submodule ở nhánh gốc, xoá `balance` | 0 | 1 |
| Schema chuyển sang URL | 0 | 1 |
| Nội dung sau URL mất `balance` | 0 | 1 |
| Hợp đồng mới có `$ref` tới URL | 0 | 1 |
| Schema chuyển sang file khác trong repo | 0 | 1 |
| Tên file ngoài ASCII, xoá `balance` | 0 | 1 |
| Tên file ngoài ASCII, xoá cả file | 0 | 1 |
| Thuộc tính `ident`, dòng cũ | 0 | 1 |
| Thuộc tính `filter`, dòng cũ | 0 | 1 |
| Xoá endpoint đã `deprecated` ở thay đổi trước | 0 | 0, hành vi của oasdiff, nêu ở 0010 |
| `NX_BASE=HEAD` khi lỗi đã commit | 0 | 0, nhánh gốc là do bên gọi chọn; CI tự đặt |

Trong Git Bash, mã thoát giống bảng trên, trừ bốn hàng đầu: `ln -s` ở đó chép file thay vì tạo liên kết, nên bốn hàng này không thử được gì. Liên kết hay submodule nằm sẵn ở nhánh gốc thì Git Bash cũng từ chối.

Các đoạn dưới lấy từ Linux, lược dòng của `notification-v1.yaml`, dòng `No changes detected`, dòng trống và dòng giải thích của oasdiff; mã commit rút còn 7 ký tự.

**Điểm 1, liên kết tượng trưng.**

```text
--- script trước: file cho qua là liên kết, dòng cũ, xoá toWalletNumber
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No breaking changes to report, but the specs are different.
Run 'oasdiff diff' to see structural differences.
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against 786f4ac
exit=0
--- script mới, cùng trường hợp
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: contracts/openapi/oasdiff-warn-ignore.txt is a symbolic link; contracts/ must hold regular files and directories only
exit=1
--- script trước: contracts là liên kết ở nhánh gốc, xoá balance
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: SKIPPED oasdiff for contracts/openapi/notification-v1.yaml: 287c4ec does not have it yet, nothing to compare with
check-contracts: SKIPPED oasdiff for contracts/openapi/wallet-ledger-v1.yaml: 287c4ec does not have it yet, nothing to compare with
exit=0
--- script mới, cùng trường hợp
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: contracts is a symbolic link; contracts/ must hold regular files and directories only
exit=1
--- script mới: liên kết chỉ có ở nhánh gốc
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: contracts/ at cc4fc92 holds an entry that is not a regular file: 120000 blob afe380c  contracts
exit=1
```

**Điểm 2, `$ref` ra ngoài file.** URL là một server thử trên chính máy đó.

```text
--- script trước: nội dung sau URL mất balance
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against b8ef17a
exit=0
--- script mới, cùng trường hợp
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
Error: failed to load base spec from "9f65daa:contracts/openapi/wallet-ledger-v1.yaml": external $ref not allowed (enable --allow-external-refs to permit): http://127.0.0.1:8765/wallet.json
check-contracts: contracts/openapi/wallet-ledger-v1.yaml has an error or an unaccepted warning, or could not be compared with 9f65daa
exit=1
--- script mới: hợp đồng mới có $ref tới URL
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against a8eeb6c
Error: failed to load base spec from "contracts/openapi/new-v1.yaml": encountered disallowed external reference: "http://127.0.0.1:8765/wallet.json"
check-contracts: oasdiff cannot load the new contract contracts/openapi/new-v1.yaml
exit=1
```

**Điểm 3, một cảnh báo `api-security-component-*`.** Script mới.

```text
--- đổi địa chỉ OpenID Connect, chưa có dòng cho qua
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 0 error, 1 warning, 0 info
warning [api-security-component-openid-connect-url-changed] at contracts/openapi/wallet-ledger-v1.yaml
  in components/securitySchemes
    the component security scheme `bearerAuth` OpenID Connect url changed from `https://a.example/x` to `https://b.example/x`
check-contracts: contracts/openapi/wallet-ledger-v1.yaml has an error or an unaccepted warning, or could not be compared with e25d37e
exit=1
--- thêm dòng chỉ có câu mô tả
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: contracts/openapi/wallet-ledger-v1.yaml has an error or an unaccepted warning, or could not be compared with e25d37e
exit=1
--- thêm dòng: components/securitySchemes the component security scheme `bearerAuth` OpenID Connect url changed from `https://a.example/x` to `https://b.example/x`. Reason: trial (unit 03b).
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No breaking changes to report, but the specs are different.
Run 'oasdiff diff' to see structural differences.
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against 874be50
exit=0
```

**Điểm 4, tên file ngoài ASCII.** File thử là `ví-v1.yaml`.

```text
--- script trước: xoá balance
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against f6a935f
check-contracts: SKIPPED oasdiff for contracts/openapi/ví-v1.yaml: f6a935f does not have it yet, nothing to compare with
exit=0
--- script mới, cùng trường hợp
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 1 error, 0 warning, 0 info
error [response-required-property-removed] at contracts/openapi/v%C3%AD-v1.yaml
  in API GET /v1/wallets/me
    removed the required property `balance` from the response with the `200` status
check-contracts: contracts/openapi/ví-v1.yaml has an error or an unaccepted warning, or could not be compared with 04b408b
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against 04b408b
exit=1
--- script trước: xoá cả file
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against f6a935f
exit=0
--- script mới, cùng trường hợp
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: contracts/openapi/ví-v1.yaml is in 04b408b but was removed; removing a REST contract is a breaking change
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against 04b408b
exit=1
```

**Điểm 5, thuộc tính git.** `*.txt ident`, dòng cũ chứa `$Id$`.

```text
--- script trước
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No breaking changes to report, but the specs are different.
Run 'oasdiff diff' to see structural differences.
check-contracts: ok, contracts/openapi/wallet-ledger-v1.yaml has no error and no unaccepted warning against 737a8c7
exit=0
--- script mới
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: git attribute not allowed: contracts/openapi/oasdiff-warn-ignore.txt: ident: set
exit=1
```

### Vòng sửa 2

Vòng soát lại ngày 2026-12-26 xác nhận cả tám điểm của vòng 1, và nêu thêm một lỗi quan trọng và ba lỗi nhỏ. Cả bốn đã sửa. "Script trước" là bản ở commit `28a2a71`.

| Điểm | Lỗi | Sửa |
| --- | --- | --- |
| A | Submodule chỉ bị từ chối ở nhánh gốc: thay đổi thêm nó đạt, mọi thay đổi sau đó hỏng | Từ chối cùng loại mục ở cây làm việc, ở index và ở nhánh gốc |
| B | Hợp đồng có ký tự xuống dòng trong tên không được so | Tên trong `contracts/openapi/` phải thuộc một tập ký tự cố định, kiểm ở cả ba nơi |
| C | Không chỗ nào nói `lint` cần nhánh gốc | Ghi ở hướng dẫn và ở đầu script |
| D | oasdiff bỏ qua endpoint có `x-stability-level: draft` hoặc `alpha` | `--stability-level draft`: so mọi endpoint |

Mục bị từ chối mà vẫn vào `main` bằng cách khác thì pull request gỡ nó cũng hỏng. Cách thoát ghi ở [Khi nhánh gốc có mục bị từ chối](../../../docs/how-to/run-checks.md#khi-nhánh-gốc-có-mục-bị-từ-chối).

Chạy 133 trường hợp (107 của vòng soát, 13 của vòng sửa 1, 13 mới) với cả hai script, trong container tạm Ubuntu 24.04 và trong Git Bash. Các hàng đổi mã thoát trên Linux:

| Trường hợp | Script trước | Script mới |
| --- | --- | --- |
| Thay đổi thêm submodule dưới `contracts/openapi` | 0 | 1 |
| Liên kết chỉ có ở index | 0 | 1 |
| Tên có ký tự xuống dòng: file mới, xoá `balance`, xoá cả file | 0 | 1 |
| Tên có ký tự xuống dòng, chỉ có ở index | 0 | 1 |
| Thư mục con có dấu cách trong tên | 0 | 1 |
| Hợp đồng mới có tên ngoài ASCII | 0 | 1 |
| Endpoint `draft`: xoá `balance` | 0 | 1 |
| Endpoint `draft`: xoá cả endpoint | 0 | 1 |

Các hàng giữ nguyên và đúng ý định:

| Trường hợp | Script mới |
| --- | --- |
| Hợp đồng không đổi; endpoint `draft` không đổi; `draft` lên `alpha`; tên hợp lệ trong thư mục con | 0 |
| Endpoint đang có chuyển xuống `draft` | 1 |
| Gỡ submodule khi nhánh gốc còn nó | 1 |
| Cùng việc gỡ, `NX_BASE` là commit sạch trước đó | 0 |
| Xoá endpoint đã `deprecated`; `NX_BASE=HEAD` | 0, như vòng 1 |
| File mới rỗng, hoặc YAML không phải OpenAPI | 0, in `SKIPPED`; bước này không kiểm tính hợp lệ của đặc tả |

Trong Git Bash, submodule, tên có dấu cách, tên ngoài ASCII, file mới có ký tự xuống dòng trong tên, liên kết ở index và endpoint `draft` cho cùng kết quả: script trước 0, script mới 1. Ba chỗ khác Linux:

- `ln -s` chép file thay vì tạo liên kết, nên các trường hợp tạo liên kết trong cây làm việc không thử được gì.
- Tên có ký tự xuống dòng ở nhánh gốc: script trước đã thoát 1. Tên như vậy chỉ có ở index thì không thử được, vì git trên Windows không cho thêm.
- Nhánh gốc có `$ref` tới file khác: thoát 1 với cả hai script, trên Linux là 0. Quy tắc file tự đủ không cho trạng thái này vào `main`.

Các đoạn dưới lấy từ Linux, lược như vòng 1, thêm dòng `ok` của `wallet-ledger-v1.yaml`.

**Điểm A.**

```text
--- script trước: thay đổi thêm submodule
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
exit=0
--- script trước: thay đổi kế tiếp gỡ nó
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: contracts/ at 131fa48 holds an entry that is not a regular file: 160000 commit 28a2a71  contracts/openapi/sub
exit=1
--- script mới: thay đổi thêm submodule
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: contracts/ in the index holds an entry that is not a regular file: 160000 79191dd 0  contracts/openapi/sub
exit=1
--- script mới: gỡ submodule, NX_BASE là commit sạch trước đó
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
exit=0
```

**Điểm B.** Tên thử là hai đường dẫn hợp lệ nối bằng một ký tự xuống dòng.

```text
--- script trước: xoá balance
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
exit=0
--- script mới, cùng trường hợp
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: name not allowed in the working tree: $'contracts/openapi/notification-v1.yaml\ncontracts/openapi/wallet-ledger-v1.yaml'; use letters, digits, dot, underscore and hyphen, and the ending .yaml
check-contracts: name not allowed in the index: $'contracts/openapi/notification-v1.yaml\ncontracts/openapi/wallet-ledger-v1.yaml'; use letters, digits, dot, underscore and hyphen, and the ending .yaml
check-contracts: name not allowed in 5401fe2: $'contracts/openapi/notification-v1.yaml\ncontracts/openapi/wallet-ledger-v1.yaml'; use letters, digits, dot, underscore and hyphen, and the ending .yaml
exit=1
--- script trước: xoá cả file
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
exit=0
--- script mới, cùng trường hợp
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
check-contracts: name not allowed in the index: $'contracts/openapi/notification-v1.yaml\ncontracts/openapi/wallet-ledger-v1.yaml'; use letters, digits, dot, underscore and hyphen, and the ending .yaml
check-contracts: name not allowed in 5401fe2: $'contracts/openapi/notification-v1.yaml\ncontracts/openapi/wallet-ledger-v1.yaml'; use letters, digits, dot, underscore and hyphen, and the ending .yaml
exit=1
```

**Điểm D.** Hợp đồng thử `n.yaml` có `x-stability-level: draft` ở `GET /v1/wallets/me`.

```text
--- script trước: xoá balance
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No breaking changes to report, but the specs are different.
Run 'oasdiff diff' to see structural differences.
check-contracts: ok, contracts/openapi/n.yaml has no error and no unaccepted warning against 09b39a6
exit=0
--- script mới, cùng trường hợp
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 1 error, 0 warning, 0 info
error [response-required-property-removed] at contracts/openapi/n.yaml
  in API GET /v1/wallets/me
    removed the required property `balance` from the response with the `200` status
check-contracts: contracts/openapi/n.yaml has an error or an unaccepted warning, or could not be compared with a785147
exit=1
--- script trước: xoá endpoint
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
No breaking changes to report, but the specs are different.
Run 'oasdiff diff' to see structural differences.
check-contracts: ok, contracts/openapi/n.yaml has no error and no unaccepted warning against 09b39a6
exit=0
--- script mới, cùng trường hợp
$ bash scripts/check-contracts.sh oasdiff; echo exit=$?
1 changes: 1 error, 0 warning, 0 info
error [api-path-removed-without-deprecation] at contracts/openapi/n.yaml
  in API GET /v1/wallets/me
    API path removed without deprecation
check-contracts: contracts/openapi/n.yaml has an error or an unaccepted warning, or could not be compared with a785147
exit=1
```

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

- Một cảnh báo thật đi qua CI bằng dòng cho qua: chưa có thay đổi hợp đồng nào cần. Hành vi này mới thử trên bản clone tạm, ở cả Git Bash và Linux.

## Docs touched

- `docs/architecture/09-decisions/0010-load-and-contract-testing-tools.md`: mức chặn, lý do, đường cho qua, hệ quả, nguồn. Trạng thái giữ `accepted`.
- `changes/00-overall/design.md`: mức chặn ở mục 7.6.
- `docs/how-to/run-checks.md`: dòng của bước, mục "Cho qua một cảnh báo của oasdiff", bảng lỗi.
- `docs/topics/architecture/rest-api.md`: bước kiểm nay chặn cả cảnh báo; mỗi hợp đồng là một file tự đủ.
- `changes/stage-1/plan.md`: dòng về `contracts/openapi/` trong "Global Constraints"; hai chỗ của Task 3 ghi thêm rằng mức chặn đã đổi.
- `CLAUDE.md`: bản đồ thư mục.

## Self-check questions

1. oasdiff xếp việc xoá một trường khỏi câu trả lời vào `error`, còn xoá một trường khỏi thân yêu cầu vào `warning`. Vì sao hai việc này khác nhau với bên gọi?
2. Vì sao chỉ có đường cho qua cho `warning` mà không có cho `error`? Cần đổi phá vỡ thật thì làm gì?
3. Vì sao một dòng cho qua đã merge không được có hiệu lực nữa? Script biết dòng nào là mới bằng cách nào?
4. Vì sao phải dán cảnh báo vào bản ghi trước khi thêm dòng cho qua?
5. Một file `.oasdiff.yaml` ở gốc repo làm hỏng cổng kiểm bằng cách nào? Vì sao vừa từ chối file đó vừa truyền `--config`?
6. Vì sao một `$ref` tới URL làm phép so hai phiên bản mất ý nghĩa?
7. Vì sao một mục bị từ chối phải làm hỏng chính thay đổi thêm nó, không phải thay đổi sau?

## Owner result

Chưa có.

## Review hours

Chưa có.
