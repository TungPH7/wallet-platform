package dev.walletplatform.gateway;

import dev.walletplatform.support.identity.KeysNotLoadedException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.DispatcherHandler;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Answers the requests that end in the security filters, as the ledger does (decision 0031). */
@Component
class Refusals {

  private final Problems problems;
  private final DispatcherHandler dispatcher;

  Refusals(Problems problems, DispatcherHandler dispatcher) {
    this.problems = problems;
    this.dispatcher = dispatcher;
  }

  /**
   * There is no token. Where there is nothing to call either, the answer says that instead: which
   * paths there are is public. The request is refused in every case.
   */
  Mono<Void> noToken(ServerWebExchange exchange, AuthenticationException reason) {
    return Flux.fromIterable(dispatcher.getHandlerMappings())
        // Fails with "method not allowed" when only the method is wrong.
        .concatMap(mapping -> mapping.getHandler(exchange))
        .hasElements()
        .flatMap(found ->
            found
                ? unauthenticated(exchange, "Bearer")
                : problems.answer(exchange, GatewayErrorCode.NOT_FOUND, HttpHeaders.EMPTY));
  }

  /** A token was sent and it is not good, or it could not be checked. */
  Mono<Void> badToken(ServerWebExchange exchange, AuthenticationException reason) {
    return KeysNotLoadedException.reasonOf(reason)
        .map(keys ->
            switch (keys) {
              case TIMEOUT -> GatewayErrorCode.DEPENDENCY_TIMEOUT;
              case UNAVAILABLE -> GatewayErrorCode.UPSTREAM_UNAVAILABLE;
            })
        .map(code -> problems.answer(exchange, code, HttpHeaders.EMPTY))
        // RFC 6750 section 3. What is wrong with the token stays here.
        .orElseGet(() -> unauthenticated(exchange, "Bearer error=\"invalid_token\""));
  }

  /** The path is closed to everyone, and looks like one that does not exist. */
  Mono<Void> notFound(ServerWebExchange exchange, Exception reason) {
    return problems.answer(exchange, GatewayErrorCode.NOT_FOUND, HttpHeaders.EMPTY);
  }

  private Mono<Void> unauthenticated(ServerWebExchange exchange, String challenge) {
    var headers = new HttpHeaders();
    headers.set(HttpHeaders.WWW_AUTHENTICATE, challenge);
    return problems.answer(exchange, GatewayErrorCode.UNAUTHENTICATED, headers);
  }
}
