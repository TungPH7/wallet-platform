package dev.walletplatform.ledger.sampledata;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Stops the start when the settings ask for sample data that the database does not have. The
 * migration runs once: a database that was made with sample data off, or for fewer tenants, stays
 * as it is.
 */
@Component
@DependsOnDatabaseInitialization
class SampleDataCheck implements InitializingBean {

  private final SampleData sampleData;
  private final JdbcClient client;

  SampleDataCheck(SampleData sampleData, JdbcClient client) {
    this.sampleData = sampleData;
    this.client = client;
  }

  @Override
  public void afterPropertiesSet() {
    for (var wallets : sampleData.walletsByTenant().values()) {
      for (var wallet : wallets) {
        if (!exists(wallet)) {
          throw new IllegalStateException(
              """
              Sample data is on, but the database has no wallet %s of tenant %s for the user %s. \
              Sample data is loaded only when the database is created. Start with a new database: on the \
              local slice, "bash scripts/slice.sh down --volumes" deletes the old one.\
              """
                  .formatted(wallet.walletNumber(), wallet.tenantId(), wallet.ownerSubject()));
        }
      }
    }
  }

  private boolean exists(SampleWallet wallet) {
    return client
        .sql(
            """
            SELECT EXISTS (
              SELECT FROM account
              WHERE tenant_id = :tenant AND owner_subject = :owner AND wallet_number = :walletNumber)
            """)
        .param("tenant", wallet.tenantId())
        .param("owner", wallet.ownerSubject())
        .param("walletNumber", wallet.walletNumber())
        .query(Boolean.class)
        .single();
  }
}
