package dev.walletplatform.ledger.transfer;

import dev.walletplatform.ledger.outbox.CompletedTransfer;
import dev.walletplatform.ledger.outbox.OutboxWriter;
import dev.walletplatform.ledger.posting.BalanceLimitExceededException;
import dev.walletplatform.ledger.posting.Direction;
import dev.walletplatform.ledger.posting.DuplicateIdempotencyKeyException;
import dev.walletplatform.ledger.posting.InsufficientFundsException;
import dev.walletplatform.ledger.posting.LedgerPostingService;
import dev.walletplatform.ledger.posting.PostingLine;
import dev.walletplatform.ledger.posting.PostingRequest;
import dev.walletplatform.ledger.posting.TransactionKind;
import dev.walletplatform.ledger.transfer.LedgerQueries.StoredTransfer;
import dev.walletplatform.ledger.transfer.LedgerQueries.Wallet;
import dev.walletplatform.ledger.web.LedgerErrorCode;
import dev.walletplatform.ledger.web.LedgerException;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Transfers money between two wallets of one tenant, once for each idempotency key (decision 0025,
 * points 7 to 9).
 */
@Service
public class TransferService {

  private final LedgerPostingService posting;
  private final LedgerQueries queries;
  private final OutboxWriter outbox;
  private final TransactionTemplate transaction;
  private final String currency;

  TransferService(
      LedgerPostingService posting,
      LedgerQueries queries,
      OutboxWriter outbox,
      PlatformTransactionManager transactions,
      @Value("${walletplatform.currency}") String currency) {
    this.posting = posting;
    this.queries = queries;
    this.outbox = outbox;
    this.transaction = new TransactionTemplate(transactions);
    // The level that posting is made for: at a stricter one, competing transfers fail (0029).
    this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    this.currency = currency;
  }

  /**
   * Writes the transfer with its event, or finds the one that the key already has. Everything
   * happens in one database transaction. After a refusal nothing of the command remains, its key
   * included.
   *
   * @throws LedgerException when the transfer is refused
   */
  public TransferResult transfer(TransferCommand command) {
    if (!command.currency().equals(currency)) {
      throw new LedgerException(LedgerErrorCode.UNSUPPORTED_CURRENCY);
    }
    try {
      return transaction.execute(status -> replayOrWrite(command));
    } catch (InsufficientFundsException e) {
      throw new LedgerException(LedgerErrorCode.INSUFFICIENT_FUNDS, e);
    } catch (BalanceLimitExceededException e) {
      throw new LedgerException(LedgerErrorCode.BALANCE_LIMIT_EXCEEDED, e);
    }
  }

  private TransferResult replayOrWrite(TransferCommand command) {
    // First of all: a key that has a transfer decides the answer alone. The query takes no lock, so
    // a transfer that commits right after it is found by the posting.
    var stored = storedTransfer(command);
    if (stored.isPresent()) {
      return replay(stored.get(), command);
    }
    var sender =
        queries
            .walletOfOwner(command.tenantId(), command.initiatorSubject())
            .orElseThrow(() -> new LedgerException(LedgerErrorCode.WALLET_NOT_FOUND));
    var recipient =
        queries
            .walletByNumber(command.tenantId(), command.toWalletNumber())
            .orElseThrow(() -> new LedgerException(LedgerErrorCode.WALLET_NOT_FOUND));
    if (sender.id().equals(recipient.id())) {
      throw new LedgerException(LedgerErrorCode.SAME_WALLET);
    }
    try {
      return write(command, sender, recipient);
    } catch (DuplicateIdempotencyKeyException e) {
      return replay(storedTransfer(command).orElseThrow(), command);
    }
  }

  private Optional<StoredTransfer> storedTransfer(TransferCommand command) {
    return queries.transferByKey(
        command.tenantId(), command.initiatorSubject(), command.idempotencyKey());
  }

  private static TransferResult replay(StoredTransfer stored, TransferCommand command) {
    if (!stored.requestHash().equals(command.requestHash())) {
      throw new LedgerException(LedgerErrorCode.IDEMPOTENCY_KEY_REUSED);
    }
    return stored.result();
  }

  private TransferResult write(TransferCommand command, Wallet sender, Wallet recipient) {
    var posted =
        posting.post(
            new PostingRequest(
                command.tenantId(),
                TransactionKind.TRANSFER,
                command.initiatorSubject(),
                command.idempotencyKey(),
                command.requestHash(),
                null,
                command.note(),
                List.of(
                    new PostingLine(sender.id(), Direction.DEBIT, command.amount()),
                    new PostingLine(recipient.id(), Direction.CREDIT, command.amount()))));
    // After the posting, which holds the balance of the recipient until the commit. So the
    // events of one recipient get their numbers in the order in which their transfers commit.
    outbox.transferCompleted(
        new CompletedTransfer(
            command.tenantId(),
            posted.transactionId(),
            sender.walletNumber(),
            recipient.walletNumber(),
            sender.ownerSubject(),
            recipient.ownerSubject(),
            command.amount(),
            command.currency(),
            posted.createdAt()));
    return new TransferResult(
        posted.transactionId(),
        false,
        sender.walletNumber(),
        recipient.walletNumber(),
        command.amount(),
        command.currency(),
        command.note(),
        posted.createdAt());
  }
}
