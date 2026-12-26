package dev.walletplatform.ledger.posting;

import static dev.walletplatform.ledger.posting.Direction.CREDIT;
import static dev.walletplatform.ledger.posting.Direction.DEBIT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The rules that need no database: a request that breaks one cannot be made. */
class PostingRequestTest {

  private static final UUID SENDER = UUID.randomUUID();
  private static final UUID RECIPIENT = UUID.randomUUID();
  private static final List<PostingLine> LINES = lines(100, 100);

  @Test
  void rejectsUnbalancedLines_IT13() {
    assertThatThrownBy(() -> request(lines(100, 99)))
        .isInstanceOf(UnbalancedPostingException.class);
    assertThatThrownBy(() -> request(lines(99, 100)))
        .isInstanceOf(UnbalancedPostingException.class);
    assertThatThrownBy(() ->
            request(
                List.of(new PostingLine(SENDER, DEBIT, 1), new PostingLine(RECIPIENT, DEBIT, 1))))
        .isInstanceOf(UnbalancedPostingException.class);
    assertThat(request(LINES).lines()).isEqualTo(LINES);
  }

  @Test
  void rejectsFewerThanTwoLines() {
    assertInvalid(() -> request(null), "lines");
    assertInvalid(() -> request(List.of()), "lines");
    assertInvalid(() -> request(List.of(new PostingLine(SENDER, DEBIT, 1))), "lines");
  }

  @Test
  void rejectsNonPositiveAmount() {
    for (var amount : new long[] {0, -1, Long.MIN_VALUE}) {
      assertInvalid(() -> new PostingLine(SENDER, DEBIT, amount), "amount");
    }
    assertThat(new PostingLine(SENDER, DEBIT, 1).amount()).isEqualTo(1);
  }

  @Test
  void rejectsAmountAboveMaxAmount() {
    assertInvalid(() -> new PostingLine(SENDER, DEBIT, 9007199254740992L), "amount");
    assertInvalid(() -> new PostingLine(SENDER, DEBIT, Long.MAX_VALUE), "amount");
    assertThat(new PostingLine(SENDER, DEBIT, 9007199254740991L).amount())
        .isEqualTo(Money.MAX_AMOUNT);
  }

  @Test
  void rejectsALineWithoutAccountOrDirection() {
    assertInvalid(() -> new PostingLine(null, DEBIT, 1), "accountId");
    assertInvalid(() -> new PostingLine(SENDER, null, 1), "direction");
  }

  /** 1,025 lines of the highest amount are more than 64 bits hold. A sum that wraps would pass. */
  @Test
  void totalBeyond64BitsIsRefused() {
    var lines = new ArrayList<PostingLine>();
    for (var i = 0; i < 1025; i++) {
      lines.add(new PostingLine(SENDER, DEBIT, Money.MAX_AMOUNT));
      lines.add(new PostingLine(RECIPIENT, CREDIT, Money.MAX_AMOUNT));
    }
    assertThatThrownBy(() -> request(lines)).isInstanceOf(ArithmeticException.class);
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", " \t"})
  void rejectsMissingText(String missing) {
    var transfer = TransactionKind.TRANSFER;
    assertInvalid(
        () -> new PostingRequest(missing, transfer, "caller", "key", "hash", null, null, LINES),
        "tenantId");
    assertInvalid(
        () -> new PostingRequest("tenant", transfer, missing, "key", "hash", null, null, LINES),
        "initiatorSubject");
    assertInvalid(
        () -> new PostingRequest("tenant", transfer, "caller", missing, "hash", null, null, LINES),
        "idempotencyKey");
    assertInvalid(
        () -> new PostingRequest("tenant", transfer, "caller", "key", missing, null, null, LINES),
        "requestHash");
  }

  @Test
  void reversedTransactionGoesWithTheKindReversal() {
    var original = UUID.randomUUID();
    assertInvalid(() -> ofKind(null, null), "kind");
    assertInvalid(() -> ofKind(TransactionKind.TRANSFER, original), "reversesTransactionId");
    assertInvalid(() -> ofKind(TransactionKind.REVERSAL, null), "reversesTransactionId");
    assertThat(ofKind(TransactionKind.REVERSAL, original).reversesTransactionId())
        .isEqualTo(original);
  }

  /** The database counts characters, and Java counts some of them as two. */
  @Test
  void rejectsNoteLongerThan140Characters() {
    for (var character : List.of("a", "ệ", "😀")) {
      assertThat(withNote(character.repeat(140)).note()).hasSize(140 * character.length());
      assertInvalid(() -> withNote(character.repeat(141)), "note");
    }
    assertThat(withNote(null).note()).isNull();
  }

  @Test
  void laterChangesOfTheListDoNotReachTheRequest() {
    var lines = new ArrayList<>(LINES);
    var request = request(lines);
    lines.clear();
    assertThat(request.lines()).isEqualTo(LINES);
  }

  private static void assertInvalid(ThrowingCallable make, String field) {
    assertThatThrownBy(make)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith(field);
  }

  private static List<PostingLine> lines(long debit, long credit) {
    return Stream.of(
            new PostingLine(SENDER, DEBIT, debit), new PostingLine(RECIPIENT, CREDIT, credit))
        .toList();
  }

  private static PostingRequest request(List<PostingLine> lines) {
    return new PostingRequest(
        "tenant", TransactionKind.TRANSFER, "caller", "key", "hash", null, null, lines);
  }

  private static PostingRequest ofKind(TransactionKind kind, UUID reverses) {
    return new PostingRequest("tenant", kind, "caller", "key", "hash", reverses, null, LINES);
  }

  private static PostingRequest withNote(String note) {
    return new PostingRequest(
        "tenant", TransactionKind.TRANSFER, "caller", "key", "hash", null, note, LINES);
  }
}
