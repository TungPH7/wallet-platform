package dev.walletplatform.support.identity;

import dev.walletplatform.support.tenants.TenantDirectory;
import java.util.function.LongSupplier;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.server.resource.authentication.JwtIssuerAuthenticationManagerResolver;

/** The form for services that give each request a thread. */
class BlockingTenantTokensTest extends TenantTokensTest {

  @Override
  AuthenticationManager manager(
      TenantDirectory tenants, IdentityProperties properties, LongSupplier nanoTime) {
    return new JwtIssuerAuthenticationManagerResolver(
            new TenantTokens(tenants, properties, CALLERS, nanoTime))
        .resolve(null);
  }
}
