package dev.walletplatform.ledger.posting;

/** The key already has a committed transaction. */
public class DuplicateIdempotencyKeyException extends RuntimeException {

  DuplicateIdempotencyKeyException(String idempotencyKey) {
    super("The idempotency key %s already has a transaction".formatted(idempotencyKey));
  }
}
