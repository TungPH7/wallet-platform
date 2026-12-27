package dev.walletplatform.ledger.outbox;

import java.time.Instant;
import java.util.UUID;

/**
 * What the event of a transfer tells about it.
 *
 * @param senderSubject the owner of the wallet that paid
 * @param recipientSubject the owner of the wallet that was paid
 * @param occurredAt when the ledger wrote the transfer
 */
public record CompletedTransfer(
    String tenantId,
    UUID transferId,
    String fromWalletNumber,
    String toWalletNumber,
    String senderSubject,
    String recipientSubject,
    long amount,
    String currency,
    Instant occurredAt) {}
