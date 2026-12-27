package dev.walletplatform.ledger.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.walletplatform.ledger.LedgerClient;
import dev.walletplatform.ledger.LedgerClient.Answer;
import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.SampleUsers;
import dev.walletplatform.ledger.SampleUsers.User;
import dev.walletplatform.support.errors.ErrorCatalog;
import dev.walletplatform.testsupport.TokenVariant;
import dev.walletplatform.testsupport.TwoTenantKeycloak;
import java.net.http.HttpRequest.BodyPublishers;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** The application as it is shipped, called with tokens of a real Keycloak. */
@ExtendWith(OutputCaptureExtension.class)
class LedgerSecurityTest {

  private static final ErrorCatalog CATALOG = ErrorCatalog.load();
  private static final Duration LONGEST_ANSWER = Duration.ofMillis(1_500);

  private static final User FIRST = SampleUsers.ofFirstTenant().get(0);
  private static final User SECOND = SampleUsers.ofFirstTenant().get(1);
  private static final User OF_OTHER_TENANT = SampleUsers.ofSecondTenant().get(0);

  private static TwoTenantKeycloak keycloak;
  private static ConfigurableApplicationContext application;
  private static LedgerClient client;

  @BeforeAll
  static void start() {
    keycloak = TwoTenantKeycloak.start(true);
    application =
        startApplication(keycloak.tenantsFile(), "--walletplatform.identity.clock-skew=0");
    client = new LedgerClient(application);
  }

  @AfterAll
  static void stop() {
    if (client != null) {
      client.close();
    }
    if (application != null) {
      application.close();
    }
    if (keycloak != null) {
      keycloak.close();
    }
  }

  private static ConfigurableApplicationContext startApplication(Path tenants, String... others) {
    return LedgerPostgres.shared()
        .newDatabase()
        .startWebApplication(
            context -> {},
            SampleUsers.settings(
                Stream.concat(
                        Stream.of("--walletplatform.tenants-file=" + tenants), Stream.of(others))
                    .toArray(String[]::new)));
  }

  /** The two users differ in tenant and id only, so a mix-up of tenants would show. */
  @Test
  void tokenFromAlphaResolvesTenantAlpha() {
    assertThat(FIRST.username()).isEqualTo(OF_OTHER_TENANT.username());
    assertThat(FIRST.walletNumber()).isEqualTo(OF_OTHER_TENANT.walletNumber());
    // Moves money, after which the two balances differ.
    var transfer =
        client.transfer(
            null,
            "K",
            LedgerClient.transferBody(SECOND.walletNumber(), 100, null),
            bearer(tokenOf(FIRST)));
    assertThat(transfer.status()).as(transfer.toString()).isEqualTo(201);

    assertThat(balance(tokenOf(FIRST))).isEqualTo(FIRST.openingBalance() - 100);
    assertThat(balance(tokenOf(OF_OTHER_TENANT))).isEqualTo(OF_OTHER_TENANT.openingBalance());
  }

  @Test
  void callerOnlySeesOwnWallet() {
    var wallet = client.wallet(null, bearer(tokenOf(SECOND)));
    assertThat(wallet.status()).as(wallet.toString()).isEqualTo(200);
    assertThat(wallet.json().get("walletNumber").stringValue()).isEqualTo(SECOND.walletNumber());
  }

  @Test
  void tokenFromUntrustedIssuerIs401() {
    assertRefused(keycloak.untrustedIssuerToken());
  }

  @Test
  void tokenWithoutExpectedAudienceIs401() {
    assertRefused(tokenOf(FIRST, TokenVariant.NO_AUDIENCE));
  }

  @Test
  void expiredTokenIs401() {
    assertRefused(tokenOf(FIRST, TokenVariant.EXPIRED));
  }

  @Test
  void otherTokensOfASignInAre401() {
    assertRefused(keycloak.idTokenFor(FIRST.tenantId(), FIRST.username()));
    assertRefused(keycloak.refreshTokenFor(FIRST.tenantId(), FIRST.username()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"Bearer", "Bearer ", "Bearer a b", "Bearer x", "bearer {}"})
  void brokenHeaderIs401(String header) {
    assertUnauthenticated(
        client.wallet(null, "Authorization", header), "Bearer error=\"invalid_token\"");
  }

  @Test
  void noTokenIs401_IT09() {
    assertUnauthenticated(client.wallet(null), "Bearer");
    // Not 403: no protection against forged requests gets in the way of the answer.
    assertUnauthenticated(
        client.transfer(null, "K", LedgerClient.transferBody(SECOND.walletNumber(), 1, null)),
        "Bearer");
    assertUnauthenticated(client.wallet(null, "Authorization", "Basic YTpi"), "Bearer");
  }

  @Test
  void tokenOutsideTheHeaderIsIgnored() {
    var token = tokenOf(FIRST);
    var path = "/v1/wallets/me?access_token=" + token;
    assertThat(client.send("GET", path, null, BodyPublishers.noBody()).status()).isEqualTo(401);
    assertUnauthenticated(client.wallet(null, "Cookie", "access_token=" + token), "Bearer");
  }

  @Test
  void authenticationErrorsAreLocalised_IT06() {
    assertThat(client.wallet(null).json().get("title").stringValue())
        .isEqualTo(CATALOG.message("UNAUTHENTICATED", Locale.of("vi")));
    assertThat(client.wallet(null, "Accept-Language", "en").json().get("title").stringValue())
        .isEqualTo(CATALOG.message("UNAUTHENTICATED", Locale.ENGLISH));
  }

  /** Includes the operations that later changes add. */
  @Test
  void everyOperationNeedsAToken() {
    var operations =
        application
            .getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class)
            .getHandlerMethods()
            .keySet()
            .stream()
            .filter(operation -> !operation.getPatternValues().contains("/error"))
            .toList();
    assertThat(operations).hasSizeGreaterThanOrEqualTo(2);
    for (var operation : operations) {
      for (var path : operation.getPatternValues()) {
        for (var method : operation.getMethodsCondition().getMethods()) {
          var answer = client.send(method.name(), path, null, BodyPublishers.noBody());
          assertThat(answer.code()).as("%s %s", method, path).isEqualTo("UNAUTHENTICATED");
        }
      }
    }
    // A request that the operation would refuse is asked for the token first.
    var otherMedia =
        client.send(
            "POST",
            "/v1/transfers",
            null,
            BodyPublishers.ofString("x"),
            "Content-Type",
            "text/plain");
    assertThat(otherMedia.code()).isEqualTo("UNAUTHENTICATED");
    // Spring MVC answers these two methods for every GET.
    for (var method : new String[] {"HEAD", "OPTIONS"}) {
      var answer = client.send(method, "/v1/wallets/me", null, BodyPublishers.noBody());
      assertThat(answer.status()).as(method).isEqualTo(401);
    }
  }

  @ParameterizedTest
  @CsvSource({
    "GET,/v1/unknown,NOT_FOUND",
    "GET,/error,NOT_FOUND",
    "POST,/logout,NOT_FOUND",
    "GET,/login,NOT_FOUND",
    "GET,/.well-known/oauth-protected-resource,NOT_FOUND",
    "DELETE,/v1/wallets/me,METHOD_NOT_ALLOWED",
    "GET,/v1/transfers,METHOD_NOT_ALLOWED",
  })
  void requestThatNothingHandlesSaysSoWithAndWithoutAToken(
      String method, String path, String code) {
    assertProblem(client.send(method, path, null, BodyPublishers.noBody()), code);
    if (!path.equals("/error")) {
      assertProblem(
          client.send(method, path, null, BodyPublishers.noBody(), bearer(tokenOf(FIRST))), code);
    }
  }

  @Test
  void healthEndpointsNeedNoToken() {
    for (var probe : new String[] {"liveness", "readiness"}) {
      for (var headers : new String[][] {{}, bearer("not-a-token")}) {
        var answer =
            client.send("GET", "/actuator/health/" + probe, null, BodyPublishers.noBody(), headers);
        assertThat(answer.status()).as(answer.toString()).isEqualTo(200);
        assertThat(answer.body()).isEqualTo("{\"status\":\"UP\"}");
      }
    }
    var token = bearer(tokenOf(FIRST));
    for (var path :
        new String[] {
          "/actuator",
          "/actuator/",
          "/actuator/health",
          "/actuator/health/db",
          "/actuator/health/readiness/db",
          "/actuator/health/readiness/",
          "/actuator/env",
          "/actuator/info",
          "/actuator/metrics",
          "/actuator/heapdump"
        }) {
      assertProblem(client.send("GET", path, null, BodyPublishers.noBody()), "NOT_FOUND");
      assertProblem(client.send("GET", path, null, BodyPublishers.noBody(), token), "NOT_FOUND");
    }
  }

  @Test
  void thereIsNoSession() {
    for (var headers : new String[][] {{}, bearer(tokenOf(FIRST))}) {
      assertThat(client.wallet(null, headers).header("Set-Cookie")).isNull();
    }
  }

  @Test
  void logTellsNothingAboutTokens(CapturedOutput output) {
    var good = tokenOf(FIRST);
    var bad = tokenOf(FIRST, TokenVariant.NO_AUDIENCE);
    assertThat(client.wallet(null, bearer(good)).status()).isEqualTo(200);
    assertRefused(bad);
    assertRefused(good + "x");
    assertRefused(keycloak.untrustedIssuerToken());

    assertThat(output.getAll())
        .doesNotContain(good.split("\\.")[1], bad.split("\\.")[1], FIRST.id(), "eyJ")
        .doesNotContain("generated security password");
  }

  /** Between the service and Keycloak is a proxy. No key is loaded when the calls begin. */
  @Test
  void slowKeyFetchReturnsDependencyTimeoutWithinConfiguredTime(CapturedOutput output) {
    var token = tokenOf(FIRST);
    var limit = Duration.ofSeconds(1);
    try (var proxy = keycloak.startProxy();
        var slowApplication =
            startApplication(
                keycloak.tenantsFile(proxy),
                "--walletplatform.identity.fetch-timeout=" + limit.toMillis() + "ms",
                "--walletplatform.identity.key-retry-pause=2s");
        var caller = new LedgerClient(slowApplication)) {
      // The first calls of a process also load classes, which is not what the limit is about. The
      // keys of the other tenant are not those of this one.
      assertThat(caller.wallet(null, bearer(tokenOf(OF_OTHER_TENANT))).status()).isEqualTo(200);

      proxy.delayAnswers(Duration.ofSeconds(3));
      var slow = caller.wallet(null, bearer(token));
      assertProblem(slow, "DEPENDENCY_TIMEOUT");
      assertThat(slow.header("WWW-Authenticate")).isNull();
      assertThat(slow.time()).isBetween(limit, LONGEST_ANSWER);

      // The next request does not wait: the failure answers for the pause.
      var next = caller.wallet(null, bearer(token));
      assertProblem(next, "DEPENDENCY_TIMEOUT");
      assertThat(next.time()).isLessThan(limit);

      proxy.disconnect();
      await()
          .untilAsserted(
              () -> assertProblem(caller.wallet(null, bearer(token)), "UPSTREAM_UNAVAILABLE"));
      assertThat(output.getAll())
          .containsPattern(
              "Cannot load the keys of tenant " + FIRST.tenantId() + " .*TimeoutException")
          .containsPattern("Cannot load the keys of tenant " + FIRST.tenantId() + " .*IOException")
          .doesNotContain(token.split("\\.")[1], FIRST.id());

      proxy.reset();
      await().until(() -> caller.wallet(null, bearer(token)).status() == 200);
      proxy.disconnect();
      assertThat(caller.wallet(null, bearer(token)).status()).isEqualTo(200);
    }
  }

  private static String tokenOf(User user) {
    return tokenOf(user, TokenVariant.VALID);
  }

  private static String tokenOf(User user, TokenVariant variant) {
    return keycloak.tokenFor(user.tenantId(), user.username(), variant);
  }

  private static String[] bearer(String token) {
    return new String[] {"Authorization", "Bearer " + token};
  }

  private static long balance(String token) {
    return client.wallet(null, bearer(token)).json().get("balance").longValue();
  }

  private static void assertRefused(String token) {
    assertUnauthenticated(client.wallet(null, bearer(token)), "Bearer error=\"invalid_token\"");
  }

  private static void assertUnauthenticated(Answer answer, String challenge) {
    assertProblem(answer, "UNAUTHENTICATED");
    assertThat(answer.response().headers().allValues("WWW-Authenticate"))
        .containsExactly(challenge);
  }

  private static void assertProblem(Answer answer, String code) {
    assertThat(answer.code()).as(answer.toString()).isEqualTo(code);
    assertThat(answer.status()).isEqualTo(CATALOG.status(code));
    assertThat(answer.header("Content-Type")).isEqualTo("application/problem+json");
  }
}
