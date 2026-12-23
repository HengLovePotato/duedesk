package dev.duedesk.calendar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.duedesk.calendar.BusinessHoursCalendar.Window;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BusinessHoursCalendarTest {

  static final ZoneId KL = ZoneId.of("Asia/Kuala_Lumpur");
  static final ZoneId NY = ZoneId.of("America/New_York");

  /** Mon-Fri 09:00-18:00. 2026-12-21 is a Monday. */
  static Map<DayOfWeek, Window> weekdays(String open, String close) {
    Map<DayOfWeek, Window> hours = new EnumMap<>(DayOfWeek.class);
    for (DayOfWeek d : DayOfWeek.values()) {
      if (d.getValue() <= 5) {
        hours.put(d, new Window(LocalTime.parse(open), LocalTime.parse(close)));
      }
    }
    return hours;
  }

  static BusinessHoursCalendar officeHours(Set<LocalDate> holidays) {
    return new BusinessHoursCalendar(KL, weekdays("09:00", "18:00"), holidays);
  }

  static Instant kl(String localDateTime) {
    return LocalDateTime.parse(localDateTime).atZone(KL).toInstant();
  }

  @Nested
  @DisplayName("add")
  class Add {

    @ParameterizedTest(name = "{0} + {1} min = {2}")
    @CsvSource({
      // inside hours, same day
      "2026-12-21T10:00, 60, 2026-12-21T11:00",
      // exactly reaches closing time
      "2026-12-21T17:00, 60, 2026-12-21T18:00",
      // spills into next morning
      "2026-12-21T17:30, 60, 2026-12-22T09:30",
      // created before opening starts at opening
      "2026-12-21T07:15, 30, 2026-12-21T09:30",
      // created after closing starts next morning
      "2026-12-21T20:00, 30, 2026-12-22T09:30",
      // Friday afternoon rolls over the weekend
      "2026-12-25T17:00, 120, 2026-12-28T10:00",
      // created on Saturday starts Monday
      "2026-12-26T11:00, 240, 2026-12-28T13:00",
      // several full days: 27 business hours = 3 days of 9h
      "2026-12-21T09:00, 1620, 2026-12-23T18:00",
    })
    void addsWorkingMinutes(String start, long minutes, String expected) {
      assertThat(officeHours(Set.of()).add(kl(start), Duration.ofMinutes(minutes)))
          .isEqualTo(kl(expected));
    }

    @Test
    void skipsHolidays() {
      var cal = officeHours(Set.of(LocalDate.parse("2026-12-22")));
      assertThat(cal.add(kl("2026-12-21T17:00"), Duration.ofMinutes(120)))
          .isEqualTo(kl("2026-12-23T10:00"));
    }

    @Test
    void zeroOrNegativeReturnsStart() {
      var cal = officeHours(Set.of());
      Instant start = kl("2026-12-26T03:00");
      assertThat(cal.add(start, Duration.ZERO)).isEqualTo(start);
      assertThat(cal.add(start, Duration.ofMinutes(-5))).isEqualTo(start);
    }

    @Test
    void keepsSecondPrecision() {
      var cal = officeHours(Set.of());
      assertThat(cal.add(kl("2026-12-21T17:59:30"), Duration.ofSeconds(45)))
          .isEqualTo(kl("2026-12-22T09:00:15"));
    }

    @Test
    void handlesDaylightSavingSpringForward() {
      // 2026-03-08 02:00 New York clocks jump to 03:00. A Sunday-only 01:00-05:00 window is 3h
      // long.
      Map<DayOfWeek, Window> sunday = new EnumMap<>(DayOfWeek.class);
      sunday.put(DayOfWeek.SUNDAY, new Window(LocalTime.of(1, 0), LocalTime.of(5, 0)));
      var cal = new BusinessHoursCalendar(NY, sunday, Set.of());
      Instant open = LocalDateTime.parse("2026-03-08T01:00").atZone(NY).toInstant();
      Instant close = LocalDateTime.parse("2026-03-08T05:00").atZone(NY).toInstant();
      assertThat(cal.between(open, close)).isEqualTo(Duration.ofHours(3));
      assertThat(cal.add(open, Duration.ofHours(3))).isEqualTo(close);
    }

    @Test
    void failsWhenCalendarNeverOpens() {
      Map<DayOfWeek, Window> mondayOnly = new EnumMap<>(DayOfWeek.class);
      mondayOnly.put(DayOfWeek.MONDAY, new Window(LocalTime.of(9, 0), LocalTime.of(10, 0)));
      // A Monday-only calendar where every Monday for years is a holiday never opens.
      var mondays =
          LocalDate.parse("2026-12-21")
              .datesUntil(LocalDate.parse("2038-01-01"), java.time.Period.ofWeeks(1))
              .collect(java.util.stream.Collectors.toSet());
      var cal = new BusinessHoursCalendar(KL, mondayOnly, mondays);
      assertThatThrownBy(() -> cal.add(kl("2026-12-21T08:00"), Duration.ofMinutes(1)))
          .isInstanceOf(IllegalStateException.class);
    }
  }

  @Nested
  @DisplayName("between")
  class Between {

    @ParameterizedTest(name = "{0} -> {1} = {2} min")
    @CsvSource({
      "2026-12-21T10:00, 2026-12-21T11:30, 90",
      "2026-12-21T07:00, 2026-12-21T10:00, 60",
      "2026-12-21T17:00, 2026-12-22T10:00, 120",
      "2026-12-25T17:00, 2026-12-28T10:00, 120",
      "2026-12-26T08:00, 2026-12-27T20:00, 0",
      "2026-12-21T09:00, 2026-12-28T09:00, 2700",
      "2026-12-21T12:00, 2026-12-21T12:00, 0",
      "2026-12-21T12:00, 2026-12-21T11:00, 0",
    })
    void countsWorkingMinutes(String from, String to, long minutes) {
      assertThat(officeHours(Set.of()).between(kl(from), kl(to)))
          .isEqualTo(Duration.ofMinutes(minutes));
    }

    @Test
    void isTheInverseOfAdd() {
      var cal = officeHours(Set.of(LocalDate.parse("2026-12-24")));
      Instant start = kl("2026-12-23T16:20");
      for (long m : new long[] {1, 59, 540, 541, 1000, 5000}) {
        Instant end = cal.add(start, Duration.ofMinutes(m));
        assertThat(cal.between(start, end)).as("%d minutes", m).isEqualTo(Duration.ofMinutes(m));
      }
    }
  }

  @Test
  void isOpenRespectsWindowsAndHolidays() {
    var cal = officeHours(Set.of(LocalDate.parse("2026-12-25")));
    assertThat(cal.isOpen(kl("2026-12-21T09:00"))).isTrue();
    assertThat(cal.isOpen(kl("2026-12-21T18:00"))).isFalse();
    assertThat(cal.isOpen(kl("2026-12-25T12:00"))).isFalse();
    assertThat(cal.isOpen(kl("2026-12-26T12:00"))).isFalse();
  }

  @Test
  void rejectsInvalidConfiguration() {
    assertThatThrownBy(() -> new BusinessHoursCalendar(KL, Map.of(), Set.of()))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Window(LocalTime.of(10, 0), LocalTime.of(9, 0)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void continuousCalendarCountsEveryMinute() {
    SlaCalendar cal = SlaCalendar.continuous();
    Instant start = kl("2026-12-26T23:30");
    assertThat(cal.add(start, Duration.ofMinutes(90))).isEqualTo(kl("2026-12-27T01:00"));
    assertThat(cal.between(start, kl("2026-12-27T01:00"))).isEqualTo(Duration.ofMinutes(90));
    assertThat(cal.between(kl("2026-12-27T01:00"), start)).isEqualTo(Duration.ZERO);
  }
}
