---
title: "Hướng dẫn học chặng {n}: {tên chặng}"
---

Mẫu hướng dẫn học một chặng. Chép file này thành `changes/stage-{n}/study-guide.md`, điền từng mục, xoá các dòng hướng dẫn. Người đọc là một backend developer giỏi, chưa thấy phần việc nào của chặng và muốn tự giải thích được mọi phần của nó. Hướng dẫn chỉ nêu thứ tự, mục đích, điều cần để ý và lệnh cần chạy; điều bản ghi đơn vị và trang quyết định đã nói thì liên kết tới, không chép lại. Mỗi lệnh phải được chạy thật trên nhánh viết hướng dẫn, kèm kết quả thấy được (số đo của máy thì không dán); lệnh không chạy được ghi "chưa chạy" và lý do. Mọi liên kết tương đối phải được kiểm bằng lệnh, vì `docs:check` không đọc `changes/`.

## Chặng này xây gì

{Một đoạn ngắn: mục đích của chặng. Rồi danh sách những thứ có ở cuối chặng mà trước đó chưa có.}

## Lấy đúng trạng thái của chặng

{Lệnh `git checkout stage-{n}-built`, cách về lại `main`, và các lệnh bật hệ thống của chặng hoặc chạy kiểm tra, mỗi lệnh kèm kết quả mong đợi. Trỏ tới trang trong `docs/how-to/` thay vì chép lại. Nêu lệnh clone, công cụ không do mise cài mà các buổi cần (và buổi nào cần). Nói rõ: GitHub mặc định hiện nhánh `main`, có thể đã chứa chặng sau; trang nào cần xem trên GitHub thì liên kết tới file ở tag `stage-{n}-built`.}

## Các buổi học

{Chia chặng thành các buổi, mỗi buổi một lần ngồi không quá 2 giờ (thiết kế mục 10.1), xếp để buổi sau chỉ cần các buổi trước. Mỗi đơn vị của chặng nằm trong đúng một buổi. Mở đầu bằng bảng buổi và đơn vị, rồi mỗi buổi một mục như dưới.}

### Buổi {k}: {tên buổi}

- **Mục tiêu:** {một câu: sau buổi này giải thích được điều gì}.
- **Đơn vị:** {liên kết tới bản ghi của từng đơn vị}.
- **Đọc, theo thứ tự:** {file, trang quyết định; mỗi thứ một dòng nói cần để ý điều gì}.
- **Chạy:** {lệnh và kết quả mong đợi}.
- **Câu hỏi tự kiểm:** {liên kết tới mục `Self-check questions` của từng bản ghi; không chép câu hỏi. Câu nào đã cũ so với code của chặng thì nói rõ}.
- **Ghi lại:** {`Owner result` và `Review hours` ở bản ghi nào, theo `docs/how-to/work-with-the-agent.md`}.

## Quyết định chờ chủ dự án

{Liên kết tới các danh sách trong bản ghi chặng: trang còn `proposed` và quyết định của phiên điều phối. Mỗi điều một dòng: xây theo nó đã buộc dự án vào điều gì, tức là phải làm lại gì nếu bác.}

## Việc còn mở và điều chưa kiểm được

{Liên kết tới danh sách việc còn mở trong bản ghi chặng, và mọi điều chưa kiểm được. Không giấu điều nào.}

## Sau khi học xong chặng

{Chủ dự án ghi gì vào bản ghi chặng (số giờ thật, các phép đo của thiết kế mục 11.3), và chặng chuyển sang "đóng" khi nào.}
