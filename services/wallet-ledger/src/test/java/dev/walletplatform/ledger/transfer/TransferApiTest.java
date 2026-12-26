package dev.walletplatform.ledger.transfer;

import static dev.walletplatform.ledger.LedgerClient.caller;
import static dev.walletplatform.ledger.LedgerClient.transferBody;
import static org.assertj.core.api.Assertions.assertThat;

import dev.walletplatform.ledger.LedgerClient;
import dev.walletplatform.ledger.LedgerClient.Answer;
import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.SampleUsers;
import dev.walletplatform.ledger.posting.LedgerPostingService;
import dev.walletplatform.ledger.posting.TestLedger;
import dev.walletplatform.ledger.posting.TestLedger.Wallet;
import dev.walletplatform.ledger.security.CallerContext;
import dev.walletplatform.support.errors.ErrorCatalog;
import java.net.http.HttpRequest.BodyPublishers;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The two operations of the contract over HTTP. */
class TransferApiTest {

  private static final long HIGHEST = 9_007_199_254_740_991L;
  private static final String EMOJI = "\uD83C\uDF5C";
  private static final ErrorCatalog CATALOG = ErrorCatalog.load();

  private static ConfigurableApplicationContext application;
  private static LedgerClient client;

  private TestLedger ledger;
  private Wallet sender;
  private Wallet recipient;
  private CallerContext caller;

  @BeforeAll
  static void start() {
    application =
        LedgerPostgres.shared()
            .newDatabase()
            .startWebApplication(LedgerClient::addCallerFilter, SampleUsers.settings());
    client = new LedgerClient(application);
  }

  @AfterAll
  static void stop() {
    client.close();
    application.close();
  }

  @BeforeEach
  void openWallets() {
    ledger =
        new TestLedger(
            application.getBean(LedgerPostingService.class), application.getBean(JdbcClient.class));
    sender = ledger.openWallet(1_000);
    recipient = ledger.openWallet(0);
    caller = caller(ledger, sender);
  }

  @Test
  void returns201ThenReplays200WithHeader_IT15_IT16() {
    var body = transferBody(recipient.number(), 150, null);

    var first = client.transfer(caller, "K", body);
    var second = client.transfer(caller, "K", body);

    assertThat(first.status()).isEqualTo(201);
    assertThat(first.header("Idempotent-Replayed")).isNull();
    assertThat(first.json().get("fromWalletNumber").stringValue()).isEqualTo(sender.number());
    assertThat(first.json().get("toWalletNumber").stringValue()).isEqualTo(recipient.number());
    assertThat(first.json().get("amount").longValue()).isEqualTo(150);
    assertThat(first.json().get("currency").stringValue()).isEqualTo("VND");
    assertThat(Instant.parse(first.json().get("createdAt").stringValue()))
        .isBetween(Instant.now().minusSeconds(3_600), Instant.now().plusSeconds(3_600));
    assertThat(second.status()).isEqualTo(200);
    assertThat(second.header("Idempotent-Replayed")).isEqualTo("true");
    assertThat(second.body()).isEqualTo(first.body());
    assertThat(ledger.balance(sender.id())).isEqualTo(850);
  }

  @Test
  void missingIdempotencyKeyIs400_IT15() {
    assertRefused(
        () -> client.transfer(caller, null, transferBody(recipient.number(), 150, null)),
        "IDEMPOTENCY_KEY_REQUIRED");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "two words", "\"quoted\"", "a,b", "65"})
  void malformedIdempotencyKeyIs400(String key) {
    var value = key.equals("65") ? "k".repeat(65) : key;
    assertRefused(
        () -> client.transfer(caller, value, transferBody(recipient.number(), 150, null)),
        "IDEMPOTENCY_KEY_INVALID");
  }

  @Test
  void twoIdempotencyKeysAre400() {
    assertRefused(
        () ->
            client.transfer(
                caller,
                "K",
                transferBody(recipient.number(), 150, null),
                "Idempotency-Key",
                "another-key"),
        "IDEMPOTENCY_KEY_INVALID");
  }

  @Test
  void longestIdempotencyKeyIsAccepted() {
    var key = "Az09_-" + "k".repeat(58);
    assertThat(key).hasSize(64);
    assertThat(client.transfer(caller, key, transferBody(recipient.number(), 150, null)).status())
        .isEqualTo(201);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "0",
        "-0",
        "-1",
        "1.5",
        "1.0",
        "1e2",
        "\"abc\"",
        "\"150\"",
        "true",
        "null",
        "[150]",
        // Both would be the highest valid amount after rounding to a floating-point number.
        "9007199254740991.4",
        "9007199254740990.6",
        "9007199254740992",
        "9007199254740993",
        "9223372036854775807",
        "9223372036854775808",
        "-9223372036854775809",
        // 2^64 + 150, which is 150 when only the lower 64 bits are kept.
        "18446744073709551766",
        "1e400",
      })
  void amountOutsideTheRulesIsRefused(String amount) {
    assertRefused(
        () ->
            client.transfer(caller, "K", body("\"" + recipient.number() + "\"", amount, "\"VND\"")),
        "INVALID_AMOUNT");
  }

  @Test
  void highestAmountIsTransferredExactly() {
    var rich = ledger.openWallet(HIGHEST);

    var answer =
        client.transfer(caller(ledger, rich), "K", transferBody(recipient.number(), HIGHEST, null));

    assertThat(answer.status()).isEqualTo(201);
    assertThat(answer.body()).contains("\"amount\":" + HIGHEST);
    assertThat(ledger.balance(recipient.id())).isEqualTo(HIGHEST);
    assertThat(client.wallet(caller(ledger, recipient)).body()).contains("\"balance\":" + HIGHEST);
  }

  static Stream<Arguments> bodiesWithAWrongField() {
    return Stream.of(
        Arguments.of("INVALID_AMOUNT", "{\"toWalletNumber\":\"%s\",\"currency\":\"VND\"}"),
        Arguments.of("INVALID_CURRENCY", "{\"toWalletNumber\":\"%s\",\"amount\":150}"),
        Arguments.of("INVALID_CURRENCY", body("\"%s\"", "150", "704")),
        Arguments.of("INVALID_CURRENCY", body("\"%s\"", "150", "null")),
        Arguments.of("INVALID_CURRENCY", body("\"%s\"", "150", "\"vnd\"")),
        Arguments.of("INVALID_CURRENCY", body("\"%s\"", "150", "\"\"")),
        Arguments.of("UNSUPPORTED_CURRENCY", body("\"%s\"", "150", "\"USD\"")),
        Arguments.of("INVALID_WALLET_NUMBER", "{\"amount\":150,\"currency\":\"VND\"}"),
        Arguments.of("INVALID_WALLET_NUMBER", body("\"12345\"", "150", "\"VND\"")),
        Arguments.of("INVALID_WALLET_NUMBER", body("\"abcdefghij\"", "150", "\"VND\"")),
        Arguments.of("INVALID_WALLET_NUMBER", body("\"%s \"", "150", "\"VND\"")),
        Arguments.of("INVALID_WALLET_NUMBER", body("\"%s\\n\"", "150", "\"VND\"")),
        Arguments.of("INVALID_WALLET_NUMBER", body("1234567890", "150", "\"VND\"")),
        // Digits, but of another script.
        Arguments.of("INVALID_WALLET_NUMBER", body("\"٠٠٠٠٠٠٠٠٠٢\"", "150", "\"VND\"")),
        Arguments.of("INVALID_NOTE", body("\"%s\"", "150", "\"VND\",\"note\":5")),
        Arguments.of("INVALID_NOTE", body("\"%s\"", "150", "\"VND\",\"note\":null")),
        Arguments.of("INVALID_NOTE", body("\"%s\"", "150", "\"VND\",\"note\":\"a\\u0000b\"")),
        Arguments.of("INVALID_NOTE", body("\"%s\"", "150", "\"VND\",\"note\":\"\\ud83c\"")),
        Arguments.of("MALFORMED_BODY", ""),
        Arguments.of("MALFORMED_BODY", "transfer 150"),
        Arguments.of("MALFORMED_BODY", "null"),
        Arguments.of("MALFORMED_BODY", "[]"),
        Arguments.of("MALFORMED_BODY", "{\"toWalletNumber\":"),
        Arguments.of("MALFORMED_BODY", body("\"%s\"", "150", "\"VND\"") + "{}"),
        Arguments.of("MALFORMED_BODY", body("\"%s\"", "150", "\"VND\",\"amount\":151")),
        Arguments.of("MALFORMED_BODY", body("\"%s\"", "9".repeat(2_000), "\"VND\"")),
        Arguments.of("MALFORMED_BODY", "[".repeat(5_000)));
  }

  @ParameterizedTest
  @MethodSource("bodiesWithAWrongField")
  void wrongFieldIsRefusedWithItsOwnCode(String code, String body) {
    assertRefused(() -> client.transfer(caller, "K", body.replace("%s", recipient.number())), code);
  }

  @Test
  void bodyThatIsNotUtf8Is400() {
    var body = transferBody(recipient.number(), 150, "é").getBytes(StandardCharsets.ISO_8859_1);
    assertRefused(
        () -> client.transfer(caller, "K", "application/json", BodyPublishers.ofByteArray(body)),
        "MALFORMED_BODY");
  }

  @Test
  void unknownFieldIsIgnored() {
    var answer =
        client.transfer(
            caller,
            "K",
            body("\"" + recipient.number() + "\"", "150", "\"VND\",\"color\":\"red\""));
    assertThat(answer.status()).isEqualTo(201);
    assertThat(answer.json().has("color")).isFalse();
  }

  @Test
  void noteLongerThan140IsRejected() {
    assertRefused(
        () -> client.transfer(caller, "K", transferBody(recipient.number(), 1, "x".repeat(141))),
        "INVALID_NOTE");
    assertRefused(
        () -> client.transfer(caller, "K", transferBody(recipient.number(), 1, EMOJI.repeat(141))),
        "INVALID_NOTE");

    for (var note : new String[] {"x".repeat(140), EMOJI.repeat(140)}) {
      var answer =
          client.transfer(caller, "K" + note.length(), transferBody(recipient.number(), 1, note));
      assertThat(answer.status()).isEqualTo(201);
      assertThat(answer.json().get("note").stringValue()).isEqualTo(note);
    }
  }

  @Test
  void noteIsReturnedAndReplayed_IT16() {
    var note = "Tiền ăn trưa | 'x'; --";
    var body = transferBody(recipient.number(), 150, note);

    var first = client.transfer(caller, "K", body);
    var second = client.transfer(caller, "K", body);
    assertThat(first.status()).isEqualTo(201);
    assertThat(first.json().get("note").stringValue()).isEqualTo(note);
    assertThat(second.status()).isEqualTo(200);
    assertThat(second.json().get("note").stringValue()).isEqualTo(note);

    var different = client.transfer(caller, "K", transferBody(recipient.number(), 150, "dinner"));
    assertThat(different.status()).isEqualTo(422);
    assertThat(different.code()).isEqualTo("IDEMPOTENCY_KEY_REUSED");

    var without = transferBody(recipient.number(), 150, null);
    assertThat(client.transfer(caller, "K2", without).json().has("note")).isFalse();
    assertThat(client.transfer(caller, "K2", without).json().has("note")).isFalse();

    // An empty note is a note.
    var empty = transferBody(recipient.number(), 150, "");
    assertThat(client.transfer(caller, "K3", empty).json().get("note").stringValue()).isEmpty();
    assertThat(client.transfer(caller, "K2", empty).code()).isEqualTo("IDEMPOTENCY_KEY_REUSED");
  }

  @Test
  void businessRulesAnswer422() {
    assertRefused(
        () -> client.transfer(caller, "K", transferBody(sender.number(), 150, null)),
        "SAME_WALLET");
    assertRefused(
        () -> client.transfer(caller, "K", transferBody(recipient.number(), 1_001, null)),
        "INSUFFICIENT_FUNDS");
    var full = ledger.openWallet(HIGHEST);
    assertRefused(
        () -> client.transfer(caller, "K", transferBody(full.number(), 1, null)),
        "BALANCE_LIMIT_EXCEEDED");
  }

  /** The two answers are equal to the byte: nothing tells that the wallet exists elsewhere. */
  @Test
  void walletOfAnotherTenantLooksLikeNoWallet_IT11() {
    var other =
        new TestLedger(
            application.getBean(LedgerPostingService.class), application.getBean(JdbcClient.class));
    other.openWallet(0);
    other.openWallet(0);
    var foreign = other.openWallet(0);

    var otherBefore = other.contents();

    var foreignAnswer =
        assertRefused(
            () -> client.transfer(caller, "K", transferBody(foreign.number(), 150, null)),
            "WALLET_NOT_FOUND");
    assertThat(other.contents()).isEqualTo(otherBefore);
    var unknownAnswer = client.transfer(caller, "K", transferBody("9999999999", 150, null));

    assertThat(unknownAnswer.status()).isEqualTo(foreignAnswer.status());
    assertThat(unknownAnswer.body()).isEqualTo(foreignAnswer.body());
    assertThat(unknownAnswer.response().headers().map().keySet())
        .isEqualTo(foreignAnswer.response().headers().map().keySet());
  }

  @Test
  void callWithoutCallerContextIs401() {
    assertRefused(
        () -> client.transfer(null, "K", transferBody(recipient.number(), 150, null)),
        "UNAUTHENTICATED");
    assertThat(client.wallet(null).status()).isEqualTo(401);
    assertThat(client.wallet(null).code()).isEqualTo("UNAUTHENTICATED");
  }

  @Test
  void walletMeReturnsOwnBalance_IT03() {
    for (var user :
        Stream.concat(SampleUsers.ofFirstTenant().stream(), SampleUsers.ofSecondTenant().stream())
            .toList()) {
      var wallet = client.wallet(new CallerContext(user.tenantId(), user.id()));
      assertThat(wallet.status()).isEqualTo(200);
      assertThat(wallet.json().get("walletNumber").stringValue()).isEqualTo(user.walletNumber());
      assertThat(wallet.json().get("balance").longValue()).isEqualTo(user.openingBalance());
      assertThat(wallet.json().get("currency").stringValue()).isEqualTo("VND");
    }
  }

  @Test
  void walletMeWithoutWalletIs404() {
    var stranger = client.wallet(new CallerContext(ledger.tenant, "stranger"));
    assertThat(stranger.status()).isEqualTo(404);
    assertThat(stranger.code()).isEqualTo("WALLET_NOT_FOUND");
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {"|vi", "en|en", "en-GB,vi;q=0.5|en", "vi,en;q=0.9|vi", "fr|vi", "e_n;;q|vi"})
  void errorsAreLocalised_IT06(String acceptLanguage, String language) {
    var headers =
        acceptLanguage == null ? new String[0] : new String[] {"Accept-Language", acceptLanguage};
    var answer =
        client.transfer(caller, "K", transferBody(recipient.number(), 1_001, null), headers);

    assertThat(answer.code()).isEqualTo("INSUFFICIENT_FUNDS");
    var message = CATALOG.message("INSUFFICIENT_FUNDS", Locale.of(language));
    assertThat(answer.json().get("title").stringValue()).isEqualTo(message);
    assertThat(answer.json().get("detail").stringValue()).isEqualTo(message);
  }

  /** Every other test checks its answers too; here is one of each kind in one place. */
  @Test
  void responsesMatchOpenApi() {
    var body = transferBody(recipient.number(), 150, "lunch");
    assertThat(
            Stream.of(
                    client.wallet(caller),
                    client.wallet(null),
                    client.transfer(caller, "K", body),
                    client.transfer(caller, "K", body),
                    client.transfer(caller, "K", "{}"),
                    client.transfer(null, "K", body),
                    client.transfer(caller, "K2", transferBody("9999999999", 150, null)),
                    client.transfer(caller, "K2", transferBody(sender.number(), 150, null)),
                    client.transfer(caller, "K2", " ".repeat(17_000)),
                    client.transfer(caller, "K2", "text/plain", BodyPublishers.ofString(body)))
                .map(Answer::status))
        .containsExactly(200, 401, 201, 200, 400, 401, 404, 422, 413, 415);
  }

  /** The call gets the error of the catalog and writes nothing. */
  private Answer assertRefused(Supplier<Answer> call, String code) {
    var before = ledger.contents();
    var answer = call.get();
    assertThat(answer.code()).as(answer.toString()).isEqualTo(code);
    assertThat(answer.status()).isEqualTo(CATALOG.status(code));
    assertThat(answer.json().get("status").intValue()).isEqualTo(CATALOG.status(code));
    assertThat(answer.header("Content-Type")).isEqualTo("application/problem+json");
    assertThat(ledger.contents()).isEqualTo(before);
    return answer;
  }

  /** A body with the three required fields, each written as it is given. */
  private static String body(String toWalletNumber, String amount, String currency) {
    return "{\"toWalletNumber\":%s,\"amount\":%s,\"currency\":%s}"
        .formatted(toWalletNumber, amount, currency);
  }
}
