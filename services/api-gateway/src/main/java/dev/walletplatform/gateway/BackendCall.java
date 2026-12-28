package dev.walletplatform.gateway;

import io.netty.channel.ConnectTimeoutException;
import io.netty.handler.codec.DecoderException;
import java.io.IOException;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Limits the time of a call to a service and names what went wrong with it.
 *
 * <p>It is the outermost filter, so the limit covers the whole call. The setting response-timeout
 * of Spring Cloud Gateway ends with the headers of the answer: a service that stops after them
 * would hold the request for ever.
 */
@Component
class BackendCall implements GlobalFilter, Ordered {

  private static final Logger log = LoggerFactory.getLogger(BackendCall.class);

  private final BackendProperties properties;

  BackendCall(BackendProperties properties) {
    this.properties = properties;
  }

  @Override
  public int getOrder() {
    return HIGHEST_PRECEDENCE;
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
    return chain
        .filter(exchange)
        .timeout(properties.backendTimeout())
        .onErrorMap(problem -> failureOf(exchange, problem));
  }

  private static Throwable failureOf(ServerWebExchange exchange, Throwable problem) {
    GatewayErrorCode code;
    if (problem instanceof TimeoutException || problem instanceof ConnectTimeoutException) {
      code = GatewayErrorCode.UPSTREAM_TIMEOUT;
    } else if (problem instanceof IOException || problem instanceof DecoderException) {
      // Netty has a type of its own only for some answers that it cannot read, for example one with
      // too long headers. The others look like a mistake in this program, and are answered as such.
      code = GatewayErrorCode.UPSTREAM_UNAVAILABLE;
    } else {
      return problem;
    }
    Route route = exchange.getRequiredAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
    log.warn("Call to {} failed: {}", route.getId(), problem.toString());
    return new GatewayException(code, problem);
  }
}
