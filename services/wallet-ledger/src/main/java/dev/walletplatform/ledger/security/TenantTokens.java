package dev.walletplatform.ledger.security;

import com.nimbusds.jose.jwk.source.JWKSetBasedJWKSource;
import dev.walletplatform.support.tenants.TenantConfig;
import dev.walletplatform.support.tenants.TenantDirectory;
import java.net.http.HttpClient;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationManagerResolver;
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
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.util.StringUtils;

/**
 * Finds out how to check a token from the issuer it names. An issuer that no tenant has gets
 * nothing, and no call is made for it. Every address and every expected value comes from the
 * tenants file, none from the token.
 */
class TenantTokens implements AuthenticationManagerResolver<String> {

  /** The {@code typ} claim that Keycloak gives an access token; an ID token has {@code ID}. */
  private static final String ACCESS_TOKEN = "Bearer";

  private final TenantDirectory tenants;
  private final IdentityProperties properties;

  /** It follows no redirect, so it calls no address but those of the tenants file. */
  private final HttpClient http =
      HttpClient.newBuilder()
          .version(HttpClient.Version.HTTP_1_1)
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();

  private final LongSupplier nanoTime;
  private final Map<String, AuthenticationManager> byIssuer = new ConcurrentHashMap<>();

  TenantTokens(TenantDirectory tenants, IdentityProperties properties, LongSupplier nanoTime) {
    this.tenants = tenants;
    this.properties = properties;
    this.nanoTime = nanoTime;
  }

  @Override
  public AuthenticationManager resolve(String issuer) {
    return tenants
        .byIssuer(issuer)
        .map(tenant -> byIssuer.computeIfAbsent(issuer, unused -> managerOf(tenant)))
        .orElse(null);
  }

  private AuthenticationManager managerOf(TenantConfig tenant) {
    var keys = new TenantKeys(tenant, properties, http, nanoTime);
    var decoder =
        NimbusJwtDecoder.withJwkSource(new JWKSetBasedJWKSource<>(keys))
            // What Keycloak signs with by default. A fixed list keeps a token from choosing.
            .jwsAlgorithm(SignatureAlgorithm.RS256)
            .build();
    decoder.setJwtValidator(validatorOf(tenant));
    var provider = new JwtAuthenticationProvider(decoder);
    provider.setJwtAuthenticationConverter(
        jwt -> new CallerAuthentication(new CallerContext(tenant.id(), jwt.getSubject())));
    return provider::authenticate;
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
        TenantTokens::refuseBoundToken);
  }
}
