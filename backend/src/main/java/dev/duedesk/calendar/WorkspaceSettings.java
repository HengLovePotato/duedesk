package dev.duedesk.calendar;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** The single settings row (id = 1). */
@Entity
@Table(name = "workspace_settings")
public class WorkspaceSettings {

  @Id private Short id;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(name = "time_zone", nullable = false, length = 64)
  private String timeZone;

  @Column(name = "at_risk_percent", nullable = false)
  private int atRiskPercent;

  @Column(name = "auto_close_days", nullable = false)
  private int autoCloseDays;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected WorkspaceSettings() {}

  public String getName() {
    return name;
  }

  public String getTimeZone() {
    return timeZone;
  }

  public int getAtRiskPercent() {
    return atRiskPercent;
  }

  public int getAutoCloseDays() {
    return autoCloseDays;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void update(
      String name, String timeZone, int atRiskPercent, int autoCloseDays, Instant now) {
    this.name = name;
    this.timeZone = timeZone;
    this.atRiskPercent = atRiskPercent;
    this.autoCloseDays = autoCloseDays;
    this.updatedAt = now;
  }
}
