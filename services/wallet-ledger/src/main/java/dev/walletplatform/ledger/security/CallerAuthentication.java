package dev.walletplatform.ledger.security;

import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;

/** A caller whose access token was checked. The token itself is not kept. */
class CallerAuthentication extends AbstractAuthenticationToken {

  private final transient CallerContext caller;

  CallerAuthentication(CallerContext caller) {
    super(List.of());
    this.caller = caller;
    setAuthenticated(true);
  }

  @Override
  public CallerContext getPrincipal() {
    return caller;
  }

  @Override
  public Object getCredentials() {
    return null;
  }
}
