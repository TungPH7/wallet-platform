package dev.walletplatform.ledger;

import dev.walletplatform.testsupport.ContainerImages;
import dev.walletplatform.testsupport.LatencyProxy;
import dev.walletplatform.testsupport.RepositoryFiles;
import java.io.IOException;
import org.testcontainers.containers.Network;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

/**
 * A Kafka container with the topics of deploy/kafka/create-topics.sh, as in every environment. Like
 * there, a topic is never created by a client.
 *
 * <p>Clients go through a proxy: its address stays the same when a test stops the container and
 * starts it again, while Docker gives the container a new port on the host.
 */
public final class LedgerKafka {

  private static final String CREATE_TOPICS = "/opt/wallet-platform/create-topics.sh";
  private static final String LISTENER = "kafka:19092";

  /** For other containers of the network. A client is sent to the address of its listener. */
  private static final String LISTENER_FOR_CONTAINERS = "kafka:19093";

  /** The listener of the container that is advertised under the name of the container itself. */
  private static final String FROM_INSIDE = "localhost:9093";

  private final Network network = Network.newNetwork();
  private final LatencyProxy proxy = LatencyProxy.start(network, LISTENER);
  private final KafkaContainer container =
      new KafkaContainer(
              DockerImageName.parse(ContainerImages.get("KAFKA_IMAGE"))
                  .asCompatibleSubstituteFor("apache/kafka"))
          .withNetwork(network)
          .withListener(LISTENER, this::bootstrapServers)
          .withListener(LISTENER_FOR_CONTAINERS)
          .withEnv("KAFKA_AUTO_CREATE_TOPICS_ENABLE", "false")
          .withCopyFileToContainer(
              MountableFile.forHostPath(RepositoryFiles.path("deploy/kafka/create-topics.sh")),
              CREATE_TOPICS);

  private LedgerKafka() {
    container.start();
    createTopics();
  }

  /** The container that all test classes share. Testcontainers removes it when the JVM ends. */
  public static LedgerKafka shared() {
    return Shared.INSTANCE;
  }

  /** The address for clients on the host. */
  public String bootstrapServers() {
    return proxy.host() + ":" + proxy.port();
  }

  /** The network of the container, for containers that use this Kafka. */
  Network network() {
    return network;
  }

  /** The address for containers in {@link #network()}. */
  String bootstrapServersForContainers() {
    return LISTENER_FOR_CONTAINERS;
  }

  /** The setting that connects the application to this Kafka. */
  public String setting() {
    return "--spring.kafka.bootstrap-servers=" + bootstrapServers();
  }

  /** Runs the script that creates the topics, and returns what it printed. */
  public String createTopics() {
    return inContainer("KAFKA_BOOTSTRAP_SERVERS=%s bash %s".formatted(FROM_INSIDE, CREATE_TOPICS));
  }

  /** Runs a command in the container. Fails when the command does. */
  public String inContainer(String command) {
    try {
      var result = container.execInContainer("bash", "-c", command);
      if (result.getExitCode() != 0) {
        throw new IllegalStateException(command + " failed: " + result);
      }
      return result.getStdout();
    } catch (IOException e) {
      throw new java.io.UncheckedIOException(e);
    } catch (InterruptedException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Describes a topic, seen from inside the container. */
  public String describe(String topic) {
    return inContainer(
        "KAFKA_HEAP_OPTS=-Xmx64m /opt/kafka/bin/kafka-topics.sh --bootstrap-server %s --describe --topic %s"
            .formatted(FROM_INSIDE, topic));
  }

  /** Stops the process of Kafka and keeps its data. */
  public void stop() {
    container.getDockerClient().stopContainerCmd(container.getContainerId()).exec();
  }

  /** Starts it after {@link #stop}. Returns before Kafka is ready. */
  public void start() {
    container.getDockerClient().startContainerCmd(container.getContainerId()).exec();
  }

  /** From now on Kafka does not answer, and its connections stay open. */
  public void pause() {
    container.getDockerClient().pauseContainerCmd(container.getContainerId()).exec();
  }

  public void unpause() {
    container.getDockerClient().unpauseContainerCmd(container.getContainerId()).exec();
  }

  private static final class Shared {
    static final LedgerKafka INSTANCE = new LedgerKafka();
  }
}
