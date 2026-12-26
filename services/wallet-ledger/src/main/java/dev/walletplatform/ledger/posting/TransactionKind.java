package dev.walletplatform.ledger.posting;

/** What a transaction of the ledger is for. The names are the values of ledger_transaction.kind. */
public enum TransactionKind {
  OPENING,
  TRANSFER,
  REVERSAL
}
