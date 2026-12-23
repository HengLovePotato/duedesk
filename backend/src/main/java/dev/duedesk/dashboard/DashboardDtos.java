package dev.duedesk.dashboard;

import dev.duedesk.ticket.TicketDtos.TicketSummary;
import dev.duedesk.user.UserDtos.UserRef;
import java.util.List;
import java.util.Map;

public final class DashboardDtos {

  private DashboardDtos() {}

  /** Share of targets met, over tickets resolved in the window. Percent is null with no data. */
  public record Rate(long met, long total, Double percent) {
    static Rate of(long met, long total) {
      return new Rate(met, total, total == 0 ? null : Math.round(met * 1000.0 / total) / 10.0);
    }
  }

  public record Compliance(int windowDays, Rate firstResponse, Rate resolution) {}

  public record AgentLoad(UserRef agent, long open, long overdue) {}

  public record Dashboard(
      Map<String, Long> byStatus,
      long unassigned,
      long mine,
      long atRisk,
      long overdue,
      Compliance compliance,
      List<TicketSummary> nextBreaches,
      List<AgentLoad> workload) {}
}
