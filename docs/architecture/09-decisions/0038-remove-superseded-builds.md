---
title: "0038. Bản dựng cũ của lát: xoá theo mã image và mã bản ghi bộ đệm"
status: proposed
date: 2026-12-29
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: lựa chọn của người viết khi làm đơn vị 17a của chặng 1; chủ dự án chấp nhận hoặc bác.

## Context and Problem Statement

`bash scripts/slice.sh up --all` dựng lại image của các service mỗi khi mã đổi. Image trước đó mất tên và ở lại. Xoá các image này không trả lại chỗ trống: với trình dựng mặc định của Docker, các lớp của chúng ở lại làm bộ đệm build. Làm sao để số chỗ mà các lần dựng của dự án giữ trong Docker không tăng mãi, khi dự án khác cũng dùng Docker đó?

## Decision Drivers

Chủ dự án quyết ngày 2026-12-29:

- được xoá image cũ của chính dự án: image không còn tên và mang nhãn `com.docker.compose.project=wallet-platform`, không gì khác;
- `slice.sh` được tự làm việc đó sau mỗi lần dựng;
- không chạy `docker builder prune` cho bộ đệm của cả máy, và không chạm tới dữ liệu Docker của dự án khác, kể cả thứ dựng lại được.

Thêm hai điều: không tải image mới cho việc này, và không đổi cấu hình của Docker.

## Considered Options

1. Chỉ xoá image cũ
2. Xoá image cũ, rồi xoá từng bản ghi bộ đệm của dự án theo mã
3. `docker buildx prune` với bộ lọc theo mô tả, tuổi hoặc dung lượng
4. Trình dựng riêng của dự án (`docker buildx create`, driver `docker-container`)
5. Hạ giới hạn thu gom rác của BuildKit
6. Dựng với `no_cache`

## Decision Outcome

Chọn cách 2. Đây là cách duy nhất vừa trả lại chỗ, vừa chỉ ra được từng thứ bị xoá là của dự án, mà không cần image mới hay đổi cấu hình của Docker.

Sau khi `compose up --build` thành công, `slice.sh up --all`:

1. Liệt kê image không tên có nhãn của dự án, kiểm lại từng cái bằng `docker image inspect` (không tên, đúng nhãn), rồi `docker rmi --no-prune <mã>`, không `--force`. Thiếu `--no-prune` thì Docker xoá luôn image cha không tên, thứ script chưa kiểm; chỉ trình dựng cũ, không phải BuildKit, tạo ra image cha như vậy. Image mà container còn dùng thì Docker từ chối xoá; script nêu tên nó rồi đi tiếp.
2. Đọc `docker buildx du --verbose` và chọn bản ghi thoả cả ba điều: là bước `WORKDIR /opt/wallet-platform/<tên>` hoặc dựng trên bước đó qua chuỗi cha duy nhất; không image nào dùng (`Shared: false`); đang không bận (`Reclaimable: true`).
3. Xoá từng bản ghi bằng `docker buildx prune --force --filter id=<mã>`, bản ghi con trước bản ghi cha. Mã phải đúng 25 ký tự chữ thường hoặc số, vì bộ lọc hiểu giá trị là biểu thức chính quy và giá trị rỗng sẽ khớp mọi bản ghi.

BuildKit không gắn nhãn cho bản ghi, nên tên dự án được đặt vào chính bước đầu của mỗi Dockerfile: thư mục làm việc đổi từ `/opt/<tên>` thành `/opt/wallet-platform/<tên>`. `scripts/test/slice.test.sh` kiểm rằng bước này đứng ngay sau `FROM` và Dockerfile chỉ có một `FROM`.

Các bản ghi sau đứng ngoài: image nền (dự án khác có thể dùng chung), và bản sao thư mục build (`local source for context`), vì không phân biệt được với bản sao của dự án khác. Bản sao này không tăng theo số lần dựng: BuildKit cập nhật bản ghi đã có.

### Consequences

- Good, because sau mỗi lần dựng chỉ còn bản dựng đang dùng. Số chỗ tối đa là hai bản dựng cùng lúc, bản mới và bản sắp xoá, cộng một bản sao thư mục build cho mỗi service.
- Good, because phần bộ đệm mà image hiện tại dùng còn nguyên, nên lần dựng không đổi mã vẫn nhanh.
- Bad, because bản ghi bộ đệm chỉ được nhận ra nhờ chữ `WORKDIR /opt/wallet-platform/<tên>`. Dự án khác, hoặc một bản sao của repo này dưới tên project Compose khác, mà dùng thư mục đó thì mất các bản ghi không image nào dùng. Chỉ mất bộ đệm dựng lại được, không mất image, volume hay bản ghi đang dùng. Khi viết trang này không có bản ghi nào như vậy.
- Bad, because quay lại mã cũ thì phải dựng lại từ đầu.
- Bad, because script đọc đầu ra dạng chữ của `docker buildx du --verbose`. Nó hiểu dạng cũ (cha trên một dòng) và dạng mới (cha thành danh sách); dạng mới chỉ được thử bằng dữ liệu viết theo mã nguồn của buildx. Dạng lạ thì không bản ghi nào được chọn và bộ đệm lại tăng; script cảnh báo khi danh sách không rỗng mà nó không nhận ra bước `WORKDIR` nào của dự án. Nếu chỉ trường `Shared` hoặc `Reclaimable` đổi tên thì không có cảnh báo: script nghiêng về phía không xoá gì, và dấu hiệu là bộ đệm build của dự án tăng dần trong khi `up --all` xoá image cũ mà luôn in `0 build cache records`.
- Bad, because bản ghi tạo trước thay đổi này không mang tên dự án, nên script không xoá chúng. Chúng ở lại tới khi BuildKit tự thu gom hoặc chủ máy dọn.
- Bad, because `up --all` hỏng ở bước dựng hay bước bật thì chưa xoá gì; bản dựng cũ dồn lại tới lần thành công kế tiếp.
- Neutral, because file dữ liệu của Docker Desktop không nhỏ lại; chỗ trống bên trong được bản dựng sau dùng lại.

### Confirmation

`scripts/test/slice.test.sh` với `docker` giả, và phép đo trên Docker thật: `changes/stage-1/units/17a-slice-image-footprint.md`.

Đo ngày 2026-12-29 trên Docker Desktop với trình dựng mặc định, dựng cả bốn service, mã đổi trước mỗi lần:

- Một lần dựng thêm khoảng 0,67 GB: bốn image và chín bản ghi bộ đệm. Phần lớn là hai thư mục `node_modules`, vì `pnpm deploy` tạo lại chúng mỗi lần.
- Chỉ xoá image thì tổng số chỗ không đổi.
- Xoá thêm chín bản ghi đó thì tổng số chỗ trở lại đúng mức trước lần dựng. Mức này bằng nhau sau cả ba lần dựng.
- Mọi image, bản ghi bộ đệm, container, volume và mạng có từ trước khi đo và không phải image của dự án đều còn nguyên mã.

## Pros and Cons of the Options

### 1. Chỉ xoá image cũ

- Bad, because không trả lại chỗ trống nào: `docker system df` chuyển đúng số đó từ dòng image sang dòng bộ đệm build.

### 3. Bộ lọc khác của `docker buildx prune`

- Bad, because `until`, `type` và giới hạn dung lượng áp dụng cho bản ghi của mọi dự án.
- Bad, because `description` và `parents` có trong tài liệu, nhưng trong mã nguồn BuildKit đã đọc (cuối trang) lệnh xoá chỉ so mã, loại, `mutable` và `shared`; hai bộ lọc kia chỉ có tác dụng trong `du` (chưa chạy thử lệnh xoá với hai bộ lọc đó).

### 4. Trình dựng riêng

- Good, because bộ đệm nằm trong một volume riêng, dọn được cả khối mà không chạm tới dự án khác.
- Bad, because cần image `moby/buildkit`, thêm một container chạy thường xuyên, và mỗi image phải được nạp từ trình dựng sang Docker (`--load`), nên các lớp nằm ở hai nơi.
- Đáng xem lại khi máy có thêm chỗ, hoặc khi dạng chữ của `du` đổi làm cách 2 hỏng. Driver `remote` và `kubernetes` cũng cần một BuildKit chạy sẵn; `cloud` là dịch vụ trả tiền.

### 5. Hạ giới hạn thu gom rác

- Good, because BuildKit tự làm, không cần script. Giới hạn mặc định của Docker Desktop là 20 GB cho mọi dự án cộng lại.
- Bad, because là cấu hình của daemon (`builder.gc`), áp dụng cho mọi dự án trên máy.

### 6. Dựng với `no_cache`

- Bad, because mỗi lần dựng lại mọi lớp, kể cả khi mã không đổi. Tài liệu không nói kết quả có được ghi vào bộ đệm hay không; chưa kiểm.

## More Information

Đọc ngày 2026-12-29. Số phiên bản trong liên kết là bản tài liệu hay mã nguồn đã đọc, ghi để tìm lại được. Hành vi mô tả ở trang này đọc từ các bản đó; bản khác có thể khác, và đó cũng là lý do có cảnh báo khi danh sách bộ đệm không đọc được.

- Bộ lọc của `docker buildx prune` và nghĩa của `Shared`, `Reclaimable`: <https://docs.docker.com/reference/cli/docker/buildx/prune/>, <https://docs.docker.com/reference/cli/docker/buildx/du/>. `ID` là "Unique ID of the build cache record": <https://docs.docker.com/reference/api/engine/version/v1.43/>.
- `id` được so bằng `~=`: `commands/prune.go` của <https://github.com/docker/buildx>. Bản ghi có image dùng bị bỏ qua khi không có `--all`, và bản ghi còn con thì không xoá được: `cache/manager.go` của <https://github.com/moby/buildkit/tree/v0.11.6>.
- Thu gom rác và nơi đặt giới hạn: <https://docs.docker.com/build/cache/garbage-collection/>.
- Các driver: <https://docs.docker.com/build/builders/drivers/>, <https://docs.docker.com/build/builders/drivers/docker-container/>.
- Image không tên: <https://docs.docker.com/engine/manage-resources/pruning/>. Xoá image, và `--no-prune` ("Do not delete untagged parents"): <https://docs.docker.com/reference/cli/docker/image/rm/>.
- Compose gắn nhãn tên dự án vào image nó dựng: hàm `getImageBuildLabels` trong `pkg/compose/build.go` của <https://github.com/docker/compose/tree/v2.23.3>.

Không tìm thấy tài liệu nào nói lớp của image đã xoá ở lại làm bộ đệm build, hay file dữ liệu của Docker Desktop không tự nhỏ lại: hai điều này dựa vào phép đo.
