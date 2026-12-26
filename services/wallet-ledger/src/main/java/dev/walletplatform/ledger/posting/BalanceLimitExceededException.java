package dev.walletplatform.ledger.posting;

import java.util.UUID;

/** The transaction would take a user wallet above {@link Money#MAX_AMOUNT}. */
public class BalanceLimitExceededException extends RuntimeException {

  BalanceLimitExceededException(UUID accountId) {
    super("Account %s would go above the balance limit".formatted(accountId));
  }
}
