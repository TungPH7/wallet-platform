package dev.walletplatform.ledger.health;

import static org.assertj.core.api.Assertions.assertThat;

import dev.walletplatform.ledger.LedgerPostgres;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class HealthEndpointsTest {

  private static final Duration ANSWER_LIMIT = Duration.ofSeconds(20);

  @Test
  void healthEndpointsReportReadiness() throws Exception {
    // The database that the init script made, so this also proves the rights the script gives.
    try (var postgres = LedgerPostgres.startNew();
        var application = postgres.initialDatabase().startWebApplication()) {
      var port = application.getEnvironment().getRequiredProperty("local.server.port");
      assertThat(status(port, "liveness")).isEqualTo(200);
      assertThat(status(port, "readiness")).isEqualTo(200);

      postgres.close();

      assertThat(status(port, "readiness")).isEqualTo(503);
      assertThat(status(port, "liveness")).isEqualTo(200);
    }
  }

  private static int status(String port, String probe) throws IOException, InterruptedException {
    var address = URI.create("http://localhost:%s/actuator/health/%s".formatted(port, probe));
    try (var client = HttpClient.newHttpClient()) {
      return client
          .send(
              HttpRequest.newBuilder(address).timeout(ANSWER_LIMIT).build(),
              BodyHandlers.discarding())
          .statusCode();
    }
  }
}
