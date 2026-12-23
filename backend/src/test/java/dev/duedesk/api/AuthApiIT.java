package dev.duedesk.api;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.duedesk.support.IntegrationTest;
import dev.duedesk.user.Role;
import dev.duedesk.user.User;
import org.junit.jupiter.api.Test;

class AuthApiIT extends IntegrationTest {

  @Test
  void registerCreatesRequesterAndReturnsToken() throws Exception {
    var result =
        postJson(
                "/api/v1/auth/register",
                null,
                """
                {"name": "Mei Lin", "email": "Mei@Example.com", "password": "password123"}
                """)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.role").value("REQUESTER"))
            .andExpect(jsonPath("$.user.email").value("mei@example.com"))
            .andExpect(jsonPath("$.token").isString());
    String token = read(result, "$.token");
    getJson("/api/v1/auth/me", "Bearer " + token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Mei Lin"));
  }

  @Test
  void duplicateEmailIsRejectedCaseInsensitively() throws Exception {
    user("Mei", Role.REQUESTER);
    postJson(
            "/api/v1/auth/register",
            null,
            """
            {"name": "Other", "email": "MEI@example.com", "password": "password123"}
            """)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("email_taken"));
  }

  @Test
  void registerValidatesInput() throws Exception {
    postJson(
            "/api/v1/auth/register",
            null,
            """
            {"name": "", "email": "not-an-email", "password": "short"}
            """)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("validation_failed"))
        .andExpect(jsonPath("$.errors.name").exists())
        .andExpect(jsonPath("$.errors.email").exists())
        .andExpect(jsonPath("$.errors.password").value("must be 8 to 72 characters"));
  }

  @Test
  void malformedJsonIsABadRequest() throws Exception {
    postJson("/api/v1/auth/login", null, "{not json")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("bad_request"));
  }

  @Test
  void loginSucceedsAndFailsWithTheSameMessage() throws Exception {
    user("Aisha", Role.AGENT);
    postJson(
            "/api/v1/auth/login",
            null,
            """
            {"email": "aisha@example.com", "password": "password123"}
            """)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.user.role").value("AGENT"));
    postJson(
            "/api/v1/auth/login",
            null,
            """
            {"email": "aisha@example.com", "password": "wrong-password"}
            """)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("Email or password is incorrect."));
    postJson(
            "/api/v1/auth/login",
            null,
            """
            {"email": "nobody@example.com", "password": "password123"}
            """)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("Email or password is incorrect."));
  }

  @Test
  void protectedEndpointsNeedAValidToken() throws Exception {
    getJson("/api/v1/auth/me", null)
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("Content-Type", startsWith("application/problem+json")))
        .andExpect(jsonPath("$.code").value("unauthorized"));
    getJson("/api/v1/tickets", "Bearer not.a.jwt").andExpect(status().isUnauthorized());
  }

  @Test
  void expiredTokensAreRejected() throws Exception {
    User u = user("Mei", Role.REQUESTER);
    String token = bearer(u);
    clock.advance(java.time.Duration.ofDays(31));
    getJson("/api/v1/auth/me", token).andExpect(status().isUnauthorized());
  }

  @Test
  void deactivatedUsersLoseAccessImmediately() throws Exception {
    User admin = user("Admin", Role.ADMIN);
    User agent = user("Ben", Role.AGENT);
    String agentToken = bearer(agent);
    getJson("/api/v1/auth/me", agentToken).andExpect(status().isOk());
    perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                    "/api/v1/users/" + agent.getId())
                .contentType("application/json")
                .content("{\"active\": false}"),
            bearer(admin))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.active").value(false));
    getJson("/api/v1/auth/me", agentToken).andExpect(status().isUnauthorized());
    postJson(
            "/api/v1/auth/login",
            null,
            """
            {"email": "ben@example.com", "password": "password123"}
            """)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("Your account has been deactivated."));
  }

  @Test
  void healthAndApiDocsArePublic() throws Exception {
    getJson("/actuator/health", null).andExpect(status().isOk());
    getJson("/api/openapi.json", null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.info.title").value("Duedesk API"))
        .andExpect(jsonPath("$.paths['/api/v1/tickets']").exists());
  }
}
