---
title: "Đơn vị 01: cổng chỗ trống ổ đĩa và Docker"
---

Ngày đo: 2026-12-11 (chỗ trống) và 2026-12-12 (Docker, đo lại chỗ trống). Kết quả: **đạt** cả bốn điều kiện, theo ngưỡng đã sửa.

Số đo của máy (chỗ trống của từng ổ, kích thước file dữ liệu của Docker, các con số của `docker system df`, phiên bản Docker của máy) được giữ ngoài repo theo quyết định của chủ dự án ngày 2026-12-12 ([đơn vị 14](14-generalize-owner-info.md)). Bản ghi này giữ lệnh đã chạy và kết quả so với ngưỡng.

## Ngưỡng (thiết kế mục 3)

- Ổ chứa dữ liệu Docker trống từ 35 GB. Lúc đo, ngưỡng là 40 GB.
- Ổ hệ thống trống từ 15 GB.

Hai ngưỡng này là ước lượng của người viết thiết kế, chưa được đo bằng lần chạy thật.

## Quyết định của chủ dự án

Ngày 2026-12-11, sau khi xem kết quả đo bên dưới, chủ dự án chấp nhận mức trống đo được ở ổ chứa dữ liệu Docker, dù mức đó dưới ngưỡng 40 GB mà thiết kế ghi lúc ấy. Ngưỡng cho ổ chứa dữ liệu Docker trong thiết kế mục 3 được hạ từ 40 GB xuống 35 GB. Con số 35 GB do người viết chọn, thấp hơn mức đo được để cổng này không đổi kết quả khi dung lượng dao động nhỏ.

## Lệnh đã chạy và kết quả

Lệnh đo chỗ trống:

```text
powershell -NoProfile -Command "Get-PSDrive C,D | Select-Object Name,@{n='FreeGB';e={[math]::Round($_.Free/1GB,1)}}"
```

Kết quả so với ngưỡng: ổ hệ thống trên ngưỡng 15 GB; ổ chứa dữ liệu Docker trên ngưỡng 35 GB đã sửa, dưới ngưỡng 40 GB lúc đo.

Lệnh kiểm tra Docker:

```text
docker info --format '{{.ServerVersion}} {{.DockerRootDir}}'

error during connect: this error may indicate that the docker daemon is not running
```

Dữ liệu của Docker Desktop (file `ext4.vhdx` trong thư mục dữ liệu Docker của người dùng) nằm trên ổ hệ thống, nên ổ hệ thống cũng là ổ chứa dữ liệu Docker và chịu cả hai ngưỡng.

## Đối chiếu

| Điều kiện | Kết quả |
| --- | --- |
| Ổ hệ thống trống từ 15 GB | Đạt |
| Ổ chứa dữ liệu Docker (là ổ hệ thống) trống từ 35 GB | Đạt theo ngưỡng đã sửa; dưới ngưỡng 40 GB lúc đo |
| Docker chạy và trả lời `docker info` | Đạt: ngày 2026-12-11 daemon chưa chạy; ngày 2026-12-12 trả lời |
| `docker system df` | Đạt: ngày 2026-12-12 chạy được, xem mục dưới |

## Đo lần hai, ngày 2026-12-12

Docker Desktop được bật bằng lệnh rồi kiểm tra. Lần đo ngày 2026-12-11 dừng ở lỗi "daemon is not running" mà không thử bật; đó là thiếu sót của lần đo đó, không phải Docker hỏng.

```text
docker info --format 'server={{.ServerVersion}} root={{.DockerRootDir}}'
```

Kết quả: lệnh in phiên bản server và thư mục gốc `/var/lib/docker`, không lỗi kết nối daemon.

```text
docker system df
```

Kết quả: lệnh in bảng bốn dòng (`Images`, `Containers`, `Local Volumes`, `Build Cache`) với dung lượng thu hồi được ở mỗi dòng.

Chỗ trống đo lại bằng cùng lệnh `Get-PSDrive`: cả hai ngưỡng vẫn đạt (35 GB cho ổ chứa dữ liệu Docker, 15 GB cho ổ hệ thống), nhưng ổ chứa dữ liệu Docker đã gần ngưỡng 35 GB.

Docker có dung lượng thu hồi được (cột `RECLAIMABLE`). Việc dọn do chủ dự án tự làm; agent không dọn và không chuyển dữ liệu Docker.

## Việc còn mở

Không còn. Docker được dùng từ Task 10 của chặng 0 (kiểm tra sơ đồ C4) và trong cả chặng 1; nếu lúc đó Docker đang tắt thì agent tự bật rồi kiểm tra.
