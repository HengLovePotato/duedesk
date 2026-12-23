package dev.duedesk.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.duedesk.support.IntegrationTest;
import dev.duedesk.user.Role;
import dev.duedesk.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SettingsApiIT extends IntegrationTest {

  String admin;
  String agent;
  String requester;

  @BeforeEach
  void people() {
    admin = bearer(user("Admin", Role.ADMIN));
    agent = bearer(user("Aisha", Role.AGENT));
    User mei = user("Mei", Role.REQUESTER);
    requester = bearer(mei);
  }

  @Test
  void staffCanReadSettingsButOnlyAdminsChangeThem() throws Exception {
    getJson("/api/v1/settings", agent)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.workspace.timeZone").value("Asia/Kuala_Lumpur"))
        .andExpect(jsonPath("$.businessHours", hasSize(7)))
        .andExpect(jsonPath("$.businessHours[0].openTime").value("09:00:00"))
        .andExpect(jsonPath("$.slaPolicies[0].priority").value("URGENT"));
    getJson("/api/v1/settings", requester).andExpect(status().isForbidden());
    putJson(
            "/api/v1/settings/sla-policies/HIGH",
            agent,
            "{\"firstResponseMinutes\": 15, \"resolutionMinutes\": 60, \"businessHoursOnly\": true}")
        .andExpect(status().isForbidden());
  }

  @Test
  void slaPolicyChangesApplyToNewTickets() throws Exception {
    putJson(
            "/api/v1/settings/sla-policies/NORMAL",
            admin,
            "{\"firstResponseMinutes\": 60, \"resolutionMinutes\": 120, \"businessHoursOnly\": true}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.resolutionMinutes").value(120));
    long id = createTicket(requester, "After policy change");
    getJson("/api/v1/tickets/" + id, agent)
        .andExpect(jsonPath("$.ticket.resolution.dueAt").value(kl("2026-12-21T12:00").toString()));
    putJson(
            "/api/v1/settings/sla-policies/NORMAL",
            admin,
            "{\"firstResponseMinutes\": 60, \"resolutionMinutes\": 30, \"businessHoursOnly\": true}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("invalid_targets"));
    putJson(
            "/api/v1/settings/sla-policies/NORMAL",
            admin,
            "{\"firstResponseMinutes\": 0, \"resolutionMinutes\": 30, \"businessHoursOnly\": true}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.firstResponseMinutes").exists());
  }

  @Test
  void holidaysPushDeadlinesOut() throws Exception {
    var created =
        postJson(
                "/api/v1/settings/holidays",
                admin,
                "{\"day\": \"2026-12-22\", \"name\": \"Staff day\"}")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Staff day"));
    postJson("/api/v1/settings/holidays", admin, "{\"day\": \"2026-12-22\", \"name\": \"Again\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("holiday_exists"));
    // NORMAL resolution: 27 business hours. Mon 8h, Tue holiday, Wed 9h, Thu 9h, Fri 1h -> Fri
    // 10:00.
    long id = createTicket(requester, "Over the holiday");
    getJson("/api/v1/tickets/" + id, agent)
        .andExpect(jsonPath("$.ticket.resolution.dueAt").value(kl("2026-12-25T10:00").toString()));
    Number holidayId = read(created, "$.id");
    deleteJson("/api/v1/settings/holidays/" + holidayId, admin).andExpect(status().isNoContent());
    deleteJson("/api/v1/settings/holidays/" + holidayId, admin).andExpect(status().isNotFound());
  }

  @Test
  void businessHoursMustLeaveAtLeastOneOpenDay() throws Exception {
    String allClosed =
        """
        {"days": [
          {"weekday": 1, "open": false}, {"weekday": 2, "open": false},
          {"weekday": 3, "open": false}, {"weekday": 4, "open": false},
          {"weekday": 5, "open": false}, {"weekday": 6, "open": false},
          {"weekday": 7, "open": false}]}
        """;
    putJson("/api/v1/settings/business-hours", admin, allClosed)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("no_business_hours"));
    String saturdayMornings =
        """
        {"days": [
          {"weekday": 1, "open": true, "openTime": "08:00", "closeTime": "17:00"},
          {"weekday": 2, "open": true, "openTime": "08:00", "closeTime": "17:00"},
          {"weekday": 3, "open": true, "openTime": "08:00", "closeTime": "17:00"},
          {"weekday": 4, "open": true, "openTime": "08:00", "closeTime": "17:00"},
          {"weekday": 5, "open": true, "openTime": "08:00", "closeTime": "17:00"},
          {"weekday": 6, "open": true, "openTime": "09:00", "closeTime": "13:00"},
          {"weekday": 7, "open": false}]}
        """;
    putJson("/api/v1/settings/business-hours", admin, saturdayMornings)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[5].open").value(true))
        .andExpect(jsonPath("$[5].closeTime").value("13:00:00"));
    String badTimes =
        saturdayMornings.replace("\"closeTime\": \"13:00\"", "\"closeTime\": \"08:00\"");
    putJson("/api/v1/settings/business-hours", admin, badTimes)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("invalid_hours"));
  }

  @Test
  void workspaceSettingsValidateTimeZone() throws Exception {
    putJson(
            "/api/v1/settings/workspace",
            admin,
            "{\"name\": \"Kopi Corner IT\", \"timeZone\": \"Mars/Olympus\", \"atRiskPercent\": 20, \"autoCloseDays\": 5}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("invalid_time_zone"));
    putJson(
            "/api/v1/settings/workspace",
            admin,
            "{\"name\": \"Kopi Corner IT\", \"timeZone\": \"Europe/London\", \"atRiskPercent\": 20, \"autoCloseDays\": 5}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.timeZone").value("Europe/London"));
    // Monday 10:00 KL is 02:00 London: 4 business hours from 09:00 London = 13:00 London.
    long id = createTicket(requester, "London hours");
    getJson("/api/v1/tickets/" + id, agent)
        .andExpect(jsonPath("$.ticket.firstResponse.dueAt").value("2026-12-21T13:00:00Z"));
  }
}
