package dev.walletplatform.ledger.database;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.transaction.autoconfigure.TransactionManagerCustomizers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The connections of the running application, with their time limits. Flyway does not get the
 * limits: Spring Boot gives it a data source of its own that takes over the URL only, so a
 * migration may run for as long as it needs.
 */
@Configuration(proxyBeanMethods = false)
class DatabaseConfiguration {

  @Bean
  @ConfigurationProperties("spring.datasource.hikari")
  HikariDataSource dataSource(DataSourceProperties properties, DatabaseProperties limits) {
    var dataSource = properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    dataSource.addDataSourceProperty(
        "options", "-c statement_timeout=" + limits.statementTimeout().toMillis());
    dataSource.addDataSourceProperty(
        "socketTimeout", String.valueOf(limits.socketTimeout().toSeconds()));
    // The pool asks a connection that has been idle whether it still works, within a limit of the
    // pool. After that a caller may wait for a new connection. Both get the limit of the socket, so
    // a call on an idle connection fails as early as one on a busy connection.
    dataSource.setConnectionTimeout(limits.socketTimeout().toMillis());
    dataSource.setValidationTimeout(limits.socketTimeout().toMillis());
    // The detail of a server error quotes the row, and would bring the note of a transfer into the
    // log.
    dataSource.addDataSourceProperty("logServerErrorDetail", "false");
    return dataSource;
  }

  @Bean
  LedgerTransactionManager transactionManager(
      DataSource dataSource, ObjectProvider<TransactionManagerCustomizers> customizers) {
    var transactionManager = new LedgerTransactionManager(dataSource);
    // As Spring Boot does for the transaction manager that this one replaces.
    customizers.ifAvailable(all -> all.customize(transactionManager));
    return transactionManager;
  }
}
