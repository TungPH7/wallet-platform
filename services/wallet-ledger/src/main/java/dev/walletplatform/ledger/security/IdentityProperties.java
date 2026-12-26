package dev.walletplatform.ledger.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

/**
 * How access tokens are checked. application.yaml explains each value.
 *
 * @param fetchTimeout limit of one call to Keycloak, from the connection to the last byte
 * @param keyCacheTime how long loaded keys are used before they are loaded again
 * @param keyRefreshInterval least time between two calls that tokens with an unknown key cause
 * @param clockSkew how long after its end a token is still accepted
 */
@ConfigurationProperties("walletplatform.identity")
public record IdentityProperties(
    Duration fetchTimeout, Duration keyCacheTime, Duration keyRefreshInterval, Duration clockSkew) {

  public IdentityProperties {
    Assert.isTrue(fetchTimeout.isPositive(), "fetch-timeout must be longer than zero");
    Assert.isTrue(keyCacheTime.isPositive(), "key-cache-time must be longer than zero");
    Assert.isTrue(keyRefreshInterval.isPositive(), "key-refresh-interval must be longer than zero");
    Assert.isTrue(!clockSkew.isNegative(), "clock-skew must not be negative");
  }
}
