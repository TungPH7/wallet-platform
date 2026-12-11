# wallet-platform

Nền tảng ví điện tử trắng nhãn đa tenant: nhiều đơn vị (tenant) dùng chung một hệ thống ví, sổ cái và điều phối thanh toán, mỗi đơn vị có thương hiệu và cấu hình riêng. Dự án là chỗ học và dự án mẫu về backend, hệ phân tán, hạ tầng và vận hành ở mức doanh nghiệp, đồng thời minh hoạ việc làm phần mềm cùng AI coding agent một cách có kỷ luật. Toàn bộ code do agent viết; chủ dự án review và kiểm chứng.

Môi trường thử nghiệm, không có tiền thật và dữ liệu cá nhân thật.

## Chạy kiểm tra

Cài máy theo [hướng dẫn cài máy](docs/how-to/setup-machine.md), rồi chạy ở thư mục gốc:

```bash
bash scripts/check.sh
```

Lệnh thoát mã 0 khi mọi kiểm tra đều qua.

## Tài liệu

- [Thiết kế tổng](changes/00-overall/design.md): mục tiêu, phạm vi, kiến trúc, lộ trình.
- [Tài liệu kiến trúc](docs/architecture/README.md): arc42 mục 1 đến 4, sơ đồ C4 sinh từ mô hình Structurizr, trang quyết định.
- [Kế hoạch chặng 0](changes/stage-0/plan.md).

## Giấy phép

Mã nguồn và tài liệu phát hành theo [giấy phép MIT](LICENSE).
