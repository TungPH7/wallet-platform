package dev.walletplatform.ledger.web;

import dev.walletplatform.support.errors.ErrorCatalog;
import java.net.URI;
import org.springframework.http.HttpHeaders;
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

  /**
   * The code for a status that Spring or the web server chose. Every status gets one. RFC 9110
   * section 15 has clients treat a status they do not know as the x00 of its class; a status that
   * the catalog does not have is answered that way at once.
   */
  static LedgerErrorCode codeOf(int status) {
    return switch (status) {
      case 401 -> LedgerErrorCode.UNAUTHENTICATED;
      case 404 -> LedgerErrorCode.NOT_FOUND;
      case 405 -> LedgerErrorCode.METHOD_NOT_ALLOWED;
      case 413 -> LedgerErrorCode.PAYLOAD_TOO_LARGE;
      case 415 -> LedgerErrorCode.UNSUPPORTED_MEDIA_TYPE;
      // Tomcat's answer to a transfer coding, a method or an HTTP version that it does not know.
      // The request is at fault: sending it again, as a client may after a 5xx, would not help.
      case 501, 505 -> LedgerErrorCode.MALFORMED_BODY;
      default -> status >= 500 ? LedgerErrorCode.INTERNAL_ERROR : LedgerErrorCode.MALFORMED_BODY;
    };
  }

  ProblemDetail problem(LedgerErrorCode code, String acceptLanguage) {
    var problem = ProblemDetail.forStatus(catalog.status(code.name()));
    var message = catalog.message(code.name(), ErrorCatalog.preferredLocale(acceptLanguage));
    problem.setType(NO_TYPE);
    problem.setTitle(message);
    problem.setDetail(message);
    problem.setProperty("code", code.name());
    return problem;
  }

  ResponseEntity<Object> answer(LedgerErrorCode code, HttpHeaders headers, WebRequest request) {
    var languages = request.getHeaderValues(HttpHeaders.ACCEPT_LANGUAGE);
    var problem = problem(code, languages == null ? null : String.join(",", languages));
    return ResponseEntity.status(problem.getStatus())
        .headers(headers)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problem);
  }

  ResponseEntity<Object> answer(LedgerErrorCode code, WebRequest request) {
    return answer(code, new HttpHeaders(), request);
  }
}
