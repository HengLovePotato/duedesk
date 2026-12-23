package dev.duedesk.ticket;

import dev.duedesk.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/** A public reply (visible to the requester) or an internal note (staff only). */
@Entity
@Table(name = "ticket_comments")
public class TicketComment {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "ticket_id", nullable = false)
  private Ticket ticket;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "author_id", nullable = false)
  private User author;

  @Column(nullable = false, columnDefinition = "text")
  private String body;

  @Column(nullable = false)
  private boolean internal;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected TicketComment() {}

  public TicketComment(
      Ticket ticket, User author, String body, boolean internal, Instant createdAt) {
    this.ticket = ticket;
    this.author = author;
    this.body = body;
    this.internal = internal;
    this.createdAt = createdAt;
  }

  public Long getId() {
    return id;
  }

  public Ticket getTicket() {
    return ticket;
  }

  public User getAuthor() {
    return author;
  }

  public String getBody() {
    return body;
  }

  public boolean isInternal() {
    return internal;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
