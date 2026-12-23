package dev.duedesk.sla;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.duedesk.calendar.BusinessHoursCalendar;
import dev.duedesk.calendar.SlaCalendar;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SlaEngineTest {

  static final ZoneId KL = ZoneId.of("Asia/Kuala_Lumpur");

  static Instant kl(String t) {
    return LocalDateTime.parse(t).atZone(KL).toInstant();
  }

  static SlaCalendar office() {
    Map<DayOfWeek, BusinessHoursCalendar.Window> hours = new EnumMap<>(DayOfWeek.class);
    for (DayOfWeek d : DayOfWeek.values()) {
      if (d.getValue() <= 5) {
        hours.put(d, new BusinessHoursCalendar.Window(LocalTime.of(9, 0), LocalTime.of(18, 0)));
      }
    }
    return new BusinessHoursCalendar(KL, hours, Set.of());
  }

  @Test
  void dueDateExtendsByPausedTime() {
    Instant created = kl("2026-12-21T10:00");
    Duration target = Duration.ofHours(8);
    assertThat(SlaEngine.dueAt(created, target, Duration.ZERO, office()))
        .isEqualTo(kl("2026-12-21T18:00"));
    assertThat(SlaEngine.dueAt(created, target, Duration.ofMinutes(90), office()))
        .isEqualTo(kl("2026-12-22T10:30"));
  }

  @Test
  void warnAtUsesRemainingShareOfTarget() {
    Instant created = kl("2026-12-21T10:00");
    // 25% at risk of 4h => warn after 3h of working time.
    assertThat(SlaEngine.warnAt(created, Duration.ofHours(4), Duration.ZERO, 25, office()))
        .isEqualTo(kl("2026-12-21T13:00"));
    assertThat(
            SlaEngine.warnAt(
                created, Duration.ofHours(4), Duration.ZERO, 25, SlaCalendar.continuous()))
        .isEqualTo(kl("2026-12-21T13:00"));
  }

  @Test
  void warnAtRejectsBadPercent() {
    assertThatThrownBy(
            () ->
                SlaEngine.warnAt(Instant.EPOCH, Duration.ofHours(1), Duration.ZERO, 101, office()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void evaluatesEveryState() {
    Instant warn = kl("2026-12-21T13:00");
    Instant due = kl("2026-12-21T14:00");
    assertThat(SlaEngine.evaluate(due, warn, null, false, kl("2026-12-21T12:59")))
        .isEqualTo(SlaState.ON_TRACK);
    assertThat(SlaEngine.evaluate(due, warn, null, false, warn)).isEqualTo(SlaState.AT_RISK);
    assertThat(SlaEngine.evaluate(due, warn, null, false, due)).isEqualTo(SlaState.OVERDUE);
    assertThat(SlaEngine.evaluate(due, warn, null, true, kl("2026-12-21T15:00")))
        .isEqualTo(SlaState.PAUSED);
    assertThat(SlaEngine.evaluate(due, warn, due, false, kl("2026-12-22T15:00")))
        .isEqualTo(SlaState.MET);
    assertThat(SlaEngine.evaluate(due, warn, due.plusSeconds(1), true, kl("2026-12-22T15:00")))
        .isEqualTo(SlaState.MISSED);
  }

  @Test
  void targetValidation() {
    assertThatThrownBy(() -> SlaTarget.ofMinutes(0, 10, true))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> SlaTarget.ofMinutes(60, 30, true))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(SlaTarget.ofMinutes(30, 30, false).resolution()).isEqualTo(Duration.ofMinutes(30));
  }
}
