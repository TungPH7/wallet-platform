package dev.walletplatform.ledger.outbox.registry;

import static org.assertj.core.api.Assertions.assertThat;

import dev.walletplatform.ledger.LedgerSchemaRegistry;
import dev.walletplatform.testsupport.RepositoryFiles;
import java.io.IOException;
import java.nio.file.Files;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The subject of the transfer events, as contracts/registry/register-schemas.sh leaves it. */
class SchemaCompatibilityTest {

  private static final String SUBJECT = "wallet.transfer-completed.v1-value";
  private static final String SCHEMA_FILE =
      "contracts/events/walletplatform/wallet/v1/transfer_completed.proto";

  private static LedgerSchemaRegistry registry;

  @BeforeAll
  static void start() {
    registry = LedgerSchemaRegistry.shared();
  }

  @BeforeEach
  void registerSchemas() {
    registry.clear();
    var result = registry.registerSchemas();
    assertThat(result.getExitCode()).as("%s", result).isZero();
  }

  @Test
  void subjectUsesBackwardTransitive() {
    var mode = registry.compatibility(SUBJECT);

    assertThat(mode.status()).as("%s", mode).isEqualTo(200);
    assertThat(mode.json().get("compatibilityLevel").stringValue())
        .isEqualTo("BACKWARD_TRANSITIVE");
  }

  /** The page of Confluent on Protobuf: a field number cannot be reused with a different type. */
  @Test
  void incompatibleSchemaIsRejectedByRegistry() throws IOException {
    var before = registry.latest(SUBJECT);

    var answer = registry.register(SUBJECT, edited("int64 amount = 8;", "string amount = 8;"));

    assertThat(answer.status()).as("%s", answer).isEqualTo(409);
    assertThat(answer.json().get("error_code").intValue()).isEqualTo(40901);
    assertThat(answer.json().get("message").stringValue())
        .contains("FIELD_SCALAR_KIND_CHANGED")
        .contains("#/TransferCompleted/8");
    assertThat(registry.versions(SUBJECT)).containsExactly(1);
    assertThat(registry.latest(SUBJECT)).isEqualTo(before);
  }

  @Test
  void compatibleSchemaIsAccepted() throws IOException {
    var lastField = "google.protobuf.Timestamp occurred_at = 10;";

    var answer = registry.register(SUBJECT, edited(lastField, lastField + " string added = 11;"));

    assertThat(answer.status()).as("%s", answer).isEqualTo(200);
    assertThat(registry.versions(SUBJECT)).containsExactly(1, 2);
    assertThat(registry.latest(SUBJECT).get("schema").stringValue()).contains("added = 11;");
  }

  @Test
  void registerSchemasIsIdempotent() {
    var before = registry.latest(SUBJECT);

    var second = registry.registerSchemas();

    assertThat(second.getExitCode()).as("%s", second).isZero();
    assertThat(registry.versions(SUBJECT)).containsExactly(1);
    assertThat(registry.latest(SUBJECT)).isEqualTo(before);
    assertThat(registry.subjects()).containsExactly(SUBJECT);
  }

  /** The schema of the contract with one change. The file itself stays as it is. */
  private static String edited(String part, String replacement) throws IOException {
    var schema = Files.readString(RepositoryFiles.path(SCHEMA_FILE));
    assertThat(schema).containsOnlyOnce(part);
    return schema.replace(part, replacement);
  }
}
