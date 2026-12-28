package dev.walletplatform.support.identity;

import dev.walletplatform.support.tenants.TenantDirectory;
import java.util.function.LongSupplier;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationManagerResolver;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;

/**
 * Finds out how to check a token from the issuer it names, for a service that gives each request a
 * thread. An issuer that no tenant has gets nothing. While keys are loaded the thread waits.
 */
public final class TenantTokens implements AuthenticationManagerResolver<String> {

  private final TokenRules<AuthenticationManager> rules;

  public TenantTokens(
      TenantDirectory tenants, IdentityProperties properties, CallerFactory callers) {
    this(tenants, properties, callers, System::nanoTime);
  }

  TenantTokens(
      TenantDirectory tenants,
      IdentityProperties properties,
      CallerFactory callers,
      LongSupplier nanoTime) {
    rules = new TokenRules<>(tenants, properties, nanoTime, tenant -> managerOf(tenant, callers));
  }

  @Override
  public AuthenticationManager resolve(String issuer) {
    return rules.managerOf(issuer).orElse(null);
  }

  private static AuthenticationManager managerOf(TokenRules.Tenant tenant, CallerFactory callers) {
    var decoder =
        NimbusJwtDecoder.withJwkSource(tenant.keys()).jwsAlgorithm(TokenRules.ALGORITHM).build();
    decoder.setJwtValidator(tenant.validator());
    var provider = new JwtAuthenticationProvider(decoder);
    provider.setJwtAuthenticationConverter(token -> callers.callerOf(tenant.config(), token));
    return provider::authenticate;
  }
}
