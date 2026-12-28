package dev.walletplatform.support.identity;

import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKMatcher;
import com.nimbusds.jose.jwk.JWKSelector;
import com.nimbusds.jwt.SignedJWT;
import dev.walletplatform.support.tenants.TenantDirectory;
import java.util.function.LongSupplier;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.ReactiveAuthenticationManagerResolver;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtReactiveAuthenticationManager;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * As {@link TenantTokens}, for a service in which a few threads serve all requests. No thread waits
 * while keys are loaded. The service that uses this declares reactor-core itself.
 */
public final class ReactiveTenantTokens implements ReactiveAuthenticationManagerResolver<String> {

  private final TokenRules<ReactiveAuthenticationManager> rules;

  public ReactiveTenantTokens(
      TenantDirectory tenants, IdentityProperties properties, CallerFactory callers) {
    this(tenants, properties, callers, System::nanoTime);
  }

  ReactiveTenantTokens(
      TenantDirectory tenants,
      IdentityProperties properties,
      CallerFactory callers,
      LongSupplier nanoTime) {
    rules = new TokenRules<>(tenants, properties, nanoTime, tenant -> managerOf(tenant, callers));
  }

  @Override
  public Mono<ReactiveAuthenticationManager> resolve(String issuer) {
    return Mono.justOrEmpty(rules.managerOf(issuer));
  }

  private static ReactiveAuthenticationManager managerOf(
      TokenRules.Tenant tenant, CallerFactory callers) {
    var decoder =
        NimbusReactiveJwtDecoder.withJwkSource(token -> keysFor(token, tenant.keys()))
            .jwsAlgorithm(TokenRules.ALGORITHM)
            .build();
    decoder.setJwtValidator(tenant.validator());
    var manager = new JwtReactiveAuthenticationManager(decoder);
    manager.setJwtAuthenticationConverter(
        token -> Mono.just(callers.callerOf(tenant.config(), token)));
    // The decoder reports keys that could not be loaded in a way that Spring Security would let
    // pass as an error of the program. TenantTokens gets this exception from its library.
    return token ->
        manager
            .authenticate(token)
            .onErrorMap(
                IllegalStateException.class,
                problem -> new AuthenticationServiceException(problem.getMessage(), problem));
  }

  private static Flux<JWK> keysFor(SignedJWT token, TenantKeys keys) {
    var header = token.getHeader();
    if (!header.getAlgorithm().getName().equals(TokenRules.ALGORITHM.getName())) {
      // The decoder refuses it, but only after this method. Keycloak is not called for it.
      return Flux.empty();
    }
    var selector = new JWKSelector(JWKMatcher.forJWSHeader(header));
    // true: many requests can wait for one call, and one of them that goes away must not end it.
    return Mono.fromFuture(() -> keys.find(selector), true)
        // Otherwise one thread, the one that ends the call, would go on with all who waited.
        .publishOn(Schedulers.parallel())
        .flatMapIterable(found -> found);
  }
}
