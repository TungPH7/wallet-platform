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
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** No read of the ledger gives a caller a row of another tenant. */
class TenantIsolationTest {

  private static final String KEY = "same-key";

  /**
   * Calls every public method of every repository, including those that later changes add. One user
   * of each tenant has the same name, wallet number and idempotency key.
   */
  @Test
  void everyRepositoryQueryFiltersByTenant() {
    var users = List.of(SampleUsers.ofFirstTenant().get(0), SampleUsers.ofSecondTenant().get(0));
    assertThat(users.get(0).walletNumber()).isEqualTo(users.get(1).walletNumber());
    try (var application =
        LedgerPostgres.shared().newDatabase().startApplication(SampleUsers.settings())) {
      users.forEach(user -> transferWithSameKey(application, user));

      var repositories = application.getBeansWithAnnotation(Repository.class).values();
      assertThat(repositories).isNotEmpty();
      for (var repository : repositories) {
        var methods =
            Arrays.stream(AopUtils.getTargetClass(repository).getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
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
