package dev.walletplatform.ledger.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.walletplatform.contracts.wallet.v1.TransferCompleted;
import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.posting.LedgerPostingService;
import dev.walletplatform.ledger.posting.TestLedger;
import dev.walletplatform.ledger.posting.TestLedger.Wallet;
import dev.walletplatform.ledger.transfer.TransferCommand;
import dev.walletplatform.ledger.transfer.TransferService;
import dev.walletplatform.ledger.web.LedgerException;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** The row that a transfer leaves in the outbox. No Kafka here, and the relay does not run. */
class TransferOutboxTest {

  /** Statements that begin like this fail, as in the tests of the posting. */
  private static final AtomicReference<String> FAILING = new AtomicReference<>();

  private static ConfigurableApplicationContext application;
  private static TransferService service;
  private static JdbcClient client;
  private static TransactionTemplate transaction;

  private TestLedger ledger;
  private OutboxRows outbox;
  private Wallet sender;
  private Wallet recipient;

  @BeforeAll
  static void start() {
    application =
        LedgerPostgres.shared()
            .newDatabase()
            .startApplication(context ->
                context.registerBean(
                    JdbcClient.class,
                    () -> {
                      var real = JdbcClient.create(context.getBean(DataSource.class));
                      return sql -> {
                        var failing = FAILING.get();
                        if (failing != null && sql.stripLeading().startsWith(failing)) {
                          throw new InjectedFailure();
                        }
                        return real.sql(sql);
                      };
                    }));
    service = application.getBean(TransferService.class);
    client = application.getBean(JdbcClient.class);
    transaction = new TransactionTemplate(application.getBean(PlatformTransactionManager.class));
  }

  @AfterAll
  static void stop() {
    application.close();
  }

  @BeforeEach
  void openWallets() {
    ledger = new TestLedger(application.getBean(LedgerPostingService.class), client);
    outbox = new OutboxRows(client, ledger.tenant);
    sender = ledger.openWallet(1_000);
    recipient = ledger.openWallet(0);
  }

  @AfterEach
  void endFailure() {
    FAILING.set(null);
  }

  @Test
  void transferWritesOutboxRowInSameTransaction_IT19() throws Exception {
    // Opening a wallet with money is no transfer.
    assertThat(outbox.all()).isEmpty();

    var result =
        transaction.execute(status -> {
          var written = service.transfer(command("K", 150));
          assertThat(outbox.all()).hasSize(1);
          // Another connection sees neither the transfer nor its event before the commit.
          assertThat(countFromOutside("ledger_transaction WHERE kind = 'TRANSFER' AND")).isZero();
          assertThat(countFromOutside("outbox_event WHERE")).isZero();
          return written;
        });

    assertThat(countFromOutside("ledger_transaction WHERE kind = 'TRANSFER' AND")).isEqualTo(1);
    assertThat(outbox.all()).hasSize(1);
    var row = outbox.all().get(0);
    assertThat(row.eventType()).isEqualTo("walletplatform.wallet.v1.TransferCompleted");
    assertThat(row.messageKey()).isEqualTo(ledger.tenant + ":" + recipient.number());
    assertThat(row.traceParent()).isNull();
    assertThat(row.published()).isFalse();
    var event = TransferCompleted.parseFrom(row.payload());
    assertThat(event.getUnknownFields().asMap()).isEmpty();
    assertThat(event.getEventId()).isEqualTo(row.eventId());
    assertThat(event.getTenantId()).isEqualTo(ledger.tenant);
    assertThat(event.getTransferId()).isEqualTo(result.transferId().toString());
    assertThat(event.getFromWalletNumber()).isEqualTo(sender.number());
    assertThat(event.getToWalletNumber()).isEqualTo(recipient.number());
    assertThat(event.getSenderSubject()).isEqualTo(sender.owner());
    assertThat(event.getRecipientSubject()).isEqualTo(recipient.owner());
    assertThat(event.getAmount()).isEqualTo(150);
    assertThat(event.getCurrency()).isEqualTo("VND");
    assertThat(
            Instant.ofEpochSecond(
                event.getOccurredAt().getSeconds(), event.getOccurredAt().getNanos()))
        .isEqualTo(result.createdAt());
  }

  @Test
  void rolledBackTransferLeavesNoOutboxRow_IT19() {
    var before = ledger.contents();

    // The posting fails after its entries.
    FAILING.set("UPDATE account_balance");
    assertThatThrownBy(() -> service.transfer(command("K", 150)))
        .isInstanceOf(InjectedFailure.class);
    assertThat(outbox.all()).isEmpty();
    assertThat(ledger.contents()).isEqualTo(before);

    // The other way round: without its event there is no transfer either.
    FAILING.set("INSERT INTO outbox_event");
    assertThatThrownBy(() -> service.transfer(command("K", 150)))
        .isInstanceOf(InjectedFailure.class);
    assertThat(ledger.contents()).isEqualTo(before);
    FAILING.set(null);

    // Something fails when the transfer and its row are both written.
    assertThatThrownBy(() ->
            transaction.executeWithoutResult(status -> {
              service.transfer(command("K", 150));
              assertThat(outbox.all()).hasSize(1);
              throw new InjectedFailure();
            }))
        .isInstanceOf(InjectedFailure.class);
    assertThat(outbox.all()).isEmpty();
    assertThat(ledger.contents()).isEqualTo(before);

    // And a transfer that the ledger refuses.
    assertThatThrownBy(() -> service.transfer(command("K", 1_001)))
        .isInstanceOf(LedgerException.class);
    assertThat(outbox.all()).isEmpty();
  }

  @Test
  void replayedTransferWritesNoSecondEvent_IT16() {
    var first = service.transfer(command("K", 150));
    var second = service.transfer(command("K", 150));

    assertThat(second.replayed()).isTrue();
    assertThat(second.transferId()).isEqualTo(first.transferId());
    assertThat(outbox.all()).hasSize(1);
  }

  /** Outside a transaction the row would be committed alone. */
  @Test
  void eventNeedsTheTransactionOfItsTransfer() {
    var writer = application.getBean(OutboxWriter.class);

    assertThatThrownBy(() -> OutboxRows.write(writer, ledger.tenant, recipient.number(), 1))
        .isInstanceOf(IllegalTransactionStateException.class);
    assertThat(outbox.all()).isEmpty();
  }

  private TransferCommand command(String key, long amount) {
    return new TransferCommand(
        ledger.tenant, sender.owner(), key, recipient.number(), amount, "VND", "private note");
  }

  /** Counts rows of the tenant on a connection of its own, as another client would. */
  private long countFromOutside(String tableAndCondition) {
    var newTransaction =
        new TransactionTemplate(application.getBean(PlatformTransactionManager.class));
    newTransaction.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRES_NEW);
    return newTransaction.execute(status ->
        client
            .sql("SELECT count(*) FROM " + tableAndCondition + " tenant_id = :tenant")
            .param("tenant", ledger.tenant)
            .query(Long.class)
            .single());
  }

  private static final class InjectedFailure extends RuntimeException {}
}
