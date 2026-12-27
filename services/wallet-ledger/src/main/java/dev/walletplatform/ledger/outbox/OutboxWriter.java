package dev.walletplatform.ledger.outbox;

import dev.walletplatform.contracts.wallet.v1.TransferCompleted;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Writes events into the outbox, from where {@link OutboxRelay} sends them to Kafka. */
@Component
public class OutboxWriter {

  private final JdbcClient client;

  OutboxWriter(JdbcClient client) {
    this.client = client;
  }

  /**
   * Writes the event of a transfer in the database transaction that writes the transfer, so there
   * is either both or neither. Fails without a transaction.
   *
   * <p>Call it after the posting: events of one recipient are sent in the order of their transfers
   * only because the posting holds the balance of the recipient until the commit.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void transferCompleted(CompletedTransfer transfer) {
    var eventId = UUID.randomUUID();
    var event = TransferCompletedMapper.toEvent(eventId, transfer);
    client
        .sql(
            """
            INSERT INTO outbox_event (id, event_id, tenant_id, event_type, message_key, payload)
            VALUES (:id, :eventId, :tenant, :type, :key, :payload)
            """)
        .param("id", UUID.randomUUID())
        .param("eventId", eventId)
        .param("tenant", transfer.tenantId())
        .param("type", TransferCompleted.getDescriptor().getFullName())
        .param("key", transfer.tenantId() + ":" + transfer.toWalletNumber())
        .param("payload", event.toByteArray())
        .update();
  }
}
