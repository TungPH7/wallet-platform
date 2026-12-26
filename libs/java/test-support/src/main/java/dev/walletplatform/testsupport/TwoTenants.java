package dev.walletplatform.testsupport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** The data of two tenants that every test shares, from test-fixtures/two-tenants/. */
public final class TwoTenants {

  static final JsonMapper JSON = new JsonMapper();

  private static final String FIXTURES = "test-fixtures/two-tenants/";

  private TwoTenants() {}

  /**
   * Writes a tenants file for an identity provider that runs in the test. Only the origin of the
   * addresses differs from the fixture. The file is deleted when the JVM ends.
   *
   * @param issuerOrigin origin that the {@code iss} claim of a token has, without a slash at the
   *     end
   * @param internalOrigin origin at which the service under test reaches the identity provider
   */
  public static Path tenantsFile(String issuerOrigin, String internalOrigin) {
    var file = yaml(FIXTURES + "tenants.yaml");
    for (var tenant : file.get("walletplatform").get("tenants")) {
      move((ObjectNode) tenant, "issuer", issuerOrigin);
      move((ObjectNode) tenant, "issuerInternalUrl", internalOrigin);
    }
    try {
      var path = Files.createTempFile("wallet-platform-tenants-", ".yaml");
      path.toFile().deleteOnExit();
      // JSON is YAML too.
      return Files.writeString(path, JSON.writeValueAsString(file));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static List<String> tenantIds() {
    return stream(yaml(FIXTURES + "tenants.yaml").get("walletplatform").get("tenants"))
        .map(tenant -> tenant.get("id").stringValue())
        .toList();
  }

  /** The sample users of a tenant; none for a tenant without any. */
  static List<JsonNode> users(String tenantId) {
    return stream(yaml(FIXTURES + "sample-data.yaml").get("tenants"))
        .filter(tenant -> tenant.get("tenantId").stringValue().equals(tenantId))
        .flatMap(tenant -> stream(tenant.get("users")))
        .toList();
  }

  static JsonNode tokenClients() {
    return JSON.readTree(RepositoryFiles.path(FIXTURES + "test-token-clients.json"));
  }

  static ObjectNode untrustedRealm() {
    return (ObjectNode) JSON.readTree(RepositoryFiles.path(FIXTURES + "untrusted-realm.json"));
  }

  static JsonNode yaml(String path) {
    try (var reader = Files.newBufferedReader(RepositoryFiles.path(path))) {
      Map<String, Object> content = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
      return JSON.valueToTree(content);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static java.util.stream.Stream<JsonNode> stream(JsonNode array) {
    return StreamSupport.stream(array.spliterator(), false);
  }

  private static void move(ObjectNode tenant, String field, String origin) {
    tenant.put(field, origin + URI.create(tenant.get(field).stringValue()).getPath());
  }
}
