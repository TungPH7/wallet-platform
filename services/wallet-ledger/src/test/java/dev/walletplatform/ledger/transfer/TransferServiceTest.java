package dev.walletplatform.ledger.transfer;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.SampleUsers;
import dev.walletplatform.ledger.posting.LedgerPostingService;
import dev.walletplatform.ledger.posting.TestLedger;
import dev.walletplatform.ledger.posting.TestLedger.Wallet;
import dev.walletplatform.ledger.web.LedgerErrorCode;
import dev.walletplatform.ledger.web.LedgerException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The transfer command on a real database. The pool has the size that the application ships with;
 * the time limits are longer, because a test holds locks while it waits for another thread.
 */
class TransferServiceTest {

  private static final int THREADS = 10;

  /** Decides no result; only turns a hang into a failure. */
  private static final Duration LIMIT = Duration.ofSeconds(60);

  private static ConfigurableApplicationContext application;
  private static TransferService service;
  private static LedgerPostingService posting;
  private static JdbcClient client;
  private static TransactionTemplate transaction;

  private TestLedger ledger;

  @BeforeAll
  static void start() {
    application =
        LedgerPostgres.shared()
            .newDatabase()
            .startApplication(
                SampleUsers.settings(
                    "--walletplatform.database.statement-timeout=" + LIMIT,
                    "--walletplatform.database.socket-timeout=" + LIMIT));
    service = application.getBean(TransferService.class);
    posting = application.getBean(LedgerPostingService.class);
    client = application.getBean(JdbcClient.class);
    transaction = new TransactionTemplate(application.getBean(PlatformTransactionManager.class));
  }

  @AfterAll
  static void stop() {
    application.close();
  }

  @BeforeEach
  void openLedger() {
    ledger = new TestLedger(posting, client);
  }

  @Test
  void transferMovesMoney_IT04() {
    var users = SampleUsers.ofFirstTenant();
    var sender = users.get(0);
    var recipient = users.get(1);
    var amount = 150_000L;

    var result =
        service.transfer(
            new TransferCommand(
                sender.tenantId(),
                sender.id(),
                "sample-transfer",
                recipient.walletNumber(),
                amount,
                "VND",
                "lunch"));

    assertThat(result.replayed()).isFalse();
    assertThat(result.fromWalletNumber()).isEqualTo(sender.walletNumber());
    assertThat(result.toWalletNumber()).isEqualTo(recipient.walletNumber());
    assertThat(result.amount()).isEqualTo(amount);
    assertThat(result.currency()).isEqualTo("VND");
    assertThat(result.note()).isEqualTo("lunch");
    assertThat(balance(sender)).isEqualTo(sender.openingBalance() - amount);
    assertThat(balance(recipient)).isEqualTo(recipient.openingBalance() + amount);
    assertThat(
            client
                .sql(
                    """
                    SELECT t.kind || ' ' || e.direction || ' ' || e.amount || ' ' || a.wallet_number
                    FROM ledger_transaction t
                    JOIN ledger_entry e ON e.transaction_id = t.id
                    JOIN account a ON a.id = e.account_id
                    WHERE t.id = :id
                    """)
                .param("id", result.transferId())
                .query(String.class)
                .list())
        .containsExactlyInAnyOrder(
            "TRANSFER DEBIT %d %s".formatted(amount, sender.walletNumber()),
            "TRANSFER CREDIT %d %s".formatted(amount, recipient.walletNumber()));
  }

  @Test
  void sameKeySameBodyIsReplayed_IT16() {
    var sender = ledger.openWallet(1_000);
    var recipient = ledger.openWallet(0);

    var first = service.transfer(command(sender, "K", recipient, 150));
    var second = service.transfer(command(sender, "K", recipient, 150));

    assertThat(first.replayed()).isFalse();
    assertThat(second.replayed()).isTrue();
    assertThat(second).usingRecursiveComparison().ignoringFields("replayed").isEqualTo(first);
    assertThat(transfers("K")).isEqualTo(1);
    assertThat(ledger.balance(sender.id())).isEqualTo(850);
    ledger.assertBooksBalance();
  }

  /** The balance and the wallets do not matter any more once the key has a transfer. */
  @Test
  void replayNeedsNoMoney_IT16() {
    var sender = ledger.openWallet(150);
    var recipient = ledger.openWallet(0);

    var first = service.transfer(command(sender, "K", recipient, 150));

    assertThat(service.transfer(command(sender, "K", recipient, 150)).transferId())
        .isEqualTo(first.transferId());
  }

  @Test
  void sameKeyDifferentBodyIsRejected() {
    var sender = ledger.openWallet(1_000);
    var recipient = ledger.openWallet(0);
    var other = ledger.openWallet(0);
    service.transfer(command(sender, "K", recipient, 150));
    var before = ledger.contents();

    for (var different :
        List.of(
            command(sender, "K", recipient, 151),
            command(sender, "K", other, 150),
            // Refused for its key even when the new content would be refused for another reason.
            command(sender, "K", sender, 150),
            command(sender, "K", "9999999999", 150, null),
            command(sender, "K", recipient, 5_000),
            command(sender, "K", recipient.number(), 150, ""))) {
      assertRefused(different, LedgerErrorCode.IDEMPOTENCY_KEY_REUSED);
    }
    assertThat(ledger.contents()).isEqualTo(before);
  }

  @Test
  void sameKeyInTwoTenantsIsTwoTransfers_IT17() {
    var other = new TestLedger(posting, client);
    var results = new ArrayList<TransferResult>();
    for (var tenant : List.of(ledger, other)) {
      var sender = tenant.openWallet(1_000);
      var recipient = tenant.openWallet(0);
      results.add(
          service.transfer(
              new TransferCommand(
                  tenant.tenant, sender.owner(), "K", recipient.number(), 150, "VND", null)));
      assertThat(tenant.balance(sender.id())).isEqualTo(850);
    }

    // The same owner, wallet numbers and content in both, so only the tenant tells them apart.
    assertThat(results).noneMatch(TransferResult::replayed);
    assertThat(results.get(0).transferId()).isNotEqualTo(results.get(1).transferId());
  }

  @Test
  void sameKeyOfTwoCallersIsTwoTransfers() {
    var a = ledger.openWallet(1_000);
    var b = ledger.openWallet(1_000);
    var recipient = ledger.openWallet(0);

    assertThat(service.transfer(command(a, "K", recipient, 150)).replayed()).isFalse();
    assertThat(service.transfer(command(b, "K", recipient, 150)).replayed()).isFalse();
    assertThat(ledger.balance(recipient.id())).isEqualTo(300);
  }

  @Test
  void concurrentSameKeyWritesOnce() throws Exception {
    assertWrittenOnceByConcurrentCalls(1_000_000);
  }

  @Test
  void concurrentSameKeyWritesOnceWhenBalanceEqualsAmount_IT16() throws Exception {
    assertWrittenOnceByConcurrentCalls(150_000);
  }

  private void assertWrittenOnceByConcurrentCalls(long openingBalance) throws Exception {
    var amount = 150_000;
    var sender = ledger.openWallet(openingBalance);
    var recipient = ledger.openWallet(0);
    var results = new ArrayList<TransferResult>();
    var together = new CyclicBarrier(THREADS);

    try (var threads = Executors.newFixedThreadPool(THREADS)) {
      var calls = new ArrayList<Future<TransferResult>>();
      for (var i = 0; i < THREADS; i++) {
        calls.add(
            threads.submit(() -> {
              together.await(LIMIT.toSeconds(), SECONDS);
              return service.transfer(command(sender, "K", recipient, amount));
            }));
      }
      for (var call : calls) {
        results.add(call.get(LIMIT.toSeconds(), SECONDS));
      }
    }

    assertThat(results)
        .extracting(TransferResult::transferId)
        .containsOnly(results.get(0).transferId());
    assertThat(results).filteredOn(result -> !result.replayed()).hasSize(1);
    assertThat(transfers("K")).isEqualTo(1);
    assertThat(ledger.balance(sender.id())).isEqualTo(openingBalance - amount);
    ledger.assertBooksBalance();
  }

  /**
   * The second call has read that the key is free before the first one commits, so only the insert
   * can tell it. The test holds the first transaction open until the second waits for it.
   */
  @Test
  void waitingCallReplaysTheFirst_IT16() throws Exception {
    var sender = ledger.openWallet(150);
    var recipient = ledger.openWallet(0);

    try (var threads = Executors.newFixedThreadPool(1)) {
      var calls =
          transaction.execute(status -> {
            var first = service.transfer(command(sender, "K", recipient, 150));
            var second =
                threads.submit(() -> service.transfer(command(sender, "K", recipient, 150)));
            awaitBlocked(1);
            return new Calls(first, second);
          });

      var second = calls.second().get(LIMIT.toSeconds(), SECONDS);
      assertThat(second.replayed()).isTrue();
      assertThat(second.transferId()).isEqualTo(calls.first().transferId());
    }
    assertThat(transfers("K")).isEqualTo(1);
  }

  /** As above, but the second command has another content. */
  @Test
  void waitingCallWithAnotherContentIsRejected() throws Exception {
    var sender = ledger.openWallet(150);
    var recipient = ledger.openWallet(0);

    try (var threads = Executors.newFixedThreadPool(1)) {
      var second =
          transaction.execute(status -> {
            service.transfer(command(sender, "K", recipient, 150));
            var waiting =
                threads.submit(() -> service.transfer(command(sender, "K", recipient, 100)));
            awaitBlocked(1);
            return waiting;
          });

      assertThatThrownBy(() -> second.get(LIMIT.toSeconds(), SECONDS))
          .cause()
          .isInstanceOfSatisfying(
              LedgerException.class,
              e -> assertThat(e.code()).isEqualTo(LedgerErrorCode.IDEMPOTENCY_KEY_REUSED));
    }
    assertThat(ledger.balance(recipient.id())).isEqualTo(150);
  }

  @Test
  void rejectedTransferReleasesTheKey_IT16() {
    // First case: the money arrives, and the same command goes through.
    var sender = ledger.openWallet(100_000);
    var recipient = ledger.openWallet(100_000);
    var command = command(sender, "K", recipient, 150_000);
    assertRefused(command, LedgerErrorCode.INSUFFICIENT_FUNDS);
    service.transfer(command(recipient, "top-up", sender, 100_000));

    assertThat(service.transfer(command).replayed()).isFalse();
    assertThat(transfers("K")).isEqualTo(1);
    assertThat(ledger.balance(sender.id())).isEqualTo(50_000);

    // Second case: the same key with an amount that the wallet has.
    var poorer = ledger.openWallet(100_000);
    assertRefused(command(poorer, "K", recipient, 150_000), LedgerErrorCode.INSUFFICIENT_FUNDS);

    assertThat(service.transfer(command(poorer, "K", recipient, 80_000)).replayed()).isFalse();
    assertThat(ledger.balance(poorer.id())).isEqualTo(20_000);
    ledger.assertBooksBalance();
  }

  @Test
  void concurrentSameKeyRejectedLeavesNoKeyAndNoEntries_IT12() throws Exception {
    var sender = ledger.openWallet(100_000);
    var recipient = ledger.openWallet(0);
    var before = ledger.contents();

    try (var threads = Executors.newFixedThreadPool(2)) {
      // The test holds the balance of the sender. The first call has the key and waits for the
      // balance; the second one waits for the key.
      var calls =
          transaction.execute(status -> {
            client
                .sql("SELECT 1 FROM account_balance WHERE account_id = :id FOR UPDATE")
                .param("id", sender.id())
                .query(Integer.class)
                .single();
            var running = new ArrayList<Future<TransferResult>>();
            for (var i = 1; i <= 2; i++) {
              running.add(
                  threads.submit(() -> service.transfer(command(sender, "K", recipient, 150_000))));
              awaitBlocked(i);
            }
            return running;
          });

      for (var call : calls) {
        assertThatThrownBy(() -> call.get(LIMIT.toSeconds(), SECONDS))
            .cause()
            .isInstanceOfSatisfying(
                LedgerException.class,
                e -> assertThat(e.code()).isEqualTo(LedgerErrorCode.INSUFFICIENT_FUNDS));
      }
    }
    assertThat(transfers("K")).isZero();
    assertThat(ledger.contents()).isEqualTo(before);
  }

  @Test
  void recipientInOtherTenantIsNotFound_IT11() {
    var sender = ledger.openWallet(1_000);
    var other = new TestLedger(posting, client);
    other.openWallet(0);
    var foreign = other.openWallet(0);
    var before = List.of(ledger.contents(), other.contents());

    assertRefused(command(sender, "K", foreign, 150), LedgerErrorCode.WALLET_NOT_FOUND);
    assertThat(List.of(ledger.contents(), other.contents())).isEqualTo(before);
  }

  @Test
  void callerWithoutWalletCannotTransfer() {
    var recipient = ledger.openWallet(0);
    var stranger = new Wallet(UUID.randomUUID(), "stranger", "0000000009");

    assertRefused(command(stranger, "K", recipient, 150), LedgerErrorCode.WALLET_NOT_FOUND);
  }

  @Test
  void transferToOwnWalletIsRejected() {
    var sender = ledger.openWallet(1_000);
    var before = ledger.contents();

    assertRefused(command(sender, "K", sender, 150), LedgerErrorCode.SAME_WALLET);
    assertThat(ledger.contents()).isEqualTo(before);
  }

  @Test
  void insufficientFundsWritesNothing_IT12() {
    var sender = ledger.openWallet(149);
    var recipient = ledger.openWallet(0);
    var before = ledger.contents();

    assertRefused(command(sender, "K", recipient, 150), LedgerErrorCode.INSUFFICIENT_FUNDS);
    assertThat(ledger.contents()).isEqualTo(before);
  }

  @Test
  void recipientBalanceLimitIsEnforced() {
    var sender = ledger.openWallet(1_000);
    var recipient = ledger.openWallet(9_007_199_254_740_891L);
    var before = ledger.contents();

    assertRefused(command(sender, "K", recipient, 101), LedgerErrorCode.BALANCE_LIMIT_EXCEEDED);
    assertThat(ledger.contents()).isEqualTo(before);

    service.transfer(command(sender, "K", recipient, 100));
    assertThat(ledger.balance(recipient.id())).isEqualTo(9_007_199_254_740_991L);
  }

  @Test
  void otherCurrencyIsRejected() {
    var sender = ledger.openWallet(1_000);
    var recipient = ledger.openWallet(0);

    assertRefused(
        new TransferCommand(
            ledger.tenant, sender.owner(), "K", recipient.number(), 150, "USD", null),
        LedgerErrorCode.UNSUPPORTED_CURRENCY);
  }

  private record Calls(TransferResult first, Future<TransferResult> second) {}

  private TransferCommand command(Wallet from, String key, Wallet to, long amount) {
    return command(from, key, to.number(), amount, null);
  }

  private TransferCommand command(Wallet from, String key, String to, long amount, String note) {
    return new TransferCommand(ledger.tenant, from.owner(), key, to, amount, "VND", note);
  }

  private static void assertRefused(TransferCommand command, LedgerErrorCode code) {
    assertThatThrownBy(() -> service.transfer(command))
        .isInstanceOfSatisfying(LedgerException.class, e -> assertThat(e.code()).isEqualTo(code));
  }

  private long transfers(String key) {
    return client
        .sql(
            """
            SELECT count(*) FROM ledger_transaction
            WHERE tenant_id = :tenant AND idempotency_key = :key AND kind = 'TRANSFER'
            """)
        .param("tenant", ledger.tenant)
        .param("key", key)
        .query(Long.class)
        .single();
  }

  private static long balance(SampleUsers.User user) {
    return client
        .sql(
            """
            SELECT b.balance FROM account_balance b JOIN account a ON a.id = b.account_id
            WHERE a.tenant_id = :tenant AND a.owner_subject = :owner
            """)
        .param("tenant", user.tenantId())
        .param("owner", user.id())
        .query(Long.class)
        .single();
  }

  /** Waits until this many connections of the database wait for a lock. */
  private static void awaitBlocked(long connections) {
    await()
        .atMost(LIMIT)
        .pollInterval(Duration.ofMillis(20))
        .until(
            () ->
                client
                    .sql(
                        """
                        SELECT count(*) FROM pg_stat_activity
                        WHERE datname = current_database() AND wait_event_type = 'Lock'
                        """)
                    .query(Long.class)
                    .single(),
            waiting -> waiting == connections);
  }
}
