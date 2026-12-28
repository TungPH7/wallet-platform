package dev.walletplatform.gateway;

import io.netty.channel.ChannelOption;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.config.HttpClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The HTTP client that calls the services. application.yaml sets its connection pool. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(BackendProperties.class)
class BackendConfiguration {

  @Bean
  HttpClientCustomizer backendClient(BackendProperties properties) {
    return client ->
        client
            // By default the client tries once more when a connection breaks before the request was
            // sent. The gateway never repeats a call (decision 0025, point 12): the caller does,
            // with
            // the same Idempotency-Key.
            .disableRetry(true)
            // Otherwise an attempt to connect would go on after the request has ended.
            .option(
                ChannelOption.CONNECT_TIMEOUT_MILLIS,
                Math.toIntExact(properties.backendTimeout().toMillis()));
  }
}
