package dev.walletplatform.gateway;

import static dev.walletplatform.gateway.RunningGateway.CATALOG;
import static dev.walletplatform.gateway.RunningGateway.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.walletplatform.support.tenants.TenantConfig;
import dev.walletplatform.support.tenants.TenantDirectory;
import dev.walletplatform.support.yaml.YamlNode;
import dev.walletplatform.testsupport.RepositoryFiles;
import dev.walletplatform.testsupport.TokenVariant;
import dev.walletplatform.testsupport.TwoTenantKeycloak;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** The application as it is shipped, called with tokens of a real Keycloak. */
@ExtendWith(OutputCaptureExtension.class)
class ApiGatewayTest {

  private static final Duration LONGEST_ANSWER = Duration.ofMillis(1_500);
  private static final String WALLET = "/v1/wallets/me";

  private static final Sample ALPHA = sample(0);
  private static final Sample BETA = sample(1);

  private static TwoTenantKeycloak keycloak;
  private static TestBackend ledger;
  private static TestBackend notification;
  private static RunningGateway gateway;

  /** A tenant of the fixture and its first user. */
  private record Sample(String tenantId, String host, String username, String userId) {}

  private static Sample sample(int number) {
    var tenant =
        YamlNode.load(RepositoryFiles.path("test-fixtures/two-tenants/tenants.yaml"))
            .mapping("walletplatform")
            .mappings("tenants")
            .get(number);
    var user =
        YamlNode.load(RepositoryFiles.path("test-fixtures/two-tenants/sample-data.yaml"))
            .mappings("tenants")
            .get(number)
            .mappings("users")
            .get(0);
    return new Sample(
        tenant.text("id"), tenant.text("host"), user.text("username"), user.text("id"));
  }

  @BeforeAll
  static void start() {
    keycloak = TwoTenantKeycloak.start(true);
    ledger = new TestBackend("ledger");
    notification = new TestBackend("notification");
    gateway =
        new RunningGateway(
            keycloak.tenantsFile(),
            ledger,
            notification,
            null,
            "--walletplatform.identity.clock-skew=0",
            "--walletplatform.gateway.backend-timeout=1s");
    // The first calls of a process also load classes, which is not what the limits are about.
    gateway.get(ALPHA.host(), WALLET, bearer(tokenOf(ALPHA)));
  }

  @AfterAll
  static void stop() {
    for (var resource : new AutoCloseable[] {gateway, ledger, notification, keycloak}) {
      if (resource != null) {
        try {
          resource.close();
        } catch (Exception e) {
          throw new IllegalStateException(e);
        }
      }
    }
  }

  @BeforeEach
  void forget() {
    ledger.reset();
    notification.reset();
  }

  private static String tokenOf(Sample user) {
    return keycloak.tokenFor(user.tenantId(), user.username());
  }

  private static void assertNothingWasForwarded() {
    assertThat(ledger.calls).isEmpty();
    assertThat(notification.calls).isEmpty();
  }

  @Test
  void validTokenForMatchingHostIsForwarded() {
    var token = tokenOf(ALPHA);
    var host = ALPHA.host() + ":8080";
    var answer =
        gateway.send(
            "POST",
            host,
            "/v1/transfers?a=b%20c",
            "{\"x\":\"đ\"}",
            "Authorization",
            "Bearer " + token,
            "Content-Type",
            "application/json",
            "Idempotency-Key",
            "K");
    assertThat(answer.status()).as(answer.toString()).isEqualTo(200);
    assertThat(answer.body()).isEqualTo("ledger");
    assertThat(ledger.calls).hasSize(1);
    var call = ledger.calls.getFirst();
    assertThat(call.method()).isEqualTo("POST");
    assertThat(call.uri()).isEqualTo("/v1/transfers?a=b%20c");
    assertThat(call.body()).isEqualTo("{\"x\":\"đ\"}");
    assertThat(call.headers().get("Authorization")).containsExactly("Bearer " + token);
    assertThat(call.headers().get("Host")).containsExactly(host);
    assertThat(call.headers().get("Idempotency-Key")).containsExactly("K");
    assertThat(notification.calls).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({
    "/v1/wallets/me,ledger",
    "/v1/transfers,ledger",
    "/v1/transfers/1,ledger",
    "/v1/notifications,notification",
    "/v1/notifications/1,notification",
  })
  void pathChoosesTheService(String path, String service) {
    var answer = gateway.get(BETA.host(), path, bearer(tokenOf(BETA)));
    assertThat(answer.body()).as(answer.toString()).isEqualTo(service);
  }

  @Test
  void noTokenIsRejectedBeforeReachingBackend_IT09() {
    for (var headers :
        new String[][] {{}, {"Authorization", "Basic YTpi"}, {"Cookie", "access_token=x"}}) {
      var answer = gateway.get(ALPHA.host(), WALLET, headers).isProblem("UNAUTHENTICATED");
      assertThat(answer.headers("WWW-Authenticate")).containsExactly("Bearer");
      assertThat(answer.headers("Set-Cookie")).isEmpty();
    }
    var inTheAddress = gateway.get(ALPHA.host(), WALLET + "?access_token=" + tokenOf(ALPHA));
    inTheAddress.isProblem("UNAUTHENTICATED");
    gateway.send("DELETE", ALPHA.host(), WALLET, null).isProblem("UNAUTHENTICATED");
    assertNothingWasForwarded();
  }

  @Test
  void tokenOfOtherTenantIsRejected_IT10() {
    for (var path : new String[] {WALLET, "/v1/notifications", "/v1/none"}) {
      gateway.get(ALPHA.host(), path, bearer(tokenOf(BETA))).isProblem("TENANT_MISMATCH");
      gateway.get(BETA.host(), path, bearer(tokenOf(ALPHA))).isProblem("TENANT_MISMATCH");
    }
    assertNothingWasForwarded();
  }

  @Test
  void untrustedIssuerIsRejected() {
    assertRefused(keycloak.untrustedIssuerToken());
  }

  @Test
  void otherTokensOfASignInAreRejected() {
    assertRefused(keycloak.tokenFor(ALPHA.tenantId(), ALPHA.username(), TokenVariant.EXPIRED));
    assertRefused(keycloak.tokenFor(ALPHA.tenantId(), ALPHA.username(), TokenVariant.NO_AUDIENCE));
    assertRefused(keycloak.idTokenFor(ALPHA.tenantId(), ALPHA.username()));
    assertRefused(keycloak.refreshTokenFor(ALPHA.tenantId(), ALPHA.username()));
    assertRefused(tokenOf(ALPHA) + "x");
    assertRefused("a b");
  }

  private static void assertRefused(String token) {
    var answer = gateway.get(ALPHA.host(), WALLET, bearer(token)).isProblem("UNAUTHENTICATED");
    assertThat(answer.headers("WWW-Authenticate"))
        .containsExactly("Bearer error=\"invalid_token\"");
    assertNothingWasForwarded();
  }

  /** The gateway would check one of them and the service behind it might read the other. */
  @Test
  void moreThanOneAuthorizationHeaderIsRejected() {
    var good = "Bearer " + tokenOf(ALPHA);
    for (var second : new String[] {good, "Bearer " + tokenOf(BETA), "Basic YTpi"}) {
      for (var pair : new String[][] {{good, second}, {second, good}}) {
        gateway
            .get(ALPHA.host(), WALLET, "Authorization", pair[0], "Authorization", pair[1])
            .isProblem("UNAUTHENTICATED");
      }
    }
    assertNothingWasForwarded();
  }

  @Test
  void hostIsMatchedCaseInsensitivelyAndWithoutPort() {
    var host = ALPHA.host().replaceFirst("^[^.]*", ALPHA.tenantId().toUpperCase(Locale.ROOT));
    assertThat(host).isNotEqualTo(ALPHA.host());
    var answer = gateway.get(host + ":8080", WALLET, bearer(tokenOf(ALPHA)));
    assertThat(answer.status()).as(answer.toString()).isEqualTo(200);
    assertThat(ledger.calls.getFirst().headers().get("Host")).containsExactly(host + ":8080");
  }

  @Test
  void unknownHostIs404() {
    for (var host :
        new String[] {"localhost", "127.0.0.1:8080", "x." + ALPHA.host(), ALPHA.host() + ".x"}) {
      gateway.get(host, WALLET).isProblem("UNKNOWN_TENANT_HOST");
      gateway.get(host, WALLET, bearer(tokenOf(ALPHA))).isProblem("UNKNOWN_TENANT_HOST");
      gateway.get(host, "/v1/none").isProblem("UNKNOWN_TENANT_HOST");
    }
    assertNothingWasForwarded();
  }

  @Test
  void clientSuppliedForwardedHostIsIgnored() {
    var headers =
        new String[] {
          "Authorization",
          "Bearer " + tokenOf(BETA),
          "X-Forwarded-Host",
          BETA.host(),
          "Forwarded",
          "host=" + BETA.host()
        };
    gateway.get(ALPHA.host(), WALLET, headers).isProblem("TENANT_MISMATCH");
    // On Kubernetes the defaults of Spring Boot for these headers are others.
    try (var onKubernetes =
        new RunningGateway(
            keycloak.tenantsFile(),
            ledger,
            notification,
            null,
            "--spring.main.cloud-platform=kubernetes")) {
      onKubernetes.get(ALPHA.host(), WALLET, headers).isProblem("TENANT_MISMATCH");
      assertNothingWasForwarded();
      // A web server that reads these headers refuses this one with an empty 400.
      var unreadable =
          onKubernetes.get(
              ALPHA.host(),
              WALLET,
              "Authorization",
              "Bearer " + tokenOf(ALPHA),
              "X-Forwarded-Port",
              "bad");
      assertThat(unreadable.status()).as(unreadable.toString()).isEqualTo(200);
      ledger.reset();
    }

    // Nor does a service behind the gateway get them.
    headers[1] = "Bearer " + tokenOf(ALPHA);
    assertThat(gateway.get(ALPHA.host(), WALLET, headers).status()).isEqualTo(200);
    var forwarded = ledger.calls.getFirst().headers();
    assertThat(forwarded.keySet())
        .noneMatch(name -> name.toLowerCase(Locale.ROOT).contains("forwarded"));
    assertThat(forwarded.get("Host")).containsExactly(ALPHA.host());
  }

  @Test
  void backendTimeoutBecomes504WithProblemBody() {
    var end = new CountDownLatch(1);
    ledger.handler =
        exchange -> {
          end.await(3, TimeUnit.SECONDS);
          TestBackend.send(exchange, 200, "text/plain", "late");
        };
    try {
      var answer = gateway.get(ALPHA.host(), WALLET, bearer(tokenOf(ALPHA)));
      answer.isProblem("UPSTREAM_TIMEOUT");
      assertThat(answer.status()).isEqualTo(504);
      assertThat(answer.time()).isBetween(Duration.ofMillis(900), LONGEST_ANSWER);
      assertThat(ledger.calls).hasSize(1);
    } finally {
      end.countDown();
    }
  }

  @Test
  void backendDownBecomes503() {
    var stopped = new TestBackend("stopped");
    stopped.close();
    try (var withoutLedger =
        new RunningGateway(keycloak.tenantsFile(), stopped, notification, null)) {
      withoutLedger
          .get(ALPHA.host(), WALLET, bearer(tokenOf(ALPHA)))
          .isProblem("UPSTREAM_UNAVAILABLE");
      assertThat(
              withoutLedger.get(ALPHA.host(), "/v1/notifications", bearer(tokenOf(ALPHA))).status())
          .isEqualTo(200);
      // A service that is down is no reason to take the gateway away from the others.
      assertThat(withoutLedger.get("localhost", "/actuator/health/readiness").status())
          .isEqualTo(200);
    }
  }

  /** Between the gateway and Keycloak is a proxy. No key is loaded when the calls begin. */
  @Test
  void slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime(CapturedOutput output) {
    var token = tokenOf(ALPHA);
    var limit = Duration.ofSeconds(1);
    try (var proxy = keycloak.startProxy();
        var slow =
            new RunningGateway(
                keycloak.tenantsFile(proxy),
                ledger,
                notification,
                null,
                "--walletplatform.identity.fetch-timeout=" + limit.toMillis() + "ms",
                "--walletplatform.identity.key-retry-pause=2s")) {
      // The first calls of a process also load classes. The keys of the other tenant are not those
      // of this one.
      assertThat(slow.get(BETA.host(), WALLET, bearer(tokenOf(BETA))).status()).isEqualTo(200);
      ledger.reset();

      proxy.delayAnswers(Duration.ofSeconds(3));
      var first = slow.get(ALPHA.host(), WALLET, bearer(token)).isProblem("DEPENDENCY_TIMEOUT");
      assertThat(first.headers("WWW-Authenticate")).isEmpty();
      assertThat(first.time()).isBetween(limit, LONGEST_ANSWER);

      // The next request does not wait: the failure answers for the pause.
      var next = slow.get(ALPHA.host(), WALLET, bearer(token)).isProblem("DEPENDENCY_TIMEOUT");
      assertThat(next.time()).isLessThan(limit);

      proxy.disconnect();
      await()
          .untilAsserted(() ->
              slow.get(ALPHA.host(), WALLET, bearer(token)).isProblem("UPSTREAM_UNAVAILABLE"));
      assertNothingWasForwarded();

      proxy.reset();
      await().until(() -> slow.get(ALPHA.host(), WALLET, bearer(token)).status() == 200);
      assertThat(output.getAll()).doesNotContain(token.split("\\.")[1], ALPHA.userId());
    }
  }

  @Test
  void diagnosticsEndpointEchoesHostOnlyWhenEnabled() {
    var path = "/internal/diagnostics/host";
    gateway.get(ALPHA.host(), path).isProblem("NOT_FOUND");
    gateway.get(ALPHA.host(), path, bearer(tokenOf(ALPHA))).isProblem("NOT_FOUND");
    try (var diagnosed =
        new RunningGateway(
            keycloak.tenantsFile(),
            ledger,
            notification,
            null,
            "--walletplatform.diagnostics.enabled=true")) {
      var answer = diagnosed.get(ALPHA.host(), path, "X-Forwarded-Host", BETA.host());
      assertThat(answer.status()).isEqualTo(200);
      assertThat(answer.body()).isEqualTo("{\"host\":\"" + ALPHA.host() + "\"}");
      diagnosed.get("localhost", path).isProblem("UNKNOWN_TENANT_HOST");
      var otherMethod =
          diagnosed.send("POST", ALPHA.host(), path, "").isProblem("METHOD_NOT_ALLOWED");
      assertThat(otherMethod.headers("Allow")).hasSize(1).first().asString().contains("GET");
    }
    assertNothingWasForwarded();
  }

  @Test
  void gatewayErrorsAreLocalised_IT06() {
    var token = bearer(tokenOf(BETA));
    assertInBothLanguages("UNAUTHENTICATED", ALPHA.host(), WALLET);
    assertInBothLanguages("TENANT_MISMATCH", ALPHA.host(), WALLET, token);
    assertInBothLanguages("UNKNOWN_TENANT_HOST", "localhost", WALLET);
    assertInBothLanguages("NOT_FOUND", ALPHA.host(), "/v1/none");
  }

  private static void assertInBothLanguages(
      String code, String host, String path, String... headers) {
    for (var language : new String[] {null, "vi", "en", "en-GB, vi;q=0.5", "fr"}) {
      var all = new java.util.ArrayList<>(java.util.List.of(headers));
      if (language != null) {
        all.addAll(java.util.List.of("Accept-Language", language));
      }
      var answer = gateway.get(host, path, all.toArray(String[]::new)).isProblem(code);
      var english = language != null && language.startsWith("en");
      var message = CATALOG.message(code, english ? Locale.ENGLISH : Locale.of("vi"));
      assertThat(answer.json().get("title").stringValue()).isEqualTo(message);
      assertThat(answer.json().get("detail").stringValue()).isEqualTo(message);
    }
  }

  @Test
  void backendProblemBodyPassesThroughUnchanged() {
    var body =
        "{\"type\":\"about:blank\",\"title\":\"Số dư không đủ.\",\"status\":422,"
            + "\"code\":\"INSUFFICIENT_FUNDS\"}";
    ledger.handler =
        exchange -> {
          exchange.getResponseHeaders().set("X-Test", "kept");
          TestBackend.send(exchange, 422, "application/problem+json", body);
        };
    var answer = gateway.send("POST", ALPHA.host(), "/v1/transfers", "{}", bearer(tokenOf(ALPHA)));
    assertThat(answer.status()).isEqualTo(422);
    assertThat(answer.body()).isEqualTo(body);
    assertThat(answer.headers("Content-Type")).containsExactly("application/problem+json");
    assertThat(answer.headers("X-Test")).containsExactly("kept");
  }

  @Test
  void healthEndpointsNeedNoTokenAndNoTenantHost() {
    for (var probe : new String[] {"liveness", "readiness"}) {
      for (var headers : new String[][] {{}, bearer("not-a-token")}) {
        var answer = gateway.get("localhost", "/actuator/health/" + probe, headers);
        assertThat(answer.status()).as(answer.toString()).isEqualTo(200);
        assertThat(answer.body()).isEqualTo("{\"status\":\"UP\"}");
      }
    }
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/actuator",
        "/actuator/",
        "/actuator/health",
        "/actuator/health/readiness/",
        "/actuator/env",
        "/actuator/gateway",
        "/actuator/gateway/routes",
        "/actuator/info",
        "/actuator/metrics"
      })
  void restOfActuatorIsClosed(String path) {
    gateway.get("localhost", path).isProblem("NOT_FOUND");
    gateway.get(ALPHA.host(), path, bearer(tokenOf(ALPHA))).isProblem("NOT_FOUND");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/",
        "/v1",
        "/v1/none",
        "/v1/walletsx",
        "/error",
        "/login",
        "/logout",
        "/.well-known/oauth-protected-resource"
      })
  void pathThatNothingHandlesIs404WithAndWithoutAToken(String path) {
    gateway.get(ALPHA.host(), path).isProblem("NOT_FOUND");
    gateway.get(ALPHA.host(), path, bearer(tokenOf(ALPHA))).isProblem("NOT_FOUND");
    assertNothingWasForwarded();
  }

  /** The keys come from one address and the tokens name another (choice 19 of the plan). */
  @Test
  void keysComeFromTheInternalAddressOnly() {
    try (var proxy = keycloak.startProxy();
        var other = new RunningGateway(keycloak.tenantsFile(proxy), ledger, notification, null)) {
      var tenant =
          TenantDirectory.load(keycloak.tenantsFile(proxy)).byHost(ALPHA.host()).orElseThrow();
      assertThat(tenant).extracting(TenantConfig::issuer).isNotEqualTo(tenant.issuerInternalUrl());
      proxy.disconnect();
      other.get(ALPHA.host(), WALLET, bearer(tokenOf(ALPHA))).isProblem("UPSTREAM_UNAVAILABLE");
    }
  }

  @Test
  void logTellsNothingAboutTokens(CapturedOutput output) {
    var good = tokenOf(ALPHA);
    assertThat(gateway.get(ALPHA.host(), WALLET, bearer(good)).status()).isEqualTo(200);
    assertRefusedAgain(good + "x");
    gateway.get(BETA.host(), WALLET, bearer(good)).isProblem("TENANT_MISMATCH");
    assertThat(output.getAll())
        .doesNotContain(good.split("\\.")[1], ALPHA.userId(), "eyJ")
        .doesNotContain("generated security password");
  }

  private static void assertRefusedAgain(String token) {
    gateway.get(ALPHA.host(), WALLET, bearer(token)).isProblem("UNAUTHENTICATED");
  }
}
