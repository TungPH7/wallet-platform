package dev.walletplatform.testsupport;

/** What is wrong with an access token of {@link TwoTenantKeycloak}. */
public enum TokenVariant {
  /** Nothing. */
  VALID("test-token"),
  /** It has ended. */
  EXPIRED("test-token-short-lived"),
  /** It is not meant for the services of the tenant. */
  NO_AUDIENCE("test-token-no-audience");

  /** A client of test-fixtures/two-tenants/test-token-clients.json. */
  final String clientId;

  TokenVariant(String clientId) {
    this.clientId = clientId;
  }
}
