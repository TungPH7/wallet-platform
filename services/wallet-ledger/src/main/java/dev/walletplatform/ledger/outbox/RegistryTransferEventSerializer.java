package dev.walletplatform.ledger.outbox;

import com.google.protobuf.InvalidProtocolBufferException;
import dev.walletplatform.contracts.wallet.v1.TransferCompleted;
import io.confluent.kafka.schemaregistry.client.SchemaRegistryClientConfig;
import io.confluent.kafka.serializers.protobuf.KafkaProtobufSerializer;
import io.confluent.kafka.serializers.protobuf.KafkaProtobufSerializerConfig;
import io.confluent.kafka.serializers.subject.TopicNameStrategy;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.common.errors.SerializationException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

/**
 * Puts the frame of Confluent around the message: the id that the schema registry has given to its
 * schema, then the message.
 *
 * <p>It asks the registry for that id once and keeps it. It never registers a schema: that is the
 * work of contracts/registry/register-schemas.sh, and an event whose schema is not there fails.
 */
@Component
@ConditionalOnProperty(name = "walletplatform.outbox.serializer", havingValue = "registry")
class RegistryTransferEventSerializer implements TransferEventSerializer, AutoCloseable {

  private final String topic;
  private final Duration limit;
  private final KafkaProtobufSerializer<TransferCompleted> serializer =
      new KafkaProtobufSerializer<>();

  /**
   * One thread, so a call that was given up has ended before the next one begins. A virtual one,
   * because interrupting it closes the connection it waits for.
   */
  private final ExecutorService calls =
      Executors.newSingleThreadExecutor(Thread.ofVirtual().name("schema-registry").factory());

  RegistryTransferEventSerializer(OutboxProperties outbox, SchemaRegistryProperties registry) {
    Assert.hasText(registry.url(), "walletplatform.schema-registry.url must be set");
    topic = outbox.topic();
    limit = registry.requestTimeout();
    var millis = (int) limit.toMillis();
    serializer.configure(
        Map.of(
            KafkaProtobufSerializerConfig.SCHEMA_REGISTRY_URL_CONFIG,
            registry.url(),
            KafkaProtobufSerializerConfig.AUTO_REGISTER_SCHEMAS,
            false,
            // The schema of the generated class has another text than the registered file. The
            // registry compares them in their normal form.
            KafkaProtobufSerializerConfig.NORMALIZE_SCHEMAS,
            true,
            // The subject that register-schemas.sh uses. By default the client first asks the
            // registry which subject to use, which is one more call.
            KafkaProtobufSerializerConfig.VALUE_SUBJECT_NAME_STRATEGY,
            TopicNameStrategy.class,
            // The client limits the connection and each read, not the call. serialize() does that.
            SchemaRegistryClientConfig.HTTP_CONNECT_TIMEOUT_MS,
            millis,
            SchemaRegistryClientConfig.HTTP_READ_TIMEOUT_MS,
            millis,
            // The next cycle of the relay is the retry (decision 0025, point 12).
            SchemaRegistryClientConfig.MAX_RETRIES_CONFIG,
            0),
        false);
  }

  @Override
  public byte[] serialize(byte[] payload) {
    var event = parse(payload);
    var call = calls.submit(() -> serializer.serialize(topic, event));
    try {
      return call.get(limit.toNanos(), TimeUnit.NANOSECONDS);
    } catch (TimeoutException e) {
      throw new SerializationException("No answer from the schema registry within " + limit);
    } catch (ExecutionException e) {
      throw new SerializationException("Could not frame the event", e.getCause());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new SerializationException("Interrupted while asking the schema registry", e);
    } finally {
      // Does nothing to a call that has ended.
      call.cancel(true);
    }
  }

  @Override
  public void close() {
    calls.shutdownNow();
    serializer.close();
  }

  private static TransferCompleted parse(byte[] payload) {
    try {
      return TransferCompleted.parseFrom(payload);
    } catch (InvalidProtocolBufferException e) {
      throw new SerializationException("The payload is no TransferCompleted", e);
    }
  }
}
