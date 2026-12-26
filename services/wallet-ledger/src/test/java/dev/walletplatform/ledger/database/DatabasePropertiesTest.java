package dev.walletplatform.ledger.database;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class DatabasePropertiesTest {

  private static final Duration OK = Duration.ofSeconds(1);

  /** Zero would switch a limit off, and the driver would cut a fraction of a second off. */
  @Test
  void limitsThatWouldNotWorkAreRefused() {
    for (var limit : new Duration[] {null, Duration.ZERO, Duration.ofNanos(1), OK.negated()}) {
      assertThatIllegalArgumentException()
          .isThrownBy(() -> new DatabaseProperties(limit, OK))
          .withMessageContaining("statement-timeout");
    }
    for (var limit : new Duration[] {null, Duration.ZERO, Duration.ofMillis(1_500), OK.negated()}) {
      assertThatIllegalArgumentException()
          .isThrownBy(() -> new DatabaseProperties(OK, limit))
          .withMessageContaining("socket-timeout");
    }
  }
}
