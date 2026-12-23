package dev.duedesk.ticket;

import dev.duedesk.calendar.CalendarService;
import dev.duedesk.calendar.WorkspaceSettings;
import dev.duedesk.common.ApiException;
import dev.duedesk.common.PageResponse;
import dev.duedesk.sla.Priority;
import dev.duedesk.sla.SlaPolicy;
import dev.duedesk.sla.SlaPolicyRepository;
import dev.duedesk.ticket.TicketDtos.CommentRequest;
import dev.duedesk.ticket.TicketDtos.CreateTicketRequest;
import dev.duedesk.ticket.TicketDtos.SlaTargets;
import dev.duedesk.ticket.TicketDtos.TicketDetail;
import dev.duedesk.ticket.TicketDtos.TicketFilter;
import dev.duedesk.ticket.TicketDtos.TicketSummary;
import dev.duedesk.ticket.TicketWorkflow.Change;
import dev.duedesk.ticket.TicketWorkflow.Context;
import dev.duedesk.user.User;
import dev.duedesk.user.UserRepository;
import dev.duedesk.user.UserService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for tickets: authorization, persistence and audit trail around the pure
 * {@link TicketWorkflow}.
 *
 * <p>Visibility: staff see every ticket; requesters see only their own, and never internal notes or
 * the audit trail. A requester asking for someone else's ticket gets 404, not 403, so ticket
 * numbers do not leak.
 */
@Service
public class TicketService {

  private static final Logger log = LoggerFactory.getLogger(TicketService.class);
  public static final int MAX_PAGE_SIZE = 100;

  private final TicketRepository tickets;
  private final TicketCommentRepository comments;
  private final TicketEventRepository events;
  private final UserRepository users;
  private final SlaPolicyRepository policies;
  private final CalendarService calendarService;
  private final TicketMapper mapper;
  private final Clock clock;

  public TicketService(
      TicketRepository tickets,
      TicketCommentRepository comments,
      TicketEventRepository events,
      UserRepository users,
      SlaPolicyRepository policies,
      CalendarService calendarService,
      TicketMapper mapper,
      Clock clock) {
    this.tickets = tickets;
    this.comments = comments;
    this.events = events;
    this.users = users;
    this.policies = policies;
    this.calendarService = calendarService;
    this.mapper = mapper;
    this.clock = clock;
  }

  // ---------------------------------------------------------------- queries

  @Transactional(readOnly = true)
  public PageResponse<TicketSummary> list(User actor, TicketFilter filter, int page, int size) {
    Instant now = clock.instant();
    List<Specification<Ticket>> specs = new ArrayList<>();
    if (!actor.isStaff()) {
      specs.add(TicketSpecifications.requester(actor.getId()));
    }
    if (filter.status() != null && !filter.status().isEmpty()) {
      specs.add(TicketSpecifications.statusIn(filter.status()));
    }
    if (filter.priority() != null && !filter.priority().isEmpty()) {
      specs.add(TicketSpecifications.priorityIn(filter.priority()));
    }
    if (filter.assignee() != null && !filter.assignee().isBlank() && actor.isStaff()) {
      specs.add(assigneeSpec(actor, filter.assignee().trim()));
    }
    if (filter.sla() != null && !filter.sla().isBlank()) {
      specs.add(
          switch (filter.sla().trim().toLowerCase(Locale.ROOT)) {
            case "overdue" -> TicketSpecifications.overdue(now);
            case "at_risk" -> TicketSpecifications.atRisk(now);
            default ->
                throw ApiException.badRequest(
                    "invalid_parameter", "sla must be 'overdue' or 'at_risk'.");
          });
    }
    if (filter.q() != null && !filter.q().isBlank()) {
      specs.add(TicketSpecifications.matches(filter.q()));
    }
    Sort sort =
        switch (filter.sort() == null ? "due" : filter.sort()) {
          case "newest" -> Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
          case "updated" -> Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"));
          case "due" -> Sort.by(Sort.Order.asc("resolutionDueAt"), Sort.Order.asc("id"));
          default ->
              throw ApiException.badRequest(
                  "invalid_parameter", "sort must be 'due', 'newest' or 'updated'.");
        };
    int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
    Page<Ticket> result =
        tickets.findAll(
            Specification.allOf(specs), PageRequest.of(Math.max(page, 0), safeSize, sort));
    TicketMapper.Session session = mapper.session(now);
    return PageResponse.of(result, session::summary);
  }

  private Specification<Ticket> assigneeSpec(User actor, String assignee) {
    return switch (assignee) {
      case "me" -> TicketSpecifications.assignee(actor.getId());
      case "unassigned" -> TicketSpecifications.unassigned();
      default -> {
        try {
          yield TicketSpecifications.assignee(Long.parseLong(assignee));
        } catch (NumberFormatException e) {
          throw ApiException.badRequest(
              "invalid_parameter", "assignee must be 'me', 'unassigned' or a user id.");
        }
      }
    };
  }

  @Transactional(readOnly = true)
  public TicketDetail get(User actor, Long id) {
    return detail(actor, loadVisible(actor, id));
  }

  private TicketDetail detail(User actor, Ticket t) {
    boolean staff = actor.isStaff();
    var commentList =
        (staff
                ? comments.findByTicketIdOrderByCreatedAtAscIdAsc(t.getId())
                : comments.findByTicketIdAndInternalFalseOrderByCreatedAtAscIdAsc(t.getId()))
            .stream().map(TicketMapper::comment).toList();
    var eventList =
        staff
            ? events.findByTicketIdOrderByCreatedAtAscIdAsc(t.getId()).stream()
                .map(TicketMapper::event)
                .toList()
            : List.<TicketDtos.EventView>of();
    Set<TicketStatus> allowed = staff ? t.getStatus().next() : EnumSet.noneOf(TicketStatus.class);
    return new TicketDetail(
        mapper.session(clock.instant()).summary(t),
        t.getDescription(),
        new SlaTargets(
            t.getSlaFirstResponseMinutes(), t.getSlaResolutionMinutes(), t.isSlaBusinessHours()),
        t.getResolvedAt(),
        t.getClosedAt(),
        allowed,
        commentList,
        eventList);
  }

  // ---------------------------------------------------------------- commands

  @Transactional
  public TicketDetail create(User actor, CreateTicketRequest req) {
    User requester = actor;
    Priority priority = Priority.NORMAL;
    if (actor.isStaff()) {
      if (req.requesterId() != null) {
        requester =
            users
                .findById(req.requesterId())
                .filter(User::isActive)
                .orElseThrow(
                    () ->
                        ApiException.badRequest(
                            "invalid_requester", "Requester must be an active user."));
      }
      if (req.priority() != null) {
        priority = req.priority();
      }
    }
    SlaPolicy policy = policy(priority);
    Ticket t = new Ticket(req.subject().trim(), req.description().trim(), requester);
    TicketWorkflow.open(t, priority, policy.target(), context(policy.isBusinessHoursOnly()));
    tickets.save(t);
    record(t, actor, List.of(new Change(EventType.CREATED, null, priority.name())));
    log.info("Ticket #{} created by user {} with priority {}", t.getId(), actor.getId(), priority);
    return detail(actor, t);
  }

  @Transactional
  public TicketDetail assign(User actor, Long id, Long assigneeId) {
    UserService.requireStaff(actor);
    Ticket t = loadVisible(actor, id);
    User assignee = null;
    if (assigneeId != null) {
      assignee =
          users
              .findById(assigneeId)
              .filter(u -> u.isActive() && u.isStaff())
              .orElseThrow(
                  () ->
                      ApiException.badRequest(
                          "invalid_assignee", "Tickets can only be assigned to active staff."));
    }
    record(t, actor, TicketWorkflow.assign(t, assignee, context(t.isSlaBusinessHours())));
    return detail(actor, t);
  }

  @Transactional
  public TicketDetail changePriority(User actor, Long id, Priority priority) {
    UserService.requireStaff(actor);
    Ticket t = loadVisible(actor, id);
    SlaPolicy policy = policy(priority);
    record(
        t,
        actor,
        TicketWorkflow.changePriority(
            t, priority, policy.target(), context(policy.isBusinessHoursOnly())));
    return detail(actor, t);
  }

  @Transactional
  public TicketDetail transition(User actor, Long id, TicketStatus status) {
    UserService.requireStaff(actor);
    Ticket t = loadVisible(actor, id);
    record(t, actor, TicketWorkflow.transition(t, status, context(t.isSlaBusinessHours())));
    return detail(actor, t);
  }

  @Transactional
  public TicketDetail comment(User actor, Long id, CommentRequest req) {
    Ticket t = loadVisible(actor, id);
    TicketWorkflow.ensureNotClosed(t);
    Context ctx = context(t.isSlaBusinessHours());
    List<Change> changes = new ArrayList<>();
    if (actor.isStaff()) {
      if (!req.isInternal()) {
        TicketWorkflow.recordStaffReply(t, ctx.now());
      } else {
        t.setUpdatedAt(ctx.now());
      }
      changes.add(
          new Change(req.isInternal() ? EventType.NOTE_ADDED : EventType.REPLIED, null, null));
      if (req.status() != null && req.status() != t.getStatus()) {
        changes.addAll(TicketWorkflow.transition(t, req.status(), ctx));
      } else if (!req.isInternal() && t.getStatus() == TicketStatus.NEW) {
        changes.addAll(TicketWorkflow.transition(t, TicketStatus.OPEN, ctx));
      }
    } else {
      if (req.isInternal()) {
        throw ApiException.forbidden("Only staff can add internal notes.");
      }
      if (req.status() != null) {
        throw ApiException.forbidden("Only staff can change a ticket's status.");
      }
      changes.add(new Change(EventType.REPLIED, null, null));
      changes.addAll(TicketWorkflow.requesterReplied(t, ctx));
    }
    comments.save(new TicketComment(t, actor, req.body().trim(), req.isInternal(), ctx.now()));
    record(t, actor, changes);
    return detail(actor, t);
  }

  /** Closes tickets that have stayed resolved for the configured number of days. */
  @Transactional
  public int autoCloseResolved() {
    WorkspaceSettings settings = calendarService.settings();
    Instant now = clock.instant();
    Instant cutoff = now.minus(Duration.ofDays(settings.getAutoCloseDays()));
    List<Ticket> stale = tickets.findResolvedBefore(cutoff);
    for (Ticket t : stale) {
      record(
          t,
          null,
          TicketWorkflow.transition(t, TicketStatus.CLOSED, context(t.isSlaBusinessHours())));
    }
    if (!stale.isEmpty()) {
      log.info("Auto-closed {} resolved ticket(s)", stale.size());
    }
    return stale.size();
  }

  // ---------------------------------------------------------------- helpers

  private Ticket loadVisible(User actor, Long id) {
    Ticket t = tickets.findWithPeopleById(id).orElseThrow(() -> ApiException.notFound("Ticket"));
    if (!actor.isStaff() && !t.getRequester().getId().equals(actor.getId())) {
      throw ApiException.notFound("Ticket");
    }
    return t;
  }

  private SlaPolicy policy(Priority priority) {
    return policies
        .findById(priority)
        .orElseThrow(() -> new IllegalStateException("No SLA policy for " + priority));
  }

  private Context context(boolean businessHours) {
    return new Context(
        calendarService.calendar(businessHours),
        calendarService.settings().getAtRiskPercent(),
        clock.instant());
  }

  private void record(Ticket t, User actor, List<Change> changes) {
    Instant now = clock.instant();
    for (Change c : changes) {
      events.save(new TicketEvent(t, actor, c.type(), c.from(), c.to(), now));
    }
  }
}
