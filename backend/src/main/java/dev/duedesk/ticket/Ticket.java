package dev.duedesk.ticket;

import dev.duedesk.sla.Priority;
import dev.duedesk.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;

/**
 * A support request. State changes go through {@link TicketWorkflow}; setters are package-private
 * so nothing outside this package can bypass the lifecycle rules.
 */
@Entity
@Table(name = "tickets")
public class Ticket {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 200)
  private String subject;

  @Column(nullable = false, columnDefinition = "text")
  private String description;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private TicketStatus status;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 8)
  private Priority priority;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "requester_id", nullable = false)
  private User requester;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "assignee_id")
  private User assignee;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "first_responded_at")
  private Instant firstRespondedAt;

  @Column(name = "resolved_at")
  private Instant resolvedAt;

  @Column(name = "closed_at")
  private Instant closedAt;

  @Column(name = "reopened_count", nullable = false)
  private int reopenedCount;

  @Column(name = "sla_first_response_minutes", nullable = false)
  private int slaFirstResponseMinutes;

  @Column(name = "sla_resolution_minutes", nullable = false)
  private int slaResolutionMinutes;

  @Column(name = "sla_business_hours", nullable = false)
  private boolean slaBusinessHours;

  @Column(name = "first_response_due_at", nullable = false)
  private Instant firstResponseDueAt;

  @Column(name = "first_response_warn_at", nullable = false)
  private Instant firstResponseWarnAt;

  @Column(name = "resolution_due_at", nullable = false)
  private Instant resolutionDueAt;

  @Column(name = "resolution_warn_at", nullable = false)
  private Instant resolutionWarnAt;

  @Column(name = "sla_paused_since")
  private Instant slaPausedSince;

  @Column(name = "sla_paused_seconds", nullable = false)
  private long slaPausedSeconds;

  @Version
  @Column(nullable = false)
  private long version;

  protected Ticket() {}

  public Ticket(String subject, String description, User requester) {
    this.subject = subject;
    this.description = description;
    this.requester = requester;
  }

  public Duration pausedDuration() {
    return Duration.ofSeconds(slaPausedSeconds);
  }

  public Duration firstResponseTarget() {
    return Duration.ofMinutes(slaFirstResponseMinutes);
  }

  public Duration resolutionTarget() {
    return Duration.ofMinutes(slaResolutionMinutes);
  }

  // --- getters

  public Long getId() {
    return id;
  }

  public String getSubject() {
    return subject;
  }

  public String getDescription() {
    return description;
  }

  public TicketStatus getStatus() {
    return status;
  }

  public Priority getPriority() {
    return priority;
  }

  public User getRequester() {
    return requester;
  }

  public User getAssignee() {
    return assignee;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public Instant getFirstRespondedAt() {
    return firstRespondedAt;
  }

  public Instant getResolvedAt() {
    return resolvedAt;
  }

  public Instant getClosedAt() {
    return closedAt;
  }

  public int getReopenedCount() {
    return reopenedCount;
  }

  public int getSlaFirstResponseMinutes() {
    return slaFirstResponseMinutes;
  }

  public int getSlaResolutionMinutes() {
    return slaResolutionMinutes;
  }

  public boolean isSlaBusinessHours() {
    return slaBusinessHours;
  }

  public Instant getFirstResponseDueAt() {
    return firstResponseDueAt;
  }

  public Instant getFirstResponseWarnAt() {
    return firstResponseWarnAt;
  }

  public Instant getResolutionDueAt() {
    return resolutionDueAt;
  }

  public Instant getResolutionWarnAt() {
    return resolutionWarnAt;
  }

  public Instant getSlaPausedSince() {
    return slaPausedSince;
  }

  public long getSlaPausedSeconds() {
    return slaPausedSeconds;
  }

  public long getVersion() {
    return version;
  }

  // --- package-private mutators used by TicketWorkflow (and tests in this package)

  void setStatus(TicketStatus status) {
    this.status = status;
  }

  void setPriority(Priority priority) {
    this.priority = priority;
  }

  void setAssignee(User assignee) {
    this.assignee = assignee;
  }

  void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }

  void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }

  void setFirstRespondedAt(Instant firstRespondedAt) {
    this.firstRespondedAt = firstRespondedAt;
  }

  void setResolvedAt(Instant resolvedAt) {
    this.resolvedAt = resolvedAt;
  }

  void setClosedAt(Instant closedAt) {
    this.closedAt = closedAt;
  }

  void incrementReopened() {
    this.reopenedCount++;
  }

  void setSlaSnapshot(int firstResponseMinutes, int resolutionMinutes, boolean businessHours) {
    this.slaFirstResponseMinutes = firstResponseMinutes;
    this.slaResolutionMinutes = resolutionMinutes;
    this.slaBusinessHours = businessHours;
  }

  void setDeadlines(Instant frWarn, Instant frDue, Instant resWarn, Instant resDue) {
    this.firstResponseWarnAt = frWarn;
    this.firstResponseDueAt = frDue;
    this.resolutionWarnAt = resWarn;
    this.resolutionDueAt = resDue;
  }

  void setSlaPausedSince(Instant slaPausedSince) {
    this.slaPausedSince = slaPausedSince;
  }

  void addPausedSeconds(long seconds) {
    this.slaPausedSeconds += seconds;
  }
}
