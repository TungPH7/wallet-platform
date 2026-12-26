package dev.walletplatform.ledger.posting;

import java.util.List;
import java.util.UUID;
import org.springframework.util.Assert;

/**
 * A transaction to write. A request that breaks one of the rules below cannot be made, so the
 * service only checks what needs the database.
 *
 * @param requestHash stands for the content of the caller's command. When a key is used again, the
 *     caller compares it with the stored one to tell a repeated command from another command
 * @param reversesTransactionId for a REVERSAL, the transaction it reverses; otherwise null
 * @param note at most 140 characters, or null
 * @param lines at least two, with debits equal to credits; an account may have several
 */
public record PostingRequest(
    String tenantId,
    TransactionKind kind,
    String initiatorSubject,
    String idempotencyKey,
    String requestHash,
    UUID reversesTransactionId,
    String note,
    List<PostingLine> lines) {

  private static final int MAX_NOTE_LENGTH = 140;

  public PostingRequest {
    Assert.hasText(tenantId, "tenantId is missing");
    Assert.notNull(kind, "kind is missing");
    Assert.hasText(initiatorSubject, "initiatorSubject is missing");
    Assert.hasText(idempotencyKey, "idempotencyKey is missing");
    Assert.hasText(requestHash, "requestHash is missing");
    Assert.isTrue(
        (kind == TransactionKind.REVERSAL) == (reversesTransactionId != null),
        "reversesTransactionId goes with the kind REVERSAL, and only with it");
    // Counted as PostgreSQL does. String.length() counts an emoji as two.
    Assert.isTrue(
        note == null || note.codePointCount(0, note.length()) <= MAX_NOTE_LENGTH,
        "note is longer than %d characters".formatted(MAX_NOTE_LENGTH));
    Assert.isTrue(lines != null && lines.size() >= 2, "lines must be at least two");
    lines = List.copyOf(lines);

    var debits = total(lines, Direction.DEBIT);
    var credits = total(lines, Direction.CREDIT);
    if (debits != credits) {
      throw new UnbalancedPostingException(debits, credits);
    }
  }

  private static long total(List<PostingLine> lines, Direction direction) {
    return lines.stream()
        .filter(line -> line.direction() == direction)
        .mapToLong(PostingLine::amount)
        .reduce(0, Math::addExact);
  }
}
