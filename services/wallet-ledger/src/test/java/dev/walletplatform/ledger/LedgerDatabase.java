package dev.walletplatform.ledger;

import dev.walletplatform.testsupport.LatencyProxy;
import dev.walletplatform.testsupport.RepositoryFiles;
import java.util.stream.Stream;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** One ledger database, and the application started on it. */
public record LedgerDatabase(String url, String appPassword, String migrationPassword) {

  static final String APP_ROLE = "ledger_app";
  static final String MIGRATION_ROLE = "ledger_migration";
  private static final String TENANTS_FILE = "--walletplatform.tenants-file=";
  private static final String KAFKA = "--spring.kafka.bootstrap-servers=";

  /** Connects with the account that the running application uses. */
  public JdbcClient asApp() {
    return JdbcClient.create(new DriverManagerDataSource(url, APP_ROLE, appPassword));
  }

  /** Connects with the account that owns the database. */
  public JdbcClient asMigration() {
    return JdbcClient.create(new DriverManagerDataSource(url, MIGRATION_ROLE, migrationPassword));
  }

  /** Starts the application without a web server, which runs the migrations, and stops it. */
  public void migrate(String... arguments) {
    startApplication(arguments).close();
  }

  /** Starts the application with a web server on a free port. */
  public ConfigurableApplicationContext startWebApplication(String... arguments) {
    return startWebApplication(context -> {}, arguments);
  }

  /** As above, with beans of the test added to those of the application. */
  public ConfigurableApplicationContext startWebApplication(
      ApplicationContextInitializer<GenericApplicationContext> testBeans, String... arguments) {
    return start(
        WebApplicationType.SERVLET,
        testBeans,
        Stream.concat(Stream.of("--server.port=0"), Stream.of(arguments)).toArray(String[]::new));
  }

  /** The same database, reached through a proxy. */
  public LedgerDatabase through(LatencyProxy proxy) {
    return new LedgerDatabase(
        url.replaceFirst("//[^/]+/", "//%s:%d/".formatted(proxy.host(), proxy.port())),
        appPassword,
        migrationPassword);
  }

  /** Starts the application without a web server. The caller closes it. */
  public ConfigurableApplicationContext startApplication(String... arguments) {
    return startApplication(context -> {}, arguments);
  }

  /** As above, with beans of the test added to those of the application. */
  public ConfigurableApplicationContext startApplication(
      ApplicationContextInitializer<GenericApplicationContext> testBeans, String... arguments) {
    return start(WebApplicationType.NONE, testBeans, arguments);
  }

  private ConfigurableApplicationContext start(
      WebApplicationType type,
      ApplicationContextInitializer<GenericApplicationContext> testBeans,
      String... arguments) {
    var settings =
        Stream.of(
            "--spring.datasource.url=" + url,
            "--spring.datasource.password=" + appPassword,
            "--spring.flyway.password=" + migrationPassword);
    // Spring joins the values of a setting that is given twice.
    if (Stream.of(arguments).noneMatch(argument -> argument.startsWith(TENANTS_FILE))) {
      settings =
          Stream.concat(
              settings,
              Stream.of(
                  TENANTS_FILE + RepositoryFiles.path("test-fixtures/two-tenants/tenants.yaml")));
    }
    // Without a Kafka of the test, the relay of the outbox waits for a day before its first cycle.
    if (Stream.of(arguments).noneMatch(argument -> argument.startsWith(KAFKA))) {
      settings =
          Stream.concat(
              settings,
              Stream.of(KAFKA + "localhost:1", "--walletplatform.outbox.poll-interval=1d"));
    }
    return new SpringApplicationBuilder(LedgerApplication.class)
        .web(type)
        .initializers(testBeans)
        .run(Stream.concat(settings, Stream.of(arguments)).toArray(String[]::new));
  }
}
