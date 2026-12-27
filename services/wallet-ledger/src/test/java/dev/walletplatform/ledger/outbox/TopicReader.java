package dev.walletplatform.ledger.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.InvalidProtocolBufferException;
import dev.walletplatform.contracts.wallet.v1.TransferCompleted;
import dev.walletplatform.ledger.LedgerKafka;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;

/** Reads what arrives on the topic of the events from the moment the reader is made. */
public final class TopicReader implements AutoCloseable {

  private static final Duration POLL = Duration.ofMillis(100);

  private final KafkaConsumer<String, byte[]> consumer;
  private final List<ConsumerRecord<String, byte[]>> records = new ArrayList<>();

  public TopicReader(LedgerKafka kafka, String topic) {
    consumer =
        new KafkaConsumer<>(
            Map.of("bootstrap.servers", kafka.bootstrapServers()),
            new StringDeserializer(),
            new ByteArrayDeserializer());
    var partitions =
        consumer.partitionsFor(topic).stream()
            .map(info -> new TopicPartition(info.topic(), info.partition()))
            .toList();
    consumer.assign(partitions);
    consumer.seekToEnd(partitions);
    // seekToEnd waits for the first use of the position.
    partitions.forEach(consumer::position);
  }

  /** Reads until this many messages match, and returns those. Fails at the time limit. */
  public List<ConsumerRecord<String, byte[]>> await(
      int count, Duration limit, Predicate<ConsumerRecord<String, byte[]>> wanted) {
    var end = System.nanoTime() + limit.toNanos();
    while (matching(wanted).size() < count && System.nanoTime() < end) {
      poll(POLL);
    }
    assertThat(matching(wanted)).as("messages within %s", limit).hasSizeGreaterThanOrEqualTo(count);
    return matching(wanted);
  }

  /** Every message until now that matches, after waiting this long for more. */
  List<ConsumerRecord<String, byte[]>> readFor(
      Duration time, Predicate<ConsumerRecord<String, byte[]>> wanted) {
    var end = System.nanoTime() + time.toNanos();
    while (System.nanoTime() < end) {
      poll(POLL);
    }
    return matching(wanted);
  }

  private void poll(Duration time) {
    consumer.poll(time).forEach(records::add);
  }

  private List<ConsumerRecord<String, byte[]>> matching(
      Predicate<ConsumerRecord<String, byte[]>> wanted) {
    return records.stream().filter(wanted).toList();
  }

  /** The value of the only header with this name. */
  public static String header(ConsumerRecord<String, byte[]> record, String name) {
    var headers = new ArrayList<String>();
    record
        .headers()
        .headers(name)
        .forEach(header -> headers.add(new String(header.value(), StandardCharsets.UTF_8)));
    assertThat(headers).as("headers %s", name).hasSize(1);
    return headers.get(0);
  }

  static TransferCompleted event(ConsumerRecord<String, byte[]> record) {
    try {
      return TransferCompleted.parseFrom(record.value());
    } catch (InvalidProtocolBufferException e) {
      throw new AssertionError(e);
    }
  }

  @Override
  public void close() {
    consumer.close();
  }
}
