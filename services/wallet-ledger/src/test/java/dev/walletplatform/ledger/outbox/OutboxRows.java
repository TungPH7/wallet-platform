package dev.walletplatform.ledger.outbox;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Reads the outbox of one tenant. */
public record OutboxRows(JdbcClient client, String tenant) {

  public List<Row> all() {
    return client
        .sql(
            """
            SELECT seq, event_id::text, event_type, message_key, payload, trace_parent,
              published_at IS NOT NULL AS published
            FROM outbox_event WHERE tenant_id = :tenant ORDER BY seq
            """)
        .param("tenant", tenant)
        .query(Row.class)
        .list();
  }

  public List<String> eventIds() {
    return all().stream().map(Row::eventId).toList();
  }

  public List<String> published() {
    return all().stream().filter(Row::published).map(Row::eventId).toList();
  }

  /** Writes rows with one message key, through the writer. */
  static void write(OutboxWriter writer, String tenant, String toWalletNumber, int count) {
    for (var i = 0; i < count; i++) {
      writer.transferCompleted(
          new CompletedTransfer(
              tenant,
              UUID.randomUUID(),
              "0000000001",
              toWalletNumber,
              "sender",
              "recipient",
              i + 1,
              "VND",
              java.time.Instant.EPOCH));
    }
  }

  public record Row(
      long seq,
      String eventId,
      String eventType,
      String messageKey,
      byte[] payload,
      String traceParent,
      boolean published) {}
}
