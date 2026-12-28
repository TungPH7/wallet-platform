package dev.walletplatform.gateway;

/**
 * Every error code that the gateway itself can answer with. Their status and text are in
 * contracts/errors/error-codes.yaml. Errors of the services behind it pass through unchanged.
 */
enum GatewayErrorCode {
  /** Any request that breaks a rule of HTTP, with or without a body. */
  MALFORMED_BODY,
  UNAUTHENTICATED,
  /** The token is good, but for another tenant than the one of the Host header. */
  TENANT_MISMATCH,
  UNKNOWN_TENANT_HOST,
  NOT_FOUND,
  METHOD_NOT_ALLOWED,
  INTERNAL_ERROR,
  /** A service, or Keycloak, does not take the call or breaks it off. */
  UPSTREAM_UNAVAILABLE,
  /** Keycloak did not answer in time. */
  DEPENDENCY_TIMEOUT,
  /** A service did not answer in time. */
  UPSTREAM_TIMEOUT
}
