package dev.walletplatform.ledger.web;

import dev.walletplatform.ledger.database.DatabaseFailure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every exception of a request into an error answer. The answer never holds the message of
 * the exception: that one can name tables, classes and values.
 */
@RestControllerAdvice
class ProblemAdvice extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(ProblemAdvice.class);

  private final Problems problems;

  ProblemAdvice(Problems problems) {
    this.problems = problems;
  }

  @ExceptionHandler
  ResponseEntity<Object> refused(LedgerException e, WebRequest request) {
    return problems.answer(e.code(), request);
  }

  @ExceptionHandler
  ResponseEntity<Object> failed(Exception e, WebRequest request) {
    return switch (DatabaseFailure.of(e)) {
      case TIMEOUT -> {
        log.warn("A call to the database took too long", e);
        yield problems.answer(LedgerErrorCode.DEPENDENCY_TIMEOUT, request);
      }
      case UNAVAILABLE -> {
        log.warn("The database cannot be reached", e);
        yield problems.answer(LedgerErrorCode.UPSTREAM_UNAVAILABLE, request);
      }
      case OTHER -> {
        log.error("Unexpected failure", e);
        yield problems.answer(LedgerErrorCode.INTERNAL_ERROR, request);
      }
    };
  }

  /** The exceptions of Spring MVC itself, such as a wrong media type or an unknown path. */
  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    if (status.is5xxServerError()) {
      log.error("Unexpected failure", e);
    }
    return problems.answer(Problems.codeOf(status.value()), headers, request);
  }
}
