package dev.duedesk.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.duedesk.support.IntegrationTest;
import dev.duedesk.ticket.TicketService;
import dev.duedesk.user.Role;
import dev.duedesk.user.User;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TicketApiIT extends IntegrationTest {

  @Autowired TicketService ticketService;

  User mei;
  User raj;
  User aisha;
  String meiToken;
  String rajToken;
  String aishaToken;

  @BeforeEach
  void people() {
    mei = user("Mei", Role.REQUESTER);
    raj = user("Raj", Role.REQUESTER);
    aisha = user("Aisha", Role.AGENT);
    meiToken = bearer(mei);
    rajToken = bearer(raj);
    aishaToken = bearer(aisha);
  }

  @Test
  void requesterRaisesNormalTicketWithBusinessHoursDeadlines() throws Exception {
    postJson(
            "/api/v1/tickets",
            meiToken,
            """
            {"subject": "Card terminal keeps rebooting", "description": "Since this morning.",
             "priority": "URGENT"}
            """)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.ticket.id").value(1001))
        .andExpect(jsonPath("$.ticket.status").value("NEW"))
        // requesters cannot pick priority
        .andExpect(jsonPath("$.ticket.priority").value("NORMAL"))
        .andExpect(jsonPath("$.ticket.requester.name").value("Mei"))
        // NORMAL: 4 business hours to respond, 27 to resolve (Mon 10:00 -> Thu 10:00)
        .andExpect(jsonPath("$.ticket.firstResponse.dueAt").value("2026-12-21T06:00:00Z"))
        .andExpect(jsonPath("$.ticket.firstResponse.state").value("ON_TRACK"))
        .andExpect(jsonPath("$.ticket.firstResponse.remainingMinutes").value(240))
        .andExpect(jsonPath("$.ticket.resolution.dueAt").value("2026-12-24T02:00:00Z"))
        .andExpect(jsonPath("$.slaTargets.businessHours").value(true))
        .andExpect(jsonPath("$.allowedTransitions").isEmpty())
        .andExpect(jsonPath("$.events").isEmpty());
  }

  @Test
  void staffCanRaiseTicketForRequesterWithPriority() throws Exception {
    long id = createTicket(aishaToken, "Website down", "URGENT", mei.getId());
    getJson("/api/v1/tickets/" + id, aishaToken)
        .andExpect(jsonPath("$.ticket.priority").value("URGENT"))
        .andExpect(jsonPath("$.ticket.requester.name").value("Mei"))
        .andExpect(jsonPath("$.slaTargets.businessHours").value(false))
        // URGENT runs 24/7: 30 minutes to respond
        .andExpect(jsonPath("$.ticket.firstResponse.dueAt").value("2026-12-21T02:30:00Z"))
        .andExpect(jsonPath("$.events[0].type").value("CREATED"))
        .andExpect(jsonPath("$.events[0].actor.name").value("Aisha"));
    getJson("/api/v1/tickets/" + id, meiToken).andExpect(status().isOk());
  }

  @Test
  void ticketCreationValidatesInput() throws Exception {
    postJson("/api/v1/tickets", meiToken, "{\"subject\": \" \", \"description\": \"\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.subject").exists())
        .andExpect(jsonPath("$.errors.description").exists());
    postJson(
            "/api/v1/tickets",
            aishaToken,
            "{\"subject\": \"Test\", \"description\": \"x\", \"requesterId\": 999}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("invalid_requester"));
  }

  @Test
  void requestersOnlySeeTheirOwnTickets() throws Exception {
    long meis = createTicket(meiToken, "Mei's laptop");
    createTicket(rajToken, "Raj's email");
    getJson("/api/v1/tickets", meiToken)
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.items[0].subject").value("Mei's laptop"));
    getJson("/api/v1/tickets/" + meis, rajToken)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("not_found"));
    getJson("/api/v1/tickets", aishaToken).andExpect(jsonPath("$.total").value(2));
    getJson("/api/v1/tickets/424242", aishaToken).andExpect(status().isNotFound());
  }

  @Test
  void requestersCannotDoStaffActions() throws Exception {
    long id = createTicket(meiToken, "VPN");
    postJson("/api/v1/tickets/" + id + "/transitions", meiToken, "{\"status\": \"RESOLVED\"}")
        .andExpect(status().isForbidden());
    putJson(
            "/api/v1/tickets/" + id + "/assignee",
            meiToken,
            "{\"assigneeId\": " + aisha.getId() + "}")
        .andExpect(status().isForbidden());
    putJson("/api/v1/tickets/" + id + "/priority", meiToken, "{\"priority\": \"HIGH\"}")
        .andExpect(status().isForbidden());
    postJson(
            "/api/v1/tickets/" + id + "/comments",
            meiToken,
            "{\"body\": \"hi\", \"internal\": true}")
        .andExpect(status().isForbidden());
    postJson(
            "/api/v1/tickets/" + id + "/comments",
            meiToken,
            "{\"body\": \"hi\", \"status\": \"RESOLVED\"}")
        .andExpect(status().isForbidden());
  }

  @Test
  void internalNotesAndAuditTrailAreHiddenFromRequesters() throws Exception {
    long id = createTicket(meiToken, "Shared drive");
    postJson(
            "/api/v1/tickets/" + id + "/comments",
            aishaToken,
            "{\"body\": \"Probably the NAS again\", \"internal\": true}")
        .andExpect(status().isCreated());
    postJson(
            "/api/v1/tickets/" + id + "/comments",
            aishaToken,
            "{\"body\": \"Looking into it now\"}")
        .andExpect(status().isCreated());
    getJson("/api/v1/tickets/" + id, meiToken)
        .andExpect(jsonPath("$.comments", hasSize(1)))
        .andExpect(jsonPath("$.comments[0].body").value("Looking into it now"))
        .andExpect(jsonPath("$.comments[0].fromStaff").value(true))
        .andExpect(jsonPath("$.events").isEmpty());
    getJson("/api/v1/tickets/" + id, aishaToken)
        .andExpect(jsonPath("$.comments", hasSize(2)))
        .andExpect(
            jsonPath(
                "$.events[*].type",
                containsInAnyOrder("CREATED", "NOTE_ADDED", "REPLIED", "STATUS_CHANGED")));
  }

  @Test
  void firstPublicReplyMeetsFirstResponseAndOpensTicket() throws Exception {
    long id = createTicket(meiToken, "Email bouncing");
    clock.advance(Duration.ofMinutes(45));
    // An internal note does not count as a response.
    postJson(
            "/api/v1/tickets/" + id + "/comments",
            aishaToken,
            "{\"body\": \"note\", \"internal\": true}")
        .andExpect(jsonPath("$.ticket.firstResponse.achievedAt").doesNotExist())
        .andExpect(jsonPath("$.ticket.status").value("NEW"));
    postJson("/api/v1/tickets/" + id + "/comments", aishaToken, "{\"body\": \"On it!\"}")
        .andExpect(jsonPath("$.ticket.status").value("OPEN"))
        .andExpect(jsonPath("$.ticket.firstResponse.state").value("MET"))
        .andExpect(jsonPath("$.ticket.firstResponse.achievedAt").value("2026-12-21T02:45:00Z"))
        .andExpect(jsonPath("$.ticket.firstResponse.remainingMinutes").doesNotExist());
  }

  @Test
  void waitingOnCustomerPausesResolutionClockAndReplyResumesIt() throws Exception {
    long id = createTicket(aishaToken, "Server room too warm", "HIGH", mei.getId());
    // HIGH: resolve within 8 business hours -> Mon 18:00.
    clock.set(kl("2026-12-21T12:00"));
    postJson(
            "/api/v1/tickets/" + id + "/comments",
            aishaToken,
            "{\"body\": \"Can you send the thermostat reading?\", \"status\": \"PENDING\"}")
        .andExpect(jsonPath("$.ticket.status").value("PENDING"))
        .andExpect(jsonPath("$.ticket.resolution.state").value("PAUSED"))
        .andExpect(jsonPath("$.ticket.resolution.remainingMinutes").value(360));

    // Requester answers Tuesday 10:00: 7 business hours were paused.
    clock.set(kl("2026-12-22T10:00"));
    postJson("/api/v1/tickets/" + id + "/comments", meiToken, "{\"body\": \"It says 31C\"}")
        .andExpect(jsonPath("$.ticket.status").value("OPEN"))
        .andExpect(jsonPath("$.ticket.resolution.dueAt").value(kl("2026-12-22T16:00").toString()))
        .andExpect(jsonPath("$.ticket.resolution.remainingMinutes").value(360));
  }

  @Test
  void statusTransitionsFollowTheLifecycle() throws Exception {
    long id = createTicket(meiToken, "New starter account");
    postJson("/api/v1/tickets/" + id + "/transitions", aishaToken, "{\"status\": \"CLOSED\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("invalid_transition"));
    postJson("/api/v1/tickets/" + id + "/transitions", aishaToken, "{\"status\": \"RESOLVED\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.ticket.resolution.state").value("MET"))
        .andExpect(jsonPath("$.allowedTransitions", containsInAnyOrder("OPEN", "CLOSED")));
    // Requester says it is still broken -> reopened.
    postJson("/api/v1/tickets/" + id + "/comments", meiToken, "{\"body\": \"Still can't log in\"}")
        .andExpect(jsonPath("$.ticket.status").value("OPEN"))
        .andExpect(jsonPath("$.ticket.reopenedCount").value(1));
    postJson("/api/v1/tickets/" + id + "/transitions", aishaToken, "{\"status\": \"RESOLVED\"}");
    postJson("/api/v1/tickets/" + id + "/transitions", aishaToken, "{\"status\": \"CLOSED\"}")
        .andExpect(jsonPath("$.ticket.status").value("CLOSED"))
        .andExpect(jsonPath("$.closedAt").exists());
    postJson("/api/v1/tickets/" + id + "/comments", meiToken, "{\"body\": \"one more thing\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ticket_closed"));
    postJson("/api/v1/tickets/" + id + "/transitions", aishaToken, "{\"status\": \"BOGUS\"}")
        .andExpect(status().isBadRequest());
  }

  @Test
  void assignmentIsLimitedToActiveStaffAndOpensNewTickets() throws Exception {
    long id = createTicket(meiToken, "Phone line");
    putJson(
            "/api/v1/tickets/" + id + "/assignee",
            aishaToken,
            "{\"assigneeId\": " + raj.getId() + "}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("invalid_assignee"));
    putJson(
            "/api/v1/tickets/" + id + "/assignee",
            aishaToken,
            "{\"assigneeId\": " + aisha.getId() + "}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.ticket.assignee.name").value("Aisha"))
        .andExpect(jsonPath("$.ticket.status").value("OPEN"));
    putJson("/api/v1/tickets/" + id + "/assignee", aishaToken, "{\"assigneeId\": null}")
        .andExpect(jsonPath("$.ticket.assignee").doesNotExist());
  }

  @Test
  void priorityChangeRecalculatesDeadlinesFromCreation() throws Exception {
    long id = createTicket(meiToken, "Till drawer jammed");
    clock.advance(Duration.ofMinutes(10));
    putJson("/api/v1/tickets/" + id + "/priority", aishaToken, "{\"priority\": \"URGENT\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.ticket.priority").value("URGENT"))
        .andExpect(jsonPath("$.ticket.firstResponse.dueAt").value("2026-12-21T02:30:00Z"))
        .andExpect(jsonPath("$.ticket.resolution.dueAt").value("2026-12-21T06:00:00Z"))
        .andExpect(jsonPath("$.slaTargets.firstResponseMinutes").value(30));
  }

  @Test
  void queueFiltersBySlaAssigneeStatusAndSearch() throws Exception {
    long urgent = createTicket(aishaToken, "Payment page error", "URGENT", mei.getId());
    long normal = createTicket(meiToken, "Update office hours on website");
    putJson(
        "/api/v1/tickets/" + normal + "/assignee",
        aishaToken,
        "{\"assigneeId\": " + aisha.getId() + "}");

    // 25 minutes in: urgent first response (30m) is at risk (warn at 22.5m), not yet overdue.
    clock.advance(Duration.ofMinutes(25));
    getJson("/api/v1/tickets?sla=at_risk", aishaToken)
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.items[0].id").value(urgent))
        .andExpect(jsonPath("$.items[0].firstResponse.state").value("AT_RISK"));
    getJson("/api/v1/tickets?sla=overdue", aishaToken).andExpect(jsonPath("$.total").value(0));

    clock.advance(Duration.ofMinutes(10));
    getJson("/api/v1/tickets?sla=overdue", aishaToken)
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.items[0].firstResponse.state").value("OVERDUE"))
        .andExpect(jsonPath("$.items[0].firstResponse.remainingMinutes").value(-5));

    getJson("/api/v1/tickets?assignee=me", aishaToken)
        .andExpect(jsonPath("$.items[*].id", containsInAnyOrder((int) normal)));
    getJson("/api/v1/tickets?assignee=unassigned", aishaToken)
        .andExpect(jsonPath("$.items[*].id", containsInAnyOrder((int) urgent)));
    getJson("/api/v1/tickets?status=OPEN", aishaToken).andExpect(jsonPath("$.total").value(1));
    getJson("/api/v1/tickets?status=NEW,OPEN&priority=URGENT", aishaToken)
        .andExpect(jsonPath("$.total").value(1));
    getJson("/api/v1/tickets?q=payment", aishaToken)
        .andExpect(jsonPath("$.items[0].id").value(urgent));
    perform(get("/api/v1/tickets").param("q", "#" + normal), aishaToken)
        .andExpect(jsonPath("$.items[0].id").value(normal));
    // default sort is by resolution due date: the urgent ticket breaches first
    getJson("/api/v1/tickets", aishaToken).andExpect(jsonPath("$.items[0].id").value(urgent));
    getJson("/api/v1/tickets?sort=newest", aishaToken)
        .andExpect(jsonPath("$.items[0].id").value(normal));
    getJson("/api/v1/tickets?size=1&page=1", aishaToken)
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.totalPages").value(2));
    getJson("/api/v1/tickets?size=5000", aishaToken).andExpect(jsonPath("$.size").value(100));
  }

  @Test
  void queueRejectsUnknownFilterValues() throws Exception {
    getJson("/api/v1/tickets?sort=random", aishaToken)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("invalid_parameter"));
    getJson("/api/v1/tickets?sla=late", aishaToken).andExpect(status().isBadRequest());
    getJson("/api/v1/tickets?assignee=someone", aishaToken).andExpect(status().isBadRequest());
    getJson("/api/v1/tickets?status=LOST", aishaToken)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("invalid_parameter"));
  }

  @Test
  void resolvedTicketsAutoCloseAfterConfiguredDays() throws Exception {
    long id = createTicket(meiToken, "Password reset");
    postJson("/api/v1/tickets/" + id + "/transitions", aishaToken, "{\"status\": \"RESOLVED\"}");
    clock.advance(Duration.ofDays(6));
    assertThat(ticketService.autoCloseResolved()).isZero();
    clock.advance(Duration.ofDays(1));
    assertThat(ticketService.autoCloseResolved()).isEqualTo(1);
    getJson("/api/v1/tickets/" + id, aishaToken)
        .andExpect(jsonPath("$.ticket.status").value("CLOSED"))
        .andExpect(jsonPath("$.events[-1].type").value("STATUS_CHANGED"))
        .andExpect(jsonPath("$.events[-1].to").value("CLOSED"))
        .andExpect(jsonPath("$.events[-1].actor").doesNotExist());
  }

  @Test
  void databaseRejectsInconsistentClockState() {
    org.assertj.core.api.Assertions.assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO tickets (subject, description, status, priority, requester_id,"
                        + " created_at, updated_at, sla_first_response_minutes,"
                        + " sla_resolution_minutes, sla_business_hours, first_response_due_at,"
                        + " first_response_warn_at, resolution_due_at, resolution_warn_at,"
                        + " sla_paused_since) VALUES ('x', 'y', 'NEW', 'LOW', ?, now(), now(), 1,"
                        + " 1, true, now(), now(), now(), now(), now())",
                    mei.getId()))
        .hasMessageContaining("tickets_clock_matches_status");
  }
}
