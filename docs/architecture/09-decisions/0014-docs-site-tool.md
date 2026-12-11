---
title: "0014. Trang web tài liệu: Docusaurus, dựng từ thư mục docs/"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 11.

## Context and Problem Statement

Thiết kế tổng mục 9.2 điểm 12 đòi một trang web tài liệu có thanh bên và tìm kiếm toàn văn, dựng từ chính các file trong `docs/`, và để việc chọn công cụ cho chặng 0. Thư mục `docs/` đã có hình dạng riêng trước khi có trang web: 187 file Markdown lúc chạy thử với phần khai báo riêng (`tier`, `build_status`, `learn_status`...), `README.md` mục lục và `STATUS.md` do docs-tools sinh (không có phần khai báo, dòng đầu là một comment HTML), sơ đồ Mermaid trong `c4-views.md` và `context-map.md`, liên kết dạng `<https://...>`, liên kết tương đối tới file ngoài `docs/` (`changes/`, `CLAUDE.md`) và tới file không phải Markdown (`workspace.dsl`). Trang web phải đọc thư mục đó như nó đang là: sửa trang để vừa công cụ là trái với quy tắc "tài liệu mô tả hệ thống như nó đang là" và làm GitHub hiển thị khác đi.

Hai ứng viên, năm tiêu chí và luật chọn lấy từ kế hoạch chặng 0 (`changes/stage-0/plan.md`, Task 11), không phải lựa chọn của người viết trang này. Trang ghi kết quả lần chạy thử ngày 2026-12-12 trên chính thư mục `docs/` của repo; chủ dự án chấp nhận hoặc bác khi review đơn vị 11.

## Decision Drivers

Năm tiêu chí của kế hoạch, kiểm trên `docs/` của repo:

1. Build thành công từ `docs/` mà không chuyển hay sửa file nào trong đó.
2. `docs/architecture/c4-views.md` hiển thị hai sơ đồ Mermaid.
3. Tìm `sổ cái` và `đối soát` (có dấu) ra đúng trang.
4. Các trang có trường khai báo riêng (`tier`, `build_status`) và có ký tự `<`, `{` trong thân vẫn build được.
5. Thanh bên hiện theo cấu trúc thư mục, dùng `title` trong phần khai báo.

Luật chọn của kế hoạch: ứng viên đạt cả năm thì được chọn; nếu cả hai đạt, chọn Docusaurus, vì Mermaid có ở mọi trang kiến trúc và được plugin chính thức lo, còn tìm kiếm có đường lui chính thức là DocSearch; nếu không ứng viên nào đạt, dừng và báo.

Thêm từ thiết kế: không có dịch vụ ngoài, phân tích hay telemetry nào chạy mà không ghi rõ; mọi giao diện công khai ghi rõ đây là môi trường thử nghiệm (mục 2.3 điều 4).

## Considered Options

- Docusaurus 3.10.2 (`@docusaurus/core`), tìm kiếm bằng plugin cộng đồng `@easyops-cn/docusaurus-search-local` 0.55.3, Mermaid bằng `@docusaurus/theme-mermaid` 3.10.2
- VitePress 1.6.4, tìm kiếm có sẵn (`search.provider: 'local'`), Mermaid bằng plugin cộng đồng `vitepress-plugin-mermaid` 2.0.17
- Material for MkDocs (loại trước khi chạy thử, ở thiết kế mục 9.2 điểm 12)
- Starlight (loại trước khi chạy thử, ở kế hoạch Task 11)

## Decision Outcome

Chosen option: "Docusaurus 3.10.2", because theo luật chọn của kế hoạch: Docusaurus đạt cả năm tiêu chí, VitePress không đạt tiêu chí 3 (kết quả ở mục Confirmation). Kể cả nếu VitePress đạt cả năm, luật vẫn chọn Docusaurus.

**Lựa chọn này dựa trên một luật đếm cho tiêu chí 3 mà chủ dự án cần chấp nhận trước.** Luật đó do phiên điều phối đặt ngày 2026-12-12, sau khi đã thấy kết quả chạy thử, không đặt trước khi chạy (nội dung luật ở mục Confirmation). Theo đúng danh sách trang lấy từ grep trước khi chạy, cả hai ứng viên đều không đạt tiêu chí 3: Docusaurus ra 14 trong 15 trang với `sổ cái` và 6 trong 7 với `đối soát`; VitePress ra 11 trong 15 và 6 trong 7. Khi đó không ứng viên nào đạt cả năm, và luật chọn của kế hoạch là dừng và báo, không chọn công cụ nào. Nếu chủ dự án không chấp nhận luật đếm, quyết định này phải mở lại.

Loại VitePress, vì tìm kiếm có sẵn của nó chỉ hiện 16 kết quả đầu (giới hạn viết cứng trong giao diện, không có tuỳ chọn trong tài liệu để đổi), nên tìm `sổ cái` chỉ ra 11 trong 14 trang theo luật đếm. Ngoài ra, ở cấu hình mặc định, một trang có `${{ runner.os }}` trong dấu nháy ngược bị Vue đọc như biểu thức và hiện trắng mà lệnh build vẫn thoát 0.

Loại Material for MkDocs, vì thiết kế mục 9.2 điểm 12 đã loại: dự án đã ngừng phát triển tính năng, chỉ còn sửa lỗi nghiêm trọng và lỗ hổng bảo mật tới ngày 2027-05-05, trước khi dự án này xong (xem [0011](0011-documentation-structure.md)).

Loại Starlight, vì trình nạp nội dung chính thức của nó chỉ đọc `src/content/docs/` của chính trang; muốn đọc `docs/` của repo phải thay trình nạp đó bằng cách mà tài liệu của Starlight không mô tả (mục More Information).

Trang nằm ở `apps/docs-site/`, chạy bằng `mise exec -- pnpm nx build docs-site` và là một bước của `scripts/check.sh`. Đưa trang lên mạng thuộc chặng 4 (thiết kế mục 7.2); hiện trang chưa được đăng ở đâu.

### Cấu hình làm cho Docusaurus đọc được `docs/` như nó đang là

Mọi điều dưới đây nằm trong `apps/docs-site/docusaurus.config.js`; không trang nào trong `docs/` bị sửa.

- `markdown.format: 'detect'`: file `.md` được đọc theo CommonMark, không theo MDX. Ở mặc định (`'mdx'`), build hỏng ở 14 trang, vì MDX không nhận liên kết `<https://...>` và comment `<!-- -->`. Tài liệu của Docusaurus ghi chế độ CommonMark "is experimental and currently has a few limitations".
- `numberPrefixParser: false`: giữ `01-`, `09-`, `0001-` trong đường dẫn trang. Ở mặc định Docusaurus bỏ tiền tố số, nên liên kết tới thư mục như `09-decisions/` hỏng.
- `markdown.hooks.onBrokenMarkdownLinks` là một hàm: liên kết tương đối tới file trong repo nhưng ngoài `docs/` (25 liên kết tới `changes/` và `CLAUDE.md`) được đổi thành liên kết tới file đó trên GitHub; liên kết hỏng khác làm build thất bại. `onBrokenLinks`, `onBrokenAnchors` và `onDuplicateRoutes` đặt `'throw'` (hai cái sau mặc định chỉ cảnh báo): không kiểm tra liên kết nào bị tắt.
- `markdown.parseFrontMatter`: (a) trang không có phần khai báo (các `README.md` mục lục và `STATUS.md` do docs-tools sinh) lấy tiêu đề từ dòng `#` đầu tiên; thiếu điều này, thanh bên hiện chữ `README` cho mọi thư mục; (b) trang trùng tên thư mục (`topics/distributed-systems/distributed-systems.md`) giữ tên file trong đường dẫn, vì Docusaurus coi file đó là trang mục lục của thư mục và nó trùng đường dẫn với `README.md` cạnh nó.
- `sidebarItemsGenerator` với `isCategoryIndex` chỉ nhận `README.md` làm trang mục lục của thư mục (mặc định nhận cả `index.md` và `<tên thư mục>.md`).
- `@mermaid-js/layout-elk` 1.0.2 có trong `devDependencies`, dù không sơ đồ nào dùng bố cục ELK: thiếu gói này, build hỏng với `Module not found: Error: Can't resolve '@mermaid-js/layout-elk'`. Docusaurus ghi gói này là phụ thuộc tuỳ chọn cho bố cục ELK.
- `apps/docs-site/package.json` không có `"type": "module"`: mã Docusaurus sinh ra (`.docusaurus/registry.js`) dùng `require.resolveWeak`, và khi `package.json` gần nhất khai ES module thì build hỏng với `TypeError: require.resolveWeak is not a function`.

### Consequences

- Good, because trang dựng thẳng từ `docs/`, không sửa trang nào, và vẫn dừng build khi có liên kết hỏng.
- Good, because Mermaid do plugin chính thức của Docusaurus vẽ; hai sơ đồ C4 hiện đủ nút và nhãn quan hệ.
- Good, because tìm kiếm chạy trong trình duyệt từ chỉ mục dựng lúc build; trang không gọi dịch vụ ngoài nào.
- Bad, because chế độ CommonMark của Docusaurus còn thử nghiệm; một bản Docusaurus sau có thể đổi cách đọc `.md`. Nâng Docusaurus thì chạy lại năm tiêu chí.
- Bad, because tìm kiếm tại chỗ là plugin cộng đồng; đường lui chính thức (Algolia DocSearch) là dịch vụ ngoài, cần đăng ký và trang phải đăng công khai.
- Bad, because cấu hình có ba hàm do repo tự viết (đổi liên kết ra ngoài `docs/`, lấy tiêu đề và đường dẫn trong `parseFrontMatter`, chọn trang mục lục của thư mục); mỗi hàm phải được giữ cùng quy ước của docs-tools.
- Bad, because `@docusaurus/theme-mermaid` 3.10.2 khai `mermaid >=11.6.0`, nên pnpm cài Mermaid 12.4.1, một bản lớn ra sau Docusaurus 3.10.2 (Mermaid 12.0.0 ngày 2026-09-10, Docusaurus 3.10.2 ngày 2026-07-10). `@mermaid-js/layout-elk` 1.0.2 cần Mermaid 12, còn `@docusaurus/theme-mermaid` khai `@mermaid-js/layout-elk ^0.1.9`, nên `pnpm peers check` báo một phụ thuộc ngang hàng không khớp. Hai sơ đồ C4 hiện đúng với tổ hợp này.
- Bad, because build chậm: khoảng 1 phút 50 giây khi chưa có cache trên máy (VitePress khoảng 35 giây trên cùng thư mục). Cache của Nx và `nx affected` giảm chỗ này (mục Confirmation).
- Neutral, because Docusaurus kiểm npm xem có bản mới hơn mỗi lần chạy trên máy (gói `update-notifier`); đó là một yêu cầu tới registry npm, không gửi dữ liệu về trang. `scripts/check.sh` đặt `NO_UPDATE_NOTIFIER=1` để tắt; trên CI gói này tự tắt.

### Confirmation

Lần chạy thử ngày 2026-12-12, Windows 10, Git Bash, Node 24.17.0 và pnpm 11.8.0 qua mise. Mỗi ứng viên dựng trong một thư mục thử ngoài repo, trỏ vào `docs/` của repo bằng đường dẫn; sau mọi lần build, `git status --short docs/` không in gì. Tiêu chí 2, 3, 5 và phần hiển thị của tiêu chí 4 được kiểm bằng trình duyệt trên bản build chạy tại máy (`docusaurus serve`, `vitepress preview`). Lệnh và kết quả đầy đủ ở bản ghi đơn vị `changes/stage-0/units/11-docs-site.md`.

Ảnh chụp các ô kiểm bằng trình duyệt (tiêu chí 2, 3 với cả hai cụm từ, và 5, cho cả hai công cụ) nằm ngoài repo và không đính vào pull request.

#### Ba luật đọc kết quả, do phiên điều phối đặt sau khi thấy kết quả

Ba luật dưới đây do phiên điều phối đặt ngày 2026-12-12, sau lần chạy thử và sau vòng soát đầu. Chúng không được đặt trước khi chạy. Mỗi luật áp như nhau cho cả hai công cụ, và con số theo cách đọc chặt vẫn ghi cạnh mỗi kết luận, để chủ dự án có thể áp cách đọc chặt thay vào.

1. **Thế nào là cấu hình (tiêu chí 1, 4, 5).** Cấu hình là đặt một tuỳ chọn mà tài liệu của công cụ mô tả, kể cả tuỳ chọn nhận một hàm do repo viết, miễn hàm đó nằm trong file cấu hình và được liệt kê. Với Docusaurus, đó là `parseFrontMatter`, `markdown.hooks.onBrokenMarkdownLinks` và `sidebarItemsGenerator`. Với VitePress, đó là `markdown.config` (thêm luật markdown-it), `vite.plugins`, `rewrites`, `themeConfig.sidebar` và `search.options._render`. Không phải cấu hình: sửa trang trong `docs/`, hoặc thay hay chép một component nội bộ của công cụ.
2. **Trang mong đợi của tiêu chí 3.** Tập trang mong đợi là các trang mà chữ hiện trên trang có cụm từ. Một trang chỉ có cụm từ trong mã nguồn của khối Mermaid thì bị loại khỏi tập, cho cả hai công cụ. Lý do: sơ đồ được vẽ trong trình duyệt, nên chỉ mục dựng lúc build của cả hai công cụ không thấy nhãn của sơ đồ. Trang duy nhất bị loại là `c4-views.md`. Như vậy `sổ cái` còn 14 trang, `đối soát` còn 6.
3. **Tiêu chí 4 xét trên trang thật của `docs/`.** Các dòng của trang thử tự tạo chỉ là quan sát, ghi theo cùng một cách cho cả hai công cụ.

#### Tiêu chí 3: màn hình nào được xét

- **Docusaurus** được xét trên trang kết quả đầy đủ `/search` của plugin. Trang này lấy tối đa 100 kết quả (`searchByWorker(..., 100)` ở dòng 49 của `dist/client/client/theme/SearchPage/SearchPage.jsx`, gói `@easyops-cn/docusaurus-search-local` 0.55.3).
- **Ô tìm nhanh trên thanh điều hướng của Docusaurus** chỉ hiện `searchResultLimits` kết quả, mặc định 8 (README của plugin; `Joi.number().default(8)` ở dòng 23 của `dist/server/server/utils/validateOptions.js`). Lần chạy lại cho thấy đúng 8 dòng với `sổ cái`, kèm liên kết "Xem tất cả kết quả được tìm thấy". Nếu chỉ xét ô này, Docusaurus cũng bị giới hạn và cũng không đạt.
- **VitePress** chỉ có ô tìm kiếm, không có trang kết quả, nên được xét trên ô đó. Ô này hiện tối đa 16 kết quả.

Có hay không có một trang kết quả đầy đủ là khác biệt thật giữa hai công cụ, nên cách xét này được giữ. Nó vẫn là một lựa chọn: chủ dự án cần biết rằng hai công cụ không được xét trên cùng một kiểu màn hình.

#### Trang chứa cụm từ

Lấy trước khi chạy, bằng `grep -rli` trên `docs/**/*.md`:

- `sổ cái` có trong 15 trang.
- `đối soát` có trong 7 trang.

Trong đó `c4-views.md` chỉ có hai cụm từ này trong nhãn của sơ đồ Mermaid, không có trong chữ của trang.

#### Mười ô

| # | Tiêu chí | Docusaurus 3.10.2 | VitePress 1.6.4 |
| --- | --- | --- | --- |
| 1 | Build từ `docs/`, không sửa file nào | Đạt. `docusaurus build` thoát 0, 189 trang HTML, `onBrokenLinks: 'throw'`. Cấu hình ở mục trên. Ở mặc định build hỏng: `MDX compilation failed` ở 14 trang | Đạt. `vitepress build` thoát 0, 188 trang. Cấu hình gồm `rewrites` (`README.md` thành `index.md`), một luật markdown-it đổi liên kết ra ngoài `docs/` và tới `workspace.dsl`, và một plugin Vite để bản build phía server tìm thấy `vue` (trang nằm ngoài thư mục của trang web). Ở mặc định build hỏng: 73 dòng `Found dead link` |
| 2 | `c4-views.md` hiện hai sơ đồ | Đạt. Hai `svg`: 31 nút và 41 nhãn quan hệ; 11 nút và 10 nhãn. Nhãn HTML hiện đúng | Đạt. Hai `svg`, cùng số nút và nhãn |
| 3 | Tìm `sổ cái`, `đối soát` ra đúng trang | Đạt theo luật 2, xét trên trang `/search`. `sổ cái`: 14 trong 14 (đọc chặt: 14 trong 15), trang đầu là "Ví và sổ cái". `đối soát`: 6 trong 6 (đọc chặt: 6 trong 7), trang đầu là "Đối soát cuối ngày và báo cáo". Theo cách đọc chặt: không đạt | Không đạt, xét trên ô tìm kiếm, tối đa 16 kết quả. `sổ cái`: 11 trong 14 (đọc chặt: 11 trong 15); thiếu `01-introduction-and-goals`, `0005`, `STATUS.md`, kể cả khi tiêu đề trang đã được thêm vào chỉ mục bằng `_render`. `đối soát`: 6 trong 6 (đọc chặt: 6 trong 7). Theo cách đọc chặt: cũng không đạt |
| 4 | Trường khai báo riêng; `<`, `{` trong thân | Đạt trên trang thật. 122 trang kiến thức và lab có trường riêng đều build. Trong `docs/` không có `<` hay `{` trần ngoài khối mã. Có 52 dòng chứa liên kết `<https://...>`, 26 comment `<!-- -->`, và `{` trong dấu nháy ngược ở 3 trang; tất cả hiện đúng ở cấu hình đã nêu | Đạt trên trang thật, với cấu hình. Cấu hình gồm một luật markdown-it thoát `{`, `}`, gắn qua tuỳ chọn `markdown.config` có trong tài liệu. Đây là cấu hình theo luật 1, cùng chuẩn với các hàm hook của Docusaurus. Ở mặc định, trang 0009 có `${{ runner.os }}` trong dấu nháy ngược và hiện trắng; log có `TypeError: Cannot read properties of undefined (reading 'os')`, nhưng build vẫn thoát 0 |
| 5 | Thanh bên theo thư mục, dùng `title` | Đạt. Thanh bên tự sinh theo thư mục, nhãn là `title`. Mỗi thư mục hiện bằng tiêu đề `README.md` của nó, thứ tự theo tên file | Đạt, với cấu hình. VitePress không tự sinh thanh bên. Một hàm trong file cấu hình đọc thư mục và `title`, rồi đặt kết quả vào tuỳ chọn `themeConfig.sidebar` có trong tài liệu; đây là cấu hình theo luật 1. Thanh bên hiện theo thư mục, nhãn là `title` |

Tổng: Docusaurus đạt 5 trên 5, VitePress đạt 4 trên 5. Theo luật chọn của kế hoạch, chọn Docusaurus.

Theo cách đọc chặt của tiêu chí 3, cả hai đạt 4 trên 5. Không ứng viên nào đạt cả năm, và kế hoạch coi đó là dừng và báo.

#### Quan sát trên trang thử (tiêu chí 4, không tính vào kết luận)

Trang thử nằm ngoài repo. Nó có năm dòng: (A) `a < b`, `x<5`; (B) `{tenantId}`, `{a, b}`; (C) `{{ 1 + 1 }}`; (D) `List<String>` ngoài dấu nháy ngược; (E) `<` và `{` trong dấu nháy ngược.

| Dòng | Docusaurus (CommonMark) | VitePress (có luật thoát `{`, `}`) |
| --- | --- | --- |
| A, B, C, E | Hiện nguyên văn | Hiện nguyên văn |
| D | Hiện `List`, phần `<String>` mất mà build không báo gì. Theo CommonMark, `<String>` là HTML thô | Build thoát 1: `Element is missing end tag` |

GitHub cũng hiện `List` với cùng dòng. Kết quả của API hiển thị Markdown của GitHub (`gh api markdown`, chế độ `gfm`): `<p>Kiểu trả về là List trong Java. ...</p>`.

Repo có chốt chặn cho trường hợp này: luật `MD033/no-inline-html` của bước markdownlint trong `check.sh` từ chối một trang có `List<String>` ngoài dấu nháy ngược (lệnh và kết quả ở bản ghi đơn vị).

Kiểm sau khi dựng `apps/docs-site/` (bản build ở thư mục của app): tiêu đề trang, thanh điều hướng, dải thông báo trên cùng và chân trang ghi rõ môi trường thử nghiệm, `<html lang="vi">`, hai sơ đồ C4 hiện đủ, tìm `sổ cái` cho cùng 14 trang. Trong suốt các lần duyệt, trình duyệt không gửi yêu cầu nào ra ngoài máy.

Nx (Nx 24.1.1): target `build` của `docs-site` khai `cache: true`, đầu vào `default`, `^default` và `{workspaceRoot}/docs/**/*`, đầu ra `{projectRoot}/build`. Bốn lần kiểm:

| Lần kiểm | Kết quả |
| --- | --- |
| Build hai lần liền | Lần hai `[existing outputs match the cache, left as is]`, `Cache: 1/1 hit` |
| Sửa một ký tự trong `docs/topics/distributed-systems/cap-theorem.md` | `Cache: 0/1 hit`, build lại; hoàn lại file thì `[local cache]` |
| Commit chỉ sửa `docs/`, `nx affected -t build --base=HEAD~1` | Chạy `docs-site:build`; `nx show projects --affected` có `docs-site` |
| Commit chỉ sửa `libs/java`, cùng lệnh | `No tasks were run`; dự án bị ảnh hưởng chỉ có `dev.walletplatform:build-smoke` |

Nâng Docusaurus, plugin tìm kiếm hay Mermaid thì chạy lại năm tiêu chí.

## Pros and Cons of the Options

### Docusaurus

- Good, because tuỳ chọn `path` của plugin tài liệu đọc thư mục ngoài trang web.
- Good, because Mermaid có plugin chính thức; thanh bên tự sinh theo thư mục.
- Good, because có hook cho liên kết Markdown hỏng và cho phần khai báo, nên chỉnh được cách đọc `docs/` mà không sửa trang.
- Bad, because `.md` mặc định được đọc như MDX; chế độ CommonMark còn thử nghiệm.
- Bad, because tìm kiếm tại chỗ chỉ có plugin cộng đồng; tìm không dấu (`doi soat`) không ra trang "Đối soát cuối ngày và báo cáo".
- Bad, because ô tìm nhanh trên thanh điều hướng chỉ hiện 8 kết quả theo mặc định (`searchResultLimits`); danh sách đủ nằm ở trang `/search`, mở bằng liên kết cuối ô.
- Bad, because build chậm hơn VitePress khoảng ba lần trên cùng thư mục.

### VitePress

- Good, because tìm kiếm tại chỗ có sẵn; tìm không dấu (`doi soat`) vẫn ra trang "Đối soát cuối ngày và báo cáo" đầu tiên.
- Good, because build nhanh (khoảng 35 giây).
- Bad, because mỗi trang Markdown được dịch thành component Vue: `{{ }}` ở chữ thường và cả trong dấu nháy ngược bị đọc như biểu thức, thẻ HTML không đóng làm build hỏng.
- Bad, because tìm kiếm chỉ hiện 16 kết quả và không có trang kết quả đầy đủ. Tài liệu của tìm kiếm tại chỗ không có tuỳ chọn nào đổi số này. `miniSearch.searchOptions` chuyển thẳng cho MiniSearch, và `SearchOptions` của MiniSearch cũng không có tuỳ chọn giới hạn số kết quả.
- Bad, because tìm kiếm bỏ phần chữ đứng trước tiêu đề đầu tiên của trang. Trang của repo không có tiêu đề `#` trong thân, nên tiêu đề và đoạn mở đầu không được tìm nếu không cấu hình thêm.
- Neutral, because giới hạn 16 có thể gỡ bằng cách thay component nội bộ `VPLocalSearchBox.vue` qua alias của Vite, một cách tài liệu của VitePress có mô tả. Cách này không được thử và bị để ngoài phạm vi, vì hai lẽ. Thứ nhất, nó buộc repo giữ một bản sao của component nội bộ, khác với đặt một tuỳ chọn cấu hình (luật 1 ở mục Confirmation). Thứ hai, chính tài liệu đó ghi: "Since the components are internal, there is a slight chance their name is updated between minor releases."
- Bad, because không có thanh bên tự sinh; plugin Mermaid là plugin cộng đồng, bản cuối 2.0.17 ra ngày 2024-09-24 và chỉ nhận Mermaid 10 hoặc 11.

### Material for MkDocs

- Good, because đọc Markdown thẳng từ một thư mục, có tìm kiếm tại chỗ.
- Bad, because đã ngừng phát triển tính năng; bảo trì kết thúc ngày 2027-05-05, trước khi dự án xong.

### Starlight

- Good, because có tìm kiếm tại chỗ và thanh bên tự sinh.
- Bad, because trình nạp chính thức `docsLoader()` chỉ nhận một tuỳ chọn `generateId`, thư mục gốc cố định là `src/content/docs/`.

## More Information

Nguồn, đọc ngày 2026-12-12:

- Kế hoạch chặng 0, Task 11 (`changes/stage-0/plan.md`): hai ứng viên, năm tiêu chí, luật chọn. Thiết kế tổng mục 9.2 điểm 12, mục 2.3 điều 4, mục 7.2 (`changes/00-overall/design.md`).
- Phiên bản, từ registry npm (`pnpm view <gói> version time`): `@docusaurus/core` 3.10.2 (2026-07-10; nhãn `canary` là 4.0.0-canary), `@easyops-cn/docusaurus-search-local` 0.55.3 (2026-07-29), `vitepress` 1.6.4 (2025-08-05; nhãn `next` là 2.0.0-alpha.21 ngày 2026-10-25), `vitepress-plugin-mermaid` 2.0.17 (2024-09-24, `peerDependencies` `mermaid: '10 || 11'`, `vitepress: '^1.0.0 || ^1.0.0-alpha'`), `mermaid` 12.4.1 (12.0.0 ngày 2026-09-10), `@mermaid-js/layout-elk` 1.0.2 (`peerDependencies` `mermaid: ^12.0.0`), `@astrojs/starlight` 0.43.3. So với bảng của kế hoạch: Docusaurus 3.10 nay là 3.10.2; VitePress vẫn 1.6.4 là bản ổn định mới nhất.
- Docusaurus, plugin tài liệu: <https://docusaurus.io/docs/api/plugins/@docusaurus/plugin-content-docs>. `path` "Path to the docs content directory on the file system, relative to site directory"; `sidebarPath` để trống thì "create a fully autogenerated sidebar"; `numberPrefixParser` "Use `false` to disable this behavior".
- Docusaurus, cấu hình site: <https://docusaurus.io/docs/api/docusaurus-config>. `markdown.format` mặc định `'mdx'`; `markdown.mermaid`; `markdown.hooks.onBrokenMarkdownLinks`; `onBrokenLinks` mặc định ném lỗi; `onBrokenAnchors` và `onDuplicateRoutes` mặc định chỉ cảnh báo; `onBrokenMarkdownLinks` cấp site "Deprecated in Docusaurus v3.9". Kiểu của hook trong gói `@docusaurus/types` 3.10.2 (`src/markdown.d.ts`): hàm trả về `void | string`, chuỗi trả về thay cho đường dẫn của liên kết.
- Docusaurus, MDX và CommonMark: <https://docusaurus.io/docs/markdown-features>. "By default, Docusaurus v3 uses the MDX format for all files (including .md files)"; `'detect'` đọc `.md` theo CommonMark; "The CommonMark support is experimental and currently has a few limitations"; `parseFrontMatter` để thay hoặc bổ sung bộ đọc phần khai báo.
- Docusaurus, thanh bên tự sinh: <https://docusaurus.io/docs/sidebar/autogenerated>. Trang mục lục của thư mục là `index`, `README` hoặc file trùng tên thư mục; thay được bằng `isCategoryIndex` truyền qua `sidebarItemsGenerator`; thứ tự theo tên file và thư mục.
- Docusaurus, sơ đồ: <https://docusaurus.io/docs/markdown-features/diagrams>. Cài `@docusaurus/theme-mermaid`, bật `markdown.mermaid: true`; "The `elk` layout engine is heavier and can be enabled by installing the optional `@mermaid-js/layout-elk` dependency".
- Docusaurus, tìm kiếm: <https://docusaurus.io/docs/search>. "Docusaurus provides first-class support for Algolia DocSearch"; tìm kiếm tại chỗ thuộc nhóm "maintained by the community".
- Plugin tìm kiếm: <https://github.com/easyops-cn/docusaurus-search-local>. Tuỳ chọn `docsDir`, `docsRouteBasePath`, `indexBlog`, `hashed`, `language` (các ngôn ngữ của lunr-languages; gói `lunr-languages` 1.24.0 có `lunr.vi.js`). Tuỳ chọn `askAi` không bật thì gói coi `open-ask-ai` là module ngoài và không nạp (`dist/server/server/index.js` của bản 0.55.3). Bảng tuỳ chọn của README: "`searchResultLimits` | number | `8` | Limit the search results.". Trong gói đã cài: `searchResultLimits: utils_validation_1.Joi.number().default(8)` ở dòng 23 của `dist/server/server/utils/validateOptions.js`; trang `/search` gọi `searchByWorker(versionUrl, searchContext, searchQuery, 100)` ở dòng 49 của `dist/client/client/theme/SearchPage/SearchPage.jsx`.
- `update-notifier` 6.0.2 (Docusaurus gọi trong `bin/beforeCli.mjs`): README của gói ghi "Users can also opt-out by setting the environment variable `NO_UPDATE_NOTIFIER` with any value or by using the `--no-update-notifier` flag"; mã của gói cũng tắt khi chạy trên CI (`is-ci`). CLI của Docusaurus từ chối cờ `--no-update-notifier` (`error: unknown option`), nên dùng biến môi trường. Không tìm thấy telemetry nào trong tài liệu hay mã của Docusaurus 3.10.2.
- VitePress 1.6.4, tài liệu bản 1: <https://vuejs.github.io/vitepress/v1/reference/site-config> (`srcDir`, `rewrites`, `ignoreDeadLinks`), <https://vuejs.github.io/vitepress/v1/reference/default-theme-search> (`provider: 'local'`, MiniSearch, `_render`, `search: false`), <https://vuejs.github.io/vitepress/v1/guide/using-vue> ("By default, all fenced code blocks are automatically wrapped with `v-pre`"; trang không nói gì về mã trong dấu nháy ngược), <https://vuejs.github.io/vitepress/v1/guide/routing> (`rewrites` dùng `path-to-regexp`), <https://vitepress.dev/reference/default-theme-sidebar> (thanh bên khai tay trong `themeConfig.sidebar`). Trang <https://vitepress.dev> hiện mô tả bản 2.0.0-alpha.21.
- VitePress 1.6.4, mở rộng giao diện mặc định: <https://vuejs.github.io/vitepress/v1/guide/extending-default-theme>. "You can use Vite's aliases to replace default theme components with your custom ones"; "Since the components are internal, there is a slight chance their name is updated between minor releases." Tuỳ chọn `markdown.config` (thêm luật markdown-it): <https://vuejs.github.io/vitepress/v1/guide/markdown>, mục Advanced Configuration. Trang tìm kiếm <https://vuejs.github.io/vitepress/v1/reference/default-theme-search> không có tuỳ chọn hay câu nào về số kết quả. `SearchOptions` của MiniSearch: <https://lucaong.github.io/minisearch/types/MiniSearch.SearchOptions.html> (`bm25`, `boost`, `boostDocument`, `boostTerm`, `combineWith`, `fields`, `filter`, `fuzzy`, `maxFuzzy`, `prefix`, `processTerm`, `tokenize`, `weights`; không có giới hạn số kết quả).
- Mã nguồn VitePress 1.6.4 trong gói đã cài: giới hạn ở dòng 165 của `dist/client/theme-default/components/VPLocalSearchBox.vue`, `.slice(0, 16) as (SearchResult & Result)[]` (dòng có thụt đầu dòng), ngay sau lời gọi `.search(filterTextValue)` trên chỉ mục (dòng 163 và 164); hàm `splitPageIntoSections` bỏ phần trước tiêu đề đầu tiên (`result.shift()`) ở `dist/node/chunk-D3CUZ4fa.js`.
- `vitepress-plugin-mermaid`: <https://github.com/emersonbottero/vitepress-plugin-mermaid>.
- Starlight: <https://starlight.astro.build/manual-setup/> ("every Markdown, MDX, or Markdoc file in `src/content/docs/` will turn into a page on your site"), <https://starlight.astro.build/guides/pages/>. Mã của `docsLoader()`: <https://github.com/withastro/starlight/blob/292fb179cbf6e2cd970ced46359c520aa14a80b4/packages/starlight/src/loaders.ts> ("Loads content files from the `src/content/docs/` directory"; tuỳ chọn duy nhất `generateId`). Câu của kế hoạch vẫn đúng với tài liệu hiện tại. Có thể thay `docsLoader()` bằng trình nạp `glob` chung của Astro trỏ ra thư mục khác, nhưng tài liệu của Starlight không mô tả cách này; lần chạy thử này không thử nó.
- Material for MkDocs: <https://squidfunk.github.io/mkdocs-material/blog/2025/11/05/zensical/>, đối chiếu ở [0011](0011-documentation-structure.md).
- Nx: đầu vào và `{workspaceRoot}` <https://nx.dev/docs/reference/inputs> ("Nx leaves files listed in `.gitignore` out of a task's inputs"); `"nx"` trong `package.json`, `outputs`, `cache: true` <https://nx.dev/docs/reference/project-configuration> ("Caching is configured by specifying `"cache": true` in a target's configuration"); `nx affected` chọn task theo đầu vào <https://nx.dev/docs/features/ci-features/affected>; `--exclude` trong `pnpm nx affected --help` của Nx 24.1.1.
- Quyết định liên quan: [0009](0009-monorepo-tooling-nx.md) (Nx), [0011](0011-documentation-structure.md) (cấu trúc tài liệu), [0012](0012-diagram-tooling.md) (Mermaid).
