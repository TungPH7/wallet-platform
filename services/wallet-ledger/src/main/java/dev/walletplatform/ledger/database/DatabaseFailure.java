package dev.walletplatform.ledger.database;

import java.net.SocketTimeoutException;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.util.StringUtils;

/** What went wrong in a call to the database, as far as the caller has to know. */
public enum DatabaseFailure {
  /** The answer did not come in time. A transfer may have been written all the same. */
  TIMEOUT,
  /** No connection, or a connection that broke. */
  UNAVAILABLE,
  /** Anything else, also a failure that has nothing to do with the database. */
  OTHER;

  /** SQLSTATE query_canceled: what statement_timeout ends with. */
  private static final String QUERY_CANCELED = "57014";

  /** SQLSTATE connection_does_not_exist: the driver was used after it closed the connection. */
  private static final String CONNECTION_CLOSED = "08003";

  /** Class 08 is connection failures. The others: server shutting down, starting, or full. */
  private static final Set<String> NO_CONNECTION = Set.of("57P01", "57P02", "57P03", "53300");

  public static DatabaseFailure of(Throwable failure) {
    var errors = new ArrayList<SQLException>();
    var socketTimeout = false;
    for (var cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof SQLException error) {
        errors.add(error);
      }
      // Only below an error of the driver: a client that sends its request too slowly is not meant.
      socketTimeout |= !errors.isEmpty() && cause instanceof SocketTimeoutException;
    }
    if (socketTimeout
        || errors.stream().anyMatch(e -> QUERY_CANCELED.equals(e.getSQLState()))
        || errors.stream().anyMatch(DatabaseFailure::isSlowCheck)) {
      return TIMEOUT;
    }
    if (errors.stream().anyMatch(DatabaseFailure::isConnectionFailure)) {
      return UNAVAILABLE;
    }
    // The pool had no connection to give in time, and none of them failed.
    return isPoolTimeout(errors) ? TIMEOUT : OTHER;
  }

  /**
   * The pool asked an idle connection whether it still works, and got no answer before its time was
   * up. The driver closes the connection then and keeps the timeout to itself, so all that is left
   * is this state. When the server is really gone, the state is that of the failed new connection.
   */
  private static boolean isSlowCheck(SQLException error) {
    return error instanceof SQLTransientConnectionException
        && CONNECTION_CLOSED.equals(error.getSQLState());
  }

  private static boolean isConnectionFailure(SQLException error) {
    var state = error.getSQLState();
    return StringUtils.hasText(state) && (state.startsWith("08") || NO_CONNECTION.contains(state));
  }

  private static boolean isPoolTimeout(List<SQLException> errors) {
    return errors.stream().anyMatch(SQLTransientConnectionException.class::isInstance);
  }
}
