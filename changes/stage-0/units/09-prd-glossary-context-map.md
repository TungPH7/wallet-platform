---
title: "Đơn vị 09: PRD, bảng thuật ngữ, bản đồ miền nghiệp vụ"
---

## Unit

- Số và tên: 09, PRD, bảng thuật ngữ, bản đồ miền nghiệp vụ.
- Task trong kế hoạch: `changes/stage-0/plan.md`, Task 9, Step 1 đến Step 7.
- Nhánh: `stage-0/09-prd-glossary-context-map`, tạo từ `main` ở commit `c9c09ca`.
- Commit nội dung: `1ab914d` docs: add PRD v1, glossary and context map.
- Commit sau: đổi hướng sơ đồ sau lần kiểm hiển thị đầu trên GitHub; rồi ghi đường dẫn pull request, CI và hai lần kiểm hiển thị vào bản ghi này.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/9>

## What changed and why

- **`docs/features/prd.md`, PRD phiên bản 1.** Viết lại thiết kế tổng thành yêu cầu sản phẩm theo thứ tự của Task 9: vấn đề và người dùng (mục 4.2, 5, 5.1), 11 năng lực, mỗi năng lực liên kết tới thư mục tính năng của nó (5.2), câu chuyện người dùng và tiêu chí chấp nhận của chuyển tiền nội bộ (12.2 và các câu liên quan ở mục 6 và 2.3), ba nấc (5.3), ngoài phạm vi và điều không được làm (2.2, 2.3), yêu cầu xuyên suốt (6.6), và mục "Thiết kế chưa quyết". PRD không thêm phạm vi: mỗi khối ghi mục thiết kế làm nguồn; trạng thái xây không chép vào PRD mà để ở `feature.yaml` và `STATUS.md`.
- **28 tiêu chí chấp nhận `IT-01` đến `IT-28`** cho chuyển tiền nội bộ, chia sáu nhóm (luồng người dùng, xác thực và tenant, sổ cái, sự kiện và thông báo, quan sát, kiểm thử và chạy thật). Mỗi tiêu chí ứng với một câu của thiết kế, trích ở cột Nguồn. Không có tiêu chí về hạn mức, giữ tiền hay xác thực bổ sung, vì thiết kế mục 12.2 ghi rõ chặng 1 chưa làm các việc đó; PRD ghi điều này thành một mục riêng. Không có ngưỡng hay con số nào ngoài con số thiết kế cho (20 USD ở IT-28).
- **`docs/features/internal-transfer/README.md`.** Mục `## Tiêu chí hoàn thành` thành danh sách ô đánh dấu, mỗi dòng một tiêu chí của PRD, cùng số và cùng câu chữ, kèm liên kết tới mục của PRD. Giữ tiêu đề và câu giới thiệu; không sửa `feature.yaml`.
- **`docs/architecture/12-glossary.md`.** 39 thuật ngữ: đủ 20 thuật ngữ Task 9 yêu cầu, cộng từ vựng của bản đồ ngữ cảnh và tên các ngữ cảnh. Ba cột như Task 9 yêu cầu; xếp theo bảng chữ cái tiếng Việt, bỏ qua dấu thanh, như ghi ở đầu trang. Cột tiếng Anh ghi "đang dùng" khi tên đã có trong repo (thư mục tính năng, `feature.yaml`, mẫu bản ghi) và "đề xuất" khi chưa có; thiết kế không đặt tên tiếng Anh nào cho service, bảng hay sự kiện.
- **`docs/architecture/context-map.md`.** Một sơ đồ Mermaid với chín ngữ cảnh và năm quan hệ: bốn quan hệ Task 9 yêu cầu (Customer/Supplier giữa Ví và sổ cái và Điều phối thanh toán; Anticorruption Layer ở Kết nối ngân hàng; Published Language tới Thông báo; Open Host Service của Định danh) và một quan hệ thêm (Kết nối ngân hàng là bên cung cấp của Điều phối thanh toán), có trích câu thiết kế. Dưới sơ đồ: cách đọc, giải thích bốn kiểu quan hệ theo *Domain-Driven Design Reference* của Evans, bảng quan hệ kèm nguồn, các quan hệ chưa vẽ vì thiết kế chưa quyết, bảng ngữ cảnh (service ở mục 6.1, tên trong repo, loại lõi, hỗ trợ hay dùng sẵn) và lý do xếp loại.
- **`docs/architecture/09-decisions/0012-diagram-tooling.md`, trạng thái `proposed`.** Ghi bảng công cụ của thiết kế mục 9.3 và câu "Ba chặng đầu chỉ dùng Mermaid, Structurizr và tbls", rồi chọn sơ đồ luồng Mermaid có nhãn quan hệ cho bản đồ miền nghiệp vụ. Phương án đã xét: Context Mapper (theo kế hoạch) và Structurizr DSL (người viết trang thêm). Đây là lựa chọn của kế hoạch, không phải của thiết kế, nên chủ dự án chấp nhận hoặc bác khi review đơn vị này. Trang ghi bản Mermaid GitHub đang dùng (12.3.0) và cách xác định.
- **`CLAUDE.md` và `0011-documentation-structure.md`.** Bỏ `docs/architecture/12-glossary.md` khỏi danh sách "chưa có"; bản đồ thư mục của `CLAUDE.md` thêm ba trang mới.
- **Mục lục sinh lại** bằng `docs:gen`: `docs/architecture/README.md`, `docs/architecture/09-decisions/README.md`, `docs/features/README.md`.

Lựa chọn của người viết trong đơn vị này, chủ dự án cần xác nhận hoặc sửa:

1. BFF được xếp vào ngữ cảnh Cổng và biên: thiết kế có chín service cộng Keycloak, bản đồ có chín ngữ cảnh, nên một ngữ cảnh phải gồm hai service.
2. Cổng và biên là ngữ cảnh hỗ trợ, dù cổng API thuộc "lõi Java" ở thiết kế mục 2.1. Trang bản đồ giải thích chỗ khác nhau giữa hai nghĩa của chữ "lõi".
3. Quan hệ Kết nối ngân hàng và Điều phối thanh toán được gọi là Customer/Supplier; thiết kế chỉ ghi lời gọi gRPC.
4. Các tên tiếng Anh ghi "đề xuất" trong bảng thuật ngữ.

## Evidence

Ngày chạy: 2026-12-12. Máy cục bộ: Windows 10, Git Bash. Mọi lệnh công cụ chạy qua `mise exec --`.

### Sinh mục lục và kiểm tài liệu

```text
$ mise exec -- pnpm docs:gen
wrote docs/architecture/09-decisions/README.md
wrote docs/architecture/README.md
wrote docs/features/README.md
docs-tools gen: 3 file(s) written, 22 up to date
exit=0
$ mise exec -- pnpm docs:check
docs-tools check: ok, 122 topic and lab pages, 11 features, 34 other pages, 25 generated files up to date
exit=0
```

### Tiêu chí của PRD và của trang tính năng khớp nhau

Một script `node` tạm (không vào repo) lấy các dòng `| IT-NN | ... |` của PRD và các dòng `- [ ] IT-NN: ...` của `internal-transfer/README.md`, so số và câu chữ từng cặp; cùng script kiểm Unicode NFC, ký tự CR, và mọi số mục thiết kế được trích trong bốn trang mới:

```text
PRD criteria: 28 README criteria: 28
mismatches: 0
docs/features/prd.md NFC: true CR: false
docs/features/internal-transfer/README.md NFC: true CR: false
docs/architecture/12-glossary.md NFC: true CR: false
docs/architecture/context-map.md NFC: true CR: false
docs/architecture/09-decisions/0012-diagram-tooling.md NFC: true CR: false
CLAUDE.md NFC: true CR: false
docs/architecture/09-decisions/0011-documentation-structure.md NFC: true CR: false
cited sections: 10.1 11.1 11.3 12.1 12.2 2.1 2.2 2.3 4.2 5.1 5.2 5.3 6.1 6.2 6.3 6.4 6.6 7.1 7.2 7.6 9.3
not a design heading: (none)
```

Các mục một chữ số được trích (mục 1, 3, 5) cũng là tiêu đề có thật của thiết kế.

### Sơ đồ vẽ được bằng bản Mermaid mà GitHub dùng

Bản Mermaid của GitHub: trang hiển thị sơ đồ của GitHub (`https://viewscreen.githubusercontent.com/markdown/mermaid`) nạp gói `static/assets/mermaidMarkdown-20b4b27cacbfaf2217dc.js`; trong gói có lời gọi `renderer.draw(e,t,"12.3.0",C)`, tức Mermaid 12.3.0, ngày 2026-12-12.

Trước khi commit, sơ đồ được vẽ thử trong trình duyệt (Playwright) bằng `mermaid@12.3.0` tải từ jsDelivr: `mermaid.render` chạy không lỗi, đủ 10 nút và 5 nhãn cạnh (`Open Host Service: OAuth2, OIDC`, hai `Customer/Supplier`, `Published Language: sự kiện có lược đồ`, `Anticorruption Layer ở phía Kết nối ngân hàng`). Bản đầu dùng nhãn cạnh trong dấu nháy kép; tài liệu Mermaid không có ví dụ nào như vậy, nên commit `1ab914d` dùng dạng `-->|text|` có trong tài liệu, và đã vẽ thử lại. Bản vẽ thử này dùng hướng `flowchart LR`; hướng được đổi sau lần kiểm hiển thị đầu trên GitHub (mục dưới).

### Hiển thị trên GitHub

Lần 1, lúc `2026-12-11T20:51:18Z` (UTC, theo đồng hồ trình duyệt), commit `1ab914d`: mở <https://github.com/TungPH7/wallet-platform/blob/0e4dc2941f54c8467a93e3d4a42e3eab86358c77/docs/architecture/context-map.md> bằng Playwright (lúc kiểm, liên kết trỏ tới nhánh của đơn vị; nhánh đã xoá sau khi merge, nên nay nó trỏ tới commit đầu nhánh lúc merge). Trang có khối `section[data-type="mermaid"]`, trong đó một khung `iframe` trỏ tới `https://viewscreen.githubusercontent.com/markdown/mermaid` (602 x 485 điểm ảnh); ảnh chụp khung cho thấy sơ đồ đã vẽ, đủ khung "Các ngữ cảnh dùng Định danh", 10 hộp và 5 nhãn cạnh, chữ tiếng Việt hiện đúng dấu; dưới sơ đồ là phần "Cách đọc" và 3 bảng. Thấy một lỗi đọc: với hướng `flowchart LR`, mũi tên Open Host Service dừng ở viền khung ngay cạnh hộp Kết nối ngân hàng, sát đầu mũi tên Anticorruption Layer vào hộp đó, nên dễ đọc nhầm là Định danh chỉ nối tới Kết nối ngân hàng.

Sửa: đổi sang `flowchart TB`, Định danh và mạng chuyển mạch nằm trên khung. Vẽ thử bằng `mermaid@12.3.0`: mũi tên Open Host Service dừng ở viền trên của khung, mũi tên Anticorruption Layer đi vào trong khung tới hộp Kết nối ngân hàng. Phần "Cách đọc" ghi thêm điều này.

Lần 2, lúc `2026-12-11T20:53:55Z` (UTC, theo đồng hồ trình duyệt), commit `8d5e5e0`, cùng đường dẫn trên: khối nguồn bắt đầu bằng `flowchart TB`; khung `iframe` của `viewscreen.githubusercontent.com` (602 x 385 điểm ảnh) cho thấy sơ đồ đã vẽ, đủ 10 hộp và 5 nhãn cạnh. Mạng chuyển mạch và Định danh nằm trên khung; mũi tên Open Host Service dừng ở viền trên của khung; mũi tên Anticorruption Layer đi vào trong khung tới hộp Kết nối ngân hàng; hai mũi tên Customer/Supplier từ Kết nối ngân hàng và từ Ví và sổ cái tới Điều phối thanh toán; mũi tên nét đứt Published Language từ Ví và sổ cái tới Thông báo. Trong ảnh chụp, các nút phóng to, thu nhỏ, di chuyển của GitHub nằm đè lên góc phải dưới của khung và che một phần hộp Thông báo; đó là giao diện xem sơ đồ của GitHub, không phải nội dung của sơ đồ.

Ảnh chụp không đưa vào repo.

### Tự soát sau khi mở pull request

Đọc lại PRD, trang tính năng và bảng thuật ngữ, đối chiếu với thiết kế. Sửa hai chỗ trong commit ghi bản ghi này:

- PRD và `internal-transfer/README.md` từng ghi tiêu chí về hạn mức và giữ tiền "viết khi chặng 2 bắt đầu". Thiết kế không nói vậy: mục 11.1 chỉ xếp xác thực bổ sung khi chuyển tiền vào chặng 2, còn hạn mức và giữ tiền chỉ có ở bảng service mục 6.1 (service ví và sổ cái, chặng 1 và 2). Đã bỏ câu đó và thêm "Chặng nào làm hạn mức và giữ tiền" vào mục "Thiết kế chưa quyết" của PRD.
- Bảng thuật ngữ từng định nghĩa lát là nhóm service "nằm trong khoảng 8 GB RAM"; thiết kế mục 3 ghi 8 GB là mức hướng dẫn, không phải giới hạn cứng. Đã sửa câu định nghĩa.

### Không có thông tin về chủ dự án, không có đường dẫn máy

Tìm trong năm file mới các chuỗi: tên, tên tài khoản, đường dẫn ổ đĩa và thư mục người dùng, thư mục công cụ của máy, `@`, và các từ về kinh nghiệm, mục tiêu, lịch làm việc. Chỉ khớp các địa chỉ `https://` trong phần nguồn. `scripts/check-public-safety.sh`: `public-safety: no violations`.

### Toàn bộ kiểm tra

Lần chạy đầu báo 6 lỗi MD036 ở `prd.md` (chữ đậm dùng làm tiêu đề nhóm tiêu chí); đã đổi thành tiêu đề `####`. Lần chạy cuối, với mọi file của commit kể cả bản ghi này; lược mã màu, dòng `[INFO]` của Maven và các dòng cảnh báo `sun.misc.Unsafe` của Spotless:

```text
$ mise exec -- pnpm docs:gen && bash scripts/check.sh
docs-tools gen: 0 file(s) written, 25 up to date
== tools: mise install --locked
mise all tools are installed
== dependencies: pnpm install --frozen-lockfile
Already up to date
== public safety: self-test
self-test passed: 10 cases
== public safety: tracked files
public-safety: no violations
== markdown lint
Linting: 195 files
Summary: 0 issues in 0 files
== nx: lint, typecheck, test (all projects)
 NX   55 tasks: 55 succeeded, 51 cached
== java: format check (spotless)
== docs: generated files, manifest and links
docs-tools check: ok, 122 topic and lab pages, 11 features, 34 other pages, 25 generated files up to date
== all checks passed
exit=0
```

### CI

Commit nội dung `1ab914d`, workflow `ci`, lần chạy <https://github.com/TungPH7/wallet-platform/actions/runs/48872970115>: `gh pr checks 9 --watch` kết thúc với `check pass 26s` và `gitleaks pass 8s`; `gh run list` cho `"conclusion":"success"` với `headSha` `1ab914de66c55f0821664f8e75bc9e5d1dde8858`.

Commit sửa sơ đồ `8d5e5e0`, lần chạy <https://github.com/TungPH7/wallet-platform/actions/runs/48873562068>: `check pass 26s`, `gitleaks pass 11s`; `"conclusion":"success"` với `headSha` `8d5e5e04c47575702fabab740feceee0ac6851c2`.

Commit `b11194e`, lần chạy <https://github.com/TungPH7/wallet-platform/actions/runs/48874005022>: `check pass 30s`, `gitleaks pass 9s`; `"conclusion":"success"` với `headSha` `b11194e8c7b9a12bf179ba83947eaf0e1a9262f9`.

Sửa theo review (commit sau `b11194e`): IT-08 thu về phạm vi chặng 1; IT-01, IT-03, IT-04, IT-11, IT-17 ghi điều kiện trước còn chưa quyết (ví và số dư ban đầu, tenant thứ hai); IT-21 thu về contract test của chặng 1; ba điều tương ứng thêm vào mục "Thiết kế chưa quyết" của PRD. CI của commit sửa xem ở trang pull request.

## Docs touched

- `docs/features/prd.md`: mới.
- `docs/features/internal-transfer/README.md`: mục tiêu chí hoàn thành.
- `docs/architecture/12-glossary.md`, `docs/architecture/context-map.md`, `docs/architecture/09-decisions/0012-diagram-tooling.md`: mới.
- `docs/architecture/09-decisions/0011-documentation-structure.md`: bỏ bảng thuật ngữ khỏi danh sách "chưa có".
- `CLAUDE.md`: bản đồ thư mục và danh sách "chưa có".
- `docs/architecture/README.md`, `docs/architecture/09-decisions/README.md`, `docs/features/README.md`: sinh lại bằng `docs:gen`.
- `changes/stage-0/units/09-prd-glossary-context-map.md`: mới, bản ghi này.

## Self-check questions

1. Vì sao Ví và sổ cái là ngữ cảnh lõi còn Thông báo thì không? Nếu service thông báo tắt một giờ thì hệ thống mất gì; nếu sổ cái ghi một lệnh hai lần thì mất gì? Tiêu chí nào trong `IT-01` đến `IT-28` bảo vệ từng trường hợp?
2. Lớp chống nhiễm là gì? Trong hệ thống này nó nằm ở ngữ cảnh nào, ngăn cái gì lan vào trong, và nó liên quan thế nào tới yêu cầu "bộ giả lập, sandbox và kết nối thật thay được cho nhau bằng cấu hình" ở thiết kế mục 5.3?
3. Kể các tiêu chí chấp nhận về đúng đắn của sổ cái trong chuyển tiền nội bộ (số dư không đủ, nợ bằng có, nguyên tử, gửi lại hai lần, chỉ ghi thêm). Với `IT-14` và `IT-16`, test nào chứng minh được, và vì sao chuyển tiền nội bộ không cần saga?
4. Vì sao không có tiêu chí nào về hạn mức trong chặng 1, dù năng lực ví và sổ cái có hạn mức?
5. Open Host Service và Published Language khác nhau thế nào? Quan hệ giữa Định danh và các ngữ cảnh khác thuộc kiểu nào, quan hệ giữa sổ cái và thông báo thuộc kiểu nào?
6. Vì sao bản đồ vẽ bằng Mermaid mà không bằng Context Mapper? Chọn như vậy thì mất gì?

## Owner result

Chưa có.

## Review hours

Chưa có.
