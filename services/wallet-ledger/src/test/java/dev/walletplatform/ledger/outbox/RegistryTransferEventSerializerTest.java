package dev.walletplatform.ledger.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.sun.net.httpserver.HttpServer;
import dev.walletplatform.contracts.wallet.v1.TransferCompleted;
import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** The serializer against addresses that do not behave like a schema registry. */
@ExtendWith(OutputCaptureExtension.class)
class RegistryTransferEventSerializerTest {

  private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(1);
  private static final Duration LONGEST_FAILED_CALL = Duration.ofMillis(1_500);
  private static final String SECRET = "who-paid-whom";
  private static final byte[] EVENT =
      TransferCompleted.newBuilder()
          .setTenantId(SECRET)
          .setToWalletNumber(SECRET)
          .build()
          .toByteArray();

  /**
   * Each byte arrives in time for the limit of a single read, and the answer never ends. The second
   * call reaches the server only when the first one has really ended.
   */
  @Test
  @Timeout(30) // Decides no result; without the limit the call would never end.
  void limitCoversTheWholeCall() throws IOException {
    var connections = new AtomicInteger();
    try (var server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
      Thread.ofVirtual().start(() -> trickle(server, connections));
      try (var serializer = serializer(server.getLocalPort())) {
        for (var i = 0; i < 2; i++) {
          var start = System.nanoTime();
          var failure = catchThrowable(() -> serializer.serialize(EVENT));
          assertThat(Duration.ofNanos(System.nanoTime() - start))
              .isBetween(REQUEST_TIMEOUT.minusMillis(100), LONGEST_FAILED_CALL);
          assertThat(failure).hasMessageContaining("schema registry").hasMessageContaining("PT1S");
        }
        assertThat(connections).hasValue(2);
      }
    }
  }

  /** Every request is time that a send can lose, and the subject is the one of the script. */
  @Test
  void asksTheRegistryOnceForTheIdOfItsSchema() throws IOException {
    var requests = new CopyOnWriteArrayList<String>();
    var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/",
        exchange -> {
          requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
          var answer =
              "{\"subject\":\"topic-value\",\"version\":1,\"id\":258}"
                  .getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(200, answer.length);
          exchange.getResponseBody().write(answer);
          exchange.close();
        });
    server.start();
    try (var serializer = serializer(server.getAddress().getPort())) {
      for (var i = 0; i < 2; i++) {
        var frame = ByteBuffer.allocate(6 + EVENT.length);
        frame.put((byte) 0).putInt(258).put((byte) 0).put(EVENT);
        assertThat(serializer.serialize(EVENT)).isEqualTo(frame.array());
      }
    } finally {
      server.stop(0);
    }
    assertThat(requests).containsExactly("POST /subjects/topic-value");
  }

  /** The relay logs the message of an exception, and the client of the registry has a log too. */
  @Test
  void failuresDoNotTellThePayload(CapturedOutput output) throws IOException {
    var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/",
        exchange -> {
          exchange.sendResponseHeaders(500, -1);
          exchange.close();
        });
    server.start();
    var port = server.getAddress().getPort();
    try (var serializer = serializer(port)) {
      assertTellsNothing(catchThrowable(() -> serializer.serialize(EVENT)));
      var broken = ("\n\u007f" + SECRET).getBytes(StandardCharsets.UTF_8);
      assertTellsNothing(catchThrowable(() -> serializer.serialize(broken)));
      server.stop(0);
      var refused = catchThrowable(() -> serializer.serialize(EVENT));
      assertTellsNothing(refused);
      // At once. With the retries of the client it would be the time limit that ends the call.
      assertThat(refused).hasRootCauseInstanceOf(ConnectException.class);
    }
    assertThat(output.getAll()).doesNotContain(SECRET);
  }

  private static void assertTellsNothing(Throwable failure) {
    assertThat(failure).isNotNull();
    for (var cause = failure; cause != null; cause = cause.getCause()) {
      assertThat(cause.toString()).doesNotContain(SECRET);
    }
  }

  private static RegistryTransferEventSerializer serializer(int port) {
    return new RegistryTransferEventSerializer(
        new OutboxProperties("topic", Duration.ofSeconds(1), 1, Duration.ofSeconds(1)),
        new SchemaRegistryProperties("http://localhost:" + port, REQUEST_TIMEOUT));
  }

  private static void trickle(ServerSocket server, AtomicInteger connections) {
    while (!server.isClosed()) {
      try {
        var connection = server.accept();
        connections.incrementAndGet();
        Thread.ofVirtual()
            .start(() -> {
              try (connection) {
                var out = connection.getOutputStream();
                out.write("HTTP/1.1 200 OK\r\nSlow: ".getBytes(StandardCharsets.US_ASCII));
                while (true) {
                  out.write('x');
                  out.flush();
                  Thread.sleep(200);
                }
              } catch (IOException | InterruptedException e) {
                // The client has gone.
              }
            });
      } catch (IOException e) {
        return;
      }
    }
  }
}
