package dev.walletplatform.gateway;

import static dev.walletplatform.gateway.RunningGateway.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import dev.walletplatform.support.tenants.TenantDirectory;
import dev.walletplatform.testsupport.FakeIssuer;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import reactor.netty.http.client.HttpClient;

/** What goes wrong around a call, with an issuer of the test instead of Keycloak. */
class BackendCallTest {

  private static final String SECRET = "secret-of-the-program";
  private static final String WALLET = "/v1/wallets/me";
  private static final Duration LIMIT = Duration.ofSeconds(1);

  private static FakeIssuer issuer;
  private static TestBackend ledger;
  private static TestBackend notification;
  private static RunningGateway gateway;
  private static String host;
  private static String hostOfOther;

  private CountDownLatch end = new CountDownLatch(1);

  @RestController
  static class FailingController {

    @GetMapping("/test/refuses/{code}")
    void refuse(@PathVariable GatewayErrorCode code) {
      throw new GatewayException(code);
    }

    @GetMapping("/test/fails")
    void fail() {
      throw new IllegalStateException(SECRET);
    }
  }

  @BeforeAll
  static void start() {
    issuer = new FakeIssuer();
    ledger = new TestBackend("ledger");
    notification = new TestBackend("notification");
    gateway =
        new RunningGateway(
            issuer.tenantsFile,
            ledger,
            notification,
            FailingController.class,
            "--walletplatform.gateway.backend-timeout=" + LIMIT.toMillis() + "ms",
            "--walletplatform.identity.fetch-timeout=3s");
    var tenants = TenantDirectory.load(issuer.tenantsFile);
    host = tenants.byIssuer(issuer.first.issuer()).orElseThrow().host();
    hostOfOther = tenants.byIssuer(issuer.second.issuer()).orElseThrow().host();
    // Loads classes and the keys, which is not what the limits below are about.
    wallet();
  }

  @AfterAll
  static void stop() {
    gateway.close();
    ledger.close();
    notification.close();
    issuer.close();
  }

  @AfterEach
  void forget() {
    end.countDown();
    ledger.reset();
    issuer.handler = null;
  }

  private static RunningGateway.Answer wallet() {
    return gateway.get(host, WALLET, bearer(issuer.token(issuer.first)));
  }

  @ParameterizedTest
  @EnumSource(GatewayErrorCode.class)
  void everyEmittedCodeIsInCatalog(GatewayErrorCode code) {
    gateway
        .get(host, "/test/refuses/" + code, bearer(issuer.token(issuer.first)))
        .isProblem(code.name());
  }

  @Test
  void unexpectedFailureIs500AndTellsNothing() {
    var answer =
        gateway
            .get(host, "/test/fails", bearer(issuer.token(issuer.first)))
            .isProblem("INTERNAL_ERROR");
    assertThat(answer.body()).doesNotContain(SECRET, "Exception", "java");
  }

  /** The time limit holds until the last byte: nothing of the unfinished answer is passed on. */
  @Test
  void backendThatSendsOnlyHeadersIs504() {
    ledger.reset();
    ledger.handler =
        exchange -> {
          exchange.getResponseHeaders().set("X-Test", "unfinished");
          exchange.sendResponseHeaders(200, 10);
          exchange.getResponseBody().flush();
          end.await();
        };
    var answer = wallet().isProblem("UPSTREAM_TIMEOUT");
    assertThat(answer.headers("X-Test")).isEmpty();
    assertThat(answer.time()).isLessThan(LIMIT.multipliedBy(2));
  }

  /** The status is out already, so the connection ends and the client sees a broken answer. */
  @Test
  void backendThatStopsInTheMiddleIsCutOff() {
    ledger.handler =
        exchange -> {
          exchange.sendResponseHeaders(200, 0);
          exchange.getResponseBody().write('x');
          exchange.getResponseBody().flush();
          end.await();
        };
    var start = System.nanoTime();
    assertThatThrownBy(BackendCallTest::wallet).isInstanceOf(UncheckedIOException.class);
    assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(LIMIT.multipliedBy(2));
  }

  /** Decision 0025, point 12. The request was sent, so the service may have done the work. */
  @ParameterizedTest
  @ValueSource(strings = {"GET", "POST"})
  void callThatBreaksOffIs503AndNotRepeated(String method) {
    assertThat(wallet().status()).isEqualTo(200);
    ledger.reset();
    ledger.handler = exchange -> {};
    gateway
        .send(
            method,
            host,
            "/v1/transfers",
            method.equals("POST") ? "{}" : null,
            bearer(issuer.token(issuer.first)))
        .isProblem("UPSTREAM_UNAVAILABLE");
    assertThat(ledger.calls).hasSize(1);
  }

  /** Few threads serve every request, so none of them may wait for Keycloak. */
  @Test
  void hangingKeysOfOneTenantDoNotSlowTheOthers() throws Exception {
    issuer.handler = exchange -> end.await();
    var token = bearer(issuer.token(issuer.second));
    try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
      var waiting = new ArrayList<Future<RunningGateway.Answer>>();
      for (var i = 0; i < 100; i++) {
        waiting.add(threads.submit(() -> gateway.get(hostOfOther, WALLET, token)));
      }
      await().until(() -> issuer.calls.contains(issuer.second.keysPath()));
      for (var i = 0; i < 20; i++) {
        var answer = wallet();
        assertThat(answer.status()).isEqualTo(200);
        assertThat(answer.time()).isLessThan(LIMIT);
        assertThat(gateway.get("localhost", "/actuator/health/liveness").time()).isLessThan(LIMIT);
      }
      assertThat(waiting).noneMatch(Future::isDone);
      for (var request : waiting) {
        request.get().isProblem("DEPENDENCY_TIMEOUT");
      }
    }
    assertThat(issuer.calls).containsOnlyOnce(issuer.second.keysPath());
  }

  /** RFC 9112 section 3.2: a request has exactly one Host. */
  @Test
  void moreThanOneHostIs400() {
    var token = "Authorization: Bearer " + issuer.token(issuer.first);
    var answer =
        gateway.raw(
            "GET " + WALLET + " HTTP/1.1",
            "Host: " + host,
            "Host: " + hostOfOther,
            token,
            "Connection: close");
    assertThat(answer).startsWith("HTTP/1.1 400").contains("\"code\":\"MALFORMED_BODY\"");
    assertThat(ledger.calls).isEmpty();
  }

  /** The web server refuses these before any code of the gateway runs, so there is no code. */
  @ParameterizedTest
  @CsvSource({
    "414, /v1/wallets/LONG, X: y",
    "431, /v1/wallets/me, X: LONG",
    "400, /v1/wallets/%zz, X: y",
    "400, /v1/wallets/me, Host: HOST:x",
    "400, /v1/wallets/me, Transfer-Encoding: chunked",
  })
  void requestThatTheWebServerRefusesHasNoBody(int status, String path, String line) {
    ledger.reset();
    var tooLong = "y".repeat(20_000);
    var special = line.replace("LONG", tooLong).replace("HOST", host);
    var answer =
        gateway.raw(
            "POST " + path.replace("LONG", tooLong) + " HTTP/1.1",
            special.startsWith("Host") ? "X: y" : "Host: " + host,
            special,
            "Authorization: Bearer " + issuer.token(issuer.first),
            "Content-Length: 0",
            "Connection: close");
    assertThat(answer).startsWith("HTTP/1.1 " + status).endsWith("\r\n\r\n");
    assertThat(ledger.calls).isEmpty();
  }

  /** No service speaks WebSocket. Such a request is one like any other. */
  @ParameterizedTest
  @ValueSource(strings = {"X: y", "Origin: http://other.test"})
  void webSocketIsNotSpoken(String line) {
    ledger.reset();
    var answer =
        gateway.raw(
            "GET " + WALLET + " HTTP/1.1",
            "Host: " + host,
            "Authorization: Bearer " + issuer.token(issuer.first),
            "Connection: close, Upgrade",
            "Upgrade: websocket",
            "Sec-WebSocket-Version: 13",
            "Sec-WebSocket-Key: " + Base64.getEncoder().encodeToString(new byte[16]),
            line);
    assertThat(answer).startsWith("HTTP/1.1 200").endsWith("ledger");
    assertThat(ledger.calls).hasSize(1);
  }

  /** The case where the client would try again needs a connection that breaks before it is used. */
  @Test
  void clientOfTheServicesNeverRepeatsACall() {
    assertThat(HttpClient.create().configuration().isRetryDisabled()).isFalse();
    var customizer =
        new BackendConfiguration().backendClient(new BackendProperties(Duration.ofSeconds(1)));
    assertThat(customizer.customize(HttpClient.create()).configuration().isRetryDisabled())
        .isTrue();
  }

  @Test
  void answerWithTooLongHeadersIs503() throws IOException {
    var answer = walletAnsweredWith("HTTP/1.1 200 OK\r\nX: " + "y".repeat(20_000) + "\r\n\r\n");
    answer.isProblem("UPSTREAM_UNAVAILABLE");
  }

  /** Netty reports these with an IllegalArgumentException, as any mistake in a program may. */
  @ParameterizedTest
  @ValueSource(
      strings = {"garbage\r\n\r\n", "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\nzz\r\n"})
  void answerThatIsNotHttpIs500(String bytes) throws IOException {
    walletAnsweredWith(bytes).isProblem("INTERNAL_ERROR");
  }

  /** Asks a gateway whose ledger answers every connection with these bytes. */
  private static RunningGateway.Answer walletAnsweredWith(String bytes) throws IOException {
    var reached = new AtomicBoolean();
    // Closed in reverse order: the socket first, which ends an accept that nobody answers.
    try (var threads = Executors.newVirtualThreadPerTaskExecutor();
        var server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
      threads.submit(() -> {
        try (var socket = server.accept()) {
          // The whole request first: closing with unread bytes would reset the connection.
          var in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
          while (!in.readLine().isEmpty()) {}
          reached.set(true);
          socket.getOutputStream().write(bytes.getBytes(StandardCharsets.US_ASCII));
          socket.shutdownOutput();
          in.read();
        }
        return null;
      });
      try (var other =
          new RunningGateway(
              issuer.tenantsFile,
              "http://localhost:" + server.getLocalPort(),
              notification.address(),
              null)) {
        var answer = other.get(host, WALLET, bearer(issuer.token(issuer.first)));
        // Without a connection the gateway answers 503 too, but for another reason.
        assertThat(reached).as("the backend got the request").isTrue();
        return answer;
      }
    }
  }

  /** Spring Security refuses these before it looks for a rule. */
  @ParameterizedTest
  @ValueSource(strings = {"/v1/wallets;x=1/me", "/v1//wallets/me", "/v1/wallets%2Fme"})
  void unusualPathIsAProblemToo_IT06(String path) {
    ledger.reset();
    gateway.get(host, path, bearer(issuer.token(issuer.first))).isProblem("MALFORMED_BODY");
    assertThat(ledger.calls).isEmpty();
  }
}
