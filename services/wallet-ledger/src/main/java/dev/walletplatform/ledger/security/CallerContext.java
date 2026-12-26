package dev.walletplatform.ledger.security;

import org.springframework.util.Assert;

/**
 * Who makes a call: a user of one tenant, as a checked access token names them.
 *
 * @param tenantId the tenant whose issuer made the token
 * @param subject the user, from the {@code sub} claim
 */
public record CallerContext(String tenantId, String subject) {

  public CallerContext {
    Assert.hasText(tenantId, "tenantId is missing");
    Assert.hasText(subject, "subject is missing");
  }
}
