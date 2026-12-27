package dev.walletplatform.ledger.outbox;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

/**
 * Settings of the relay that sends the outbox to Kafka.
 *
 * @param topic where the events go
 * @param pollInterval the pause between the end of one cycle and the start of the next
 * @param batchSize the most rows that one cycle sends
 * @param sendTimeout how long one send may take, until Kafka has confirmed it
 */
@ConfigurationProperties("walletplatform.outbox")
record OutboxProperties(String topic, Duration pollInterval, int batchSize, Duration sendTimeout) {

  OutboxProperties {
    Assert.hasText(topic, "walletplatform.outbox.topic must be set");
    requireMilliseconds(pollInterval, "poll-interval");
    Assert.isTrue(batchSize > 0, "walletplatform.outbox.batch-size must be at least 1");
    requireMilliseconds(sendTimeout, "send-timeout");
    // Kafka holds its time limits in an int.
    Assert.isTrue(
        sendTimeout.toMillis() <= Integer.MAX_VALUE,
        "walletplatform.outbox.send-timeout is too long");
  }

  private static void requireMilliseconds(Duration value, String name) {
    Assert.isTrue(
        value != null && value.toMillis() > 0,
        () -> "walletplatform.outbox." + name + " must be at least one millisecond");
  }
}
