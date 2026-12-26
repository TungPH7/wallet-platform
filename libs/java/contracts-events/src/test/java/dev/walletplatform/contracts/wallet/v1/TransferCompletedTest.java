package dev.walletplatform.contracts.wallet.v1;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Descriptors.FieldDescriptor;
import com.google.protobuf.Timestamp;
import org.junit.jupiter.api.Test;

class TransferCompletedTest {

  @Test
  void messageHasTheAgreedNameFieldNumbersAndTypes_IT20() {
    assertThat(TransferCompleted.getDescriptor().getFullName())
        .isEqualTo("walletplatform.wallet.v1.TransferCompleted");
    assertThat(TransferCompleted.getDescriptor().getFields())
        .extracting(FieldDescriptor::getNumber, FieldDescriptor::getName, FieldDescriptor::getType)
        .extracting(tuple -> tuple.toList().toString())
        .contains(
            "[1, event_id, STRING]",
            "[2, tenant_id, STRING]",
            "[3, transfer_id, STRING]",
            "[4, from_wallet_number, STRING]",
            "[5, to_wallet_number, STRING]",
            "[6, sender_subject, STRING]",
            "[7, recipient_subject, STRING]",
            "[8, amount, INT64]",
            "[9, currency, STRING]",
            "[10, occurred_at, MESSAGE]");
  }

  @Test
  void largestAmountAndTimestampSurviveSerialization_IT20() throws Exception {
    TransferCompleted event =
        TransferCompleted.newBuilder()
            .setEventId("event-1")
            .setAmount(9_007_199_254_740_991L)
            .setOccurredAt(Timestamp.newBuilder().setSeconds(1_800_000_000L).setNanos(123_000_000))
            .build();

    assertThat(TransferCompleted.parseFrom(event.toByteArray())).isEqualTo(event);
  }
}
