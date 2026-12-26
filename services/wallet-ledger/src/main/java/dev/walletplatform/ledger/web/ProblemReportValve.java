package dev.walletplatform.ledger.web;

import java.io.IOException;
import java.util.Collections;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ErrorReportValve;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the answer to a request that Tomcat refuses by itself, such as one with a broken path or
 * too long a header. No code of Spring sees such a request. Without this class Tomcat would answer
 * with an HTML page. Tomcat creates the valve from its class name, so it has to be public.
 */
public class ProblemReportValve extends ErrorReportValve {

  private static final JsonMapper JSON =
      JsonMapper.builder().addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class).build();

  private final Problems problems = new Problems();

  @Override
  protected void report(Request request, Response response, Throwable failure) {
    // The conditions of the class above: there is an error, and nobody has answered it yet.
    if (response.getStatus() < 400
        || response.getContentWritten() > 0
        || !response.setErrorReported()) {
      return;
    }
    var languages = Collections.list(request.getHeaders(HttpHeaders.ACCEPT_LANGUAGE));
    var problem =
        problems.problem(Problems.codeOf(response.getStatus()), String.join(",", languages));
    response.setStatus(problem.getStatus());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    try {
      var writer = response.getReporter();
      if (writer != null) {
        writer.write(JSON.writeValueAsString(problem));
        response.finishResponse();
      }
    } catch (IOException e) {
      // The client is gone.
    }
  }
}
