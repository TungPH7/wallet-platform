---
title: "0011. Cấu trúc tài liệu: docs/ mô tả hệ thống hiện tại, trạng thái ở một nơi, mục lục sinh tự động"
status: accepted
date: 2026-12-11
decision-makers: chủ dự án
---

## Context and Problem Statement

Tài liệu phải đủ để sau này quay lại biết bắt đầu từ đâu, cần ôn chỗ nào, và hiểu toàn hệ thống (thiết kế mục 2.1). Repo vừa chứa tài liệu kiến trúc, tính năng nghiệp vụ, hơn một trăm trang kiến thức và lab, hướng dẫn thực hành, vừa chứa lịch sử xây theo chặng. Một trong các điều làm dự án thất bại là "tài liệu lệch với code, hoặc trạng thái ghi tay ở nhiều nơi" (thiết kế mục 2.3 điểm 7). Cần một cấu trúc thư mục và bộ quy tắc giữ tài liệu đúng.

Đây là điều chủ dự án đã chốt: tiêu đề thiết kế mục 9 ghi "đã chốt" cho cả cấu trúc (9.1) và quy tắc (9.2).

## Decision Drivers

- Tài liệu không lệch với code, trạng thái không ghi tay ở nhiều nơi (mục 2.3 điểm 7).
- Tách điều đang đúng về hệ thống khỏi lịch sử xây.
- Tách danh mục tính năng nghiệp vụ khỏi danh mục kiến thức, mà vẫn liên kết chéo.
- Mục lục và bảng trạng thái không phải sửa tay, và máy bắt được khi chúng lệch.

## Considered Options

- `docs/` mô tả hệ thống như nó đang là, chia theo loại tài liệu; trạng thái chỉ ở phần khai báo đầu mỗi file; mục lục và `STATUS.md` sinh tự động; lịch sử trong `changes/`
- Tài liệu chia theo chặng xây
- Trạng thái và mục lục ghi tay trong các bảng

Hai phương án sau do người viết trang này nêu ra từ chính các quy tắc ở thiết kế mục 9.2 và mục 2.3; thiết kế không liệt kê chúng thành phương án.

## Decision Outcome

Chosen option: "`docs/` mô tả hệ thống như nó đang là; trạng thái ở một nơi; mục lục sinh tự động; lịch sử trong `changes/`", because nó là cách duy nhất trong ba cách đáp ứng cùng lúc "tài liệu trong `docs/` mô tả hệ thống như nó đang là" (mục 9.2 điểm 1) và "trạng thái chỉ ghi ở một nơi" (mục 9.2 điểm 6).

Loại "Tài liệu chia theo chặng xây", vì thứ tự xây chỉ là lịch sử (mục 9.2 điểm 1); người đọc muốn biết hệ thống hiện tại phải đọc qua mọi chặng.

Loại "Trạng thái và mục lục ghi tay", vì đó đúng là điều mục 2.3 điểm 7 cấm: trạng thái ghi tay ở nhiều nơi sẽ lệch nhau.

Cấu trúc (thiết kế mục 9.1):

```text
README.md                  lối vào duy nhất: bản đồ đọc và trạng thái hiện tại
docs/
  architecture/            theo arc42, sơ đồ C4 viết bằng code
    06-runtime-view/       đường đi của từng yêu cầu qua hệ thống, kèm ảnh trace thật
    09-decisions/          các quyết định theo mẫu MADR
    12-glossary.md         bảng thuật ngữ
  features/                mỗi tính năng nghiệp vụ một thư mục
    <tên>/feature.yaml     trạng thái, service liên quan, kiến thức liên quan
    <tên>/README.md        nó làm gì, checklist tiêu chí hoàn thành
  topics/<nhóm>/<mục>.md   mỗi mục kiến thức một trang, câu hỏi tự kiểm ở đầu
  how-to/                  bật hệ thống, dựng và huỷ AWS, xử lý sự cố
  reference/               API, sự kiện, cấu hình; phần lớn sinh tự động
  labs/                    so sánh các công cụ trùng vai
  interview/               câu hỏi kiểu phỏng vấn theo chủ đề
  STATUS.md                sinh tự động, không sửa tay
changes/                   lưu trữ theo chặng: thiết kế, kế hoạch, bằng chứng
services/<tên>/README.md   tài liệu nằm cạnh code: cách chạy, cấu trúc bên trong
```

Tên thư mục bằng tiếng Anh, nội dung bằng tiếng Việt.

Quy tắc (thiết kế mục 9.2):

1. Tài liệu trong `docs/` mô tả hệ thống như nó đang là. Thứ tự xây chỉ là lịch sử, nằm trong `changes/`.
2. Tính năng và kiến thức là hai danh mục riêng, liên kết chéo.
3. Mỗi thư mục trong `docs/` có `README.md` làm mục lục, sinh tự động từ phần khai báo ở đầu mỗi file.
4. `topics/` chia thư mục con theo nhóm chính. Chủ đề thuộc nhiều nhóm thì khai nhóm phụ và mục lục liệt kê ở cả các nhóm đó.
5. Mỗi trang kiến thức khai ở đầu file: nhóm, mức (cốt lõi hay tham khảo), trạng thái xây, trạng thái học, ngày ôn gần nhất. Trạng thái xây và trạng thái học tách riêng.
6. Trạng thái chỉ ghi ở một nơi. `STATUS.md` và các mục lục do script gom, và CI báo lỗi nếu chúng lệch với nguồn.
7. Trang kiến thức mở đầu bằng câu hỏi tự kiểm, lời giải thích nằm sau.
8. Mỗi quyết định đáng kể có một trang ghi cả phương án đã loại và lý do loại ([0001](0001-record-decisions-with-madr.md)).
9. Tài liệu trỏ tới đường dẫn code cụ thể; CI báo lỗi khi đường dẫn không còn.
10. Sửa tài liệu trong cùng thay đổi với code.
11. File làm việc (prompt, trao đổi, bản nháp) không nằm trong `docs/`.
12. Một trang web tài liệu có thanh bên và tìm kiếm toàn văn dựng từ chính các file này. Công cụ chọn ở chặng 0. Material for MkDocs đã ngừng phát triển tính năng và ở chế độ bảo trì: chỉ còn sửa lỗi nghiêm trọng và lỗ hổng bảo mật tới ngày 2027-05-05, khi bảo trì kết thúc, tức là trước khi dự án xong (thiết kế mục 11.4); vì vậy loại.

Điểm 4 của thiết kế ghi "khoảng 12 nhóm"; repo hiện có 15 nhóm, liệt kê trong `GROUPS` của `tools/docs-tools/src/types.ts`.

### Consequences

- Good, because người đọc biết hệ thống hiện tại ở `docs/`, biết lịch sử ở `changes/`.
- Good, because mỗi trạng thái sửa ở một chỗ; mục lục và `STATUS.md` không bao giờ lệch mà không bị CI bắt.
- Good, because trang kiến thức mở đầu bằng câu hỏi tự kiểm, dùng được để ôn.
- Bad, because cần công cụ riêng (`tools/docs-tools`) để sinh và kiểm, và công cụ đó cũng phải được test và bảo trì.
- Bad, because mỗi thay đổi tài liệu phải chạy `pnpm docs:gen` rồi commit cả file sinh.

### Confirmation

Đang có ở chặng 0:

- `mise exec -- pnpm docs:gen` sinh `README.md` của từng thư mục chính trong `docs/` và `docs/STATUS.md` từ phần khai báo đầu file.
- `mise exec -- pnpm docs:check` (bước cuối của `bash scripts/check.sh`, chạy trong job `check` của CI) kiểm phần khai báo của trang kiến thức, lab, tính năng và trang thường; trang kiến thức nằm đúng thư mục nhóm; mục cấp hai đầu tiên của trang kiến thức là `## Câu hỏi tự kiểm`; liên kết tương đối trỏ tới file có thật; file sinh giống từng byte với thứ `docs:gen` sẽ ghi. Chi tiết ở [Chạy kiểm tra và đọc lỗi](../../how-to/run-checks.md).

- Trang web tài liệu (điểm 12) dựng từ `docs/` bằng Docusaurus trong `apps/docs-site/`; bước `docs site: build` của `bash scripts/check.sh` build nó. Lựa chọn công cụ và kết quả chạy thử ở [0014](0014-docs-site-tool.md). Trang chưa được đăng lên mạng (chặng 4).

Chưa có: kiểm tra đường dẫn code nhắc trong tài liệu ở dạng chữ trong dấu nháy ngược (điểm 9; hiện chỉ liên kết tương đối được kiểm); `docs/architecture/06-runtime-view/` (chặng 1); `services/` (chặng 1).

## Pros and Cons of the Options

### `docs/` mô tả hệ thống hiện tại, trạng thái ở một nơi, mục lục sinh tự động

- Good, because không có trạng thái ghi tay ở nhiều nơi; CI bắt chỗ lệch.
- Bad, because cần công cụ sinh và kiểm riêng.

### Tài liệu chia theo chặng xây

- Good, because dễ viết: mỗi chặng một thư mục.
- Bad, because phải đọc qua mọi chặng mới biết hệ thống hiện tại.

### Trạng thái và mục lục ghi tay

- Good, because không cần công cụ nào.
- Bad, because trạng thái ở nhiều nơi lệch nhau; không gì bắt được chỗ lệch.

## More Information

- Thiết kế tổng mục 9.1, 9.2, cùng mục 2.1, 2.3, 11.4: [design.md](../../../changes/00-overall/design.md).
- Thiết kế mục 16 không liệt kê nguồn nào cho mục 9. Điểm 12 (loại Material for MkDocs) là một điều về công cụ, nên được đối chiếu khi viết trang này.
- Đối chiếu ngày 2026-12-12, thông báo của Material for MkDocs: <https://squidfunk.github.io/mkdocs-material/blog/2025/11/05/zensical/>. Trang ghi "Material for MkDocs is in maintenance mode", "Feature development has ended." và "We will continue fixing critical bugs and security vulnerabilities through May 5, 2027, when upstream maintenance ends." Câu cũ của thiết kế ("đã hết hạn bảo trì") sai với trang này: bảo trì chưa hết, chỉ còn sửa lỗi nghiêm trọng tới 2027-05-05. Thiết kế mục 9.2 điểm 12 và trang này đã được sửa theo đúng câu chữ của trang. Lý do loại vẫn đứng: bảo trì kết thúc trước khi dự án xong.
- Quy ước ghi quyết định: [0001](0001-record-decisions-with-madr.md).
