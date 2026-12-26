package dev.walletplatform.ledger.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import org.junit.jupiter.api.Test;

/** The kinds of failure that no test can cause at will; DatabaseLimitsTest causes the others. */
class DatabaseFailureTest {

  @Test
  void eachFailureHasItsKind() {
    assertKind(new SQLException("canceling statement", "57014"), DatabaseFailure.TIMEOUT);
    assertKind(
        new SQLException("I/O error", "08006", new SocketTimeoutException()),
        DatabaseFailure.TIMEOUT);
    assertKind(
        new SQLTransientConnectionException(
            "pool", "08003", new SQLException("This connection has been closed", "08003")),
        DatabaseFailure.TIMEOUT);
    assertKind(
        new SQLTransientConnectionException("pool is busy", (String) null),
        DatabaseFailure.TIMEOUT);
    assertKind(
        new SQLTransientConnectionException(
            "pool", "08001", new SQLException("refused", "08001", new ConnectException())),
        DatabaseFailure.UNAVAILABLE);
    for (var state : new String[] {"08003", "08006", "57P01", "57P02", "57P03", "53300"}) {
      assertKind(new SQLException("gone", state), DatabaseFailure.UNAVAILABLE);
    }
    assertKind(new SQLException("deadlock", "40P01"), DatabaseFailure.OTHER);
    assertKind(new SQLException("no state"), DatabaseFailure.OTHER);
    // A slow client, not a slow database.
    assertKind(new SocketTimeoutException(), DatabaseFailure.OTHER);
  }

  private static void assertKind(Exception cause, DatabaseFailure kind) {
    assertThat(DatabaseFailure.of(new IllegalStateException(cause))).isEqualTo(kind);
  }
}
