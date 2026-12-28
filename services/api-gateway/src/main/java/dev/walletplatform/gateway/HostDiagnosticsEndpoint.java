package dev.walletplatform.gateway;

import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tells which Host header reached the gateway, to check that the edge in front of it keeps the
 * header as it is (decision 0022).
 */
@RestController
@ConditionalOnBooleanProperty("walletplatform.diagnostics.enabled")
class HostDiagnosticsEndpoint {

  @GetMapping(SecurityConfiguration.DIAGNOSTICS_PATH)
  Map<String, String> host(@RequestHeader(HttpHeaders.HOST) String host) {
    return Map.of("host", host);
  }
}
