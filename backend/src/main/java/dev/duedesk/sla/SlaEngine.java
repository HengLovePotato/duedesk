package dev.duedesk.sla;

import dev.duedesk.calendar.SlaCalendar;
import java.time.Duration;
import java.time.Instant;

/**
 * Pure SLA arithmetic.
 *
 * <p>Key idea: working time is additive, so a target that has been paused for {@code p} working
 * minutes is due exactly {@code target + p} working minutes after creation. The "at risk" instant
 * is computed the same way with {@code (100 - atRiskPercent)%} of the target, which makes the queue
 * filters simple timestamp comparisons in SQL.
 */
public final class SlaEngine {

  private SlaEngine() {}

  /** Instant at which {@code target} of working time (plus pauses) has elapsed since creation. */
  public static Instant dueAt(
      Instant createdAt, Duration target, Duration paused, SlaCalendar calendar) {
    return calendar.add(createdAt, target.plus(paused));
  }

  /** Instant from which the target counts as at risk. */
  public static Instant warnAt(
      Instant createdAt,
      Duration target,
      Duration paused,
      int atRiskPercent,
      SlaCalendar calendar) {
    if (atRiskPercent < 0 || atRiskPercent > 100) {
      throw new IllegalArgumentException("atRiskPercent must be between 0 and 100");
    }
    Duration safe = target.multipliedBy(100L - atRiskPercent).dividedBy(100L);
    return calendar.add(createdAt, safe.plus(paused));
  }

  /**
   * Classifies one target.
   *
   * @param dueAt when the target is due
   * @param warnAt when it becomes at risk
   * @param achievedAt when it was achieved, or null if not yet
   * @param paused whether the clock is currently stopped
   * @param now the current instant
   */
  public static SlaState evaluate(
      Instant dueAt, Instant warnAt, Instant achievedAt, boolean paused, Instant now) {
    if (achievedAt != null) {
      return achievedAt.isAfter(dueAt) ? SlaState.MISSED : SlaState.MET;
    }
    if (paused) {
      return SlaState.PAUSED;
    }
    if (!now.isBefore(dueAt)) {
      return SlaState.OVERDUE;
    }
    if (!now.isBefore(warnAt)) {
      return SlaState.AT_RISK;
    }
    return SlaState.ON_TRACK;
  }
}
