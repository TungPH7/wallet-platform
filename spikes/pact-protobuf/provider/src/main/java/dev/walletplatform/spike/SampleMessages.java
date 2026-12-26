package dev.walletplatform.spike;

import com.google.protobuf.Message;

/** Builds the provider's message: a valid one, or one with a mistake the contract must catch. */
public final class SampleMessages {

  private static final String TRANSFER_ID = "0b8f6f0a-0000-4000-8000-000000000002";
  private static final long AMOUNT = 275_000L;

  private SampleMessages() {}

  public static Message create(String kind) {
    return switch (kind) {
      case "valid" -> sample(TRANSFER_ID, AMOUNT);
      case "amount-as-string" ->
          dev.walletplatform.spike.broken.v1.TransferSample.newBuilder()
              .setTransferId(TRANSFER_ID)
              .setAmount(Long.toString(AMOUNT))
              .build();
      // proto3 does not write a field that holds its default value, so these two leave it out.
      case "amount-zero" -> sample(TRANSFER_ID, 0L);
      case "transfer-id-empty" -> sample("", AMOUNT);
      default -> throw new IllegalArgumentException("unknown message kind: " + kind);
    };
  }

  private static Message sample(String transferId, long amount) {
    return dev.walletplatform.spike.v1.TransferSample.newBuilder()
        .setTransferId(transferId)
        .setAmount(amount)
        .build();
  }
}
