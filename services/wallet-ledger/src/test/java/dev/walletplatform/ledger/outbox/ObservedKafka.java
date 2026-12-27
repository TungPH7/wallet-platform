package dev.walletplatform.ledger.outbox;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.ProducerListener;
import org.springframework.kafka.support.SendResult;

/** Sends to the real Kafka, notes what a relay sends, and lets a test act before and after. */
final class ObservedKafka extends KafkaTemplate<String, byte[]> {

  /** The event ids of the calls, in their order, failed ones included. */
  final List<String> calls = new CopyOnWriteArrayList<>();

  /** The times of the calls, as of System.nanoTime. */
  final List<Long> times = new CopyOnWriteArrayList<>();

  /** Runs in place of the start of a send. An exception from it makes the send fail. */
  volatile Consumer<String> beforeSend = eventId -> {};

  /** Runs when Kafka has confirmed a message, before the relay knows. */
  volatile Consumer<String> afterSend = eventId -> {};

  /** Kafka gets the messages, and the relay never hears of it. */
  volatile boolean withholdConfirmations;

  ObservedKafka(ProducerFactory<String, byte[]> producers) {
    super(producers);
    // As in the application.
    setProducerListener(new ProducerListener<>() {});
  }

  @Override
  public CompletableFuture<SendResult<String, byte[]>> send(ProducerRecord<String, byte[]> record) {
    var eventId =
        new String(record.headers().lastHeader("event-id").value(), StandardCharsets.UTF_8);
    times.add(System.nanoTime());
    calls.add(eventId);
    beforeSend.accept(eventId);
    if (withholdConfirmations) {
      super.send(record);
      return new CompletableFuture<>();
    }
    return super.send(record)
        .thenApply(result -> {
          afterSend.accept(eventId);
          return result;
        });
  }
}
