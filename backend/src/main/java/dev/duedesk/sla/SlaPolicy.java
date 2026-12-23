package dev.duedesk.sla;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "sla_policies")
public class SlaPolicy {

  @Id
  @Enumerated(EnumType.STRING)
  @Column(length = 8)
  private Priority priority;

  @Column(name = "first_response_minutes", nullable = false)
  private int firstResponseMinutes;

  @Column(name = "resolution_minutes", nullable = false)
  private int resolutionMinutes;

  @Column(name = "business_hours_only", nullable = false)
  private boolean businessHoursOnly;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected SlaPolicy() {}

  public SlaTarget target() {
    return SlaTarget.ofMinutes(firstResponseMinutes, resolutionMinutes, businessHoursOnly);
  }

  public Priority getPriority() {
    return priority;
  }

  public int getFirstResponseMinutes() {
    return firstResponseMinutes;
  }

  public int getResolutionMinutes() {
    return resolutionMinutes;
  }

  public boolean isBusinessHoursOnly() {
    return businessHoursOnly;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void update(
      int firstResponseMinutes, int resolutionMinutes, boolean businessHoursOnly, Instant now) {
    this.firstResponseMinutes = firstResponseMinutes;
    this.resolutionMinutes = resolutionMinutes;
    this.businessHoursOnly = businessHoursOnly;
    this.updatedAt = now;
  }
}
