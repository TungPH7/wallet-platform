package dev.walletplatform.support.identity;

import dev.walletplatform.support.tenants.TenantConfig;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;

/** Makes what a service keeps of a caller. Asked only for tokens that passed every check. */
@FunctionalInterface
public interface CallerFactory {

  AbstractAuthenticationToken callerOf(TenantConfig tenant, Jwt token);
}
