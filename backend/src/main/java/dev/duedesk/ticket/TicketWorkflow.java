package dev.duedesk.ticket;

import dev.duedesk.calendar.SlaCalendar;
import dev.duedesk.common.ApiException;
import dev.duedesk.sla.Priority;
import dev.duedesk.sla.SlaEngine;
import dev.duedesk.sla.SlaTarget;
import dev.duedesk.user.User;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The ticket state machine and its SLA side effects, with no framework dependencies.
 *
 * <p>Rules:
 *
 * <ul>
 *   <li>The resolution clock runs only in NEW and OPEN; time spent in PENDING or RESOLVED is banked
 *       as paused time and pushes the due date out by exactly that much working time.
 *   <li>The first-response clock never pauses; it is achieved by the first public staff reply, or
 *       by resolving the ticket.
 *   <li>Requester replies wake PENDING and RESOLVED tickets back to OPEN.
 *   <li>Assigning a NEW ticket opens it.
 * </ul>
 */
public final class TicketWorkflow {

  private TicketWorkflow() {}

  /** A change worth recording in the audit trail. */
  public record Change(EventType type, String from, String to) {}

  /** What the workflow needs to know about time. */
  public record Context(SlaCalendar calendar, int atRiskPercent, Instant now) {
    public Context {
      Objects.requireNonNull(calendar);
      Objects.requireNonNull(now);
    }
  }

  /** Thrown when a requested status change is not allowed from the current status. */
  public static final class InvalidTransitionException extends ApiException {
    public InvalidTransitionException(TicketStatus from, TicketStatus to) {
      super(
          org.springframework.http.HttpStatus.CONFLICT,
          "invalid_transition",
          from == to
              ? "The ticket is already " + from + "."
              : "A " + from + " ticket cannot be moved to " + to + ".");
    }
  }

  /** Initialises a brand-new ticket: status NEW, SLA snapshot and deadlines. */
  public static void open(Ticket t, Priority priority, SlaTarget target, Context ctx) {
    t.setStatus(TicketStatus.NEW);
    t.setPriority(priority);
    t.setCreatedAt(ctx.now());
    t.setUpdatedAt(ctx.now());
    applyTarget(t, target);
    recomputeDeadlines(t, ctx);
  }

  /** Moves a ticket to {@code to}, pausing or resuming the resolution clock as needed. */
  public static List<Change> transition(Ticket t, TicketStatus to, Context ctx) {
    TicketStatus from = t.getStatus();
    if (!from.canTransitionTo(to)) {
      throw new InvalidTransitionException(from, to);
    }
    Instant now = ctx.now();
    if (from.clockRunning() && !to.clockRunning()) {
      t.setSlaPausedSince(now);
    } else if (!from.clockRunning() && to.clockRunning()) {
      resumeClock(t, ctx);
    }
    if (to == TicketStatus.RESOLVED) {
      t.setResolvedAt(now);
      if (t.getFirstRespondedAt() == null) {
        t.setFirstRespondedAt(now);
      }
    }
    if (from == TicketStatus.RESOLVED && to == TicketStatus.OPEN) {
      t.setResolvedAt(null);
      t.incrementReopened();
    }
    if (to == TicketStatus.CLOSED) {
      t.setClosedAt(now);
    }
    t.setStatus(to);
    t.setUpdatedAt(now);
    return List.of(new Change(EventType.STATUS_CHANGED, from.name(), to.name()));
  }

  /** Marks the first public staff reply. Returns true if this reply achieved the target. */
  public static boolean recordStaffReply(Ticket t, Instant now) {
    t.setUpdatedAt(now);
    if (t.getFirstRespondedAt() == null) {
      t.setFirstRespondedAt(now);
      return true;
    }
    return false;
  }

  /** A requester replied: waiting tickets wake up. Closed tickets cannot be replied to. */
  public static List<Change> requesterReplied(Ticket t, Context ctx) {
    ensureNotClosed(t);
    t.setUpdatedAt(ctx.now());
    if (t.getStatus() == TicketStatus.PENDING || t.getStatus() == TicketStatus.RESOLVED) {
      return transition(t, TicketStatus.OPEN, ctx);
    }
    return List.of();
  }

  /** Sets or clears the assignee. Assigning a NEW ticket opens it. */
  public static List<Change> assign(Ticket t, User assignee, Context ctx) {
    ensureNotClosed(t);
    User previous = t.getAssignee();
    Long prevId = previous == null ? null : previous.getId();
    Long nextId = assignee == null ? null : assignee.getId();
    if (Objects.equals(prevId, nextId)) {
      return List.of();
    }
    List<Change> changes = new ArrayList<>();
    t.setAssignee(assignee);
    t.setUpdatedAt(ctx.now());
    changes.add(
        new Change(
            EventType.ASSIGNED,
            previous == null ? null : previous.getName(),
            assignee == null ? null : assignee.getName()));
    if (assignee != null && t.getStatus() == TicketStatus.NEW) {
      changes.addAll(transition(t, TicketStatus.OPEN, ctx));
    }
    return changes;
  }

  /**
   * Re-prioritises a ticket: the new policy's targets are measured from the original creation time,
   * keeping any paused time already banked. {@code ctx} must carry the new policy's calendar.
   */
  public static List<Change> changePriority(
      Ticket t, Priority priority, SlaTarget target, Context ctx) {
    ensureNotClosed(t);
    if (t.getPriority() == priority) {
      return List.of();
    }
    Priority old = t.getPriority();
    t.setPriority(priority);
    applyTarget(t, target);
    recomputeDeadlines(t, ctx);
    t.setUpdatedAt(ctx.now());
    return List.of(new Change(EventType.PRIORITY_CHANGED, old.name(), priority.name()));
  }

  static void ensureNotClosed(Ticket t) {
    if (t.getStatus() == TicketStatus.CLOSED) {
      throw ApiException.conflict(
          "ticket_closed", "This ticket is closed. Open a new ticket to continue.");
    }
  }

  private static void applyTarget(Ticket t, SlaTarget target) {
    t.setSlaSnapshot(
        Math.toIntExact(target.firstResponse().toMinutes()),
        Math.toIntExact(target.resolution().toMinutes()),
        target.businessHoursOnly());
  }

  private static void resumeClock(Ticket t, Context ctx) {
    Instant since = t.getSlaPausedSince();
    if (since != null) {
      t.addPausedSeconds(ctx.calendar().between(since, ctx.now()).toSeconds());
    }
    t.setSlaPausedSince(null);
    recomputeDeadlines(t, ctx);
  }

  static void recomputeDeadlines(Ticket t, Context ctx) {
    SlaCalendar cal = ctx.calendar();
    Instant created = t.getCreatedAt();
    Duration paused = t.pausedDuration();
    t.setDeadlines(
        SlaEngine.warnAt(created, t.firstResponseTarget(), Duration.ZERO, ctx.atRiskPercent(), cal),
        SlaEngine.dueAt(created, t.firstResponseTarget(), Duration.ZERO, cal),
        SlaEngine.warnAt(created, t.resolutionTarget(), paused, ctx.atRiskPercent(), cal),
        SlaEngine.dueAt(created, t.resolutionTarget(), paused, cal));
  }
}
