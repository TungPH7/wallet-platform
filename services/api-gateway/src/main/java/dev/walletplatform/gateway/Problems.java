package dev.walletplatform.gateway;

import dev.walletplatform.support.errors.ErrorCatalog;
import java.util.LinkedHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/**
 * Answers every error of the gateway in the format of RFC 9457, as the services do. Status and text
 * come from the error catalog, in the language of the request.
 */
@Component
@Order(Problems.BEFORE_THE_HANDLER_OF_SPRING_BOOT)
class Problems implements WebExceptionHandler {

  /** That one has -1. */
  static final int BEFORE_THE_HANDLER_OF_SPRING_BOOT = -2;

  private static final Logger log = LoggerFactory.getLogger(Problems.class);
  private static final JsonMapper JSON = new JsonMapper();

  private final ErrorCatalog catalog = ErrorCatalog.load();

  @Override
  public Mono<Void> handle(ServerWebExchange exchange, Throwable problem) {
    if (exchange.getResponse().isCommitted()) {
      // Too late for an answer. The web server ends the connection, so the client sees that the
      // one it is reading is not complete.
      return Mono.error(problem);
    }
    if (problem instanceof GatewayException refusal) {
      return answer(exchange, refusal.code(), HttpHeaders.EMPTY);
    }
    if (problem instanceof ResponseStatusException refusal) {
      // For example the methods that a path allows.
      return answer(exchange, codeOf(refusal.getStatusCode()), refusal.getHeaders());
    }
    log.error("Unexpected failure", problem);
    return answer(exchange, GatewayErrorCode.INTERNAL_ERROR, HttpHeaders.EMPTY);
  }

  Mono<Void> answer(ServerWebExchange exchange, GatewayErrorCode code, HttpHeaders headers) {
    var languages = exchange.getRequest().getHeaders().get(HttpHeaders.ACCEPT_LANGUAGE);
    var locale =
        ErrorCatalog.preferredLocale(languages == null ? null : String.join(",", languages));
    var message = catalog.message(code.name(), locale);
    var status = catalog.status(code.name());

    var problem = new LinkedHashMap<String, Object>();
    problem.put("type", "about:blank");
    problem.put("title", message);
    problem.put("status", status);
    problem.put("detail", message);
    problem.put("code", code.name());
    var body = JSON.writeValueAsBytes(problem);

    var response = exchange.getResponse();
    // A service that failed in the middle of its answer has left its headers here.
    response.getHeaders().clear();
    response.getHeaders().addAll(headers);
    response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
    response.getHeaders().setContentLength(body.length);
    response.setStatusCode(HttpStatusCode.valueOf(status));
    return response.writeWith(Mono.fromSupplier(() -> response.bufferFactory().wrap(body)));
  }

  /** The code for a status that Spring chose. */
  private static GatewayErrorCode codeOf(HttpStatusCode status) {
    return switch (status.value()) {
      case 404 -> GatewayErrorCode.NOT_FOUND;
      case 405 -> GatewayErrorCode.METHOD_NOT_ALLOWED;
      default ->
          status.is5xxServerError()
              ? GatewayErrorCode.INTERNAL_ERROR
              : GatewayErrorCode.MALFORMED_BODY;
    };
  }
}
