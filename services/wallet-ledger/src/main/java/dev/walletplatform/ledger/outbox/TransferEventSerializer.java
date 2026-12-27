package dev.walletplatform.ledger.outbox;

/**
 * Makes the value of a Kafka message from the payload of an outbox row. The setting
 * walletplatform.outbox.serializer chooses the implementation.
 */
public interface TransferEventSerializer {

  /**
   * @param payload an encoded message of contracts/events, without any frame around it
   */
  byte[] serialize(byte[] payload);
}
