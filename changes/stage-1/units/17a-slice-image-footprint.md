---
title: "Đơn vị 17a: bản dựng cũ của lát"
---

## Unit

- Số và tên: 17a, bản dựng cũ của lát.
- Task trong kế hoạch: không có; đơn vị thêm ngày 2026-12-29, giữa Task 17 và Task 18, sau khi thấy các lần `up --all` làm đầy Docker.
- Nhánh: `stage-1/17a-slice-image-footprint`.
- Commit: xem danh sách commit của pull request.

## Pull request

<https://github.com/TungPH7/wallet-platform/pull/42>

## What changed and why

Mỗi lần `bash scripts/slice.sh up --all` dựng lại một service, image trước đó mất tên và ở lại. Xoá các image đó không trả lại chỗ nào: các lớp của chúng ở lại làm bộ đệm build.

Chủ dự án quyết ngày 2026-12-29:

- được xoá image cũ của chính dự án: image không tên, mang nhãn `com.docker.compose.project=wallet-platform`, không gì khác;
- `slice.sh` được tự làm việc đó sau mỗi lần dựng;
- không chạy `docker builder prune` cho bộ đệm của cả máy, và không chạm tới dữ liệu Docker của dự án khác.

Thay đổi:

- **`scripts/slice.sh`**: sau khi `compose up --build` thành công, `up --all` xoá image cũ của dự án, rồi xoá các bản ghi bộ đệm build của dự án mà không image nào còn dùng. Danh sách bộ đệm không đọc được thì cảnh báo. Mỗi thứ được kiểm rồi xoá theo mã. Xoá không được thì báo và chạy tiếp.
- **Bốn Dockerfile**: thư mục làm việc đổi từ `/opt/<tên>` thành `/opt/wallet-platform/<tên>`. BuildKit không gắn nhãn cho bản ghi bộ đệm, nên bước này là chỗ mang tên dự án.
- **`CLAUDE.md`**: ngoại lệ hẹp cho dòng cấm dọn Docker.

Lý do và các cách khác: [0038](../../../docs/architecture/09-decisions/0038-remove-superseded-builds.md), trạng thái `proposed`.

**Chủ dự án cần xem trước:** quyết định của chủ dự án nói về image. Phần xoá bản ghi bộ đệm của chính dự án là đề xuất của đơn vị này, dựa trên điều "không chạm tới dự án khác". Lệnh dùng là `docker buildx prune` kèm mã của đúng một bản ghi mỗi lần. Bản ghi được nhận ra nhờ đường dẫn `/opt/wallet-platform/`: dự án khác, hoặc một bản sao của repo này dưới tên project khác, mà dùng đường dẫn đó thì mất phần bộ đệm không image nào dùng.

## Evidence

### Test, viết trước

`bash scripts/test/slice.test.sh` trước khi sửa `slice.sh`: `slice.test.sh: 10 failed`. Sau khi sửa:

```text
$ bash scripts/test/slice.test.sh
slice.test.sh: ok, every Docker call is limited to the project wallet-platform and the seeding to its own inputs
```

Các phép kiểm "không xoá gì" đạt cả khi chưa có mã, nên chúng được chứng minh bằng cách phá từng lớp bảo vệ trong `slice.sh` rồi chạy lại test. Cả 22 lần phá đều bị test bắt, chạy trên bản cuối của test. Mười lăm lần đầu: bỏ kiểm tên và nhãn của image, thêm `--force`, bỏ kiểm dạng của mã, lấy cả bản ghi còn image dùng hoặc đang bận, nhận bản ghi có hai cha, nới đường dẫn hoặc vị trí của bước `WORKDIR`, xoá cha trước con, thêm `--all`, bỏ bộ lọc, xoá khi chạy `up` hoặc `down`, xoá trước khi bật, và không xoá. Bảy lần thêm sau vòng soát: nhận mã ngắn hơn hoặc dài hơn 25 ký tự, không kiểm rằng lệnh xoá đã nêu tên bản ghi, coi bản ghi thiếu trường `Shared` là không ai dùng, bỏ cảnh báo, chỉ tìm chữ `WORKDIR` trong danh sách thay vì đọc nó, và bỏ `--no-prune`.

### Trên Docker thật

Không bật container nào: dựng bằng `build_services` và `compose build` của `slice.sh`, rồi gọi `remove_superseded_builds`. Trước mỗi lần dựng, mã nguồn được đổi; các thay đổi đó đã hoàn lại.

Trước lần xoá bộ đệm đầu tiên, lệnh xoá được thay bằng `docker buildx du` với đúng bộ lọc đó. Nó liệt kê đúng một bản ghi: `COPY target/api-gateway-*.jar app.jar`, cha là `WORKDIR /opt/wallet-platform/api-gateway`.

| Lần dựng cả bốn service | Thêm khi dựng | Script in ra | Tổng số chỗ sau khi xoá |
| --- | --- | --- | --- |
| 1 | khoảng 0,67 GB | `removed 4 old images and 1 build cache records` | mức M |
| 2 | khoảng 0,67 GB | `removed 4 old images and 9 build cache records` | mức M |
| 3 | khoảng 0,67 GB | `removed 4 old images and 9 build cache records` | mức M |

- Mức M ở ba lần bằng nhau, tới 0,01 GB. Lần 1 chỉ có một bản ghi được xoá, vì các bản dựng trước đó còn dùng đường dẫn cũ. Số chỗ tối đa vì vậy là M cộng một lần dựng.
- Mọi bản ghi bị xoá đều dựng trên bước `WORKDIR /opt/wallet-platform/<tên>`.
- So mã trước lần dựng đầu tiên với sau lần cuối: không thiếu bản ghi bộ đệm nào có từ trước, không thiếu image nào của dự án khác, container, volume và mạng không đổi.
- Chỗ trống trên hai ổ đĩa: trên ngưỡng dừng của đơn vị ở mọi lần đo.

### `up --all` thật, do người soát độc lập chạy

Chạy ngày 2026-12-29 trên commit `1c7f164`, không phải do người viết đơn vị này chạy:

- `bash scripts/slice.sh up --all` thoát 0. Chín container `healthy`, `create-topics` và `register-schemas` "đã xong". Cả bốn service chạy từ image có thư mục làm việc mới.
- Script in `removed 4 old images and 9 build cache records of wallet-platform`. Bốn image đó mang nhãn của dự án; cả chín bản ghi dựng trên `WORKDIR /opt/wallet-platform/<tên>`. Tổng số chỗ của image và của bộ đệm trước và sau bằng nhau.
- Bốn image bị xoá sau khi container cuối cùng đã bật. Không mất image, bản ghi, container, volume hay mạng nào của dự án khác.
- `down` sau đó thoát 0 và không xoá image, bản ghi hay volume nào.
- Chỗ trống trên ổ đĩa hệ thống: trên ngưỡng dừng của lần chạy đó.

Lần chạy này không lặp lại sau vòng sửa. Từ `1c7f164`, cách chạy của `slice.sh` đổi hai điều, còn lại chỉ là chú thích: `docker rmi` có thêm `--no-prune`, và có cảnh báo khi danh sách bộ đệm không rỗng mà không nhận ra bước nào của dự án. Hai điều này mới chỉ chạy với `docker` giả.

### Chưa chạy

- Thay một container **đang chạy** bằng image mới rồi xoá image cũ của nó: trước lần chạy trên, lát không có container nào. Chạy `up --all` lần hai trên lát đang chạy, sau khi đổi mã, sẽ cho thấy điều này.
- Bản buildx mới hơn: test dùng dạng chữ lấy từ mã nguồn của nó, chưa chạy với bản thật.

### Kiểm tra của repo

```text
$ bash scripts/check.sh        # thoát 0
== all checks passed
```

Kết quả CI của commit cuối xem ở pull request #42.

### Còn lại

- Bản ghi bộ đệm mà dự án tạo trước đơn vị này (đường dẫn `/opt/<tên>`) vẫn còn. Script không xoá chúng vì chúng không mang tên dự án. Phiên điều phối giữ danh sách mã.
- `pnpm deploy` làm hai lớp `node_modules` đổi ở mỗi lần dựng, kể cả khi gói không đổi. Giữ cho chúng không đổi thì mỗi lần dựng nhỏ đi nhiều; chưa làm.

## Docs touched

- `docs/architecture/09-decisions/0038-remove-superseded-builds.md`: trang mới; mục lục sinh lại.
- `docs/how-to/run-the-slice.md`: mục "Bản dựng cũ của service", dòng `up --all` trong bảng lệnh.
- `CLAUDE.md`: ngoại lệ của dòng cấm dọn Docker, dòng `slice.sh up --all`.

## Self-check questions

1. Vì sao xoá một image không tên mà chỗ trống không tăng? Chỗ đó được tính vào đâu?
2. `docker image prune` và `docker rmi <mã>` khác nhau thế nào khi máy có nhiều dự án?
3. Image có nhãn, bản ghi bộ đệm thì không. Script biết một bản ghi là của dự án bằng cách nào, và điều gì làm cách đó sai?
4. Vì sao phải xoá bản ghi con trước bản ghi cha?
5. Bộ lọc `id=` với giá trị rỗng làm gì, và script chặn nó ở đâu?
6. Khi nào một trình dựng riêng (`docker buildx create`) đáng giá hơn cách này?

## Owner result

Chưa có.

## Review hours

Chưa có.
