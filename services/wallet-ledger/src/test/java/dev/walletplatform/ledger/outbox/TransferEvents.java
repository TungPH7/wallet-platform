package dev.walletplatform.ledger.outbox;

import dev.walletplatform.contracts.wallet.v1.TransferCompleted;
import java.util.UUID;

/** Gives tests of other packages the event that {@link OutboxWriter} writes for a transfer. */
public final class TransferEvents {

  private TransferEvents() {}

  public static TransferCompleted of(CompletedTransfer transfer) {
    return TransferCompletedMapper.toEvent(UUID.randomUUID(), transfer);
  }
}
