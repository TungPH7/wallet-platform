# Hướng dẫn cho agent làm việc trong repo `wallet-platform`

Đọc file này ở đầu mỗi phiên. Chi tiết nằm ở các trang liệt kê ở mục cuối.

## Sản phẩm

`wallet-platform` là nền tảng ví điện tử trắng nhãn đa tenant: mỗi tenant là một công ty fintech vận hành thương hiệu ví riêng trên cùng một hệ thống ví, sổ cái và điều phối thanh toán. Dự án là chỗ học và dự án mẫu về backend, hệ phân tán, hạ tầng và vận hành, với lõi Java đạt mức production và các service vệ tinh mỏng viết bằng NestJS, Go, .NET và Python. Toàn bộ code do agent viết; chủ dự án review và kiểm chứng, và đây là môi trường thử nghiệm, không có tiền thật và dữ liệu cá nhân thật.

## Ràng buộc chung

- Tài liệu và trao đổi bằng tiếng Việt có dấu; code, comment, tên file, tên thư mục, thông điệp commit bằng tiếng Anh.
- Mọi script chạy được cả trong Git Bash trên Windows 10 lẫn trên Linux của CI. Không dùng lệnh chỉ có ở một bên.
- Mọi lệnh công cụ chạy qua `mise exec -- <lệnh>`. Không phụ thuộc vào công cụ cài sẵn trên máy.
- Phiên bản chỉ ghi ở một nơi cho mỗi loại: công cụ dòng lệnh trong `mise.toml` và `mise.lock`, gói npm trong `package.json` (và `pnpm-lock.yaml`), riêng công cụ npm mà cả gốc lẫn một gói workspace cùng khai thì trong mục `catalog` của `pnpm-workspace.yaml` (`package.json` ghi `catalog:`), Java, Spring Boot, Spring Cloud và plugin Maven trong các `pom.xml` (`libs/java/platform-parent/pom.xml` là POM cha). Đọc phiên bản ở đó, không chép số vào tài liệu. Gói npm khác cài bằng `pnpm add -D -E <gói>@latest` để khoá đúng phiên bản vào `package.json`; công cụ đã có trong `catalog` thì thêm bằng `pnpm add -D <gói>@catalog:` (thư viện chạy thật thì bỏ `-D`), vì `@latest` bỏ qua `catalog` mà không báo. Thư viện mà từ hai gói workspace trở lên cùng dùng cũng nằm trong `catalog`, để phiên bản chỉ ghi một lần. Gói workspace có phụ thuộc npm riêng thì khai mọi công cụ npm mà script của nó gọi.
- Action của bên thứ ba trong workflow ghi bằng mã commit đầy đủ, kèm comment tên phiên bản.
- Thông điệp commit theo Conventional Commits.
- Thông điệp commit không có dòng `Co-Authored-By` hay `Claude-Session`, và mô tả pull request không nhắc tới công cụ AI nào (chủ dự án quyết ngày 2026-12-11).
- Tài liệu và mọi file trong repo không chứa thông tin về chủ dự án: kinh nghiệm, mục tiêu cá nhân, lịch làm việc, cấu hình máy, tài khoản.
- Số đo của máy (tổng bộ nhớ, dung lượng và chỗ trống ổ đĩa, phiên bản phần mềm có sẵn trên máy) và đường dẫn thật của thư mục công cụ không ghi vào file được theo dõi: bản ghi nêu mức dùng của chính dự án và kết quả so với ngưỡng, đường dẫn tả bằng lời hoặc bằng chỗ giữ như `<tools-dir>` trong dấu code, số đo chủ dự án cần thì báo ngoài repo. Số giờ mỗi tuần của chủ dự án chỉ được viết là quỹ giờ mỗi tuần có hạn, giữ ngoài repo. Dòng bản quyền trong `LICENSE` là nơi duy nhất có tên chủ dự án (chủ dự án quyết ngày 2026-12-12).
- Agent commit, đẩy nhánh và mở pull request. Agent làm task không tự merge. Phiên điều phối merge pull request bằng merge commit khi đủ hai điều kiện: vòng soát độc lập kết luận đạt, và hai kiểm tra bắt buộc `check`, `gitleaks` qua trên commit mới nhất (chủ dự án quyết ngày 2026-12-11, thay cho quy tắc trước đó là chỉ chủ dự án merge).
- Không có bí mật trong repo. `raw-expectiation.txt` và `.claude/settings.local.json` nằm trong `.gitignore`. Không file nào được theo dõi chứa đường dẫn thư mục người dùng trên máy.
- Mọi lời gọi `docker compose` đi qua hàm chung của `scripts/slice.sh`, hoặc tự ghim `--project-name`, `--env-file` và bỏ mọi biến `COMPOSE_*`: máy có project Compose khác.
- Agent không dọn, không chuyển dữ liệu Docker, không cài MCP server, không sửa repo khác. Một ngoại lệ (chủ dự án quyết ngày 2026-12-29): được xoá image cũ của chính dự án, tức image không còn tên và mang nhãn `com.docker.compose.project=wallet-platform`, từng cái theo mã, không `--force`; `slice.sh up --all` tự làm việc này. Riêng `slice.sh` còn xoá, theo mã từng bản ghi, bộ đệm build dựng dưới `/opt/wallet-platform/` mà không image nào dùng (đề xuất ở trang quyết định 0038). Mọi thứ khác trong Docker vẫn không được xoá, và agent không chạy lệnh `prune` nào bằng tay.
- Trước khi nêu một điều về công cụ (lệnh, cờ, phiên bản), tra tài liệu chính thức hoặc chạy `--help`, và ghi nguồn vào trang quyết định liên quan.
- Nói một bước là đạt thì dán lệnh đã chạy và kết quả của nó vào bản ghi đơn vị review; đầu ra có số đo của máy thì tóm thành kết quả so với ngưỡng (dòng "Số đo của máy" ở trên). Chưa chạy thì ghi là chưa chạy.
- Khi một bước kiểm tra không cho kết quả mong đợi: agent làm task dừng, ghi lại kết quả thật, báo phiên điều phối. Phiên điều phối quyết trong phạm vi thiết kế, ghi quyết định, lý do và cái giá nếu sai vào bản ghi đơn vị (lựa chọn đáng kể thì thêm trang quyết định `proposed`) và vào danh sách của bản ghi chặng, rồi làm tiếp. Không nới hay bỏ một kiểm tra, không lặng lẽ đổi công cụ.
- Trang quyết định theo mẫu MADR 4.0.0. Trạng thái của mỗi trang kiến thức chỉ ghi ở phần khai báo đầu file của chính nó.

## Bốn điều cấm của sản phẩm

Thiết kế tổng mục 2.3. Vi phạm một điều là dự án thất bại dù về kỹ thuật nó vẫn chạy.

1. **Tiền thật.** Số dư ví chỉ là số liệu thử. Không nạp, rút với tài khoản ngân hàng thật.
2. **Dữ liệu cá nhân thật.** eKYC chỉ chạy trên dữ liệu giả. Bản demo công khai dùng tài khoản tạo sẵn, không mở đăng ký.
3. **Mạo danh.** Bộ giả lập không dùng tên, logo hay giao diện của ngân hàng và Napas thật trên bản công khai.
4. **Tự nhận là dịch vụ được cấp phép.** Mọi giao diện công khai ghi rõ đây là môi trường thử nghiệm.

Các điều khác ở mục 2.3 (không đi tắt kiểu demo, không có code chủ dự án không giải thích được, tài liệu không lệch với code, không có hoá đơn AWS bất ngờ, không cắt phạm vi, không chép quyết định chưa kiểm chứng) cũng áp dụng; điều về code chủ dự án không giải thích được là mục tiêu của đợt review về sau, không phải cổng chặn việc xây.

## Quyền và giới hạn của agent

Thiết kế tổng mục 10.3; quyết định ngày 2026-12-26 ở `docs/architecture/09-decisions/0027-build-all-stages-before-owner-review.md`.

- Agent xây mọi chặng theo thứ tự, các task lần lượt, không chờ chủ dự án review đơn vị, duyệt kế hoạch chặng hay nhận trang quyết định. Kế hoạch chặng được soát độc lập rồi thực hiện. Trang quyết định do agent viết giữ `proposed`; chỉ chủ dự án đổi sang `accepted` hoặc `rejected`.
- Một điểm dừng: khi chặng 1 đã xây, agent dừng; chặng 2 chỉ bắt đầu khi chủ dự án nói làm tiếp.
- Cuối mỗi chặng: vòng soát cả chặng, bản ghi chặng, hướng dẫn học `changes/stage-<n>/study-guide.md`, và tag `stage-<n>-built` trên `main` do phiên điều phối tạo.
- Agent được commit, đẩy nhánh và mở pull request. Pull request được merge khi vòng soát độc lập kết luận đạt và các kiểm tra bắt buộc của CI (`check`, `gitleaks`) qua trên commit mới nhất; người merge là phiên điều phối, không phải agent làm task. Chủ dự án review theo từng chặng sau khi mọi chặng đã xây.
- Agent được cài công cụ phát triển vào ổ không phải ổ hệ thống mà không hỏi từng lần, và báo lại đã cài gì.

Ba giới hạn:

1. Nhánh `main` được bảo vệ: không đẩy thẳng, phải qua pull request và CI.
2. Không đụng tới thứ nằm ngoài dự án khi chưa hỏi: dữ liệu Docker, repo khác, cấu hình hệ thống, MCP server.
3. Trên AWS, chỉ dùng tài khoản IAM quyền hẹp do chủ dự án tạo; toàn bộ hoá đơn một tháng không quá 20 USD. Phiên điều phối báo chủ dự án trước buổi dựng đầu tiên, và báo thời gian, chi phí thực tế sau mỗi buổi (thiết kế mục 7.2).

Vẫn phải dừng và hỏi chủ dự án: chi vượt trần AWS; điều chạm tới bốn điều cấm của sản phẩm; tài khoản phải đứng tên chủ dự án (gom lại, ít yêu cầu nhất có thể mỗi chặng); thứ nằm ngoài dự án (giới hạn 2); viết lại lịch sử git; đổi bảo vệ nhánh.

Không bao giờ dùng `git commit --no-verify`, không tắt một kiểm tra để được kết quả xanh.

## Lệnh

| Lệnh | Làm gì |
| --- | --- |
| `bash scripts/check.sh` | Mọi kiểm tra, theo thứ tự, dừng ở lỗi đầu tiên; CI chạy đúng lệnh này. Phải thoát 0 trước khi commit. Danh sách bước ở `docs/how-to/run-checks.md` |
| `bash scripts/check-nx-projects.sh` | Kiểm mọi module Maven và mọi script `lint`, `typecheck`, `test`, `build` của gói workspace đều là target của Nx, và hai target `pact-generate`, `pact-verify` còn đó và còn nối với nhau; một bước của `check.sh` |
| `bash scripts/nx-maven.sh <lệnh nx>` | Chạy Nx khi target có thể là task Maven, ví dụ `run-many -t test`; giới hạn bộ chạy Maven ở một luồng và hỏng khi có kết quả bị mất; ba bước của `check.sh` |
| `bash scripts/check-contracts.sh lint\|buf-breaking\|oasdiff` | Kiểm hợp đồng trong `contracts/` và so với nhánh gốc (`NX_BASE`, không có thì `origin/main`); ba bước của `check.sh`, đứng trước các bước Nx |
| `bash scripts/nx-maven.sh run dev.walletplatform:wallet-ledger:pact-verify` | Contract test của sự kiện chuyển tiền: `notification` sinh hợp đồng, `wallet-ledger` được kiểm với nó; một bước của `check.sh`, đứng trước bước `nx` |
| `mise exec -- pnpm docs:gen` | Sinh lại `docs/STATUS.md` và các `README.md` mục lục trong `docs/` từ phần khai báo đầu file |
| `mise exec -- pnpm docs:check` | Kiểm phần khai báo, manifest, liên kết tương đối và file sinh; không ghi gì |
| `bash scripts/c4.sh validate` | Kiểm mô hình C4 `docs/architecture/workspace.dsl`; cần Docker đang chạy |
| `bash scripts/c4.sh export` | Sinh lại `docs/architecture/c4-views.md` từ mô hình; chạy sau mỗi lần sửa `workspace.dsl` |
| `bash scripts/c4.sh check` | Kiểm mô hình và kiểm `c4-views.md` khớp từng byte với mô hình; một bước của `check.sh` |
| `mise exec -- pnpm nx build docs-site` | Build trang web tài liệu (Docusaurus) từ `docs/` vào `apps/docs-site/build/`; một bước của `check.sh` |
| `mise exec -- pnpm --filter docs-site run preview` | Phục vụ bản build của trang web tài liệu tại `http://localhost:3000`; `run dev` thì chạy thử, tự tải lại khi sửa trang |
| `bash scripts/check-no-hardcoded-values.sh` | Tìm tenant, người dùng mẫu và image container viết cứng trong mã; một bước của `check.sh` |
| `bash scripts/slice.sh up` | Bật lát hạ tầng trên máy (PostgreSQL, Kafka, schema registry, Keycloak, MongoDB), tạo topic của Kafka, đăng ký lược đồ sự kiện, chờ mọi container sẵn sàng (khoẻ, hoặc đã xong với container chạy một lần), rồi nạp người dùng mẫu vào Keycloak; cần Docker đang chạy |
| `bash scripts/slice.sh up --all` | Dựng các service trong `deploy/compose/services.yaml` (Maven hoặc pnpm) rồi bật cùng hạ tầng; sau đó xoá mọi image không còn tên, mang nhãn của dự án mà không container nào dùng, và mọi bản ghi bộ đệm build dựng dưới `/opt/wallet-platform/` mà không image nào dùng |
| `bash scripts/seed-identity.sh local` | Nạp người dùng mẫu, mật khẩu, bí mật và địa chỉ quay lại của `wallet-web` vào Keycloak đang chạy; `slice.sh up` tự gọi, chạy lại không đổi gì |
| `bash scripts/slice.sh status` | Mỗi container của lát một dòng kèm trạng thái khoẻ, hoặc kết quả của container chạy một lần; `logs [<tên>]` xem log |
| `bash scripts/slice.sh down` | Dừng lát, giữ dữ liệu; `down --volumes` xoá cả dữ liệu của lát |
| `mise exec -- pnpm nx e2e e2e` | Chạy kịch bản đầu cuối (Playwright) trên lát đang chạy; cần `slice.sh up --all` và trình duyệt đã cài (`docs/how-to/setup-machine.md`). `check.sh` không chạy nó |
| `mise exec -- mvn -q spotless:apply` | Sửa định dạng mã Java |
| `gh pr checks <số> --watch` | Chờ và xem kết quả CI của pull request |

File sinh có dòng đầu `<!-- GENERATED by docs-tools. Do not edit. -->`: không sửa tay, chạy `docs:gen`. `docs/architecture/c4-views.md` cũng là file sinh, dấu `<!-- GENERATED by scripts/c4.sh. Do not edit. -->` nằm ngay sau phần khai báo: không sửa tay, chạy `bash scripts/c4.sh export`. `c4.sh` gọi thẳng `docker` (Docker không do mise quản lý). Chạy Docusaurus bằng tay thì đặt `NO_UPDATE_NOTIFIER=1` như `check.sh`, để nó không hỏi npm bản mới; chạy Next.js bằng tay (kể cả `pnpm nx build wallet-web`) thì đặt `NEXT_TELEMETRY_DISABLED=1` như `check.sh` và `slice.sh`, để nó không gửi thống kê sử dụng; cấu hình trang web ở `apps/docs-site/docusaurus.config.js` và lý do ở trang quyết định 0014. Mỗi `.md` trong `docs/` cần phần khai báo có `title`. Chạy `pnpm nx` bằng tay trên Windows thì đặt `MAVEN_HOME` như dòng `MAVEN_HOME=` trong `scripts/check.sh`; `check.sh` dừng khi biến này trống. Task Maven thì chạy qua `bash scripts/nx-maven.sh` thay cho `pnpm nx`, hoặc tự đặt `JDK_JAVA_OPTIONS=-XX:ActiveProcessorCount=1`: thiếu nó thì bộ chạy Maven của Nx làm mất kết quả và `install` hỏng ngẫu nhiên (trang quyết định 0009). Target cần một profile Maven thì gọi `mvn` bằng `nx:run-commands`, vì bộ chạy đó bỏ qua `-P` mà không báo (cùng trang). Thứ tự build cho mã sinh khai một lần ở `targetDefaults` của `nx.json`; project thêm `dependsOn` riêng thì giữ `"..."` ở đầu danh sách (trang quyết định 0009). Gói TypeScript có `src/` cần hai script `test` và `coverage-check` như `services/notification/package.json` (trang quyết định 0028). Bộ đệm của Nx nằm ở `.nx/cache` trong repo (git bỏ qua), `nx.json` tắt Nx Cloud và analytics; lý do ở trang quyết định 0009. `docs:gen` và `docs:check` chạy `tools/docs-tools/src/main.ts`; `cli.ts` chỉ chứa `runCli`. Móc git: `pre-commit` chạy `scripts/check-public-safety.sh` và gitleaks, `commit-msg` chạy commitlint.

## Bản đồ thư mục

```text
CLAUDE.md, README.md, LICENSE       file này; lối vào của repo; giấy phép MIT
mise.toml, mise.lock                phiên bản công cụ dòng lệnh
package.json, pnpm-lock.yaml        gói npm và script docs:gen, docs:check
pnpm-workspace.yaml, nx.json        workspace pnpm và mục catalog; cấu hình Nx
pom.xml                             POM gốc, gom các module Maven
lefthook.yml, commitlint.config.js  móc git
tsconfig.base.json, eslint.config.mjs, .prettierrc.json, .markdownlint-cli2.jsonc
                                    cấu hình TypeScript, ESLint, Prettier, markdownlint
.shellcheckrc                       cấu hình ShellCheck (bước "shell: shellcheck" của check.sh)
.github/workflows/                  ci.yml (job check, gitleaks), links.yml (kiểm liên kết ngoài hằng tuần)
scripts/                            check.sh, check-public-safety.sh, check-nx-projects.sh (mọi module Maven và
                                    script của gói là target Nx), check-contracts.sh (buf, oasdiff),
                                    nx-maven.sh (chạy Nx với task Maven),
                                    check-no-hardcoded-values.sh (giá trị viết cứng trong mã), c4.sh (sơ đồ C4
                                    từ Structurizr DSL),
                                    slice.sh (bật, tắt lát trên máy), seed-identity.sh (nạp người dùng mẫu
                                    vào Keycloak), lib/secrets.sh (danh sách và hàm sinh bí mật),
                                    test/ (<tên>.test.sh: test của phần bảo vệ dữ liệu và
                                    project Compose khác, của bước kiểm giá trị viết cứng, của nx-maven.sh
                                    và của luật hợp đồng trong check-nx-projects.sh; bước "shell: tests" chạy mọi file)
contracts/                          hợp đồng: events/ (Protobuf, cấu hình buf.yaml, buf.gen.yaml), openapi/ (REST;
                                    oasdiff-warn-ignore.txt ghi cảnh báo của oasdiff được cho qua, kèm lý do),
                                    registry/register-schemas.sh (đặt BACKWARD_TRANSITIVE và đăng ký lược đồ sự kiện,
                                    chạy trong SCHEMA_REGISTRY_IMAGE, chạy lại không đổi gì),
                                    errors/error-codes.yaml (mọi mã lỗi, mã trạng thái, câu chữ vi và en)
deploy/versions.env                 tham chiếu image container kèm digest và cổng trên máy, nơi duy nhất ghi chúng
deploy/compose/                     file Docker Compose của lát: infra.yaml (hạ tầng), services.yaml (service); .env.local do slice.sh sinh, git bỏ qua
deploy/kafka/                       create-topics.sh: tạo topic, chạy trong KAFKA_IMAGE, chạy lại không đổi gì
deploy/postgres/init/               script tạo role và database, chạy khi thư mục dữ liệu còn trống
deploy/mongodb/init/                script tạo tài khoản và chỉ mục của database notification, chạy khi thư mục dữ liệu còn trống
deploy/keycloak/realms/             file realm, không có người dùng và bí mật: alpha (lát nạp), beta (chỉ test nạp)
deploy/keycloak/themes/             theme trang đăng nhập, có dòng môi trường thử nghiệm
deploy/tenants/                     tenants.schema.json, tenants.local.yaml (lát), sample-data.yaml (người dùng, ví mẫu),
                                    sample-data.schema.json
deploy/package.json, deploy/test/   gói @wallet-platform/deploy: test của file realm, file tenant, seed-identity.sh
test-fixtures/two-tenants/          dữ liệu hai tenant alpha, beta; mọi test cần hai tenant dùng thư mục này
tools/docs-tools/                   TypeScript: kiểm phần khai báo, sinh mục lục và STATUS.md; lối vào src/main.ts
apps/docs-site/                     trang web tài liệu (Docusaurus) dựng từ docs/; build/ và .docusaurus/ do git bỏ qua
apps/wallet-web/                    ứng dụng ví (Next.js): tenant từ Host, hai ngôn ngữ, đăng nhập và đăng xuất ở phía server,
                                    số dư, chuyển tiền, thông báo; apiFetch gọi cổng API; src/api/generated/ là kiểu sinh từ
                                    contracts/openapi, git bỏ qua; README.md ghi biến cấu hình, luật khi viết thêm trang, cách chạy
apps/e2e/                           kịch bản đầu cuối (Playwright): fixtures/ (test dùng chung, signIn, người dùng mẫu, biến E2E_*),
                                    tests/; .playwright/ là báo cáo, git bỏ qua; README.md ghi biến, luật khi viết kịch bản
libs/java/platform-parent/          POM cha cho mọi service Java; ghi phiên bản Spring Cloud
libs/java/contracts-events/         lớp Java sinh từ contracts/events lúc build; mã sinh không commit
libs/ts/contracts-events/           TypeScript sinh từ contracts/events bằng script build; mã sinh không commit
libs/ts/test-support/               hàm cho test: đọc image từ versions.env, bật Keycloak hai tenant trong container
libs/ts/platform-support/           thư viện chung của service và ứng dụng TypeScript: đọc file tenant, danh mục mã lỗi;
                                    build đổi contracts/errors/error-codes.yaml thành JSON trong dist/
libs/java/platform-support/         thư viện chung của service Java: đọc file tenant (TenantDirectory),
                                    danh mục mã lỗi (ErrorCatalog), đọc YAML, kiểm access token (gói identity:
                                    TenantTokens cho Spring MVC, ReactiveTenantTokens cho WebFlux)
libs/java/test-support/             hàm cho test Java: image từ versions.env, đường dẫn file trong repo,
                                    proxy làm chậm một phụ thuộc (LatencyProxy), Keycloak hai tenant (TwoTenantKeycloak),
                                    nơi cấp token giả (FakeIssuer)
services/api-gateway/               cổng API (Java, Spring Cloud Gateway bản WebFlux): tenant từ Host, kiểm token,
                                    so tenant, chuyển tiếp; README.md ghi biến cấu hình và cách chạy
services/notification/              service thông báo (NestJS): nghe sự kiện chuyển tiền từ Kafka, khử trùng, lưu vào MongoDB;
                                    API đọc thông báo, kiểm access token, kiểm khoẻ;
                                    test/contract/ sinh hợp đồng của sự kiện vào pacts/ (git bỏ qua), wallet-ledger được kiểm với nó;
                                    image/ là phụ thuộc cho image, do slice.sh dựng, git bỏ qua; README.md ghi biến cấu hình và cách chạy
services/wallet-ledger/             ví và sổ cái (Java, Spring Boot): lược đồ Flyway, dữ liệu mẫu, ghi bút toán kép,
                                    API ví và chuyển tiền, kiểm access token, phát sự kiện ra Kafka qua outbox, kiểm khoẻ, Dockerfile; README.md ghi biến cấu hình và cách chạy
docs/                               tài liệu mô tả hệ thống như nó đang là
  README.md, STATUS.md              sinh tự động
  _manifest.yaml                    slug bắt buộc của trang kiến thức và lab
  architecture/01-...04-*.md        arc42 mục 1 đến 4: mục tiêu, ràng buộc, bối cảnh, chiến lược
  architecture/workspace.dsl        mô hình C4 (Structurizr DSL), nguồn của c4-views.md
  architecture/c4-views.md          sinh bởi scripts/c4.sh: sơ đồ bối cảnh và container
  architecture/06-runtime-view/     đường đi của yêu cầu; nội dung từ chặng 1
  architecture/09-decisions/        trang quyết định theo MADR, mẫu 0000-template.md
  architecture/12-glossary.md       bảng thuật ngữ
  architecture/context-map.md       bản đồ miền nghiệp vụ
  features/prd.md                   PRD: năng lực, tiêu chí chấp nhận của chuyển tiền nội bộ
  features/<id>/                    feature.yaml và README.md của từng tính năng
  topics/<nhóm>/                    trang kiến thức
  labs/                             so sánh công cụ trùng vai
  how-to/, reference/, interview/   hướng dẫn; tra cứu; câu hỏi phỏng vấn
changes/                            lịch sử theo chặng, không thuộc docs/
  00-overall/design.md              thiết kế tổng đã duyệt
  _templates/review-unit.md         mẫu bản ghi đơn vị review
  _templates/study-guide.md         mẫu hướng dẫn học một chặng
  stage-0/plan.md, stage-0/units/   kế hoạch và bản ghi đơn vị của chặng 0
  stage-0/stage-record.md           bản ghi chặng 0: đơn vị, việc còn mở, việc chờ chủ dự án
  stage-1/plan.md                   kế hoạch chặng 1, đã soát độc lập, thực hiện theo trang quyết định 0027
  stage-0/study-guide.md            hướng dẫn học chặng 0: 13 buổi, đọc gì, chạy gì, quyết định chờ chủ dự án
  <chặng>/study-guide.md            hướng dẫn học của chặng, có khi chặng đã xây (hiện có: chặng 0)
```

Dự kiến, chưa có: các service khác trong `services/<tên>/` (chặng 1).

## Quy trình một đơn vị review

Mỗi task của kế hoạch là một đơn vị review, đủ nhỏ để chủ dự án review trong không quá 2 giờ.

1. Tạo nhánh từ `main`: `stage-<n>/<NN>-<tên-ngắn>`.
2. Làm theo các bước của task, luôn kèm test. Lựa chọn đáng kể ghi thành trang quyết định từ mẫu `docs/architecture/09-decisions/0000-template.md`, với số tiếp theo chưa dùng.
3. Cập nhật mọi trang tài liệu mà thay đổi chạm tới; chạy `mise exec -- pnpm docs:gen`.
4. Chạy `bash scripts/check.sh`, thoát 0.
5. Viết bản ghi `changes/<chặng>/units/<NN>-<tên-ngắn>.md` từ `changes/_templates/review-unit.md`: lệnh và kết quả thật; vài câu hỏi tự kiểm kiểu phỏng vấn; `Owner result` và `Review hours` ghi "Chưa có", vì đó là phần của chủ dự án.
6. Commit (móc git phải qua), đẩy nhánh, mở pull request đích `main` với mô tả tiếng Việt: thay đổi gì, bằng chứng, điều chủ dự án cần xem trước.
7. Chờ `check` và `gitleaks` qua; hỏng thì đọc log, sửa nguyên nhân. Thêm liên kết pull request và kết quả CI vào bản ghi.

Hai trạng thái (thiết kế mục 10.1): "Đã xây và kiểm chứng" khi đơn vị đã merge theo quy tắc merge ở trên; "Chủ dự án đã review" khi chủ dự án đã học và tự trả lời được các câu hỏi. Đơn vị sau không chờ trạng thái thứ hai của đơn vị trước.

## Đọc tiếp

- `docs/how-to/work-with-the-agent.md`: vòng đời chặng, đơn vị review, cách chủ dự án review, cách ghi số giờ.
- `docs/how-to/run-checks.md`: từng bước của `check.sh` và cách đọc lỗi.
- `docs/how-to/run-the-slice.md`: bật, tắt, xem lát trên máy và cách xử lý lỗi.
- `docs/how-to/setup-machine.md`: cài mise và chạy kiểm tra trên máy mới.
- `docs/architecture/09-decisions/README.md`: mục lục các trang quyết định.
- `docs/STATUS.md`: trạng thái mọi trang kiến thức, lab và tính năng.
- `changes/00-overall/design.md`: thiết kế tổng; kế hoạch của chặng đang làm trong `changes/<chặng>/plan.md`.
