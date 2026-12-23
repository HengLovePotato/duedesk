package dev.duedesk.calendar;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Working-time arithmetic over weekly opening hours and holidays in one time zone.
 *
 * <p>Each weekday has at most one opening window. Times are interpreted in the calendar's zone, so
 * daylight-saving transitions are handled by {@link java.time.ZonedDateTime}. The class is
 * immutable and has no framework dependencies, which keeps it fast to unit test.
 */
public final class BusinessHoursCalendar implements SlaCalendar {

  /** Safety net against calendars that never open (e.g. every day a holiday). */
  static final int MAX_DAYS_SCANNED = 3_700;

  /** An opening window within one day; {@code close} must be after {@code open}. */
  public record Window(LocalTime open, LocalTime close) {
    public Window {
      Objects.requireNonNull(open, "open");
      Objects.requireNonNull(close, "close");
      if (!close.isAfter(open)) {
        throw new IllegalArgumentException("close must be after open");
      }
    }
  }

  private final ZoneId zone;
  private final Map<DayOfWeek, Window> hours;
  private final Set<LocalDate> holidays;

  public BusinessHoursCalendar(ZoneId zone, Map<DayOfWeek, Window> hours, Set<LocalDate> holidays) {
    this.zone = Objects.requireNonNull(zone, "zone");
    if (hours.isEmpty()) {
      throw new IllegalArgumentException("At least one weekday must have business hours");
    }
    this.hours = new EnumMap<>(hours);
    this.holidays = Set.copyOf(holidays);
  }

  public ZoneId zone() {
    return zone;
  }

  @Override
  public Instant add(Instant start, Duration amount) {
    if (amount.isNegative() || amount.isZero()) {
      return start;
    }
    Duration remaining = amount;
    LocalDate day = LocalDate.ofInstant(start, zone);
    for (int i = 0; i < MAX_DAYS_SCANNED; i++, day = day.plusDays(1)) {
      Instant[] window = windowOn(day);
      if (window == null) {
        continue;
      }
      Instant from = max(start, window[0]);
      if (!from.isBefore(window[1])) {
        continue;
      }
      Duration available = Duration.between(from, window[1]);
      if (remaining.compareTo(available) <= 0) {
        return from.plus(remaining);
      }
      remaining = remaining.minus(available);
    }
    throw new IllegalStateException("Business calendar has no working time in the next 10 years");
  }

  @Override
  public Duration between(Instant from, Instant to) {
    if (!to.isAfter(from)) {
      return Duration.ZERO;
    }
    Duration total = Duration.ZERO;
    LocalDate day = LocalDate.ofInstant(from, zone);
    LocalDate last = LocalDate.ofInstant(to, zone);
    for (; !day.isAfter(last); day = day.plusDays(1)) {
      Instant[] window = windowOn(day);
      if (window == null) {
        continue;
      }
      Instant start = max(from, window[0]);
      Instant end = min(to, window[1]);
      if (end.isAfter(start)) {
        total = total.plus(Duration.between(start, end));
      }
    }
    return total;
  }

  /** True when {@code instant} falls inside an opening window. */
  public boolean isOpen(Instant instant) {
    Instant[] window = windowOn(LocalDate.ofInstant(instant, zone));
    return window != null && !instant.isBefore(window[0]) && instant.isBefore(window[1]);
  }

  private Instant[] windowOn(LocalDate day) {
    if (holidays.contains(day)) {
      return null;
    }
    Window w = hours.get(day.getDayOfWeek());
    if (w == null) {
      return null;
    }
    return new Instant[] {
      day.atTime(w.open()).atZone(zone).toInstant(), day.atTime(w.close()).atZone(zone).toInstant()
    };
  }

  private static Instant max(Instant a, Instant b) {
    return a.isAfter(b) ? a : b;
  }

  private static Instant min(Instant a, Instant b) {
    return a.isBefore(b) ? a : b;
  }
}
