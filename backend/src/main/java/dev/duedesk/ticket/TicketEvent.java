package dev.duedesk.ticket;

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
import java.time.Instant;

/** Append-only audit entry. {@code actor} is null for system actions such as auto-close. */
@Entity
@Table(name = "ticket_events")
public class TicketEvent {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "ticket_id", nullable = false)
  private Ticket ticket;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "actor_id")
  private User actor;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private EventType type;

  @Column(name = "from_value", length = 100)
  private String fromValue;

  @Column(name = "to_value", length = 100)
  private String toValue;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected TicketEvent() {}

  public TicketEvent(
      Ticket ticket, User actor, EventType type, String fromValue, String toValue, Instant at) {
    this.ticket = ticket;
    this.actor = actor;
    this.type = type;
    this.fromValue = fromValue;
    this.toValue = toValue;
    this.createdAt = at;
  }

  public Long getId() {
    return id;
  }

  public User getActor() {
    return actor;
  }

  public EventType getType() {
    return type;
  }

  public String getFromValue() {
    return fromValue;
  }

  public String getToValue() {
    return toValue;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
