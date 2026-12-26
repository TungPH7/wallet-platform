package dev.walletplatform.ledger.posting;

import java.util.UUID;

/** The tenant has no such transaction. A transaction of another tenant gives the same answer. */
public class TransactionNotFoundException extends RuntimeException {

  TransactionNotFoundException(String tenantId, UUID transactionId) {
    super("Tenant %s has no transaction %s".formatted(tenantId, transactionId));
  }
}
