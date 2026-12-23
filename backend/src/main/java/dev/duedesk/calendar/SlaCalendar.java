package dev.duedesk.calendar;

import java.time.Duration;
import java.time.Instant;

/**
 * A clock that SLA timers run on. Either business hours (with holidays) or continuous 24/7 time.
 */
public interface SlaCalendar {

  /**
   * Returns the instant reached after {@code amount} of working time has elapsed from {@code
   * start}.
   */
  Instant add(Instant start, Duration amount);

  /**
   * Returns how much working time lies between two instants; zero when {@code to} is not after
   * {@code from}.
   */
  Duration between(Instant from, Instant to);

  /** A calendar where every minute counts. */
  static SlaCalendar continuous() {
    return ContinuousCalendar.INSTANCE;
  }
}
