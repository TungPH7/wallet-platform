package dev.walletplatform.ledger;

import dev.walletplatform.testsupport.ContainerImages;
import dev.walletplatform.testsupport.LatencyProxy;
import dev.walletplatform.testsupport.RepositoryFiles;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.Network;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

/** A PostgreSQL container set up by deploy/postgres/init/02-ledger.sh, as in every environment. */
public final class LedgerPostgres implements AutoCloseable {

  private static final String INIT_SCRIPT = "deploy/postgres/init/02-ledger.sh";
  private static final String DATABASE = "ledger";
  private static final String ALIAS = "postgres";

  private final String appPassword = UUID.randomUUID().toString();
  private final String migrationPassword = UUID.randomUUID().toString();
  private final Network network = Network.newNetwork();
  private final AtomicInteger databases = new AtomicInteger();
  private final PostgreSQLContainer container =
      new PostgreSQLContainer(
              DockerImageName.parse(ContainerImages.get("POSTGRES_IMAGE"))
                  .asCompatibleSubstituteFor(PostgreSQLContainer.IMAGE))
          // The default of Testcontainers, fsync off, and enough connections for the tests that run
          // 100 postings at once; the default of PostgreSQL is 100 for all databases together.
          .withCommand("postgres", "-c", "fsync=off", "-c", "max_connections=200")
          .withNetwork(network)
          .withNetworkAliases(ALIAS)
          .withPassword(UUID.randomUUID().toString())
          .withEnv("LEDGER_DB_APP_PASSWORD", appPassword)
          .withEnv("LEDGER_DB_MIGRATION_PASSWORD", migrationPassword)
          .withCopyFileToContainer(
              MountableFile.forHostPath(RepositoryFiles.path(INIT_SCRIPT), 0755),
              "/docker-entrypoint-initdb.d/02-ledger.sh");

  private LedgerPostgres() {
    container.start();
  }

  /** The container that all test classes share. Testcontainers removes it when the JVM ends. */
  public static LedgerPostgres shared() {
    return Shared.INSTANCE;
  }

  /** A container of its own, for a test that stops it. */
  public static LedgerPostgres startNew() {
    return new LedgerPostgres();
  }

  /** The database {@code ledger} as the init script leaves it. */
  public LedgerDatabase initialDatabase() {
    return database(DATABASE);
  }

  /** A new, empty copy of the database {@code ledger}, with a Flyway history of its own. */
  public LedgerDatabase newDatabase() {
    var name = DATABASE + "_" + databases.incrementAndGet();
    JdbcClient.create(
            new DriverManagerDataSource(
                container.getJdbcUrl(), container.getUsername(), container.getPassword()))
        .sql(
            "CREATE DATABASE %s TEMPLATE %s OWNER %s"
                .formatted(name, DATABASE, LedgerDatabase.MIGRATION_ROLE))
        .update();
    return database(name);
  }

  /** Starts a proxy in front of this container; see {@link LedgerDatabase#through}. */
  public LatencyProxy startProxy() {
    return LatencyProxy.start(network, ALIAS + ":" + PostgreSQLContainer.POSTGRESQL_PORT);
  }

  @Override
  public void close() {
    container.stop();
    network.close();
  }

  private LedgerDatabase database(String name) {
    var url =
        "jdbc:postgresql://%s:%d/%s"
            .formatted(
                container.getHost(),
                container.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT),
                name);
    return new LedgerDatabase(url, appPassword, migrationPassword);
  }

  private static final class Shared {
    static final LedgerPostgres INSTANCE = new LedgerPostgres();
  }
}
