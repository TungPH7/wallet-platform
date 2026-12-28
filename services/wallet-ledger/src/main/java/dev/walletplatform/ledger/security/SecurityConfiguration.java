package dev.walletplatform.ledger.security;

import dev.walletplatform.support.identity.IdentityProperties;
import dev.walletplatform.support.identity.TenantTokens;
import dev.walletplatform.support.tenants.TenantDirectory;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationManagerResolver;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtIssuerAuthenticationManagerResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

/** Who may call what: every operation needs an access token of a tenant, the health checks none. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication
@EnableConfigurationProperties(IdentityProperties.class)
class SecurityConfiguration {

  @Bean
  AuthenticationManagerResolver<HttpServletRequest> tenantOfToken(
      TenantDirectory tenants, IdentityProperties properties) {
    return new JwtIssuerAuthenticationManagerResolver(
        new TenantTokens(
            tenants,
            properties,
            (tenant, token) ->
                new CallerAuthentication(new CallerContext(tenant.id(), token.getSubject()))));
  }

  /** Of Actuator only the two health checks are open. The rest is closed, with a token too. */
  @Bean
  @Order(1)
  SecurityFilterChain actuator(HttpSecurity http, Refusals refusals) {
    return withoutSession(http)
        .securityMatcher("/actuator/**")
        .authorizeHttpRequests(requests ->
            requests
                .requestMatchers("/actuator/health/liveness", "/actuator/health/readiness")
                .permitAll()
                .anyRequest()
                .denyAll())
        .exceptionHandling(errors -> errors.authenticationEntryPoint(refusals::notFound))
        .build();
  }

  @Bean
  @Order(2)
  SecurityFilterChain operations(
      HttpSecurity http,
      AuthenticationManagerResolver<HttpServletRequest> tenantOfToken,
      Refusals refusals) {
    // Added by hand, because oauth2ResourceServer() always opens a page that describes this
    // service.
    // Decision 0031 compares the two.
    var tokens = new BearerTokenAuthenticationFilter(tenantOfToken);
    tokens.setAuthenticationEntryPoint(refusals::notAuthenticated);
    tokens.setAuthenticationFailureHandler(refusals::notAuthenticated);
    return withoutSession(http)
        .addFilter(tokens)
        .authorizeHttpRequests(requests ->
            requests
                // The web server forwards errors here; called from outside it is a 404.
                .requestMatchers("/error")
                .permitAll()
                .anyRequest()
                .authenticated())
        .exceptionHandling(errors -> errors.authenticationEntryPoint(refusals::noToken))
        .build();
  }

  /**
   * The caller proves who they are on every request, with a header that no browser adds by itself.
   * There is no session and no cookie, so there is nothing for a forged request to ride on.
   */
  private static HttpSecurity withoutSession(HttpSecurity http) {
    return http.sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .csrf(AbstractHttpConfigurer::disable)
        // On by default, and would answer /logout.
        .logout(AbstractHttpConfigurer::disable);
  }
}
