package dev.walletplatform.ledger.transfer;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** What the API reads from the ledger. Every query is limited to one tenant. */
@Repository
public class LedgerQueries {

  private static final String WALLET =
      """
      SELECT a.id, a.owner_subject, a.wallet_number, a.currency, b.balance
      FROM account a
      JOIN account_balance b ON b.tenant_id = a.tenant_id AND b.account_id = a.id
      WHERE a.tenant_id = :tenant AND
      """;

  private final JdbcClient client;

  LedgerQueries(JdbcClient client) {
    this.client = client;
  }

  public Optional<Wallet> walletOfOwner(String tenantId, String ownerSubject) {
    return client
        .sql(WALLET + "a.owner_subject = :owner")
        .param("tenant", tenantId)
        .param("owner", ownerSubject)
        .query(Wallet.class)
        .optional();
  }

  /** Empty for a wallet of another tenant too. */
  public Optional<Wallet> walletByNumber(String tenantId, String walletNumber) {
    return client
        .sql(WALLET + "a.wallet_number = :number")
        .param("tenant", tenantId)
        .param("number", walletNumber)
        .query(Wallet.class)
        .optional();
  }

  /** The transaction that holds an idempotency key of a caller. */
  public Optional<StoredTransfer> transferByKey(
      String tenantId, String initiatorSubject, String idempotencyKey) {
    return client
        .sql(
            """
            SELECT t.id, t.request_hash, t.note, t.created_at, debit.amount,
              sender.wallet_number AS from_wallet_number, sender.currency,
              recipient.wallet_number AS to_wallet_number
            FROM ledger_transaction t
            JOIN ledger_entry debit
              ON debit.tenant_id = t.tenant_id AND debit.transaction_id = t.id
              AND debit.direction = 'DEBIT'
            JOIN ledger_entry credit
              ON credit.tenant_id = t.tenant_id AND credit.transaction_id = t.id
              AND credit.direction = 'CREDIT'
            JOIN account sender
              ON sender.tenant_id = t.tenant_id AND sender.id = debit.account_id
            JOIN account recipient
              ON recipient.tenant_id = t.tenant_id AND recipient.id = credit.account_id
            WHERE t.tenant_id = :tenant AND t.initiator_subject = :initiator
              AND t.idempotency_key = :key
            """)
        .param("tenant", tenantId)
        .param("initiator", initiatorSubject)
        .param("key", idempotencyKey)
        .query((row, number) ->
            new StoredTransfer(
                row.getString("request_hash"),
                new TransferResult(
                    row.getObject("id", UUID.class),
                    true,
                    row.getString("from_wallet_number"),
                    row.getString("to_wallet_number"),
                    row.getLong("amount"),
                    row.getString("currency"),
                    row.getString("note"),
                    row.getTimestamp("created_at").toInstant())))
        .optional();
  }

  /** A wallet with its balance at the time of reading. */
  public record Wallet(
      UUID id, String ownerSubject, String walletNumber, String currency, long balance) {}

  /** A transfer with the hash of the command that made it. */
  public record StoredTransfer(String requestHash, TransferResult result) {}
}
