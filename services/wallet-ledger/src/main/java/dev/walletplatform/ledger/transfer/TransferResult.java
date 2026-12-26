package dev.walletplatform.ledger.transfer;

import java.time.Instant;
import java.util.UUID;

/**
 * A transfer that the ledger holds.
 *
 * @param replayed whether an earlier call wrote it. Every other field is then the stored one
 * @param note null when the transfer has none
 */
public record TransferResult(
    UUID transferId,
    boolean replayed,
    String fromWalletNumber,
    String toWalletNumber,
    long amount,
    String currency,
    String note,
    Instant createdAt) {}
