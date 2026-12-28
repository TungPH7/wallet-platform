package dev.walletplatform.support.identity;

import dev.walletplatform.support.tenants.TenantConfig;
import dev.walletplatform.support.tenants.TenantDirectory;
import java.net.http.HttpClient;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.LongSupplier;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.util.StringUtils;

/**
 * Which tokens are good, and where the keys come from (decision 0031). {@link TenantTokens} and
 * {@link ReactiveTenantTokens} fit this into the two forms of Spring Security and add no rule.
 *
 * <p>Every address and every expected value comes from the tenants file, none from the token.
 *
 * @param <M> what checks the tokens of one tenant
 */
class TokenRules<M> {

  /** What Keycloak signs with by default. A fixed list keeps a token from choosing. */
  static final SignatureAlgorithm ALGORITHM = SignatureAlgorithm.RS256;

  /** The {@code typ} claim that Keycloak gives an access token; an ID token has {@code ID}. */
  private static final String ACCESS_TOKEN = "Bearer";

  private final TenantDirectory tenants;
  private final IdentityProperties properties;
  private final LongSupplier nanoTime;
  private final Function<Tenant, M> managers;

  /** It follows no redirect, so it calls no address but those of the tenants file. */
  private final HttpClient http =
      HttpClient.newBuilder()
          .version(HttpClient.Version.HTTP_1_1)
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();

  private final Map<String, M> byIssuer = new ConcurrentHashMap<>();

  TokenRules(
      TenantDirectory tenants,
      IdentityProperties properties,
      LongSupplier nanoTime,
      Function<Tenant, M> managers) {
    this.tenants = tenants;
    this.properties = properties;
    this.nanoTime = nanoTime;
    this.managers = managers;
  }

  /** Nothing for an issuer that no tenant has; no call is made for it. */
  Optional<M> managerOf(String issuer) {
    return tenants
        .byIssuer(issuer)
        .map(tenant -> byIssuer.computeIfAbsent(issuer, unused -> managers.apply(of(tenant))));
  }

  private Tenant of(TenantConfig tenant) {
    return new Tenant(
        tenant, new TenantKeys(tenant, properties, http, nanoTime), validatorOf(tenant));
  }

  private OAuth2TokenValidator<Jwt> validatorOf(TenantConfig tenant) {
    var time = new JwtTimestampValidator(properties.clockSkew());
    time.setAllowEmptyExpiryClaim(false);
    return JwtValidators.createDefaultWithValidators(
        time,
        new JwtIssuerValidator(tenant.issuer()),
        new JwtAudienceValidator(tenant.audience()),
        new JwtClaimValidator<Object>("typ", ACCESS_TOKEN::equals),
        new JwtClaimValidator<Object>(
            "sub", subject -> subject instanceof String text && StringUtils.hasText(text)),
        TokenRules::refuseBoundToken);
  }

  /**
   * A token that is bound to a key of its client needs a proof of that key, which no one checks.
   */
  private static OAuth2TokenValidatorResult refuseBoundToken(Jwt token) {
    return token.hasClaim("cnf")
        ? OAuth2TokenValidatorResult.failure(
            new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "The token is bound to a key", null))
        : OAuth2TokenValidatorResult.success();
  }

  /** What the check of a token of one tenant needs. */
  record Tenant(TenantConfig config, TenantKeys keys, OAuth2TokenValidator<Jwt> validator) {}
}
