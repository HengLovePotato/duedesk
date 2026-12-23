package dev.duedesk.settings;

import dev.duedesk.calendar.BusinessDay;
import dev.duedesk.calendar.BusinessDayRepository;
import dev.duedesk.calendar.CalendarService;
import dev.duedesk.calendar.Holiday;
import dev.duedesk.calendar.HolidayRepository;
import dev.duedesk.calendar.WorkspaceSettings;
import dev.duedesk.common.ApiException;
import dev.duedesk.settings.SettingsDtos.BusinessDayInput;
import dev.duedesk.settings.SettingsDtos.BusinessDayView;
import dev.duedesk.settings.SettingsDtos.CreateHolidayRequest;
import dev.duedesk.settings.SettingsDtos.HolidayView;
import dev.duedesk.settings.SettingsDtos.SettingsView;
import dev.duedesk.settings.SettingsDtos.SlaPolicyView;
import dev.duedesk.settings.SettingsDtos.UpdateBusinessHoursRequest;
import dev.duedesk.settings.SettingsDtos.UpdateSlaPolicyRequest;
import dev.duedesk.settings.SettingsDtos.UpdateWorkspaceRequest;
import dev.duedesk.settings.SettingsDtos.WorkspaceView;
import dev.duedesk.sla.Priority;
import dev.duedesk.sla.SlaPolicy;
import dev.duedesk.sla.SlaPolicyRepository;
import dev.duedesk.user.User;
import dev.duedesk.user.UserService;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin-managed configuration. Changes apply to tickets created (or re-prioritised) afterwards;
 * existing tickets keep the SLA snapshot they were opened with.
 */
@Service
public class SettingsService {

  private final CalendarService calendarService;
  private final BusinessDayRepository days;
  private final HolidayRepository holidays;
  private final SlaPolicyRepository policies;
  private final Clock clock;

  public SettingsService(
      CalendarService calendarService,
      BusinessDayRepository days,
      HolidayRepository holidays,
      SlaPolicyRepository policies,
      Clock clock) {
    this.calendarService = calendarService;
    this.days = days;
    this.holidays = holidays;
    this.policies = policies;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public SettingsView get(User actor) {
    UserService.requireStaff(actor);
    return new SettingsView(
        WorkspaceView.of(calendarService.settings()),
        days.findAllByOrderByWeekdayAsc().stream().map(BusinessDayView::of).toList(),
        holidays.findAllByOrderByDayAsc().stream().map(HolidayView::of).toList(),
        policies.findAll().stream()
            .sorted(Comparator.comparing(SlaPolicy::getPriority))
            .map(SlaPolicyView::of)
            .toList());
  }

  @Transactional
  public WorkspaceView updateWorkspace(User actor, UpdateWorkspaceRequest req) {
    UserService.requireAdmin(actor);
    try {
      ZoneId.of(req.timeZone());
    } catch (DateTimeException e) {
      throw ApiException.badRequest("invalid_time_zone", "Unknown time zone: " + req.timeZone());
    }
    WorkspaceSettings s = calendarService.settings();
    s.update(
        req.name().trim(),
        req.timeZone(),
        req.atRiskPercent(),
        req.autoCloseDays(),
        clock.instant());
    return WorkspaceView.of(s);
  }

  @Transactional
  public java.util.List<BusinessDayView> updateBusinessHours(
      User actor, UpdateBusinessHoursRequest req) {
    UserService.requireAdmin(actor);
    Set<Integer> seen = new HashSet<>();
    boolean anyOpen = false;
    for (BusinessDayInput d : req.days()) {
      if (!seen.add(d.weekday())) {
        throw ApiException.badRequest("duplicate_weekday", "Each weekday must appear once.");
      }
      if (d.open()) {
        anyOpen = true;
        if (d.openTime() == null || d.closeTime() == null || !d.closeTime().isAfter(d.openTime())) {
          throw ApiException.badRequest(
              "invalid_hours", "Open days need an opening time before the closing time.");
        }
      }
    }
    if (!anyOpen) {
      throw ApiException.badRequest(
          "no_business_hours", "At least one day must be open for business-hours SLAs to work.");
    }
    Map<Short, BusinessDay> existing =
        days.findAll().stream()
            .collect(Collectors.toMap(BusinessDay::getWeekday, Function.identity()));
    for (BusinessDayInput d : req.days()) {
      BusinessDay day = existing.get(d.weekday().shortValue());
      if (d.open()) {
        day.openBetween(d.openTime(), d.closeTime());
      } else {
        day.close();
      }
    }
    days.flush();
    return days.findAllByOrderByWeekdayAsc().stream().map(BusinessDayView::of).toList();
  }

  @Transactional
  public HolidayView addHoliday(User actor, CreateHolidayRequest req) {
    UserService.requireAdmin(actor);
    if (holidays.existsByDay(req.day())) {
      throw ApiException.conflict("holiday_exists", "That date is already a holiday.");
    }
    return HolidayView.of(holidays.save(new Holiday(req.day(), req.name().trim())));
  }

  @Transactional
  public void deleteHoliday(User actor, Long id) {
    UserService.requireAdmin(actor);
    Holiday h = holidays.findById(id).orElseThrow(() -> ApiException.notFound("Holiday"));
    holidays.delete(h);
  }

  @Transactional
  public SlaPolicyView updatePolicy(User actor, Priority priority, UpdateSlaPolicyRequest req) {
    UserService.requireAdmin(actor);
    if (req.resolutionMinutes() < req.firstResponseMinutes()) {
      throw ApiException.badRequest(
          "invalid_targets", "Resolution target cannot be shorter than the first-response target.");
    }
    SlaPolicy p =
        policies.findById(priority).orElseThrow(() -> ApiException.notFound("SLA policy"));
    p.update(
        req.firstResponseMinutes(),
        req.resolutionMinutes(),
        req.businessHoursOnly(),
        clock.instant());
    return SlaPolicyView.of(p);
  }
}
