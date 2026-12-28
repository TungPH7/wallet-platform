package dev.walletplatform.gateway;

import static dev.walletplatform.gateway.RunningGateway.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import dev.walletplatform.support.tenants.TenantDirectory;
import dev.walletplatform.testsupport.FakeIssuer;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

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
    assertThat(answer).startsWith("HTTP/1.1 400");
    assertThat(ledger.calls).isEmpty();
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
