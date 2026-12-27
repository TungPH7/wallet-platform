package dev.walletplatform.testsupport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Keycloak in a container with the realms of deploy/keycloak/realms/ (one for each tenant), the
 * realm {@code untrusted}, and the token clients and users of test-fixtures/two-tenants/. It does
 * what startTwoTenantKeycloak of libs/ts/test-support does, with the same settings. Every password
 * is random and lives in this process only.
 */
public final class TwoTenantKeycloak implements AutoCloseable {

  /**
   * How long Keycloak may take until it reports ready, in milliseconds. The TypeScript helper reads
   * the same variable. The default is long: it is no statement about Keycloak, it only ends a run
   * that would hang.
   */
  private static final String START_TIMEOUT_VARIABLE = "TEST_KEYCLOAK_START_TIMEOUT_MS";

  private static final Duration DEFAULT_START_TIMEOUT = Duration.ofMinutes(15);

  private static final String COMPOSE_FILE = "deploy/compose/infra.yaml";
  private static final String THEME = "wallet-platform";
  private static final String ALIAS = "keycloak";
  private static final int HTTP_PORT = 8080;
  private static final int MANAGEMENT_PORT = 9000;
  private static final long MEMORY_LIMIT = 1L << 30; // the limit of Keycloak in COMPOSE_FILE
  private static final SecureRandom RANDOM = new SecureRandom();

  private final Map<String, String> passwords = new HashMap<>();
  private final String adminPassword = randomPassword();
  private final Network network = Network.newNetwork();
  private final HttpClient http = HttpClient.newHttpClient();
  private final GenericContainer<?> container;
  private final String untrustedRealm;
  private final String untrustedUser;
  private final Path tenantsFile;

  private TwoTenantKeycloak(boolean withUsers) {
    var realms = new ArrayList<ObjectNode>();
    for (var tenantId : TwoTenants.tenantIds()) {
      var realm =
          (ObjectNode)
              TwoTenants.JSON.readTree(
                  RepositoryFiles.path("deploy/keycloak/realms/" + tenantId + "-realm.json"));
      ((ArrayNode) realm.get("clients")).addAll((ArrayNode) TwoTenants.tokenClients());
      if (withUsers) {
        var users = realm.putArray("users");
        for (var user : TwoTenants.users(tenantId)) {
          var added =
              users
                  .addObject()
                  .put("id", user.get("id").stringValue())
                  .put("username", user.get("username").stringValue())
                  .put("enabled", true)
                  .put("email", user.get("email").stringValue())
                  .put("emailVerified", true)
                  .put("firstName", user.get("displayName").stringValue());
          addPassword(tenantId, added);
        }
      }
      realms.add(realm);
    }
    var untrusted = TwoTenants.untrustedRealm();
    untrustedRealm = untrusted.get("realm").stringValue();
    untrustedUser = untrusted.get("users").get(0).get("username").stringValue();
    untrusted.get("users").forEach(user -> addPassword(untrustedRealm, (ObjectNode) user));
    realms.add(untrusted);

    container =
        new GenericContainer<>(DockerImageName.parse(ContainerImages.get("KEYCLOAK_IMAGE")))
            .withCommand("start-dev", "--import-realm")
            .withEnv("KC_BOOTSTRAP_ADMIN_USERNAME", "admin")
            .withEnv("KC_BOOTSTRAP_ADMIN_PASSWORD", adminPassword)
            .withEnv("KC_HEALTH_ENABLED", "true")
            .withEnv("KC_FEATURES_DISABLED", disabledFeatures())
            .withCopyFileToContainer(
                MountableFile.forHostPath(
                    RepositoryFiles.path("deploy/keycloak/themes/" + THEME), 0755),
                "/opt/keycloak/themes/" + THEME)
            .withCreateContainerCmdModifier(
                command -> command.getHostConfig().withMemory(MEMORY_LIMIT))
            .withNetwork(network)
            .withNetworkAliases(ALIAS)
            .withExposedPorts(HTTP_PORT, MANAGEMENT_PORT)
            // Ready only after the realms are imported.
            .waitingFor(
                Wait.forHttp("/health/ready")
                    .forPort(MANAGEMENT_PORT)
                    .withStartupTimeout(startTimeout()));
    for (var realm : realms) {
      container.withCopyToContainer(
          Transferable.of(realm.toString(), 0644),
          "/opt/keycloak/data/import/" + realm.get("realm").stringValue() + "-realm.json");
    }
    try {
      container.start();
    } catch (RuntimeException e) {
      close();
      throw e;
    }
    tenantsFile = TwoTenants.tenantsFile(baseUrl(), baseUrl());
  }

  /** Starts a container. The caller closes it. Without users only the untrusted issuer has one. */
  public static TwoTenantKeycloak start(boolean withUsers) {
    return new TwoTenantKeycloak(withUsers);
  }

  /** Address of Keycloak as seen from the test process, without a slash at the end. */
  public String baseUrl() {
    return "http://" + container.getHost() + ":" + container.getMappedPort(HTTP_PORT);
  }

  /** Password of the user {@code admin} in the realm {@code master}. */
  public String adminPassword() {
    return adminPassword;
  }

  /** A tenants file whose issuer addresses point at this container. */
  public Path tenantsFile() {
    return tenantsFile;
  }

  /** Starts a proxy in front of this container, to make it slow. The caller closes it. */
  public LatencyProxy startProxy() {
    return LatencyProxy.start(network, ALIAS + ":" + HTTP_PORT);
  }

  /** As {@link #tenantsFile()}, but the service gets its keys through the proxy. */
  public Path tenantsFile(LatencyProxy proxy) {
    return TwoTenants.tenantsFile(baseUrl(), "http://" + proxy.host() + ":" + proxy.port());
  }

  /** An access token of a sample user. */
  public String tokenFor(String tenantId, String username) {
    return tokenFor(tenantId, username, TokenVariant.VALID);
  }

  public String tokenFor(String tenantId, String username, TokenVariant variant) {
    var token = tokens(tenantId, username, variant).get("access_token").stringValue();
    if (variant == TokenVariant.EXPIRED) {
      waitUntilExpired(token);
    }
    return token;
  }

  /** The ID token of a sign-in: from the right issuer, but no permission to call anything. */
  public String idTokenFor(String tenantId, String username) {
    return tokens(tenantId, username, TokenVariant.VALID).get("id_token").stringValue();
  }

  /** The refresh token of a sign-in. Only Keycloak itself may accept one. */
  public String refreshTokenFor(String tenantId, String username) {
    return tokens(tenantId, username, TokenVariant.VALID).get("refresh_token").stringValue();
  }

  /** A token that is fine except that its issuer is no tenant. */
  public String untrustedIssuerToken() {
    return tokens(untrustedRealm, untrustedUser, TokenVariant.VALID)
        .get("access_token")
        .stringValue();
  }

  @Override
  public void close() {
    http.close();
    container.stop();
    network.close();
  }

  private JsonNode tokens(String realm, String username, TokenVariant variant) {
    var password = passwords.get(realm + "/" + username);
    if (password == null) {
      throw new IllegalArgumentException("No user " + username + " in the realm " + realm);
    }
    var form =
        Map.of(
                "grant_type",
                "password",
                "scope",
                "openid",
                "client_id",
                variant.clientId,
                "username",
                username,
                "password",
                password)
            .entrySet()
            .stream()
            .map(field ->
                field.getKey() + "=" + URLEncoder.encode(field.getValue(), StandardCharsets.UTF_8))
            .collect(Collectors.joining("&"));
    var address = String.join("/", baseUrl(), "realms", realm, "protocol/openid-connect/token");
    try {
      var response =
          http.send(
              HttpRequest.newBuilder(URI.create(address))
                  .header("Content-Type", "application/x-www-form-urlencoded")
                  .POST(BodyPublishers.ofString(form))
                  .build(),
              BodyHandlers.ofString());
      if (response.statusCode() != 200) {
        throw new IllegalStateException(
            "Keycloak refused a token of %s for %s in %s: %s"
                .formatted(variant.clientId, username, realm, response.body()));
      }
      return TwoTenants.JSON.readTree(response.body());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  /** Waits by the clock of this process, which is the one that will judge the token. */
  private static void waitUntilExpired(String token) {
    var claims = TwoTenants.JSON.readTree(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
    var end = claims.get("exp").longValue() * 1_000;
    try {
      for (var left = end - System.currentTimeMillis();
          left >= 0;
          left = end - System.currentTimeMillis()) {
        Thread.sleep(left + 1);
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  private void addPassword(String realm, ObjectNode user) {
    var password = randomPassword();
    passwords.put(realm + "/" + user.get("username").stringValue(), password);
    user.putArray("credentials")
        .addObject()
        .put("type", "password")
        .put("value", password)
        .put("temporary", false);
  }

  /** From the file of the slice, so that both run the same server. */
  private static String disabledFeatures() {
    return TwoTenants.yaml(COMPOSE_FILE)
        .get("services")
        .get("keycloak")
        .get("environment")
        .get("KC_FEATURES_DISABLED")
        .stringValue();
  }

  private static Duration startTimeout() {
    var text = System.getenv(START_TIMEOUT_VARIABLE);
    return text == null || text.isEmpty()
        ? DEFAULT_START_TIMEOUT
        : Duration.ofMillis(Long.parseLong(text));
  }

  private static String randomPassword() {
    var bytes = new byte[24];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
