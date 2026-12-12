---
title: "Đơn vị {NN}: {tên ngắn}"
---

Mẫu bản ghi một đơn vị review. Chép file này thành `changes/{chặng}/units/{NN}-{tên-ngắn}.md`, điền từng mục, xoá các dòng hướng dẫn. Tên mục giữ nguyên tiếng Anh; nội dung viết tiếng Việt. Mục nào chưa có thì ghi "chưa có", không bỏ trống.

## Unit

- Số và tên: {NN}, {tên ngắn}.
- Task trong kế hoạch: `changes/{chặng}/plan.md`, Task {N}.
- Nhánh: `{tên nhánh}`.
- Commit: `{mã ngắn}` {tiêu đề commit}.

## Pull request

{Liên kết pull request, hoặc "chưa có".}

## What changed and why

{Thay đổi gì và vì sao. Liên kết trang quyết định nếu có lựa chọn đáng kể.}

## Evidence

{Mỗi bằng chứng gồm lệnh đã chạy và kết quả thật của nó; đầu ra có số đo của máy thì tóm thành kết quả so với ngưỡng. Bước nào chưa chạy thì ghi "chưa chạy".}

```text
$ {lệnh}
{kết quả, kèm mã thoát}
```

## Docs touched

- `{đường dẫn}`: {sửa gì}.

## Self-check questions

{Vài câu hỏi kiểu phỏng vấn cho phần kiến thức mới. Chủ dự án tự trả lời, không cần nhìn code.}

1. {câu hỏi}

## Owner result

{Chủ dự án ghi: trả lời được câu nào, câu nào chưa; đơn vị đạt hay chưa đạt.}

## Review hours

{Số giờ review thật của chủ dự án, ví dụ 1,5.}
