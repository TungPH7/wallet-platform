package dev.walletplatform.gateway;

import dev.walletplatform.support.identity.IdentityProperties;
import dev.walletplatform.support.identity.ReactiveTenantTokens;
import dev.walletplatform.support.tenants.TenantDirectory;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.ReactiveAuthenticationManagerResolver;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity.CsrfSpec;
import org.springframework.security.config.web.server.ServerHttpSecurity.LogoutSpec;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.BearerTokenErrors;
import org.springframework.security.oauth2.server.resource.authentication.JwtIssuerReactiveAuthenticationManagerResolver;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter;
import org.springframework.security.web.server.firewall.ServerExchangeRejectedHandler;
import org.springframework.security.web.server.savedrequest.NoOpServerRequestCache;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * What a request has to pass before it is forwarded: the host of a tenant, a good access token, and
 * the same tenant in both. Only the health checks need none of them.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IdentityProperties.class)
class SecurityConfiguration {

  /** Exists only when walletplatform.diagnostics.enabled is true, and is a 404 otherwise. */
  static final String DIAGNOSTICS_PATH = "/internal/diagnostics/host";

  /** Loaded at startup, so a missing or incomplete tenants file stops the application. */
  @Bean
  TenantDirectory tenantDirectory(@Value("${walletplatform.tenants-file}") String file) {
    return TenantDirectory.load(Path.of(file));
  }

  @Bean
  ReactiveAuthenticationManagerResolver<ServerWebExchange> tenantOfToken(
      TenantDirectory tenants, IdentityProperties properties) {
    return new JwtIssuerReactiveAuthenticationManagerResolver(
        new ReactiveTenantTokens(
            tenants, properties, (tenant, token) -> new TenantCaller(tenant.id())));
  }

  /** Of Actuator only the two health checks are open. The rest is closed, with a token too. */
  @Bean
  @Order(1)
  SecurityWebFilterChain actuator(ServerHttpSecurity http, Refusals refusals) {
    return withoutSession(http)
        .securityMatcher(ServerWebExchangeMatchers.pathMatchers("/actuator/**"))
        .authorizeExchange(requests ->
            requests
                .pathMatchers("/actuator/health/liveness", "/actuator/health/readiness")
                .permitAll()
                .anyExchange()
                .denyAll())
        .exceptionHandling(errors -> errors.authenticationEntryPoint(refusals::notFound))
        .build();
  }

  @Bean
  @Order(2)
  SecurityWebFilterChain operations(
      ServerHttpSecurity http,
      TenantDirectory tenants,
      ReactiveAuthenticationManagerResolver<ServerWebExchange> tenantOfToken,
      Refusals refusals) {
    return withoutSession(http)
        .addFilterAt(new TenantResolver(tenants), SecurityWebFiltersOrder.FIRST)
        .oauth2ResourceServer(tokens ->
            tokens
                .bearerTokenConverter(oneToken())
                .authenticationManagerResolver(tenantOfToken)
                .authenticationFailureHandler(
                    (filter, reason) -> refusals.badToken(filter.getExchange(), reason)))
        .addFilterAfter(new TenantIssuerFilter(), SecurityWebFiltersOrder.AUTHENTICATION)
        .authorizeExchange(requests ->
            requests.pathMatchers(DIAGNOSTICS_PATH).permitAll().anyExchange().authenticated())
        .exceptionHandling(errors -> errors.authenticationEntryPoint(refusals::noToken))
        .build();
  }

  /** Spring Security refuses unusual requests before the rules above, with an empty answer. */
  @Bean
  ServerExchangeRejectedHandler rejectedRequests(Problems problems) {
    return (exchange, reason) ->
        problems.answer(exchange, GatewayErrorCode.MALFORMED_BODY, HttpHeaders.EMPTY);
  }

  /**
   * Reads the token of the one Authorization header. The library takes the first of several, and
   * the service behind the gateway could take another.
   */
  private static ServerAuthenticationConverter oneToken() {
    var library = new ServerBearerTokenAuthenticationConverter();
    return exchange -> {
      var headers = exchange.getRequest().getHeaders().get(HttpHeaders.AUTHORIZATION);
      return headers != null && headers.size() > 1
          ? Mono.error(
              new OAuth2AuthenticationException(
                  BearerTokenErrors.invalidRequest("More than one Authorization header")))
          : library.convert(exchange);
    };
  }

  /**
   * The caller proves who they are on every request, with a header that no browser adds by itself.
   * There is no session and no cookie, so there is nothing for a forged request to ride on.
   */
  private static ServerHttpSecurity withoutSession(ServerHttpSecurity http) {
    return http.requestCache(cache -> cache.requestCache(NoOpServerRequestCache.getInstance()))
        .csrf(CsrfSpec::disable)
        // On by default, and would answer /logout.
        .logout(LogoutSpec::disable);
  }
}
