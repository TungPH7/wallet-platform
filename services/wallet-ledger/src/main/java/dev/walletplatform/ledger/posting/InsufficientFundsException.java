package dev.walletplatform.ledger.posting;

import java.util.UUID;

/** The transaction would take an account below zero that must not go there. */
public class InsufficientFundsException extends RuntimeException {

  InsufficientFundsException(UUID accountId) {
    super("Account %s has too little money".formatted(accountId));
  }
}
