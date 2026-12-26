package dev.walletplatform.ledger;

import dev.walletplatform.testsupport.RepositoryFiles;
import java.util.stream.Stream;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** One ledger database, and the application started on it. */
public record LedgerDatabase(String url, String appPassword, String migrationPassword) {

  static final String APP_ROLE = "ledger_app";
  static final String MIGRATION_ROLE = "ledger_migration";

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
  public ConfigurableApplicationContext startWebApplication() {
    return start(WebApplicationType.SERVLET, "--server.port=0");
  }

  /** Starts the application without a web server. The caller closes it. */
  public ConfigurableApplicationContext startApplication(String... arguments) {
    return start(WebApplicationType.NONE, arguments);
  }

  private ConfigurableApplicationContext start(WebApplicationType type, String... arguments) {
    var settings =
        Stream.of(
            "--spring.datasource.url=" + url,
            "--spring.datasource.password=" + appPassword,
            "--spring.flyway.password=" + migrationPassword,
            "--walletplatform.tenants-file="
                + RepositoryFiles.path("test-fixtures/two-tenants/tenants.yaml"));
    return new SpringApplicationBuilder(LedgerApplication.class)
        .web(type)
        .run(Stream.concat(settings, Stream.of(arguments)).toArray(String[]::new));
  }
}
