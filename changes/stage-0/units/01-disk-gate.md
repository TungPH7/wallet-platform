---
title: "Đơn vị 01: cổng chỗ trống ổ đĩa và Docker"
---

Ngày đo: 2026-12-11. Kết quả: chỗ trống **đạt** theo ngưỡng đã sửa; phần kiểm tra Docker **chưa chạy được** vì Docker chưa bật.

## Ngưỡng (thiết kế mục 3)

- Ổ chứa dữ liệu Docker trống từ 35 GB. Lúc đo, ngưỡng là 40 GB.
- Ổ C trống từ 15 GB.

Hai ngưỡng này là ước lượng của người viết thiết kế, chưa được đo bằng lần chạy thật.

## Quyết định của chủ dự án

Ngày 2026-12-11, sau khi xem kết quả đo bên dưới, chủ dự án chấp nhận mức trống 38,7 GB. Ngưỡng cho ổ chứa dữ liệu Docker trong thiết kế mục 3 được hạ từ 40 GB xuống 35 GB. Con số 35 GB do người viết chọn, thấp hơn mức đo được để cổng này không đổi kết quả khi dung lượng dao động nhỏ.

## Lệnh đã chạy và kết quả

Lệnh đo chỗ trống:

```text
powershell -NoProfile -Command "Get-PSDrive C,D | Select-Object Name,@{n='FreeGB';e={[math]::Round($_.Free/1GB,1)}}"

Name FreeGB
---- ------
C      38.7
D      46.6
```

Lệnh kiểm tra Docker:

```text
docker info --format '{{.ServerVersion}} {{.DockerRootDir}}'

error during connect: this error may indicate that the docker daemon is not running
```

File dữ liệu của Docker Desktop (`ext4.vhdx` trong thư mục dữ liệu Docker của người dùng trên ổ C): 37 285 265 408 byte, khoảng 37,3 GB.

## Đối chiếu

| Điều kiện | Đo được | Kết quả |
| --- | --- | --- |
| Ổ C trống từ 15 GB | 38,7 GB | Đạt |
| Ổ chứa dữ liệu Docker (hiện là ổ C) trống từ 35 GB | 38,7 GB | Đạt theo ngưỡng đã sửa; thiếu 1,3 GB so với ngưỡng 40 GB lúc đo |
| Docker chạy và trả lời `docker info` | Daemon chưa chạy | Chưa kiểm được |
| `docker system df` | Chưa chạy vì daemon chưa chạy | Chưa kiểm được |

## Việc còn mở cho chủ dự án

1. Bật Docker Desktop để chạy được hai lệnh kiểm tra còn lại. Việc này cần xong trước Task 10.

Docker chỉ được dùng từ Task 10 của chặng 0 (kiểm tra sơ đồ C4) và trong cả chặng 1. Task 2 đến Task 9 không dùng Docker.
