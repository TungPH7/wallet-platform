package dev.walletplatform.ledger.database;

import static dev.walletplatform.ledger.LedgerClient.caller;
import static dev.walletplatform.ledger.LedgerClient.transferBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import dev.walletplatform.ledger.LedgerClient;
import dev.walletplatform.ledger.LedgerClient.Answer;
import dev.walletplatform.ledger.LedgerDatabase;
import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.posting.LedgerPostingService;
import dev.walletplatform.ledger.posting.TestLedger;
import dev.walletplatform.ledger.posting.TestLedger.Wallet;
import dev.walletplatform.testsupport.LatencyProxy;
import java.sql.SQLException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.TransactionExecution;
import org.springframework.transaction.TransactionExecutionListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The two time limits of the calls to PostgreSQL, with a proxy between the application and the
 * database. One limit at a time is set to one second.
 */
@ExtendWith(OutputCaptureExtension.class)
class DatabaseLimitsTest {

  private static final String STATEMENT_LIMIT = "--walletplatform.database.statement-timeout=1s";
  private static final String SOCKET_LIMIT = "--walletplatform.database.socket-timeout=1s";
  private static final Duration LIMIT = Duration.ofSeconds(1);
  private static final Duration LONGEST_ANSWER = Duration.ofMillis(1_500);
  private static final Duration DELAY = Duration.ofSeconds(3);

  /** Longer than the half second after which the pool checks a connection before it is used. */
  private static final Duration IDLE = Duration.ofSeconds(1);

  private static LatencyProxy proxy;

  private final LedgerDatabase database = LedgerPostgres.shared().newDatabase();
  private final JdbcClient observer = database.asApp();

  /** Runs once, after the last statement of the next transaction and before its COMMIT. */
  private final AtomicReference<Runnable> beforeCommit = new AtomicReference<>();

  private ConfigurableApplicationContext application;
  private LedgerClient client;
  private TestLedger ledger;
  private Wallet sender;
  private Wallet recipient;

  @BeforeAll
  static void startProxy() {
    proxy = LedgerPostgres.shared().startProxy();
  }

  @AfterAll
  static void stopProxy() {
    proxy.close();
  }

  @AfterEach
  void stop() {
    proxy.reset();
    client.close();
    application.close();
  }

  private void start(String setting) {
    application = database.through(proxy).startWebApplication(this::addTestBeans, setting);
    client = new LedgerClient(application);
    ledger =
        new TestLedger(
            application.getBean(LedgerPostingService.class), application.getBean(JdbcClient.class));
    sender = ledger.openWallet(1_000);
    recipient = ledger.openWallet(0);
    // The first calls of a process also load classes, which is not what the limits are about.
    assertThat(transfer("warm-up").status()).isEqualTo(201);
    assertThat(client.wallet(null).status()).isEqualTo(401);
  }

  private void addTestBeans(GenericApplicationContext context) {
    LedgerClient.addCallerFilter(context);
    context.registerBean(
        TransactionExecutionListener.class,
        () ->
            new TransactionExecutionListener() {
              @Override
              public void beforeCommit(TransactionExecution transaction) {
                var action = beforeCommit.getAndSet(null);
                if (action != null) {
                  action.run();
                }
              }
            });
  }

  @Test
  void lockWaitBeyondStatementTimeoutReturnsDependencyTimeout() {
    start(STATEMENT_LIMIT);
    var before = ledger.contents();
    var other =
        new TransactionTemplate(
            new JdbcTransactionManager(application.getBean(javax.sql.DataSource.class)));

    other.executeWithoutResult(status -> {
      application
          .getBean(JdbcClient.class)
          .sql("SELECT 1 FROM account_balance WHERE account_id = :id FOR UPDATE")
          .param("id", sender.id())
          .query(Integer.class)
          .single();
      assertTimedOut(transfer("K"), LONGEST_ANSWER);
    });

    assertThat(ledger.contents()).isEqualTo(before);
    // The connection is still good and holds nothing: the same key goes through.
    assertThat(transfer("K").status()).isEqualTo(201);
  }

  /** Another transfer holds the key, not the balance. The log tells of it without key and note. */
  @Test
  void waitForTheKeyIsLimitedToo(CapturedOutput output) {
    start(STATEMENT_LIMIT);
    var transaction =
        new TransactionTemplate(
            new JdbcTransactionManager(application.getBean(javax.sql.DataSource.class)));

    transaction.executeWithoutResult(status -> {
      application
          .getBean(JdbcClient.class)
          .sql(
              """
              INSERT INTO ledger_transaction
                (id, tenant_id, kind, initiator_subject, idempotency_key, request_hash)
              VALUES (gen_random_uuid(), :tenant, 'TRANSFER', :initiator, 'private-key', 'hash')
              """)
          .param("tenant", ledger.tenant)
          .param("initiator", sender.owner())
          .update();
      assertTimedOut(
          client.transfer(
              caller(ledger, sender),
              "private-key",
              transferBody(recipient.number(), 150, "private-note")));
      status.setRollbackOnly();
    });

    assertThat(transfer("private-key").status()).isEqualTo(201);
    assertThat(output.getAll())
        .contains("A call to the database took too long")
        .doesNotContain("private-key", "private-note", recipient.number());
  }

  @Test
  void slowDatabaseReturnsDependencyTimeoutWithinConfiguredTime() {
    start(SOCKET_LIMIT);
    var before = contentsWithoutProxy();

    // The connection was used a moment ago, so the pool hands it out without a check.
    assertThat(client.wallet(caller(ledger, sender)).status()).isEqualTo(200);
    proxy.delayAnswers(DELAY);
    assertTimedOut(transfer("K"), LONGEST_ANSWER);

    assertThat(contentsWithoutProxy()).isEqualTo(before);
    proxy.reset();
    assertThat(transfer("K").status()).isEqualTo(201);
  }

  /** The pool checks a connection that was idle for half a second. The check is slow as well. */
  @Test
  void slowDatabaseIsNoticedOnIdleConnectionsInTheSameTime() throws InterruptedException {
    start(SOCKET_LIMIT);
    var before = contentsWithoutProxy();

    Thread.sleep(IDLE);
    proxy.delayAnswers(DELAY);
    assertTimedOut(transfer("K"));
    assertTimedOut(client.wallet(caller(ledger, sender)));

    assertThat(contentsWithoutProxy()).isEqualTo(before);
  }

  /**
   * The server gets the COMMIT and does it, but its answer comes too late. The client is told of a
   * timeout although the money has moved. Its retry gets the transfer and moves nothing.
   */
  @Test
  void transferThatCommittedBeforeTheTimeoutIsReplayed_IT16() {
    start(SOCKET_LIMIT);

    beforeCommit.set(() -> proxy.delayAnswers(DELAY));
    assertTimedOut(transfer("K"));
    assertThat(beforeCommit).hasNullValue();
    assertThat(balanceWithoutProxy(sender)).isEqualTo(1_000 - 2 * 150);

    proxy.reset();
    var retry = transfer("K");
    assertThat(retry.status()).isEqualTo(200);
    assertThat(retry.header("Idempotent-Replayed")).isEqualTo("true");
    assertThat(balanceWithoutProxy(sender)).isEqualTo(1_000 - 2 * 150);
    assertThat(balanceWithoutProxy(recipient)).isEqualTo(2 * 150);
  }

  /** The other half: the COMMIT never reaches the server, so nothing was written. */
  @Test
  void transferCutOffBeforeItsCommitIsWrittenByTheRetry_IT16() throws InterruptedException {
    start(SOCKET_LIMIT);
    var before = contentsWithoutProxy();

    beforeCommit.set(proxy::disconnect);
    var cut = transfer("K");
    assertThat(beforeCommit).hasNullValue();
    assertThat(cut.code()).as(cut.toString()).isEqualTo("UPSTREAM_UNAVAILABLE");
    assertThat(cut.status()).isEqualTo(503);
    assertThat(contentsWithoutProxy()).isEqualTo(before);

    proxy.reset();
    Thread.sleep(IDLE);
    var retry = transfer("K");
    assertThat(retry.status()).as(retry.toString()).isEqualTo(201);
    assertThat(balanceWithoutProxy(sender)).isEqualTo(1_000 - 2 * 150);
    assertThat(balanceWithoutProxy(recipient)).isEqualTo(2 * 150);
  }

  @Test
  void databaseThatIsGoneReturnsUpstreamUnavailable() throws InterruptedException {
    start(SOCKET_LIMIT);

    proxy.disconnect();

    for (var answer : new Answer[] {transfer("K"), client.wallet(caller(ledger, sender))}) {
      assertThat(answer.code()).as(answer.toString()).isEqualTo("UPSTREAM_UNAVAILABLE");
      assertThat(answer.status()).isEqualTo(503);
    }

    // The pool finds its way back without a restart. It checks a connection only when that was idle
    // for half a second, so until then a call may still get one that broke.
    proxy.reset();
    Thread.sleep(IDLE);
    assertThat(transfer("K").status()).isEqualTo(201);
  }

  /** The server adds the whole row to such an error, and errors go to the log. */
  @Test
  void errorOfTheDatabaseDoesNotQuoteTheRow() {
    start(STATEMENT_LIMIT);
    var note = "private-note" + "x".repeat(140);

    assertThatExceptionOfType(DataIntegrityViolationException.class)
        .isThrownBy(() ->
            application
                .getBean(JdbcClient.class)
                .sql(
                    """
                    INSERT INTO ledger_transaction
                      (id, tenant_id, kind, initiator_subject, idempotency_key, request_hash,
                       note)
                    VALUES (gen_random_uuid(), :tenant, 'TRANSFER', 'caller', 'K', 'hash', :note)
                    """)
                .param("tenant", ledger.tenant)
                .param("note", note)
                .update())
        .withMessageContaining("violates check constraint")
        .withMessageNotContaining("private-note");
  }

  /** Neither limit may end a long migration half-way. */
  @Test
  void migrationsHaveNoTimeLimit() throws SQLException {
    start(STATEMENT_LIMIT);

    var app = application.getBean(JdbcClient.class).sql("SHOW statement_timeout");
    assertThat(app.query(String.class).single()).isEqualTo("1s");
    try (var connection =
        application.getBean(Flyway.class).getConfiguration().getDataSource().getConnection()) {
      assertThat(connection.getNetworkTimeout()).isZero();
      try (var statement = connection.createStatement();
          var row =
              statement.executeQuery("SELECT current_user, current_setting('statement_timeout')")) {
        row.next();
        assertThat(row.getString(1)).isEqualTo("ledger_migration");
        assertThat(row.getString(2)).isEqualTo("0");
      }
    }
  }

  private Answer transfer(String key) {
    return client.transfer(
        caller(ledger, sender), key, transferBody(recipient.number(), 150, null));
  }

  /** At least the limit, and before the answer of a slow database would have come. */
  private static void assertTimedOut(Answer answer) {
    assertTimedOut(answer, DELAY);
  }

  private static void assertTimedOut(Answer answer, Duration longest) {
    assertThat(answer.code()).as(answer.toString()).isEqualTo("DEPENDENCY_TIMEOUT");
    assertThat(answer.status()).isEqualTo(503);
    assertThat(answer.time()).isBetween(LIMIT, longest);
  }

  private TestLedger.Contents contentsWithoutProxy() {
    return ledger.contents(observer);
  }

  private long balanceWithoutProxy(Wallet wallet) {
    return observer
        .sql("SELECT balance FROM account_balance WHERE account_id = :id")
        .param("id", wallet.id())
        .query(Long.class)
        .single();
  }
}
