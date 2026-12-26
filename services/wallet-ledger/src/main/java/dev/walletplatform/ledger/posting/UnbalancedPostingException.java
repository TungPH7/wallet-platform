package dev.walletplatform.ledger.posting;

/** The debits of a transaction are not equal to its credits. */
public class UnbalancedPostingException extends RuntimeException {

  UnbalancedPostingException(long debits, long credits) {
    super("Debits of %d are not equal to credits of %d".formatted(debits, credits));
  }
}
