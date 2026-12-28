package dev.walletplatform.support.identity;

import com.nimbusds.jose.RemoteKeySourceException;
import java.util.Optional;

/** The keys of a tenant could not be loaded, so nobody can tell whether a token is good. */
public class KeysNotLoadedException extends RemoteKeySourceException {

  /** Each service has its own error code for these. */
  public enum Reason {
    /** Keycloak did not answer within the time limit. */
    TIMEOUT,
    /** Keycloak cannot be reached, or its answer holds no keys. */
    UNAVAILABLE
  }

  private final Reason reason;

  KeysNotLoadedException(Reason reason, Throwable cause) {
    super("The keys of the tenant could not be loaded", cause);
    this.reason = reason;
  }

  public Reason reason() {
    return reason;
  }

  /** Finds out whether a refusal of Spring Security comes from keys that could not be loaded. */
  public static Optional<Reason> reasonOf(Throwable refusal) {
    for (var cause = refusal; cause != null; cause = cause.getCause()) {
      if (cause instanceof KeysNotLoadedException keys) {
        return Optional.of(keys.reason());
      }
    }
    return Optional.empty();
  }
}
