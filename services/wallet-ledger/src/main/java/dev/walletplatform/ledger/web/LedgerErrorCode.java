package dev.walletplatform.ledger.web;

/**
 * Every error code that the ledger can answer with. Their status and text are in
 * contracts/errors/error-codes.yaml.
 */
public enum LedgerErrorCode {
  INVALID_AMOUNT,
  INVALID_CURRENCY,
  UNSUPPORTED_CURRENCY,
  INVALID_WALLET_NUMBER,
  INVALID_NOTE,
  MALFORMED_BODY,
  IDEMPOTENCY_KEY_REQUIRED,
  IDEMPOTENCY_KEY_INVALID,
  UNAUTHENTICATED,
  /** The path is no operation. For a wallet that is not there: WALLET_NOT_FOUND. */
  NOT_FOUND,
  WALLET_NOT_FOUND,
  METHOD_NOT_ALLOWED,
  PAYLOAD_TOO_LARGE,
  UNSUPPORTED_MEDIA_TYPE,
  INSUFFICIENT_FUNDS,
  SAME_WALLET,
  IDEMPOTENCY_KEY_REUSED,
  BALANCE_LIMIT_EXCEEDED,
  INTERNAL_ERROR,
  UPSTREAM_UNAVAILABLE,
  DEPENDENCY_TIMEOUT
}
