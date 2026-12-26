package dev.walletplatform.ledger.posting;

/** The side of an entry. The balance of an account is its credits minus its debits. */
public enum Direction {
  DEBIT,
  CREDIT;

  Direction opposite() {
    return this == DEBIT ? CREDIT : DEBIT;
  }
}
