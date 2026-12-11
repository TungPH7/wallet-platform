package dev.walletplatform.smoke;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BuildInfoTest {
  @Test
  void reportsTheJavaFeatureVersionTheBuildRequires() {
    assertThat(BuildInfo.requiredJavaFeatureVersion()).isEqualTo(25);
    assertThat(Runtime.version().feature()).isEqualTo(BuildInfo.requiredJavaFeatureVersion());
  }
}
