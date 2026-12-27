package dev.walletplatform.ledger.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.walletplatform.ledger.LedgerClient;
import dev.walletplatform.ledger.LedgerClient.Answer;
import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.posting.LedgerPostingService;
import dev.walletplatform.ledger.posting.TestLedger;
import dev.walletplatform.ledger.security.CallerContext;
import dev.walletplatform.support.errors.ErrorCatalog;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.Socket;
import java.net.http.HttpRequest.BodyPublishers;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/** Error answers for whatever goes wrong around the operations of the contract. */
class ProblemAnswersTest {

  private static final ErrorCatalog CATALOG = ErrorCatalog.load();
  private static final String SECRET = "secret_table";
  private static final CallerContext CALLER = new CallerContext("tenant", "caller");

  private static ConfigurableApplicationContext application;
  private static LedgerClient client;

  @BeforeAll
  static void start() {
    application =
        LedgerPostgres.shared().newDatabase().startWebApplication(ProblemAnswersTest::addFailures);
    client = new LedgerClient(application);
  }

  @AfterAll
  static void stop() {
    client.close();
    application.close();
  }

  /** Paths of this test that fail, inside a controller and before one. */
  private static void addFailures(GenericApplicationContext context) {
    LedgerClient.addCallerFilter(context);
    context.registerBean(FailingController.class);
    context.registerBean(
        "failingFilter",
        Filter.class,
        () ->
            (request, response, chain) -> {
              var path = ((HttpServletRequest) request).getRequestURI();
              if (path.equals("/filter/fails")) {
                throw new IllegalStateException(SECRET);
              }
              if (path.startsWith("/filter/status/")) {
                ((HttpServletResponse) response)
                    .sendError(
                        Integer.parseInt(path.substring("/filter/status/".length())), SECRET);
                return;
              }
              chain.doFilter(request, response);
            });
  }

  @RestController
  static class FailingController {

    @GetMapping("/controller/refuses/{code}")
    void refuse(@PathVariable LedgerErrorCode code) {
      throw new LedgerException(code);
    }

    @GetMapping("/controller/fails")
    void fail() {
      throw new IllegalStateException(SECRET);
    }

    @GetMapping("/controller/runs-out-of-stack")
    int recurse() {
      return recurse() + 1;
    }
  }

  @ParameterizedTest
  @EnumSource(LedgerErrorCode.class)
  void everyEmittedCodeIsInCatalog(LedgerErrorCode code) {
    assertProblem(get("/controller/refuses/" + code), code.name());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/controller/fails",
        "/controller/runs-out-of-stack",
        "/filter/fails",
        "/filter/status/500",
        "/filter/status/503"
      })
  void unexpectedFailureIs500AndTellsNothing(String path) {
    var answer = get(path);
    assertProblem(answer, "INTERNAL_ERROR");
    assertThat(answer.body()).doesNotContain(SECRET, "Exception", "java", "SELECT", path);
    assertThat(answer.json().propertyNames())
        .containsExactlyInAnyOrder("type", "title", "status", "detail", "code");
  }

  @ParameterizedTest
  @CsvSource({
    "400,MALFORMED_BODY",
    "401,UNAUTHENTICATED",
    "413,PAYLOAD_TOO_LARGE",
    "415,UNSUPPORTED_MEDIA_TYPE",
  })
  void statusSetBeforeTheControllerGetsItsCode(int status, String code) {
    var answer = get("/filter/status/" + status);
    assertProblem(answer, code);
    assertThat(answer.body()).doesNotContain(SECRET);
  }

  @ParameterizedTest
  @ValueSource(strings = {"/", "/v1", "/v1/transfers/1", "/v2/wallets/me", "/error"})
  void unknownPathIs404_IT06(String path) {
    assertInBothLanguages("GET", path, "NOT_FOUND");
  }

  @ParameterizedTest
  @CsvSource({
    "GET,/v1/transfers,POST",
    "PUT,/v1/transfers,POST",
    "DELETE,/v1/wallets/me,GET",
    "POST,/v1/wallets/me,GET",
    "POST,/actuator/health/liveness,GET",
    "POST,/actuator/health/readiness,GET",
  })
  void otherMethodIs405_IT06(String method, String path, String allowed) {
    assertThat(assertInBothLanguages(method, path, "METHOD_NOT_ALLOWED").header("Allow"))
        .contains(allowed);
  }

  /** Spring would read a form before it looks for a method that takes one. */
  @Test
  void otherMethodWithABrokenFormIs405() {
    assertProblem(
        client.send(
            "PUT",
            "/v1/transfers",
            null,
            BodyPublishers.ofString("amount=%zz"),
            "Content-Type",
            "application/x-www-form-urlencoded"),
        "METHOD_NOT_ALLOWED");
  }

  /** Any other mistake of the client: RFC 9110 lets a client treat each of them as a 400. */
  @ParameterizedTest
  @ValueSource(ints = {406, 417, 418, 431, 499})
  void clientErrorWithoutACodeOfItsOwnIs400(int status) {
    assertProblem(get("/filter/status/" + status), "MALFORMED_BODY");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "text/plain",
        "application/xml",
        "application/x-www-form-urlencoded",
        "application/problem+json",
        // Without a boundary, and of a kind that is no form at all.
        "multipart/form-data",
        "multipart/form-data; boundary=x",
        "multipart/mixed",
        "nonsense",
        "none"
      })
  void otherMediaTypeIs415(String type) {
    var answer =
        client.transfer(
            new CallerContext("tenant", "caller"),
            "K",
            type.equals("none") ? null : type,
            BodyPublishers.ofString("{}"));
    assertProblem(answer, "UNSUPPORTED_MEDIA_TYPE");
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void largeBodyIs413(boolean lengthIsKnown) {
    var body = LedgerClient.transferBody("0000000002", 1, "x".repeat(16 * 1024));
    var publisher =
        lengthIsKnown
            ? BodyPublishers.ofString(body)
            : BodyPublishers.fromPublisher(BodyPublishers.ofString(body));
    assertProblem(
        client.transfer(new CallerContext("tenant", "caller"), "K", "application/json", publisher),
        "PAYLOAD_TOO_LARGE");
  }

  /** A client must not get an error for a transfer that was written. */
  @ParameterizedTest
  @ValueSource(strings = {"application/xml", "text/html", "nonsense", "application/problem+json"})
  void acceptHeaderIsIgnored(String accept) {
    var ledger =
        new TestLedger(
            application.getBean(LedgerPostingService.class), application.getBean(JdbcClient.class));
    var sender = ledger.openWallet(100);
    var recipient = ledger.openWallet(0);
    var body = LedgerClient.transferBody(recipient.number(), 100, null);
    var caller = LedgerClient.caller(ledger, sender);

    assertThat(client.transfer(caller, "K", body, "Accept", accept).status()).isEqualTo(201);
    assertProblem(client.transfer(caller, "K2", body, "Accept", accept), "INSUFFICIENT_FUNDS");
    assertProblem(
        client.send("GET", "/controller/fails", CALLER, BodyPublishers.noBody(), "Accept", accept),
        "INTERNAL_ERROR");
  }

  @Test
  void errorOutsideAControllerIsLocalisedToo_IT06() {
    var english =
        client.send(
            "GET", "/filter/fails", CALLER, BodyPublishers.noBody(), "Accept-Language", "en");
    assertThat(english.json().get("title").stringValue())
        .isEqualTo(CATALOG.message("INTERNAL_ERROR", Locale.ENGLISH));
    assertThat(get("/filter/fails").json().get("title").stringValue())
        .isEqualTo(CATALOG.message("INTERNAL_ERROR", Locale.of("vi")));
  }

  static Stream<Arguments> requestsThatTomcatRefuses() {
    return Stream.of(
        Arguments.of("MALFORMED_BODY", "GET /v1/%zz HTTP/1.1", ""),
        Arguments.of("MALFORMED_BODY", "GET /v1%2Fwallets HTTP/1.1", ""),
        Arguments.of("MALFORMED_BODY", "GET /v1/%00 HTTP/1.1", ""),
        Arguments.of("MALFORMED_BODY", "GET /v1 HTTP/1.1", "Long: " + "x".repeat(20_000)),
        Arguments.of("MALFORMED_BODY", "POST /v1/transfers HTTP/1.1", "Content-Length: many"),
        Arguments.of("MALFORMED_BODY", "POST /v1/transfers HTTP/1.1", "Expect: nonsense"),
        Arguments.of("MALFORMED_BODY", "POST /v1/transfers HTTP/1.1", "Transfer-Encoding: odd"),
        Arguments.of("MALFORMED_BODY", "GET /v1 HTTP/7.7", ""),
        Arguments.of("METHOD_NOT_ALLOWED", "TRACE /v1/transfers HTTP/1.1", ""));
  }

  /** These never reach Spring: the web server answers them itself, in the same form. */
  @ParameterizedTest
  @MethodSource("requestsThatTomcatRefuses")
  void requestThatTomcatRefusesIsAProblemToo_IT06(String code, String requestLine, String header)
      throws IOException {
    for (var language : new String[] {"vi", "en"}) {
      var answer =
          raw(
              requestLine
                  + "\r\nHost: localhost\r\nConnection: close\r\nAccept-Language: "
                  + language
                  + "\r\n"
                  + (header.isEmpty() ? "" : header + "\r\n")
                  + "\r\n");
      assertThat(answer)
          .startsWith("HTTP/1.1 " + CATALOG.status(code))
          .containsIgnoringCase("content-type: application/problem+json")
          .doesNotContainIgnoringCase("tomcat", "exception", "java", "<html");
      var body =
          new JsonMapper()
              .readTree(answer.substring(answer.indexOf('{'), answer.lastIndexOf('}') + 1));
      var message = CATALOG.message(code, Locale.of(language));
      assertThat(body.propertyNames())
          .containsExactlyInAnyOrder("type", "title", "status", "detail", "code");
      assertThat(body.get("type").stringValue()).isEqualTo("about:blank");
      assertThat(body.get("status").intValue()).isEqualTo(CATALOG.status(code));
      assertThat(body.get("code").stringValue()).isEqualTo(code);
      assertThat(body.get("title").stringValue()).isEqualTo(message);
      assertThat(body.get("detail").stringValue()).isEqualTo(message);
    }
  }

  /** Tomcat stops at the first line and never reads which language the client wants. */
  @Test
  void brokenRequestLineIsAnsweredInVietnamese() throws IOException {
    assertThat(raw("GET /v1/{wallets} HTTP/1.1\r\nHost: localhost\r\nAccept-Language: en\r\n\r\n"))
        .startsWith("HTTP/1.1 400")
        .containsIgnoringCase("content-type: application/problem+json")
        .contains(CATALOG.message("MALFORMED_BODY", Locale.of("vi")))
        .doesNotContainIgnoringCase("tomcat", "exception", "java", "<html");
  }

  /** Sends bytes that no HTTP client would send. */
  private static String raw(String request) throws IOException {
    var port = application.getEnvironment().getRequiredProperty("local.server.port", int.class);
    try (var socket = new Socket("localhost", port)) {
      socket.setSoTimeout(60_000);
      socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
      return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  /** With a caller: the operations of this test need one, like every other operation. */
  private static Answer get(String path) {
    return client.send("GET", path, CALLER, BodyPublishers.noBody());
  }

  private static void assertProblem(Answer answer, String code) {
    assertThat(answer.code()).as(answer.toString()).isEqualTo(code);
    assertThat(answer.status()).isEqualTo(CATALOG.status(code));
    assertThat(answer.json().get("status").intValue()).isEqualTo(CATALOG.status(code));
    assertThat(answer.json().get("type").stringValue()).isEqualTo("about:blank");
    assertThat(answer.header("Content-Type")).isEqualTo("application/problem+json");
  }

  /** Vietnamese is the default. Gives the English answer. */
  private static Answer assertInBothLanguages(String method, String path, String code) {
    var vietnamese = client.send(method, path, null, BodyPublishers.noBody());
    var english = client.send(method, path, null, BodyPublishers.noBody(), "Accept-Language", "en");
    assertProblem(vietnamese, code);
    assertProblem(english, code);
    for (var field : new String[] {"title", "detail"}) {
      assertThat(vietnamese.json().get(field).stringValue())
          .isEqualTo(CATALOG.message(code, Locale.of("vi")));
      assertThat(english.json().get(field).stringValue())
          .isEqualTo(CATALOG.message(code, Locale.ENGLISH));
    }
    return english;
  }
}
