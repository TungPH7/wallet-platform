package dev.walletplatform.ledger.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.walletplatform.ledger.LedgerClient;
import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.SampleUsers;
import dev.walletplatform.testsupport.FakeIssuer;
import java.net.http.HttpRequest.BodyPublishers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/**
 * Keycloak hangs for one tenant, and more clients than the service has threads ask for its keys.
 */
class HangingKeycloakTest {

  private static final int WARM_UP = 2000;
  private static final int CLIENTS = 600;
  private static final Duration LIMIT = Duration.ofSeconds(2);
  private static final Duration PAUSE = Duration.ofSeconds(3);

  /** Below the limit, so that a request which waited for a call to Keycloak is seen. */
  private static final Duration LONGEST_ANSWER = Duration.ofSeconds(1);

  /** Needs a token and nothing else, so that a slow database does not count. */
  private static final String NO_OPERATION = "/v1/none";

  private static final String LIVENESS = "/actuator/health/liveness";

  @Test
  void hangingKeysOfOneTenantDoNotSlowTheOthers() throws Exception {
    var user = SampleUsers.ofFirstTenant().get(0);
    var end = new CountDownLatch(1);
    var firstRefusal = new CountDownLatch(1);
    var calledAt = new AtomicLong();
    var random = ThreadLocalRandom.current().ints(500, 1500).iterator();
    try (var issuer = new FakeIssuer();
        var application =
            LedgerPostgres.shared()
                .newDatabase()
                .startWebApplication(
                    SampleUsers.settings(
                        "--walletplatform.tenants-file=" + issuer.tenantsFile,
                        "--walletplatform.identity.fetch-timeout=" + LIMIT.toMillis() + "ms",
                        "--walletplatform.identity.key-retry-pause=" + PAUSE.toMillis() + "ms",
                        "--walletplatform.identity.key-refresh-interval="
                            + PAUSE.toMillis()
                            + "ms"));
        var client = new LedgerClient(application);
        var others = new LedgerClient(application);
        var threads = Executors.newVirtualThreadPerTaskExecutor()) {
      var good = "Bearer " + issuer.token(issuer.first, claims -> claims.subject(user.id()));
      assertThat(answer(client, NO_OPERATION, good).status()).isEqualTo(404);

      var invented =
          "Bearer " + FakeIssuer.sign(FakeIssuer.newKey(), FakeIssuer.claims(issuer.second));
      // The first answers of a new process are slow for another reason.
      issuer.handler = exchange -> FakeIssuer.send(exchange, 500, "");
      for (var i = 0; i < WARM_UP; i++) {
        assertThat(answer(client, NO_OPERATION, invented).status()).isEqualTo(503);
      }
      issuer.handler = issuer::sendKeys;
      var goodOfOther = "Bearer " + issuer.token(issuer.second);
      await().until(() -> answer(client, NO_OPERATION, goodOfOther).status() == 404);
      end.await(PAUSE.toMillis(), TimeUnit.MILLISECONDS);

      issuer.handler =
          exchange -> {
            calledAt.compareAndSet(0, System.nanoTime());
            end.await();
          };
      issuer.calls.clear();
      for (var i = 0; i < CLIENTS; i++) {
        // Each 503 ends its connection, and too many new ones at once are turned away.
        var pause = random.nextInt();
        threads.submit(() -> {
          end.await(pause - 500, TimeUnit.MILLISECONDS);
          do {
            others.wallet(null, "Authorization", invented);
            firstRefusal.countDown();
          } while (!end.await(pause, TimeUnit.MILLISECONDS));
          return null;
        });
      }
      try {
        // Nobody knows yet that Keycloak hangs, so the first call holds every thread. That lasts
        // for one limit and the time to answer those who waited. All of them waited for this one
        // call.
        await().until(() -> !issuer.calls.isEmpty());
        end.await(LIMIT.toMillis() / 2, TimeUnit.MILLISECONDS);
        assertThat(answer(client, LIVENESS, good).status()).isEqualTo(200);
        var first = Duration.ofNanos(System.nanoTime() - calledAt.get());
        assertThat(first).isLessThan(LIMIT.plus(PAUSE));
        assertThat(issuer.calls).hasSize(1);
        assertThat(firstRefusal.await(30, TimeUnit.SECONDS)).isTrue();

        var times = new ArrayList<Duration>();
        var start = System.nanoTime();
        while (System.nanoTime() - start < PAUSE.plus(LIMIT).multipliedBy(2).toNanos()) {
          var other = answer(client, NO_OPERATION, good);
          assertThat(other.status()).isEqualTo(404);
          var probe = answer(client, LIVENESS, good);
          assertThat(probe.status()).isEqualTo(200);
          times.add(other.time());
          times.add(probe.time());
        }
        // Keycloak was asked again meanwhile, and that did not show.
        assertThat(issuer.calls).hasSizeBetween(2, 4).containsOnly(issuer.second.keysPath());
        assertThat(times).allSatisfy(time -> assertThat(time).isLessThan(LONGEST_ANSWER));
      } finally {
        end.countDown();
      }
    }
  }

  private static LedgerClient.Answer answer(LedgerClient client, String path, String token) {
    return client.send("GET", path, null, BodyPublishers.noBody(), "Authorization", token);
  }
}
