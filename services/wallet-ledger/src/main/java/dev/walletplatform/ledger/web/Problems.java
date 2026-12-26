package dev.walletplatform.ledger.web;

import dev.walletplatform.support.errors.ErrorCatalog;
import java.net.URI;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.WebRequest;

/**
 * Builds error answers in the format of RFC 9457. Status and text come from the error catalog, in
 * the language of the request. The catalog has one sentence for each code, so title and detail are
 * the same.
 */
@Component
class Problems {

  /** RFC 9457: the type of a problem that has no page of its own. */
  private static final URI NO_TYPE = URI.create("about:blank");

  private final ErrorCatalog catalog = ErrorCatalog.load();

  ResponseEntity<Object> answer(LedgerErrorCode code, WebRequest request) {
    return answer(code, new HttpHeaders(), request);
  }

  /**
   * The answer for a status that Spring or the web server chose. An unknown path and a method that
   * the path does not have (404, 405) get no code: the catalog has none for them, and they are not
   * operations of the contract.
   */
  ResponseEntity<Object> answer(HttpStatusCode status, HttpHeaders headers, WebRequest request) {
    if (status.is5xxServerError()) {
      return answer(LedgerErrorCode.INTERNAL_ERROR, headers, request);
    }
    return switch (status.value()) {
      case 400 -> answer(LedgerErrorCode.MALFORMED_BODY, headers, request);
      case 401 -> answer(LedgerErrorCode.UNAUTHENTICATED, headers, request);
      case 413 -> answer(LedgerErrorCode.PAYLOAD_TOO_LARGE, headers, request);
      case 415 -> answer(LedgerErrorCode.UNSUPPORTED_MEDIA_TYPE, headers, request);
      default -> {
        var problem = ProblemDetail.forStatus(status);
        var known = HttpStatus.resolve(status.value());
        if (known != null) {
          problem.setTitle(known.getReasonPhrase());
        }
        yield answer(problem, headers);
      }
    };
  }

  private ResponseEntity<Object> answer(
      LedgerErrorCode code, HttpHeaders headers, WebRequest request) {
    var languages = request.getHeaderValues(HttpHeaders.ACCEPT_LANGUAGE);
    var locale =
        ErrorCatalog.preferredLocale(languages == null ? null : String.join(",", languages));
    var problem = ProblemDetail.forStatus(catalog.status(code.name()));
    var message = catalog.message(code.name(), locale);
    problem.setTitle(message);
    problem.setDetail(message);
    problem.setProperty("code", code.name());
    return answer(problem, headers);
  }

  private static ResponseEntity<Object> answer(ProblemDetail problem, HttpHeaders headers) {
    problem.setType(NO_TYPE);
    return ResponseEntity.status(problem.getStatus())
        .headers(headers)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problem);
  }
}
