package dev.walletplatform.ledger.security;

import dev.walletplatform.ledger.web.LedgerErrorCode;
import dev.walletplatform.ledger.web.LedgerException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

/**
 * Asks Spring MVC which code would handle a request. Only the choice of an error answer may depend
 * on this, never the access: there can be code that Spring MVC does not know, such as a servlet.
 */
@Component
@ConditionalOnWebApplication
class OperationFinder {

  private final ObjectProvider<HandlerMapping> mappings;

  OperationFinder(ObjectProvider<HandlerMapping> mappings) {
    this.mappings = mappings;
  }

  /** Why no operation handles the request; empty when one does. */
  Optional<Exception> whyNone(HttpServletRequest request) {
    ServletRequestPathUtils.parseAndCache(request);
    try {
      for (var mapping : mappings.orderedStream().toList()) {
        if (mapping.getHandler(request) != null) {
          return Optional.empty();
        }
      }
      return Optional.of(new LedgerException(LedgerErrorCode.NOT_FOUND));
    } catch (HttpRequestMethodNotSupportedException e) {
      return Optional.of(e);
    } catch (Exception e) {
      // There is an operation and it does not like the request, for example its media type.
      return Optional.empty();
    }
  }
}
