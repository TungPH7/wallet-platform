package dev.walletplatform.ledger.web;

/** A call that the ledger refuses, with the code that the client gets. */
public class LedgerException extends RuntimeException {

  private final LedgerErrorCode code;

  public LedgerException(LedgerErrorCode code) {
    this(code, null);
  }

  public LedgerException(LedgerErrorCode code, Throwable cause) {
    super(code.name(), cause);
    this.code = code;
  }

  public LedgerErrorCode code() {
    return code;
  }
}
