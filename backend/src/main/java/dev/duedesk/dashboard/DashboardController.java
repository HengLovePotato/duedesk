package dev.duedesk.dashboard;

import dev.duedesk.auth.CurrentUser;
import dev.duedesk.dashboard.DashboardDtos.Dashboard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboard", description = "Queue health and SLA compliance (staff)")
public class DashboardController {

  private final DashboardService dashboard;
  private final CurrentUser currentUser;

  public DashboardController(DashboardService dashboard, CurrentUser currentUser) {
    this.dashboard = dashboard;
    this.currentUser = currentUser;
  }

  @GetMapping
  @Operation(summary = "Counts, at-risk and overdue tickets, 30-day compliance and workload")
  public Dashboard get() {
    return dashboard.build(currentUser.require());
  }
}
