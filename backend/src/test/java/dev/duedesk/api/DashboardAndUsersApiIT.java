package dev.duedesk.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.duedesk.support.IntegrationTest;
import dev.duedesk.user.Role;
import dev.duedesk.user.User;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DashboardAndUsersApiIT extends IntegrationTest {

  User adminUser;
  User aishaUser;
  User mei;
  String admin;
  String aisha;
  String requester;

  @BeforeEach
  void people() {
    adminUser = user("Admin", Role.ADMIN);
    aishaUser = user("Aisha", Role.AGENT);
    mei = user("Mei", Role.REQUESTER);
    admin = bearer(adminUser);
    aisha = bearer(aishaUser);
    requester = bearer(mei);
  }

  @Test
  void dashboardSummarisesQueueHealthAndCompliance() throws Exception {
    long urgent = createTicket(aisha, "POS offline", "URGENT", mei.getId());
    long quick = createTicket(requester, "Add printer");
    long slow = createTicket(requester, "New mailbox");
    putJson(
        "/api/v1/tickets/" + quick + "/assignee",
        aisha,
        "{\"assigneeId\": " + aishaUser.getId() + "}");

    clock.advance(Duration.ofMinutes(20));
    postJson(
        "/api/v1/tickets/" + quick + "/comments",
        aisha,
        "{\"body\": \"Done\", \"status\": \"RESOLVED\"}");
    // 5 business hours later the NORMAL ticket missed first response (4h); URGENT missed both.
    clock.advance(Duration.ofHours(5));
    postJson("/api/v1/tickets/" + urgent + "/transitions", aisha, "{\"status\": \"RESOLVED\"}");

    getJson("/api/v1/dashboard", aisha)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.byStatus.NEW").value(1))
        .andExpect(jsonPath("$.byStatus.RESOLVED").value(2))
        .andExpect(jsonPath("$.unassigned").value(1))
        .andExpect(jsonPath("$.mine").value(0))
        .andExpect(jsonPath("$.overdue").value(1))
        .andExpect(jsonPath("$.compliance.windowDays").value(30))
        .andExpect(jsonPath("$.compliance.firstResponse.total").value(2))
        .andExpect(jsonPath("$.compliance.firstResponse.met").value(1))
        .andExpect(jsonPath("$.compliance.firstResponse.percent").value(50.0))
        .andExpect(jsonPath("$.compliance.resolution.met").value(1))
        .andExpect(jsonPath("$.nextBreaches", hasSize(1)))
        .andExpect(jsonPath("$.nextBreaches[0].id").value(slow));
    getJson("/api/v1/dashboard", requester).andExpect(status().isForbidden());
  }

  @Test
  void dashboardWorkloadCountsOpenTicketsPerAgent() throws Exception {
    long a = createTicket(requester, "One");
    long b = createTicket(requester, "Two");
    putJson(
        "/api/v1/tickets/" + a + "/assignee", aisha, "{\"assigneeId\": " + aishaUser.getId() + "}");
    putJson(
        "/api/v1/tickets/" + b + "/assignee", aisha, "{\"assigneeId\": " + aishaUser.getId() + "}");
    getJson("/api/v1/dashboard", admin)
        .andExpect(jsonPath("$.workload[0].agent.name").value("Aisha"))
        .andExpect(jsonPath("$.workload[0].open").value(2))
        .andExpect(jsonPath("$.workload[0].overdue").value(0))
        .andExpect(jsonPath("$.compliance.firstResponse.percent").doesNotExist());
  }

  @Test
  void adminsManageTheTeam() throws Exception {
    postJson(
            "/api/v1/users",
            admin,
            """
            {"email": "ben@example.com", "name": "Ben", "password": "password123", "role": "AGENT"}
            """)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.role").value("AGENT"));
    postJson(
            "/api/v1/users",
            aisha,
            """
            {"email": "eve@example.com", "name": "Eve", "password": "password123", "role": "ADMIN"}
            """)
        .andExpect(status().isForbidden());
    getJson("/api/v1/users", aisha)
        .andExpect(jsonPath("$", hasSize(3)))
        .andExpect(
            jsonPath(
                "$[*].role",
                org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.not("REQUESTER"))));
    getJson("/api/v1/users?staffOnly=false", admin).andExpect(jsonPath("$", hasSize(4)));
    getJson("/api/v1/users", requester).andExpect(status().isForbidden());
  }

  @Test
  void adminsCannotLockThemselvesOut() throws Exception {
    perform(
            patch("/api/v1/users/" + adminUser.getId())
                .contentType("application/json")
                .content("{\"role\": \"AGENT\"}"),
            admin)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("cannot_demote_self"));
    perform(
            patch("/api/v1/users/" + adminUser.getId())
                .contentType("application/json")
                .content("{\"active\": false}"),
            admin)
        .andExpect(status().isConflict());
    perform(
            patch("/api/v1/users/" + aishaUser.getId())
                .contentType("application/json")
                .content("{\"role\": \"ADMIN\", \"name\": \"Aisha R.\"}"),
            admin)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("ADMIN"))
        .andExpect(jsonPath("$.name").value("Aisha R."));
    perform(patch("/api/v1/users/9999").contentType("application/json").content("{}"), admin)
        .andExpect(status().isNotFound());
  }
}
