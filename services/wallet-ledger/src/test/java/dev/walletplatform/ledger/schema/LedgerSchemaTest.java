package dev.walletplatform.ledger.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.walletplatform.ledger.LedgerDatabase;
import dev.walletplatform.ledger.LedgerPostgres;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The rules that the database itself enforces. Rows are inserted with the application account. */
class LedgerSchemaTest {

  private static final String INSUFFICIENT_PRIVILEGE = "42501";
  private static final String UNIQUE_VIOLATION = "23505";
  private static final String FOREIGN_KEY_VIOLATION = "23503";
  private static final String CHECK_VIOLATION = "23514";

  /** SQLSTATE restrict_violation, which the trigger function raises. */
  private static final String REJECTED_BY_TRIGGER = "23001";

  private static final List<String> LEDGER_TABLES = List.of("ledger_entry", "ledger_transaction");

  private static LedgerDatabase database;
  private static JdbcClient app;

  /** Every test has tenants of its own, so tests do not see the rows of each other. */
  private final String tenant = "tenant-" + UUID.randomUUID();

  private final String otherTenant = "tenant-" + UUID.randomUUID();

  @BeforeAll
  static void migrate() {
    database = LedgerPostgres.shared().newDatabase();
    database.migrate();
    app = database.asApp();
  }

  @Test
  void migrationsApplyOnEmptyDatabase() {
    var tables =
        app.sql("SELECT tablename FROM pg_tables WHERE schemaname = 'public'")
            .query(String.class)
            .list();
    assertThat(tables)
        .containsExactlyInAnyOrder(
            "flyway_schema_history",
            "account",
            "ledger_transaction",
            "ledger_entry",
            "account_balance",
            "outbox_event");

    var failed =
        database
            .asMigration()
            .sql("SELECT count(*) FROM flyway_schema_history WHERE NOT success")
            .query(Long.class)
            .single();
    assertThat(failed).isZero();
  }

  @Test
  void everyTableHasTenant() {
    var withoutTenant =
        app.sql(
                """
                SELECT tablename FROM pg_tables t
                WHERE schemaname = 'public' AND tablename <> 'flyway_schema_history'
                  AND NOT EXISTS (
                    SELECT FROM pg_attribute a
                    WHERE a.attrelid = tablename::regclass
                      AND a.attname = 'tenant_id' AND a.attnotnull)
                """)
            .query(String.class)
            .list();
    assertThat(withoutTenant).isEmpty();
  }

  @Test
  void ledgerEntryCannotBeUpdatedOrDeleted_IT18() {
    insertEntry(tenant, 100);

    for (var table : LEDGER_TABLES) {
      assertRejected(
          changing(app, "UPDATE %s SET created_at = now()", table),
          INSUFFICIENT_PRIVILEGE,
          "table " + table);
      assertRejected(
          changing(app, "DELETE FROM %s", table), INSUFFICIENT_PRIVILEGE, "table " + table);
      assertRejected(
          changing(app, "TRUNCATE %s CASCADE", table), INSUFFICIENT_PRIVILEGE, "table " + table);
    }
  }

  /** Every right the account has, also through PUBLIC. A right that is not listed here fails. */
  @Test
  void applicationAccountHasOnlyTheRightsItNeeds() {
    var rights =
        app.sql(
                """
                SELECT c.relname || ': ' || p FROM pg_class c,
                  unnest(ARRAY['SELECT', 'INSERT', 'UPDATE', 'DELETE', 'TRUNCATE', 'REFERENCES',
                    'TRIGGER', 'MAINTAIN']) p
                WHERE c.relnamespace = 'public'::regnamespace AND c.relkind = 'r'
                  AND has_table_privilege(c.oid, p)
                UNION ALL
                SELECT c.relname || '.' || a.attname || ': UPDATE' FROM pg_class c
                JOIN pg_attribute a ON a.attrelid = c.oid AND a.attnum > 0 AND NOT a.attisdropped
                WHERE c.relnamespace = 'public'::regnamespace AND c.relkind = 'r'
                  AND has_column_privilege(c.oid, a.attnum, 'UPDATE')
                """)
            .query(String.class)
            .list();

    assertThat(rights)
        .containsExactlyInAnyOrder(
            "account: SELECT",
            "account: INSERT",
            "ledger_transaction: SELECT",
            "ledger_transaction: INSERT",
            "ledger_entry: SELECT",
            "ledger_entry: INSERT",
            "account_balance: SELECT",
            "account_balance: INSERT",
            "account_balance.balance: UPDATE",
            "account_balance.updated_at: UPDATE",
            "outbox_event: SELECT",
            "outbox_event: INSERT",
            "outbox_event.published_at: UPDATE");
  }

  /** SELECT ... FOR UPDATE needs the right to update a column of the table. */
  @Test
  void applicationAccountCanLockOnlyBalancesAndOutboxEvents() {
    for (var table : List.of("account_balance", "outbox_event")) {
      assertThatCode(() -> lockRows(table)).doesNotThrowAnyException();
    }
    for (var table : List.of("account", "ledger_transaction", "ledger_entry")) {
      assertRejected(() -> lockRows(table), INSUFFICIENT_PRIVILEGE, "table " + table);
    }
  }

  @Test
  void ledgerTriggersRejectChangesForMigrationAccount_IT18() {
    insertEntry(tenant, 100);
    var owner = database.asMigration();

    for (var table : LEDGER_TABLES) {
      for (var privilege : List.of("UPDATE", "DELETE")) {
        assertThat(
                owner
                    .sql("SELECT has_table_privilege(:table, :privilege)")
                    .param("table", table)
                    .param("privilege", privilege)
                    .query(Boolean.class)
                    .single())
            .isTrue();
      }
      for (var change :
          List.of("UPDATE %s SET created_at = now()", "DELETE FROM %s", "TRUNCATE %s CASCADE")) {
        assertRejected(
            changing(owner, change, table),
            REJECTED_BY_TRIGGER,
            "table " + table + " is append-only");
      }
    }
  }

  @Test
  void entryAmountMustBePositive() {
    assertRejected(() -> insertEntry(tenant, 0), CHECK_VIOLATION, "ledger_entry_amount_check");
    assertRejected(() -> insertEntry(tenant, -1), CHECK_VIOLATION, "ledger_entry_amount_check");
    assertThatCode(() -> insertEntry(tenant, Long.MAX_VALUE)).doesNotThrowAnyException();
  }

  @Test
  void uniqueKeysIncludeTenant_IT17() {
    insertWallet(tenant, "owner-1", "0000000001");
    insertWallet(otherTenant, "owner-1", "0000000001");
    assertRejected(
        () -> insertWallet(tenant, "owner-2", "0000000001"),
        UNIQUE_VIOLATION,
        "account_wallet_number_key");
    assertRejected(
        () -> insertWallet(tenant, "owner-1", "0000000002"),
        UNIQUE_VIOLATION,
        "account_owner_subject_key");

    insertTransaction(tenant, "TRANSFER", "caller", "key-1", null);
    insertTransaction(otherTenant, "TRANSFER", "caller", "key-1", null);
    insertTransaction(tenant, "TRANSFER", "other-caller", "key-1", null);
    assertRejected(
        () -> insertTransaction(tenant, "TRANSFER", "caller", "key-1", null),
        UNIQUE_VIOLATION,
        "ledger_transaction_idempotency_key");
  }

  @Test
  void transactionCanBeReversedOnlyOnce_IT18() {
    var original = insertTransaction(tenant, "TRANSFER", "caller", "key-1", null);
    insertTransaction(tenant, "TRANSFER", "caller", "key-2", null);

    insertTransaction(tenant, "REVERSAL", "caller", "key-3", original);
    assertRejected(
        () -> insertTransaction(tenant, "REVERSAL", "caller", "key-4", original),
        UNIQUE_VIOLATION,
        "ledger_transaction_reversed_once_key");
  }

  @Test
  void rowsOfTwoTenantsCannotBeLinked() {
    var account = insertWallet(tenant, "owner-1", "0000000001");
    var transaction = insertTransaction(tenant, "TRANSFER", "caller", "key-1", null);
    var foreignAccount = insertWallet(otherTenant, "owner-1", "0000000001");
    var foreignTransaction = insertTransaction(otherTenant, "TRANSFER", "caller", "key-1", null);

    assertRejected(
        () -> insertEntry(tenant, transaction, foreignAccount, 1),
        FOREIGN_KEY_VIOLATION,
        "ledger_entry_account_fkey");
    assertRejected(
        () -> insertEntry(tenant, foreignTransaction, account, 1),
        FOREIGN_KEY_VIOLATION,
        "ledger_entry_transaction_fkey");
    assertRejected(
        () -> insertTransaction(tenant, "REVERSAL", "caller", "key-2", foreignTransaction),
        FOREIGN_KEY_VIOLATION,
        "ledger_transaction_reverses_fkey");
    assertRejected(
        () -> insertBalance(tenant, foreignAccount),
        FOREIGN_KEY_VIOLATION,
        "account_balance_account_fkey");
  }

  @Test
  void outboxSeqIncreasesWithInsertOrder() {
    var first = insertOutboxEvent(UUID.randomUUID());
    var second = insertOutboxEvent(UUID.randomUUID());
    var third = insertOutboxEvent(UUID.randomUUID());

    assertThat(first).isLessThan(second);
    assertThat(second).isLessThan(third);
  }

  @Test
  void outboxEventIdIsUnique() {
    var eventId = UUID.randomUUID();
    insertOutboxEvent(eventId);

    assertRejected(() -> insertOutboxEvent(eventId), UNIQUE_VIOLATION, "outbox_event_event_id_key");
  }

  private static void lockRows(String table) {
    app.sql("SELECT 1 FROM %s FOR UPDATE".formatted(table)).query(Integer.class).list();
  }

  private static ThrowingCallable changing(JdbcClient client, String statement, String table) {
    return () -> client.sql(statement.formatted(table)).update();
  }

  /** The database refused with this SQLSTATE and a message that holds the text. */
  private static void assertRejected(ThrowingCallable change, String sqlState, String text) {
    assertThatThrownBy(change)
        .rootCause()
        .isInstanceOf(PSQLException.class)
        .hasMessageContaining(text)
        .extracting(error -> ((SQLException) error).getSQLState())
        .isEqualTo(sqlState);
  }

  private UUID insertWallet(String tenantId, String owner, String walletNumber) {
    var id = UUID.randomUUID();
    app.sql(
            """
            INSERT INTO account
              (id, tenant_id, type, owner_subject, wallet_number, currency, allow_negative)
            VALUES (:id, :tenant, 'USER_WALLET', :owner, :number, 'VND', false)
            """)
        .param("id", id)
        .param("tenant", tenantId)
        .param("owner", owner)
        .param("number", walletNumber)
        .update();
    return id;
  }

  private UUID insertTransaction(
      String tenantId, String kind, String initiator, String key, UUID reverses) {
    var id = UUID.randomUUID();
    app.sql(
            """
            INSERT INTO ledger_transaction
              (id, tenant_id, kind, initiator_subject, idempotency_key, request_hash,
               reverses_transaction_id)
            VALUES (:id, :tenant, :kind, :initiator, :key, 'hash', :reverses::uuid)
            """)
        .param("id", id)
        .param("tenant", tenantId)
        .param("kind", kind)
        .param("initiator", initiator)
        .param("key", key)
        .param("reverses", reverses)
        .update();
    return id;
  }

  /** An entry with a wallet and a transaction of its own. */
  private void insertEntry(String tenantId, long amount) {
    var walletNumber =
        "%010d".formatted(Math.floorMod(UUID.randomUUID().hashCode(), 1_000_000_000));
    var account = insertWallet(tenantId, "owner-" + walletNumber, walletNumber);
    var transaction =
        insertTransaction(tenantId, "TRANSFER", "caller", "key-" + walletNumber, null);
    insertEntry(tenantId, transaction, account, amount);
  }

  private void insertEntry(String tenantId, UUID transaction, UUID account, long amount) {
    app.sql(
            """
            INSERT INTO ledger_entry (id, tenant_id, transaction_id, account_id, direction, amount)
            VALUES (:id, :tenant, :transaction, :account, 'DEBIT', :amount)
            """)
        .param("id", UUID.randomUUID())
        .param("tenant", tenantId)
        .param("transaction", transaction)
        .param("account", account)
        .param("amount", amount)
        .update();
  }

  private void insertBalance(String tenantId, UUID account) {
    app.sql(
            "INSERT INTO account_balance (account_id, tenant_id, balance)"
                + " VALUES (:account, :tenant, 0)")
        .param("account", account)
        .param("tenant", tenantId)
        .update();
  }

  private long insertOutboxEvent(UUID eventId) {
    return app.sql(
            """
            INSERT INTO outbox_event (id, event_id, tenant_id, event_type, message_key, payload)
            VALUES (:id, :event, :tenant, 'type', 'key', :payload)
            RETURNING seq
            """)
        .param("id", UUID.randomUUID())
        .param("event", eventId)
        .param("tenant", tenant)
        .param("payload", new byte[] {1})
        .query(Long.class)
        .single();
  }
}
