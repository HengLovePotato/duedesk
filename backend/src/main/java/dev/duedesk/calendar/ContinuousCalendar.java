package dev.duedesk.calendar;

import java.time.Duration;
import java.time.Instant;

/** 24/7 clock: working time is wall-clock time. */
final class ContinuousCalendar implements SlaCalendar {

  static final ContinuousCalendar INSTANCE = new ContinuousCalendar();

  private ContinuousCalendar() {}

  @Override
  public Instant add(Instant start, Duration amount) {
    return amount.isNegative() ? start : start.plus(amount);
  }

  @Override
  public Duration between(Instant from, Instant to) {
    return to.isAfter(from) ? Duration.between(from, to) : Duration.ZERO;
  }
}
