package dev.walletplatform.ledger.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

/**
 * Matches the requests that some code of the application would handle. It asks Spring MVC, so a new
 * controller is included without being listed anywhere.
 */
class OperationMatcher implements RequestMatcher {

  private final ObjectProvider<HandlerMapping> mappings;

  OperationMatcher(ObjectProvider<HandlerMapping> mappings) {
    this.mappings = mappings;
  }

  @Override
  public boolean matches(HttpServletRequest request) {
    ServletRequestPathUtils.parseAndCache(request);
    try {
      for (var mapping : mappings) {
        if (mapping.getHandler(request) != null) {
          return true;
        }
      }
      return false;
    } catch (HttpRequestMethodNotSupportedException e) {
      return false;
    } catch (Exception e) {
      // There is an operation and it does not like the request, for example its media type.
      return true;
    }
  }
}
