package dev.walletplatform.ledger.security;

import com.nimbusds.jose.RemoteKeySourceException;
import dev.walletplatform.ledger.web.LedgerErrorCode;

/** The keys of a tenant could not be loaded, so nobody can tell whether a token is good. */
class KeysNotLoadedException extends RemoteKeySourceException {

  private final LedgerErrorCode code;

  KeysNotLoadedException(LedgerErrorCode code, Throwable cause) {
    super("The keys of the tenant could not be loaded", cause);
    this.code = code;
  }

  LedgerErrorCode code() {
    return code;
  }
}
