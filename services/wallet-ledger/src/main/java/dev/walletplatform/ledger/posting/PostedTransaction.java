package dev.walletplatform.ledger.posting;

import java.time.Instant;
import java.util.UUID;

/** A transaction as the ledger wrote it. */
public record PostedTransaction(UUID transactionId, Instant createdAt) {}
