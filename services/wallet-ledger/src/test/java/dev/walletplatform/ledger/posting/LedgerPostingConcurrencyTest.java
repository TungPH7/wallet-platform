package dev.walletplatform.ledger.posting;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import dev.walletplatform.ledger.LedgerPostgres;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Postings that run at the same time.
 *
 * <p>Every command opens its database transaction, which takes a connection, and then waits at a
 * barrier until all of them have one. So all of the commands compete in the database at once: with
 * too few connections the barrier is never reached and the test fails. Without the barrier a pool
 * of 10 would let at most 10 commands compete at a time, fewer than the test claims. No limit below
 * decides a result; each only turns a hang into a failure.
 */
class LedgerPostingConcurrencyTest {

  private static final int MOST_COMMANDS = 100;
  private static final Duration LIMIT = Duration.ofSeconds(60);

  /** SQLSTATE deadlock_detected. */
  private static final String DEADLOCK = "40P01";

  private static ConfigurableApplicationContext application;
  private static LedgerPostingService service;
  private static JdbcClient client;
  private static TransactionTemplate transaction;
  private static ExecutorService threads;

  private TestLedger ledger;

  @BeforeAll
  static void start() {
    // Settings of this test only: a connection for each command and one for the test itself.
    application =
        LedgerPostgres.shared()
            .newDatabase()
            .startApplication(
                "--spring.datasource.hikari.maximum-pool-size=" + (MOST_COMMANDS + 1),
                "--spring.datasource.hikari.connection-timeout=" + LIMIT.toMillis(),
                "--spring.datasource.hikari.data-source-properties.options=-c lock_timeout="
                    + LIMIT.toMillis());
    service = application.getBean(LedgerPostingService.class);
    client = application.getBean(JdbcClient.class);
    transaction = new TransactionTemplate(application.getBean(PlatformTransactionManager.class));
    threads = Executors.newFixedThreadPool(MOST_COMMANDS);
  }

  @AfterAll
  static void stop() {
    threads.shutdownNow();
    application.close();
  }

  @BeforeEach
  void openLedger() {
    ledger = new TestLedger(service, client);
  }

  @Test
  void concurrentDebitsNeverOverdraw() throws Exception {
    var wallet = ledger.wallet(1_000);
    var recipient = ledger.wallet(0);

    var errors =
        runTogether(
            IntStream.range(0, 20)
                .<Runnable>mapToObj(
                    i -> () -> service.post(ledger.transfer("key-" + i, wallet, recipient, 100)))
                .toList());

    assertThat(errors)
        .hasSize(10)
        .allSatisfy(error -> assertThat(error).isInstanceOf(InsufficientFundsException.class));
    assertThat(ledger.balance(wallet)).isZero();
    assertThat(ledger.balance(recipient)).isEqualTo(1_000);
    ledger.assertBooksBalance();
  }

  @Test
  void oppositeTransfersDoNotDeadlock() throws Exception {
    var a = ledger.wallet(1_000_000);
    var b = ledger.wallet(1_000_000);
    var commands = new ArrayList<Runnable>();
    for (var i = 0; i < 50; i++) {
      var pair = i;
      commands.add(() -> service.post(ledger.transfer("a-to-b-" + pair, a, b, 1)));
      commands.add(() -> service.post(ledger.transfer("b-to-a-" + pair, b, a, 1)));
    }

    var errors = runTogether(commands);

    assertThat(errors)
        .noneSatisfy(error -> assertThat(sqlState(error)).isEqualTo(DEADLOCK))
        .isEmpty();
    assertThat(ledger.balance(a)).isEqualTo(1_000_000);
    assertThat(ledger.balance(b)).isEqualTo(1_000_000);
    assertThat(ledger.contents().transactions()).isEqualTo(2 + 100);
    ledger.assertBooksBalance();
  }

  @Test
  void concurrentReversalsReverseOnce_IT18() throws Exception {
    var sender = ledger.wallet(1_000);
    var recipient = ledger.wallet(1_000);
    var original = service.post(ledger.transfer("key", sender, recipient, 100)).transactionId();

    var errors =
        runTogether(
            IntStream.range(0, 10)
                .<Runnable>mapToObj(i ->
                    () ->
                        service.reverse(
                            ledger.tenant, original, TestLedger.CALLER, "reversal-" + i))
                .toList());

    assertThat(errors)
        .hasSize(9)
        .allSatisfy(error -> assertThat(error).isInstanceOf(AlreadyReversedException.class));
    assertThat(ledger.balance(sender)).isEqualTo(1_000);
    assertThat(ledger.balance(recipient)).isEqualTo(1_000);
    ledger.assertBooksBalance();
  }

  /** The second command cannot decide before the first ends (0025, point 7). */
  @Test
  void repeatedKeyWaitsAndIsADuplicateWhenTheFirstCommits_IT16() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);

    var second =
        transaction.execute(status -> {
          service.post(ledger.transfer("K", sender, recipient, 100));
          return startAndAwaitBlocked(
              () -> service.post(ledger.transfer("K", sender, recipient, 100)));
        });

    assertThatThrownBy(() -> second.get(LIMIT.toSeconds(), SECONDS))
        .cause()
        .isInstanceOf(DuplicateIdempotencyKeyException.class);
    assertThat(ledger.balance(recipient)).isEqualTo(100);
    ledger.assertBooksBalance();
  }

  @Test
  void repeatedKeyWaitsAndIsPostedWhenTheFirstRollsBack() throws Exception {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);

    var second =
        transaction.execute(status -> {
          service.post(ledger.transfer("K", sender, recipient, 100));
          status.setRollbackOnly();
          return startAndAwaitBlocked(
              () -> service.post(ledger.transfer("K", sender, recipient, 100)));
        });

    second.get(LIMIT.toSeconds(), SECONDS);
    assertThat(ledger.balance(recipient)).isEqualTo(100);
    ledger.assertBooksBalance();
  }

  /**
   * While the lower account is locked by someone else, a posting waits for it without holding the
   * higher one, whatever the order of its lines. Two postings can then never wait for each other.
   */
  @Test
  void balancesAreLockedInTheOrderOfTheAccountIds() throws Exception {
    // The higher one is stored first, so the order of the table is not the wanted order.
    var higher = ledger.wallet(UUID.fromString("f" + randomId().substring(1)), 100);
    var lower = ledger.wallet(UUID.fromString("0" + randomId().substring(1)), 100);

    for (var lines :
        List.of(TestLedger.move(lower, higher, 1), TestLedger.move(higher, lower, 1))) {
      var posting =
          transaction.execute(status -> {
            lock(lower, "");
            var waiting =
                startAndAwaitBlocked(() -> service.post(ledger.transfer(randomId(), lines)));
            // Fails with SQLSTATE 55P03 when the posting holds the row.
            lock(higher, "NOWAIT");
            return waiting;
          });
      posting.get(LIMIT.toSeconds(), SECONDS);
    }
    ledger.assertBooksBalance();
  }

  private static String randomId() {
    return UUID.randomUUID().toString();
  }

  private static void lock(UUID account, String option) {
    client
        .sql("SELECT balance FROM account_balance WHERE account_id = :account FOR UPDATE " + option)
        .param("account", account)
        .query(Long.class)
        .single();
  }

  /** Starts a command on another thread and returns when the database makes it wait for a lock. */
  private static Future<?> startAndAwaitBlocked(Runnable command) {
    var future = threads.submit(command);
    await()
        .atMost(LIMIT)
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
            waiting -> waiting == 1);
    return future;
  }

  /** Runs each command in a database transaction of its own, all at once. Returns the errors. */
  private static List<Throwable> runTogether(List<Runnable> commands) throws Exception {
    var allConnected = new CyclicBarrier(commands.size());
    var running = new ArrayList<Future<?>>();
    for (var command : commands) {
      running.add(
          threads.submit(() -> {
            transaction.executeWithoutResult(status -> {
              awaitAll(allConnected);
              command.run();
            });
          }));
    }
    var errors = new ArrayList<Throwable>();
    for (var command : running) {
      try {
        command.get(2 * LIMIT.toSeconds(), SECONDS);
      } catch (ExecutionException e) {
        errors.add(e.getCause());
      }
    }
    return errors;
  }

  private static void awaitAll(CyclicBarrier barrier) {
    try {
      barrier.await(LIMIT.toSeconds(), SECONDS);
    } catch (Exception e) {
      throw new IllegalStateException("not every command got a database connection in time", e);
    }
  }

  private static String sqlState(Throwable error) {
    return NestedExceptionUtils.getMostSpecificCause(error) instanceof SQLException sql
        ? sql.getSQLState()
        : null;
  }
}
