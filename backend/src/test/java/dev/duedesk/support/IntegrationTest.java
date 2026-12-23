package dev.duedesk.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import dev.duedesk.auth.TokenService;
import dev.duedesk.user.Role;
import dev.duedesk.user.User;
import dev.duedesk.user.UserService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Base for API tests: a real Spring context and a real PostgreSQL database (migrated by Flyway),
 * reset before every test. Time is controlled through {@link MutableClock}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTest.TestClockConfig.class)
public abstract class IntegrationTest {

  public static final ZoneId KL = ZoneId.of("Asia/Kuala_Lumpur");

  /** Monday 21 Dec 2026, 10:00 in Kuala Lumpur. */
  public static final Instant MONDAY_10AM = kl("2026-12-21T10:00");

  @TestConfiguration
  public static class TestClockConfig {
    @Bean
    @Primary
    MutableClock testClock() {
      return new MutableClock(MONDAY_10AM);
    }
  }

  @Autowired protected MockMvc mvc;
  @Autowired protected JdbcTemplate jdbc;
  @Autowired protected MutableClock clock;
  @Autowired protected UserService userService;
  @Autowired protected TokenService tokenService;
  @Autowired protected Clock injectedClock;

  public static Instant kl(String localDateTime) {
    return LocalDateTime.parse(localDateTime).atZone(KL).toInstant();
  }

  @BeforeEach
  void resetDatabase() {
    jdbc.execute(
        "TRUNCATE ticket_events, ticket_comments, tickets, holidays, users RESTART IDENTITY CASCADE");
    jdbc.update(
        "UPDATE workspace_settings SET name = 'Duedesk Support', time_zone = 'Asia/Kuala_Lumpur',"
            + " at_risk_percent = 25, auto_close_days = 7");
    jdbc.update(
        "UPDATE business_hours SET is_open = TRUE, open_time = '09:00', close_time = '18:00'"
            + " WHERE weekday BETWEEN 1 AND 5");
    jdbc.update(
        "UPDATE business_hours SET is_open = FALSE, open_time = NULL, close_time = NULL"
            + " WHERE weekday IN (6, 7)");
    jdbc.update(
        "UPDATE sla_policies SET first_response_minutes = v.fr, resolution_minutes = v.res,"
            + " business_hours_only = v.bh FROM (VALUES ('URGENT', 30, 240, FALSE),"
            + " ('HIGH', 60, 480, TRUE), ('NORMAL', 240, 1620, TRUE), ('LOW', 480, 2700, TRUE))"
            + " AS v(p, fr, res, bh) WHERE priority = v.p");
    clock.set(MONDAY_10AM);
  }

  protected User user(String name, Role role) {
    return userService.create(
        name.toLowerCase().replace(' ', '.') + "@example.com", name, "password123", role);
  }

  protected String bearer(User u) {
    return "Bearer " + tokenService.issue(u).value();
  }

  protected ResultActions perform(MockHttpServletRequestBuilder req, String token)
      throws Exception {
    if (token != null) {
      req.header(HttpHeaders.AUTHORIZATION, token);
    }
    return mvc.perform(req);
  }

  protected ResultActions getJson(String path, String token) throws Exception {
    return perform(get(path), token);
  }

  protected ResultActions postJson(String path, String token, String body) throws Exception {
    return perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body), token);
  }

  protected ResultActions putJson(String path, String token, String body) throws Exception {
    return perform(put(path).contentType(MediaType.APPLICATION_JSON).content(body), token);
  }

  protected ResultActions deleteJson(String path, String token) throws Exception {
    return perform(delete(path), token);
  }

  protected static <T> T read(ResultActions result, String jsonPath) throws Exception {
    return JsonPath.read(result.andReturn().getResponse().getContentAsString(), jsonPath);
  }

  /** Creates a ticket through the API and returns its id. */
  protected long createTicket(String token, String subject) throws Exception {
    return createTicket(token, subject, null, null);
  }

  protected long createTicket(String token, String subject, String priority, Long requesterId)
      throws Exception {
    String body =
        """
        {"subject": "%s", "description": "Details for %s", "priority": %s, "requesterId": %s}
        """
            .formatted(
                subject,
                subject,
                priority == null ? "null" : "\"" + priority + "\"",
                requesterId == null ? "null" : requesterId);
    Number id = read(postJson("/api/v1/tickets", token, body), "$.ticket.id");
    return id.longValue();
  }
}
