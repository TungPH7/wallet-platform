package dev.walletplatform.ledger.outbox;

import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.springframework.boot.kafka.autoconfigure.DefaultKafkaProducerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.support.ProducerListener;

/** How the Kafka producer of the relay differs from the one that Spring Boot makes. */
@Configuration(proxyBeanMethods = false)
class OutboxConfiguration {

  @Bean
  DefaultKafkaProducerFactoryCustomizer outboxProducerLimits(OutboxProperties outbox) {
    var limit = (int) outbox.sendTimeout().toMillis();
    return factory ->
        factory.updateConfigs(
            Map.of(
                // Kafka limits three waits of a send separately: for the metadata of the topic, for
                // one answer, and for the confirmation, repeated requests included. None may be
                // longer than the limit of the relay, or the producer goes on with an event that
                // the relay has given up.
                ProducerConfig.MAX_BLOCK_MS_CONFIG, limit,
                ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, limit,
                ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, limit,
                // The relay waits for each message before it sends the next, so there is never a
                // second one to wait for.
                ProducerConfig.LINGER_MS_CONFIG, 0));
  }

  /**
   * Replaces the listener of Spring Boot, which logs the key and the value of a message that was
   * not sent. They tell who paid whom. The relay logs the failure.
   */
  @Bean
  ProducerListener<Object, Object> silentProducerListener() {
    return new ProducerListener<>() {};
  }
}
