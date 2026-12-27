package dev.walletplatform.ledger.outbox.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.walletplatform.contracts.wallet.v1.TransferCompleted;
import dev.walletplatform.ledger.LedgerClient;
import dev.walletplatform.ledger.LedgerKafka;
import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.LedgerSchemaRegistry;
import dev.walletplatform.ledger.outbox.OutboxRows;
import dev.walletplatform.ledger.outbox.TopicReader;
import dev.walletplatform.ledger.posting.LedgerPostingService;
import dev.walletplatform.ledger.posting.TestLedger;
import dev.walletplatform.ledger.posting.TestLedger.Wallet;
import io.confluent.kafka.serializers.protobuf.KafkaProtobufDeserializer;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The application with walletplatform.outbox.serializer=registry, on a real database, Kafka and
 * schema registry. Each test starts an application of its own, because a serializer asks the
 * registry only once for each schema, and begins with a registry that has no schema.
 */
@ExtendWith(OutputCaptureExtension.class)
class RegistryRelayTest {

  private static final String TOPIC = "wallet.transfer-completed.v1";
  private static final String SUBJECT = TOPIC + "-value";

  /** The bounds of the test of a slow registry. */
  private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(1);

  private static final Duration LONGEST_FAILED_SEND = Duration.ofMillis(1_500);
  private static final Duration DELAY = Duration.ofSeconds(3);

  /** Decides no result; only turns a hang into a failure. */
  private static final Duration LIMIT = Duration.ofSeconds(60);

  private static LedgerKafka kafka;
  private static LedgerSchemaRegistry registry;

  private final ObservedSerializer serializer = new ObservedSerializer();
  private ConfigurableApplicationContext application;
  private LedgerClient http;
  private TestLedger ledger;
  private OutboxRows outbox;
  private Wallet sender;
  private Wallet recipient;
  private TopicReader reader;

  @BeforeAll
  static void start() {
    kafka = LedgerKafka.shared();
    registry = LedgerSchemaRegistry.shared();
  }

  @BeforeEach
  void clearRegistry() {
    registry.clear();
    reader = new TopicReader(kafka, TOPIC);
  }

  @AfterEach
  void stop() {
    reader.close();
    if (application != null) {
      http.close();
      application.close();
    }
  }

  @Test
  void relayPublishesFramedMessage() throws Exception {
    registerSchemas();
    startApplication(registry.url());

    transfer("K");

    var record = reader.await(1, LIMIT, this::isOfThisTest).get(0);
    var row = outbox.all().get(0);
    try (var deserializer = new KafkaProtobufDeserializer<TransferCompleted>()) {
      deserializer.configure(
          Map.of(
              "schema.registry.url",
              registry.url(),
              "specific.protobuf.value.type",
              TransferCompleted.class),
          false);
      var event = deserializer.deserialize(TOPIC, record.value());
      assertThat(event).isEqualTo(TransferCompleted.parseFrom(row.payload()));
      assertThat(event.getAllFields()).hasSize(10);
      assertThat(event.getUnknownFields().asMap()).isEmpty();
      assertThat(event.getTenantId()).isEqualTo(ledger.tenant);
    }
    // The frame of Confluent: a zero, the id of the schema, which message of the file it is, and
    // then the message as it is in the outbox.
    var frame = ByteBuffer.wrap(record.value());
    assertThat(frame.get()).isZero();
    assertThat(frame.getInt()).isEqualTo(registry.latest(SUBJECT).get("id").intValue());
    assertThat(frame.get()).as("the first message of the file").isZero();
    var rest = new byte[frame.remaining()];
    frame.get(rest);
    assertThat(rest).isEqualTo(row.payload());
    assertThat(TopicReader.header(record, "event-id")).isEqualTo(row.eventId());
  }

  @Test
  void relayDoesNotRegisterSchemasAtRuntime(CapturedOutput output) {
    startApplication(registry.url());

    transfer("K");
    // The second one began after the first had failed, so the relay does not remember the failure.
    await().atMost(LIMIT).until(() -> serializer.failures().size() >= 2);
    assertThat(registry.subjects()).isEmpty();
    assertThat(outbox.published()).isEmpty();
    // The log tells what is wrong, and not who paid whom.
    assertThat(output.getAll())
        .contains("stopped its batch at event " + outbox.eventIds().get(0))
        .contains("error code: 40401")
        .doesNotContain(ledger.tenant);

    registerSchemas();
    reader.await(1, LIMIT, this::isOfThisTest);
    await().atMost(LIMIT).until(() -> outbox.published().size() == 1);
    assertThat(registry.subjects()).containsExactly(SUBJECT);
    assertThat(registry.versions(SUBJECT)).containsExactly(1);
  }

  @Test
  void slowSchemaRegistryTimesOutAndRowStaysUnpublished(CapturedOutput output) {
    registerSchemas();
    try (var proxy = registry.startProxy()) {
      startApplication(
          "http://" + proxy.host() + ":" + proxy.port(),
          "--walletplatform.schema-registry.request-timeout=" + REQUEST_TIMEOUT);
      proxy.delayAnswers(DELAY);

      transfer("K1");
      await().atMost(LIMIT).until(() -> serializer.uses.size() >= 2);
      // The relay is in its next cycles meanwhile.
      transfer("K2");
      await().atMost(LIMIT).until(() -> serializer.uses.size() >= 4);

      assertThat(serializer.uses)
          .allSatisfy(use -> {
            assertThat(use.failure()).isNotNull();
            assertThat(use.time()).isLessThanOrEqualTo(LONGEST_FAILED_SEND);
          });
      assertThat(outbox.all()).hasSize(2);
      assertThat(outbox.published()).isEmpty();
      assertThat(output.getAll())
          .contains("stopped its batch at event " + outbox.eventIds().get(0))
          .doesNotContain("stopped its batch at event " + outbox.eventIds().get(1))
          .doesNotContain(ledger.tenant);

      proxy.reset();
      var reset = System.nanoTime();
      await().atMost(LIMIT).until(() -> outbox.published().size() == 2);
      assertThat(serializer.uses.stream().filter(use -> use.start() > reset))
          .as("uses in the cycles after the delay")
          .allSatisfy(use -> assertThat(use.failure()).isNull());
    }
    assertThat(outbox.published()).isEqualTo(outbox.eventIds());
    reader.await(2, LIMIT, this::isOfThisTest);
  }

  private void startApplication(String registryUrl, String... settings) {
    var all = new java.util.ArrayList<>(java.util.List.of(settings));
    all.add(kafka.setting());
    all.add("--walletplatform.outbox.serializer=registry");
    all.add("--walletplatform.schema-registry.url=" + registryUrl);
    application =
        LedgerPostgres.shared()
            .newDatabase()
            .startWebApplication(
                context -> {
                  LedgerClient.addCallerFilter(context);
                  serializer.addTo(context);
                },
                all.toArray(String[]::new));
    http = new LedgerClient(application);
    var client = application.getBean(JdbcClient.class);
    ledger = new TestLedger(application.getBean(LedgerPostingService.class), client);
    outbox = new OutboxRows(client, ledger.tenant);
    sender = ledger.openWallet(1_000);
    recipient = ledger.openWallet(0);
  }

  private static void registerSchemas() {
    var result = registry.registerSchemas();
    assertThat(result.getExitCode()).as("%s", result).isZero();
  }

  private void transfer(String key) {
    var answer =
        http.transfer(
            LedgerClient.caller(ledger, sender),
            key,
            LedgerClient.transferBody(recipient.number(), 150, null));
    assertThat(answer.status()).as("%s", answer).isEqualTo(201);
  }

  private boolean isOfThisTest(ConsumerRecord<String, byte[]> record) {
    return record.key().startsWith(ledger.tenant + ":");
  }
}
