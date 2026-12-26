package dev.walletplatform.testsupport;

import eu.rekawek.toxiproxy.Proxy;
import eu.rekawek.toxiproxy.ToxiproxyClient;
import eu.rekawek.toxiproxy.model.ToxicDirection;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import org.testcontainers.containers.Network;
import org.testcontainers.toxiproxy.ToxiproxyContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A network proxy in front of a dependency that runs in a container, for tests of slow
 * dependencies. The service under test connects to {@link #host()} and {@link #port()}; the test
 * delays the answers when it wants to.
 */
public final class LatencyProxy implements AutoCloseable {

  private static final int CONTROL_PORT = 8474;
  private static final int PORT = 8666;

  private final ToxiproxyContainer container;
  private final Proxy proxy;

  private LatencyProxy(ToxiproxyContainer container, Proxy proxy) {
    this.container = container;
    this.proxy = proxy;
  }

  /**
   * Starts a proxy.
   *
   * @param network a network that the dependency is in
   * @param upstream the dependency as other containers of the network reach it, {@code
   *     <alias>:<port>} with the port inside its container
   */
  public static LatencyProxy start(Network network, String upstream) {
    var container =
        new ToxiproxyContainer(
                DockerImageName.parse(ContainerImages.get("LATENCY_PROXY_IMAGE"))
                    .asCompatibleSubstituteFor("shopify/toxiproxy"))
            .withNetwork(network)
            // The container class opens 32 ports for proxies, and Testcontainers gives Docker five
            // seconds to map all of them. A busy Docker does not always make it. One is enough.
            .withExposedPorts(CONTROL_PORT, PORT);
    container.start();
    try {
      var client = new ToxiproxyClient(container.getHost(), container.getControlPort());
      return new LatencyProxy(
          container, client.createProxy("dependency", "0.0.0.0:" + PORT, upstream));
    } catch (IOException e) {
      container.stop();
      throw new UncheckedIOException(e);
    }
  }

  public String host() {
    return container.getHost();
  }

  public int port() {
    return container.getMappedPort(PORT);
  }

  /**
   * From now on every answer of the dependency arrives this much later, on open connections too.
   * What the service sends still reaches the dependency at once.
   */
  public void delayAnswers(Duration delay) {
    try {
      proxy.toxics().latency("delay", ToxicDirection.DOWNSTREAM, delay.toMillis());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Closes every connection and accepts no new one, as if the dependency were gone. */
  public void disconnect() {
    try {
      proxy.disable();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Ends the delay and the disconnection. Does nothing when there is none. */
  public void reset() {
    try {
      proxy.enable();
      for (var toxic : proxy.toxics().getAll()) {
        toxic.remove();
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @Override
  public void close() {
    container.stop();
  }
}
