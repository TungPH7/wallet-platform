package dev.walletplatform.support.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.awaitility.Awaitility.await;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import dev.walletplatform.support.identity.KeysNotLoadedException.Reason;
import dev.walletplatform.support.tenants.TenantDirectory;
import dev.walletplatform.testsupport.FakeIssuer;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;

/**
 * Which tokens are good, and when Keycloak is called for keys. Every test runs for each of the two
 * forms, so a rule that only one of them has would show.
 */
abstract class TenantTokensTest {

  static final Duration LIMIT = Duration.ofSeconds(1);
  private static final Duration CACHE_TIME = Duration.ofMinutes(5);
  private static final Duration RETRY_PAUSE = Duration.ofSeconds(5);
  private static final Duration REFRESH_INTERVAL = Duration.ofSeconds(10);
  private static final Duration SKEW = Duration.ofSeconds(5);

  static final CallerFactory CALLERS =
      (tenant, token) ->
          new TestingAuthenticationToken(new Caller(tenant.id(), token.getSubject()), null);

  final FakeIssuer issuer = new FakeIssuer();
  final CountDownLatch end = new CountDownLatch(1);

  /** The time that the cache of the keys goes by. */
  private final AtomicLong nanoTime = new AtomicLong();

  private final AuthenticationManager tokens = manager(SKEW);

  private AuthenticationManager manager(Duration skew) {
    var properties = new IdentityProperties(LIMIT, RETRY_PAUSE, REFRESH_INTERVAL, CACHE_TIME, skew);
    return manager(TenantDirectory.load(issuer.tenantsFile), properties, nanoTime::get);
  }

  /** The form under test, for a caller that waits. */
  abstract AuthenticationManager manager(
      TenantDirectory tenants, IdentityProperties properties, LongSupplier nanoTime);

  record Caller(String tenantId, String subject) {}

  @AfterEach
  void stop() {
    end.countDown();
    issuer.close();
  }

  @Test
  void callerIsTheSubjectInTheTenantOfTheIssuer() {
    for (var tenant : List.of(issuer.first, issuer.second)) {
      assertThat(callerOf(issuer.token(tenant))).isEqualTo(new Caller(tenant.id(), "some-user"));
    }
    assertThat(issuer.calls).containsExactly(issuer.first.keysPath(), issuer.second.keysPath());
  }

  static Stream<Arguments> wrongClaims() {
    return Stream.of(
        wrong("no audience", claims -> claims.audience((String) null)),
        wrong("other audience", claims -> claims.audience("wallet")),
        wrong("no end", claims -> claims.expirationTime(null)),
        wrong("ended", claims -> claims.expirationTime(in(SKEW.negated().minusSeconds(2)))),
        wrong("not valid yet", claims -> claims.notBeforeTime(in(SKEW.plusSeconds(60)))),
        wrong("no subject", claims -> claims.subject(null)),
        wrong("empty subject", claims -> claims.subject("")),
        wrong("blank subject", claims -> claims.subject(" ")),
        wrong("ID token", claims -> claims.claim("typ", "ID")),
        wrong("refresh token", claims -> claims.claim("typ", "Refresh")),
        wrong("no kind", claims -> claims.claim("typ", null)),
        wrong("kind that is no text", claims -> claims.claim("typ", List.of("Bearer"))),
        wrong("bound to a key", claims -> claims.claim("cnf", Map.of("jkt", "x"))),
        wrong("bound to a certificate", claims -> claims.claim("cnf", Map.of("x5t#S256", "x"))));
  }

  private static Arguments wrong(String what, Consumer<JWTClaimsSet.Builder> change) {
    return Arguments.of(what, change);
  }

  private static Date in(Duration time) {
    return Date.from(Instant.now().plus(time));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("wrongClaims")
  void tokenWithAWrongClaimIsRefused(String what, Consumer<JWTClaimsSet.Builder> change) {
    assertRefused(issuer.token(issuer.first, change));
  }

  @Test
  void headerTypeOfAJwtIsAccepted() {
    assertThat(callerOf(issuer.token(issuer.first))).isNotNull();
    for (var type : List.of("", " ", "JWT", "jwt")) {
      assertThat(callerOf(tokenOfType(type))).as(type).isNotNull();
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"at+jwt", "logout+jwt", "application/jwt", " JWT ", "anything"})
  void otherHeaderTypeIsRefused(String type) {
    assertRefused(tokenOfType(type));
  }

  private String tokenOfType(String type) {
    var key = issuer.keyOf(issuer.first);
    var header =
        new JWSHeader.Builder(JWSAlgorithm.RS256)
            .keyID(key.getKeyID())
            .type(new JOSEObjectType(type));
    return FakeIssuer.sign(key, header, FakeIssuer.claims(issuer.first));
  }

  @Test
  void clockSkewIsAllowedAfterTheEndAndCanBeZero() {
    var token = issuer.token(issuer.first, claims -> claims.expirationTime(in(SKEW.dividedBy(-2))));
    assertThat(callerOf(token)).isNotNull();

    assertRefused(manager(Duration.ZERO), token);
  }

  @Test
  void unsignedTokenIsRefused() {
    assertRefused(new PlainJWT(FakeIssuer.claims(issuer.first).build()).serialize());
  }

  /** Everyone knows the public key, so nobody may use it as the secret of a signature. */
  @Test
  void publicKeyIsNoSecret() throws JOSEException {
    var key = issuer.keyOf(issuer.first);
    var der = key.toRSAPublicKey().getEncoded();
    var pem =
        "-----BEGIN PUBLIC KEY-----\n"
            + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(der)
            + "\n-----END PUBLIC KEY-----\n";
    for (var secret : List.of(der, pem.getBytes(StandardCharsets.US_ASCII))) {
      var header = new JWSHeader.Builder(JWSAlgorithm.HS256).keyID(key.getKeyID()).build();
      var token = new SignedJWT(header, FakeIssuer.claims(issuer.first).build());
      token.sign(new MACSigner(secret));
      assertRefused(token.serialize());
    }
    assertThat(issuer.calls).isEmpty();
  }

  @Test
  void otherAlgorithmIsRefusedEvenWithTheRightKey() {
    var key = issuer.keyOf(issuer.first);
    assertRefused(
        FakeIssuer.sign(
            key,
            new JWSHeader.Builder(JWSAlgorithm.RS512).keyID(key.getKeyID()),
            FakeIssuer.claims(issuer.first)));
    assertThat(issuer.calls).isEmpty();
  }

  @Test
  void changedClaimsBreakTheSignature() {
    var parts = issuer.token(issuer.first).split("\\.");
    var other = issuer.token(issuer.first, claims -> claims.subject("other")).split("\\.");
    assertRefused(parts[0] + "." + other[1] + "." + parts[2]);
  }

  /** Each tenant has its own keys: the one of a tenant says nothing about another tenant. */
  @Test
  void keyOfAnotherTenantIsRefused() {
    var token = FakeIssuer.sign(issuer.keyOf(issuer.second), FakeIssuer.claims(issuer.first));
    assertThat(callerOf(issuer.token(issuer.second))).isNotNull();
    assertRefused(token);
  }

  @ParameterizedTest
  @ValueSource(strings = {"x", "a.b", "a.b.c", "e30.e30.", "..", "a.b.c.d.e"})
  void textThatIsNoTokenIsRefused(String token) {
    assertRefused(token);
    assertThat(issuer.calls).isEmpty();
  }

  /** The issuer named here would answer, with the very key that signed the token. */
  @Test
  void unknownIssuerIsRefusedWithoutAnyCall() {
    var key = issuer.keyOf(issuer.first);
    for (var name :
        new String[] {
          null,
          "",
          issuer.origin(),
          issuer.origin() + "/realms/other",
          issuer.first.issuer() + "/",
          issuer.first.issuer().toUpperCase(java.util.Locale.ROOT),
          "http://127.0.0.1:" + URI.create(issuer.origin()).getPort() + "/realms/first"
        }) {
      var claims = FakeIssuer.claims(issuer.first).issuer(name);
      assertRefused(FakeIssuer.sign(key, withAddresses(key.getKeyID()), claims));
    }
    assertThat(issuer.calls).isEmpty();
  }

  /** Headers of a token can name the address of a key. Only the tenants file counts. */
  @Test
  void addressInATokenIsNotCalled() {
    var foreign = FakeIssuer.newKey();
    assertRefused(
        FakeIssuer.sign(
            foreign,
            withAddresses(issuer.origin() + "/key-id").jwk(foreign.toPublicJWK()),
            FakeIssuer.claims(issuer.first)));
    assertThat(issuer.calls).containsExactly(issuer.first.keysPath());
  }

  private JWSHeader.Builder withAddresses(String keyId) {
    return new JWSHeader.Builder(JWSAlgorithm.RS256)
        .keyID(keyId)
        .jwkURL(URI.create(issuer.origin() + "/jku"))
        .x509CertURL(URI.create(issuer.origin() + "/x5u"));
  }

  @Test
  void redirectOfTheKeysIsNotFollowed() {
    issuer.handler =
        exchange -> {
          exchange.getResponseHeaders().add("Location", issuer.origin() + "/elsewhere");
          FakeIssuer.send(exchange, 302, "");
        };
    assertNotChecked(issuer.token(issuer.first), Reason.UNAVAILABLE);
    assertThat(issuer.calls).containsExactly(issuer.first.keysPath());
  }

  @Test
  void keysAreLoadedOnceForTheCacheTime() {
    callerOf(issuer.token(issuer.first));
    pass(CACHE_TIME.minusSeconds(1));
    callerOf(issuer.token(issuer.first));
    assertThat(issuer.calls).hasSize(1);

    pass(Duration.ofSeconds(2));
    callerOf(issuer.token(issuer.first));
    assertThat(issuer.calls).hasSize(2);
  }

  @Test
  void newKeyIsFoundWithoutWaitingForTheCacheToEnd() {
    var old = issuer.token(issuer.first);
    callerOf(old);
    issuer.rotate(issuer.first);
    pass(REFRESH_INTERVAL.plusSeconds(1));

    assertThat(callerOf(issuer.token(issuer.first))).isNotNull();
    assertThat(callerOf(old)).isNotNull();
    assertThat(issuer.calls).hasSize(2);
  }

  @Test
  void inventedKeysCauseOneCallInEachInterval() {
    callerOf(issuer.token(issuer.first));
    for (var interval = 1; interval <= 3; interval++) {
      for (var i = 0; i < 20; i++) {
        assertRefused(FakeIssuer.sign(FakeIssuer.newKey(), FakeIssuer.claims(issuer.first)));
      }
      assertThat(issuer.calls).hasSize(interval);
      pass(REFRESH_INTERVAL.plusSeconds(1));
    }
  }

  @Test
  void loadedKeysOutliveKeycloakUntilTheCacheEnds() {
    callerOf(issuer.token(issuer.first));
    var token = issuer.token(issuer.first);
    issuer.handler = exchange -> FakeIssuer.send(exchange, 500, "");

    pass(REFRESH_INTERVAL.plusSeconds(1));
    assertThat(callerOf(token)).isNotNull();
    // Nobody can tell whether this key is new or invented.
    var unknown = FakeIssuer.sign(FakeIssuer.newKey(), FakeIssuer.claims(issuer.first));
    assertNotChecked(unknown, Reason.UNAVAILABLE);
    assertNotChecked(unknown, Reason.UNAVAILABLE);
    assertThat(issuer.calls).hasSize(2);
    assertThat(callerOf(token)).isNotNull();

    pass(CACHE_TIME);
    assertNotChecked(token, Reason.UNAVAILABLE);

    // Keycloak is back, but the failure answers until the pause ends.
    issuer.handler = null;
    assertNotChecked(token, Reason.UNAVAILABLE);
    pass(RETRY_PAUSE);
    assertThat(callerOf(token)).isNotNull();
  }

  @Test
  void failedLoadCausesOneCallInEachPauseWithoutKeys() {
    assertOneCallInEachPause();
  }

  @Test
  void failedLoadCausesOneCallInEachPauseWithKeys() {
    callerOf(issuer.token(issuer.first));
    pass(REFRESH_INTERVAL);
    issuer.calls.clear();
    assertOneCallInEachPause();
  }

  private void assertOneCallInEachPause() {
    issuer.handler =
        exchange -> {
          if (exchange.getRequestURI().getPath().equals(issuer.first.keysPath())) {
            FakeIssuer.send(exchange, 500, "");
          } else {
            issuer.sendKeys(exchange);
          }
        };
    for (var pause = 1; pause <= 3; pause++) {
      for (var i = 0; i < 20; i++) {
        assertNotChecked(
            FakeIssuer.sign(FakeIssuer.newKey(), FakeIssuer.claims(issuer.first)),
            Reason.UNAVAILABLE);
      }
      assertThat(issuer.calls).hasSize(pause).containsOnly(issuer.first.keysPath());
      pass(RETRY_PAUSE);
    }
    // The other tenant has no pause.
    assertThat(callerOf(issuer.token(issuer.second))).isNotNull();
  }

  /** Keycloak is well again, so the shorter pause no longer counts. */
  @Test
  void inventedKeysWaitForTheIntervalAgainAfterAFailure() {
    issuer.handler = exchange -> FakeIssuer.send(exchange, 500, "");
    var token = issuer.token(issuer.first);
    assertNotChecked(token, Reason.UNAVAILABLE);
    issuer.handler = null;
    pass(RETRY_PAUSE);
    assertThat(callerOf(token)).isNotNull();

    pass(RETRY_PAUSE);
    for (var i = 0; i < 20; i++) {
      assertRefused(FakeIssuer.sign(FakeIssuer.newKey(), FakeIssuer.claims(issuer.first)));
    }
    assertThat(issuer.calls).hasSize(2);
  }

  /** Otherwise every new try would hold all requests of the tenant for the time limit again. */
  @Test
  void afterATimeoutOnlyOneRequestAtATimeWaits() throws Exception {
    warmUp();
    issuer.handler = exchange -> end.await();
    var token = issuer.token(issuer.first);
    assertNotChecked(token, Reason.TIMEOUT);
    assertThat(timeOf(() -> assertNotChecked(token, Reason.TIMEOUT)))
        .isLessThan(LIMIT.dividedBy(2));

    pass(RETRY_PAUSE);
    issuer.calls.clear();
    try (var thread = Executors.newSingleThreadExecutor()) {
      var retry = thread.submit(() -> timeOf(() -> assertNotChecked(token, Reason.TIMEOUT)));
      await().until(() -> issuer.calls.size() == 1);
      assertThat(timeOf(() -> assertNotChecked(token, Reason.TIMEOUT)))
          .isLessThan(LIMIT.dividedBy(2));
      assertThat(retry.isDone()).isFalse();
      assertThat(retry.get()).isGreaterThanOrEqualTo(LIMIT.multipliedBy(9).dividedBy(10));
    }
    assertThat(issuer.calls).hasSize(1);
  }

  /** Whatever Keycloak does and whenever keys end, a token is judged right or not at all. */
  @Test
  void noTokenIsMisjudgedWhileCallsFail() throws Exception {
    var good = issuer.token(issuer.first);
    var goodOfOther = issuer.token(issuer.second);
    var tokens =
        List.of(
            good,
            goodOfOther,
            FakeIssuer.sign(issuer.keyOf(issuer.second), FakeIssuer.claims(issuer.first)),
            FakeIssuer.sign(FakeIssuer.newKey(), FakeIssuer.claims(issuer.first)));
    issuer.handler =
        exchange -> {
          // Of four calls for a tenant, one fails and one is too slow.
          var path = exchange.getRequestURI().getPath();
          var call = issuer.calls.stream().filter(path::equals).count() % 4;
          if (call == 2) {
            FakeIssuer.send(exchange, 500, "");
          } else {
            end.await(call == 3 ? LIMIT.toMillis() * 2 : 5, TimeUnit.MILLISECONDS);
            issuer.sendKeys(exchange);
          }
        };
    var results = ConcurrentHashMap.<String>newKeySet();
    var stop = System.nanoTime() + Duration.ofSeconds(5).toNanos();
    try (var threads = Executors.newFixedThreadPool(32)) {
      var workers =
          IntStream.range(0, 32)
              .mapToObj(i ->
                  threads.submit(() -> {
                    while (System.nanoTime() < stop) {
                      var number = ThreadLocalRandom.current().nextInt(tokens.size());
                      results.add(number + " " + resultOf(tokens.get(number)));
                    }
                  }))
              .toList();
      while (System.nanoTime() < stop) {
        Thread.sleep(20);
        pass(ThreadLocalRandom.current().nextInt(8) == 0 ? CACHE_TIME : RETRY_PAUSE);
      }
      for (var worker : workers) {
        worker.get(10, TimeUnit.SECONDS);
      }
    }
    assertThat(results)
        .contains(
            "0 " + new Caller(issuer.first.id(), "some-user"),
            "1 " + new Caller(issuer.second.id(), "some-user"),
            "2 refused",
            "3 refused")
        .anyMatch(result -> result.endsWith(Reason.UNAVAILABLE.toString()))
        .anyMatch(result -> result.endsWith(Reason.TIMEOUT.toString()))
        .doesNotContain("0 refused", "1 refused")
        .noneMatch(result -> result.matches("[23] .*Caller.*"));
  }

  private String resultOf(String token) {
    try {
      return callerOf(token).toString();
    } catch (InvalidBearerTokenException e) {
      return "refused";
    } catch (AuthenticationException e) {
      return reasonOf(e).toString();
    }
  }

  /** A call that nobody waits for any more is ended, and does not go on in the background. */
  @Test
  void callIsCancelledAtTheLimit() throws Exception {
    var cancelled = new CountDownLatch(1);
    issuer.handler =
        exchange -> {
          exchange.sendResponseHeaders(200, 0);
          try {
            while (!end.await(20, TimeUnit.MILLISECONDS)) {
              exchange.getResponseBody().write(' ');
              exchange.getResponseBody().flush();
            }
          } catch (IOException e) {
            cancelled.countDown();
          }
        };
    assertNotChecked(issuer.token(issuer.first), Reason.TIMEOUT);
    assertThat(cancelled.await(10, TimeUnit.SECONDS)).isTrue();
  }

  static Stream<Arguments> uselessAnswers() {
    return Stream.of(
        Arguments.of(404, "{\"keys\":[]}"), Arguments.of(200, "<html>"), Arguments.of(200, ""));
  }

  @ParameterizedTest
  @MethodSource("uselessAnswers")
  void answerWithoutKeysIsUnavailable(int status, String body) {
    issuer.handler = exchange -> FakeIssuer.send(exchange, status, body);
    assertNotChecked(issuer.token(issuer.first), Reason.UNAVAILABLE);
  }

  @Test
  void refusedConnectionIsUnavailable() {
    var token = issuer.token(issuer.first);
    issuer.close();
    assertNotChecked(token, Reason.UNAVAILABLE);
  }

  /** An answer that starts in time and then stops counts as slow too. */
  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void slowAnswerEndsAtTheLimit(boolean startsInTime) {
    warmUp();
    issuer.handler =
        exchange -> {
          if (startsInTime) {
            exchange.sendResponseHeaders(200, 1_000);
            exchange.getResponseBody().write('{');
            exchange.getResponseBody().flush();
          }
          end.await();
        };
    assertThat(timeOf(() -> assertNotChecked(issuer.token(issuer.first), Reason.TIMEOUT)))
        .isBetween(LIMIT, LIMIT.multipliedBy(2));
  }

  /** One after another they would take twenty times the limit. */
  @Test
  void requestsThatWaitShareOneCallAndItsLimit() throws Exception {
    warmUp();
    issuer.calls.clear();
    issuer.handler = exchange -> end.await();
    var token = issuer.token(issuer.first);
    try (var threads = Executors.newFixedThreadPool(20)) {
      var times =
          threads.invokeAll(
              IntStream.range(0, 20)
                  .<java.util.concurrent.Callable<Duration>>mapToObj(
                      i -> () -> timeOf(() -> assertNotChecked(token, Reason.TIMEOUT)))
                  .toList());
      for (var time : times) {
        assertThat(time.get()).isLessThan(LIMIT.multipliedBy(2));
      }
    }
    assertThat(issuer.calls).containsExactly(issuer.first.keysPath());
  }

  /** The first call of a process also loads classes. Leaves the first tenant without keys. */
  void warmUp() {
    callerOf(issuer.token(issuer.second));
  }

  private void pass(Duration time) {
    nanoTime.addAndGet(time.toNanos());
  }

  static Duration timeOf(Runnable action) {
    var start = System.nanoTime();
    action.run();
    return Duration.ofNanos(System.nanoTime() - start);
  }

  private Object callerOf(String token) {
    return tokens.authenticate(new BearerTokenAuthenticationToken(token)).getPrincipal();
  }

  private void assertRefused(String token) {
    assertRefused(tokens, token);
  }

  private static void assertRefused(AuthenticationManager manager, String token) {
    assertThat(failure(manager, token)).isInstanceOf(InvalidBearerTokenException.class);
  }

  /** The token may be good; the service cannot tell. */
  private void assertNotChecked(String token, Reason reason) {
    var failure = failure(tokens, token);
    assertThat(failure).isNotInstanceOf(InvalidBearerTokenException.class);
    assertThat(reasonOf(failure)).isEqualTo(reason);
  }

  private static Reason reasonOf(AuthenticationException failure) {
    return KeysNotLoadedException.reasonOf(failure).orElseThrow();
  }

  private static AuthenticationException failure(AuthenticationManager manager, String token) {
    return catchThrowableOfType(
        AuthenticationException.class,
        () -> manager.authenticate(new BearerTokenAuthenticationToken(token)));
  }
}
