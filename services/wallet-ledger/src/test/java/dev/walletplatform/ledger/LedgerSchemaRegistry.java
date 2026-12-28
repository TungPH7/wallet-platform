package dev.walletplatform.ledger;

import dev.walletplatform.testsupport.ContainerImages;
import dev.walletplatform.testsupport.LatencyProxy;
import dev.walletplatform.testsupport.RepositoryFiles;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A schema registry container on {@link LedgerKafka}. It starts without a schema: a test puts them
 * in with contracts/registry/register-schemas.sh, as every environment does.
 */
public final class LedgerSchemaRegistry {

  private static final String ALIAS = "schema-registry";
  private static final int PORT = 8081;
  private static final String CONTRACTS = "/opt/wallet-platform/contracts/";
  private static final String EVENTS = "events";
  private static final String SCRIPT = "registry/register-schemas.sh";

  /** Decides no result; only turns a hang into a failure. */
  private static final Duration START_LIMIT = Duration.ofMinutes(5);

  private static final JsonMapper JSON = new JsonMapper();

  private final HttpClient http = HttpClient.newHttpClient();
  private final GenericContainer<?> container;

  private LedgerSchemaRegistry(LedgerKafka kafka) {
    container =
        new GenericContainer<>(DockerImageName.parse(ContainerImages.get("SCHEMA_REGISTRY_IMAGE")))
            .withNetwork(kafka.network())
            .withNetworkAliases(ALIAS)
            .withEnv("SCHEMA_REGISTRY_HOST_NAME", ALIAS)
            .withEnv("SCHEMA_REGISTRY_LISTENERS", "http://0.0.0.0:" + PORT)
            .withEnv(
                "SCHEMA_REGISTRY_KAFKASTORE_BOOTSTRAP_SERVERS",
                kafka.bootstrapServersForContainers())
            .withEnv("SCHEMA_REGISTRY_KAFKASTORE_TOPIC_REPLICATION_FACTOR", "1")
            .withCopyFileToContainer(
                MountableFile.forHostPath(RepositoryFiles.path("contracts/" + EVENTS)),
                CONTRACTS + EVENTS)
            .withCopyFileToContainer(
                MountableFile.forHostPath(RepositoryFiles.path("contracts/" + SCRIPT)),
                CONTRACTS + SCRIPT)
            .withExposedPorts(PORT)
            .waitingFor(Wait.forHttp("/subjects").withStartupTimeout(START_LIMIT));
    container.start();
  }

  /** The container that all test classes share. Testcontainers removes it when the JVM ends. */
  public static LedgerSchemaRegistry shared() {
    return Shared.INSTANCE;
  }

  public String url() {
    return "http://" + container.getHost() + ":" + container.getMappedPort(PORT);
  }

  /** Starts a proxy in front of this container, to make it slow. The caller closes it. */
  public LatencyProxy startProxy() {
    return LatencyProxy.start(container.getNetwork(), ALIAS + ":" + PORT);
  }

  /** Runs the script that registers the schemas, and returns what it did. */
  public ExecResult registerSchemas() {
    try {
      return container.execInContainer(
          "bash",
          "-c",
          "SCHEMA_REGISTRY_URL=http://localhost:%d bash %s".formatted(PORT, CONTRACTS + SCRIPT));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Removes every subject and its settings, so that the registry is as after its start. */
  public void clear() {
    for (var subject : subjects()) {
      expectOk(call("DELETE", "/subjects/" + subject, null));
      expectOk(call("DELETE", "/subjects/" + subject + "?permanent=true", null));
      call("DELETE", "/config/" + subject, null);
    }
  }

  public List<String> subjects() {
    return JSON.treeToValue(
        expectOk(call("GET", "/subjects", null)),
        JSON.getTypeFactory().constructCollectionType(List.class, String.class));
  }

  /** The numbers of the versions of a subject. */
  public List<Integer> versions(String subject) {
    return JSON.treeToValue(
        expectOk(call("GET", "/subjects/" + subject + "/versions", null)),
        JSON.getTypeFactory().constructCollectionType(List.class, Integer.class));
  }

  /** The newest version of a subject, with its id and schema. */
  public JsonNode latest(String subject) {
    return expectOk(call("GET", "/subjects/" + subject + "/versions/latest", null));
  }

  /** What was set for this subject itself; an error 404 when only the default of all applies. */
  public Answer compatibility(String subject) {
    return call("GET", "/config/" + subject, null);
  }

  /** Sets the mode of a subject, which need not have a version yet. */
  public void setCompatibility(String subject, String mode) {
    var body = JSON.createObjectNode().put("compatibility", mode);
    expectOk(call("PUT", "/config/" + subject, body.toString()));
  }

  /** Tries to add a version, as a client with the right to do so would. */
  public Answer register(String subject, String schema) {
    var body = JSON.createObjectNode().put("schemaType", "PROTOBUF").put("schema", schema);
    return call("POST", "/subjects/" + subject + "/versions?normalize=true", body.toString());
  }

  private Answer call(String method, String path, String body) {
    var request =
        HttpRequest.newBuilder(URI.create(url() + path))
            .timeout(START_LIMIT)
            .header("Content-Type", "application/vnd.schemaregistry.v1+json")
            .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body))
            .build();
    try {
      var response = http.send(request, BodyHandlers.ofString());
      return new Answer(response.statusCode(), JSON.readTree(response.body()));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      throw new IllegalStateException(e);
    }
  }

  private static JsonNode expectOk(Answer answer) {
    if (answer.status() != 200) {
      throw new IllegalStateException("The schema registry answered " + answer);
    }
    return answer.json();
  }

  public record Answer(int status, JsonNode json) {}

  private static final class Shared {
    static final LedgerSchemaRegistry INSTANCE = new LedgerSchemaRegistry(LedgerKafka.shared());
  }
}
