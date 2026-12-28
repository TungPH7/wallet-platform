---
title: "0020. Lược đồ sự kiện: Protobuf, Confluent Schema Registry, chế độ BACKWARD_TRANSITIVE"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 12. Lúc viết (ngày 2026-12-12), trang là đề xuất dựa trên tài liệu đã đọc, chưa có lần chạy thử nào, và phần định dạng phụ thuộc một lần thử ở đầu chặng 1; lần thử đó đã đạt ngày 2026-12-26 (mục Confirmation, điểm 1).

## Context and Problem Statement

Sự kiện Kafka là một loại hợp đồng giao tiếp: nằm trong repo, có phiên bản, sinh code cho từng ngôn ngữ, và CI kiểm tra thay đổi có phá tương thích không (thiết kế mục 6.2). Thiết kế để ngỏ ba điều: định dạng lược đồ sự kiện (mục 6.2 "để người xây chọn ở chặng 1"; mục 14), schema registry nào, Confluent hay Apicurio (mục 7.6; mục 14), và chế độ tương thích nào (mục 7.6; mục 14). [0010](0010-load-and-contract-testing-tools.md) đã chốt cách kiểm hợp đồng sự kiện: "Pact cho message, cộng chế độ tương thích của schema registry".

Chặng 1 cần (thiết kế mục 12.2): Kafka với một loại sự kiện có lược đồ (sự kiện chuyển tiền), phát từ service ví và sổ cái viết bằng Java, nghe ở service thông báo viết bằng NestJS (mục 6.1); một contract test cho sự kiện.

### Thiết kế tự mâu thuẫn về chặng của schema registry

- Mục 7.6: "Schema registry nào (Confluent hay Apicurio) và chế độ tương thích nào chọn ở chặng 1."
- Mục 12.2 (phạm vi chặng 1) không nhắc schema registry; chỉ có "Kafka với một loại sự kiện có lược đồ" và "một contract test cho sự kiện".
- Mục 14 để lại cho người xây "Schema registry và chế độ tương thích cho sự kiện", không ghi chặng.
- [0010](0010-load-and-contract-testing-tools.md) ghi registry chọn ở chặng 1, và phần Confirmation của nó chỉ đòi ở chặng 1 "trang quyết định chọn schema registry có mặt", không đòi registry chạy.
- [PRD](../../features/prd.md) để kiểm tra tương thích bằng registry ngoài tiêu chí của chặng 1 (IT-21) và ghi nó vào mục "Thiết kế chưa quyết".

Trang này chọn registry (thoả mục 7.6 và 0010). Registry chạy từ chặng nào là câu hỏi cho chủ dự án, ở cuối mục Decision Outcome.

## Decision Drivers

1. Sinh code từ lược đồ cho Java (bên phát) và TypeScript (bên nghe), về sau cho Go, Python, .NET (thiết kế mục 6.2).
2. CI bắt được thay đổi phá tương thích của lược đồ (thiết kế mục 6.2).
3. Pact kiểm được message của sự kiện ở cả bên nghe (NestJS, `pact-js`) và bên phát (Java, Pact-JVM) ([0010](0010-load-and-contract-testing-tools.md)).
4. Registry có client cho Java và cho Node, giấy phép cho phép dự án công khai này dùng, chạy được trên máy và trong cụm.
5. Ít thêm thành phần vào lát làm việc khoảng 8 GB RAM cho container (thiết kế mục 3).

## Considered Options

Định dạng lược đồ:

- Protobuf
- Avro
- JSON Schema

Schema registry:

- Confluent Schema Registry
- Apicurio Registry

Chế độ tương thích: các chế độ mà cả hai registry đều có, `BACKWARD`, `BACKWARD_TRANSITIVE`, `FORWARD`, `FORWARD_TRANSITIVE`, `FULL`, `FULL_TRANSITIVE`, `NONE`.

## Decision Outcome

Chosen option: "Protobuf", "Confluent Schema Registry", chế độ `BACKWARD_TRANSITIVE`, because Protobuf là định dạng hợp đồng mà hệ thống đã dùng cho gRPC, có `buf breaking` kiểm phá tương thích trong CI mà không cần registry chạy (yếu tố 2), và sinh code chính thức cho Java cùng nhiều ngôn ngữ khác (yếu tố 1); Confluent Schema Registry lưu lược đồ trong chính Kafka nên không thêm cơ sở dữ liệu (yếu tố 5), và client Node chính thức của Confluent đọc được cả ba định dạng (yếu tố 4); tài liệu Confluent ghi `BACKWARD_TRANSITIVE` là cách làm tốt nhất cho Protobuf.

Đây là đề xuất, chủ dự án chấp nhận hoặc bác. Ngày 2026-12-12, phần Protobuf có một điều kiện chưa kiểm: tài liệu của plugin Protobuf cho Pact liệt kê Pact-JVM, Pact-Rust và Pact-Go, không nhắc `pact-js`, nên lúc đó chưa biết bên nghe viết bằng NestJS có viết được contract test cho message Protobuf hay không (yếu tố 3). Mục Confirmation ghi lần thử ở đầu chặng 1 và kết quả của nó: đạt ngày 2026-12-26, với `pact-js` chạy bằng Vitest, chưa thử trong một dự án NestJS. Nếu lần thử không qua, phương án dự phòng là JSON Schema, và chủ dự án quyết.

Loại "Avro", vì nó không được dùng ở chỗ nào khác của hệ thống, thư viện cho Node (`avsc`) là thư viện cộng đồng, và plugin Avro cho Pact là plugin cộng đồng viết bằng Scala. Avro được thiết kế cho tiến hoá lược đồ và luật tương thích của nó rõ nhất (tài liệu Confluent), nên nó là phương án mạnh nếu bỏ điều kiện dùng chung định dạng với gRPC.

Loại "JSON Schema" làm lựa chọn chính, vì luật tương thích của nó phụ thuộc chính sách và mô hình nội dung (`additionalProperties`) ở Confluent, và Apicurio ghi bộ kiểm của mình bảo thủ, báo không tương thích cả với một số thay đổi tương thích; ngoài ra không có công cụ kiểm phá tương thích nào trong CI mà không cần registry. Nó giữ vai dự phòng vì Pact kiểm message JSON không cần plugin.

Loại "Apicurio Registry", vì phải thêm nơi lưu (PostgreSQL hoặc KafkaSQL; bản H2 trong bộ nhớ mặc định chỉ dùng cho phát triển và kiểm thử), và client Node của nó chỉ là client REST, nên bên Node vẫn dùng client Confluent qua API tương thích Confluent, với các điểm khác biệt mà tài liệu Apicurio liệt kê. Apicurio vẫn là lựa chọn nếu chủ dự án không muốn dùng phần mềm theo giấy phép Confluent Community License (giấy phép không phải mã nguồn mở theo OSI; điều khoản loại trừ là cung cấp dịch vụ trực tuyến cạnh tranh với Confluent, việc dự án này không làm).

Loại các chế độ khác: `BACKWARD` chỉ so với bản ngay trước; `FORWARD` và `FULL` đòi nâng bên phát trước hoặc cả hai chiều, trong khi luồng này nâng bên nghe trước ("upgrade all consumers before you start producing new events"); `NONE` tắt kiểm tra.

### Câu hỏi cho chủ dự án: schema registry chạy từ chặng nào

- Đề xuất mặc định: registry chạy từ chặng 1, trong lát làm việc và trong CI. Lý do: mục 7.6 và [0010](0010-load-and-contract-testing-tools.md) gắn chế độ tương thích của registry với contract test của sự kiện; serializer dùng registry ghi thêm mã lược đồ vào mỗi message (định dạng của Confluent), nên chuyển sang dùng registry về sau là đổi cả bên phát, bên nghe và dữ liệu trên topic. Cái giá: thêm một container JVM vào lát 8 GB (lượng RAM chưa đo lúc viết; kết quả ở mục Confirmation, điểm 4) và một image khoảng 605 MB nén (amd64, Docker Hub), trong khi ổ chứa dữ liệu Docker đang dưới ngưỡng của thiết kế mục 3 ([stage-record.md](../../../changes/stage-0/stage-record.md); lần đo ngày 2026-12-26 đã đạt ngưỡng). Chặng 1 xây theo đề xuất này mà không chờ chủ dự án nhận ([0027](0027-build-all-stages-before-owner-review.md)).
- Phương án khác: chặng 1 chỉ dùng Protobuf với `buf breaking` và Pact, registry chạy từ chặng 3, khi điều phối thanh toán thêm bên phát và bên nghe sự kiện. Cách này đọc mục 12.2 theo nghĩa hẹp.

### Consequences

- Good, because một định dạng hợp đồng cho gRPC (từ chặng 3) và sự kiện; `buf lint`, `buf breaking` dùng chung một cấu hình ([0010](0010-load-and-contract-testing-tools.md)).
- Good, because CI kiểm phá tương thích của sự kiện từ chặng 1 kể cả khi registry chưa chạy.
- Good, because Confluent Schema Registry mặc định lưu lược đồ trong topic `_schemas` của Kafka; không thêm cơ sở dữ liệu.
- Bad, because message Protobuf là nhị phân, đọc bằng mắt trên topic phải có lược đồ.
- Bad, because contract test Protobuf cần plugin của Pact; `pact-js` chưa được xác nhận dùng được với plugin đó (tình trạng ngày 2026-12-12; kết quả thử ở mục Confirmation, điểm 1).
- Bad, because plugin `protobuf` là một file chạy mà Pact tải từ GitHub, và repo chỉ nêu số phiên bản của nó. Số đó là mức thấp nhất: trên đĩa có bản mới hơn thì Pact dùng bản mới hơn mà không báo (chạy thử ngày 2026-12-29). CI giữ thư mục plugin trong cache, nên chỉ tải khi cache không có bản đủ mới; lần tải đó hỏng thì `check` hỏng. Pact có so SHA-256 khi tải, nhưng checksum lấy từ chính bản phát hành đó, và bản phát hành không bị khoá (`immutable: false`). Vì vậy checksum phát hiện file tải hỏng, không phát hiện file bị thay cùng checksum. Tài liệu của Pact không có chữ ký, cũng không có chỗ để dự án tự ghi checksum. Muốn ghim chặt thì phải tự tải và so trước khi chạy test; chưa làm. (Tra ngày 2026-12-29, nguồn ở mục More Information.)
- Bad, because Confluent Schema Registry không theo giấy phép mã nguồn mở OSI (máy chủ theo Confluent Community License; client, serializer và plugin Maven theo Apache 2.0). Serializer Protobuf cho Java kéo theo `kafka-protobuf-provider`, cũng theo Confluent Community License, xem dưới.
- Bad, because TypeScript không nằm trong các ngôn ngữ Google hỗ trợ cho Protobuf; bên Node dùng `@bufbuild/protobuf` của Buf.
- Đổi sau này: đổi định dạng là viết lại lược đồ, sinh lại code ở mọi bên, và tạo lại topic; trước khi có dữ liệu thật thì chi phí là công viết lại. Đổi registry giữa Confluent và Apicurio rẻ hơn: Apicurio có API tương thích Confluent (`/apis/ccompat/v7`, `/apis/ccompat/v8`), client chỉ đổi địa chỉ, nhưng mã lược đồ đã ghi trong message cũ phải được giữ khi chuyển lược đồ sang.

### Giấy phép của serializer Java

Tra ngày 2026-12-28, bản 8.4.1. Điều này bổ sung các câu "client Java, serializer theo Apache 2.0" của trang:

Mọi thư viện của Confluent trong jar của `wallet-ledger`, lấy từ danh sách file của jar đã dựng:

| Thư viện | Giấy phép | Đọc ở |
| --- | --- | --- |
| `kafka-protobuf-serializer` | Apache 2.0 | POM; `protobuf-serializer/LICENSE` |
| `kafka-schema-serializer` | Apache 2.0 | POM; `schema-serializer/LICENSE` |
| `kafka-protobuf-types` | Apache 2.0 | POM; `protobuf-types/LICENSE` |
| `kafka-schema-registry-client` | Apache 2.0 | POM; `client/LICENSE` |
| `kafka-schema-types` | Apache 2.0 | POM |
| `kafka-avro-types` | Apache 2.0 | POM |
| `common-utils` | Apache 2.0 | POM cha `common-parent`; POM của chính nó không ghi |
| `kafka-protobuf-provider`, phụ thuộc bắt buộc của serializer Protobuf | **Confluent Community License** | `protobuf-provider/LICENSE` và phần đầu mã nguồn. POM của nó liệt kê cả hai giấy phép |

Giấy phép này cho dùng và phân phối, trừ việc cung cấp dịch vụ cạnh tranh với Confluent. Nó đòi kèm một đoạn thông báo với **mỗi bản phân phối**. Theo cách hiểu của người viết, không phải lời của giấy phép: chạy trên máy và trong CI không phải là phân phối, còn đẩy image của `wallet-ledger` lên registry công khai ([0025](0025-transfer-rules-stage-1.md) điểm 18) là phân phối. Khi đẩy thì phải kèm thông báo đó. Việc này chưa làm vì chưa image nào được đẩy; Task 22 và Task 25 của [kế hoạch chặng 1](../../../changes/stage-1/plan.md) giữ yêu cầu này.

### Confirmation

Ngày 2026-12-12 chưa có kiểm tra nào trong repo; kết quả từ ngày 2026-12-26 ghi ở từng điểm. Chặng 1 kiểm:

1. Ở đầu chặng, trước khi viết service: một consumer test `pact-js` cho một message Protobuf với plugin `protobuf`, và bước xác minh bằng Pact-JVM ở bên phát, chạy được trên Windows với Git Bash và trên Linux của CI. Không qua thì dừng, ghi kết quả và báo chủ dự án; JSON Schema là phương án dự phòng. (Từ ngày 2026-12-26: agent làm task báo phiên điều phối, và phiên điều phối quyết rồi ghi lại, [0027](0027-build-all-stages-before-owner-review.md).)

   **Kết quả ngày 2026-12-26: đạt trên cả hai hệ**, nên giữ Protobuf. Kết quả này thay các câu ngày 2026-12-12 của trang nói rằng chưa có lần thử nào và `pact-js` chưa được xác nhận. Test `pact-js` 17.1.6 với plugin `protobuf` 0.8.1 sinh được file hợp đồng, và Pact-JVM 4.7.7 xác minh đạt một message do mã Java tạo, trong Git Bash trên Windows và trên Linux của CI. Khi bên phát đổi kiểu của `amount` thành chuỗi, bước xác minh hỏng và nêu `$.amount` trên cả hai hệ. Lệnh, đầu ra và liên kết lần chạy CI ở [bản ghi đơn vị 02](../../../changes/stage-1/units/02-pact-protobuf-spike.md).

   **Ngày 2026-12-28:** contract test thật thay mã thử, và mã thử đã gỡ. Nó chạy với chính service NestJS và mapper của sổ cái, và kiểm được cả message lồng (`occurred_at` kiểu `google.protobuf.Timestamp`), điều lần thử chưa kiểm ([bản ghi đơn vị 15](../../../changes/stage-1/units/15-event-contract-test.md)).
2. Lược đồ sự kiện chuyển tiền là một file `.proto` trong repo; code Java và TypeScript sinh từ nó trong bước build. (Đạt ngày 2026-12-26: `contracts/events/`, `libs/java/contracts-events`, `libs/ts/contracts-events`; [bản ghi đơn vị 03](../../../changes/stage-1/units/03-contracts.md).)
3. CI chạy `buf breaking` so với `main`; một commit thử xoá một trường mà không đánh dấu `reserved` làm CI thất bại. (Ngày 2026-12-26: `check.sh`, lệnh mà CI chạy, thoát khác 0 ở bước `buf breaking` với thay đổi đó, chạy trên máy. Với nhóm luật `FILE`, thêm `reserved` vẫn bị từ chối; cùng bản ghi.)
4. Nếu chủ dự án chọn registry chạy từ chặng 1: subject của sự kiện đặt `BACKWARD_TRANSITIVE`; đăng ký một lược đồ không tương thích bị registry từ chối; bên phát và bên nghe dùng serializer có registry. (Ngày 2026-12-28: đạt ở bên phát, `SchemaCompatibilityTest` và `RegistryRelayTest` của `services/wallet-ledger`; [bản ghi đơn vị 11](../../../changes/stage-1/units/11-schema-registry.md). Bên nghe: đạt cùng ngày, `services/notification` đọc message qua deserializer có registry, xem [0033](0033-node-kafka-client.md).)

   Bộ nhớ của registry khi nghỉ, đo cùng ngày trong lát: khoảng 263 MiB. Cả lát với `wallet-ledger`: khoảng 1,8 GiB, dưới mức khoảng 8 GB của thiết kế mục 3.

## Pros and Cons of the Options

### Protobuf

- Good, because `protoc` hỗ trợ trực tiếp C++, C#, Java, Kotlin, Objective-C, PHP, Python, Ruby; Google hỗ trợ Dart và Go qua plugin; cùng một message đọc được ở mọi ngôn ngữ được hỗ trợ.
- Good, because `buf breaking` kiểm phá tương thích của file `.proto` mà không cần registry.
- Good, because cả hai registry hỗ trợ; Confluent ghi `BACKWARD_TRANSITIVE` là cách làm tốt nhất cho Protobuf "as adding new message types is not forward compatible".
- Bad, because JavaScript và TypeScript không nằm trong danh sách của Google; dùng `@bufbuild/protobuf` 2.17.0 (Apache-2.0 và BSD-3-Clause).
- Bad, because Pact cần plugin `pact-protobuf-plugin` (thư mục plugin của Pact ghi "official"); README của plugin liệt kê Pact-JVM 4.4.x, Pact-Rust, Pact-Go, không nhắc `pact-js`.

### Avro

- Good, because Confluent ghi Avro "was developed with schema evolution in mind, and its specification clearly states the rules for backward compatibility".
- Good, because serializer Avro của Confluent cho Java theo Apache 2.0; client Node `@kafkajs/confluent-schema-registry` mô tả mình chủ yếu cho Avro.
- Bad, because không dùng ở chỗ khác của hệ thống; thư viện Node `avsc` 5.7.9 là thư viện cộng đồng.
- Bad, because plugin Avro cho Pact (`pact-avro-plugin`) được thư mục plugin của Pact ghi là "community".

### JSON Schema

- Good, because message là JSON, Pact kiểm không cần plugin; đọc được bằng mắt.
- Bad, because luật tương thích ở Confluent phụ thuộc chính sách (`LENIENT`, `STRICT`) và mô hình nội dung mở hay đóng; Apicurio ghi "Where the check cannot prove that a change is compatible, it reports it as incompatible".
- Bad, because sinh code từ JSON Schema dựa vào công cụ cộng đồng của từng ngôn ngữ (chưa tra cụ thể).

### Confluent Schema Registry

- Good, because lưu lược đồ trong topic Kafka `_schemas`; cụm Kafka cũng dùng để chọn bản chính giữa các bản registry.
- Good, because chế độ mặc định `BACKWARD`; đổi theo subject.
- Good, because client Java, serializer và `maven-plugin` theo Apache 2.0; client Node chính thức `@confluentinc/schemaregistry` 1.11.0 (MIT) hỗ trợ Avro, Protobuf, JSON Schema.
- Bad, because máy chủ theo Confluent Community License, không phải giấy phép OSI.
- Bad, because image `confluentinc/cp-schema-registry` 8.4.1 khoảng 605 MB nén (amd64).

### Apicurio Registry

- Good, because Apache 2.0; là "a schema registry and an API registry"; trang chế độ tương thích của nó có mục cho Avro, JSON Schema, Protobuf, OpenAPI và XSD; có API tương thích Confluent v7 và v8.
- Good, because image `apicurio/apicurio-registry` 3.4.0 khoảng 450 MB nén (amd64), một image cho mọi kiểu lưu.
- Bad, because bản lưu mặc định (H2 trong bộ nhớ) chỉ cho phát triển và kiểm thử; dùng thật cần PostgreSQL hoặc KafkaSQL. Hướng dẫn định cỡ của nó khuyên giới hạn bộ nhớ ít nhất `2Gi`.
- Bad, because không có luật tương thích nào được áp nếu không cấu hình; API tương thích Confluent khi không có luật chỉ kiểm `BACKWARD` lúc gọi điểm kiểm tra, còn lúc đăng ký thì không áp.
- Bad, because client Node `@apicurio/apicurio-registry-sdk` 3.4.0 là client REST sinh bằng Kiota, không có serializer cho Kafka.

## More Information

Nguồn, đọc ngày 2026-12-12:

- Confluent Platform 8.4, tiến hoá lược đồ và chế độ tương thích: <https://docs.confluent.io/platform/current/schema-registry/fundamentals/schema-evolution.html> ("The default compatibility mode is BACKWARD"; "Note that best practice for Protobuf is to use BACKWARD_TRANSITIVE, as adding new message types is not forward compatible"; "upgrade all consumers before you start producing new events"; với JSON Schema "compatibility behavior depends on both the compatibility policy (compatibilityPolicy: LENIENT or STRICT) and the content model"; câu về Avro "was developed with schema evolution in mind"). Trang này được [0010](0010-load-and-contract-testing-tools.md) ghi là không mở được lúc đối chiếu; lần này mở được.
- Confluent Platform 8.4, cấu hình Schema Registry: <https://docs.confluent.io/platform/current/schema-registry/installation/config.html> (`kafkastore.topic` mặc định `_schemas`, "The durable single partition topic that acts as the durable log for the data"; cụm Kafka ở `kafkastore.bootstrap.servers` "is used to coordinate Schema Registry instances (leader election), and store schema data").
- Giấy phép Confluent Schema Registry: README của <https://github.com/confluentinc/schema-registry> (Confluent Community License, trừ các module `client-*`, `avro-*`, serializer, serde, `maven-plugin` theo Apache 2.0); `LICENSE-ConfluentCommunity` (định nghĩa "Excluded Purpose": "making available any software-as-a-service, platform-as-a-service, infrastructure-as-a-service or other similar online service that competes with Confluent products or services that provide the Software").
- Giấy phép của từng module, đọc ngày 2026-12-28 ở thẻ `v8.4.1` của cùng kho: `protobuf-provider/LICENSE` (Confluent Community License, mục 1.2 về thông báo kèm mỗi bản), `protobuf-serializer/LICENSE` (Apache 2.0), `protobuf-types/LICENSE`, `schema-serializer/LICENSE`, `client/LICENSE` (Apache 2.0), và mục `<licenses>` trong POM trên <https://packages.confluent.io/maven/>.
- Image: <https://hub.docker.com/r/confluentinc/cp-schema-registry> (thẻ `8.4.1`, cập nhật 2026-11-24, 605 413 820 byte nén cho amd64); <https://hub.docker.com/r/apicurio/apicurio-registry> (thẻ `3.4.0`, cập nhật 2026-12-10, 450 061 552 byte nén cho amd64). Số liệu lấy từ API của Docker Hub (`/v2/repositories/<image>/tags`).
- Apicurio Registry 3.4.0, phát hành 2026-12-10, Apache-2.0: <https://github.com/Apicurio/apicurio-registry/releases/tag/3.4.0>. Tài liệu 3.4.x (đọc lại ngày 2026-12-26: bảy trang dưới đây trả 200 và năm câu trích của trang này từ tài liệu đó vẫn còn, lệnh và kết quả ở [bản ghi đơn vị 15](../../../changes/stage-0/units/15-build-first-mode.md#liên-kết-đã-sửa); chúng trả 404 ở hai lần kiểm liên kết ngày 2026-12-14 và 2026-12-21): <https://www.apicur.io/registry/docs/apicurio-registry/3.4.x/index.html>; chế độ tương thích và giới hạn với JSON Schema, Protobuf: <https://www.apicur.io/registry/docs/apicurio-registry/3.4.x/getting-started/assembly-registry-compatibility-modes.html>; luật: <https://www.apicur.io/registry/docs/apicurio-registry/3.4.x/getting-started/assembly-intro-to-registry-rules.html> (nếu không đặt luật ở mức nào thì "does not enforce that rule type"); cài bằng Docker và kiểu lưu: <https://www.apicur.io/registry/docs/apicurio-registry/3.4.x/getting-started/assembly-installing-registry-docker.html> ("The default embedded H2 configuration is suitable for development and testing only"); API tương thích Confluent: <https://www.apicur.io/registry/docs/apicurio-registry/3.4.x/getting-started/assembly-confluent-schema-registry-compatibility.html>; định cỡ: <https://www.apicur.io/registry/docs/apicurio-registry/3.4.x/getting-started/assembly-registry-sizing-guide.html> ("Set a memory limit of at least `2Gi`"); thu thập số liệu dùng: <https://www.apicur.io/registry/docs/apicurio-registry/3.4.x/getting-started/assembly-usage-telemetry.html> ("disabled by default").
- Gói npm (registry npm): `@confluentinc/schemaregistry` 1.11.0 (2026-10-07, MIT; README của <https://github.com/confluentinc/confluent-kafka-javascript> ghi "supports Avro, Protobuf and JSON Schema"); `@kafkajs/confluent-schema-registry` 4.1.0 (2026-05-29; README nói về định dạng Avro, mã nguồn có thêm phần JSON Schema và Protobuf); `@apicurio/apicurio-registry-sdk` 3.4.0 (2026-12-10, "written in Typescript using Kiota to generate the REST client"); `@bufbuild/protobuf` 2.17.0 (2026-11-05); `avsc` 5.7.9 (2025-07-13, MIT); `@pact-foundation/pact` 17.1.4 (2026-09-07); `kafkajs` 2.2.4 (bản mới nhất, phát hành 2023-02-27).
- Protobuf: <https://protobuf.dev/overview/> (danh sách ngôn ngữ của `protoc` và của Google; "The same messages can be read by code written in any supported programming language").
- Avro: bản phát hành mới nhất 1.12.2 (2026-08-23), <https://github.com/apache/avro/releases>.
- Pact: thư mục plugin <https://docs.pact.io/plugins/directory> (`pact-protobuf-plugin` "official"; `pact-avro-plugin` "community"); <https://github.com/pactflow/pact-protobuf-plugin> ("Single message tests are supported by using the V4 asynchronous message Pact format"; các bản Pact được hỗ trợ); tài liệu plugin của `pact-js`: <https://github.com/pact-foundation/pact-js/blob/master/docs/plugins.md> (có ví dụ message bất đồng bộ dùng plugin, với một plugin ví dụ, không phải plugin Protobuf).
- Checksum của plugin Pact, đọc ngày 2026-12-29: <https://github.com/pact-foundation/pact-plugins/blob/main/docs/writing-plugin-guide.md> (bộ cài so file tải về với file `.sha256` cùng tên nếu có; không nhắc chữ ký); `drivers/rust/driver/src/download.rs` cùng kho, nhánh `main` (hàm `check_sha`; chưa đối chiếu với đúng bản driver nằm trong `pact-js` đang khoá); bản phát hành `v-0.8.1` của `pact-protobuf-plugin` qua API của GitHub (mỗi file chạy có một file `.sha256`; `immutable` là `false`).
- `buf breaking`: <https://buf.build/docs/breaking/>, đối chiếu ở [0010](0010-load-and-contract-testing-tools.md).
- Thiết kế tổng mục 3, 6.1, 6.2, 7.6, 12.2, 14: [design.md](../../../changes/00-overall/design.md). PRD, mục Thiết kế chưa quyết và IT-21: [prd.md](../../features/prd.md).
