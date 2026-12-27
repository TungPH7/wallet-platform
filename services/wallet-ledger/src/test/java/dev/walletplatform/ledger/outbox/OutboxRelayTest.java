package dev.walletplatform.ledger.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.walletplatform.contracts.wallet.v1.TransferCompleted;
import dev.walletplatform.ledger.LedgerKafka;
import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.posting.LedgerPostingService;
import dev.walletplatform.ledger.posting.TestLedger;
import dev.walletplatform.ledger.posting.TestLedger.Wallet;
import dev.walletplatform.ledger.transfer.TransferCommand;
import dev.walletplatform.ledger.transfer.TransferResult;
import dev.walletplatform.ledger.transfer.TransferService;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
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
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The relay on a real database and a real Kafka. The relay of the application waits for a day; each
 * test makes relays of its own, and runs their cycles by hand unless it is about their timing.
 */
@ExtendWith(OutputCaptureExtension.class)
class OutboxRelayTest {

  private static final Duration SEND_TIMEOUT = Duration.ofSeconds(1);
  private static final Duration LONGEST_FAILED_SEND = Duration.ofMillis(1_500);
  private static final Duration POLL_INTERVAL = Duration.ofSeconds(1);

  /** Decides no result; only turns a hang into a failure. */
  private static final Duration LIMIT = Duration.ofSeconds(60);

  private static LedgerKafka kafka;
  private static ConfigurableApplicationContext application;
  private static JdbcClient client;
  private static OutboxWriter writer;
  private static PlatformTransactionManager transactions;

  private final String tenant = "tenant-" + UUID.randomUUID();
  private final OutboxRows outbox = new OutboxRows(client, tenant);
  private final List<OutboxRelay> relays = new ArrayList<>();
  private TopicReader reader;

  @BeforeAll
  static void start() {
    kafka = LedgerKafka.shared();
    application =
        LedgerPostgres.shared()
            .newDatabase()
            .startApplication(
                kafka.setting(),
                "--walletplatform.outbox.poll-interval=1d",
                "--walletplatform.outbox.send-timeout=" + SEND_TIMEOUT);
    client = application.getBean(JdbcClient.class);
    writer = application.getBean(OutboxWriter.class);
    transactions = application.getBean(PlatformTransactionManager.class);
  }

  @AfterAll
  static void stop() {
    application.close();
  }

  @BeforeEach
  void openReader() {
    reader = new TopicReader(kafka, settings().topic());
  }

  @AfterEach
  void stopRelays() {
    relays.forEach(OutboxRelay::stop);
    reader.close();
    // A relay sends the rows of every tenant, so nothing may be left for the next test.
    client.sql("UPDATE outbox_event SET published_at = now() WHERE published_at IS NULL").update();
  }

  @Test
  void onlyOneRelayIsActiveAtATime() throws Exception {
    write("0000000002", 50);
    var firstKafka = observed();
    var secondKafka = observed();
    // The test holds the first one in a send for longer than the usual limit.
    var first = relay(firstKafka, settings().batchSize(), LIMIT);
    var second = relay(secondKafka);
    var tenthIsBeingSent = new CountDownLatch(1);
    var goOn = new CountDownLatch(1);
    firstKafka.beforeSend =
        eventId -> {
          if (firstKafka.calls.size() == 10) {
            tenthIsBeingSent.countDown();
            awaitLatch(goOn);
          }
        };

    first.start();
    awaitLatch(tenthIsBeingSent);
    second.start();
    Thread.sleep(POLL_INTERVAL.multipliedBy(3));
    assertThat(second.isRunning()).isTrue();
    assertThat(secondKafka.calls).as("sent while the first relay holds the lock").isEmpty();

    var stopping = CompletableFuture.runAsync(first::stop);
    await().atMost(LIMIT).until(() -> !first.isRunning());
    goOn.countDown();
    stopping.get(LIMIT.toSeconds(), TimeUnit.SECONDS);
    var stopped = System.nanoTime();

    await().atMost(LIMIT).until(() -> outbox.published().size() == 50);
    assertThat(Duration.ofNanos(secondKafka.times.get(0) - stopped))
        .as("until the second relay takes over")
        .isLessThanOrEqualTo(POLL_INTERVAL.multipliedBy(2));
    // The first one finished the row it was at, and nothing after it.
    assertThat(firstKafka.calls).isEqualTo(outbox.eventIds().subList(0, 10));
    assertThat(secondKafka.calls).isEqualTo(outbox.eventIds().subList(10, 50));
    assertThat(eventIds(reader.readFor(Duration.ofSeconds(1), this::isOfThisTest)))
        .isEqualTo(outbox.eventIds());
  }

  @Test
  void relaySendsInSeqOrder() {
    write("0000000002", 20);

    relay(observed()).runCycle();

    var records = reader.await(20, LIMIT, this::isOfThisTest);
    assertThat(records)
        .extracting(ConsumerRecord::partition)
        .containsOnly(records.get(0).partition());
    assertThat(records).extracting(ConsumerRecord::offset).isSorted();
    assertThat(eventIds(records)).isEqualTo(outbox.eventIds());
    assertThat(outbox.published()).isEqualTo(outbox.eventIds());
  }

  @Test
  void failedSendStopsTheBatch() {
    write("0000000002", 4);
    var ids = outbox.eventIds();
    var observed = observed();
    var fail = new AtomicBoolean(true);
    observed.beforeSend =
        eventId -> {
          if (eventId.equals(ids.get(1)) && fail.getAndSet(false)) {
            throw new IllegalStateException("injected");
          }
        };
    var relay = relay(observed);

    relay.runCycle();
    assertThat(observed.calls).isEqualTo(ids.subList(0, 2));
    assertThat(outbox.published()).isEqualTo(ids.subList(0, 1));

    relay.runCycle();
    assertThat(observed.calls.subList(2, observed.calls.size())).isEqualTo(ids.subList(1, 4));
    assertThat(outbox.published()).isEqualTo(ids);
    assertThat(eventIds(reader.await(4, LIMIT, this::isOfThisTest))).isEqualTo(ids);
  }

  @Test
  void slowKafkaSendTimesOutAndRowStaysUnpublished() {
    var warm = relay(observed());
    write("0000000002", 1);
    warm.runCycle();
    assertThat(outbox.published()).hasSize(1);
    write("0000000002", 1);
    var ids = outbox.eventIds();
    // The second producer knows nothing of the topic yet, so it waits at another place.
    var newProducers =
        new DefaultKafkaProducerFactory<String, byte[]>(producers().getConfigurationProperties());
    var cold = relay(new ObservedKafka(newProducers));

    try {
      kafka.pause();
      try {
        for (var relay : List.of(warm, cold)) {
          var start = System.nanoTime();
          relay.runCycle();
          assertThat(Duration.ofNanos(System.nanoTime() - start))
              .isBetween(SEND_TIMEOUT.minusMillis(100), LONGEST_FAILED_SEND);
          assertThat(outbox.published()).isEqualTo(ids.subList(0, 1));
        }
      } finally {
        kafka.unpause();
      }

      // One cycle, as soon as Kafka answers again. The reader notices when that is.
      kafka.describe(settings().topic());
      warm.runCycle();
      assertThat(outbox.published()).isEqualTo(ids);
      reader.await(1, LIMIT, record -> TopicReader.header(record, "event-id").equals(ids.get(1)));
    } finally {
      newProducers.destroy();
    }
  }

  /**
   * The relay has a limit of its own. Those of the producer count from other moments, and together
   * they can take longer.
   */
  @Test
  void relayWaitsNoLongerThanItsOwnLimit() throws Exception {
    write("0000000002", 1);
    var observed = observed();
    observed.withholdConfirmations = true;
    var relay = relay(observed);

    var start = System.nanoTime();
    CompletableFuture.runAsync(relay::runCycle).get(LIMIT.toSeconds(), TimeUnit.SECONDS);

    assertThat(Duration.ofNanos(System.nanoTime() - start))
        .isBetween(SEND_TIMEOUT.minusMillis(100), LONGEST_FAILED_SEND);
    assertThat(outbox.published()).isEmpty();
  }

  /**
   * With the defaults of Kafka the producer could deliver an event minutes after the relay has
   * given it up. Two of the limits follow each other, so it can still go on for one more
   * send-timeout.
   */
  @Test
  void limitsOfTheProducerAreTheSendTimeout() {
    var limit = (int) SEND_TIMEOUT.toMillis();
    assertThat(producers().getConfigurationProperties())
        .containsEntry("max.block.ms", limit)
        .containsEntry("request.timeout.ms", limit)
        .containsEntry("delivery.timeout.ms", limit);
  }

  /**
   * An event that cannot be sent holds back all the others, and the warning is the only sign of it.
   * So it names the event, also when Kafka is the one that reports the failure.
   */
  @Test
  void warningNamesTheEventThatKafkaRefuses(CapturedOutput output) {
    var tooLong = "who-paid-whom".repeat(100_000).getBytes(StandardCharsets.UTF_8);
    client
        .sql(
            """
            INSERT INTO outbox_event (id, event_id, tenant_id, event_type, message_key, payload)
            VALUES (:id, :eventId, :tenant, 'type', :key, :payload)
            """)
        .param("id", UUID.randomUUID())
        .param("eventId", UUID.randomUUID())
        .param("tenant", tenant)
        .param("key", tenant + ":0000000002")
        .param("payload", tooLong)
        .update();
    write("0000000002", 1);
    var ids = outbox.eventIds();
    var relay = relay(observed());

    relay.runCycle();
    relay.runCycle();

    assertThat(outbox.published()).isEmpty();
    assertThat(warnings(output))
        .hasSize(2)
        .allSatisfy(
            line -> assertThat(line).contains(ids.get(0)).contains("RecordTooLargeException"));
    assertThat(output.getAll()).doesNotContain(tenant).doesNotContain("who-paid-whom");
  }

  @Test
  void warningNamesTheEventThatCannotBeSerialized(CapturedOutput output) {
    write("0000000002", 2);
    var ids = outbox.eventIds();
    var observed = observed();
    TransferEventSerializer broken =
        payload -> {
          throw new IllegalStateException("no schema");
        };

    relay(observed, broken, settings().batchSize(), settings().sendTimeout()).runCycle();

    assertThat(observed.calls).isEmpty();
    assertThat(outbox.published()).isEmpty();
    assertThat(warnings(output))
        .singleElement()
        .satisfies(line -> assertThat(line).contains(ids.get(0)).contains("no schema"));
    assertThat(output.getAll()).doesNotContain(tenant);
  }

  /** The connection of the relay dies after Kafka has the message and before the row is marked. */
  @Test
  void relayCrashAfterSendRepublishesSameEventId() {
    write("0000000002", 2);
    var ids = outbox.eventIds();
    var crashing = observed();
    crashing.afterSend = eventId -> endSessionOfTheLockHolder();

    relay(crashing).runCycle();
    assertThat(crashing.calls).isEqualTo(ids.subList(0, 1));
    assertThat(outbox.published()).isEmpty();

    // Another relay gets the lock at once and starts with the same row.
    var next = observed();
    relay(next).runCycle();
    assertThat(next.calls).isEqualTo(ids);
    assertThat(outbox.published()).isEqualTo(ids);
    assertThat(eventIds(reader.await(3, LIMIT, this::isOfThisTest)))
        .containsExactly(ids.get(0), ids.get(0), ids.get(1));
  }

  @Test
  void cycleSendsAtMostOneBatch() {
    write("0000000002", 5);
    var relay = relay(observed(), 2, settings().sendTimeout());

    relay.runCycle();
    assertThat(outbox.published()).isEqualTo(outbox.eventIds().subList(0, 2));
    relay.runCycle();
    relay.runCycle();
    assertThat(outbox.published()).hasSize(5);
  }

  /**
   * A row can become visible after a row with a higher number, when it is for another recipient. It
   * is then sent later, not lost.
   */
  @Test
  void rowThatCommitsLateIsSentLate() {
    var observed = observed();
    var relay = relay(observed);
    transaction()
        .executeWithoutResult(status -> {
          OutboxRows.write(writer, tenant, "0000000002", 1);
          // Written and committed by another transaction while this one is open.
          var other = transaction();
          other.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRES_NEW);
          other.executeWithoutResult(inner -> OutboxRows.write(writer, tenant, "0000000003", 1));
          runInAnotherThread(relay);
          assertThat(observed.calls).hasSize(1);
        });
    relay.runCycle();

    var ids = outbox.eventIds();
    assertThat(observed.calls).containsExactly(ids.get(1), ids.get(0));
    assertThat(outbox.published()).isEqualTo(ids);
  }

  /**
   * For one recipient that cannot happen: a transfer gets the number of its event only when it
   * holds the balance of the recipient, so after the commit of the transfer that held it before.
   */
  @Test
  void eventIsNumberedWhenTheTransferBeforeItHasCommitted() throws Exception {
    var ledger = new TestLedger(application.getBean(LedgerPostingService.class), client);
    var service = application.getBean(TransferService.class);
    var recipient = ledger.openWallet(0);
    var early = ledger.openWallet(100);
    var late = ledger.openWallet(100);

    // The transfer of "late" begins first, but has to wait for the balance of the recipient.
    var waiting = new AtomicReference<CompletableFuture<TransferResult>>();
    var first =
        transaction()
            .execute(status -> {
              client
                  .sql("SELECT 1 FROM account_balance WHERE account_id = :id FOR UPDATE")
                  .param("id", recipient.id())
                  .query(Integer.class)
                  .single();
              waiting.set(
                  CompletableFuture.supplyAsync(
                      () -> service.transfer(transferOfOne(ledger, late, "K", recipient))));
              await().atMost(LIMIT).until(OutboxRelayTest::aStatementWaitsForALock);
              return service.transfer(transferOfOne(ledger, early, "K", recipient));
            });
    var second = waiting.get().get(LIMIT.toSeconds(), TimeUnit.SECONDS);

    var transfersInOrderOfTheirEvents = new ArrayList<String>();
    for (var row : new OutboxRows(client, ledger.tenant).all()) {
      transfersInOrderOfTheirEvents.add(TransferCompleted.parseFrom(row.payload()).getTransferId());
    }
    assertThat(transfersInOrderOfTheirEvents)
        .containsExactly(first.transferId().toString(), second.transferId().toString());
  }

  /** The same for many transfers at once, while a relay sends without a pause. */
  @Test
  void eventsOfOneRecipientAreSentInSeqOrderWhileTransfersCompete() throws Exception {
    var ledger = new TestLedger(application.getBean(LedgerPostingService.class), client);
    var service = application.getBean(TransferService.class);
    var recipient = ledger.openWallet(0);
    var observed = observed();
    var relay = relay(observed);
    var rows = new OutboxRows(client, ledger.tenant);
    var senders = 6;
    var each = 15;

    try (var threads = Executors.newFixedThreadPool(senders)) {
      var transfers = new ArrayList<Future<?>>();
      for (var i = 0; i < senders; i++) {
        var sender = ledger.openWallet(1_000);
        transfers.add(
            threads.submit(() -> {
              for (var n = 0; n < each; n++) {
                service.transfer(transferOfOne(ledger, sender, "K" + n, recipient));
              }
            }));
      }
      while (!transfers.stream().allMatch(Future::isDone)) {
        relay.runCycle();
      }
      for (var transfer : transfers) {
        transfer.get();
      }
    }
    relay.runCycle();

    assertThat(rows.eventIds()).hasSize(senders * each);
    assertThat(observed.calls).isEqualTo(rows.eventIds());
    assertThat(
            eventIds(
                reader.await(
                    senders * each, LIMIT, record -> record.key().startsWith(ledger.tenant))))
        .isEqualTo(rows.eventIds());
  }

  @Test
  void topicScriptCanRunAgain() {
    var before = kafka.describe(settings().topic());
    assertThat(before).contains("PartitionCount: 3");

    kafka.createTopics();

    assertThat(kafka.describe(settings().topic())).isEqualTo(before);
  }

  private static OutboxProperties settings() {
    return application.getBean(OutboxProperties.class);
  }

  @SuppressWarnings("unchecked")
  private static ProducerFactory<String, byte[]> producers() {
    return application.getBean(ProducerFactory.class);
  }

  /** Uses the producer of the application, with the limits that the application sets. */
  private static ObservedKafka observed() {
    return new ObservedKafka(producers());
  }

  private OutboxRelay relay(ObservedKafka sender) {
    return relay(sender, settings().batchSize(), settings().sendTimeout());
  }

  private OutboxRelay relay(ObservedKafka sender, int batchSize, Duration sendTimeout) {
    var serializer = application.getBean(TransferEventSerializer.class);
    return relay(sender, serializer, batchSize, sendTimeout);
  }

  private OutboxRelay relay(
      ObservedKafka sender,
      TransferEventSerializer serializer,
      int batchSize,
      Duration sendTimeout) {
    var relay =
        new OutboxRelay(
            client,
            transactions,
            sender,
            serializer,
            new OutboxProperties(settings().topic(), POLL_INTERVAL, batchSize, sendTimeout));
    relays.add(relay);
    return relay;
  }

  private static TransactionTemplate transaction() {
    return new TransactionTemplate(transactions);
  }

  private void write(String toWalletNumber, int count) {
    transaction()
        .executeWithoutResult(status -> OutboxRows.write(writer, tenant, toWalletNumber, count));
  }

  /** Ends the database session that holds the lock of the relay, as if its process had died. */
  private static void endSessionOfTheLockHolder() {
    var ended =
        client
            .sql(
                """
                SELECT pg_terminate_backend(l.pid, 10000) FROM pg_locks l
                JOIN pg_database d ON d.oid = l.database AND d.datname = current_database()
                WHERE l.locktype = 'advisory' AND l.granted
                """)
            .query(Boolean.class)
            .list();
    assertThat(ended).containsExactly(true);
  }

  private static List<String> warnings(CapturedOutput output) {
    return output
        .getAll()
        .lines()
        .filter(line -> line.contains("The relay of the outbox stopped its batch"))
        .toList();
  }

  private static boolean aStatementWaitsForALock() {
    return client
            .sql(
                """
                SELECT count(*) FROM pg_stat_activity
                WHERE datname = current_database() AND wait_event_type = 'Lock'
                """)
            .query(Long.class)
            .single()
        == 1;
  }

  private static TransferCommand transferOfOne(
      TestLedger ledger, Wallet sender, String key, Wallet recipient) {
    return new TransferCommand(
        ledger.tenant, sender.owner(), key, recipient.number(), 1, "VND", null);
  }

  private static void runInAnotherThread(OutboxRelay relay) {
    // The transaction of a test belongs to its thread; the relay must not join it.
    CompletableFuture.runAsync(relay::runCycle).join();
  }

  private boolean isOfThisTest(ConsumerRecord<String, byte[]> record) {
    return record.key().startsWith(tenant + ":");
  }

  private static List<String> eventIds(List<ConsumerRecord<String, byte[]>> records) {
    return records.stream().map(record -> TopicReader.header(record, "event-id")).toList();
  }

  private static void awaitLatch(CountDownLatch latch) {
    try {
      assertThat(latch.await(LIMIT.toSeconds(), TimeUnit.SECONDS)).isTrue();
    } catch (InterruptedException e) {
      throw new IllegalStateException(e);
    }
  }
}
