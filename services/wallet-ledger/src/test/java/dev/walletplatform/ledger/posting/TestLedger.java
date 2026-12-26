package dev.walletplatform.ledger.posting;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * One tenant of its own for one test, with test funds and as many wallets as the test opens. Money
 * gets into a wallet only through the service, so {@link #assertBooksBalance} holds after any test.
 */
public final class TestLedger {

  static final String CALLER = "caller";

  public final String tenant = "tenant-" + UUID.randomUUID();
  final UUID testFunds;

  private final LedgerPostingService service;
  private final JdbcClient client;
  private final AtomicInteger wallets = new AtomicInteger();

  public TestLedger(LedgerPostingService service, JdbcClient client) {
    this.service = service;
    this.client = client;
    this.testFunds = insertAccount(UUID.randomUUID(), "SYSTEM_TEST_FUNDS", null, null);
  }

  /** Opens a wallet, for tests that name it by its number or its owner. */
  public Wallet openWallet(long openingBalance) {
    var id = wallet(openingBalance);
    var number = wallets.get();
    return new Wallet(id, owner(number), walletNumber(number));
  }

  UUID wallet(long openingBalance) {
    return wallet(UUID.randomUUID(), openingBalance);
  }

  UUID wallet(UUID id, long openingBalance) {
    var number = wallets.incrementAndGet();
    insertAccount(id, "USER_WALLET", owner(number), walletNumber(number));
    if (openingBalance > 0) {
      service.post(
          request(
              TransactionKind.OPENING,
              "opening-" + number,
              null,
              move(testFunds, id, openingBalance)));
    }
    return id;
  }

  /** The two lines that move an amount from one account to another. */
  static List<PostingLine> move(UUID from, UUID to, long amount) {
    return List.of(
        new PostingLine(from, Direction.DEBIT, amount),
        new PostingLine(to, Direction.CREDIT, amount));
  }

  PostingRequest transfer(String key, UUID from, UUID to, long amount) {
    return transfer(key, move(from, to, amount));
  }

  PostingRequest transfer(String key, List<PostingLine> lines) {
    return request(TransactionKind.TRANSFER, key, null, lines);
  }

  PostingRequest request(TransactionKind kind, String key, String note, List<PostingLine> lines) {
    return new PostingRequest(tenant, kind, CALLER, key, "hash-" + key, null, note, lines);
  }

  public long balance(UUID account) {
    return client
        .sql("SELECT balance FROM account_balance WHERE account_id = :account")
        .param("account", account)
        .query(Long.class)
        .single();
  }

  void setBalance(UUID account, long balance) {
    client
        .sql("UPDATE account_balance SET balance = :balance WHERE account_id = :account")
        .param("balance", balance)
        .param("account", account)
        .update();
  }

  List<PostingLine> entries(UUID transaction) {
    return client
        .sql(
            """
            SELECT account_id, direction, amount FROM ledger_entry
            WHERE tenant_id = :tenant AND transaction_id = :transaction
            """)
        .param("tenant", tenant)
        .param("transaction", transaction)
        .query(PostingLine.class)
        .list();
  }

  /** Everything the ledger holds for the tenant; equal before and after a refused posting. */
  public Contents contents() {
    return contents(client);
  }

  /** As above, read over another connection. */
  public Contents contents(JdbcClient reader) {
    return reader
        .sql(
            """
            SELECT
              (SELECT count(*) FROM ledger_transaction WHERE tenant_id = :tenant) AS transactions,
              (SELECT count(*) FROM ledger_entry WHERE tenant_id = :tenant) AS entries,
              (SELECT string_agg(account_id || '=' || balance, ' ' ORDER BY account_id)
               FROM account_balance WHERE tenant_id = :tenant) AS balances
            """)
        .param("tenant", tenant)
        .query(Contents.class)
        .single();
  }

  /** Debits equal credits in every transaction, and every balance is the sum of its entries. */
  public void assertBooksBalance() {
    assertThat(
            client
                .sql(
                    """
                    SELECT t.id FROM ledger_transaction t
                    LEFT JOIN ledger_entry e ON e.tenant_id = t.tenant_id AND e.transaction_id = t.id
                    WHERE t.tenant_id = :tenant
                    GROUP BY t.id
                    HAVING count(e.id) < 2
                      OR sum(CASE e.direction WHEN 'CREDIT' THEN e.amount ELSE -e.amount END) <> 0
                    """)
                .param("tenant", tenant)
                .query(UUID.class)
                .list())
        .as("transactions out of balance")
        .isEmpty();
    assertThat(
            client
                .sql(
                    """
                    SELECT b.account_id FROM account_balance b
                    LEFT JOIN ledger_entry e
                      ON e.tenant_id = b.tenant_id AND e.account_id = b.account_id
                    WHERE b.tenant_id = :tenant
                    GROUP BY b.account_id, b.balance
                    HAVING b.balance <> coalesce(
                      sum(CASE e.direction WHEN 'CREDIT' THEN e.amount ELSE -e.amount END), 0)
                    """)
                .param("tenant", tenant)
                .query(UUID.class)
                .list())
        .as("balances that differ from their entries")
        .isEmpty();
  }

  private static String owner(int number) {
    return "owner-" + number;
  }

  private static String walletNumber(int number) {
    return "%010d".formatted(number);
  }

  private UUID insertAccount(UUID id, String type, String owner, String walletNumber) {
    client
        .sql(
            """
            INSERT INTO account
              (id, tenant_id, type, owner_subject, wallet_number, currency, allow_negative)
            VALUES (:id, :tenant, :type, :owner, :number, 'VND', :allowNegative)
            """)
        .param("id", id)
        .param("tenant", tenant)
        .param("type", type)
        .param("owner", owner)
        .param("number", walletNumber)
        .param("allowNegative", owner == null)
        .update();
    client
        .sql(
            "INSERT INTO account_balance (account_id, tenant_id, balance)"
                + " VALUES (:id, :tenant, 0)")
        .param("id", id)
        .param("tenant", tenant)
        .update();
    return id;
  }

  public record Wallet(UUID id, String owner, String number) {}

  public record Contents(long transactions, long entries, String balances) {}
}
