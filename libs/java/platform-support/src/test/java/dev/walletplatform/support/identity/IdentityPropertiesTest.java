package dev.walletplatform.support.identity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class IdentityPropertiesTest {

  private final ApplicationContextRunner application =
      new ApplicationContextRunner().withUserConfiguration(Settings.class);

  @EnableConfigurationProperties(IdentityProperties.class)
  static class Settings {}

  private ApplicationContextRunner with(
      String fetch, String pause, String refresh, String cache, String skew) {
    var prefix = "walletplatform.identity.";
    return application.withPropertyValues(
        prefix + "fetch-timeout=" + fetch,
        prefix + "key-retry-pause=" + pause,
        prefix + "key-refresh-interval=" + refresh,
        prefix + "key-cache-time=" + cache,
        prefix + "clock-skew=" + skew);
  }

  @ParameterizedTest
  @CsvSource({"2s,5s,10s,5m,5s", "1s,1001ms,1001ms,1002ms,0s"})
  void settingsInOrderAreAccepted(
      String fetch, String pause, String refresh, String cache, String skew) {
    with(fetch, pause, refresh, cache, skew)
        .run(context -> assertThat(context).hasSingleBean(IdentityProperties.class));
  }

  @ParameterizedTest
  @CsvSource({
    "0s,5s,10s,5m",
    "5s,5s,10s,5m", // no rest between two calls that hang
    "2s,11s,10s,5m", // slower to recover than to find a new key
    "2s,5s,5m,5m", // the keys end before a token may ask for new ones
  })
  void settingsOutOfOrderStopTheApplication(
      String fetch, String pause, String refresh, String cache) {
    with(fetch, pause, refresh, cache, "5s")
        .run(context ->
            assertThat(context.getStartupFailure())
                .rootCause()
                .hasMessageContaining(
                    "0 < fetch-timeout < key-retry-pause <= key-refresh-interval < key-cache-time"));
  }

  @Test
  void negativeSkewStopsTheApplication() {
    with("2s", "5s", "10s", "5m", "-1s")
        .run(context ->
            assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("clock-skew"));
  }
}
