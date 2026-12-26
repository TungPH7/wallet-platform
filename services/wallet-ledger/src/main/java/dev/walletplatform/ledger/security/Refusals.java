package dev.walletplatform.ledger.security;

import dev.walletplatform.ledger.web.LedgerErrorCode;
import dev.walletplatform.ledger.web.LedgerException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Answers the requests that end in the security filters. No controller advice sees those, so they
 * are handed to it here, and get the same form as every other error.
 */
@Component
@ConditionalOnWebApplication
class Refusals {

  private final HandlerExceptionResolver errors;

  Refusals(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) {
    this.errors = errors;
  }

  /** There is no token, it is not good, or it could not be checked. */
  void notAuthenticated(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException reason) {
    var code = codeOf(reason);
    if (code == LedgerErrorCode.UNAUTHENTICATED) {
      // RFC 6750 section 3: an error code only when a token was sent. What is wrong with the token
      // stays in the service.
      response.setHeader(
          HttpHeaders.WWW_AUTHENTICATE,
          reason instanceof OAuth2AuthenticationException
              ? "Bearer error=\"invalid_token\""
              : "Bearer");
    }
    answer(request, response, code, reason);
  }

  /** The path is closed to everyone, and looks like one that does not exist. */
  void notFound(HttpServletRequest request, HttpServletResponse response, Exception reason) {
    answer(request, response, LedgerErrorCode.NOT_FOUND, reason);
  }

  private static LedgerErrorCode codeOf(AuthenticationException reason) {
    for (Throwable cause = reason; cause != null; cause = cause.getCause()) {
      if (cause instanceof KeysNotLoadedException keys) {
        return keys.code();
      }
    }
    return LedgerErrorCode.UNAUTHENTICATED;
  }

  private void answer(
      HttpServletRequest request,
      HttpServletResponse response,
      LedgerErrorCode code,
      Exception reason) {
    errors.resolveException(request, response, null, new LedgerException(code, reason));
  }
}
