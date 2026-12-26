package dev.walletplatform.ledger.posting;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

/**
 * Writes transactions of the double-entry ledger, each with its entries and the balances they
 * change, all or nothing.
 *
 * <p>Both methods join the database transaction of the caller, or open one. A caller with a
 * transaction of its own posts at most once in it: the lock order below holds within one posting,
 * so two postings in one database transaction can deadlock with those of another.
 *
 * <p>The declared isolation level counts only when a method opens the transaction; Spring ignores
 * it when joining one. A caller at REPEATABLE READ or SERIALIZABLE gets SQLSTATE 40001, and no
 * money moves, when another posting on the same account or with the same key commits in between.
 *
 * <p>The isolation level and the order of the steps are explained in decision 0029.
 */
@Service
public class LedgerPostingService {

  private final JdbcClient client;

  LedgerPostingService(JdbcClient client) {
    this.client = client;
  }

  /**
   * Writes a transaction of any kind but REVERSAL, which only {@link #reverse} writes.
   *
   * @throws DuplicateIdempotencyKeyException when the key already has a committed transaction.
   *     Nothing was written, and the database transaction of the caller stays usable: the caller
   *     can read the existing transaction in it and commit. After any other exception it can only
   *     roll back.
   * @throws AccountNotFoundException when the tenant has no such account
   * @throws InsufficientFundsException when an account other than the test funds would go below
   *     zero
   * @throws BalanceLimitExceededException when a wallet would go above {@link Money#MAX_AMOUNT}
   */
  @Transactional(
      isolation = Isolation.READ_COMMITTED,
      noRollbackFor = DuplicateIdempotencyKeyException.class)
  public PostedTransaction post(PostingRequest request) {
    Assert.isTrue(
        request.kind() != TransactionKind.REVERSAL, "a reversal is written with reverse()");
    return write(request);
  }

  /**
   * Writes a REVERSAL: the entries of the original with debit and credit exchanged. The balance
   * rules hold for it too, so it fails when the recipient has already spent the money.
   *
   * @throws TransactionNotFoundException when the tenant has no such transaction
   * @throws TransactionNotReversibleException when the transaction is itself a reversal
   * @throws AlreadyReversedException when the transaction has a reversal with another key
   * @throws DuplicateIdempotencyKeyException as for {@link #post}, also when the key belongs to the
   *     reversal of the same transaction
   */
  @Transactional(
      isolation = Isolation.READ_COMMITTED,
      noRollbackFor = DuplicateIdempotencyKeyException.class)
  public PostedTransaction reverse(
      String tenantId, UUID transactionId, String initiatorSubject, String idempotencyKey) {
    // Neither the original nor its entries can change, so reading them needs no lock.
    var kind =
        client
            .sql("SELECT kind FROM ledger_transaction WHERE tenant_id = :tenant AND id = :id")
            .param("tenant", tenantId)
            .param("id", transactionId)
            .query(TransactionKind.class)
            .optional()
            .orElseThrow(() -> new TransactionNotFoundException(tenantId, transactionId));
    if (kind == TransactionKind.REVERSAL) {
      throw new TransactionNotReversibleException(transactionId);
    }
    var lines =
        client
            .sql(
                """
                SELECT account_id, direction, amount FROM ledger_entry
                WHERE tenant_id = :tenant AND transaction_id = :id
                """)
            .param("tenant", tenantId)
            .param("id", transactionId)
            .query(PostingLine.class)
            .list();
    return write(
        new PostingRequest(
            tenantId,
            TransactionKind.REVERSAL,
            initiatorSubject,
            idempotencyKey,
            // The whole content of the command, short enough to need no hash.
            "reversal:" + transactionId,
            transactionId,
            null,
            lines.stream().map(PostingLine::mirrored).toList()));
  }

  private PostedTransaction write(PostingRequest request) {
    var transactionId = UUID.randomUUID();
    // First of all, so that a repeated command is recognised even when the money is gone.
    var createdAt =
        insertTransaction(transactionId, request).orElseThrow(() -> uniqueKeyTaken(request));

    var changes = new HashMap<UUID, Long>();
    for (var line : request.lines()) {
      changes.merge(line.accountId(), line.balanceChange(), Math::addExact);
    }
    var newBalances = new HashMap<UUID, Long>();
    lockBalances(request.tenantId(), changes.keySet())
        .forEach((accountId, current) ->
            newBalances.put(accountId, current.after(changes.get(accountId))));

    for (var line : request.lines()) {
      insertEntry(request.tenantId(), transactionId, line);
    }
    newBalances.forEach(
        (accountId, balance) -> updateBalance(request.tenantId(), accountId, balance));
    return new PostedTransaction(transactionId, createdAt);
  }

  /**
   * Empty when a unique key is taken. While another database transaction that holds the key is
   * still open, PostgreSQL waits for its end. ON CONFLICT, because a unique violation would leave
   * the database transaction unusable.
   */
  private Optional<Instant> insertTransaction(UUID id, PostingRequest request) {
    return client
        .sql(
            """
            INSERT INTO ledger_transaction
              (id, tenant_id, kind, initiator_subject, idempotency_key, request_hash,
               reverses_transaction_id, note)
            VALUES (:id, :tenant, :kind, :initiator, :key, :hash, :reverses::uuid, :note)
            ON CONFLICT DO NOTHING
            RETURNING created_at
            """)
        .param("id", id)
        .param("tenant", request.tenantId())
        .param("kind", request.kind().name())
        .param("initiator", request.initiatorSubject())
        .param("key", request.idempotencyKey())
        .param("hash", request.requestHash())
        .param("reverses", request.reversesTransactionId())
        .param("note", request.note())
        .query((row, number) -> row.getTimestamp(1).toInstant())
        .optional();
  }

  /**
   * Tells which of the two unique keys is taken: the idempotency key, or the one that lets a
   * transaction be reversed once. The key comes first, so repeating a reversal is a duplicate.
   */
  private RuntimeException uniqueKeyTaken(PostingRequest request) {
    var keyTaken =
        client
            .sql(
                """
                SELECT EXISTS (
                  SELECT FROM ledger_transaction
                  WHERE tenant_id = :tenant AND initiator_subject = :initiator
                    AND idempotency_key = :key)
                """)
            .param("tenant", request.tenantId())
            .param("initiator", request.initiatorSubject())
            .param("key", request.idempotencyKey())
            .query(Boolean.class)
            .single();
    return keyTaken
        ? new DuplicateIdempotencyKeyException(request.idempotencyKey())
        : new AlreadyReversedException(request.reversesTransactionId());
  }

  /**
   * Locks the balances until the end of the database transaction, in the order of the account ids.
   * Every posting takes its locks in this one order, so two of them never wait for each other.
   */
  private Map<UUID, Balance> lockBalances(String tenantId, Set<UUID> accountIds) {
    var balances = new HashMap<UUID, Balance>();
    client
        .sql(
            """
            SELECT b.account_id, b.balance, a.allow_negative
            FROM account_balance b
            JOIN account a ON a.tenant_id = b.tenant_id AND a.id = b.account_id
            WHERE b.tenant_id = :tenant AND b.account_id IN (:accounts)
            ORDER BY b.account_id
            FOR UPDATE OF b
            """)
        .param("tenant", tenantId)
        .param("accounts", accountIds)
        .query(Balance.class)
        .list()
        .forEach(balance -> balances.put(balance.accountId(), balance));
    if (balances.size() < accountIds.size()) {
      var missing = new HashSet<>(accountIds);
      missing.removeAll(balances.keySet());
      throw new AccountNotFoundException(tenantId, missing);
    }
    return balances;
  }

  private void insertEntry(String tenantId, UUID transactionId, PostingLine line) {
    client
        .sql(
            """
            INSERT INTO ledger_entry (id, tenant_id, transaction_id, account_id, direction, amount)
            VALUES (:id, :tenant, :transaction, :account, :direction, :amount)
            """)
        .param("id", UUID.randomUUID())
        .param("tenant", tenantId)
        .param("transaction", transactionId)
        .param("account", line.accountId())
        .param("direction", line.direction().name())
        .param("amount", line.amount())
        .update();
  }

  private void updateBalance(String tenantId, UUID accountId, long balance) {
    client
        .sql(
            """
            UPDATE account_balance SET balance = :balance, updated_at = now()
            WHERE tenant_id = :tenant AND account_id = :account
            """)
        .param("balance", balance)
        .param("tenant", tenantId)
        .param("account", accountId)
        .update();
  }

  /** The locked balance of an account. Only the test funds may be negative (0025, point 2). */
  private record Balance(UUID accountId, long balance, boolean allowNegative) {

    /** The balance after a change. The test funds have no limit but the 64 bits of the column. */
    long after(long change) {
      var result = Math.addExact(balance, change);
      if (!allowNegative && result < 0) {
        throw new InsufficientFundsException(accountId);
      }
      if (!allowNegative && result > Money.MAX_AMOUNT) {
        throw new BalanceLimitExceededException(accountId);
      }
      return result;
    }
  }
}
