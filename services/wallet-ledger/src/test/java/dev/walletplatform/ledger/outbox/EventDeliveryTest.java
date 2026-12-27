package dev.walletplatform.ledger.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import dev.walletplatform.ledger.LedgerClient;
import dev.walletplatform.ledger.LedgerKafka;
import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.posting.LedgerPostingService;
import dev.walletplatform.ledger.posting.TestLedger;
import dev.walletplatform.ledger.posting.TestLedger.Wallet;
import dev.walletplatform.ledger.transfer.TransferCommand;
import dev.walletplatform.ledger.transfer.TransferResult;
import dev.walletplatform.ledger.transfer.TransferService;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;

/** From a transfer to its message in Kafka, in the application with the settings it ships with. */
@ExtendWith(OutputCaptureExtension.class)
class EventDeliveryTest {

  /** Far below the time limit of a send: a transfer that waited for Kafka would take longer. */
  private static final Duration LONGEST_ANSWER = Duration.ofMillis(1_500);

  /** Decides no result; only turns a hang into a failure. */
  private static final Duration LIMIT = Duration.ofSeconds(60);

  private static LedgerKafka kafka;
  private static ConfigurableApplicationContext application;
  private static LedgerClient http;
  private static OutboxProperties settings;

  private TestLedger ledger;
  private OutboxRows outbox;
  private TopicReader reader;
  private Wallet sender;
  private Wallet recipient;

  @BeforeAll
  static void start() {
    kafka = LedgerKafka.shared();
    application =
        LedgerPostgres.shared()
            .newDatabase()
            .startWebApplication(LedgerClient::addCallerFilter, kafka.setting());
    http = new LedgerClient(application);
    settings = application.getBean(OutboxProperties.class);
  }

  @AfterAll
  static void stop() {
    http.close();
    application.close();
  }

  @BeforeEach
  void openWallets() {
    var client = application.getBean(JdbcClient.class);
    ledger = new TestLedger(application.getBean(LedgerPostingService.class), client);
    outbox = new OutboxRows(client, ledger.tenant);
    sender = ledger.openWallet(1_000_000);
    recipient = ledger.openWallet(0);
    reader = new TopicReader(kafka, settings.topic());
  }

  @AfterEach
  void closeReader() {
    reader.close();
  }

  @Test
  void defaultSettings() {
    assertThat(settings)
        .isEqualTo(
            new OutboxProperties(
                "wallet.transfer-completed.v1", Duration.ofSeconds(1), 100, Duration.ofSeconds(5)));
  }

  @Test
  void relayPublishesProtobufWithHeaders_IT20() {
    var result = transfer("K", 150);

    var record = reader.await(1, LIMIT, this::isOfThisTest).get(0);

    var row = outbox.all().get(0);
    var event = TopicReader.event(record);
    assertThat(record.key()).isEqualTo(ledger.tenant + ":" + recipient.number());
    assertThat(event.getAllFields()).hasSize(10);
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
    assertThat(TopicReader.header(record, "event-id")).isEqualTo(row.eventId());
    assertThat(TopicReader.header(record, "event-type"))
        .isEqualTo("walletplatform.wallet.v1.TransferCompleted");
    assertThat(record.headers().lastHeader("traceparent")).isNull();
  }

  @Test
  void transferSucceedsWhileKafkaIsDown(CapturedOutput output) throws Exception {
    // The first calls of a process also load classes, which is not what the limit is about.
    transferOverHttp("warm-up");
    reader.await(1, LIMIT, this::isOfThisTest);

    kafka.stop();
    try {
      transferOverHttp("K1");
      // Long enough for a send to run into its time limit and for another cycle to begin.
      Thread.sleep(settings.sendTimeout().plus(settings.pollInterval().multipliedBy(2)));
      transferOverHttp("K2");
      assertThat(outbox.published()).hasSize(1);
      assertThat(outbox.all()).hasSize(3);
    } finally {
      kafka.start();
    }

    var events = reader.await(3, LIMIT, this::isOfThisTest);
    assertThat(events.stream().map(event -> TopicReader.header(event, "event-id")).distinct())
        .containsExactlyElementsOf(outbox.eventIds());
    // The log tells what is wrong, and not who paid whom.
    assertThat(output.getAll())
        .contains("The relay of the outbox stopped its batch")
        .doesNotContain(ledger.tenant);
  }

  @Test
  void publishLatencyStaysWithinPollIntervalPlusSendTimeout() {
    var latencies = new ArrayList<Duration>();
    for (var i = 0; i < 20; i++) {
      var transferId = transfer("K" + i, 100 + i).transferId().toString();
      var returned = System.nanoTime();
      var records =
          reader.await(
              1,
              LIMIT,
              record ->
                  isOfThisTest(record)
                      && TopicReader.event(record).getTransferId().equals(transferId));
      latencies.add(Duration.ofNanos(System.nanoTime() - returned));
      assertThat(TopicReader.header(records.get(0), "event-id"))
          .isEqualTo(outbox.eventIds().get(i));
    }

    latencies.sort(null);
    var median = latencies.get(9).plus(latencies.get(10)).dividedBy(2);
    var longest = latencies.get(19);
    System.out.printf(
        "publish latency of 20 transfers: median %d ms, max %d ms%n",
        median.toMillis(), longest.toMillis());
    assertThat(longest)
        .isLessThanOrEqualTo(settings.pollInterval().plus(settings.sendTimeout()))
        .isLessThanOrEqualTo(Duration.ofSeconds(6));
  }

  private TransferResult transfer(String key, long amount) {
    return application
        .getBean(TransferService.class)
        .transfer(
            new TransferCommand(
                ledger.tenant, sender.owner(), key, recipient.number(), amount, "VND", null));
  }

  private void transferOverHttp(String key) {
    var answer =
        http.transfer(
            LedgerClient.caller(ledger, sender),
            key,
            LedgerClient.transferBody(recipient.number(), 150, null));
    assertThat(answer.status()).as("%s", answer).isEqualTo(201);
    if (!key.equals("warm-up")) {
      assertThat(answer.time()).isLessThanOrEqualTo(LONGEST_ANSWER);
    }
  }

  private boolean isOfThisTest(ConsumerRecord<String, byte[]> record) {
    return record.key().startsWith(ledger.tenant + ":");
  }
}
