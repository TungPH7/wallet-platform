package dev.walletplatform.ledger.posting;

import java.util.UUID;

/** A reversal cannot be reversed. To undo one, post the original movement again. */
public class TransactionNotReversibleException extends RuntimeException {

  TransactionNotReversibleException(UUID transactionId) {
    super("Transaction %s is itself a reversal".formatted(transactionId));
  }
}
