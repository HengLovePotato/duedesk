package dev.duedesk.ticket;

import dev.duedesk.auth.CurrentUser;
import dev.duedesk.common.PageResponse;
import dev.duedesk.sla.Priority;
import dev.duedesk.ticket.TicketDtos.AssignRequest;
import dev.duedesk.ticket.TicketDtos.CommentRequest;
import dev.duedesk.ticket.TicketDtos.CreateTicketRequest;
import dev.duedesk.ticket.TicketDtos.PriorityRequest;
import dev.duedesk.ticket.TicketDtos.TicketDetail;
import dev.duedesk.ticket.TicketDtos.TicketFilter;
import dev.duedesk.ticket.TicketDtos.TicketSummary;
import dev.duedesk.ticket.TicketDtos.TransitionRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tickets")
@Tag(name = "Tickets", description = "The support queue, conversations and lifecycle")
public class TicketController {

  private final TicketService tickets;
  private final CurrentUser currentUser;

  public TicketController(TicketService tickets, CurrentUser currentUser) {
    this.tickets = tickets;
    this.currentUser = currentUser;
  }

  @GetMapping
  @Operation(summary = "List tickets. Requesters only ever see their own.")
  public PageResponse<TicketSummary> list(
      @RequestParam(required = false) Set<TicketStatus> status,
      @RequestParam(required = false) Set<Priority> priority,
      @Parameter(description = "'me', 'unassigned' or a user id (staff only)")
          @RequestParam(required = false)
          String assignee,
      @Parameter(description = "'overdue' or 'at_risk'") @RequestParam(required = false) String sla,
      @Parameter(description = "Search the subject, or a ticket number like #1042")
          @RequestParam(required = false)
          String q,
      @Parameter(description = "'due' (default), 'newest' or 'updated'")
          @RequestParam(defaultValue = "due")
          String sort,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return tickets.list(
        currentUser.require(),
        new TicketFilter(status, priority, assignee, sla, q, sort),
        page,
        size);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Raise a ticket. Staff may set priority and raise it for a requester.")
  public TicketDetail create(@Valid @RequestBody CreateTicketRequest request) {
    return tickets.create(currentUser.require(), request);
  }

  @GetMapping("/{id}")
  @Operation(summary = "A ticket with its conversation (and audit trail for staff)")
  public TicketDetail get(@PathVariable Long id) {
    return tickets.get(currentUser.require(), id);
  }

  @PutMapping("/{id}/assignee")
  @Operation(summary = "Assign to a staff member, or send null to unassign (staff)")
  public TicketDetail assign(@PathVariable Long id, @RequestBody AssignRequest request) {
    return tickets.assign(currentUser.require(), id, request.assigneeId());
  }

  @PutMapping("/{id}/priority")
  @Operation(summary = "Change priority; SLA deadlines are recalculated (staff)")
  public TicketDetail priority(@PathVariable Long id, @Valid @RequestBody PriorityRequest request) {
    return tickets.changePriority(currentUser.require(), id, request.priority());
  }

  @PostMapping("/{id}/transitions")
  @Operation(summary = "Move the ticket to another status (staff)")
  public TicketDetail transition(
      @PathVariable Long id, @Valid @RequestBody TransitionRequest request) {
    return tickets.transition(currentUser.require(), id, request.status());
  }

  @PostMapping("/{id}/comments")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(
      summary =
          "Reply publicly or add an internal note. Staff may set a status in the same step; a"
              + " requester reply reopens pending or resolved tickets.")
  public TicketDetail comment(@PathVariable Long id, @Valid @RequestBody CommentRequest request) {
    return tickets.comment(currentUser.require(), id, request);
  }
}
