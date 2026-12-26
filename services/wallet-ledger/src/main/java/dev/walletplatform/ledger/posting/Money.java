package dev.walletplatform.ledger.posting;

/** Amounts are whole numbers in the smallest unit of the currency (decision 0025, point 1). */
public final class Money {

  /**
   * The highest amount of one entry, and the highest balance of a user wallet: 2^53 - 1, the
   * largest whole number that every reader of JSON gets exactly. A limit of the number type, so it
   * is not a setting.
   */
  public static final long MAX_AMOUNT = 9007199254740991L;

  private Money() {}
}
