package dev.duedesk.ticket;

import dev.duedesk.sla.Priority;
import dev.duedesk.sla.SlaState;
import dev.duedesk.user.UserDtos.UserRef;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public final class TicketDtos {

  private TicketDtos() {}

  /**
   * One SLA timer. {@code remainingMinutes} is working time left (negative once overdue); while
   * paused it is the time that was left when the clock stopped. Null once achieved.
   */
  public record SlaTimer(
      Instant dueAt, Instant warnAt, Instant achievedAt, SlaState state, Long remainingMinutes) {}

  public record SlaTargets(
      int firstResponseMinutes, int resolutionMinutes, boolean businessHours) {}

  public record TicketSummary(
      Long id,
      String subject,
      TicketStatus status,
      Priority priority,
      UserRef requester,
      UserRef assignee,
      Instant createdAt,
      Instant updatedAt,
      SlaTimer firstResponse,
      SlaTimer resolution,
      int reopenedCount) {}

  public record CommentView(
      Long id,
      UserRef author,
      boolean fromStaff,
      String body,
      boolean internal,
      Instant createdAt) {}

  public record EventView(
      Long id, EventType type, UserRef actor, String from, String to, Instant createdAt) {}

  public record TicketDetail(
      TicketSummary ticket,
      String description,
      SlaTargets slaTargets,
      Instant resolvedAt,
      Instant closedAt,
      Set<TicketStatus> allowedTransitions,
      List<CommentView> comments,
      List<EventView> events) {}

  public record CreateTicketRequest(
      @NotBlank @Size(min = 3, max = 200) String subject,
      @NotBlank @Size(max = 10_000) String description,
      Priority priority,
      Long requesterId) {}

  public record AssignRequest(Long assigneeId) {}

  public record PriorityRequest(@NotNull Priority priority) {}

  public record TransitionRequest(@NotNull TicketStatus status) {}

  /** {@code internal} defaults to false (a public reply) when omitted. */
  public record CommentRequest(
      @NotBlank @Size(max = 10_000) String body, Boolean internal, TicketStatus status) {
    public boolean isInternal() {
      return Boolean.TRUE.equals(internal);
    }
  }

  /** Queue filters; every field is optional. */
  public record TicketFilter(
      Set<TicketStatus> status,
      Set<Priority> priority,
      String assignee,
      String sla,
      String q,
      String sort) {}
}
