package dev.walletplatform.ledger.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.JWKSetCacheRefreshEvaluator;
import com.nimbusds.jose.jwk.source.JWKSetSource;
import com.nimbusds.jose.proc.SecurityContext;
import dev.walletplatform.ledger.web.LedgerErrorCode;
import dev.walletplatform.support.tenants.TenantConfig;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.text.ParseException;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.LongSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The public keys of one tenant, loaded from its {@code issuerInternalUrl} when first needed.
 *
 * <p>There is at most one call to Keycloak at a time, and everyone who needs its result waits for
 * that call. So a slow Keycloak holds each request for at most the time limit. The cache of the
 * library lets waiting requests make their calls one after another, each with a new limit.
 *
 * <p>A failed call answers for a pause. After the pause one request calls again and waits, and the
 * failure goes on answering all others until that call has brought keys. Otherwise every new call
 * to a Keycloak that hangs would hold all requests of the tenant, and with them the threads that
 * serve the other tenants.
 */
class TenantKeys implements JWKSetSource<SecurityContext> {

  private static final Logger log = LoggerFactory.getLogger(TenantKeys.class);

  /** Where Keycloak serves the keys of a realm, below the address of the realm. */
  private static final String KEYS_PATH = "/protocol/openid-connect/certs";

  private final String tenantId;
  private final URI address;
  private final IdentityProperties properties;
  private final HttpClient http;
  private final LongSupplier nanoTime;

  private volatile Loaded loaded;

  /** The last failure, until keys are loaded. */
  private volatile Failure failure;

  private Call lastCall;

  TenantKeys(
      TenantConfig tenant, IdentityProperties properties, HttpClient http, LongSupplier nanoTime) {
    this.tenantId = tenant.id();
    this.address = URI.create(tenant.issuerInternalUrl() + KEYS_PATH);
    this.properties = properties;
    this.http = http;
    this.nanoTime = nanoTime;
  }

  /**
   * The library asks a second time, with a {@code refresh} that wants another set, when the first
   * one does not have the key that a token names.
   */
  @Override
  public JWKSet getJWKSet(
      JWKSetCacheRefreshEvaluator refresh, long currentTime, SecurityContext context)
      throws KeysNotLoadedException {
    var current = loaded;
    if (isGood(current, refresh)) {
      return current.keys();
    }
    try {
      return resultFor(refresh).join();
    } catch (CompletionException e) {
      throw new KeysNotLoadedException(
          e.getCause() instanceof TimeoutException
              ? LedgerErrorCode.DEPENDENCY_TIMEOUT
              : LedgerErrorCode.UPSTREAM_UNAVAILABLE,
          e.getCause());
    }
  }

  @Override
  public void close() {
    // The HTTP client is shared by all tenants and lives as long as the application.
  }

  private boolean isFresh(Loaded keys) {
    return keys != null && isWithin(properties.keyCacheTime(), keys.at());
  }

  private boolean isWithin(Duration time, long start) {
    return nanoTime.getAsLong() - start < time.toNanos();
  }

  private boolean isGood(Loaded keys, JWKSetCacheRefreshEvaluator refresh) {
    return isFresh(keys) && !refresh.requiresRefresh(keys.keys());
  }

  /** The result of a call that was made already, whenever it may answer, or else of a new one. */
  private synchronized CompletableFuture<JWKSet> resultFor(JWKSetCacheRefreshEvaluator refresh) {
    var current = loaded;
    if (isGood(current, refresh)) {
      return CompletableFuture.completedFuture(current.keys());
    }
    var running = lastCall != null && !lastCall.result().isDone();
    var failed = failure;
    if (failed != null) {
      return running || isWithin(properties.keyRetryPause(), failed.at())
          ? CompletableFuture.failedFuture(failed.cause())
          : call();
    }
    // Anyone can send a token that names a key nobody has.
    var justLoaded =
        isFresh(current) && isWithin(properties.keyRefreshInterval(), lastCall.start());
    return running || justLoaded ? lastCall.result() : call();
  }

  private CompletableFuture<JWKSet> call() {
    var start = nanoTime.getAsLong();
    var request = HttpRequest.newBuilder(address).build();
    var exchange = http.sendAsync(request, BodyHandlers.ofString());
    var result =
        exchange
            .copy()
            .orTimeout(properties.fetchTimeout().toNanos(), TimeUnit.NANOSECONDS)
            .whenComplete((response, problem) -> exchange.cancel(true))
            .thenApply(TenantKeys::read)
            .whenComplete((keys, problem) -> {
              if (problem == null) {
                loaded = new Loaded(keys, nanoTime.getAsLong());
                failure = null;
              } else {
                var cause = problem instanceof CompletionException ? problem.getCause() : problem;
                failure = new Failure(cause, nanoTime.getAsLong());
                log.warn(
                    "Cannot load the keys of tenant {} from {}: {}",
                    tenantId,
                    address,
                    cause.toString());
              }
            });
    lastCall = new Call(result, start);
    return result;
  }

  private static JWKSet read(HttpResponse<String> response) {
    if (response.statusCode() != 200) {
      throw new IllegalStateException("Keycloak answered with status " + response.statusCode());
    }
    try {
      return JWKSet.parse(response.body());
    } catch (ParseException e) {
      throw new IllegalStateException("Keycloak did not answer with keys", e);
    }
  }

  private record Loaded(JWKSet keys, long at) {}

  private record Failure(Throwable cause, long at) {}

  private record Call(CompletableFuture<JWKSet> result, long start) {}
}
