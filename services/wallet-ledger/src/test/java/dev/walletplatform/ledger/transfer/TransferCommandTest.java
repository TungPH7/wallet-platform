package dev.walletplatform.ledger.transfer;

import static org.assertj.core.api.Assertions.assertThat;

import java.text.Normalizer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class TransferCommandTest {

  @Test
  void hashIsTheOneThatIsDocumented() {
    // printf '0000000002|150000|VND' | sha256sum, and the same with '|lunch' at the end
    assertThat(hash("0000000002", 150_000, null))
        .isEqualTo("02da0efccaef0eb6c91d40cd5069ff92cb986b06ce412721f3e7dd9a800672d9");
    assertThat(hash("0000000002", 150_000, "lunch"))
        .isEqualTo("38359c2f2234852677c92980da789fb949ea59632b69e8b19c533504e9b09074");
  }

  @Test
  void anyDifferenceInTheContentChangesTheHash() {
    var note = "Tiền ăn trưa";
    var hashes =
        Stream.of(
                hash("0000000002", 150_000, null),
                hash("0000000003", 150_000, null),
                hash("0000000002", 150_001, null),
                hash("0000000002", 150_000, ""),
                hash("0000000002", 150_000, " "),
                hash("0000000002", 150_000, Normalizer.normalize(note, Normalizer.Form.NFC)),
                hash("0000000002", 150_000, Normalizer.normalize(note, Normalizer.Form.NFD)))
            .toList();
    assertThat(hashes).doesNotHaveDuplicates();
  }

  @Test
  void keyAndCallerAreNotPartOfTheHash() {
    assertThat(
            new TransferCommand("other", "other", "other", "0000000002", 1, "VND", null)
                .requestHash())
        .isEqualTo(hash("0000000002", 1, null));
  }

  private static String hash(String toWalletNumber, long amount, String note) {
    return new TransferCommand("tenant", "caller", "K", toWalletNumber, amount, "VND", note)
        .requestHash();
  }
}
