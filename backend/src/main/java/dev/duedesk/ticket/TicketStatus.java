package dev.duedesk.ticket;

import java.util.EnumSet;
import java.util.Set;

/**
 * Ticket lifecycle.
 *
 * <pre>
 *   NEW ──► OPEN ◄──► PENDING
 *    │       │          │
 *    └──────►RESOLVED◄──┘
 *            │   ▲ (reopen → OPEN)
 *            ▼
 *          CLOSED (terminal)
 * </pre>
 *
 * The resolution SLA clock runs only in NEW and OPEN.
 */
public enum TicketStatus {
  NEW,
  OPEN,
  PENDING,
  RESOLVED,
  CLOSED;

  /** Statuses an agent may move to from this one. */
  public Set<TicketStatus> next() {
    return switch (this) {
      case NEW -> EnumSet.of(OPEN, PENDING, RESOLVED);
      case OPEN -> EnumSet.of(PENDING, RESOLVED);
      case PENDING -> EnumSet.of(OPEN, RESOLVED);
      case RESOLVED -> EnumSet.of(OPEN, CLOSED);
      case CLOSED -> EnumSet.noneOf(TicketStatus.class);
    };
  }

  public boolean canTransitionTo(TicketStatus target) {
    return next().contains(target);
  }

  /** Whether the resolution clock is running in this status. */
  public boolean clockRunning() {
    return this == NEW || this == OPEN;
  }

  /** Statuses that still need work from someone. */
  public static Set<TicketStatus> active() {
    return EnumSet.of(NEW, OPEN, PENDING);
  }
}
