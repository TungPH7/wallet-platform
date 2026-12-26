package dev.walletplatform.ledger.sampledata;

import dev.walletplatform.ledger.posting.Money;
import dev.walletplatform.support.yaml.YamlNode;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * The wallets that the settings ask for, by tenant id. None when sample data is off; the file is
 * not read then.
 */
@Component
class SampleData {

  private final Map<String, List<SampleWallet>> walletsByTenant = new LinkedHashMap<>();

  SampleData(SampleDataProperties properties) {
    if (!properties.enabled()) {
      return;
    }
    if (properties.tenants().isEmpty()) {
      throw new IllegalArgumentException(
          "walletplatform.sample-data.tenants names no tenant, but sample data is enabled");
    }
    if (!StringUtils.hasText(properties.file())) {
      throw new IllegalArgumentException(
          "walletplatform.sample-data.file is not set, but sample data is enabled");
    }
    var file = Path.of(properties.file());
    var tenants = new HashMap<String, YamlNode>();
    for (var node : YamlNode.load(file).mappings("tenants")) {
      var tenantId = node.text("tenantId");
      if (tenants.put(tenantId, node) != null) {
        throw node.invalid("tenantId", "the tenant %s is already in the file".formatted(tenantId));
      }
    }
    for (var tenantId : properties.tenants()) {
      var tenant = tenants.get(tenantId);
      if (tenant == null) {
        throw new IllegalArgumentException(
            "%s: tenants: has no tenant %s".formatted(file, tenantId));
      }
      walletsByTenant.put(
          tenantId, tenant.mappings("users").stream().map(user -> wallet(tenantId, user)).toList());
    }
  }

  Map<String, List<SampleWallet>> walletsByTenant() {
    return walletsByTenant;
  }

  private static SampleWallet wallet(String tenantId, YamlNode user) {
    var openingBalance = user.wholeNumber("openingBalance");
    if (openingBalance > Money.MAX_AMOUNT) {
      throw user.invalid(
          "openingBalance", "must not be above the wallet limit %d".formatted(Money.MAX_AMOUNT));
    }
    return new SampleWallet(tenantId, user.text("id"), user.text("walletNumber"), openingBalance);
  }
}
