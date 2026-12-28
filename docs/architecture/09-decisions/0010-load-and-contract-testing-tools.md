---
title: "0010. Công cụ đo tải (k6) và contract test (Pact, buf, schema registry, oasdiff)"
status: accepted
date: 2026-12-11
decision-makers: chủ dự án
---

## Context and Problem Statement

Hệ thống có năm ngôn ngữ, giao tiếp qua REST, gRPC và sự kiện Kafka (thiết kế mục 6.2). Hợp đồng giao tiếp nằm trong repo, có phiên bản, và CI phải bắt được thay đổi phá tương thích. Lõi Java phải có số đo tải (thiết kế mục 2.1), đo được trên cả REST, gRPC và Kafka, và xem được cạnh metric của hệ thống. Cần chọn công cụ đo tải và công cụ contract test cho từng loại hợp đồng.

Đây là điều chủ dự án đã chốt ngày 2026-12-11 sau thảo luận (thiết kế mục 7.6 và mục 13 điểm 6). Các tầng test khác (unit, integration với cơ sở dữ liệu và Kafka thật trong container, E2E bằng Playwright; Cypress và Selenium là lab) nằm ở cùng mục 7.6 nhưng không phải nội dung của trang này.

## Decision Drivers

- Hệ thống có năm ngôn ngữ, nên công cụ contract test không được chỉ hợp với một stack.
- Chặn triển khai khi chưa có kết quả xác minh hợp đồng.
- Kiểm hợp đồng sự kiện mà không cần Kafka chạy.
- Đo tải được REST, gRPC và Kafka; số đo xem được trên Grafana cạnh metric của hệ thống.
- Chạy đo tải phân tán trên K8s.

## Considered Options

Contract test giữa các service (REST và sự kiện):

- Pact, kèm Pact Broker tự chạy
- Spring Cloud Contract

Đo tải:

- k6

Thiết kế không ghi công cụ đo tải nào khác đã được xét, và không có câu nào lập luận chống một công cụ đo tải cụ thể. Trang này không tự đặt ra phương án bị loại cho phần đo tải; nếu cần so sánh, chủ dự án bổ sung khi review.

## Decision Outcome

Chosen option: "Pact, kèm Pact Broker tự chạy", because hệ thống có năm ngôn ngữ, còn tài liệu của Pact khuyên cân nhắc Spring Cloud Contract khi mọi service đều là Spring.

Loại "Spring Cloud Contract", vì nó hợp khi mọi service đều là Spring, mà hệ thống này chỉ có lõi viết bằng Java.

Mỗi loại hợp đồng một công cụ (thiết kế mục 7.6):

| Hợp đồng | Công cụ | Kiểm gì |
| --- | --- | --- |
| REST giữa các service | Pact, kèm Pact Broker tự chạy và lệnh `can-i-deploy` trong pipeline | Điều bên gọi mong đợi có được bên cung cấp đáp ứng không; chặn triển khai nếu chưa có kết quả xác minh |
| Sự kiện Kafka | Pact cho message, cộng chế độ tương thích của schema registry | Sự kiện mới có phá bên nghe không. Pact kiểm nội dung message mà không cần Kafka chạy |
| gRPC | `buf breaking` và `buf lint` | Thay đổi protobuf có phá tương thích không. Bắt đầu với nhóm luật `FILE` |
| REST công khai | oasdiff | Đặc tả OpenAPI có thay đổi phá vỡ không; `--fail-on WARN` làm CI báo lỗi ở cả mức `warning` lẫn `error` |

Schema registry nào (Confluent hay Apicurio) và chế độ tương thích nào chọn ở chặng 1 (thiết kế mục 7.6, mục 14).

**Mức chặn của oasdiff.** Quyết định ban đầu ghi `--fail-on ERR`. Chủ dự án siết thành `--fail-on WARN` ngày 2026-12-26, vì hệ thống chưa có bên gọi ngoài nào nên báo thừa rẻ hơn bỏ sót.

- Thay đổi mức `warning` có chủ ý được cho qua bằng một dòng trong [`contracts/openapi/oasdiff-warn-ignore.txt`](../../../contracts/openapi/oasdiff-warn-ignore.txt), truyền bằng `--warn-ignore`. Dòng đó ghi cả lý do và được soát cùng pull request. Nó chỉ có hiệu lực trong chính thay đổi thêm nó: `check-contracts.sh` chỉ đưa cho oasdiff những dòng mà nhánh gốc chưa có, nên sau khi merge file là nhật ký các cảnh báo đã nhận. Cách ghi ở [Cho qua một cảnh báo của oasdiff](../../how-to/run-checks.md#cho-qua-một-cảnh-báo-của-oasdiff).
- Thay đổi mức `error` không có đường cho qua: `--err-ignore` không được dùng. oasdiff còn đọc tuỳ chọn từ file cấu hình ở thư mục đang chạy hoặc từ biến `OASDIFF_CONFIG`, và `err-ignore` hay `severity-levels` đặt ở đó che được lỗi. Vì vậy script dừng khi gốc repo có file `.oasdiff.*` hoặc `oasdiff.*`, bỏ biến đó, và truyền một file cấu hình rỗng bằng `--config`. Kiểm tra này nằm trong `check-contracts.sh`, không nằm ở kiểm tra an toàn công khai, để thấy cả file chưa được git theo dõi.
- Mỗi hợp đồng OpenAPI là một file tự đủ: `$ref` tới URL hay tới file khác làm hỏng bước (`--allow-external-refs=false`). Nội dung sau một URL đổi được mà file hợp đồng không đổi, và khi đó cả hai phía của phép so cùng đọc nội dung mới.
- `contracts/` chỉ gồm file và thư mục thường. Git không liệt kê gì phía sau một liên kết tượng trưng hay một submodule, nên chúng che được cả hợp đồng. Ba bước hợp đồng đều từ chối chúng, ở cây làm việc, ở index và ở nhánh gốc. Thay đổi thêm chúng phải hỏng ngay, vì khi chúng đã ở `main` thì mọi thay đổi sau đều hỏng.
- Tên trong `contracts/openapi/` chỉ gồm chữ cái không dấu, chữ số, dấu chấm, gạch dưới, gạch nối, và có đuôi `.yaml`. Script từ chối tên khác, thay vì xử lý riêng từng ký tự lạ.
- Endpoint ở mọi mức `x-stability-level` đều được so (`--stability-level draft`). Mặc định của oasdiff bỏ qua endpoint `draft` và `alpha`, nên một hợp đồng mới tự ghi mức đó thì về sau đổi hay xoá đều không bị báo.
- **Xoá sau khi đánh dấu `deprecated` thì không bị chặn.** oasdiff coi cả việc đánh dấu lẫn việc xoá về sau là không phá vỡ, trừ khi `x-sunset` ghi một ngày chưa tới. Vì vậy bước được soát là lúc đánh dấu: pull request đánh dấu `deprecated` là nơi thật sự quyết định việc xoá. Đây là ngoại lệ duy nhất còn lại theo thiết kế.
- File cho qua nằm cạnh các hợp đồng nó nói tới. Nó là file duy nhất trong `contracts/openapi/` không theo quy tắc đuôi `.yaml`, vì nó không phải hợp đồng cần so sánh.

Đo tải bằng k6, vì: kịch bản viết bằng JS/TS; gRPC nằm trong mô-đun lõi `k6/net/grpc`; Kafka qua phần mở rộng `xk6-kafka`; số đo đẩy về Prometheus qua remote write nên xem được cạnh metric của hệ thống trên Grafana; chạy phân tán trên K8s bằng k6-operator.

Hai điểm phải tính tới với k6: đầu ra remote write còn ở trạng thái thử nghiệm, và khi chạy phân tán thì ngưỡng không được tính gộp giữa các runner.

Theo chặng: chặng 1 có một contract test cho sự kiện (thiết kế mục 12.2) và kiểm tra phá tương thích cho REST qua cổng API ([0006](0006-two-layer-api-gateway.md)); gRPC có từ chặng 3 (thiết kế mục 6.1); đo tải sổ cái ở chặng 2 (thiết kế mục 11.1).

### Consequences

- Good, because mỗi loại hợp đồng có công cụ chuyên cho nó, không gắn với stack của một service.
- Good, because `can-i-deploy` chặn triển khai khi bên cung cấp chưa xác minh hợp đồng.
- Good, because số đo tải nằm cùng Grafana với metric, log và trace của hệ thống.
- Bad, because thêm Pact Broker là một thành phần phải tự chạy.
- Bad, because bốn công cụ contract khác nhau, mỗi công cụ một cấu hình trong CI.
- Good, because một thay đổi mức `warning` của hợp đồng REST, như xoá một trường khỏi thân yêu cầu, không vào được `main` nếu không có một dòng lý do đã được soát.
- Bad, because 24 luật mức `warning` của phiên bản oasdiff đang khoá nay chặn được pull request, kể cả khi thay đổi là chủ ý, như đổi `pattern` của một trường. Mỗi lần như vậy phải thêm một dòng vào file cho qua.
- Good, because một dòng cho qua đã merge không cho qua được cùng cảnh báo ở lần sau.
- Bad, because oasdiff không in cảnh báo đã được cho qua, nên phải dán cảnh báo vào bản ghi trước khi thêm dòng.
- Bad, because sửa chữ một dòng cũ làm nó thành dòng mới, tức có hiệu lực lại trong thay đổi đó. Người soát phải để ý.
- Bad, because đầu ra remote write của k6 còn thử nghiệm, và ngưỡng không tính gộp khi chạy phân tán.

### Confirmation

Chưa có kiểm tra nào trong repo; chưa có hợp đồng nào. Kiểm lần đầu ở chặng 1: contract test cho sự kiện chạy trong CI, và trang quyết định chọn schema registry có mặt. Đo tải kiểm lần đầu ở chặng 2, khi có báo cáo đo tải của sổ cái.

Ngày 2026-12-26 ([đơn vị 03 của chặng 1](../../../changes/stage-1/units/03-contracts.md)): `check.sh` chạy `buf lint`, `buf breaking` và `oasdiff breaking` trên `contracts/`; oasdiff ở phiên bản khoá trong `mise.toml` xếp vào `ERR` việc xoá một trường bắt buộc khỏi câu trả lời hay cho một trường của yêu cầu thành bắt buộc, và vào `WARN` việc xoá một trường khỏi thân yêu cầu hay đổi `pattern` của một trường (nguồn: `oasdiff checks changelog`).

Cùng ngày ([đơn vị 03b của chặng 1](../../../changes/stage-1/units/03b-oasdiff-fail-on-warn.md)): bước này chuyển sang `--fail-on WARN`. Bản ghi có lần chạy cho thấy thay đổi mức `warning` bị chặn, một dòng khớp cho nó qua, và một dòng tương tự không cho qua được mức `error`.

Ngày 2026-12-28 ([đơn vị 15 của chặng 1](../../../changes/stage-1/units/15-event-contract-test.md)): `check.sh` chạy contract test bằng Pact cho sự kiện chuyển tiền. Bên phát bỏ trống một trường mà bên nghe cần thì bước này hỏng và nêu tên trường, còn `buf breaking` vẫn đạt.

## Pros and Cons of the Options

### Pact, kèm Pact Broker tự chạy

- Good, because không đòi mọi service cùng là Spring; có Pact cho message.
- Good, because `can-i-deploy` chặn triển khai khi chưa có kết quả xác minh.
- Bad, because phải tự chạy Pact Broker.

### Spring Cloud Contract

- Good, because tài liệu của Pact ghi nó có thể dễ tích hợp hơn khi gắn với JVM, nhất là Spring.
- Bad, because hệ thống có năm ngôn ngữ, không phải mọi service đều là Spring.

### k6

- Good, because REST, gRPC (mô-đun lõi) và Kafka (`xk6-kafka`) trong một công cụ; số đo về Prometheus; chạy phân tán bằng k6-operator.
- Bad, because remote write còn thử nghiệm; ngưỡng không tính gộp giữa các runner.

## More Information

Nguồn chép từ thiết kế mục 16:

- Đo tải: <https://grafana.com/docs/k6/latest/using-k6/protocols/grpc/> (gRPC trong `k6/net/grpc`); <https://github.com/grafana/xk6-kafka> (Kafka); <https://grafana.com/docs/k6/latest/results-output/real-time/prometheus-remote-write/> (remote write); <https://github.com/grafana/k6-operator> (chạy phân tán trên K8s).
- Contract test: <https://docs.pact.io/getting_started/comparisons> (so sánh với Spring Cloud Contract); <https://docs.pact.io/pact_broker/can_i_deploy> ; <https://docs.pact.io/university/message-pact-async/step2> (Pact cho message) ; <https://buf.build/docs/breaking/> ; <https://docs.confluent.io/platform/current/schema-registry/fundamentals/schema-evolution.html> (chế độ tương thích) ; <https://github.com/Tufin/oasdiff>.

Đối chiếu ngày 2026-12-12:

- Trang gRPC của k6: "Starting on k6 v0.49.0, k6 supports unary gRPC requests and streaming as part of the `k6/net/grpc` core module." Khớp.
- Trang remote write: "This is an experimental module." Khớp.
- Câu "khi chạy phân tán thì ngưỡng không được tính gộp giữa các runner" không tìm thấy trên README của k6-operator hay trang remote write; trang "Running distributed tests" của k6 (<https://grafana.com/docs/k6/latest/testing-guides/running-distributed-tests/>) cũng không nói về ngưỡng. Chưa tìm được nguồn cho câu này; giữ nguyên như thiết kế và kiểm lại khi đo tải phân tán.
- Trang so sánh của Pact: "if you're tied to the JVM, and especially Spring, Spring Cloud Contract might be easier for you to integrate into your tests". Khớp.
- Trang `can-i-deploy`: lệnh trả mã 0 khi có kết quả xác minh thành công với các phiên bản đang chạy ở môi trường đích, mã 1 khi không. Khớp.
- Trang `buf breaking`: bốn nhóm luật `FILE`, `PACKAGE`, `WIRE_JSON`, `WIRE`, chặt nhất là `FILE`, cũng là mặc định. Khớp.
- oasdiff: `--fail-on ERR` "exits with return code 1 when there is an error" nằm ở <https://github.com/oasdiff/oasdiff/blob/main/docs/BREAKING-CHANGES.md>; địa chỉ `Tufin/oasdiff` của thiết kế chuyển hướng (301) sang `oasdiff/oasdiff`. Khớp.
- oasdiff, đọc ngày 2026-12-26 ở tag của phiên bản đang khoá:
  - [BREAKING-CHANGES.md](https://github.com/oasdiff/oasdiff/blob/v1.46.0/docs/BREAKING-CHANGES.md): `--fail-on WARN` thoát mã 1 "when there is an error or a warning".
  - [IGNORING-CHANGES.md](https://github.com/oasdiff/oasdiff/blob/v1.46.0/docs/IGNORING-CHANGES.md): `--warn-ignore` dành cho cảnh báo, `--err-ignore` dành cho lỗi. Mỗi dòng gồm phương thức kèm đường dẫn, hoặc chữ `components` với thay đổi trong components, và mô tả thay đổi; không phân biệt hoa thường, và "may contain additional text". File là văn bản bất kỳ.
  - Mã nguồn [ignore.go](https://github.com/oasdiff/oasdiff/blob/v1.46.0/checker/ignore.go) và [api_change.go](https://github.com/oasdiff/oasdiff/blob/v1.46.0/checker/internal/model/api_change.go): so theo chuỗi con trên từng dòng, và lấy từ đầu tiên bắt đầu bằng `/` làm đường dẫn. Bốn luật cảnh báo `api-security-component-*` đi theo [component_change.go](https://github.com/oasdiff/oasdiff/blob/b2472076c1c99085d3e84afe87a712ff448150f3/checker/internal/model/component_change.go#L33-L36): dòng phải chứa câu mô tả và chữ `components`, không cần đường dẫn.
  - [EXTERNAL-REFS.md](https://github.com/oasdiff/oasdiff/blob/b2472076c1c99085d3e84afe87a712ff448150f3/docs/EXTERNAL-REFS.md) và `oasdiff breaking --help`: `--allow-external-refs=false` từ chối `$ref` tới "external URLs or files", mã thoát 123. Ngoại lệ ở [git.go](https://github.com/oasdiff/oasdiff/blob/b2472076c1c99085d3e84afe87a712ff448150f3/load/git.go#L56-L64): phía đọc từ một commit vẫn theo `$ref` tương đối tới file trong cùng commit. Phía cây làm việc thì từ chối, nên hợp đồng có `$ref` như vậy vẫn không qua được.
  - [DEPRECATION.md](https://github.com/oasdiff/oasdiff/blob/b2472076c1c99085d3e84afe87a712ff448150f3/docs/DEPRECATION.md): "After deprecating a resource, it can be removed without triggering a breaking change". Áp cho endpoint, tham số, trường của yêu cầu và trường bắt buộc của câu trả lời.
  - [STABILITY.md](https://github.com/oasdiff/oasdiff/blob/b2472076c1c99085d3e84afe87a712ff448150f3/docs/STABILITY.md): bốn mức `draft`, `alpha`, `beta`, `stable`; ngưỡng mặc định là `beta`, tức bỏ qua `draft` và `alpha`; ngưỡng `draft` so tất cả. Endpoint không ghi mức được coi là `stable`. Hạ mức của một endpoint đang được so bị báo là `api-stability-decreased`, mức `error`; nâng mức là `info` (`oasdiff checks changelog`). Trường của yêu cầu và câu trả lời có luật tương tự.
  - File ví dụ [ignore-warn-example.txt](https://github.com/oasdiff/oasdiff/blob/v1.46.0/examples/ignore-warn-example.txt) nói khác: mỗi dòng là một biểu thức chính quy, và dòng bắt đầu bằng `#` được bỏ qua. Trang này theo tài liệu và mã nguồn; lần chạy thử cho thấy dòng có `#` vẫn được so khớp.
  - File cấu hình: [CONFIG-FILES.md](https://github.com/oasdiff/oasdiff/blob/b2472076c1c99085d3e84afe87a712ff448150f3/docs/CONFIG-FILES.md) và [viper.go](https://github.com/oasdiff/oasdiff/blob/b2472076c1c99085d3e84afe87a712ff448150f3/internal/viper.go#L122-L173). Thứ tự ưu tiên là `--config`, rồi `OASDIFF_CONFIG`, rồi `.oasdiff.*` và `oasdiff.*` trong thư mục đang chạy; có một trong hai cái đầu thì không tìm file nữa. Mã nguồn không gắn cờ nào khác với biến môi trường.
  - Tài liệu liệt kê năm đuôi file (`json`, `yaml`, `yml`, `toml`, `hcl`), nhưng thư viện viper 1.21.0 mà oasdiff dùng [tìm mười hai đuôi](https://github.com/spf13/viper/blob/394040caccbdf5821fa6839386a35f0fb1b1ee9e/viper.go#L304). Vì vậy script từ chối mọi đuôi.
- Trang schema evolution của Confluent không mở được lúc đối chiếu; chưa đối chiếu lại.

Thiết kế tổng mục 7.6, cùng mục 6.2, 11.1, 12.2, 14: [design.md](../../../changes/00-overall/design.md).
