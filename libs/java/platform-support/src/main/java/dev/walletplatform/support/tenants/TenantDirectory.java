package dev.walletplatform.support.tenants;

import dev.walletplatform.support.yaml.YamlNode;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** The tenants of this environment, read once from the tenants file. */
public final class TenantDirectory {

  private final Map<String, TenantConfig> byHost = new HashMap<>();
  private final Map<String, TenantConfig> byIssuer = new HashMap<>();

  private TenantDirectory() {}

  /** Reads the file. A file that is missing or incomplete stops the caller with a clear error. */
  public static TenantDirectory load(Path file) {
    var directory = new TenantDirectory();
    var ids = new HashSet<String>();
    for (var node : YamlNode.load(file).mapping("walletplatform").mappings("tenants")) {
      var tenant =
          new TenantConfig(
              node.text("id"),
              node.text("host"),
              node.text("displayName"),
              node.text("issuer"),
              node.text("issuerInternalUrl"),
              node.text("audience"),
              node.text("webClientId"));
      if (!ids.add(tenant.id())) {
        throw node.invalid("id", "another tenant has the same id");
      }
      if (directory.byHost.put(normalize(tenant.host()), tenant) != null) {
        throw node.invalid("host", "another tenant has the same host");
      }
      if (directory.byIssuer.put(tenant.issuer(), tenant) != null) {
        throw node.invalid("issuer", "another tenant has the same issuer");
      }
    }
    return directory;
  }

  /** Finds a tenant by the value of a Host header: ignores letter case and the port. */
  public Optional<TenantConfig> byHost(String host) {
    return Optional.ofNullable(host).map(TenantDirectory::normalize).map(byHost::get);
  }

  /** Finds a tenant by the {@code iss} claim of a token, compared character by character. */
  public Optional<TenantConfig> byIssuer(String issuer) {
    return Optional.ofNullable(issuer).map(byIssuer::get);
  }

  private static String normalize(String host) {
    return host.replaceFirst(":\\d*$", "").toLowerCase(Locale.ROOT);
  }
}
