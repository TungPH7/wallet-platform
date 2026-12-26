package dev.walletplatform.ledger.database;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

/**
 * Time limits of the calls to PostgreSQL.
 *
 * @param statementTimeout how long the server lets one statement run, waiting for locks included
 * @param socketTimeout how long the driver waits for the server to answer. The driver counts in
 *     whole seconds
 */
@ConfigurationProperties("walletplatform.database")
record DatabaseProperties(Duration statementTimeout, Duration socketTimeout) {

  DatabaseProperties {
    Assert.isTrue(
        statementTimeout != null && statementTimeout.toMillis() > 0,
        "walletplatform.database.statement-timeout must be at least one millisecond");
    Assert.isTrue(
        socketTimeout != null
            && socketTimeout.toSeconds() > 0
            && socketTimeout.equals(Duration.ofSeconds(socketTimeout.toSeconds())),
        "walletplatform.database.socket-timeout must be a whole number of seconds, at least one");
  }
}
