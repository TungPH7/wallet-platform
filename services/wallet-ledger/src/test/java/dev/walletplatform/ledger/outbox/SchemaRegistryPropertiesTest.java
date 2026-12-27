package dev.walletplatform.ledger.outbox;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class SchemaRegistryPropertiesTest {

  @Test
  void unusableTimeoutStopsTheStart() {
    for (var timeout : new Duration[] {null, Duration.ZERO, Duration.ofDays(30)}) {
      assertThatIllegalArgumentException()
          .isThrownBy(() -> new SchemaRegistryProperties("http://registry", timeout))
          .withMessageContaining("walletplatform.schema-registry.request-timeout");
    }
  }

  /** Without the registry the address may be missing, so the serializer is what asks for it. */
  @Test
  void missingAddressStopsTheStartOfTheSerializerOnly() {
    var settings = new SchemaRegistryProperties("", Duration.ofSeconds(1));
    var outbox = new OutboxProperties("topic", Duration.ofSeconds(1), 1, Duration.ofSeconds(1));

    assertThatIllegalArgumentException()
        .isThrownBy(() -> new RegistryTransferEventSerializer(outbox, settings))
        .withMessageContaining("walletplatform.schema-registry.url");
  }
}
