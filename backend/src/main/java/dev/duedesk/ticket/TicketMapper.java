package dev.duedesk.ticket;

import dev.duedesk.calendar.CalendarService;
import dev.duedesk.calendar.SlaCalendar;
import dev.duedesk.sla.SlaEngine;
import dev.duedesk.sla.SlaState;
import dev.duedesk.ticket.TicketDtos.CommentView;
import dev.duedesk.ticket.TicketDtos.EventView;
import dev.duedesk.ticket.TicketDtos.SlaTimer;
import dev.duedesk.ticket.TicketDtos.TicketSummary;
import dev.duedesk.user.UserDtos.UserRef;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/** Turns tickets into API views, evaluating SLA timers against the current time. */
@Component
public class TicketMapper {

  private final CalendarService calendarService;

  public TicketMapper(CalendarService calendarService) {
    this.calendarService = calendarService;
  }

  /** Calendars resolved once per request so mapping a page costs one settings lookup. */
  public final class Session {
    private final Instant now;
    private SlaCalendar business;

    Session(Instant now) {
      this.now = now;
    }

    private SlaCalendar calendarFor(Ticket t) {
      if (!t.isSlaBusinessHours()) {
        return SlaCalendar.continuous();
      }
      if (business == null) {
        business = calendarService.businessHours();
      }
      return business;
    }

    public TicketSummary summary(Ticket t) {
      SlaCalendar cal = calendarFor(t);
      SlaTimer firstResponse =
          timer(
              t.getFirstResponseDueAt(),
              t.getFirstResponseWarnAt(),
              t.getFirstRespondedAt(),
              null,
              cal);
      SlaTimer resolution =
          timer(
              t.getResolutionDueAt(),
              t.getResolutionWarnAt(),
              t.getResolvedAt(),
              t.getStatus().clockRunning() ? null : t.getSlaPausedSince(),
              cal);
      return new TicketSummary(
          t.getId(),
          t.getSubject(),
          t.getStatus(),
          t.getPriority(),
          UserRef.of(t.getRequester()),
          UserRef.of(t.getAssignee()),
          t.getCreatedAt(),
          t.getUpdatedAt(),
          firstResponse,
          resolution,
          t.getReopenedCount());
    }

    public List<TicketSummary> summaries(List<Ticket> tickets) {
      return tickets.stream().map(this::summary).toList();
    }

    private SlaTimer timer(
        Instant due, Instant warn, Instant achieved, Instant pausedSince, SlaCalendar cal) {
      SlaState state = SlaEngine.evaluate(due, warn, achieved, pausedSince != null, now);
      Long remaining = null;
      if (achieved == null) {
        Instant from = pausedSince != null ? pausedSince : now;
        remaining =
            from.isBefore(due)
                ? cal.between(from, due).toMinutes()
                : -cal.between(due, from).toMinutes();
      }
      return new SlaTimer(due, warn, achieved, state, remaining);
    }
  }

  public Session session(Instant now) {
    return new Session(now);
  }

  public static CommentView comment(TicketComment c) {
    return new CommentView(
        c.getId(),
        UserRef.of(c.getAuthor()),
        c.getAuthor().isStaff(),
        c.getBody(),
        c.isInternal(),
        c.getCreatedAt());
  }

  public static EventView event(TicketEvent e) {
    return new EventView(
        e.getId(),
        e.getType(),
        UserRef.of(e.getActor()),
        e.getFromValue(),
        e.getToValue(),
        e.getCreatedAt());
  }
}
