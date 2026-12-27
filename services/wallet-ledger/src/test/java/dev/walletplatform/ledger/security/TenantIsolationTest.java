package dev.walletplatform.ledger.security;

import static org.assertj.core.api.Assertions.assertThat;

import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.SampleUsers;
import dev.walletplatform.ledger.SampleUsers.User;
import dev.walletplatform.ledger.posting.Direction;
import dev.walletplatform.ledger.posting.LedgerPostingService;
import dev.walletplatform.ledger.posting.PostingLine;
import dev.walletplatform.ledger.posting.PostingRequest;
import dev.walletplatform.ledger.posting.TransactionKind;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.test.util.AopTestUtils;

/** No read of the ledger gives a caller a row of another tenant. */
class TenantIsolationTest {

  private static final String KEY = "same-key";

  private static final String RELAY = "dev.walletplatform.ledger.outbox.OutboxRelay";

  /** They use the database for something else than to read for a caller. */
  private static final Set<String> OTHER_USES =
      Set.of(
          // Writes. LedgerPostingServiceTest checks its tenants.
          "dev.walletplatform.ledger.posting.LedgerPostingService",
          // Writes. TransferOutboxTest checks its tenant.
          "dev.walletplatform.ledger.outbox.OutboxWriter",
          // Reads the unsent events of every tenant on purpose: one relay sends them all, and each
          // message carries its tenant. relayGivesNoRowToACaller checks that it only sends.
          RELAY,
          // Compares the loaded wallets with the sample data when the application starts.
          "dev.walletplatform.ledger.sampledata.SampleDataCheck",
          "dev.walletplatform.ledger.database.LedgerTransactionManager");

  /**
   * Calls every method of every class that reads the database, including those that later changes
   * add. One user of each tenant has the same name, wallet number and idempotency key.
   */
  @Test
  void everyRepositoryQueryFiltersByTenant() {
    var users = List.of(SampleUsers.ofFirstTenant().get(0), SampleUsers.ofSecondTenant().get(0));
    assertThat(users.get(0).walletNumber()).isEqualTo(users.get(1).walletNumber());
    try (var application =
        LedgerPostgres.shared().newDatabase().startWebApplication(SampleUsers.settings())) {
      users.forEach(user -> transferWithSameKey(application, user));

      var readers = readers(application);
      assertThat(readers).isNotEmpty();
      for (var repository : readers) {
        var methods =
            Arrays.stream(repository.getClass().getDeclaredMethods())
                .filter(method -> !Modifier.isPrivate(method.getModifiers()))
                .filter(method -> !method.isSynthetic())
                .toList();
        assertThat(methods).isNotEmpty();
        for (var method : methods) {
          for (var owner : users) {
            var other = users.get(1 - users.indexOf(owner));
            var idsOfOwner = idsOf(application, owner.tenantId());

            // The owner finds the row. Without this, a wrong argument would look like a filter.
            assertThat(call(repository, method, owner.tenantId(), owner))
                .as("%s must give ids of the rows it reads, for this test to see them", method)
                .containsAnyOf(idsOfOwner);
            assertThat(call(repository, method, other.tenantId(), owner))
                .as("%s called for another tenant", method)
                .doesNotContain(idsOfOwner);
          }
        }
      }
    }
  }

  /**
   * What makes it safe to leave the relay out above: nothing in the service can read through it.
   */
  @Test
  void relayGivesNoRowToACaller() throws ClassNotFoundException {
    assertThat(Class.forName(RELAY).getDeclaredMethods())
        .filteredOn(method -> !Modifier.isPrivate(method.getModifiers()))
        .filteredOn(method -> !method.isSynthetic())
        .isNotEmpty()
        .allSatisfy(method -> assertThat(method.getReturnType()).isIn(void.class, boolean.class));
  }

  /**
   * Every bean of the ledger that is given access to the database, whatever it is annotated with.
   */
  private static List<Object> readers(ConfigurableApplicationContext application) {
    return Arrays.stream(application.getBeanDefinitionNames())
        .map(application::getBean)
        .map(AopTestUtils::<Object>getUltimateTargetObject)
        .filter(bean -> bean.getClass().getName().startsWith("dev.walletplatform."))
        .filter(bean -> !OTHER_USES.contains(bean.getClass().getName()))
        .filter(bean ->
            bean.getClass().isAnnotationPresent(Repository.class)
                || Arrays.stream(bean.getClass().getDeclaredConstructors())
                    .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes()))
                    .anyMatch(TenantIsolationTest::isDatabaseAccess)
                || Arrays.stream(bean.getClass().getDeclaredFields())
                    .anyMatch(field -> isDatabaseAccess(field.getType())))
        .toList();
  }

  private static boolean isDatabaseAccess(Class<?> type) {
    return Stream.of(
            JdbcClient.class,
            JdbcOperations.class,
            NamedParameterJdbcOperations.class,
            DataSource.class)
        .anyMatch(access -> access.isAssignableFrom(type));
  }

  /** The result as text, of a call for a tenant with what names the row of a user. */
  private static String call(Object repository, Method method, String tenantId, User owner) {
    var values =
        Map.of(
            "tenantId", tenantId,
            "ownerSubject", owner.id(),
            "initiatorSubject", owner.id(),
            "walletNumber", owner.walletNumber(),
            "idempotencyKey", KEY);
    var names =
        Arrays.stream(method.getParameters()).map(parameter -> parameter.getName()).toList();
    assertThat(names).as("%s must take the tenant", method).contains("tenantId");
    assertThat(values)
        .as("this test needs a value for each parameter of %s", method)
        .containsKeys(names.toArray(String[]::new));
    method.setAccessible(true);
    try {
      return String.valueOf(method.invoke(repository, names.stream().map(values::get).toArray()));
    } catch (InvocationTargetException e) {
      throw new AssertionError(method + " failed for tenant " + tenantId, e.getCause());
    } catch (IllegalAccessException e) {
      throw new AssertionError(e);
    }
  }

  private static void transferWithSameKey(ConfigurableApplicationContext application, User user) {
    var client = application.getBean(JdbcClient.class);
    var wallet = account(client, user.tenantId(), "wallet_number = '" + user.walletNumber() + "'");
    var funds = account(client, user.tenantId(), "type = 'SYSTEM_TEST_FUNDS'");
    application
        .getBean(LedgerPostingService.class)
        .post(
            new PostingRequest(
                user.tenantId(),
                TransactionKind.TRANSFER,
                user.id(),
                KEY,
                "hash",
                null,
                null,
                List.of(
                    new PostingLine(wallet, Direction.DEBIT, 100),
                    new PostingLine(funds, Direction.CREDIT, 100))));
  }

  private static UUID account(JdbcClient client, String tenantId, String condition) {
    return client
        .sql("SELECT id FROM account WHERE tenant_id = :tenant AND " + condition)
        .param("tenant", tenantId)
        .query(UUID.class)
        .single();
  }

  private static String[] idsOf(ConfigurableApplicationContext application, String tenantId) {
    return application
        .getBean(JdbcClient.class)
        .sql(
            """
            SELECT id::text FROM account WHERE tenant_id = :tenant
            UNION ALL SELECT id::text FROM ledger_transaction WHERE tenant_id = :tenant
            """)
        .param("tenant", tenantId)
        .query(String.class)
        .list()
        .toArray(String[]::new);
  }
}
