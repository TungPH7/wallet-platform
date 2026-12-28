package dev.walletplatform.support.identity;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

/**
 * How access tokens are checked. application.yaml explains each value.
 *
 * @param fetchTimeout limit of one call to Keycloak, from the connection to the last byte
 * @param keyRetryPause how long after a failed call its result answers, before the next call
 * @param keyRefreshInterval least time between two calls that tokens with an unknown key cause
 * @param keyCacheTime how long loaded keys are used before they are loaded again
 * @param clockSkew how long after its end a token is still accepted
 */
@ConfigurationProperties("walletplatform.identity")
public record IdentityProperties(
    Duration fetchTimeout,
    Duration keyRetryPause,
    Duration keyRefreshInterval,
    Duration keyCacheTime,
    Duration clockSkew) {

  public IdentityProperties {
    // Out of this order, one request could wait for two calls, or a Keycloak that hangs would be
    // called without a rest.
    Assert.isTrue(
        fetchTimeout.isPositive()
            && fetchTimeout.compareTo(keyRetryPause) < 0
            && keyRetryPause.compareTo(keyRefreshInterval) <= 0
            && keyRefreshInterval.compareTo(keyCacheTime) < 0,
        () ->
            "walletplatform.identity needs 0 < fetch-timeout < key-retry-pause <= key-refresh-interval"
                + " < key-cache-time, but has %s, %s, %s, %s"
                    .formatted(fetchTimeout, keyRetryPause, keyRefreshInterval, keyCacheTime));
    Assert.isTrue(!clockSkew.isNegative(), "clock-skew must not be negative");
  }
}
