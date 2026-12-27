package dev.walletplatform.ledger.outbox;

/**
 * Makes the value of a Kafka message from the payload of an outbox row. The setting
 * walletplatform.outbox.serializer chooses the implementation.
 */
public interface TransferEventSerializer {

  /**
   * The relay logs the message of an exception, so that must not tell what is in the payload.
   *
   * @param payload an encoded message of contracts/events, without any frame around it
   */
  byte[] serialize(byte[] payload);
}
