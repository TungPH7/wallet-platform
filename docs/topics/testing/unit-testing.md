---
title: "Unit test"
type: topic
group: testing
also_in: []
tier: deep
level: core
stage: 1
build_status: in-progress
learn_status: not-started
last_reviewed: null
source_item: "Unit Tests"
---

## Câu hỏi tự kiểm

1. Luật nào của sổ cái kiểm được bằng unit test, luật nào phải có PostgreSQL? Vì sao?
2. Kiểm luật trong constructor của record đổi điều gì cho nơi dùng nó?
3. Vì sao giới hạn cần hai phép kiểm, ở đúng giới hạn và ngay sau nó?
4. "Dòng của hai tenant bị từ chối" nghe như một luật đơn giản. Vì sao nó không phải unit test ở đây?
5. Độ phủ 100% nói gì, và không nói gì, về một bộ test?

## Unit test ở dự án này

Unit test chạy một phần nhỏ của mã mà không cần thứ gì bên ngoài tiến trình. Nó nhanh, và khi hỏng thì chỉ ngay vào luật bị vi phạm.

| Thứ | Ở đâu |
| --- | --- |
| Luật của một yêu cầu ghi sổ | [PostingRequestTest](../../../services/wallet-ledger/src/test/java/dev/walletplatform/ledger/posting/PostingRequestTest.java) |
| Đọc YAML, file tenant | [YamlNodeTest](../../../libs/java/platform-support/src/test/java/dev/walletplatform/support/yaml/YamlNodeTest.java), [TenantDirectoryTest](../../../libs/java/platform-support/src/test/java/dev/walletplatform/support/tenants/TenantDirectoryTest.java) |

Java dùng JUnit và AssertJ, có sẵn trong `spring-boot-starter-test`.

## Chia luật giữa hai loại test

Câu hỏi để chia: luật này cần biết điều gì?

| Cần biết | Ví dụ | Loại test |
| --- | --- | --- |
| Chỉ nội dung của yêu cầu | Tổng nợ bằng tổng có, số tiền từ 1 tới giới hạn, ít nhất hai dòng, `note` tối đa 140 ký tự | Unit test |
| Dữ liệu đang có | Ví đủ tiền, tài khoản thuộc tenant, khoá đã dùng | [Integration test](integration-testing.md) |

Một dòng của lệnh chỉ có mã tài khoản. Tài khoản đó thuộc tenant nào thì chỉ cơ sở dữ liệu biết, nên `rejectsLinesAcrossTenants` là integration test.

Service không có unit test với cơ sở dữ liệu giả. Điều đáng kiểm ở nó là khoá, giao dịch và quyền; bản giả trả lời đúng những gì người viết test nghĩ, nên không chứng minh được gì.

## Luật nằm trong constructor

[PostingLine](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/posting/PostingLine.java) và [PostingRequest](../../../services/wallet-ledger/src/main/java/dev/walletplatform/ledger/posting/PostingRequest.java) kiểm luật ngay khi được tạo. Hệ quả:

- Không có yêu cầu sai nào tồn tại, nên service không phải kiểm lại.
- Test chỉ cần tạo đối tượng, không cần service hay cơ sở dữ liệu.
- "Không ghi gì" là hiển nhiên: chưa có gì để đưa cho service.

## Chọn giá trị để thử

- **Hai bên của giới hạn**: `9007199254740991` được nhận, `9007199254740992` bị từ chối. Chỉ thử một số rất lớn thì không bắt được lỗi lệch một.
- **Chỗ kiểu số bị tràn**: 1.025 dòng ở mức cao nhất vượt 64 bit. Phép cộng thường sẽ quay vòng thành số khác mà không báo; `Math.addExact` ném lỗi.
- **Chỗ hai bên đếm khác nhau**: PostgreSQL đếm ký tự, còn `String.length()` của Java đếm một emoji là hai. Test `note` dùng cả `a`, `ệ` và một emoji.

Một luật với nhiều giá trị thì dùng `@ParameterizedTest`. JUnit tạo một đối tượng mới của lớp test cho mỗi phương thức, nên trường không `static` không mang dữ liệu từ test này sang test khác.

## Kiểm chính test

Độ phủ cho biết dòng nào chưa được chạy, không cho biết test có kiểm kết quả hay không. Muốn biết điều sau thì phá mã: đổi `>` thành `>=`, bỏ một điều kiện, rồi xem test nào hỏng. Kết quả cho phần ghi sổ ở [bản ghi đơn vị 07](../../../changes/stage-1/units/07-ledger-posting.md). Cổng độ phủ: [0028](../../architecture/09-decisions/0028-test-coverage-gate.md).

## Nguồn

Tài liệu JUnit 6, đọc ngày 2026-12-26:

- Vòng đời của đối tượng test: <https://docs.junit.org/6.1.3/writing-tests/test-instance-lifecycle.html>.
- Test có tham số: <https://docs.junit.org/6.1.3/writing-tests/parameterized-classes-and-tests.html>.
