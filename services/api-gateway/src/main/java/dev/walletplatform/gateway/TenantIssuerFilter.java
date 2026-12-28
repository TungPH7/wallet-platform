package dev.walletplatform.gateway;

import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Refuses a token of one tenant on the host of another. Runs after the token was checked, so the
 * tenant of the token is not what its sender claims but whose key signed it.
 */
class TenantIssuerFilter implements WebFilter {

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    return ReactiveSecurityContextHolder.getContext()
        .mapNotNull(context -> context.getAuthentication())
        .doOnNext(caller -> {
          if (!TenantResolver.tenantOf(exchange).id().equals(caller.getPrincipal())) {
            throw new GatewayException(GatewayErrorCode.TENANT_MISMATCH);
          }
        })
        // Without a token there is nothing to compare. The rules that follow ask for one.
        .then(chain.filter(exchange));
  }
}
