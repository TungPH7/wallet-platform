package dev.walletplatform.ledger.posting;

import static dev.walletplatform.ledger.posting.Direction.CREDIT;
import static dev.walletplatform.ledger.posting.Direction.DEBIT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.walletplatform.ledger.LedgerPostgres;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;

/** The service as the application wires it, on real PostgreSQL, with the account ledger_app. */
class LedgerPostingServiceTest {

  private static ConfigurableApplicationContext application;
  private static LedgerPostingService service;
  private static JdbcClient client;
  private static PlatformTransactionManager transactionManager;

  private TestLedger ledger;

  @BeforeAll
  static void start() {
    application = LedgerPostgres.shared().newDatabase().startApplication();
    service = application.getBean(LedgerPostingService.class);
    client = application.getBean(JdbcClient.class);
    transactionManager = application.getBean(PlatformTransactionManager.class);
  }

  @AfterAll
  static void stop() {
    application.close();
  }

  @BeforeEach
  void openLedger() {
    ledger = new TestLedger(service, client);
  }

  @Test
  void postWritesEntriesAndBalancesInOneTransaction_IT13() {
    var sender = ledger.wallet(1_000);
    var recipient = ledger.wallet(50);
    var lines = TestLedger.move(sender, recipient, 300);

    var posted = service.post(ledger.transfer("key", lines));

    assertThat(ledger.balance(sender)).isEqualTo(700);
    assertThat(ledger.balance(recipient)).isEqualTo(350);
    assertThat(ledger.entries(posted.transactionId())).containsExactlyInAnyOrderElementsOf(lines);
    ledger.assertBooksBalance();

    var row = transaction(posted.transactionId());
    assertThat(row)
        .isEqualTo(
            new TransactionRow(
                ledger.tenant, "TRANSFER", TestLedger.CALLER, "key", "hash-key", null, null));
    // xmin is the id of the database transaction that wrote the row.
    assertThat(
            client
                .sql(
                    """
                    SELECT xmin::text FROM ledger_transaction WHERE id = :id
                    UNION SELECT xmin::text FROM ledger_entry WHERE transaction_id = :id
                    UNION SELECT xmin::text FROM account_balance WHERE account_id IN (:accounts)
                    """)
                .param("id", posted.transactionId())
                .param("accounts", List.of(sender, recipient))
                .query(String.class)
                .list())
        .hasSize(1);
    assertThat(
            client
                .sql("SELECT created_at FROM ledger_transaction WHERE id = :id")
                .param("id", posted.transactionId())
                .query(Timestamp.class)
                .single()
                .toInstant())
        .isEqualTo(posted.createdAt());
    // Set by the posting: the same start of the database transaction, not the time of opening.
    assertThat(
            client
                .sql("SELECT updated_at FROM account_balance WHERE account_id IN (:accounts)")
                .param("accounts", List.of(sender, recipient))
                .query(Timestamp.class)
                .list())
        .extracting(Timestamp::toInstant)
        .containsExactly(posted.createdAt(), posted.createdAt());
  }

  @Test
  void overdraftIsRejectedAndNothingIsWritten_IT12() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);

    assertNothingWritten(
        () -> service.post(ledger.transfer("key", sender, recipient, 101)),
        InsufficientFundsException.class);

    // The refused posting did not keep the key (0025, point 7), and all of the money can be spent.
    service.post(ledger.transfer("key", sender, recipient, 100));
    assertThat(ledger.balance(sender)).isZero();
    ledger.assertBooksBalance();
  }

  @Test
  void systemTestFundsMayGoNegative() {
    var wallet = ledger.wallet(0);

    service.post(ledger.transfer("key", ledger.testFunds, wallet, 500));

    assertThat(ledger.balance(ledger.testFunds)).isEqualTo(-500);
    assertThat(ledger.balance(wallet)).isEqualTo(500);
  }

  @Test
  void creditAboveBalanceLimitIsRejected() {
    var wallet = ledger.wallet(9007199254740981L);
    var sender = ledger.wallet(100);

    assertNothingWritten(
        () -> service.post(ledger.transfer("key", sender, wallet, 11)),
        BalanceLimitExceededException.class);

    service.post(ledger.transfer("key", sender, wallet, 10));
    assertThat(ledger.balance(wallet)).isEqualTo(9007199254740991L);
    ledger.assertBooksBalance();
  }

  /** The limit is for user wallets (0025, point 1). */
  @Test
  void testFundsHaveNoBalanceLimit() {
    var wallet = ledger.wallet(1);
    ledger.setBalance(ledger.testFunds, Money.MAX_AMOUNT);

    service.post(ledger.transfer("key", wallet, ledger.testFunds, 1));

    assertThat(ledger.balance(ledger.testFunds)).isEqualTo(Money.MAX_AMOUNT + 1);
  }

  @Test
  void balanceBeyond64BitsIsRefused() {
    var wallet = ledger.wallet(0);
    ledger.setBalance(ledger.testFunds, Long.MIN_VALUE + 5);

    assertNothingWritten(
        () -> service.post(ledger.transfer("key", ledger.testFunds, wallet, 6)),
        ArithmeticException.class);
  }

  /**
   * The error is thrown in the service, between the entries and the balances, and not by the
   * database: PostgreSQL would undo a transaction with a failed statement even when the service
   * asks for a commit.
   */
  @Test
  void failureAfterEntriesRollsEverythingBack_IT14() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var entriesBefore = ledger.contents().entries();
    var entriesAtFailure = new AtomicLong();
    JdbcClient failing =
        sql -> {
          if (sql.stripLeading().startsWith("UPDATE account_balance")) {
            entriesAtFailure.set(ledger.contents().entries());
            throw new InjectedFailure();
          }
          return client.sql(sql);
        };
    var proxy = new ProxyFactory(new LedgerPostingService(failing));
    proxy.setProxyTargetClass(true);
    proxy.addAdvice(
        new TransactionInterceptor(transactionManager, new AnnotationTransactionAttributeSource()));
    var failingService = (LedgerPostingService) proxy.getProxy();

    assertNothingWritten(
        () -> failingService.post(ledger.transfer("key", sender, recipient, 60)),
        InjectedFailure.class);

    assertThat(entriesAtFailure).hasValue(entriesBefore + 2);
    // The key is free again.
    service.post(ledger.transfer("key", sender, recipient, 60));
    assertThat(ledger.balance(recipient)).isEqualTo(60);
  }

  @Test
  void rejectsLinesAcrossTenants() {
    var sender = ledger.wallet(100);
    var other = new TestLedger(service, client);
    var foreign = other.wallet(100);
    var foreignBefore = other.contents();

    assertNothingWritten(
        () -> service.post(ledger.transfer("key", sender, foreign, 10)),
        AccountNotFoundException.class);
    assertNothingWritten(
        () -> service.post(ledger.transfer("key", foreign, sender, 10)),
        AccountNotFoundException.class);

    assertThat(other.contents()).isEqualTo(foreignBefore);
  }

  @Test
  void unknownAccountIsNamed() {
    var sender = ledger.wallet(100);
    var unknown = UUID.randomUUID();

    assertThatThrownBy(() -> service.post(ledger.transfer("key", sender, unknown, 10)))
        .isInstanceOf(AccountNotFoundException.class)
        .hasMessageContaining(unknown.toString())
        .hasMessageNotContaining(sender.toString());
  }

  @Test
  void linesOfOneAccountCountTogether() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var lines =
        List.of(
            new PostingLine(sender, DEBIT, 60),
            new PostingLine(sender, DEBIT, 40),
            new PostingLine(recipient, CREDIT, 60),
            new PostingLine(recipient, CREDIT, 40));

    var posted = service.post(ledger.transfer("key", lines));

    assertThat(ledger.balance(sender)).isZero();
    assertThat(ledger.balance(recipient)).isEqualTo(100);
    assertThat(ledger.entries(posted.transactionId())).containsExactlyInAnyOrderElementsOf(lines);

    // Each debit is covered on its own, but not both.
    var again = ledger.wallet(100);
    assertNothingWritten(
        () ->
            service.post(
                ledger.transfer(
                    "key-2",
                    List.of(
                        new PostingLine(again, DEBIT, 60),
                        new PostingLine(again, DEBIT, 60),
                        new PostingLine(recipient, CREDIT, 120)))),
        InsufficientFundsException.class);
  }

  @Test
  void onlyTheNetEffectOnAnAccountIsChecked() {
    var passThrough = ledger.wallet(0);
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var lines =
        List.of(
            new PostingLine(passThrough, DEBIT, 100),
            new PostingLine(recipient, CREDIT, 100),
            new PostingLine(sender, DEBIT, 100),
            new PostingLine(passThrough, CREDIT, 100));

    var posted = service.post(ledger.transfer("key", lines));

    assertThat(ledger.balance(passThrough)).isZero();
    assertThat(ledger.balance(sender)).isZero();
    assertThat(ledger.balance(recipient)).isEqualTo(100);
    assertThat(ledger.entries(posted.transactionId())).containsExactlyInAnyOrderElementsOf(lines);
    ledger.assertBooksBalance();
  }

  @Test
  void noteIsStoredWithTheTransaction() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var lines = TestLedger.move(sender, recipient, 1);
    // As long as the database allows, in characters that Java counts as two.
    var note = "😀".repeat(140);

    var with = service.post(ledger.request(TransactionKind.TRANSFER, "key-1", note, lines));
    var without = service.post(ledger.request(TransactionKind.TRANSFER, "key-2", null, lines));

    assertThat(transaction(with.transactionId()).note()).isEqualTo(note);
    assertThat(transaction(without.transactionId()).note()).isNull();
  }

  @Test
  void duplicateKeyIsDetectedBeforeBalanceCheck() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    service.post(ledger.transfer("K", sender, recipient, 100));

    assertNothingWritten(
        () -> service.post(ledger.transfer("K", sender, recipient, 100)),
        DuplicateIdempotencyKeyException.class);
  }

  @Test
  void sameKeyOfAnotherTenantOrCallerIsAnotherPosting_IT17() {
    var other = new TestLedger(service, client);
    var otherSender = other.wallet(100);
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var lines = TestLedger.move(sender, recipient, 10);

    service.post(ledger.transfer("K", lines));
    service.post(other.transfer("K", otherSender, other.testFunds, 10));
    service.post(
        new PostingRequest(
            ledger.tenant, TransactionKind.TRANSFER, "caller-2", "K", "hash", null, null, lines));

    assertThat(ledger.balance(recipient)).isEqualTo(20);
    assertThat(other.balance(otherSender)).isEqualTo(90);
  }

  /** What the transfer command relies on to answer a repeated request. */
  @Test
  void callerCanReadTheFirstTransactionAfterADuplicateKey_IT16() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var first = service.post(ledger.transfer("K", sender, recipient, 10));

    var found =
        new TransactionTemplate(transactionManager)
            .execute(status -> {
              assertThatThrownBy(() -> service.post(ledger.transfer("K", sender, recipient, 10)))
                  .isInstanceOf(DuplicateIdempotencyKeyException.class);
              var existing =
                  client
                      .sql(
                          """
                          SELECT id FROM ledger_transaction
                          WHERE tenant_id = :tenant AND initiator_subject = :caller
                            AND idempotency_key = 'K'
                          """)
                      .param("tenant", ledger.tenant)
                      .param("caller", TestLedger.CALLER)
                      .query(UUID.class)
                      .single();
              service.post(ledger.transfer("K2", sender, recipient, 5));
              return existing;
            });

    assertThat(found).isEqualTo(first.transactionId());
    // The database transaction of the caller was committed, with its second posting.
    assertThat(ledger.balance(recipient)).isEqualTo(15);
  }

  @Test
  void postJoinsTheTransactionOfTheCaller() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var before = ledger.contents();

    new TransactionTemplate(transactionManager)
        .executeWithoutResult(status -> {
          service.post(ledger.transfer("key", sender, recipient, 10));
          status.setRollbackOnly();
        });

    assertThat(ledger.contents()).isEqualTo(before);
  }

  /**
   * The caller's level wins over the one the service declares. Another posting commits after the
   * caller's snapshot was taken: once on the same wallet, once with the same key.
   */
  @ParameterizedTest
  @EnumSource(names = {"REPEATABLE_READ", "SERIALIZABLE"})
  void stricterCallerFailsOnContentionAndMovesNoMoney(Isolation level) {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var caller = new TransactionTemplate(transactionManager);
    caller.setIsolationLevel(level.value());
    var separate = new TransactionTemplate(transactionManager);
    separate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

    for (var key : List.of("first", "second")) {
      // The second round repeats the key of the posting that commits in between.
      var callersKey = key.equals("second") ? key : "another";
      assertThatThrownBy(() ->
              caller.executeWithoutResult(status -> {
                ledger.contents();
                separate.executeWithoutResult(
                    inner -> service.post(ledger.transfer(key, sender, recipient, 10)));
                service.post(ledger.transfer(callersKey, sender, recipient, 10));
              }))
          .rootCause()
          .extracting(error -> ((SQLException) error).getSQLState())
          .isEqualTo("40001");
    }

    // Only the two separate postings.
    assertThat(ledger.balance(recipient)).isEqualTo(20);
    ledger.assertBooksBalance();
  }

  @Test
  void reverseWritesMirrorEntries_IT18() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var original = service.post(ledger.transfer("key", sender, recipient, 30));

    var reversal = reverse(original.transactionId(), "reversal");

    assertThat(ledger.entries(reversal.transactionId()))
        .containsExactlyInAnyOrder(
            new PostingLine(sender, CREDIT, 30), new PostingLine(recipient, DEBIT, 30));
    var row = transaction(reversal.transactionId());
    assertThat(row.kind()).isEqualTo("REVERSAL");
    assertThat(row.reversesTransactionId()).isEqualTo(original.transactionId());
    assertThat(row.idempotencyKey()).isEqualTo("reversal");
    assertThat(ledger.balance(sender)).isEqualTo(100);
    assertThat(ledger.balance(recipient)).isZero();
    // The original stays as it was.
    assertThat(ledger.entries(original.transactionId()))
        .containsExactlyInAnyOrderElementsOf(TestLedger.move(sender, recipient, 30));
    ledger.assertBooksBalance();
  }

  @Test
  void secondReversalIsRejected_IT18() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(100);
    var original = service.post(ledger.transfer("key", sender, recipient, 30)).transactionId();
    reverse(original, "reversal-1");

    assertNothingWritten(() -> reverse(original, "reversal-2"), AlreadyReversedException.class);
  }

  @Test
  void secondReversalWithAKeyOfAnotherTenantOrCallerIsNotADuplicate_IT17() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var original = service.post(ledger.transfer("key", sender, recipient, 30)).transactionId();
    reverse(original, "reversal");
    var other = new TestLedger(service, client);
    service.post(other.transfer("used-by-tenant", other.testFunds, other.wallet(0), 1));
    service.post(
        new PostingRequest(
            ledger.tenant,
            TransactionKind.TRANSFER,
            "caller-2",
            "used-by-caller",
            "hash",
            null,
            null,
            TestLedger.move(sender, recipient, 1)));

    assertNothingWritten(() -> reverse(original, "used-by-tenant"), AlreadyReversedException.class);
    assertNothingWritten(() -> reverse(original, "used-by-caller"), AlreadyReversedException.class);
  }

  @Test
  void callerCanGoOnAfterADuplicateKeyOfAReversal_IT16() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var original = service.post(ledger.transfer("key", sender, recipient, 30)).transactionId();
    reverse(original, "K");

    new TransactionTemplate(transactionManager)
        .executeWithoutResult(status -> {
          assertThatThrownBy(() -> reverse(original, "K"))
              .isInstanceOf(DuplicateIdempotencyKeyException.class);
          service.post(ledger.transfer("K2", sender, recipient, 5));
        });

    // The database transaction of the caller was committed.
    assertThat(ledger.balance(recipient)).isEqualTo(5);
  }

  /** The caller tells the two apart with request_hash, as for a transfer (0025, point 7). */
  @Test
  void reversalWithAUsedKeyIsADuplicate() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var first = service.post(ledger.transfer("key-1", sender, recipient, 10)).transactionId();
    var second = service.post(ledger.transfer("key-2", sender, recipient, 10)).transactionId();
    var reversal = reverse(first, "K").transactionId();

    assertNothingWritten(() -> reverse(first, "K"), DuplicateIdempotencyKeyException.class);
    assertNothingWritten(() -> reverse(second, "K"), DuplicateIdempotencyKeyException.class);

    var otherReversal = reverse(second, "K2").transactionId();
    assertThat(transaction(reversal).requestHash())
        .isNotEqualTo(transaction(otherReversal).requestHash());
  }

  @Test
  void reversalOfAnUnknownOrForeignTransactionIsRejected() {
    var other = new TestLedger(service, client);
    var otherWallet = other.wallet(100);
    var foreign =
        service.post(other.transfer("key", otherWallet, other.testFunds, 10)).transactionId();
    var foreignBefore = other.contents();

    for (var id : List.of(UUID.randomUUID(), foreign)) {
      assertNothingWritten(() -> reverse(id, "reversal"), TransactionNotFoundException.class);
    }
    assertThat(other.contents()).isEqualTo(foreignBefore);
  }

  @Test
  void reversalCannotBeReversed() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var original = service.post(ledger.transfer("key", sender, recipient, 10)).transactionId();
    var reversal = reverse(original, "reversal-1").transactionId();

    assertNothingWritten(
        () -> reverse(reversal, "reversal-2"), TransactionNotReversibleException.class);
  }

  @Test
  void openingCanBeReversed() {
    var wallet = ledger.wallet(100);
    var opening =
        client
            .sql("SELECT id FROM ledger_transaction WHERE tenant_id = :tenant")
            .param("tenant", ledger.tenant)
            .query(UUID.class)
            .single();

    reverse(opening, "reversal");

    assertThat(ledger.balance(wallet)).isZero();
    assertThat(ledger.balance(ledger.testFunds)).isZero();
  }

  @Test
  void reversalKeepsTheBalanceRules() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var original = service.post(ledger.transfer("key", sender, recipient, 30)).transactionId();
    service.post(ledger.transfer("spent", recipient, ledger.testFunds, 1));

    assertNothingWritten(() -> reverse(original, "reversal"), InsufficientFundsException.class);
  }

  /** Lines that a caller chooses could undo something else than the original. */
  @Test
  void reversalIsPostedOnlyThroughReverse() {
    var sender = ledger.wallet(100);
    var recipient = ledger.wallet(0);
    var original = service.post(ledger.transfer("key", sender, recipient, 30)).transactionId();

    assertNothingWritten(
        () ->
            service.post(
                new PostingRequest(
                    ledger.tenant,
                    TransactionKind.REVERSAL,
                    TestLedger.CALLER,
                    "reversal",
                    "hash",
                    original,
                    null,
                    TestLedger.move(recipient, sender, 5))),
        IllegalArgumentException.class);
  }

  private PostedTransaction reverse(UUID transaction, String key) {
    return service.reverse(ledger.tenant, transaction, TestLedger.CALLER, key);
  }

  private void assertNothingWritten(ThrowingCallable posting, Class<? extends Exception> error) {
    var before = ledger.contents();
    assertThatThrownBy(posting).isInstanceOf(error);
    assertThat(ledger.contents()).isEqualTo(before);
  }

  private static TransactionRow transaction(UUID id) {
    return client
        .sql(
            """
            SELECT tenant_id, kind, initiator_subject, idempotency_key, request_hash,
              reverses_transaction_id, note
            FROM ledger_transaction WHERE id = :id
            """)
        .param("id", id)
        .query(TransactionRow.class)
        .single();
  }

  record TransactionRow(
      String tenantId,
      String kind,
      String initiatorSubject,
      String idempotencyKey,
      String requestHash,
      UUID reversesTransactionId,
      String note) {}

  private static final class InjectedFailure extends RuntimeException {}
}
