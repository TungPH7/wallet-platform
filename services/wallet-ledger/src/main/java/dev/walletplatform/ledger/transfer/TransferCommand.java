package dev.walletplatform.ledger.transfer;

import dev.walletplatform.ledger.posting.Money;
import dev.walletplatform.ledger.web.LedgerErrorCode;
import dev.walletplatform.ledger.web.LedgerException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * A wish to transfer money from the wallet of the initiator. A command with a value that no
 * transfer can have is refused here, with the error code for that value.
 *
 * @param note null when the caller gave none, which is not the same as an empty one
 */
public record TransferCommand(
    String tenantId,
    String initiatorSubject,
    String idempotencyKey,
    String toWalletNumber,
    long amount,
    String currency,
    String note) {

  private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9_-]{1,64}");
  private static final Pattern WALLET_NUMBER = Pattern.compile("[0-9]{10}");
  private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");
  private static final int MAX_NOTE_LENGTH = 140;

  public TransferCommand {
    if (idempotencyKey == null) {
      throw new LedgerException(LedgerErrorCode.IDEMPOTENCY_KEY_REQUIRED);
    }
    require(matches(IDEMPOTENCY_KEY, idempotencyKey), LedgerErrorCode.IDEMPOTENCY_KEY_INVALID);
    require(matches(WALLET_NUMBER, toWalletNumber), LedgerErrorCode.INVALID_WALLET_NUMBER);
    require(amount >= 1 && amount <= Money.MAX_AMOUNT, LedgerErrorCode.INVALID_AMOUNT);
    require(matches(CURRENCY, currency), LedgerErrorCode.INVALID_CURRENCY);
    require(note == null || isStorable(note), LedgerErrorCode.INVALID_NOTE);
  }

  /**
   * Stands for the content of the command: two commands with the same key are the same command when
   * their hashes are equal. SHA-256, in hexadecimal, of the UTF-8 text {@code
   * <toWalletNumber>|<amount>|<currency>}, followed by {@code |<note>} when there is a note. The
   * note goes in exactly as it came, without trimming or Unicode normalisation. Only the note can
   * hold a "|" and it comes last, so two different commands never make the same text.
   */
  String requestHash() {
    var content = toWalletNumber + "|" + amount + "|" + currency + (note == null ? "" : "|" + note);
    try {
      var digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(content.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e); // Every Java platform has SHA-256.
    }
  }

  /**
   * At most 140 characters, counted as PostgreSQL and OpenAPI do: an emoji is one, not two. A text
   * of PostgreSQL cannot hold U+0000, and half of a surrogate pair is no character at all.
   */
  private static boolean isStorable(String note) {
    return note.codePointCount(0, note.length()) <= MAX_NOTE_LENGTH
        && note.codePoints().noneMatch(c -> c == 0 || Character.getType(c) == Character.SURROGATE);
  }

  private static boolean matches(Pattern pattern, String value) {
    return value != null && pattern.matcher(value).matches();
  }

  private static void require(boolean valid, LedgerErrorCode otherwise) {
    if (!valid) {
      throw new LedgerException(otherwise);
    }
  }
}
