package dev.walletplatform.ledger;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleResponse;
import dev.walletplatform.ledger.posting.TestLedger;
import dev.walletplatform.ledger.security.CallerContext;
import dev.walletplatform.testsupport.RepositoryFiles;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Calls a running ledger over HTTP. The answer of every operation of the contract is compared with
 * contracts/openapi/wallet-ledger-v1.yaml, so a test that gets one also proves its form.
 */
public final class LedgerClient implements AutoCloseable {

  /** Names the caller to {@link #addCallerFilter}. The application itself does not know it. */
  private static final String CALLER_HEADER = "Test-Caller";

  private static final Duration LIMIT = Duration.ofSeconds(60);
  private static final JsonMapper JSON = new JsonMapper();
  private static final OpenApiInteractionValidator CONTRACT =
      OpenApiInteractionValidator.createFor(
              RepositoryFiles.path("contracts/openapi/wallet-ledger-v1.yaml").toUri().toString())
          .build();

  private final HttpClient http = HttpClient.newHttpClient();
  private final String address;

  public LedgerClient(ConfigurableApplicationContext application) {
    this.address =
        "http://localhost:" + application.getEnvironment().getProperty("local.server.port");
  }

  /**
   * Lets a test choose the caller of a request without a token. For the application of a test only.
   * The filter runs before the security filters and leaves the caller where they look for one that
   * is already known, in a request attribute that nothing in a request can set.
   */
  public static void addCallerFilter(GenericApplicationContext application) {
    var contexts = new RequestAttributeSecurityContextRepository();
    Filter filter =
        (request, response, chain) -> {
          var caller = ((HttpServletRequest) request).getHeader(CALLER_HEADER);
          if (caller != null) {
            var parts = caller.split(" ");
            var authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                    new CallerContext(parts[0], parts[1]), null, List.of());
            contexts.saveContext(
                new SecurityContextImpl(authentication),
                (HttpServletRequest) request,
                (HttpServletResponse) response);
          }
          chain.doFilter(request, response);
        };
    application.registerBean(
        "testCallerFilter",
        FilterRegistrationBean.class,
        () -> {
          var registration = new FilterRegistrationBean<>(filter);
          registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
          return registration;
        });
  }

  public static CallerContext caller(TestLedger ledger, TestLedger.Wallet wallet) {
    return new CallerContext(ledger.tenant, wallet.owner());
  }

  public Answer wallet(CallerContext caller, String... headers) {
    return checked(
        Request.Method.GET,
        send("GET", "/v1/wallets/me", caller, BodyPublishers.noBody(), headers));
  }

  /** Sends a transfer. A key or caller that is null is left out. */
  public Answer transfer(CallerContext caller, String key, String body, String... headers) {
    return transfer(caller, key, "application/json", BodyPublishers.ofString(body), headers);
  }

  public Answer transfer(
      CallerContext caller, String key, String contentType, BodyPublisher body, String... headers) {
    var all = new java.util.ArrayList<>(java.util.List.of(headers));
    if (key != null) {
      all.addAll(java.util.List.of("Idempotency-Key", key));
    }
    if (contentType != null) {
      all.addAll(java.util.List.of("Content-Type", contentType));
    }
    return checked(
        Request.Method.POST,
        send("POST", "/v1/transfers", caller, body, all.toArray(String[]::new)));
  }

  /** Any request. The answer is not compared with the contract. */
  public Answer send(
      String method, String path, CallerContext caller, BodyPublisher body, String... headers) {
    var request =
        HttpRequest.newBuilder(URI.create(address + path)).timeout(LIMIT).method(method, body);
    for (var i = 0; i < headers.length; i += 2) {
      request.header(headers[i], headers[i + 1]);
    }
    if (caller != null) {
      request.header(CALLER_HEADER, caller.tenantId() + " " + caller.subject());
    }
    try {
      var start = System.nanoTime();
      var response = http.send(request.build(), BodyHandlers.ofString());
      return new Answer(path, response, Duration.ofNanos(System.nanoTime() - start));
    } catch (IOException e) {
      throw new java.io.UncheckedIOException(e);
    } catch (InterruptedException e) {
      throw new IllegalStateException(e);
    }
  }

  @Override
  public void close() {
    http.close();
  }

  private static Answer checked(Request.Method method, Answer answer) {
    var response = SimpleResponse.Builder.status(answer.status()).withBody(answer.body());
    answer.response.headers().map().forEach(response::withHeader);
    assertThat(CONTRACT.validateResponse(answer.path, method, response.build()).getMessages())
        .as("%s %s answered %s", method, answer.path, answer)
        .isEmpty();
    return answer;
  }

  /** The JSON of a transfer in VND; without a note when it is null. */
  public static String transferBody(String toWalletNumber, long amount, String note) {
    var body =
        JSON.createObjectNode()
            .put("toWalletNumber", toWalletNumber)
            .put("amount", amount)
            .put("currency", "VND");
    if (note != null) {
      body.put("note", note);
    }
    return body.toString();
  }

  /** An answer, and how long it took. */
  public record Answer(String path, HttpResponse<String> response, Duration time) {

    public int status() {
      return response.statusCode();
    }

    public String body() {
      return response.body();
    }

    public JsonNode json() {
      return JSON.readTree(body());
    }

    /** The error code, or null when the answer has none. */
    public String code() {
      return json().path("code").stringValue(null);
    }

    public String header(String name) {
      return response.headers().firstValue(name.toLowerCase(Locale.ROOT)).orElse(null);
    }

    @Override
    public String toString() {
      return "%d %s %s".formatted(status(), response.headers().map(), body());
    }
  }
}
