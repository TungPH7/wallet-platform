package dev.walletplatform.ledger.security;

import static org.assertj.core.api.Assertions.assertThat;

import dev.walletplatform.ledger.LedgerClient;
import dev.walletplatform.ledger.LedgerPostgres;
import dev.walletplatform.ledger.SampleUsers;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

/** Code that answers requests in another way than the controllers of today is closed too. */
class AddedHandlerTest {

  private static final CallerContext CALLER = new CallerContext("tenant", "caller");

  private static final List<String> handled = new CopyOnWriteArrayList<>();

  @Test
  void handlerOfAnyKindNeedsAToken() {
    try (var application =
            LedgerPostgres.shared()
                .newDatabase()
                .startWebApplication(AddedHandlerTest::addHandlers, SampleUsers.settings());
        var client = new LedgerClient(application)) {
      // The path has a controller for GET, so a controller mapping alone would say "wrong method".
      assertClosed(client, "POST", "/v1/wallets/me", "UNAUTHENTICATED");
      assertClosed(client, "GET", "/v1/route", "UNAUTHENTICATED");
      // Spring MVC does not know servlets, so the answer is that there is nothing.
      assertClosed(client, "GET", "/v1/servlet", "NOT_FOUND");
      assertClosed(client, "GET", "/actuator/servlet", "NOT_FOUND");
      assertThat(handled).isEmpty();

      // They are there: a known caller reaches them.
      for (var path : List.of("/v1/route", "/v1/servlet")) {
        assertThat(client.send("GET", path, CALLER, BodyPublishers.noBody()).status())
            .isEqualTo(200);
      }
      assertThat(client.send("POST", "/v1/wallets/me", CALLER, BodyPublishers.noBody()).status())
          .isEqualTo(200);
      assertThat(handled).containsExactly("route", "servlet", "route");
    }
  }

  private static void assertClosed(LedgerClient client, String method, String path, String code) {
    assertThat(client.send(method, path, null, BodyPublishers.noBody()).code())
        .as("%s %s", method, path)
        .isEqualTo(code);
  }

  private static void addHandlers(GenericApplicationContext application) {
    LedgerClient.addCallerFilter(application);
    application.registerBean(
        "addedRoutes",
        RouterFunction.class,
        () ->
            RouterFunctions.route()
                .POST("/v1/wallets/me", request -> handled("route"))
                .GET("/v1/route", request -> handled("route"))
                .build());
    application.registerBean(
        "addedServlet",
        ServletRegistrationBean.class,
        () ->
            new ServletRegistrationBean<>(new AddedServlet(), "/v1/servlet", "/actuator/servlet"));
  }

  private static ServerResponse handled(String what) {
    handled.add(what);
    return ServerResponse.ok().build();
  }

  private static final class AddedServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) {
      handled.add("servlet");
    }
  }
}
