package dev.walletplatform.support.tenants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.walletplatform.testsupport.RepositoryFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TenantDirectoryTest {

  private static final Path LOCAL = RepositoryFiles.path("deploy/tenants/tenants.local.yaml");
  private static final Path TWO_TENANTS =
      RepositoryFiles.path("test-fixtures/two-tenants/tenants.yaml");

  @TempDir Path directory;

  @Test
  void loadsEveryFieldOfTheTenantsFile() throws IOException {
    var alpha = TenantDirectory.load(LOCAL).byHost("alpha.localhost").orElseThrow();

    // Each value is compared with the line of the file, so a swapped field is found too.
    assertThat(Files.readAllLines(LOCAL).stream().map(String::strip))
        .contains(
            "- id: " + alpha.id(),
            "host: " + alpha.host(),
            "displayName: " + alpha.displayName(),
            "issuer: " + alpha.issuer(),
            "issuerInternalUrl: " + alpha.issuerInternalUrl(),
            "audience: " + alpha.audience(),
            "webClientId: " + alpha.webClientId());
  }

  @Test
  void byHostIgnoresCaseAndPort() {
    var tenants = TenantDirectory.load(LOCAL);

    assertThat(tenants.byHost("ALPHA.localhost:8080")).map(TenantConfig::id).contains("alpha");
    assertThat(tenants.byHost("unknown.localhost")).isEmpty();
    assertThat(tenants.byHost(null)).isEmpty();
  }

  @Test
  void byIssuerComparesTheWholeValue() {
    var tenants = TenantDirectory.load(TWO_TENANTS);
    var beta = tenants.byHost("beta.localhost").orElseThrow();

    assertThat(tenants.byIssuer(beta.issuer())).contains(beta);
    assertThat(tenants.byIssuer(beta.issuer() + "/")).isEmpty();
    assertThat(tenants.byIssuer(null)).isEmpty();
  }

  @Test
  void startupFailsOnMissingOrInvalidTenantsFile() throws IOException {
    var missing = directory.resolve("missing.yaml");
    assertThatThrownBy(() -> TenantDirectory.load(missing))
        .hasMessageContaining(missing.toString());

    var withoutIssuer = edited(text -> text.replaceFirst("(?m)^ *issuer: .*\\R", ""));
    assertThatThrownBy(() -> TenantDirectory.load(withoutIssuer))
        .hasMessageContaining(withoutIssuer.toString())
        .hasMessageContaining("walletplatform.tenants[0].issuer");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "id",
        "host",
        "displayName",
        "issuer",
        "issuerInternalUrl",
        "audience",
        "webClientId"
      })
  void everyFieldIsRequired(String field) throws IOException {
    var empty = edited(text -> text.replaceFirst("(?m)\\b" + field + ": .*$", field + ": ''"));

    assertThatThrownBy(() -> TenantDirectory.load(empty))
        .hasMessageContaining(empty.toString())
        .hasMessageContaining("walletplatform.tenants[0]." + field);
  }

  @Test
  void rejectsAFileOfAnotherShape() throws IOException {
    for (var content :
        new String[] {"", "[]", "walletplatform: {tenants: []}", "a: [", "a: 1\na: 2"}) {
      var file = edited(text -> content);
      assertThatThrownBy(() -> TenantDirectory.load(file))
          .as(content)
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining(file.toString());
    }
  }

  @Test
  void rejectsTwoTenantsWithOneIdHostOrIssuer() throws IOException {
    var sameId = edited(text -> text.replace("- id: beta", "- id: alpha"));
    assertThatThrownBy(() -> TenantDirectory.load(sameId))
        .hasMessageContaining(sameId.toString())
        .hasMessageContaining("walletplatform.tenants[1].id");

    var sameHost = edited(text -> text.replace("host: beta.localhost", "host: Alpha.localhost"));
    assertThatThrownBy(() -> TenantDirectory.load(sameHost))
        .hasMessageContaining(sameHost.toString())
        .hasMessageContaining("host");

    var sameIssuer = edited(text -> text.replace("/realms/beta", "/realms/alpha"));
    assertThatThrownBy(() -> TenantDirectory.load(sameIssuer))
        .hasMessageContaining(sameIssuer.toString())
        .hasMessageContaining("issuer");
  }

  /** A copy of the two-tenant file with one change. */
  private Path edited(UnaryOperator<String> change) throws IOException {
    var file = Files.createTempFile(directory, "tenants", ".yaml");
    return Files.writeString(file, change.apply(Files.readString(TWO_TENANTS)));
  }
}
