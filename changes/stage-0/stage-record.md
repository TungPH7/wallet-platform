---
title: "Bản ghi chặng 0: nền móng"
---

Bản ghi cuối chặng theo thiết kế tổng mục 11.3 và kế hoạch chặng 0, Task 12 Step 3. Mọi ngày giờ lấy từ ngày commit trong `git log` và thời điểm merge trên GitHub, ghi theo UTC. Số giờ review và kết quả tự kiểm chép từ bản ghi của từng đơn vị; chưa có thì ghi "Chưa có", không ước lượng.

## Các đơn vị review

Cột CI là kết quả của hai kiểm tra bắt buộc `check` và `gitleaks` trên commit đầu của pull request lúc merge.

| Đơn vị | Pull request | Giao gì | CI trên commit đã merge | Review hours | Owner result |
| --- | --- | --- | --- | --- | --- |
| [01](units/01-disk-gate.md) | Không có | Đo chỗ trống ổ đĩa và kiểm Docker; cổng chỗ trống đạt theo ngưỡng 35 GB đã sửa | Không có (CI có từ đơn vị 03) | Không có mục này | Không có mục này; bản ghi có mục "Quyết định của chủ dự án": chấp nhận mức trống 38,7 GB, hạ ngưỡng xuống 35 GB |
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
| [12](units/12-close-stage.md) | [#12](https://github.com/TungPH7/wallet-platform/pull/12) | Kiểm tiêu chí xong trên bản clone mới, bản ghi chặng này, trang quyết định 0018 đến 0024 | Chưa merge; `18cd892`: đạt, [run 48905820059](https://github.com/TungPH7/wallet-platform/actions/runs/48905820059) | Chưa có | Chưa có |

Lần chạy CI trên `main` sau khi merge đơn vị 11 (commit `4909813`): đạt, [run 48900230444](https://github.com/TungPH7/wallet-platform/actions/runs/48900230444).

## Thời gian theo git

- Commit đầu tiên: `0da6b4f`, 2026-12-11T16:36:44Z.
- Merge cuối cùng trước đơn vị 12: `4909813` (pull request #11), 2026-12-11T23:43:36Z.
- Thời điểm merge của từng pull request (UTC, ngày 2026-12-11): #1 16:55:45, #2 17:17:07, #3 17:45:41, #4 18:23:05, #5 19:54:31, #8 20:30:35, #9 21:14:04, #10 21:57:34, #11 23:43:37.

Các mốc này là lúc agent làm, không phải lúc chủ dự án review. Chúng không cho biết số giờ review.

## Các mục của thiết kế 11.3

1. **Số giờ thực tế cho một đơn vị review.** Chưa tính được. Lý do: mục `Review hours` của mọi đơn vị là "Chưa có" (đơn vị 01 không có mục này). Công thức khi có số: tổng `Review hours` của các đơn vị chia cho số đơn vị. Mục 11.3 đòi đo số này sau chặng 1; chặng 0 chỉ ghi lại rằng chưa có.
2. **Số tuần thực tế của chặng 0.** Chưa tính được. Lý do: chặng chưa đóng (mục "Chặng 0 chưa đóng" dưới đây). Theo mục 11.4, tuần 1 bắt đầu khi thiết kế được duyệt và chỗ trống ổ đĩa đạt mức của mục 3; thiết kế ghi đã duyệt ngày 2026-12-11, và bản ghi đơn vị 01 ghi cổng chỗ trống đạt ngày 2026-12-11 theo ngưỡng đã sửa. Công thức: số tuần thực tế = (ngày chủ dự án đóng chặng 0 − ngày bắt đầu tuần 1) / 7, làm tròn lên.
3. **Số tuần lệch.** Chưa tính được, vì phụ thuộc mục 2. Công thức: số tuần thực tế − 1 (mục 11.1 xếp chặng 0 vào tuần 1).
4. **Ngày kết thúc dự kiến mới của cả dự án.** Chưa tính được, vì phụ thuộc mục 3. Công thức: ngày kết thúc tuần 22 theo ngày bắt đầu tuần 1, cộng số tuần lệch × 7 ngày. Mục 11.4 chỉ cho một ví dụ (nếu tuần 1 là tuần của ngày 2026-12-14 thì tuần 22 kết thúc ngày 2027-05-16); chủ dự án chưa ghi tuần 1 là tuần nào.
5. **Các việc được làm muộn khi trễ (chặng 0 và 1).** Không việc nào phải lùi trong chặng 0: trang web tài liệu đã có (đơn vị 11); các trang kiến thức chỉ có khai báo đầu file, đúng mức tối thiểu mà mục này cho phép (đơn vị 06). Bản dịch tiếng Anh của giao diện và lần dựng thử trên AWS thuộc chặng 1.

## Chặng 0 chưa đóng

- **Chủ dự án chưa review đơn vị 04 đến 12.** `Owner result` và `Review hours` là "Chưa có". Đơn vị 02 và 03 có kết quả của chủ dự án nhưng phần tự kiểm chưa làm.
- **Các trang quyết định chờ chủ dự án:** 0009, 0012, 0014, 0017 và 0018 đến 0024 ở trạng thái `proposed` (danh sách ở mục "Chủ dự án cần quyết").
- **Cổng chỗ trống ổ đĩa của chặng 1 chưa đạt** (mục dưới).
- **Kế hoạch chặng 1** ở [changes/stage-1/plan.md](../stage-1/plan.md) chờ chủ dự án duyệt. Nó viết theo phương án đề xuất của các trang 0018 đến 0024 và tự chọn một số điều thiết kế để mở (mục "Lựa chọn của người viết kế hoạch, cần chủ dự án soát" của kế hoạch).

## Chỗ trống ổ đĩa

Đo bằng đúng lệnh của Task 1 Step 1, ngày 2026-12-12 lúc 00:19:12 UTC:

```text
powershell -NoProfile -Command "Get-PSDrive C,D | Select-Object Name,@{n='FreeGB';e={[math]::Round($_.Free/1GB,1)}}"

Name FreeGB
---- ------
C       9.1
D        43
```

| Lần đo | Ổ C | Ổ D | Nguồn |
| --- | --- | --- | --- |
| Đơn vị 01, lần một (2026-12-11) | 38,7 GB | 46,6 GB | [01-disk-gate.md](units/01-disk-gate.md) |
| Đơn vị 01, lần hai (2026-12-12) | 37,6 GB | 45,2 GB | [01-disk-gate.md](units/01-disk-gate.md) |
| Bản ghi này (2026-12-12) | 9,1 GB | 43,0 GB | lệnh ở trên |

Ngưỡng của thiết kế mục 3: ổ chứa dữ liệu Docker trống từ 35 GB, ổ C trống từ 15 GB. Theo bản ghi đơn vị 01, dữ liệu Docker nằm trên ổ C. Ổ C còn 9,1 GB, dưới cả hai ngưỡng: **cổng chỗ trống ổ đĩa cho chặng 1 không đạt**. Theo mục 11.4, tuần làm việc của chặng 1 chưa bắt đầu được cho tới khi ổ C đạt lại ngưỡng.

Để chủ dự án xem khi dọn (agent không dọn, không chuyển dữ liệu Docker), `docker system df` cùng lúc:

```text
TYPE            TOTAL     ACTIVE    SIZE      RECLAIMABLE
Images          49        8         15.64GB   13.32GB (85%)
Containers      21        4         105.2kB   104.9kB (99%)
Local Volumes   30        22        16.63GB   12.51GB (75%)
Build Cache     169       0         4.945GB   4.945GB
```

So với lần đo hai của đơn vị 01, image tăng từ 8,614 GB lên 15,64 GB và bộ nhớ đệm build từ 1,87 GB lên 4,945 GB. Hai khoản đó cộng khoảng 10 GB; phần còn lại của 28,5 GB ổ C bị dùng thêm chưa rõ nguồn và chưa được tìm.

Thiết kế mục 3 còn ghi "Chặng 0 đo dung lượng thật sau khi kéo đủ image của chặng 1 và ghi lại, kèm lệnh dọn định kỳ". Kế hoạch chặng 0 không có bước này và chặng 0 không làm; nó là việc phải làm trước hoặc đầu chặng 1.

## Chủ dự án cần quyết

Danh sách gom mọi điều mà bản ghi của đơn vị 01 đến 12 và PRD để lại cho chủ dự án. Mỗi mục trỏ tới chỗ ghi đầy đủ; danh sách không thêm quyết định mới. Bản ghi đơn vị 01 đến 03 không còn điều chờ quyết (đơn vị 01 đã có quyết định về ngưỡng ổ đĩa; đơn vị 02 và 03 đã có kết quả của chủ dự án, phần tự kiểm chưa làm). Bản ghi đơn vị 04, 06 và 08 không có danh sách gửi chủ dự án.

1. Chấp nhận hoặc bác [0009](../../docs/architecture/09-decisions/0009-monorepo-tooling-nx.md) (Nx với `@nx/maven`), cùng ba chỗ khác mà [đơn vị 07](units/07-java-nx-trial.md#what-changed-and-why) đưa ra trong mục "Chỗ cần chủ dự án quyết": điều kiện đặt `MAVEN_HOME` trên Windows (nếu coi là không đạt thì phương án tiếp theo là `@nx/gradle`); đổi kho Maven cục bộ cho task chạy qua Nx phải đi qua `JAVA_TOOL_OPTIONS` vì plugin không đọc `MAVEN_ARGS`; Maven Central trả 429 trong CI, đã xử lý bằng cách lưu kho Maven trong CI.
2. Chấp nhận hoặc bác [0012](../../docs/architecture/09-decisions/0012-diagram-tooling.md) (công cụ vẽ bản đồ miền nghiệp vụ), cùng bốn lựa chọn của người viết ở [đơn vị 09](units/09-prd-glossary-context-map.md#what-changed-and-why): BFF xếp vào ngữ cảnh Cổng và biên; Cổng và biên là ngữ cảnh hỗ trợ; quan hệ Kết nối ngân hàng và Điều phối thanh toán gọi là Customer/Supplier; các tên tiếng Anh ghi "đề xuất" trong bảng thuật ngữ.
3. Chấp nhận hoặc bác [0014](../../docs/architecture/09-decisions/0014-docs-site-tool.md) (Docusaurus), cùng sáu lựa chọn của người viết ở [đơn vị 11](units/11-docs-site.md#what-changed-and-why): đọc `.md` theo CommonMark (chế độ Docusaurus còn ghi là thử nghiệm); liên kết từ `docs/` ra file khác trong repo trỏ tới GitHub, nhánh `main`; plugin tìm kiếm cộng đồng thay cho DocSearch; `@mermaid-js/layout-elk` 1.0.2 không khớp phiên bản mà `@docusaurus/theme-mermaid` khai; bước build trang chỉ chạy khi `nx affected` thấy thay đổi chạm tới nó; ba luật đọc kết quả, nhất là luật 2 của tiêu chí tìm kiếm (không chấp nhận thì 0014 phải mở lại).
4. Chấp nhận hoặc bác [0017](../../docs/architecture/09-decisions/0017-java-25-spring-boot-4-maven.md) (Java, Spring Boot, Maven; [đơn vị 07](units/07-java-nx-trial.md#what-changed-and-why)).
5. Chấp nhận hoặc bác 0018 đến 0024, các trang của đơn vị 12: [0018](../../docs/architecture/09-decisions/0018-keycloak-realm-per-tenant.md), [0019](../../docs/architecture/09-decisions/0019-ui-login-through-nextjs-server.md), [0020](../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md), [0021](../../docs/architecture/09-decisions/0021-lightweight-kubernetes-k3s-and-k3d.md), [0022](../../docs/architecture/09-decisions/0022-gateway-api-traefik-bundled-with-k3s.md), [0023](../../docs/architecture/09-decisions/0023-terraform-for-infrastructure-as-code.md), [0024](../../docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md).
6. Bốn lựa chọn của người viết ở [đơn vị 10](units/10-arc42-c4.md#what-changed-and-why): Structurizr chạy bằng CLI trong Docker, không qua MCP server (thiết kế mục 9.3 đã được sửa theo cách đang dùng ở đơn vị 12; chủ dự án vẫn xác nhận hoặc bác); "mọi service phát và nghe sự kiện" vẽ đúng câu chữ, cả 9 service có quan hệ tới Kafka; bên thứ ba là `person`; không vẽ bộ Grafana và lớp biên Gateway API. Cùng đơn vị đó: có chia view container thành nhiều view nhỏ để đọc được ở cỡ mặc định hay không (mục "Hiển thị trên GitHub"), và danh sách "Thiết kế để ngỏ, mô hình để trống, không tự chọn" ghi các chỗ thiết kế chưa nói mà mô hình để trống.
7. Ba chỗ [đơn vị 05](units/05-docs-tools-generate.md#what-changed-and-why) ghi là chủ dự án cần biết: thêm `@types/node` dòng 24 theo bản Node mà mise ghim; `"types": ["node"]` trong `tools/docs-tools/tsconfig.json` vì TypeScript 6.0 đổi mặc định; bố cục file sinh với markdownlint (dấu sinh ở dòng đầu, không tắt luật nào).
8. Các điều trong mục [Thiết kế chưa quyết](../../docs/features/prd.md#thiết-kế-chưa-quyết) của PRD. Ngoài ba điều đã thành đầu vào của chặng 1 ở mục 10 (ví và số dư ban đầu, tenant thứ hai, schema registry), mục đó còn: chặng nào làm hạn mức và giữ tiền; giá trị hạn mức và loại tài khoản được phép có số dư âm; đơn vị tiền, số chữ số thập phân, số tiền nhỏ nhất và lớn nhất; phí của chuyển tiền nội bộ; kết quả trả về cho lệnh gửi lại lần hai và lệnh thiếu khoá chống trùng; chuyển tới chính ví của mình; nội dung thông báo; giới hạn thời gian, thử lại và ngắt mạch ở chặng 1; Row-Level Security từ chặng 1 hay chặng 2; thời gian lưu giữ dữ liệu; trợ năng; chỉ số thành công và ngưỡng hiệu năng. PRD ghi mỗi điều được quyết ở chặng cần nó.
9. Các con số về giờ làm mỗi tuần và bộ nhớ ở thiết kế mục 3, và số đo ổ đĩa của [đơn vị 01](units/01-disk-gate.md) cùng bản ghi này, có được ở lại trong một repo công khai hay không.
10. Các đầu vào cho kế hoạch chặng 1, mỗi câu có mặc định đề xuất ở [bản ghi đơn vị 12](units/12-close-stage.md#đầu-vào-cho-kế-hoạch-chặng-1): mở ví và số dư cho hai người dùng nạp sẵn; tenant thứ hai là dữ liệu của test hay dữ liệu nạp sẵn; schema registry chạy từ chặng nào ([0020](../../docs/architecture/09-decisions/0020-event-schema-protobuf-confluent-registry.md)); đường đăng nhập của giao diện ([0019](../../docs/architecture/09-decisions/0019-ui-login-through-nextjs-server.md)); địa chỉ IPv4 công khai trả lại cuối mỗi buổi dựng AWS hay giữ cả tháng như thiết kế mục 7.2 ([0024](../../docs/architecture/09-decisions/0024-aws-hourly-prices-singapore.md); mặc định đề xuất: trả cuối mỗi buổi; giữ cả tháng thêm 3,60 USD mỗi tháng trong tháng 30 ngày).

## Chặng 0 cho thấy điều gì thay đổi các chặng sau

- **`@nx/maven` cần `MAVEN_HOME` trên Windows.** Không có biến này, mọi task Maven qua Nx hỏng với `Cannot run program "mvn"`; `scripts/check.sh` đặt nó từ `mvn --version`. Mọi service Java từ chặng 1 chạy qua Nx đều dựa vào điều này ([đơn vị 07](units/07-java-nx-trial.md)).
- **Maven Central có thể trả `429 Too Many Requests` trong CI**; job `check` lưu kho Maven bằng `actions/cache` ([đơn vị 07](units/07-java-nx-trial.md)).
- **Trang web tài liệu phải đọc `.md` theo CommonMark** (`markdown.format: 'detect'`, chế độ Docusaurus còn ghi là thử nghiệm): chế độ MDX mặc định hỏng ở 14 trang, và phần trông như thẻ HTML (ví dụ `<String>` ngoài khối code) không hiện mà build không báo ([đơn vị 11](units/11-docs-site.md)). Ai viết tài liệu từ chặng 1 phải để kiểu dữ liệu có dấu ngoặc nhọn trong dấu code.
- **Thời gian của job `check` trên CI tăng theo bước.** Thời gian job trên commit đã merge: 21 đến 38 giây ở các đơn vị 03, 04, 06, 08, 09, 10; 73 giây ở đơn vị 05; 98 giây ở đơn vị 07 (thêm Maven); 2 phút 14 giây ở đơn vị 11 (thêm build trang web tài liệu). Bước build trang chỉ chạy khi `nx affected` thấy thay đổi chạm tới nó ([đơn vị 11](units/11-docs-site.md)). Chặng 1 thêm nhiều service, nên thời gian này phải theo dõi.
- **Cache của Nx dùng chung giữa các bản clone trên cùng máy.** Bản clone mới ở đơn vị 12 lấy 51 trên 55 task từ cache; muốn chạy lại thật phải đặt `NX_SKIP_NX_CACHE=true` ([đơn vị 12](units/12-close-stage.md)). Bằng chứng "chạy trên bản clone mới" từ nay ghi rõ có dùng cache hay không.
- **Sơ đồ C4 sinh bằng Structurizr CLI trong Docker**, không qua MCP server; thiết kế mục 9.3 được sửa theo ở đơn vị 12 ([đơn vị 10](units/10-arc42-c4.md)). Mọi máy chạy `check.sh` cần Docker đang chạy.
- **Ổ C hết chỗ nhanh khi dùng Docker và các bản clone thử.** Ổ C giảm từ 37,6 GB (lần đo hai của đơn vị 01) xuống 9,1 GB lúc viết bản ghi này (mục "Chỗ trống ổ đĩa"); chặng 1 kéo thêm image của Kafka, PostgreSQL, Keycloak và bộ quan sát.
