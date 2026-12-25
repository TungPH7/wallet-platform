---
title: "Bản ghi chặng 0: nền móng"
---

Bản ghi cuối chặng theo thiết kế tổng mục 11.3 và kế hoạch chặng 0, Task 12 Step 3. Mọi ngày giờ lấy từ ngày commit trong `git log` và thời điểm merge trên GitHub, ghi theo UTC. Số giờ review và kết quả tự kiểm chép từ bản ghi của từng đơn vị; chưa có thì ghi "Chưa có", không ước lượng.

## Các đơn vị review

Cột CI là kết quả của hai kiểm tra bắt buộc `check` và `gitleaks` trên commit đầu của pull request lúc merge.

| Đơn vị | Pull request | Giao gì | CI trên commit đã merge | Review hours | Owner result |
| --- | --- | --- | --- | --- | --- |
| [01](units/01-disk-gate.md) | Không có | Đo chỗ trống ổ đĩa và kiểm Docker; cổng chỗ trống đạt theo ngưỡng 35 GB đã sửa | Không có (CI có từ đơn vị 03) | Không có mục này | Không có mục này; bản ghi có mục "Quyết định của chủ dự án": chấp nhận mức trống đo được, dưới ngưỡng 40 GB lúc đó, hạ ngưỡng xuống 35 GB |
| [02](units/02-repo-skeleton.md) | Không có (commit gốc `0da6b4f` đẩy thẳng lên `main` trước khi bật bảo vệ nhánh) | Khung repo, khoá công cụ bằng mise, `scripts/check.sh`, móc git, giấy phép MIT | Không có (CI có từ đơn vị 03) | Chưa có | Chủ dự án duyệt danh sách file công khai và chọn giấy phép MIT; phần tự kiểm chưa làm |
| [03](units/03-ci.md) | [#1](https://github.com/TungPH7/wallet-platform/pull/1) | CI trên GitHub Actions: job `check` và `gitleaks`; bảo vệ nhánh `main` | `f591430`: đạt, [run 48828783158](https://github.com/TungPH7/wallet-platform/actions/runs/48828783158) | Chưa có | Chủ dự án yêu cầu merge (`47caf98`); phần tự kiểm chưa làm |
| [04](units/04-docs-tools-frontmatter.md) | [#2](https://github.com/TungPH7/wallet-platform/pull/2) | docs-tools: đọc và kiểm phần khai báo đầu file | `37612cc`: đạt, [run 48834382438](https://github.com/TungPH7/wallet-platform/actions/runs/48834382438) | Chưa có | Chưa có |
| [05](units/05-docs-tools-generate.md) | [#3](https://github.com/TungPH7/wallet-platform/pull/3) | docs-tools: sinh mục lục và `STATUS.md`, kiểm file sinh lệch và liên kết | `8c570cc`: đạt, [run 48839541919](https://github.com/TungPH7/wallet-platform/actions/runs/48839541919) | Chưa có | Chưa có |
| [06](units/06-register-topics.md) | [#4](https://github.com/TungPH7/wallet-platform/pull/4) | Cây tài liệu; đăng ký 122 trang (111 trang kiến thức, 11 lab) phủ mọi mục của yêu cầu gốc | `fecd0f3`: đạt, [run 48845014215](https://github.com/TungPH7/wallet-platform/actions/runs/48845014215) | Chưa có | Chưa có |
| [07](units/07-java-nx-trial.md) | [#5](https://github.com/TungPH7/wallet-platform/pull/5) (thêm #6, #7 là pull request thử, đã đóng) | POM cha cho Java, chạy thử `@nx/maven` trên Windows và CI | `bbe4b7f`: đạt, [run 48860961008](https://github.com/TungPH7/wallet-platform/actions/runs/48860961008) | Chưa có | Chưa có |
| [08](units/08-agent-workflow-adrs.md) | [#8](https://github.com/TungPH7/wallet-platform/pull/8) | `CLAUDE.md`, quy trình làm việc với agent, trang quyết định 0001 đến 0017 | `7040f0d`: đạt, [run 48868836793](https://github.com/TungPH7/wallet-platform/actions/runs/48868836793) | Chưa có | Chưa có |
| [09](units/09-prd-glossary-context-map.md) | [#9](https://github.com/TungPH7/wallet-platform/pull/9) | PRD của chuyển tiền nội bộ, bảng thuật ngữ, bản đồ miền nghiệp vụ | `0e4dc29`: đạt, [run 48876391429](https://github.com/TungPH7/wallet-platform/actions/runs/48876391429) | Chưa có | Chưa có |
| [10](units/10-arc42-c4.md) | [#10](https://github.com/TungPH7/wallet-platform/pull/10) | arc42 mục 1 đến 4, mô hình C4 và `scripts/c4.sh` | `a821756`: đạt, [run 48883723612](https://github.com/TungPH7/wallet-platform/actions/runs/48883723612) | Chưa có | Chưa có |
| [11](units/11-docs-site.md) | [#11](https://github.com/TungPH7/wallet-platform/pull/11) | Trang web tài liệu bằng Docusaurus | `2df8235`: đạt, [run 48899142513](https://github.com/TungPH7/wallet-platform/actions/runs/48899142513) | Chưa có | Chưa có |
| [12](units/12-close-stage.md) | [#12](https://github.com/TungPH7/wallet-platform/pull/12) | Kiểm tiêu chí xong trên bản clone mới, bản ghi chặng này, trang quyết định 0018 đến 0024 | `1a1ccad`: đạt, [run 48914714591](https://github.com/TungPH7/wallet-platform/actions/runs/48914714591); merge commit `b9fb9df` | Chưa có | Chưa có |
| [13](units/13-final-review-fixes.md) | [#13](https://github.com/TungPH7/wallet-platform/pull/13) | Sửa các phát hiện của vòng soát cuối chặng: thiết lập Nx (Cloud, analytics, cache trong repo), lối vào của docs-tools, hai kiểm tra mới trong `check.sh`, kiểm tra an toàn công khai không phân biệt hoa thường, không có danh sách cho qua (trang quyết định 0026), cột trạng thái của mục lục trang quyết định, sửa bản ghi và kế hoạch chặng 1 | `d090511`: đạt, [run 48928082946](https://github.com/TungPH7/wallet-platform/actions/runs/48928082946); merge commit `eaa22fd` | Chưa có | Chưa có |
| [14](units/14-generalize-owner-info.md) | [#14](https://github.com/TungPH7/wallet-platform/pull/14) | Áp quyết định ngày 2026-12-12 về thông tin gắn với chủ dự án và máy (điều 9 của "Chủ dự án cần quyết"): quỹ giờ mỗi tuần thay số giờ, kết quả so với ngưỡng thay số đo ổ đĩa và Docker, chỗ giữ `<tools-dir>` thay đường dẫn thư mục công cụ, bỏ phiên bản phần mềm có trên máy; quy tắc mới trong `CLAUDE.md` và kế hoạch chặng 1 | `32db33f`: đạt, [run 48949642420](https://github.com/TungPH7/wallet-platform/actions/runs/48949642420); merge commit `a39d619` | Chưa có | Chưa có |
| [15](units/15-build-first-mode.md) | [#15](https://github.com/TungPH7/wallet-platform/pull/15) | Ghi quyết định ngày 2026-12-26 (xây xong mọi chặng rồi chủ dự án review; trang quyết định 0027) vào thiết kế, quy tắc và kế hoạch chặng 1; sửa bản ghi đã cũ; sửa liên kết ngoài hỏng của workflow `links` | `6b50825`: đạt, [run 51825370188](https://github.com/TungPH7/wallet-platform/actions/runs/51825370188); merge commit `b08da08` | Chưa có | Chưa có |
| [16](units/16-study-guide.md) | [#16](https://github.com/TungPH7/wallet-platform/pull/16) | Mẫu hướng dẫn học, hướng dẫn học của chặng 0, trạng thái của chặng theo 0027; hai chỗ sửa nhỏ còn lại từ vòng soát đơn vị 15 (dòng "Sửa sau khi duyệt" của thiết kế, các cách đọc ở 0027) | Merge theo quy tắc merge (vòng soát độc lập đạt, `check` và `gitleaks` qua trên commit cuối). Lần chạy CI đầu, trên `a7b8ba7`: đạt, [run 51827252520](https://github.com/TungPH7/wallet-platform/actions/runs/51827252520); kết quả của commit cuối xem ở pull request #16 | Chưa có | Chưa có |

Lần chạy CI trên `main` sau khi merge đơn vị 11 (commit `4909813`): đạt, [run 48900230444](https://github.com/TungPH7/wallet-platform/actions/runs/48900230444). Sau khi merge đơn vị 12 (commit `b9fb9df`): đạt, [run 48916176246](https://github.com/TungPH7/wallet-platform/actions/runs/48916176246). Sau khi merge đơn vị 13 (commit `eaa22fd`): đạt, [run 48928562909](https://github.com/TungPH7/wallet-platform/actions/runs/48928562909). Sau khi merge đơn vị 14 (commit `a39d619`): đạt, [run 48950357538](https://github.com/TungPH7/wallet-platform/actions/runs/48950357538). Sau khi merge đơn vị 15 (commit `b08da08`): đạt, [run 51825810650](https://github.com/TungPH7/wallet-platform/actions/runs/51825810650).

## Thời gian theo git

- Commit đầu tiên: `0da6b4f`, 2026-12-11T16:36:44Z.
- Merge cuối cùng trước đơn vị 16: `b08da08` (pull request #15), 2026-12-25T18:00:19Z.
- Thời điểm merge của từng pull request (UTC): ngày 2026-12-11: #1 16:55:45, #2 17:17:07, #3 17:45:41, #4 18:23:05, #5 19:54:31, #8 20:30:35, #9 21:14:04, #10 21:57:34, #11 23:43:37; ngày 2026-12-12: #12 01:57:44, #13 04:03:21, #14 08:05:18; ngày 2026-12-25: #15 18:00:19.

Các mốc này là lúc agent làm, không phải lúc chủ dự án review. Chúng không cho biết số giờ review.

## Các mục của thiết kế 11.3

1. **Số giờ thực tế cho một đơn vị review.** Chưa tính được. Lý do: mục `Review hours` của mọi đơn vị là "Chưa có" (đơn vị 01 không có mục này). Công thức khi có số: tổng `Review hours` của các đơn vị chia cho số đơn vị. Theo mục 11.3 (sửa ngày 2026-12-26), số này được đo khi chủ dự án review.
2. **Số tuần thực tế của chặng 0.** Chưa tính được. Lý do: chặng chưa đóng (mục "Chặng 0 chưa đóng" dưới đây). Theo mục 11.4, tuần 1 bắt đầu khi thiết kế được duyệt và chỗ trống ổ đĩa đạt mức của mục 3; thiết kế ghi đã duyệt ngày 2026-12-11, và bản ghi đơn vị 01 ghi cổng chỗ trống đạt ngày 2026-12-11 theo ngưỡng đã sửa. Công thức: số tuần thực tế = (ngày chủ dự án đóng chặng 0 − ngày bắt đầu tuần 1) / 7, làm tròn lên.
3. **Số tuần lệch.** Chưa tính được, vì phụ thuộc mục 2. Công thức: số tuần thực tế − 1 (mục 11.1 xếp chặng 0 vào tuần 1).
4. **Ngày kết thúc dự kiến mới của cả dự án.** Chưa tính được, vì phụ thuộc mục 3. Công thức: ngày kết thúc tuần 22 theo ngày bắt đầu tuần 1, cộng số tuần lệch × 7 ngày. Mục 11.4 chỉ cho một ví dụ (nếu tuần 1 là tuần của ngày 2026-12-14 thì tuần 22 kết thúc ngày 2027-05-16); chủ dự án chưa ghi tuần 1 là tuần nào.
5. **Các việc được làm muộn khi trễ (chặng 0 và 1).** Không việc nào phải lùi trong chặng 0: trang web tài liệu đã có (đơn vị 11); các trang kiến thức chỉ có khai báo đầu file, đúng mức tối thiểu mà mục này cho phép (đơn vị 06). Bản dịch tiếng Anh của giao diện và lần dựng thử trên AWS thuộc chặng 1.

Từ ngày 2026-12-26, số tuần chỉ cho biết thứ tự của các chặng (thiết kế mục 11.1), và các mục 1 đến 4 được tính khi chủ dự án review ([0027](../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md)).

## Chặng 0 chưa đóng

Theo [0027](../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md) (chủ dự án quyết ngày 2026-12-26), "đã xây" và "đóng" là hai trạng thái khác nhau, và chặng 0 chưa đóng không chặn chặng 1.

Chặng 0 là **"đã xây"** kể từ khi phiên điều phối tạo tag `stage-0-built` trên merge commit của đơn vị 16; nó vẫn **không phải "đóng"** cho tới khi chủ dự án review nó.

Các điều kiện của "đã xây":

- Đã có: đơn vị 01 đến 15 đều ở trên `main` (01 và 02 không có pull request, 03 đến 15 qua pull request đã merge); vòng soát cuối cho cả chặng (đơn vị 13 sửa các phát hiện của nó); bản ghi chặng này; [hướng dẫn học](study-guide.md), đi cùng đơn vị 16; chỗ trống ổ đĩa đạt ngưỡng ở lần đo ngày 2026-12-26 (mục dưới).
- Hai điều kiện sau cùng đi sau chính bản ghi này: merge đơn vị 16, rồi tag `stage-0-built` trên merge commit của nó (xem [pull request #16](https://github.com/TungPH7/wallet-platform/pull/16) và `git ls-remote --tags origin`). Các việc nhỏ ở mục cuối của bản ghi này vẫn mở.

Để chặng 0 "đóng", chủ dự án phải review nó. Hiện nay:

- **Chủ dự án chưa review đơn vị 04 đến 16.** `Owner result` và `Review hours` là "Chưa có". Đơn vị 02 và 03 có kết quả của chủ dự án nhưng phần tự kiểm chưa làm.
- **Các trang quyết định chờ chủ dự án:** 0009, 0012, 0014, 0017, 0018 đến 0024 và 0026 ở trạng thái `proposed` (danh sách ở mục "Chủ dự án cần quyết").

**Kế hoạch chặng 1** ở [changes/stage-1/plan.md](../stage-1/plan.md) đã được soát độc lập ở đơn vị 12 và 13 và được thực hiện theo 0027, không chờ chủ dự án duyệt. Nó viết theo phương án đề xuất của các trang 0018 đến 0024 và tự chọn một số điều thiết kế để mở (mục "Lựa chọn của người viết kế hoạch, cần chủ dự án soát" của kế hoạch).

## Chỗ trống ổ đĩa

Đo bằng đúng lệnh của Task 1 Step 1, ngày 2026-12-12 lúc 00:19:12 UTC:

```text
powershell -NoProfile -Command "Get-PSDrive C,D | Select-Object Name,@{n='FreeGB';e={[math]::Round($_.Free/1GB,1)}}"
```

Số đo của máy (chỗ trống của từng ổ, các con số của `docker system df`) được giữ ngoài repo theo quyết định của chủ dự án ngày 2026-12-12 ([đơn vị 14](units/14-generalize-owner-info.md)). Bảng dưới ghi kết quả so với ngưỡng của thiết kế mục 3.

| Lần đo | Ổ hệ thống, ngưỡng 15 GB | Ổ chứa dữ liệu Docker, ngưỡng 35 GB | Nguồn |
| --- | --- | --- | --- |
| Đơn vị 01, lần một (2026-12-11) | Đạt | Đạt theo ngưỡng đã sửa | [01-disk-gate.md](units/01-disk-gate.md) |
| Đơn vị 01, lần hai (2026-12-12) | Đạt | Đạt | [01-disk-gate.md](units/01-disk-gate.md) |
| Bản ghi này (2026-12-12) | Không đạt, dưới ngưỡng | Không đạt, dưới ngưỡng | lệnh ở trên |
| Phiên điều phối (2026-12-26) | Đạt | Đạt | lệnh ở trên |

Theo lần đo ngày 2026-12-26, **điều kiện "Docker lưu dữ liệu ở ổ có đủ chỗ trống" đạt** kể từ ngày đó. Ngưỡng này vẫn là một cổng: kế hoạch chặng 1 đo lại ở Task 1 Step 2 và dừng khi dưới ngưỡng. Phần còn lại của mục này là ghi chép của lần đo ngày 2026-12-12.

Theo bản ghi đơn vị 01, dữ liệu Docker nằm trên ổ hệ thống, nên một ổ chịu cả hai ngưỡng. Ở lần đo ngày 2026-12-12, ổ đó dưới cả hai ngưỡng: điều kiện "Docker lưu dữ liệu ở ổ có đủ chỗ trống" không đạt lúc đó. Điều kiện này là gạch đầu dòng đầu tiên của thiết kế mục 12.1 ("Phải có khi kết thúc" chặng 0), nên khi đó nó chặn cả việc đóng chặng 0 lẫn chặng 1. Chủ dự án dọn chỗ trống; agent không dọn, không chuyển dữ liệu Docker. Bản ghi này lúc viết ở đơn vị 12 gọi nó là cổng chỗ trống của chặng 1 và dẫn mục 11.4; đơn vị 13 sửa cách dẫn, kết quả giữ nguyên.

Để chủ dự án xem khi dọn, `docker system df` được chạy cùng lúc; đầu ra của nó được báo cho chủ dự án ngoài repo. So với lần đo hai của đơn vị 01, dung lượng của image và của bộ nhớ đệm build đều tăng, nhưng hai khoản đó chỉ giải thích một phần chỗ trống mà ổ hệ thống mất thêm; phần còn lại chưa rõ nguồn và chưa được tìm.

Thiết kế mục 3 còn ghi "Chặng 0 đo dung lượng thật sau khi kéo đủ image của chặng 1 và ghi lại, kèm lệnh dọn định kỳ". Kế hoạch chặng 0 không có bước này và chặng 0 không làm; nó là việc phải làm trước hoặc đầu chặng 1.

## Quyết định của phiên điều phối

Các quyết định đưa ra theo điểm 10 của [0027](../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md), để chủ dự án xem khi review:

1. **Bỏ số phiên bản của phần mềm chỉ cài trên máy khỏi các dòng dẫn nguồn** (đơn vị 15): gh, git và mise. Giữ nguồn là lệnh nào in ra điều đó và ngày tra. Lý do: quyết định của chủ dự án ngày 2026-12-12 (điều 9 dưới đây) không ghi phiên bản phần mềm có trên máy. Cái giá nếu sai: người đọc không biết câu trích đến từ bản nào của công cụ; tra lại bằng cách chạy lại lệnh.
2. **Hướng dẫn học và tag của chặng 0 không chặn Task 1 của chặng 1** (đơn vị 15, vòng sửa 1). Cổng duy nhất vào chặng 1 là chỗ trống ổ đĩa. Lý do: quyết định ngày 2026-12-26 chỉ bỏ bớt điều kiện của chặng 1; hướng dẫn và tag do một đơn vị riêng làm. Cái giá nếu sai: chặng 1 có thể bắt đầu khi chặng 0 chưa có hướng dẫn học; giá thấp, vì hướng dẫn là tài liệu về phần việc đã merge.
3. **Yêu cầu gửi chủ dự án: "gom lại, ít yêu cầu nhất có thể mỗi chặng"** (đơn vị 15, vòng sửa 1, phát hiện 5), thay cho "một yêu cầu mỗi chặng". Câu này ở điểm 9 của 0027, thiết kế mục 10.3 và 15, và `CLAUDE.md`. Lý do: ở chặng 1, giá trị của bản ghi NS chỉ có sau khi Task 27 tạo vùng Route 53, nên chặng 1 cần hai yêu cầu. Cái giá nếu sai: chủ dự án bị hỏi nhiều lần hơn mong muốn trong một chặng; sửa bằng cách đổi lại câu chữ và cách kế hoạch chia yêu cầu.

## Chủ dự án cần quyết

Theo [0027](../../docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md), không điều nào dưới đây chặn việc xây: việc xây đi theo đề xuất của từng trang, và điều bị bác khi review thì phần việc liên quan được làm lại.

Danh sách gom mọi điều mà bản ghi của đơn vị 01 đến 13 và PRD để lại cho chủ dự án; bản ghi đơn vị 14 áp quyết định của điều 9 và không để lại điều chờ quyết mới; đơn vị 15 áp quyết định ngày 2026-12-26, và hai chỗ là cách đọc trong đó (một của người viết, một của phiên điều phối) ghi ở 0027; đơn vị 16 không để lại điều chờ quyết mới. Mỗi mục trỏ tới chỗ ghi đầy đủ; danh sách không thêm quyết định mới. Bản ghi đơn vị 01 đến 03 không còn điều chờ quyết (đơn vị 01 đã có quyết định về ngưỡng ổ đĩa; đơn vị 02 và 03 đã có kết quả của chủ dự án, phần tự kiểm chưa làm). Bản ghi đơn vị 04, 06 và 08 không có danh sách gửi chủ dự án.

1. Chấp nhận hoặc bác [0009](../../docs/architecture/09-decisions/0009-monorepo-tooling-nx.md) (Nx với `@nx/maven`), cùng ba chỗ khác mà [đơn vị 07](units/07-java-nx-trial.md#what-changed-and-why) đưa ra trong mục "Chỗ cần chủ dự án quyết": điều kiện đặt `MAVEN_HOME` trên Windows (nếu coi là không đạt thì phương án tiếp theo là `@nx/gradle`); đổi kho Maven cục bộ cho task chạy qua Nx phải đi qua `JAVA_TOOL_OPTIONS` vì plugin không đọc `MAVEN_ARGS`; Maven Central trả 429 trong CI; job `check` lưu kho Maven bằng `actions/cache`, cache giảm số lần tải nhưng không bỏ hẳn: lần chạy đầu khi chưa có cache nào dùng được vẫn tải đủ (câu chữ của đơn vị 07).
2. Chấp nhận hoặc bác [0012](../../docs/architecture/09-decisions/0012-diagram-tooling.md) (công cụ vẽ bản đồ miền nghiệp vụ), cùng bốn lựa chọn của người viết ở [đơn vị 09](units/09-prd-glossary-context-map.md#what-changed-and-why): BFF xếp vào ngữ cảnh Cổng và biên; Cổng và biên là ngữ cảnh hỗ trợ; quan hệ Kết nối ngân hàng và Điều phối thanh toán gọi là Customer/Supplier; các tên tiếng Anh ghi "đề xuất" trong bảng thuật ngữ.
3. Chấp nhận hoặc bác [0014](../../docs/architecture/09-decisions/0014-docs-site-tool.md) (Docusaurus), cùng sáu lựa chọn của người viết ở [đơn vị 11](units/11-docs-site.md#what-changed-and-why): đọc `.md` theo CommonMark (chế độ Docusaurus còn ghi là thử nghiệm); liên kết từ `docs/` ra file khác trong repo trỏ tới GitHub, nhánh `main`; plugin tìm kiếm cộng đồng thay cho DocSearch; `@mermaid-js/layout-elk` 1.0.2 không khớp phiên bản mà `@docusaurus/theme-mermaid` khai; bước build trang chỉ chạy khi `nx affected` thấy thay đổi chạm tới nó; ba luật đọc kết quả, nhất là luật 2 của tiêu chí tìm kiếm (không chấp nhận thì 0014 phải mở lại).
4. Chấp nhận hoặc bác [0017](../../docs/architecture/09-decisions/0017-java-25-spring-boot-4-maven.md) (Java, Spring Boot, Maven; [đơn vị 07](units/07-java-nx-trial.md#what-changed-and-why)).
5. Chấp nhận hoặc bác 0018 đến 0024, các trang của đơn vị 12: [0018](../../docs/architecture/09-decisions/0018-keycloak-realm-per-tenant.md), [0019](../../docs/architecture/09-decisions/0019-ui-login-through-nextjs-server.md), [0020](../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md), [0021](../../docs/architecture/09-decisions/0021-lightweight-kubernetes-k3s-and-k3d.md), [0022](../../docs/architecture/09-decisions/0022-gateway-api-traefik-bundled-with-k3s.md), [0023](../../docs/architecture/09-decisions/0023-terraform-for-infrastructure-as-code.md), [0024](../../docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md).
6. Bốn lựa chọn của người viết ở [đơn vị 10](units/10-arc42-c4.md#what-changed-and-why): Structurizr chạy bằng CLI trong Docker, không qua MCP server (thiết kế mục 9.3 đã được sửa theo cách đang dùng ở đơn vị 12; chủ dự án vẫn xác nhận hoặc bác); "mọi service phát và nghe sự kiện" vẽ đúng câu chữ, cả 9 service có quan hệ tới Kafka; bên thứ ba là `person`; không vẽ bộ Grafana và lớp biên Gateway API. Cùng đơn vị đó: có chia view container thành nhiều view nhỏ để đọc được ở cỡ mặc định hay không (mục "Hiển thị trên GitHub"), và danh sách "Thiết kế để ngỏ, mô hình để trống, không tự chọn" ghi các chỗ thiết kế chưa nói mà mô hình để trống.
7. Ba chỗ [đơn vị 05](units/05-docs-tools-generate.md#what-changed-and-why) ghi là chủ dự án cần biết: thêm `@types/node` dòng 24 theo bản Node mà mise ghim; `"types": ["node"]` trong `tools/docs-tools/tsconfig.json` vì TypeScript 6.0 đổi mặc định; bố cục file sinh với markdownlint (dấu sinh ở dòng đầu, không tắt luật nào).
8. Các điều trong mục [Thiết kế chưa quyết](../../docs/features/prd.md#thiết-kế-chưa-quyết) của PRD. Ngoài ba điều đã thành đầu vào của chặng 1 ở mục 10 (ví và số dư ban đầu, tenant thứ hai, schema registry), mục đó còn: chặng nào làm hạn mức và giữ tiền; giá trị hạn mức và loại tài khoản được phép có số dư âm; đơn vị tiền, số chữ số thập phân, số tiền nhỏ nhất và lớn nhất; phí của chuyển tiền nội bộ; kết quả trả về cho lệnh gửi lại lần hai và lệnh thiếu khoá chống trùng; chuyển tới chính ví của mình; nội dung thông báo; giới hạn thời gian, thử lại và ngắt mạch ở chặng 1; Row-Level Security từ chặng 1 hay chặng 2; thời gian lưu giữ dữ liệu; trợ năng; chỉ số thành công và ngưỡng hiệu năng. PRD ghi mỗi điều được quyết ở chặng cần nó.
9. **Đã quyết ngày 2026-12-12.** Câu hỏi: thông tin gắn với chủ dự án hay với máy của chủ dự án có ở lại trong repo công khai không. Quyết định của chủ dự án, áp ở [đơn vị 14](units/14-generalize-owner-info.md):
   - Giữ: tên chủ dự án trong dòng bản quyền của `LICENSE`, nơi duy nhất trong các file được theo dõi có tên này (tên cũng có trong thông tin tác giả của commit).
   - Viết lại thành dạng chung: số giờ mỗi tuần thành quỹ giờ mỗi tuần của chủ dự án, có hạn và giữ ngoài repo (thiết kế mục 3 và 4.4, `02-architecture-constraints.md`, 0003, 0005, 0015, kế hoạch chặng 0 và chặng 1); tên ổ thành vai trò của ổ, các ngưỡng và mức bộ nhớ của một lát giữ nguyên như yêu cầu của dự án (thiết kế mục 3 và 13); phiên bản phần mềm có sẵn trên máy bỏ số phiên bản (bản ghi đơn vị 01, 02, 10, `setup-machine.md`); đường dẫn thật của thư mục công cụ thành chỗ giữ `<tools-dir>` (`setup-machine.md`, bản ghi đơn vị 02, kế hoạch chặng 0); số đo ổ đĩa và Docker thành kết quả so với ngưỡng (bản ghi đơn vị 01 và 12, bản ghi này).
   - Lịch sử git không được viết lại: các bản cũ trong lịch sử vẫn giữ văn bản đã gỡ; chủ dự án quyết không viết lại lịch sử.
   - Quy tắc từ nay ghi ở `CLAUDE.md` (mục "Ràng buộc chung") và Global Constraints của kế hoạch chặng 1.
10. Các đầu vào cho kế hoạch chặng 1, mỗi câu có mặc định đề xuất ở [bản ghi đơn vị 12](units/12-close-stage.md#đầu-vào-cho-kế-hoạch-chặng-1): mở ví và số dư cho hai người dùng nạp sẵn; tenant thứ hai là dữ liệu của test hay dữ liệu nạp sẵn; schema registry chạy từ chặng nào ([0020](../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md)); đường đăng nhập của giao diện ([0019](../../docs/architecture/09-decisions/0019-ui-login-through-nextjs-server.md)); địa chỉ IPv4 công khai trả lại cuối mỗi buổi dựng AWS hay giữ cả tháng như thiết kế mục 7.2 ([0024](../../docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md); mặc định đề xuất: trả cuối mỗi buổi; giữ cả tháng thêm 3,60 USD mỗi tháng trong tháng 30 ngày). Việc xây dùng các mặc định này; với địa chỉ IPv4 là trả cuối mỗi buổi.
11. Chấp nhận hoặc bác [0026](../../docs/architecture/09-decisions/0026-public-safety-check.md) (kiểm tra an toàn công khai không phân biệt hoa thường, không có danh sách cho qua; việc cho qua thư mục home của tài khoản dịch vụ còn mở, quyết trước Dockerfile đầu tiên), trang của [đơn vị 13](units/13-final-review-fixes.md). Cùng đơn vị đó: bộ đệm Nx cũ ở thư mục `.nx` trong thư mục người dùng không còn được dùng và chủ dự án xoá được nếu muốn (agent không xoá).

## Chặng 0 cho thấy điều gì thay đổi các chặng sau

- **`@nx/maven` cần `MAVEN_HOME` trên Windows.** Không có biến này, mọi task Maven qua Nx hỏng với `Cannot run program "mvn"`; `scripts/check.sh` đặt nó từ `mvn --version`. Mọi service Java từ chặng 1 chạy qua Nx đều dựa vào điều này ([đơn vị 07](units/07-java-nx-trial.md)).
- **Maven Central có thể trả `429 Too Many Requests` trong CI**; job `check` lưu kho Maven bằng `actions/cache` ([đơn vị 07](units/07-java-nx-trial.md)).
- **Trang web tài liệu phải đọc `.md` theo CommonMark** (`markdown.format: 'detect'`, chế độ Docusaurus còn ghi là thử nghiệm): chế độ MDX mặc định hỏng ở 14 trang, và phần trông như thẻ HTML (ví dụ `<String>` ngoài khối code) không hiện mà build không báo ([đơn vị 11](units/11-docs-site.md)). Ai viết tài liệu từ chặng 1 phải để kiểu dữ liệu có dấu ngoặc nhọn trong dấu code.
- **Thời gian của job `check` trên CI tăng theo bước.** Thời gian job trên commit đã merge: 21 đến 38 giây ở các đơn vị 03, 04, 06, 08, 09, 10; 73 giây ở đơn vị 05; 98 giây ở đơn vị 07 (thêm Maven); 2 phút 14 giây ở đơn vị 11 (thêm build trang web tài liệu). Bước build trang chỉ chạy khi `nx affected` thấy thay đổi chạm tới nó ([đơn vị 11](units/11-docs-site.md)). Chặng 1 thêm nhiều service, nên thời gian này phải theo dõi.
- **Cache của Nx dùng chung giữa các bản clone trên cùng máy.** Bản clone mới ở đơn vị 12 lấy 51 trên 55 task từ cache; muốn chạy lại thật phải đặt `NX_SKIP_NX_CACHE=true` ([đơn vị 12](units/12-close-stage.md)). Bằng chứng "chạy trên bản clone mới" từ nay ghi rõ có dùng cache hay không. Từ đơn vị 13, `nx.json` đặt `cacheDirectory` là `.nx/cache`, đường dẫn tính từ gốc workspace, nên mỗi bản clone có cache riêng trong thư mục của nó (git bỏ qua) và không còn ghi vào thư mục người dùng; phát hiện ở trên là của cách cũ, giữ lại làm lịch sử ([đơn vị 13](units/13-final-review-fixes.md), [0009](../../docs/architecture/09-decisions/0009-monorepo-tooling-nx.md)).
- **Sơ đồ C4 sinh bằng Structurizr CLI trong Docker**, không qua MCP server; thiết kế mục 9.3 được sửa theo ở đơn vị 12 ([đơn vị 10](units/10-arc42-c4.md)). Mọi máy chạy `check.sh` cần Docker đang chạy.
- **Ổ hệ thống hết chỗ nhanh khi dùng Docker và các bản clone thử.** Ổ hệ thống, cũng là ổ chứa dữ liệu Docker, đi từ trên cả hai ngưỡng (lần đo hai của đơn vị 01) xuống dưới cả hai ngưỡng lúc viết bản ghi này, trong cùng một ngày (mục "Chỗ trống ổ đĩa"); chặng 1 kéo thêm image của Kafka, PostgreSQL, Keycloak và bộ quan sát.

## Việc nhỏ còn mở sau vòng soát cuối

Các phát hiện nhỏ của vòng soát cuối chặng mà đơn vị 13 không sửa, theo phân loại của vòng soát. Mỗi dòng một việc, kèm chỗ trong repo.

- Job `gitleaks` chạy khi đẩy lên `main` quét 0 commit: `.github/workflows/ci.yml` dòng 36 đến 46.
- `scripts/c4.sh` ghi thẳng vào file đã commit `docs/architecture/c4-views.md` (dòng 14) và ghim image Structurizr chỉ bằng tag, không có digest (dòng 11).
- Phiên bản ghi hai nơi: `packageManager` trong `package.json` (dòng 6) lặp phiên bản pnpm của `mise.toml`; `GITLEAKS_VERSION` trong `.github/workflows/ci.yml` (dòng 46) lặp phiên bản gitleaks của `mise.toml`.
- Quy tắc không có dòng `Co-Authored-By`, `Claude-Session` trong thông điệp commit chưa được commitlint kiểm: `commitlint.config.js` chỉ dùng `@commitlint/config-conventional`.
- Liên kết tương đối trong các file `.md` ngoài `docs/` (ví dụ `changes/`, `README.md`, `CLAUDE.md`) không có kiểm tra nào chặn: `docs:check` chỉ đọc `docs/` (`tools/docs-tools/src/scan.ts`).
- Không có bước shellcheck cho các script trong `scripts/` (`scripts/check.sh`).
- `apps/docs-site/docusaurus.config.js` không được ESLint kiểm: `apps/docs-site/package.json` không có script `lint`, nên Nx không có target `lint` cho project đó.
- Cách nhận khối code có rào lặp lại ở hai nơi: `tools/docs-tools/src/validate.ts` (biểu thức `FENCE` dòng 22, dùng ở dòng 110 đến 120) và `tools/docs-tools/src/links.ts` (`FENCE_OPEN` dòng 7).
- `README.md` không có liên kết tới `docs/STATUS.md`.
- `.superpowers/` chỉ bị git bỏ qua nhờ file `.gitignore` lồng trong chính nó (`.superpowers/sdd/.gitignore`), không có dòng trong `.gitignore` gốc.
- Ảnh chụp mà bản ghi đơn vị 10 (dòng 302) và đơn vị 11 (dòng 458) dẫn tới nằm ngoài repo, người review không mở được.
- Một số câu chưa có nguồn trong 0009, 0014, 0017, 0020; sửa trước khi chủ dự án nhận các trang đó (chi tiết từng câu nằm trong báo cáo của vòng soát cuối, ngoài repo).
- Ghi chú về độ chính xác của arc42 mục 1 đến 4 (`docs/architecture/01-introduction-and-goals.md` đến `04-solution-strategy.md`) của vòng soát cuối chưa được áp (chi tiết nằm trong báo cáo của vòng soát, ngoài repo).
- [0024](../../docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md) nên ghi rằng thiết kế mục 7.2 liệt kê Elastic IP trong các dịch vụ dùng thẳng (`changes/00-overall/design.md` dòng 303).
- Task 5, 6 và 16 của [kế hoạch chặng 1](../stage-1/plan.md) có thể vượt mức 2 giờ review của một đơn vị.
- Mục lục trang quyết định (`docs/architecture/09-decisions/README.md`, sinh từ phần khai báo) ghi trang mẫu `0000-template.md` với trạng thái `accepted`, dù đó không phải một quyết định.
- `tools/docs-tools/src/main.ts` dòng 9 đọc `DOCS_TOOLS_ROOT` từ môi trường, nên một biến môi trường đặt sẵn có thể làm `docs:check` kiểm một cây thư mục khác mà vẫn in `ok`.
- Kiểm tra an toàn công khai chặn mọi đường dẫn thư mục home, kể cả đường dẫn quen thuộc của image container và máy chạy CI; quyết chính sách cho qua trước Dockerfile đầu tiên ([0026](../../docs/architecture/09-decisions/0026-public-safety-check.md); kế hoạch chặng 1, Task 6 Step 6).
