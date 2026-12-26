package dev.walletplatform.ledger.security;

import org.springframework.util.Assert;

/**
 * Who makes a call: a user of one tenant.
 *
 * @param subject the user, as the {@code sub} claim of the access token names them
 */
public record CallerContext(String tenantId, String subject) {

  /**
   * The request attribute that carries the caller. Only code of this service can set it: nothing a
   * client sends becomes a request attribute. Whoever sets it has proved who the caller is.
   */
  public static final String REQUEST_ATTRIBUTE = CallerContext.class.getName();

  public CallerContext {
    Assert.hasText(tenantId, "tenantId is missing");
    Assert.hasText(subject, "subject is missing");
  }
}
