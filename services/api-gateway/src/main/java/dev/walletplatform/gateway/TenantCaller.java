package dev.walletplatform.gateway;

import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;

/**
 * A caller whose access token was checked. The gateway needs to know the tenant only; the service
 * behind it reads the token again to find the user.
 */
class TenantCaller extends AbstractAuthenticationToken {

  private final String tenantId;

  TenantCaller(String tenantId) {
    super(List.of());
    this.tenantId = tenantId;
    setAuthenticated(true);
  }

  /** The id of the tenant whose issuer made the token. */
  @Override
  public String getPrincipal() {
    return tenantId;
  }

  @Override
  public Object getCredentials() {
    return null;
  }
}
