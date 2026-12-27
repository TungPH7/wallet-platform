package dev.walletplatform.testsupport;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class TwoTenantKeycloakTest {

  /** A user name that both tenants have. */
  private static final String SHARED_NAME =
      TwoTenants.users(TwoTenants.tenantIds().get(1)).get(0).get("username").stringValue();

  private static TwoTenantKeycloak keycloak;
  private static JsonNode tenants;

  @BeforeAll
  static void start() {
    keycloak = TwoTenantKeycloak.start(true);
    tenants = TwoTenants.JSON.readTree(keycloak.tenantsFile()).get("walletplatform").get("tenants");
  }

  @AfterAll
  static void stop() {
    if (keycloak != null) {
      keycloak.close();
    }
  }

  @Test
  void twoTenantKeycloakIssuesTokens() {
    assertThat(tenants).hasSize(2);
    for (var tenant : tenants) {
      var id = tenant.get("id").stringValue();
      var user =
          TwoTenants.users(id).stream()
              .filter(candidate -> candidate.get("username").stringValue().equals(SHARED_NAME))
              .findFirst()
              .orElseThrow();
      var claims = claims(keycloak.tokenFor(id, SHARED_NAME));
      assertThat(claims.get("iss")).isEqualTo(tenant.get("issuer"));
      assertThat(claims.get("sub")).isEqualTo(user.get("id"));
      assertThat(claims.get("name")).isEqualTo(user.get("displayName"));
      assertThat(audiences(claims)).contains(tenant.get("audience").stringValue());
      assertThat(end(claims)).isAfter(Instant.now());
    }
    assertThat(TwoTenants.users(tenants.get(0).get("id").stringValue()).get(0).get("id"))
        .isNotEqualTo(TwoTenants.users(tenants.get(1).get("id").stringValue()).get(0).get("id"));
  }

  @Test
  void twoTenantKeycloakIssuesInvalidVariants() {
    var tenant = tenants.get(0);
    var id = tenant.get("id").stringValue();
    var audience = tenant.get("audience").stringValue();

    var expired = claims(keycloak.tokenFor(id, SHARED_NAME, TokenVariant.EXPIRED));
    assertThat(end(expired)).isBefore(Instant.now());
    // Its end is the only thing wrong with it.
    assertThat(expired.get("iss")).isEqualTo(tenant.get("issuer"));
    assertThat(audiences(expired)).contains(audience);

    var noAudience = claims(keycloak.tokenFor(id, SHARED_NAME, TokenVariant.NO_AUDIENCE));
    assertThat(audiences(noAudience)).doesNotContain(audience);
    assertThat(noAudience.get("iss")).isEqualTo(tenant.get("issuer"));

    var untrusted = claims(keycloak.untrustedIssuerToken());
    assertThat(TwoTenants.stream(tenants).map(other -> other.get("issuer")))
        .doesNotContain(untrusted.get("iss"));
    assertThat(audiences(untrusted)).contains(audience);
  }

  private static JsonNode claims(String token) {
    return TwoTenants.JSON.readTree(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
  }

  private static Instant end(JsonNode claims) {
    return Instant.ofEpochSecond(claims.get("exp").longValue());
  }

  /** The claim is a text, a list, or missing. */
  private static List<String> audiences(JsonNode claims) {
    var audience = claims.path("aud");
    return audience.isArray()
        ? TwoTenants.stream(audience).map(JsonNode::stringValue).toList()
        : audience.isString() ? List.of(audience.stringValue()) : List.of();
  }
}
