package dev.walletplatform.gateway;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

/**
 * How the services behind the gateway are called. Their addresses are used by the routes in
 * application.yaml only.
 *
 * @param backendTimeout limit of one call, from the connection to the last byte of the answer
 */
@ConfigurationProperties("walletplatform.gateway")
record BackendProperties(Duration backendTimeout) {

  BackendProperties {
    Assert.isTrue(
        backendTimeout.toMillis() > 0, "walletplatform.gateway.backend-timeout must be positive");
  }
}
