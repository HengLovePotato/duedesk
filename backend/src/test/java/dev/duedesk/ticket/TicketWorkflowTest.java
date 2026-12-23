package dev.duedesk.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.duedesk.calendar.BusinessHoursCalendar;
import dev.duedesk.calendar.SlaCalendar;
import dev.duedesk.common.ApiException;
import dev.duedesk.sla.Priority;
import dev.duedesk.sla.SlaTarget;
import dev.duedesk.ticket.TicketWorkflow.Context;
import dev.duedesk.ticket.TicketWorkflow.InvalidTransitionException;
import dev.duedesk.user.Role;
import dev.duedesk.user.User;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

class TicketWorkflowTest {

  static final ZoneId KL = ZoneId.of("Asia/Kuala_Lumpur");
  static final SlaTarget HIGH = SlaTarget.ofMinutes(60, 480, true);
  static final SlaTarget URGENT = SlaTarget.ofMinutes(30, 240, false);

  SlaCalendar office;
  User requester;
  User agent;
  Ticket ticket;

  static Instant kl(String t) {
    return LocalDateTime.parse(t).atZone(KL).toInstant();
  }

  static User user(long id, String name, Role role) {
    User u = new User(name.toLowerCase() + "@example.com", name, "x", role, Instant.EPOCH);
    ReflectionTestUtils.setField(u, "id", id);
    return u;
  }

  Context at(String time) {
    return new Context(office, 25, kl(time));
  }

  @BeforeEach
  void setUp() {
    Map<DayOfWeek, BusinessHoursCalendar.Window> hours = new EnumMap<>(DayOfWeek.class);
    for (DayOfWeek d : DayOfWeek.values()) {
      if (d.getValue() <= 5) {
        hours.put(d, new BusinessHoursCalendar.Window(LocalTime.of(9, 0), LocalTime.of(18, 0)));
      }
    }
    office = new BusinessHoursCalendar(KL, hours, Set.of());
    requester = user(1, "Mei", Role.REQUESTER);
    agent = user(2, "Aisha", Role.AGENT);
    ticket = new Ticket("Printer offline", "The front desk printer shows offline.", requester);
    // Monday 10:00, HIGH: respond by 11:00 (warn 10:45), resolve by 18:00 (warn 16:00).
    TicketWorkflow.open(ticket, Priority.HIGH, HIGH, at("2026-12-21T10:00"));
  }

  @Test
  void openSnapshotsTargetsAndComputesDeadlines() {
    assertThat(ticket.getStatus()).isEqualTo(TicketStatus.NEW);
    assertThat(ticket.getSlaFirstResponseMinutes()).isEqualTo(60);
    assertThat(ticket.getSlaResolutionMinutes()).isEqualTo(480);
    assertThat(ticket.isSlaBusinessHours()).isTrue();
    assertThat(ticket.getFirstResponseWarnAt()).isEqualTo(kl("2026-12-21T10:45"));
    assertThat(ticket.getFirstResponseDueAt()).isEqualTo(kl("2026-12-21T11:00"));
    assertThat(ticket.getResolutionWarnAt()).isEqualTo(kl("2026-12-21T16:00"));
    assertThat(ticket.getResolutionDueAt()).isEqualTo(kl("2026-12-21T18:00"));
    assertThat(ticket.getSlaPausedSince()).isNull();
  }

  @Test
  void pendingPausesAndReopeningExtendsDueByWorkingTimePaused() {
    TicketWorkflow.transition(ticket, TicketStatus.PENDING, at("2026-12-21T12:00"));
    assertThat(ticket.getSlaPausedSince()).isEqualTo(kl("2026-12-21T12:00"));

    // Customer replies next morning at 10:00: paused 6h (12:00-18:00) + 1h (09:00-10:00) = 7h.
    var changes = TicketWorkflow.requesterReplied(ticket, at("2026-12-22T10:00"));

    assertThat(changes)
        .containsExactly(new TicketWorkflow.Change(EventType.STATUS_CHANGED, "PENDING", "OPEN"));
    assertThat(ticket.getStatus()).isEqualTo(TicketStatus.OPEN);
    assertThat(ticket.getSlaPausedSince()).isNull();
    assertThat(ticket.pausedDuration()).isEqualTo(Duration.ofHours(7));
    // 8h target + 7h paused from Mon 10:00 = Tue 16:00.
    assertThat(ticket.getResolutionDueAt()).isEqualTo(kl("2026-12-22T16:00"));
    assertThat(ticket.getResolutionWarnAt()).isEqualTo(kl("2026-12-22T14:00"));
    // First-response deadline is unaffected by pauses.
    assertThat(ticket.getFirstResponseDueAt()).isEqualTo(kl("2026-12-21T11:00"));
  }

  @Test
  void pauseOutsideBusinessHoursBanksNothing() {
    TicketWorkflow.transition(ticket, TicketStatus.PENDING, at("2026-12-21T18:30"));
    TicketWorkflow.transition(ticket, TicketStatus.OPEN, at("2026-12-22T08:30"));
    assertThat(ticket.pausedDuration()).isZero();
    assertThat(ticket.getResolutionDueAt()).isEqualTo(kl("2026-12-21T18:00"));
  }

  @Test
  void resolvingStopsClockAndCountsAsFirstResponse() {
    TicketWorkflow.transition(ticket, TicketStatus.RESOLVED, at("2026-12-21T11:30"));
    assertThat(ticket.getResolvedAt()).isEqualTo(kl("2026-12-21T11:30"));
    assertThat(ticket.getFirstRespondedAt()).isEqualTo(kl("2026-12-21T11:30"));
    assertThat(ticket.getSlaPausedSince()).isEqualTo(kl("2026-12-21T11:30"));
  }

  @Test
  void reopeningResolvedTicketClearsResolutionAndCountsReopen() {
    TicketWorkflow.transition(ticket, TicketStatus.RESOLVED, at("2026-12-21T11:00"));
    TicketWorkflow.requesterReplied(ticket, at("2026-12-21T13:00"));
    assertThat(ticket.getStatus()).isEqualTo(TicketStatus.OPEN);
    assertThat(ticket.getResolvedAt()).isNull();
    assertThat(ticket.getReopenedCount()).isEqualTo(1);
    assertThat(ticket.getResolutionDueAt()).isEqualTo(kl("2026-12-22T11:00"));
  }

  @Test
  void closeOnlyFromResolvedAndThenTerminal() {
    assertThatThrownBy(
            () -> TicketWorkflow.transition(ticket, TicketStatus.CLOSED, at("2026-12-21T11:00")))
        .isInstanceOf(InvalidTransitionException.class);
    TicketWorkflow.transition(ticket, TicketStatus.RESOLVED, at("2026-12-21T11:00"));
    TicketWorkflow.transition(ticket, TicketStatus.CLOSED, at("2026-12-28T11:00"));
    assertThat(ticket.getClosedAt()).isEqualTo(kl("2026-12-28T11:00"));
    for (TicketStatus s : TicketStatus.values()) {
      assertThatThrownBy(() -> TicketWorkflow.transition(ticket, s, at("2026-12-28T12:00")))
          .isInstanceOf(InvalidTransitionException.class);
    }
    assertThatThrownBy(() -> TicketWorkflow.requesterReplied(ticket, at("2026-12-28T12:00")))
        .isInstanceOf(ApiException.class)
        .hasMessageContaining("closed");
  }

  @ParameterizedTest
  @EnumSource(TicketStatus.class)
  void sameStatusTransitionIsRejected(TicketStatus status) {
    assertThat(status.canTransitionTo(status)).isFalse();
  }

  @Test
  void transitionTableMatchesLifecycle() {
    assertThat(TicketStatus.NEW.next())
        .containsExactlyInAnyOrder(TicketStatus.OPEN, TicketStatus.PENDING, TicketStatus.RESOLVED);
    assertThat(TicketStatus.OPEN.next())
        .containsExactlyInAnyOrder(TicketStatus.PENDING, TicketStatus.RESOLVED);
    assertThat(TicketStatus.PENDING.next())
        .containsExactlyInAnyOrder(TicketStatus.OPEN, TicketStatus.RESOLVED);
    assertThat(TicketStatus.RESOLVED.next())
        .containsExactlyInAnyOrder(TicketStatus.OPEN, TicketStatus.CLOSED);
    assertThat(TicketStatus.CLOSED.next()).isEmpty();
  }

  @Test
  void firstStaffReplyIsRecordedOnce() {
    assertThat(TicketWorkflow.recordStaffReply(ticket, kl("2026-12-21T10:20"))).isTrue();
    assertThat(TicketWorkflow.recordStaffReply(ticket, kl("2026-12-21T10:40"))).isFalse();
    assertThat(ticket.getFirstRespondedAt()).isEqualTo(kl("2026-12-21T10:20"));
  }

  @Test
  void assigningNewTicketOpensIt() {
    var changes = TicketWorkflow.assign(ticket, agent, at("2026-12-21T10:05"));
    assertThat(changes)
        .extracting(TicketWorkflow.Change::type)
        .containsExactly(EventType.ASSIGNED, EventType.STATUS_CHANGED);
    assertThat(ticket.getAssignee()).isSameAs(agent);
    assertThat(ticket.getStatus()).isEqualTo(TicketStatus.OPEN);
    // Re-assigning to the same person is a no-op; unassigning keeps status.
    assertThat(TicketWorkflow.assign(ticket, agent, at("2026-12-21T10:06"))).isEmpty();
    TicketWorkflow.assign(ticket, null, at("2026-12-21T10:07"));
    assertThat(ticket.getAssignee()).isNull();
    assertThat(ticket.getStatus()).isEqualTo(TicketStatus.OPEN);
  }

  @Test
  void escalatingToUrgentSwitchesToContinuousClockFromCreation() {
    var ctx = new Context(SlaCalendar.continuous(), 25, kl("2026-12-21T10:10"));
    var changes = TicketWorkflow.changePriority(ticket, Priority.URGENT, URGENT, ctx);
    assertThat(changes)
        .containsExactly(new TicketWorkflow.Change(EventType.PRIORITY_CHANGED, "HIGH", "URGENT"));
    assertThat(ticket.isSlaBusinessHours()).isFalse();
    assertThat(ticket.getFirstResponseDueAt()).isEqualTo(kl("2026-12-21T10:30"));
    assertThat(ticket.getResolutionDueAt()).isEqualTo(kl("2026-12-21T14:00"));
    assertThat(TicketWorkflow.changePriority(ticket, Priority.URGENT, URGENT, ctx)).isEmpty();
  }

  @Test
  void requesterReplyOnOpenTicketKeepsStatus() {
    TicketWorkflow.transition(ticket, TicketStatus.OPEN, at("2026-12-21T10:01"));
    assertThat(TicketWorkflow.requesterReplied(ticket, at("2026-12-21T10:02"))).isEmpty();
    assertThat(ticket.getStatus()).isEqualTo(TicketStatus.OPEN);
  }
}
