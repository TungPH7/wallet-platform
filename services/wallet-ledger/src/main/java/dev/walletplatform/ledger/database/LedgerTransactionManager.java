package dev.walletplatform.ledger.database;

import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.JdbcTransactionObjectSupport;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

/**
 * Keeps the reason why a transaction failed when its connection is gone. Spring rolls back after
 * every failure, and on a closed connection the rollback fails as well. That second error would
 * replace the first, and a timeout would look like a fault of this service. PostgreSQL itself rolls
 * back what was open on a connection that ends, so there is nothing left to do.
 */
class LedgerTransactionManager extends JdbcTransactionManager {

  LedgerTransactionManager(DataSource dataSource) {
    super(dataSource);
  }

  @Override
  protected void doRollback(DefaultTransactionStatus status) {
    if (isClosed(status)) {
      logger.debug("No rollback: the connection is closed");
      return;
    }
    super.doRollback(status);
  }

  private static boolean isClosed(DefaultTransactionStatus status) {
    var transaction = (JdbcTransactionObjectSupport) status.getTransaction();
    try {
      return transaction.getConnectionHolder().getConnection().isClosed();
    } catch (SQLException e) {
      return false;
    }
  }
}
