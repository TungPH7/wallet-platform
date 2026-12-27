package dev.walletplatform.ledger.outbox;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends the rows of the outbox to Kafka, for every tenant, each at least once and always with the
 * same event id (decision 0025, points 12 and 13).
 *
 * <p>Each row has a database transaction of its own: take the lock of the relay, read the unsent
 * row with the lowest number, send it, wait until Kafka has confirmed it, mark it. Several
 * instances of the service can run; only the one that holds the lock sends. When a process dies,
 * PostgreSQL ends its transaction and with it the lock, and at most the one row that was being sent
 * is sent again.
 *
 * <p>When only the database session ends and the process lives, another relay can get the lock
 * while this one is still in its send. That row is then sent twice, too.
 *
 * <p>A row that cannot be sent ends the cycle, and the next cycle starts with the same row.
 */
@Component
class OutboxRelay implements SmartLifecycle {

  private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

  /**
   * Names the lock among the advisory locks of the database: "outbox" in ASCII. Flyway, the other
   * user of such locks here, has numbers of its own.
   */
  private static final long LOCK = 0x6F7574626F78L;

  private final JdbcClient client;
  private final TransactionTemplate transaction;
  private final KafkaOperations<String, byte[]> kafka;
  private final TransferEventSerializer serializer;
  private final OutboxProperties settings;

  /** Null while the relay is stopped. */
  private volatile ScheduledExecutorService cycles;

  private volatile boolean stopping;

  OutboxRelay(
      JdbcClient client,
      PlatformTransactionManager transactions,
      KafkaOperations<String, byte[]> kafka,
      TransferEventSerializer serializer,
      OutboxProperties settings) {
    this.client = client;
    this.transaction = new TransactionTemplate(transactions);
    // Each statement has to see what was committed before it, not before the transaction.
    this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    this.kafka = kafka;
    this.serializer = serializer;
    this.settings = settings;
  }

  @Override
  public synchronized void start() {
    if (cycles != null) {
      return;
    }
    stopping = false;
    cycles =
        Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().name("outbox-relay").factory());
    var interval = settings.pollInterval().toNanos();
    cycles.scheduleWithFixedDelay(this::runCycle, interval, interval, TimeUnit.NANOSECONDS);
  }

  /**
   * Finishes the row that is being sent and returns then, so that a planned stop sends nothing
   * twice. The time limits of Kafka and of the database bound the wait.
   */
  @Override
  public synchronized void stop() {
    stopping = true;
    if (cycles != null) {
      cycles.close();
      cycles = null;
    }
  }

  @Override
  public boolean isRunning() {
    return cycles != null && !stopping;
  }

  /** Sends at most one batch. Never throws: an exception would end the schedule without a word. */
  void runCycle() {
    var current = new AtomicReference<UUID>();
    try {
      var sent = 0;
      while (sent < settings.batchSize() && !stopping && sendNext(current)) {
        sent++;
      }
    } catch (RuntimeException | Error e) {
      log.warn(
          "The relay of the outbox stopped its batch {} and starts again in {}: {}",
          // An event that cannot be sent holds back all the others, and this line is the only sign.
          current.get() == null ? "before its next event" : "at event " + current.get(),
          settings.pollInterval(),
          String.valueOf(NestedExceptionUtils.getMostSpecificCause(e)));
      log.debug("Why the relay stopped its batch", e);
    }
  }

  /**
   * False when there is nothing to send, or another relay has the lock.
   *
   * @param current receives the id of the event, for the log; an exception may not know it
   */
  private boolean sendNext(AtomicReference<UUID> current) {
    current.set(null);
    return Boolean.TRUE.equals(
        transaction.execute(status -> {
          if (!lock()) {
            return false;
          }
          var next = nextUnsent();
          next.ifPresent(row -> {
            current.set(row.eventId());
            send(row);
            markPublished(row);
          });
          return next.isPresent();
        }));
  }

  /** Does not wait. The lock ends with the database transaction, however that ends. */
  private boolean lock() {
    return client
        .sql("SELECT pg_try_advisory_xact_lock(:lock)")
        .param("lock", LOCK)
        .query(Boolean.class)
        .single();
  }

  /**
   * A statement of its own after {@link #lock}: a statement sees what was committed when it began,
   * so in one statement with the lock it could miss the mark of the relay that had the lock before.
   */
  private Optional<OutboxRow> nextUnsent() {
    return client
        .sql(
            """
            SELECT id, event_id, event_type, message_key, payload FROM outbox_event
            WHERE published_at IS NULL ORDER BY seq LIMIT 1
            """)
        .query(OutboxRow.class)
        .optional();
  }

  private void send(OutboxRow row) {
    var message =
        new ProducerRecord<>(
            settings.topic(), row.messageKey(), serializer.serialize(row.payload()));
    message.headers().add("event-id", utf8(row.eventId().toString()));
    message.headers().add("event-type", utf8(row.eventType()));
    var start = System.nanoTime();
    try {
      // The call itself can wait too, for the metadata of the topic. One limit for both.
      var confirmation = kafka.send(message);
      var rest = settings.sendTimeout().minusNanos(System.nanoTime() - start);
      confirmation.get(rest.toNanos(), TimeUnit.NANOSECONDS);
    } catch (ExecutionException e) {
      throw new KafkaException("Kafka did not take the event", e.getCause());
    } catch (TimeoutException e) {
      throw new KafkaException("No confirmation from Kafka within " + settings.sendTimeout());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new KafkaException("Interrupted while sending", e);
    }
  }

  private void markPublished(OutboxRow row) {
    // Not now(), which is the start of the transaction and so before the sending.
    client
        .sql("UPDATE outbox_event SET published_at = clock_timestamp() WHERE id = :id")
        .param("id", row.id())
        .update();
  }

  private static byte[] utf8(String text) {
    return text.getBytes(StandardCharsets.UTF_8);
  }

  private record OutboxRow(
      UUID id, UUID eventId, String eventType, String messageKey, byte[] payload) {}
}
