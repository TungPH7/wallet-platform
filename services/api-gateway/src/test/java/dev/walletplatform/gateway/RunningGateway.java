package dev.walletplatform.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import dev.walletplatform.support.errors.ErrorCatalog;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.http.client.ReactorResourceFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The gateway as it is shipped, on a free port, and a client that chooses the Host header. */
final class RunningGateway implements AutoCloseable {

  static final ErrorCatalog CATALOG = ErrorCatalog.load();

  private static final Duration LIMIT = Duration.ofSeconds(60);
  private static final JsonMapper JSON = new JsonMapper();

  private final HttpClient http = HttpClient.newHttpClient();
  private final ConfigurableApplicationContext application;
  private final int port;

  /**
   * Starts it.
   *
   * @param extra a class of the test that is added to the application
   */
  RunningGateway(
      Path tenants,
      TestBackend ledger,
      TestBackend notification,
      Class<?> extra,
      String... others) {
    this(tenants, ledger.address(), notification.address(), extra, others);
  }

  /** The same with the addresses of the services. */
  RunningGateway(
      Path tenants, String ledger, String notification, Class<?> extra, String... others) {
    application =
        new SpringApplicationBuilder(GatewayApplication.class)
            .initializers(context -> prepare((GenericApplicationContext) context, extra))
            .run(
                Stream.concat(
                        Stream.of(
                            "--server.port=0",
                            "--walletplatform.tenants-file=" + tenants,
                            "--walletplatform.gateway.wallet-ledger-url=" + ledger,
                            "--walletplatform.gateway.notification-url=" + notification),
                        Stream.of(others))
                    .toArray(String[]::new));
    port = application.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
  }

  private static void prepare(GenericApplicationContext context, Class<?> extra) {
    // By default the applications of one process share their network threads, and closing one
    // application ends them for all. Each gateway of a test has its own.
    context.registerBean(
        ReactorResourceFactory.class,
        () -> {
          var threads = new ReactorResourceFactory();
          threads.setUseGlobalResources(false);
          return threads;
        });
    if (extra != null) {
      context.registerBean(extra);
    }
  }

  static String[] bearer(String token) {
    return new String[] {"Authorization", "Bearer " + token};
  }

  Answer get(String host, String path, String... headers) {
    return send("GET", host, path, null, headers);
  }

  Answer send(String method, String host, String path, String body, String... headers) {
    var request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Host", host)
            .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body));
    for (var i = 0; i < headers.length; i += 2) {
      request.header(headers[i], headers[i + 1]);
    }
    try {
      var start = System.nanoTime();
      // The time limit of a request ends with the headers of the answer; this one covers the body
      // too.
      var response =
          http.sendAsync(request.build(), BodyHandlers.ofString())
              .get(LIMIT.toSeconds(), TimeUnit.SECONDS);
      return new Answer(response, Duration.ofNanos(System.nanoTime() - start));
    } catch (ExecutionException e) {
      throw e.getCause() instanceof IOException broken
          ? new UncheckedIOException(broken)
          : new IllegalStateException(e);
    } catch (InterruptedException | TimeoutException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Sends lines that no HTTP client would send, and gives everything that comes back. */
  String raw(String... lines) {
    try (var socket = new Socket("localhost", port)) {
      socket.setSoTimeout((int) LIMIT.toMillis());
      socket
          .getOutputStream()
          .write((String.join("\r\n", lines) + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
      return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @Override
  public void close() {
    http.close();
    application.close();
  }

  record Answer(HttpResponse<String> response, Duration time) {

    int status() {
      return response.statusCode();
    }

    String body() {
      return response.body();
    }

    JsonNode json() {
      return JSON.readTree(body());
    }

    List<String> headers(String name) {
      return response.headers().allValues(name);
    }

    /** The answer is an error in the common format, with the status of the catalog. */
    Answer isProblem(String code) {
      assertThat(headers("Content-Type"))
          .as(toString())
          .containsExactly("application/problem+json");
      assertThat(json().path("code").stringValue(null)).as(toString()).isEqualTo(code);
      assertThat(status()).isEqualTo(CATALOG.status(code));
      assertThat(json().get("status").intValue()).isEqualTo(status());
      assertThat(json().get("type").stringValue()).isEqualTo("about:blank");
      assertThat(json().propertyNames())
          .containsExactlyInAnyOrder("type", "title", "status", "detail", "code");
      return this;
    }

    @Override
    public String toString() {
      return "%d %s %s".formatted(status(), response.headers().map(), body());
    }
  }
}
