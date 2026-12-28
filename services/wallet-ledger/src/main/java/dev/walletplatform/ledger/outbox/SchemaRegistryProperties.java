package dev.walletplatform.ledger.outbox;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

/**
 * Settings of the schema registry. Only {@link RegistryTransferEventSerializer} uses it.
 *
 * @param url where the registry is; may be empty when it is not used
 * @param requestTimeout how long one call to the registry may take, from the connection to the last
 *     byte of the answer
 */
@ConfigurationProperties("walletplatform.schema-registry")
record SchemaRegistryProperties(String url, Duration requestTimeout) {

  SchemaRegistryProperties {
    // The client of the registry holds its time limits in an int.
    Assert.isTrue(
        requestTimeout != null
            && requestTimeout.toMillis() > 0
            && requestTimeout.toMillis() <= Integer.MAX_VALUE,
        "walletplatform.schema-registry.request-timeout must be between one millisecond and 24 days");
  }
}
