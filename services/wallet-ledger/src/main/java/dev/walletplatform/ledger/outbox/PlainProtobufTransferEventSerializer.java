package dev.walletplatform.ledger.outbox;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Sends the encoded message as it is. */
@Component
@ConditionalOnProperty(name = "walletplatform.outbox.serializer", havingValue = "plain")
class PlainProtobufTransferEventSerializer implements TransferEventSerializer {

  @Override
  public byte[] serialize(byte[] payload) {
    return payload;
  }
}
