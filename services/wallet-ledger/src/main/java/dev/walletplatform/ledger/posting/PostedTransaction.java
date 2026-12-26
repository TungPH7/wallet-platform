package dev.walletplatform.ledger.posting;

import java.time.Instant;
import java.util.UUID;

/**
 * A transaction as the ledger wrote it.
 *
 * @param createdAt the start of the database transaction. Not the order in which balances changed:
 *     a transaction that starts first can post last
 */
public record PostedTransaction(UUID transactionId, Instant createdAt) {}
