package dev.walletplatform.testsupport;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import tools.jackson.databind.JsonNode;

/**
 * An identity provider for the tokens that Keycloak never makes: it signs whatever a test wants,
 * serves the keys where Keycloak does, and remembers every call.
 */
public final class FakeIssuer implements AutoCloseable {

  public interface Handler {
    void answer(HttpExchange exchange) throws IOException, InterruptedException;
  }

  public final List<String> calls = new CopyOnWriteArrayList<>();
  public final Path tenantsFile;
  public final Tenant first;
  public final Tenant second;

  private final HttpServer server;
  private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
  private final ConcurrentMap<String, List<RSAKey>> keys = new ConcurrentHashMap<>();

  /** Replaces the normal answer when it is set. */
  public volatile Handler handler;

  public FakeIssuer() {
    try {
      server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    server.setExecutor(threads);
    server.createContext("/", this::handle);
    server.start();
    tenantsFile = TwoTenants.tenantsFile(origin(), origin());
    var tenants = TwoTenants.JSON.readTree(tenantsFile).get("walletplatform").get("tenants");
    first = tenant(tenants.get(0));
    second = tenant(tenants.get(1));
    keys.put(first.keysPath(), List.of(newKey()));
    keys.put(second.keysPath(), List.of(newKey()));
  }

  public String origin() {
    return "http://localhost:" + server.getAddress().getPort();
  }

  public RSAKey keyOf(Tenant tenant) {
    return keys.get(tenant.keysPath()).getLast();
  }

  /** The tenant signs with a new key from now on. Keycloak still serves the old one too. */
  public RSAKey rotate(Tenant tenant) {
    var next = newKey();
    keys.compute(tenant.keysPath(), (path, old) -> List.of(old.getLast(), next));
    return next;
  }

  /** The claims of a good access token. */
  public static JWTClaimsSet.Builder claims(Tenant tenant) {
    var now = Instant.now();
    return new JWTClaimsSet.Builder()
        .issuer(tenant.issuer())
        .subject("some-user")
        .audience(List.of("another-audience", tenant.audience()))
        .issueTime(Date.from(now.minusSeconds(600)))
        .expirationTime(Date.from(now.plusSeconds(300)))
        .jwtID(UUID.randomUUID().toString())
        .claim("typ", "Bearer");
  }

  public String token(Tenant tenant) {
    return sign(keyOf(tenant), claims(tenant));
  }

  public String token(Tenant tenant, Consumer<JWTClaimsSet.Builder> change) {
    var claims = claims(tenant);
    change.accept(claims);
    return sign(keyOf(tenant), claims);
  }

  public static String sign(RSAKey key, JWTClaimsSet.Builder claims) {
    return sign(key, new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()), claims);
  }

  public static String sign(RSAKey key, JWSHeader.Builder header, JWTClaimsSet.Builder claims) {
    try {
      var token = new SignedJWT(header.build(), claims.build());
      token.sign(new RSASSASigner(key));
      return token.serialize();
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
  }

  public static RSAKey newKey() {
    try {
      return new RSAKeyGenerator(2048)
          .keyID(UUID.randomUUID().toString())
          .keyUse(KeyUse.SIGNATURE)
          .generate();
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
  }

  public static void send(HttpExchange exchange, int status, String body) throws IOException {
    var bytes = body.getBytes(StandardCharsets.UTF_8);
    exchange.sendResponseHeaders(status, bytes.length);
    exchange.getResponseBody().write(bytes);
  }

  public void sendKeys(HttpExchange exchange) throws IOException {
    var found = keys.get(exchange.getRequestURI().getPath());
    if (found == null) {
      send(exchange, 404, "");
    } else {
      send(exchange, 200, new JWKSet(List.copyOf(found)).toPublicJWKSet().toString());
    }
  }

  private void handle(HttpExchange exchange) throws IOException {
    calls.add(exchange.getRequestURI().getPath());
    try (exchange) {
      var special = handler;
      if (special == null) {
        sendKeys(exchange);
      } else {
        special.answer(exchange);
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private static Tenant tenant(JsonNode node) {
    return new Tenant(
        node.get("id").stringValue(),
        node.get("issuer").stringValue(),
        node.get("audience").stringValue());
  }

  @Override
  public void close() {
    server.stop(0);
    threads.shutdownNow();
  }

  public record Tenant(String id, String issuer, String audience) {

    public String keysPath() {
      return java.net.URI.create(issuer).getPath() + "/protocol/openid-connect/certs";
    }
  }
}
