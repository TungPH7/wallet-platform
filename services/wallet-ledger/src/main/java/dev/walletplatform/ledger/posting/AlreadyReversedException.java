package dev.walletplatform.ledger.posting;

import java.util.UUID;

/** The transaction already has a reversal. */
public class AlreadyReversedException extends RuntimeException {

  AlreadyReversedException(UUID transactionId) {
    super("Transaction %s is already reversed".formatted(transactionId));
  }
}
