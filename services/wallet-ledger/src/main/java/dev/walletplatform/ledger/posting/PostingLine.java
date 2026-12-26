package dev.walletplatform.ledger.posting;

import java.util.UUID;
import org.springframework.util.Assert;

/**
 * One entry to write: a debit or a credit of one account.
 *
 * @param amount from 1 to {@link Money#MAX_AMOUNT}
 */
public record PostingLine(UUID accountId, Direction direction, long amount) {

  public PostingLine {
    Assert.notNull(accountId, "accountId is missing");
    Assert.notNull(direction, "direction is missing");
    Assert.isTrue(
        amount > 0 && amount <= Money.MAX_AMOUNT,
        () -> "amount must be from 1 to %d: %d".formatted(Money.MAX_AMOUNT, amount));
  }

  PostingLine mirrored() {
    return new PostingLine(accountId, direction.opposite(), amount);
  }

  /** What the line adds to the balance of its account. */
  long balanceChange() {
    return direction == Direction.CREDIT ? amount : -amount;
  }
}
