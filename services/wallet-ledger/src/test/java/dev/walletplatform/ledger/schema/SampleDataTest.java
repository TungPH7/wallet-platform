package dev.walletplatform.ledger.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.walletplatform.ledger.LedgerDatabase;
import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.testsupport.RepositoryFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.yaml.snakeyaml.Yaml;

/** The sample data migration. Each test has a database, and so a Flyway history, of its own. */
class SampleDataTest {

  private static final Path SAMPLE_DATA =
      RepositoryFiles.path("test-fixtures/two-tenants/sample-data.yaml");
  private static final String ENABLED = "--walletplatform.sample-data.enabled=true";
  private static final String TENANTS = "--walletplatform.sample-data.tenants=";
  private static final String FILE = "--walletplatform.sample-data.file=";

  private final LedgerDatabase database = LedgerPostgres.shared().newDatabase();
  private final JdbcClient app = database.asApp();

  @Test
  void sampleDataOpensWalletsByDoubleEntry_IT01() throws IOException {
    migrateWithSampleData();

    var expected = openingBalances("alpha");
    assertThat(expected).hasSize(2);
    assertThat(balances("USER_WALLET")).isEqualTo(expected);

    // Each wallet has one OPENING transaction, with a credit of the wallet and an equal debit.
    var openings =
        app.sql(
                """
                SELECT a.owner_subject, count(DISTINCT t.id) AS transactions,
                  sum(e.amount) AS credit,
                  sum((SELECT sum(d.amount) FROM ledger_entry d
                       JOIN account f ON f.id = d.account_id AND f.type = 'SYSTEM_TEST_FUNDS'
                       WHERE d.transaction_id = t.id AND d.direction = 'DEBIT')) AS debit
                FROM ledger_entry e
                JOIN account a ON a.id = e.account_id AND a.type = 'USER_WALLET'
                JOIN ledger_transaction t ON t.id = e.transaction_id AND t.kind = 'OPENING'
                WHERE e.direction = 'CREDIT'
                GROUP BY a.owner_subject
                """)
            .query(Opening.class)
            .list();
    assertThat(openings)
        .containsExactlyInAnyOrderElementsOf(
            expected.entrySet().stream()
                .map(e -> new Opening(e.getKey(), 1, e.getValue(), e.getValue()))
                .toList());
    assertThat(count("ledger_transaction")).isEqualTo(2);
    assertThat(count("ledger_entry")).isEqualTo(4);

    var total = expected.values().stream().mapToLong(Long::longValue).sum();
    assertThat(
            app.sql(
                    """
                    SELECT balance FROM account_balance b
                    JOIN account a ON a.id = b.account_id AND a.type = 'SYSTEM_TEST_FUNDS'
                    """)
                .query(Long.class)
                .list())
        .containsExactly(-total);

    for (var table :
        List.of(
            "account", "account_balance", "ledger_transaction", "ledger_entry", "outbox_event")) {
      assertThat(
              app.sql("SELECT DISTINCT tenant_id FROM " + table + " WHERE tenant_id <> 'alpha'")
                  .query(String.class)
                  .list())
          .as(table)
          .isEmpty();
    }
  }

  @Test
  void sampleDataIsOffByDefault() {
    database.migrate(TENANTS + "alpha", FILE + SAMPLE_DATA);

    assertThat(count("account")).isZero();
  }

  @Test
  void sampleDataFlagChangeOnExistingDatabase() throws IOException {
    database.migrate();
    assertThat(count("account")).isZero();

    // The migration has run, as a step that did nothing, and does not run again.
    assertThatThrownBy(this::migrateWithSampleData)
        .rootCause()
        .hasMessageContaining("alpha")
        .hasMessageContaining("slice.sh down --volumes");
    assertThat(count("account")).isZero();

    database.migrate();
    assertThat(count("account")).isZero();
  }

  @Test
  void sampleDataStaysOnceWhenTheFlagIsSwitchedOffAndOn() throws IOException {
    migrateWithSampleData();
    var loaded = balances("USER_WALLET");

    database.migrate();
    assertThat(balances("USER_WALLET")).isEqualTo(loaded);

    migrateWithSampleData();
    assertThat(balances("USER_WALLET")).isEqualTo(loaded);
    assertThat(count("ledger_transaction")).isEqualTo(2);
  }

  @Test
  void tenantAddedAfterTheMigrationIsReported() {
    migrateWithSampleData();

    assertThatThrownBy(() -> database.migrate(ENABLED, TENANTS + "alpha,beta", FILE + SAMPLE_DATA))
        .rootCause()
        .hasMessageContaining("beta")
        .hasMessageContaining("slice.sh down --volumes");
    assertThat(count("ledger_transaction")).isEqualTo(2);
  }

  @Test
  void everyMissingWalletOfATenantIsReported(@TempDir Path directory) throws IOException {
    migrateWithSampleData();

    for (var walletNumber : List.of("0000000001", "0000000002")) {
      var changed =
          edited(directory, "walletNumber: '" + walletNumber + "'", "walletNumber: '0000000009'");
      assertThatThrownBy(() -> database.migrate(ENABLED, TENANTS + "alpha", FILE + changed))
          .as(walletNumber)
          .rootCause()
          .hasMessageContaining("no wallet 0000000009 of tenant alpha")
          .hasMessageContaining("slice.sh down --volumes");
    }
  }

  @Test
  void walletOfAUserRemovedFromTheFileStays(@TempDir Path directory) throws IOException {
    migrateWithSampleData();
    var loaded = balances("USER_WALLET");
    var content = Files.readString(SAMPLE_DATA);
    var secondUser =
        content.substring(
            content.indexOf("      - id: 9c2d5e7f"), content.indexOf("  - tenantId: beta"));
    var shorter = edited(directory, secondUser, "");

    database.migrate(ENABLED, TENANTS + "alpha", FILE + shorter);

    assertThat(balances("USER_WALLET")).isEqualTo(loaded).hasSize(2);
  }

  @Test
  void tenantRepeatedInTheFileIsRefused(@TempDir Path directory) throws IOException {
    var repeated = edited(directory, "tenantId: beta", "tenantId: alpha");

    assertThatThrownBy(() -> database.migrate(ENABLED, TENANTS + "alpha", FILE + repeated))
        .rootCause()
        .hasMessageContaining(repeated.toString())
        .hasMessageContaining("tenants[1].tenantId")
        .hasMessageContaining("alpha");
  }

  @Test
  void failureLeavesNoPartOfTheSampleData(@TempDir Path directory) throws IOException {
    // The second wallet has the number of the first, which the database rejects.
    var broken = edited(directory, "walletNumber: '0000000002'", "walletNumber: '0000000001'");

    assertThatThrownBy(() -> database.migrate(ENABLED, TENANTS + "alpha", FILE + broken))
        .rootCause()
        .hasMessageContaining("account_wallet_number_key");
    assertThat(count("account")).isZero();
    assertThat(count("ledger_transaction")).isZero();

    migrateWithSampleData();
    assertThat(count("ledger_transaction")).isEqualTo(2);
  }

  @Test
  void walletWithoutOpeningBalanceHasNoTransaction(@TempDir Path directory) throws IOException {
    var file = edited(directory, "openingBalance: 200000", "openingBalance: 0");

    database.migrate(ENABLED, TENANTS + "alpha", FILE + file);

    assertThat(balances("USER_WALLET")).containsValue(0L).hasSize(2);
    assertThat(count("ledger_transaction")).isEqualTo(1);
  }

  /** Such a file does not pass the JSON schema, but the ledger must not depend on that check. */
  @Test
  void openingBalanceAboveTheWalletLimitIsRefused(@TempDir Path directory) throws IOException {
    for (var balance : List.of("9007199254740992", "9007199254740993")) {
      var file = edited(directory, "openingBalance: 200000", "openingBalance: " + balance);
      assertThatThrownBy(() -> database.migrate(ENABLED, TENANTS + "alpha", FILE + file))
          .rootCause()
          .hasMessageContaining(file.toString())
          .hasMessageContaining("tenants[0].users[1].openingBalance");
    }
    // Not even the tables: the file is read before the first migration.
    var tables = app.sql("SELECT count(*) FROM pg_tables WHERE schemaname = 'public'");
    assertThat(tables.query(Long.class).single()).isZero();

    var highest = edited(directory, "openingBalance: 200000", "openingBalance: 9007199254740991");
    database.migrate(ENABLED, TENANTS + "alpha", FILE + highest);
    assertThat(balances("USER_WALLET")).containsValue(9007199254740991L);
  }

  @Test
  void wrongSettingsStopTheStart(@TempDir Path directory) throws IOException {
    assertThatThrownBy(() -> database.migrate(ENABLED, TENANTS + "gamma", FILE + SAMPLE_DATA))
        .rootCause()
        .hasMessageContaining(SAMPLE_DATA.toString())
        .hasMessageContaining("gamma");
    assertThatThrownBy(() -> database.migrate(ENABLED, FILE + SAMPLE_DATA))
        .rootCause()
        .hasMessageContaining("walletplatform.sample-data.tenants");
    assertThatThrownBy(() -> database.migrate(ENABLED, TENANTS + "alpha"))
        .rootCause()
        .hasMessageContaining("walletplatform.sample-data.file");

    var negative = edited(directory, "openingBalance: 200000", "openingBalance: -1");
    assertThatThrownBy(() -> database.migrate(ENABLED, TENANTS + "alpha", FILE + negative))
        .rootCause()
        .hasMessageContaining(negative.toString())
        .hasMessageContaining("tenants[0].users[1].openingBalance");
  }

  private void migrateWithSampleData() {
    database.migrate(ENABLED, TENANTS + "alpha", FILE + SAMPLE_DATA);
  }

  private long count(String table) {
    return app.sql("SELECT count(*) FROM " + table).query(Long.class).single();
  }

  /** Balance by owner. */
  private Map<String, Long> balances(String type) {
    return app
        .sql(
            """
            SELECT a.owner_subject, b.balance FROM account a
            JOIN account_balance b ON b.account_id = a.id AND b.tenant_id = a.tenant_id
            WHERE a.type = :type
            """)
        .param("type", type)
        .query((row, number) -> Map.entry(row.getString(1), row.getLong(2)))
        .list()
        .stream()
        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
  }

  /** What the file says, read without the code under test. */
  private static Map<String, Long> openingBalances(String tenantId) throws IOException {
    Map<String, List<Map<String, Object>>> file = new Yaml().load(Files.readString(SAMPLE_DATA));
    return file.get("tenants").stream()
        .filter(tenant -> tenant.get("tenantId").equals(tenantId))
        .flatMap(tenant -> ((List<?>) tenant.get("users")).stream())
        .map(user -> (Map<?, ?>) user)
        .collect(
            Collectors.toMap(
                user -> (String) user.get("id"),
                user -> ((Number) user.get("openingBalance")).longValue()));
  }

  private static Path edited(Path directory, String text, String replacement) throws IOException {
    var content = Files.readString(SAMPLE_DATA);
    assertThat(content).contains(text);
    return Files.writeString(
        directory.resolve("sample-data.yaml"),
        content.replaceFirst(Pattern.quote(text), replacement));
  }

  record Opening(String ownerSubject, long transactions, long credit, long debit) {}
}
