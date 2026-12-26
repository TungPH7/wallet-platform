package dev.walletplatform.support.yaml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class YamlNodeTest {

  @TempDir Path directory;

  @ParameterizedTest
  @ValueSource(longs = {0, 1, Integer.MAX_VALUE + 1L, Long.MAX_VALUE})
  void wholeNumberReadsUpTo64Bits(long value) throws IOException {
    assertThat(yaml("amount: " + value).wholeNumber("amount")).isEqualTo(value);
  }

  @ParameterizedTest
  @ValueSource(strings = {"-1", "-9223372036854775808", "9223372036854775808", "1.0", "'1'", ""})
  void wholeNumberRefusesEverythingElse(String value) throws IOException {
    var node = yaml("amount: " + value);

    assertThatIllegalArgumentException()
        .isThrownBy(() -> node.wholeNumber("amount"))
        .withMessageContaining("amount: must be a whole number");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "' '", "7", "[a]"})
  void textRefusesABlankOrOtherValue(String value) throws IOException {
    var node = yaml("name: " + value);

    assertThatIllegalArgumentException()
        .isThrownBy(() -> node.text("name"))
        .withMessageContaining("name: must be a text that is not blank");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "[]", "text", "{a: 1}"})
  void mappingsRefusesAnythingButAFilledList(String value) throws IOException {
    var node = yaml("items: " + value);

    assertThatIllegalArgumentException()
        .isThrownBy(() -> node.mappings("items"))
        .withMessageContaining("items: must be a list with at least one item");
  }

  @Test
  void errorsNameTheFileAndTheWholePathOfTheField() throws IOException {
    var node = yaml("outer: {items: [{name: first}, second]}");

    assertThatIllegalArgumentException()
        .isThrownBy(() -> node.mapping("missing"))
        .withMessageContaining("missing: must be a mapping");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> node.mapping("outer").mappings("items"))
        .withMessage(file() + ": outer.items[1]: must be a mapping");
  }

  private YamlNode yaml(String content) throws IOException {
    return YamlNode.load(Files.writeString(file(), content));
  }

  private Path file() {
    return directory.resolve("file.yaml");
  }
}
