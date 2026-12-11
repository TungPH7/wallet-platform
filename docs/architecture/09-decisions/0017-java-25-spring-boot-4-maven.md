---
title: "0017. Java 25, Spring Boot 4.2.0 và Maven cho các service Java"
status: proposed
date: 2026-12-12
decision-makers: chủ dự án
---

Trang theo mẫu MADR 4.0.0. Trạng thái `proposed`: chủ dự án chấp nhận hoặc bác khi review đơn vị 07.

## Context and Problem Statement

Từ chặng 1, các service Java của nền tảng (sổ cái, điều phối thanh toán, cho vay và các service khác) dùng chung một bộ quy ước build: phiên bản Java, phiên bản Spring Boot, công cụ build, định dạng mã. Nếu mỗi service tự chọn, các service sẽ lệch nhau và mỗi lần nâng cấp phải sửa từng nơi. Cần chọn phiên bản Java, phiên bản Spring Boot và công cụ build, rồi ghi chúng vào một POM cha mà mọi service kế thừa.

Task 7 của chặng 0 tạo POM cha `dev.walletplatform:platform-parent:0.1.0-SNAPSHOT` trong `libs/java/platform-parent/pom.xml` và module tạm `build-smoke` để kiểm nó. `build-smoke` bị xoá khi service Java đầu tiên vào repo.

## Decision Drivers

- Bản Java được hỗ trợ dài hạn (LTS), để không phải nâng Java giữa chừng các chặng.
- Spring Boot hỗ trợ chính thức bản Java đó.
- Công cụ build nối được vào Nx và chạy được trên Windows với Git Bash và trên Linux (năm tiêu chí ở [0009](0009-monorepo-tooling-nx.md)).
- Phiên bản được ghim đúng số và kiểm được bằng máy, không dựa vào việc người dùng nhớ.

## Considered Options

- Java 25 (Corretto), Spring Boot 4.2.0, Maven 3.9
- Java 25 (Corretto), Spring Boot 4.2.0, Gradle
- Java 21 (Corretto), Spring Boot 4.2.0, Maven 3.9
- Java 27 (Corretto), Spring Boot 4.2.0, Maven 3.9

## Decision Outcome

Chọn "Java 25 (Corretto), Spring Boot 4.2.0, Maven 3.9", vì Java 25 là bản LTS mới nhất của Corretto, Spring Boot 4.2.0 chạy được từ Java 17 đến Java 27, và Maven với plugin `@nx/maven` đạt cả năm tiêu chí của Task 7 trên Windows và Linux.

Bác "Gradle", vì thứ tự thử đã định là Maven trước, Gradle chỉ khi Maven không đạt; Maven đã đạt nên Gradle không được thử. Không có kết quả nào cho thấy Gradle kém hơn; chỉ là không có lý do để đổi.

Bác "Java 21", vì vẫn là LTS nhưng cũ hơn một đời và hết hỗ trợ sớm hơn Java 25 hai năm.

Bác "Java 27", vì đây là bản tính năng, không LTS: Corretto 27 hết hỗ trợ ngày 2027-04-30, giữa các chặng của dự án.

POM cha làm những việc sau; mọi service Java kế thừa nó:

- Kế thừa `org.springframework.boot:spring-boot-starter-parent:4.2.0`, nên phiên bản thư viện và plugin Maven (JUnit, AssertJ, Surefire, Compiler, Enforcer) lấy từ quản lý phụ thuộc của Spring Boot; POM của service không ghi số phiên bản riêng.
- Đặt `java.version` là `25`; POM cha của Spring Boot dùng nó cho `maven.compiler.release`.
- Bật `maven-enforcer-plugin` (bản 3.6.3 do Spring Boot quản lý) với hai luật: Java từ 25 (`[25,)`) và Maven từ 3.9 (`[3.9,)`). Build trên máy sai phiên bản dừng ngay ở pha `validate`.
- Khai `spotless-maven-plugin` 3.12.0 với google-java-format 2.0.0. `mvn spotless:check` là một bước của `scripts/check.sh`; `mvn spotless:apply` sửa định dạng.

`pom.xml` gốc gom mọi module và cũng kế thừa POM cha, để lệnh gọi plugin bằng tiền tố từ gốc (`mvn spotless:check`) tìm được plugin, với số phiên bản chỉ ghi một chỗ.

### Consequences

- Good, because một chỗ duy nhất (POM cha) quyết định phiên bản Java, Spring Boot, plugin và định dạng mã cho mọi service.
- Good, because sai phiên bản Java hay Maven bị chặn bằng máy, không chờ lỗi khó hiểu lúc biên dịch.
- Good, because Java 25 được Corretto hỗ trợ tới 2032-10-31, dài hơn mọi chặng của dự án.
- Bad, because nâng Spring Boot là nâng cho mọi service cùng lúc; service nào cần bản khác phải tách khỏi POM cha.
- Bad, because spotless-lib gọi một hàm của `sun.misc.Unsafe` mà Java 25 đã đánh dấu sẽ xoá. Hiện chỉ in cảnh báo; một bản Java sau có thể làm bước định dạng hỏng cho tới khi Spotless sửa.
- Neutral, because google-java-format 2.0.0 sửa nhiều mã hơn các bản trước và mặc định làm vài thay đổi không chỉ là khoảng trắng; repo bắt đầu ở 2.0.0 nên không có mã cũ cần định dạng lại.

### Confirmation

- `mise exec -- mvn -q verify` qua, 1 test (`BuildInfoTest`); log có `RequireJavaVersion passed` và `RequireMavenVersion passed` cho từng module.
- Test `BuildInfoTest` kiểm cả hai phía: `BuildInfo.requiredJavaFeatureVersion()` là 25, và JVM đang chạy test là Java 25.
- `mise exec -- mvn -q spotless:check` hỏng khi `BuildInfo.java` có một dòng thụt lề sai, chỉ báo đúng file đó; sau `spotless:apply` thì qua.
- Năm tiêu chí Nx với Maven: bảng ở mục Confirmation của [0009](0009-monorepo-tooling-nx.md).

Bằng chứng đầy đủ nằm trong bản ghi đơn vị `changes/stage-0/units/07-java-nx-trial.md`.

## Pros and Cons of the Options

### Java 25 (Corretto), Spring Boot 4.2.0, Maven 3.9

- Good, because Java 25 là LTS, Spring Boot 4.2.0 hỗ trợ nó.
- Good, because Spring Boot 4.2.0 đòi Maven từ 3.6.3; repo đã ghim Maven 3.9.16 từ Task 2.
- Good, because `@nx/maven` đạt năm tiêu chí.
- Bad, because `@nx/maven` còn thử nghiệm và cần `MAVEN_HOME` trên Windows (xem 0009).

### Java 25 (Corretto), Spring Boot 4.2.0, Gradle

- Good, because `@nx/gradle` không bị Nx ghi là thử nghiệm.
- Good, because Spring Boot 4.2.0 hỗ trợ Gradle 8.14 trở lên và 9.x.
- Bad, because phải thêm và ghim thêm một công cụ (Gradle wrapper hoặc Gradle qua mise); chưa được chạy thử trên Windows với Git Bash.

### Java 21 (Corretto), Spring Boot 4.2.0, Maven 3.9

- Good, because LTS, có nhiều tài liệu và thư viện đã kiểm với nó.
- Bad, because Corretto 21 hết hỗ trợ ngày 2030-10-31, trước Corretto 25 hai năm.
- Bad, because không có các tính năng ngôn ngữ từ Java 22 đến 25.

### Java 27 (Corretto), Spring Boot 4.2.0, Maven 3.9

- Good, because mới nhất, và Spring Boot 4.2.0 vẫn hỗ trợ.
- Bad, because không LTS, hết hỗ trợ ngày 2027-04-30; phải nâng Java giữa các chặng.

## More Information

Nguồn, đọc ngày 2026-12-12:

- Mẫu MADR 4.0.0: <https://adr.github.io/madr/>.
- Spring Boot 4.2.0, yêu cầu hệ thống: <https://docs.spring.io/spring-boot/system-requirements.html>. "Spring Boot 4.2.0 requires at least Java 17 and is compatible with versions up to and including Java 27."; Maven "3.6.3 or later"; Gradle "8.x (8.14 or later) and 9.x".
- `spring-boot-starter-parent` 4.2.0 trên Maven Central, bản phát hành mới nhất (`<release>` trong <https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml>); `java.version` mặc định 17 và `maven.compiler.release` lấy từ nó.
- Goal `enforcer:enforce` gắn mặc định vào pha `validate`: <https://maven.apache.org/enforcer/maven-enforcer-plugin/enforce-mojo.html>.
- Phiên bản do Spring Boot 4.2.0 quản lý, đọc trong `spring-boot-dependencies-4.2.0.pom` (<https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-dependencies/4.2.0/spring-boot-dependencies-4.2.0.pom>): `maven-enforcer-plugin` 3.6.3, `junit-jupiter` 6.1.3, `assertj` 3.27.7, `maven-surefire-plugin` 3.6.1, `maven-compiler-plugin` 3.16.0.
- Corretto 25 là LTS, hết hỗ trợ 2032-10-31; Corretto 21 LTS hết 2030-10-31; Corretto 26 và 27 không LTS, hết 2026-10-31 và 2027-04-30: <https://endoflife.date/amazon-corretto>. Trang của AWS về Corretto 25: <https://docs.aws.amazon.com/corretto/latest/corretto-25-ug/what-is-corretto-25.html> ("Corretto comes with long-term support"). Bản cài trên máy và trong CI là `corretto-25.0.5.1.2`, ghim trong `mise.toml` và `mise.lock`.
- `spotless-maven-plugin` 3.12.0, bản mới nhất trên Maven Central (`<release>` trong <https://repo1.maven.org/maven2/com/diffplug/spotless/spotless-maven-plugin/maven-metadata.xml>); ghi chú phát hành: <https://github.com/diffplug/spotless/blob/main/plugin-maven/CHANGES.md> (3.12.0 ngày 2026-11-21; 3.11.0 đổi google-java-format mặc định lên 2.0.0). README của plugin: "Spotless requires Maven to be running on JRE 17+" và cấu hình `<googleJavaFormat><version>`: <https://github.com/diffplug/spotless/tree/main/plugin-maven>.
- google-java-format 2.0.0, bản mới nhất trên Maven Central (`<release>` trong <https://repo1.maven.org/maven2/com/google/googlejavaformat/google-java-format/maven-metadata.xml>). README: JDK chạy nó phải mới bằng hoặc hơn bản Java của mã được định dạng, tối thiểu Java 21: <https://github.com/google/google-java-format/blob/v2.0.0/README.md>. Ghi chú phát hành 2.0.0 ("2.0.0 reformats more existing code than a typical release", cờ `--cleanup` bật mặc định): <https://github.com/google/google-java-format/releases>. Chạy được trên Corretto 25.0.5.1.2 ở Step 4 của Task 7.
- Cảnh báo `sun.misc.Unsafe::staticFieldBase has been called by com.diffplug.spotless.java.ModuleHelper` in ra khi chạy Spotless 3.12.0 trên Java 25 (log của Step 4).
- Yêu cầu của `@nx/maven`: Java từ 17, Maven từ 3.6.0: <https://nx.dev/docs/technologies/java/maven/introduction>.
