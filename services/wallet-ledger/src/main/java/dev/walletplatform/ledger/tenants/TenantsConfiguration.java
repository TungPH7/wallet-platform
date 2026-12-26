package dev.walletplatform.ledger.tenants;

import dev.walletplatform.support.tenants.TenantDirectory;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class TenantsConfiguration {

  /** Loaded at startup, so a missing or incomplete tenants file stops the application. */
  @Bean
  TenantDirectory tenantDirectory(@Value("${walletplatform.tenants-file}") String file) {
    return TenantDirectory.load(Path.of(file));
  }
}
