package dev.walletplatform.gateway;

import dev.walletplatform.support.tenants.TenantConfig;
import dev.walletplatform.support.tenants.TenantDirectory;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Finds the tenant of a request from its Host header and nothing else. A client can write every
 * other header that names a host; the edge in front of the gateway keeps Host as it is.
 */
class TenantResolver implements WebFilter {

  private static final String TENANT = TenantResolver.class.getName() + ".tenant";

  private final TenantDirectory tenants;

  TenantResolver(TenantDirectory tenants) {
    this.tenants = tenants;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    var hosts = exchange.getRequest().getHeaders().getOrDefault(HttpHeaders.HOST, List.of());
    if (hosts.size() != 1) {
      // RFC 9112 section 3.2. The gateway could read one of them and a service the other.
      return Mono.error(new GatewayException(GatewayErrorCode.MALFORMED_BODY));
    }
    var tenant = tenants.byHost(hosts.getFirst());
    if (tenant.isEmpty()) {
      return Mono.error(new GatewayException(GatewayErrorCode.UNKNOWN_TENANT_HOST));
    }
    exchange.getAttributes().put(TENANT, tenant.get());
    return chain.filter(exchange);
  }

  /** The tenant that the Host header names. Fails where this filter has not run. */
  static TenantConfig tenantOf(ServerWebExchange exchange) {
    return exchange.getRequiredAttribute(TENANT);
  }
}
