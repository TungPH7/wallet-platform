package dev.walletplatform.ledger;

import dev.walletplatform.support.yaml.YamlNode;
import dev.walletplatform.testsupport.RepositoryFiles;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The users of test-fixtures/two-tenants/sample-data.yaml. */
public final class SampleUsers {

  private static final String FILE = "test-fixtures/two-tenants/sample-data.yaml";

  private SampleUsers() {}

  /** The settings that load the users of both tenants into a new database, and any others. */
  public static String[] settings(String... others) {
    var tenants =
        tenants().stream().map(node -> node.text("tenantId")).collect(Collectors.joining(","));
    return Stream.concat(
            Stream.of(
                "--walletplatform.sample-data.enabled=true",
                "--walletplatform.sample-data.tenants=" + tenants,
                "--walletplatform.sample-data.file=" + RepositoryFiles.path(FILE)),
            Stream.of(others))
        .toArray(String[]::new);
  }

  /** The users of the first tenant of the file. It has two. */
  public static List<User> ofFirstTenant() {
    return users(tenants().get(0));
  }

  /** The users of the second tenant of the file. */
  public static List<User> ofSecondTenant() {
    return users(tenants().get(1));
  }

  private static List<YamlNode> tenants() {
    return YamlNode.load(RepositoryFiles.path(FILE)).mappings("tenants");
  }

  private static List<User> users(YamlNode tenant) {
    return tenant.mappings("users").stream()
        .map(user ->
            new User(
                tenant.text("tenantId"),
                user.text("id"),
                user.text("username"),
                user.text("walletNumber"),
                user.wholeNumber("openingBalance")))
        .toList();
  }

  public record User(
      String tenantId, String id, String username, String walletNumber, long openingBalance) {}
}
