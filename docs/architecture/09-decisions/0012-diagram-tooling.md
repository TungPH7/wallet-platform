---
title: "0012. Công cụ vẽ bản đồ miền nghiệp vụ: sơ đồ luồng Mermaid có nhãn quan hệ"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 09.

## Context and Problem Statement

Thiết kế tổng mục 9.3 quy định sơ đồ của dự án: nguồn sơ đồ là text trong repo; sơ đồ sinh được từ thứ thật thì sinh, không vẽ tay; mỗi loại kiến thức dùng chuẩn ký hiệu của nó. Bảng của mục 9.3 như hiện nay:

| Loại | Chuẩn | Công cụ | Từ chặng |
| --- | --- | --- | --- |
| Kiến trúc hệ thống | C4 | Structurizr DSL, kiểm và xuất bằng Structurizr CLI chạy trong Docker qua `scripts/c4.sh` | 0 |
| Luồng gọi giữa service | UML sequence | Mermaid | 0 |
| Vòng đời giao dịch, khoản vay | UML state | Mermaid | 1 |
| Lược đồ cơ sở dữ liệu | ER | tbls sinh từ cơ sở dữ liệu thật trong CI | 1 |
| Sự kiện và API | AsyncAPI, OpenAPI | EventCatalog | 4 |
| Hạ tầng AWS | Icon chính thức của AWS | draw.io, qua MCP server chính thức | 4 |
| Quy trình nghiệp vụ | BPMN | Chưa chọn | 5 |
| Bản đồ miền nghiệp vụ | Context map | Chưa chọn | 0 |

Lúc trang này được viết, dòng "Kiến trúc hệ thống" ghi công cụ là Structurizr DSL qua MCP server chính thức; dòng đó được sửa ngày 2026-12-12 ở đơn vị 12 (danh sách "Sửa sau khi duyệt" ở đầu thiết kế). Bảng trên chép lại ngày 2026-12-12 ở đơn vị 13. Quyết định của trang này không phụ thuộc dòng đó.

Mục 9.3 còn ghi: "Ba chặng đầu chỉ dùng Mermaid, Structurizr và tbls. Chưa cài MCP server nào; việc cài cần chủ dự án đồng ý."

Bản đồ miền nghiệp vụ phải có từ chặng 0 (mục 12.1: "PRD phiên bản đầu, bản đồ miền nghiệp vụ, bảng thuật ngữ") nhưng thiết kế để trống công cụ. Trang này chọn công cụ cho riêng loại sơ đồ đó.

Đây không phải điều thiết kế đã quyết. Lựa chọn do người viết kế hoạch chặng 0 đặt ra (Task 9 của `changes/stage-0/plan.md` ghi "dùng sơ đồ luồng Mermaid có nhãn quan hệ" và nêu Context Mapper là phương án đã xét); chủ dự án chấp nhận hoặc bác khi review đơn vị 09, nên trạng thái là `proposed`.

## Decision Drivers

- Nằm trong ba công cụ mà thiết kế cho phép ở ba chặng đầu: Mermaid, Structurizr, tbls (mục 9.3).
- Nguồn là text trong repo, xem được ngay trên GitHub mà không cần bước build hay ảnh sinh sẵn (mục 9.3; repo công khai, mục 3).
- Ghi được kiểu quan hệ giữa các ngữ cảnh bằng từ vựng của context mapping (Customer/Supplier, Anticorruption Layer, Open Host Service, Published Language).
- Không thêm công cụ phải cài trên máy và trong CI; mọi thứ chạy được trên Git Bash của Windows và Linux của CI (file hướng dẫn cho agent ở gốc repo).

## Considered Options

- Sơ đồ luồng (flowchart) Mermaid, kiểu quan hệ ghi bằng nhãn trên cạnh
- Context Mapper
- Structurizr DSL, kiểu quan hệ ghi trong mô tả của quan hệ

Phương án thứ ba do người viết trang này nêu, vì Structurizr là một trong ba công cụ thiết kế cho phép; kế hoạch chỉ nêu hai phương án đầu.

## Decision Outcome

Chosen option: "Sơ đồ luồng Mermaid, kiểu quan hệ ghi bằng nhãn trên cạnh", because đó là phương án duy nhất vừa nằm trong ba công cụ được phép ở ba chặng đầu, vừa hiển thị thẳng trên GitHub từ khối mã `mermaid`, vừa không cần cài gì thêm. Bản đồ dùng phương án này: [context-map.md](../context-map.md).

Loại "Context Mapper", vì nó nằm ngoài ba công cụ thiết kế cho phép ở ba chặng đầu, cần cài JRE từ bản 17 và Graphviz, và ảnh nó sinh ra không hiển thị từ nguồn trên GitHub.

Loại "Structurizr DSL", vì Structurizr mô tả mô hình kiến trúc theo C4, không có khái niệm ngữ cảnh giới hạn hay kiểu quan hệ của context mapping, và GitHub không hiển thị nguồn Structurizr; xem sơ đồ phải qua bước xuất của Structurizr.

### Consequences

- Good, because sơ đồ hiển thị trên GitHub ngay trong trang tài liệu, và sửa sơ đồ là sửa text trong cùng pull request.
- Good, because không thêm công cụ nào vào `mise.toml`, CI hay máy.
- Bad, because Mermaid không biết gì về context mapping: kiểu quan hệ chỉ là chữ trên cạnh, không có gì kiểm nó đúng cú pháp hay đúng nghĩa. Người review phải đọc bảng quan hệ đi kèm sơ đồ.
- Bad, because bố cục do Mermaid tự xếp, không chỉnh tay được nhiều; và GitHub tự nâng bản Mermaid, nên một cú pháp mới có thể vỡ hay đổi cách vẽ mà repo không hay biết. Sơ đồ chỉ dùng cú pháp không kèm ghi chú phiên bản trong tài liệu Mermaid (sơ đồ luồng, nút viền đôi, khung con, cạnh tới khung con, nhãn cạnh, cạnh nét đứt).
- Bad, because sơ đồ vẽ tay, không sinh từ code (mục 9.3 muốn sinh khi sinh được). Hôm nay chưa có code nào để sinh; khi các service có hợp đồng thật, bản đồ phải được đối chiếu với chúng.
- Neutral, because Context Mapper có thể được xét lại khi thiết kế không còn giới hạn ba công cụ: giới hạn áp cho ba chặng đầu (chặng 0, 1 và 2), nên từ chặng 3; khi đó cần một trang quyết định mới.

### Confirmation

- `mise exec -- pnpm docs:check` (trong `bash scripts/check.sh` và job `check` của CI) kiểm trang bản đồ có phần khai báo hợp lệ và liên kết tương đối đúng. Nó không kiểm cú pháp Mermaid.
- Bản Mermaid mà GitHub dùng, xác định ngày 2026-12-12: 12.3.0. Trang hiển thị sơ đồ của GitHub (`viewscreen.githubusercontent.com/markdown/mermaid`) nạp gói `static/assets/mermaidMarkdown-20b4b27cacbfaf2217dc.js`; trong gói có lời gọi `renderer.draw(e,t,"12.3.0",C)`. Cách kiểm do GitHub hướng dẫn là một khối `mermaid` chứa `info`; repo không thêm khối đó vào tài liệu.
- Sơ đồ đã được vẽ thử bằng Mermaid 12.3.0 trong trình duyệt trước khi commit, và được kiểm hiển thị trên trang GitHub của nhánh pull request; kết quả ghi trong bản ghi đơn vị `changes/stage-0/units/09-prd-glossary-context-map.md`.
- Chưa có kiểm tra tự động cú pháp Mermaid trong CI.

## Pros and Cons of the Options

### Sơ đồ luồng Mermaid có nhãn quan hệ

- Good, because GitHub hiển thị khối mã `mermaid` trong file Markdown, issue, pull request, discussion và wiki.
- Good, because thiết kế đã dùng Mermaid cho luồng gọi và vòng đời (mục 9.3), nên không thêm công cụ mới.
- Bad, because không có cú pháp riêng cho context map; kiểu quan hệ là chữ tự do.

### Context Mapper

- Good, because có ngôn ngữ riêng (CML) cho bản đồ ngữ cảnh, với các mẫu quan hệ Partnership, Shared Kernel, Customer/Supplier, Conformist, Anticorruption Layer, Open Host Service, Published Language, nên kiểu quan hệ là một phần của mô hình chứ không chỉ là chữ trên hình.
- Good, because cùng một mô hình sinh được ảnh bản đồ ngữ cảnh, sơ đồ PlantUML, hợp đồng MDSL.
- Good, because mã nguồn mở theo Apache License 2.0.
- Bad, because chạy dưới dạng plugin Eclipse, tiện ích VS Code hoặc thư viện Java; tiện ích VS Code cần JRE từ bản 17.
- Bad, because bộ sinh bản đồ cần Graphviz trên PATH, và tài liệu ghi rõ trên Windows cài Graphviz xong thì PATH chưa có.
- Bad, because ảnh sinh ra nằm trong thư mục `src-gen`; GitHub không hiển thị CML, nên repo phải commit ảnh sinh hoặc thêm bước sinh trong CI.
- Bad, because nằm ngoài ba công cụ thiết kế cho phép ở ba chặng đầu.

### Structurizr DSL

- Good, because đã có trong kế hoạch cho sơ đồ C4 (Task 10 của chặng 0), không thêm công cụ.
- Bad, because mô hình của nó là C4 (hệ thống, container, thành phần), không có ngữ cảnh giới hạn; kiểu quan hệ chỉ ghi được bằng chữ mô tả, như Mermaid.
- Bad, because GitHub không hiển thị nguồn Structurizr; xem phải qua công cụ của Structurizr.

## More Information

Nguồn đã tra, đọc ngày 2026-12-12:

- Thiết kế tổng mục 9.3, 12.1 (`changes/00-overall/design.md`); Task 9 của kế hoạch chặng 0 (`changes/stage-0/plan.md`).
- GitHub, "Creating diagrams": <https://docs.github.com/en/get-started/writing-on-github/working-with-advanced-formatting/creating-diagrams>. Trang ghi "You can create diagrams in Markdown using four different syntaxes: mermaid, geoJSON, topoJSON, and ASCII STL"; "add Mermaid syntax inside a fenced code block with the `mermaid` language identifier"; "Diagram rendering is available in GitHub Issues, GitHub Discussions, pull requests, wikis, and Markdown files"; "To ensure GitHub supports your Mermaid syntax, check the Mermaid version currently in use", với ví dụ khối `mermaid` chứa `info`. Trang không nhắc PlantUML hay Structurizr.
- Mermaid, cú pháp sơ đồ luồng: <https://mermaid.js.org/syntax/flowchart.html>. Khai báo `flowchart TB` hoặc `flowchart LR`; nút có chữ Unicode đặt trong dấu `"`; nút viền đôi (subroutine) `id1[[...]]`; cạnh có nhãn `A-->|text|B`; cạnh nét đứt `A-.->B`; khung con `subgraph ... end` và cạnh nối tới khung con; chữ `end` viết thường trong nút làm hỏng sơ đồ. Các dạng nút `A@{ shape: ... }` cần từ 11.3.0, và từ 12.0.0 bố cục mặc định là ELK; sơ đồ của repo không dùng tính năng nào có ghi chú phiên bản.
- Context Mapper, trang chủ tài liệu: <https://contextmapper.org/docs/home/>. "a modular and extensible modeling framework for Domain-driven Design (DDD) and its strategic patterns"; có dạng plugin Eclipse, tiện ích Visual Studio Code, hoặc thư viện Java; các bộ sinh: bản đồ ngữ cảnh dựa trên Graphviz, PlantUML, MDSL, Service Cutter, bộ sinh văn bản theo mẫu Freemarker. Thanh bên ghi "Online IDE (no longer supported)".
- Context Mapper, bộ sinh bản đồ ngữ cảnh: <https://contextmapper.org/docs/context-map-generator/>. "The generator requires Graphviz to be installed on your system"; các file nhị phân của Graphviz phải nằm trong PATH, "In Windows this is not the case after the installation of Graphviz"; kết quả ghi vào thư mục `src-gen`.
- Context Mapper, bản đồ ngữ cảnh trong CML: <https://contextmapper.org/docs/context-map/>. Các mẫu Partnership, Shared Kernel, Upstream-Downstream, Customer-Supplier; vai phía trên Open Host Service và Published Language, vai phía dưới Conformist và Anticorruption Layer; ví dụ `VoyagePlanningContext [D,ACL]<-[U,OHS,PL] LocationContext`.
- Tiện ích VS Code của Context Mapper: <https://github.com/ContextMapper/vscode-extension>. Yêu cầu "JRE 17 or newer", Graphviz cho bộ sinh bản đồ; "ContextMapper is released under the Apache License, Version 2.0."
- Structurizr DSL: <https://docs.structurizr.com/dsl>. "The Structurizr DSL provides a way to define a software architecture model", dựa trên mô hình C4; trang không nhắc ngữ cảnh giới hạn hay mẫu quan hệ của context mapping.
- tbls: <https://github.com/k1LoW/tbls>. "tbls is a CI-Friendly tool to document a database, written in Go", sinh sơ đồ ER từ cơ sở dữ liệu; không dùng được cho bản đồ ngữ cảnh.
- Từ vựng context mapping: Eric Evans, *Domain-Driven Design Reference* (2015), trang 28 đến 41: <https://www.domainlanguage.com/wp-content/uploads/2016/05/DDD_Reference_2015-03.pdf>.
- Trang liên quan: [0011](0011-documentation-structure.md) cấu trúc tài liệu; [bản đồ miền nghiệp vụ](../context-map.md); [bảng thuật ngữ](../12-glossary.md).
