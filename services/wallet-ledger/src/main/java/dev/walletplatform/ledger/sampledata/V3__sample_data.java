package dev.walletplatform.ledger.sampledata;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Component;

/**
 * Migration 3: opens the wallets of the sample data. Each opening balance is an OPENING transaction
 * that debits the test funds of the tenant and credits the wallet.
 *
 * <p>Flyway takes the version and the description from the class name. The migration is always
 * registered, and does nothing when sample data is off: Flyway refuses to start on a database whose
 * history holds a migration that the application no longer has. It runs once, so switching sample
 * data on later has no effect; {@link SampleDataCheck} reports that.
 *
 * <p>It runs on the schema of version 2. Like an SQL migration it must not change once released, so
 * it uses no code of the ledger that later versions may change.
 */
@Component
class V3__sample_data extends BaseJavaMigration {

  private static final String INITIATOR = "system:sample-data";

  private final SampleData sampleData;
  private final String currency;

  V3__sample_data(SampleData sampleData, @Value("${walletplatform.currency}") String currency) {
    this.sampleData = sampleData;
    this.currency = currency;
  }

  /** Flyway runs this in one transaction, so a failure leaves nothing behind. */
  @Override
  public void migrate(Context context) {
    // Flyway owns the connection; the wrapper keeps Spring from closing it.
    var client = JdbcClient.create(new SingleConnectionDataSource(context.getConnection(), true));
    sampleData.walletsByTenant().forEach((tenant, wallets) -> open(client, tenant, wallets));
  }

  private void open(JdbcClient client, String tenantId, List<SampleWallet> wallets) {
    var testFunds = UUID.randomUUID();
    insertAccount(client, testFunds, tenantId, "SYSTEM_TEST_FUNDS", null, null);
    var opened = 0L;
    for (var wallet : wallets) {
      var account = UUID.randomUUID();
      insertAccount(
          client, account, tenantId, "USER_WALLET", wallet.ownerSubject(), wallet.walletNumber());
      insertBalance(client, account, tenantId, wallet.openingBalance());
      // An entry has an amount above zero, so an empty wallet has no opening transaction.
      if (wallet.openingBalance() > 0) {
        var transaction = insertOpening(client, wallet);
        insertEntry(client, tenantId, transaction, testFunds, "DEBIT", wallet.openingBalance());
        insertEntry(client, tenantId, transaction, account, "CREDIT", wallet.openingBalance());
        opened = Math.addExact(opened, wallet.openingBalance());
      }
    }
    insertBalance(client, testFunds, tenantId, -opened);
  }

  private void insertAccount(
      JdbcClient client, UUID id, String tenantId, String type, String owner, String walletNumber) {
    client
        .sql(
            """
            INSERT INTO account
              (id, tenant_id, type, owner_subject, wallet_number, currency, allow_negative)
            VALUES (:id, :tenant, :type, :owner, :walletNumber, :currency, :allowNegative)
            """)
        .param("id", id)
        .param("tenant", tenantId)
        .param("type", type)
        .param("owner", owner)
        .param("walletNumber", walletNumber)
        .param("currency", currency)
        .param("allowNegative", owner == null)
        .update();
  }

  private static void insertBalance(JdbcClient client, UUID account, String tenantId, long amount) {
    client
        .sql(
            "INSERT INTO account_balance (account_id, tenant_id, balance)"
                + " VALUES (:account, :tenant, :balance)")
        .param("account", account)
        .param("tenant", tenantId)
        .param("balance", amount)
        .update();
  }

  private UUID insertOpening(JdbcClient client, SampleWallet wallet) {
    var id = UUID.randomUUID();
    client
        .sql(
            """
            INSERT INTO ledger_transaction
              (id, tenant_id, kind, initiator_subject, idempotency_key, request_hash)
            VALUES (:id, :tenant, 'OPENING', :initiator, :key, :hash)
            """)
        .param("id", id)
        .param("tenant", wallet.tenantId())
        .param("initiator", INITIATOR)
        .param("key", "opening-" + wallet.walletNumber())
        .param("hash", sha256(wallet.walletNumber(), wallet.openingBalance(), currency))
        .update();
    return id;
  }

  private static void insertEntry(
      JdbcClient client,
      String tenantId,
      UUID transaction,
      UUID account,
      String direction,
      long amount) {
    client
        .sql(
            """
            INSERT INTO ledger_entry (id, tenant_id, transaction_id, account_id, direction, amount)
            VALUES (:id, :tenant, :transaction, :account, :direction, :amount)
            """)
        .param("id", UUID.randomUUID())
        .param("tenant", tenantId)
        .param("transaction", transaction)
        .param("account", account)
        .param("direction", direction)
        .param("amount", amount)
        .update();
  }

  private static String sha256(String walletNumber, long amount, String currency) {
    var content = walletNumber + "|" + amount + "|" + currency;
    try {
      var digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(content.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e); // Every Java platform has SHA-256.
    }
  }
}
