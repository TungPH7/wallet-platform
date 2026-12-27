package dev.walletplatform.ledger.outbox;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class OutboxPropertiesTest {

  private static final Duration SECOND = Duration.ofSeconds(1);

  @Test
  void unusableSettingsStopTheStart() {
    refuse("topic", " ", SECOND, 1, SECOND);
    refuse("poll-interval", "topic", null, 1, SECOND);
    refuse("poll-interval", "topic", Duration.ofNanos(1), 1, SECOND);
    refuse("batch-size", "topic", SECOND, 0, SECOND);
    refuse("send-timeout", "topic", SECOND, 1, null);
    refuse("send-timeout", "topic", SECOND, 1, Duration.ZERO);
    refuse("send-timeout", "topic", SECOND, 1, Duration.ofDays(30));
  }

  private static void refuse(
      String setting, String topic, Duration pollInterval, int batchSize, Duration sendTimeout) {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new OutboxProperties(topic, pollInterval, batchSize, sendTimeout))
        .withMessageContaining("walletplatform.outbox." + setting);
  }
}
