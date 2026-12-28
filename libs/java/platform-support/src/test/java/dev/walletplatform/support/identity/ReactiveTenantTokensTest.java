package dev.walletplatform.support.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.walletplatform.support.tenants.TenantDirectory;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtIssuerReactiveAuthenticationManagerResolver;
import reactor.core.publisher.Mono;

/** The form for services in which a few threads serve all requests. */
class ReactiveTenantTokensTest extends TenantTokensTest {

  private ReactiveAuthenticationManager reactive;

  @Override
  AuthenticationManager manager(
      TenantDirectory tenants, IdentityProperties properties, LongSupplier nanoTime) {
    var manager =
        new JwtIssuerReactiveAuthenticationManagerResolver(
                new ReactiveTenantTokens(tenants, properties, CALLERS, nanoTime))
            .resolve(null)
            .block();
    if (reactive == null) {
      reactive = manager;
    }
    return token -> manager.authenticate(token).block();
  }

  private Mono<Authentication> check(String token) {
    return reactive.authenticate(new BearerTokenAuthenticationToken(token));
  }

  /** One thread asks for all of them, as the thread of a connection would. */
  @Test
  void threadThatAsksDoesNotWaitForKeys() throws Exception {
    warmUp();
    issuer.handler =
        exchange -> {
          end.await();
          issuer.sendKeys(exchange);
        };
    var token = issuer.token(issuer.first);
    var good = new CountDownLatch(20);
    var asking =
        timeOf(() ->
            IntStream.range(0, 20)
                .forEach(i -> check(token).subscribe(caller -> good.countDown())));
    assertThat(asking).isLessThan(LIMIT.dividedBy(2));
    assertThat(good.getCount()).isEqualTo(20);

    end.countDown();
    assertThat(good.await(10, TimeUnit.SECONDS)).isTrue();
    assertThat(issuer.calls).containsOnlyOnce(issuer.first.keysPath());
  }

  @Test
  void requestThatGoesAwayDoesNotEndTheCallOfTheOthers() {
    warmUp();
    issuer.handler =
        exchange -> {
          end.await();
          issuer.sendKeys(exchange);
        };
    var token = issuer.token(issuer.first);
    var result = new AtomicReference<>();
    var goesAway = check(token).subscribe();
    check(token).subscribe(result::set, result::set);
    await().until(() -> issuer.calls.contains(issuer.first.keysPath()));

    goesAway.dispose();
    end.countDown();
    await().until(() -> result.get() != null);
    assertThat(result.get()).isInstanceOf(Authentication.class);
  }
}
