package dev.walletplatform.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIOException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.Network;

class LatencyProxyTest {

  private static final Duration DELAY = Duration.ofSeconds(2);

  @Test
  void answersAreDelayedOrMissingUntilReset() throws Exception {
    // The proxy in front of its own control port, so that the test needs no second image.
    try (var network = Network.newNetwork();
        var proxy = LatencyProxy.start(network, "localhost:8474");
        var client = HttpClient.newHttpClient()) {
      // On one connection, opened before the delay.
      timeOfCall(client, proxy);

      proxy.delayAnswers(DELAY);
      assertThat(timeOfCall(client, proxy)).isGreaterThanOrEqualTo(DELAY);

      proxy.reset();
      proxy.reset();
      assertThat(timeOfCall(client, proxy)).isLessThan(DELAY);

      proxy.disconnect();
      assertThatIOException().isThrownBy(() -> timeOfCall(client, proxy));

      proxy.reset();
      assertThat(timeOfCall(client, proxy)).isLessThan(DELAY);
    }
  }

  private static Duration timeOfCall(HttpClient client, LatencyProxy proxy) throws Exception {
    var address = URI.create("http://%s:%d/version".formatted(proxy.host(), proxy.port()));
    var start = System.nanoTime();
    var response = client.send(HttpRequest.newBuilder(address).build(), BodyHandlers.ofString());
    var time = Duration.ofNanos(System.nanoTime() - start);
    assertThat(response.statusCode()).isEqualTo(200);
    return time;
  }
}
