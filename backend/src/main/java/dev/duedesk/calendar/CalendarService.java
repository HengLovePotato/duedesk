package dev.duedesk.calendar;

import dev.duedesk.calendar.BusinessHoursCalendar.Window;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the SLA calendars from the configuration tables. */
@Service
public class CalendarService {

  private final WorkspaceSettingsRepository settings;
  private final BusinessDayRepository days;
  private final HolidayRepository holidays;

  public CalendarService(
      WorkspaceSettingsRepository settings,
      BusinessDayRepository days,
      HolidayRepository holidays) {
    this.settings = settings;
    this.days = days;
    this.holidays = holidays;
  }

  @Transactional(readOnly = true)
  public WorkspaceSettings settings() {
    return settings
        .findById((short) 1)
        .orElseThrow(() -> new IllegalStateException("workspace_settings row is missing"));
  }

  /** The calendar a ticket's timers run on: business hours, or 24/7. */
  @Transactional(readOnly = true)
  public SlaCalendar calendar(boolean businessHoursOnly) {
    return businessHoursOnly ? businessHours() : SlaCalendar.continuous();
  }

  @Transactional(readOnly = true)
  public BusinessHoursCalendar businessHours() {
    Map<DayOfWeek, Window> hours = new EnumMap<>(DayOfWeek.class);
    for (BusinessDay d : days.findAll()) {
      if (d.isOpen()) {
        hours.put(d.dayOfWeek(), new Window(d.getOpenTime(), d.getCloseTime()));
      }
    }
    Set<LocalDate> closed =
        holidays.findAll().stream().map(Holiday::getDay).collect(Collectors.toSet());
    return new BusinessHoursCalendar(ZoneId.of(settings().getTimeZone()), hours, closed);
  }
}
