package dev.walletplatform.support.yaml;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

/**
 * A mapping of a YAML file. Every value read from it is required; the error for a missing or wrong
 * one names the file and the field, for example {@code tenants[0].users[1].id}.
 */
public final class YamlNode {

  private final String file;
  private final String location;
  private final Map<?, ?> values;

  private YamlNode(String file, String location, Object value) {
    this.file = file;
    this.location = location;
    if (!(value instanceof Map<?, ?> mapping)) {
      throw new IllegalArgumentException(
          "%s: %s: must be a mapping".formatted(file, location.isEmpty() ? "content" : location));
    }
    this.values = mapping;
  }

  /** Reads a file that holds one mapping. */
  public static YamlNode load(Path file) {
    try (var reader = Files.newBufferedReader(file)) {
      return read(file.toString(), reader);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read " + file, e);
    }
  }

  /** Reads a text that holds one mapping. The errors call it by the given name. */
  public static YamlNode read(String name, Reader reader) {
    var options = new LoaderOptions();
    options.setAllowDuplicateKeys(false);
    try {
      return new YamlNode(name, "", new Yaml(new SafeConstructor(options)).load(reader));
    } catch (YAMLException e) {
      throw new IllegalArgumentException(name + ": not valid YAML: " + e.getMessage(), e);
    }
  }

  public YamlNode mapping(String field) {
    return new YamlNode(file, locationOf(field), values.get(field));
  }

  /** The mappings of a list that is not empty. */
  public List<YamlNode> mappings(String field) {
    if (!(values.get(field) instanceof List<?> items) || items.isEmpty()) {
      throw invalid(field, "must be a list with at least one item");
    }
    return IntStream.range(0, items.size())
        .mapToObj(i -> new YamlNode(file, "%s[%d]".formatted(locationOf(field), i), items.get(i)))
        .toList();
  }

  public String text(String field) {
    if (!(values.get(field) instanceof String text) || text.isBlank()) {
      throw invalid(field, "must be a text that is not blank");
    }
    return text;
  }

  /** A whole number of at most 64 bits, zero or more. */
  public long wholeNumber(String field) {
    var value = values.get(field);
    if (!(value instanceof Integer || value instanceof Long) || ((Number) value).longValue() < 0) {
      throw invalid(field, "must be a whole number, zero or more, of at most 64 bits");
    }
    return ((Number) value).longValue();
  }

  /** An error about a field of this mapping. The caller throws it. */
  public IllegalArgumentException invalid(String field, String problem) {
    return new IllegalArgumentException("%s: %s: %s".formatted(file, locationOf(field), problem));
  }

  private String locationOf(String field) {
    return location.isEmpty() ? field : location + "." + field;
  }
}
