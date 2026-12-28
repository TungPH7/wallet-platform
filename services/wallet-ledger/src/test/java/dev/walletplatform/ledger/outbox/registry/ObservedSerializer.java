package dev.walletplatform.ledger.outbox.registry;

import dev.walletplatform.ledger.outbox.TransferEventSerializer;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.support.GenericApplicationContext;

/** Notes when the relay used the serializer of the application, and how that ended. */
final class ObservedSerializer {

  /** Finished uses, in their order. */
  final List<Use> uses = new CopyOnWriteArrayList<>();

  /** Puts itself between the relay and the serializer. */
  void addTo(GenericApplicationContext application) {
    application.registerBean(
        "observedSerializer",
        BeanPostProcessor.class,
        () ->
            new BeanPostProcessor() {
              @Override
              public Object postProcessAfterInitialization(Object bean, String name) {
                return bean instanceof TransferEventSerializer real ? observe(real) : bean;
              }
            });
  }

  List<Use> failures() {
    return uses.stream().filter(use -> use.failure() != null).toList();
  }

  private TransferEventSerializer observe(TransferEventSerializer real) {
    return payload -> {
      var start = System.nanoTime();
      RuntimeException failure = null;
      try {
        return real.serialize(payload);
      } catch (RuntimeException e) {
        failure = e;
        throw e;
      } finally {
        uses.add(new Use(start, Duration.ofNanos(System.nanoTime() - start), failure));
      }
    };
  }

  /**
   * One use.
   *
   * @param start as of System.nanoTime
   * @param failure null when there was none
   */
  record Use(long start, Duration time, RuntimeException failure) {}
}
