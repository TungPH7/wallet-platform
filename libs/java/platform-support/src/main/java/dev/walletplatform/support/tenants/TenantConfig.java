package dev.walletplatform.support.tenants;

/**
 * One tenant of the tenants file. deploy/tenants/tenants.schema.json describes each field.
 *
 * @param issuer public address of the realm, compared with the {@code iss} claim
 * @param issuerInternalUrl the same realm as seen from inside the environment
 */
public record TenantConfig(
    String id,
    String host,
    String displayName,
    String issuer,
    String issuerInternalUrl,
    String audience,
    String webClientId) {}
