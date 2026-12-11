---
title: "Đơn vị 01: cổng chỗ trống ổ đĩa và Docker"
---

Ngày đo: 2026-12-11 (chỗ trống) và 2026-12-12 (Docker, đo lại chỗ trống). Kết quả: **đạt** cả bốn điều kiện, theo ngưỡng đã sửa.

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
| Docker chạy và trả lời `docker info` | Ngày 2026-12-11 daemon chưa chạy; ngày 2026-12-12 trả lời, bản server 24.0.7 | Đạt |
| `docker system df` | Ngày 2026-12-12 chạy được, xem mục dưới | Đạt |

## Đo lần hai, ngày 2026-12-12

Docker Desktop được bật bằng lệnh rồi kiểm tra. Lần đo ngày 2026-12-11 dừng ở lỗi "daemon is not running" mà không thử bật; đó là thiếu sót của lần đo đó, không phải Docker hỏng.

```text
docker info --format 'server={{.ServerVersion}} root={{.DockerRootDir}}'

server=24.0.7 root=/var/lib/docker
```

```text
docker system df

TYPE            TOTAL     ACTIVE    SIZE      RECLAIMABLE
Images          22        6         8.614GB   6.221GB (72%)
Containers      17        0         104.9kB   104.9kB (100%)
Local Volumes   27        20        16.45GB   12.46GB (75%)
Build Cache     48        0         1.87GB    1.87GB
```

Chỗ trống đo lại bằng cùng lệnh `Get-PSDrive`: ổ C 37,6 GB, ổ D 45,2 GB. Cả hai vẫn trên ngưỡng (35 GB cho ổ chứa dữ liệu Docker, 15 GB cho ổ C). Ổ C còn cách ngưỡng 2,6 GB.

Docker có khoảng 20 GB thu hồi được. Việc dọn do chủ dự án tự làm; agent không dọn và không chuyển dữ liệu Docker.

## Việc còn mở

Không còn. Docker được dùng từ Task 10 của chặng 0 (kiểm tra sơ đồ C4) và trong cả chặng 1; nếu lúc đó Docker đang tắt thì agent tự bật rồi kiểm tra.
