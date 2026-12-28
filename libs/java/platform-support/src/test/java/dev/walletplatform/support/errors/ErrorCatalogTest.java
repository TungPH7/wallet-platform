package dev.walletplatform.support.errors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.StringReader;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ErrorCatalogTest {

  private static final Locale ENGLISH = Locale.ENGLISH;
  private static final Locale VIETNAMESE = Locale.of("vi");

  /** The codes and statuses that decision 0025, point 22, lists. */
  private static final Map<Integer, List<String>> CODES =
      Map.ofEntries(
          Map.entry(
              400,
              List.of(
                  "INVALID_AMOUNT",
                  "INVALID_CURRENCY",
                  "UNSUPPORTED_CURRENCY",
                  "INVALID_WALLET_NUMBER",
                  "INVALID_NOTE",
                  "MALFORMED_BODY",
                  "INVALID_LIMIT",
                  "IDEMPOTENCY_KEY_REQUIRED",
                  "IDEMPOTENCY_KEY_INVALID")),
          Map.entry(401, List.of("UNAUTHENTICATED")),
          Map.entry(403, List.of("TENANT_MISMATCH", "ORIGIN_NOT_ALLOWED")),
          Map.entry(404, List.of("NOT_FOUND", "WALLET_NOT_FOUND", "UNKNOWN_TENANT_HOST")),
          Map.entry(405, List.of("METHOD_NOT_ALLOWED")),
          Map.entry(413, List.of("PAYLOAD_TOO_LARGE")),
          Map.entry(415, List.of("UNSUPPORTED_MEDIA_TYPE")),
          Map.entry(
              422,
              List.of(
                  "INSUFFICIENT_FUNDS",
                  "SAME_WALLET",
                  "IDEMPOTENCY_KEY_REUSED",
                  "BALANCE_LIMIT_EXCEEDED")),
          Map.entry(500, List.of("INTERNAL_ERROR")),
          Map.entry(503, List.of("UPSTREAM_UNAVAILABLE", "DEPENDENCY_TIMEOUT")),
          Map.entry(504, List.of("UPSTREAM_TIMEOUT")));

  private final ErrorCatalog catalog = ErrorCatalog.load();

  @Test
  void catalogEntriesHaveStatusAndBothLanguages_IT06() {
    assertThat(
            catalog.entries().stream()
                .collect(Collectors.toMap(ErrorEntry::code, ErrorEntry::status)))
        .isEqualTo(
            CODES.entrySet().stream()
                .flatMap(group -> group.getValue().stream().map(c -> Map.entry(c, group.getKey())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
    assertThat(catalog.entries())
        .allSatisfy(entry -> {
          assertThat(entry.status()).isBetween(400, 599);
          assertThat(entry.vietnamese()).isNotBlank();
          assertThat(entry.english()).isNotBlank().isNotEqualTo(entry.vietnamese());
          assertThat(catalog.status(entry.code())).isEqualTo(entry.status());
          assertThat(catalog.message(entry.code(), VIETNAMESE)).isEqualTo(entry.vietnamese());
          assertThat(catalog.message(entry.code(), ENGLISH)).isEqualTo(entry.english());
        });
  }

  @Test
  void anyLanguageButEnglishGetsVietnamese() {
    var vietnamese = catalog.message("INTERNAL_ERROR", VIETNAMESE);
    assertThat(catalog.message("INTERNAL_ERROR", Locale.FRENCH)).isEqualTo(vietnamese);
    assertThat(catalog.message("INTERNAL_ERROR", Locale.UK)).isNotEqualTo(vietnamese);
  }

  @Test
  void unknownCodeIsRefused() {
    assertThatThrownBy(() -> catalog.status("NO_SUCH_CODE"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("NO_SUCH_CODE");
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "en|en",
        "EN|en",
        "en-US|en",
        "en-US,en;q=0.9,vi;q=0.8|en",
        "vi;q=0.8,en;q=0.9|en",
        "fr,en;q=0.5|en",
        "vi|vi",
        "vi-VN,vi;q=0.9,en;q=0.8|vi",
        "en;q=0.3,vi;q=0.7|vi",
        "fr|vi",
        "*|vi",
        "en;q=0|vi",
        "en;q=0,vi|vi",
        "en,|en",
        "' en , ,'|en",
        "en;q=0.1234|en",
        "vi;q=0.1234,en;q=0.1235|en",
        "en;q=1.0000|en",
        "en;q=.5|en",
        "en;q =0.5|en",
        "en-*|en",
      })
  void acceptLanguageChoosesTheLanguage_IT06(String header, String language) {
    assertThat(ErrorCatalog.preferredLocale(header).getLanguage()).isEqualTo(language);
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(
      strings = {
        "",
        " ",
        ",",
        "en;q=high",
        "en;q=7",
        "e_n",
        "@#!",
        ";;;",
        "en;q=0.5;q",
        ",en",
        "en,,vi;q=0.1",
        "en;q=1.0001",
        "en;q=",
        "en;q=.",
        "en\t;q=0.5",
        "en-"
      })
  void missingOrMalformedAcceptLanguageGivesVietnamese_IT06(String header) {
    assertThat(ErrorCatalog.preferredLocale(header).getLanguage()).isEqualTo("vi");
  }

  @Test
  void incompleteOrRepeatedEntriesAreRefused() {
    var entry =
        """
          - code: %s
            status: %s
            messages:
              vi: Lỗi.
              en: %s
        """;
    var good = entry.formatted("SOME_ERROR", "400", "Error.");

    assertThat(read(good).status("SOME_ERROR")).isEqualTo(400);
    assertRefused(good + good, "errors[1].code");
    assertRefused(entry.formatted("some_error", "400", "Error."), "errors[0].code");
    assertRefused(entry.formatted("SOME_ERROR", "200", "Error."), "errors[0].status");
    assertRefused(entry.formatted("SOME_ERROR", "600", "Error."), "errors[0].status");
    assertRefused(entry.formatted("SOME_ERROR", "400", "''"), "errors[0].messages.en");
  }

  private static void assertRefused(String entries, String field) {
    assertThatThrownBy(() -> read(entries))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("test.yaml: " + field + ":");
  }

  private static ErrorCatalog read(String entries) {
    return ErrorCatalog.read("test.yaml", new StringReader("errors:\n" + entries));
  }
}
