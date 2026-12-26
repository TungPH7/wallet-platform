package dev.walletplatform.ledger.transfer;

import dev.walletplatform.ledger.security.CallerContext;
import dev.walletplatform.ledger.web.LedgerErrorCode;
import dev.walletplatform.ledger.web.LedgerException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class WalletController {

  private final LedgerQueries queries;

  WalletController(LedgerQueries queries) {
    this.queries = queries;
  }

  @GetMapping("/v1/wallets/me")
  Wallet myWallet(CallerContext caller) {
    return queries
        .walletOfOwner(caller.tenantId(), caller.subject())
        .map(wallet -> new Wallet(wallet.walletNumber(), wallet.currency(), wallet.balance()))
        .orElseThrow(() -> new LedgerException(LedgerErrorCode.WALLET_NOT_FOUND));
  }

  /** The schema {@code Wallet} of the contract. */
  record Wallet(String walletNumber, String currency, long balance) {}
}
