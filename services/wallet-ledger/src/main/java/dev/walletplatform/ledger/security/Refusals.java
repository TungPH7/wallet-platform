package dev.walletplatform.ledger.security;

import dev.walletplatform.ledger.web.LedgerErrorCode;
import dev.walletplatform.ledger.web.LedgerException;
import dev.walletplatform.support.identity.KeysNotLoadedException;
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
  private final OperationFinder operations;

  Refusals(
      @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors,
      OperationFinder operations) {
    this.errors = errors;
    this.operations = operations;
  }

  /**
   * There is no token. Where there is nothing to call either, the answer says that instead: which
   * operations there are is public. The request is refused in every case.
   */
  void noToken(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException reason) {
    operations
        .whyNone(request)
        .ifPresentOrElse(
            why -> errors.resolveException(request, response, null, why),
            () -> notAuthenticated(request, response, reason));
  }

  /** A token is needed and missing, or it is not good, or it could not be checked. */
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
    return KeysNotLoadedException.reasonOf(reason)
        .map(keys ->
            switch (keys) {
              case TIMEOUT -> LedgerErrorCode.DEPENDENCY_TIMEOUT;
              case UNAVAILABLE -> LedgerErrorCode.UPSTREAM_UNAVAILABLE;
            })
        .orElse(LedgerErrorCode.UNAUTHENTICATED);
  }

  private void answer(
      HttpServletRequest request,
      HttpServletResponse response,
      LedgerErrorCode code,
      Exception reason) {
    errors.resolveException(request, response, null, new LedgerException(code, reason));
  }
}
