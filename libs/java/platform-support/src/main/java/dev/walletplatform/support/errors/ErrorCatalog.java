package dev.walletplatform.support.errors;

import dev.walletplatform.support.yaml.YamlNode;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The error codes of the platform with their HTTP status and text, from
 * contracts/errors/error-codes.yaml. The build puts that file into this artifact.
 */
public final class ErrorCatalog {

  private static final String FILE = "error-codes.yaml";
  private static final Locale VIETNAMESE = Locale.of("vi");
  private static final List<Locale> LANGUAGES = List.of(VIETNAMESE, Locale.ENGLISH);

  private final Map<String, ErrorEntry> entries;

  private ErrorCatalog(Map<String, ErrorEntry> entries) {
    this.entries = entries;
  }

  public static ErrorCatalog load() {
    try (var stream = ErrorCatalog.class.getResourceAsStream(FILE)) {
      if (stream == null) {
        throw new IllegalStateException(FILE + " is not in the artifact platform-support");
      }
      return read(FILE, new InputStreamReader(stream, StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read " + FILE, e);
    }
  }

  static ErrorCatalog read(String name, Reader reader) {
    var entries = new LinkedHashMap<String, ErrorEntry>();
    for (var node : YamlNode.read(name, reader).mappings("errors")) {
      var code = node.text("code");
      if (!code.matches("[A-Z][A-Z_]*")) {
        throw node.invalid("code", "must be capital letters and underscores");
      }
      var status = node.wholeNumber("status");
      if (status < 400 || status > 599) {
        throw node.invalid("status", "must be from 400 to 599");
      }
      var messages = node.mapping("messages");
      var entry =
          new ErrorEntry(code, Math.toIntExact(status), messages.text("vi"), messages.text("en"));
      if (entries.put(code, entry) != null) {
        throw node.invalid("code", "another entry has the same code");
      }
    }
    return new ErrorCatalog(entries);
  }

  /**
   * The language for an Accept-Language header: English or Vietnamese, whichever the header
   * prefers. Vietnamese when the header is missing, malformed, or names neither.
   */
  public static Locale preferredLocale(String acceptLanguage) {
    if (acceptLanguage == null) {
      return VIETNAMESE;
    }
    try {
      var match = Locale.lookup(Locale.LanguageRange.parse(acceptLanguage), LANGUAGES);
      return match == null ? VIETNAMESE : match;
    } catch (IllegalArgumentException e) {
      return VIETNAMESE;
    }
  }

  /** Every entry, in the order of the file. */
  public Collection<ErrorEntry> entries() {
    return List.copyOf(entries.values());
  }

  public int status(String code) {
    return entry(code).status();
  }

  /** The text in English for an English locale, and in Vietnamese for any other. */
  public String message(String code, Locale locale) {
    var entry = entry(code);
    return locale.getLanguage().equals(Locale.ENGLISH.getLanguage())
        ? entry.english()
        : entry.vietnamese();
  }

  private ErrorEntry entry(String code) {
    var entry = entries.get(code);
    if (entry == null) {
      throw new IllegalArgumentException("The error catalog has no code " + code);
    }
    return entry;
  }
}
