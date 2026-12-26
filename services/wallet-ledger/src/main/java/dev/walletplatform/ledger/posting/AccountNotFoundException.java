package dev.walletplatform.ledger.posting;

import java.util.Collection;
import java.util.UUID;

/** The tenant has no such account. An account of another tenant gives the same answer. */
public class AccountNotFoundException extends RuntimeException {

  AccountNotFoundException(String tenantId, Collection<UUID> accountIds) {
    super("Tenant %s has no account %s".formatted(tenantId, accountIds));
  }
}
