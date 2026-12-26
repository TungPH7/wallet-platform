package dev.walletplatform.ledger.web;

import jakarta.servlet.RequestDispatcher;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;

/**
 * Answers for errors that happen outside a controller, for example in a filter. The web server
 * forwards them here. Replaces the controller of Spring Boot, whose answer has another format.
 */
@RestController
class ProblemErrorController implements ErrorController {

  private final Problems problems;

  ProblemErrorController(Problems problems) {
    this.problems = problems;
  }

  @RequestMapping("${spring.web.error.path:/error}")
  ResponseEntity<Object> error(WebRequest request) {
    var status =
        request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE, RequestAttributes.SCOPE_REQUEST)
                instanceof Integer value
            ? value
            // A client that calls this path itself. It is a path like any other unknown one.
            : HttpStatus.NOT_FOUND.value();
    return problems.answer(HttpStatusCode.valueOf(status), new HttpHeaders(), request);
  }
}
