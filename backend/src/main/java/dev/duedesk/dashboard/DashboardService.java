package dev.duedesk.dashboard;

import dev.duedesk.common.PageResponse;
import dev.duedesk.dashboard.DashboardDtos.AgentLoad;
import dev.duedesk.dashboard.DashboardDtos.Compliance;
import dev.duedesk.dashboard.DashboardDtos.Dashboard;
import dev.duedesk.dashboard.DashboardDtos.Rate;
import dev.duedesk.ticket.TicketDtos.TicketFilter;
import dev.duedesk.ticket.TicketDtos.TicketSummary;
import dev.duedesk.ticket.TicketRepository;
import dev.duedesk.ticket.TicketService;
import dev.duedesk.ticket.TicketStatus;
import dev.duedesk.user.User;
import dev.duedesk.user.UserDtos.UserRef;
import dev.duedesk.user.UserService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The team's "what needs attention right now" view. */
@Service
public class DashboardService {

  static final int COMPLIANCE_WINDOW_DAYS = 30;

  private final TicketRepository tickets;
  private final TicketService ticketService;
  private final Clock clock;

  public DashboardService(TicketRepository tickets, TicketService ticketService, Clock clock) {
    this.tickets = tickets;
    this.ticketService = ticketService;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public Dashboard build(User actor) {
    UserService.requireStaff(actor);
    Instant now = clock.instant();
    Map<String, Long> byStatus = new LinkedHashMap<>();
    for (TicketStatus s : TicketStatus.values()) {
      byStatus.put(s.name(), 0L);
    }
    tickets.countByStatus().forEach(c -> byStatus.put(c.getStatus().name(), c.getTotal()));

    var active = TicketStatus.active();
    var running = EnumSet.of(TicketStatus.NEW, TicketStatus.OPEN, TicketStatus.PENDING);
    long atRisk = count(actor, running, "at_risk");
    long overdue = count(actor, running, "overdue");

    var c = tickets.complianceSince(now.minus(Duration.ofDays(COMPLIANCE_WINDOW_DAYS)));
    Compliance compliance =
        new Compliance(
            COMPLIANCE_WINDOW_DAYS,
            Rate.of(c.getFirstResponseMet(), c.getTotal()),
            Rate.of(c.getResolutionMet(), c.getTotal()));

    List<TicketSummary> next =
        ticketService
            .list(
                actor,
                new TicketFilter(
                    EnumSet.of(TicketStatus.NEW, TicketStatus.OPEN), null, null, null, null, "due"),
                0,
                5)
            .items();

    List<AgentLoad> workload =
        tickets.workload(now).stream()
            .map(
                w ->
                    new AgentLoad(
                        new UserRef(w.getAgentId(), w.getAgentName()), w.getOpen(), w.getOverdue()))
            .toList();

    return new Dashboard(
        byStatus,
        tickets.countByAssigneeIsNullAndStatusIn(active),
        tickets.countByAssigneeIdAndStatusIn(actor.getId(), active),
        atRisk,
        overdue,
        compliance,
        next,
        workload);
  }

  private long count(User actor, EnumSet<TicketStatus> statuses, String sla) {
    PageResponse<TicketSummary> page =
        ticketService.list(actor, new TicketFilter(statuses, null, null, sla, null, "due"), 0, 1);
    return page.total();
  }
}
