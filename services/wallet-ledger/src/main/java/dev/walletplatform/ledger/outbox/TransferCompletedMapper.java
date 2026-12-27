package dev.walletplatform.ledger.outbox;

import com.google.protobuf.Timestamp;
import dev.walletplatform.contracts.wallet.v1.TransferCompleted;
import java.util.UUID;

/** Makes the event of contracts/events from a transfer. */
final class TransferCompletedMapper {

  private TransferCompletedMapper() {}

  static TransferCompleted toEvent(UUID eventId, CompletedTransfer transfer) {
    return TransferCompleted.newBuilder()
        .setEventId(eventId.toString())
        .setTenantId(transfer.tenantId())
        .setTransferId(transfer.transferId().toString())
        .setFromWalletNumber(transfer.fromWalletNumber())
        .setToWalletNumber(transfer.toWalletNumber())
        .setSenderSubject(transfer.senderSubject())
        .setRecipientSubject(transfer.recipientSubject())
        .setAmount(transfer.amount())
        .setCurrency(transfer.currency())
        .setOccurredAt(
            Timestamp.newBuilder()
                .setSeconds(transfer.occurredAt().getEpochSecond())
                .setNanos(transfer.occurredAt().getNano()))
        .build();
  }
}
