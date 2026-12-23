package dev.duedesk.settings;

import dev.duedesk.calendar.BusinessDay;
import dev.duedesk.calendar.Holiday;
import dev.duedesk.calendar.WorkspaceSettings;
import dev.duedesk.sla.Priority;
import dev.duedesk.sla.SlaPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class SettingsDtos {

  private SettingsDtos() {}

  public record WorkspaceView(String name, String timeZone, int atRiskPercent, int autoCloseDays) {
    static WorkspaceView of(WorkspaceSettings s) {
      return new WorkspaceView(
          s.getName(), s.getTimeZone(), s.getAtRiskPercent(), s.getAutoCloseDays());
    }
  }

  public record BusinessDayView(
      int weekday, boolean open, LocalTime openTime, LocalTime closeTime) {
    static BusinessDayView of(BusinessDay d) {
      return new BusinessDayView(d.getWeekday(), d.isOpen(), d.getOpenTime(), d.getCloseTime());
    }
  }

  public record HolidayView(Long id, LocalDate day, String name) {
    static HolidayView of(Holiday h) {
      return new HolidayView(h.getId(), h.getDay(), h.getName());
    }
  }

  public record SlaPolicyView(
      Priority priority,
      int firstResponseMinutes,
      int resolutionMinutes,
      boolean businessHoursOnly) {
    static SlaPolicyView of(SlaPolicy p) {
      return new SlaPolicyView(
          p.getPriority(),
          p.getFirstResponseMinutes(),
          p.getResolutionMinutes(),
          p.isBusinessHoursOnly());
    }
  }

  public record SettingsView(
      WorkspaceView workspace,
      List<BusinessDayView> businessHours,
      List<HolidayView> holidays,
      List<SlaPolicyView> slaPolicies) {}

  public record UpdateWorkspaceRequest(
      @NotBlank @Size(max = 100) String name,
      @NotBlank @Size(max = 64) String timeZone,
      @NotNull @Min(5) @Max(90) Integer atRiskPercent,
      @NotNull @Min(1) @Max(90) Integer autoCloseDays) {}

  public record BusinessDayInput(
      @NotNull @Min(1) @Max(7) Integer weekday,
      @NotNull Boolean open,
      LocalTime openTime,
      LocalTime closeTime) {}

  public record UpdateBusinessHoursRequest(
      @NotNull @Size(min = 7, max = 7) List<@Valid BusinessDayInput> days) {}

  public record CreateHolidayRequest(
      @NotNull LocalDate day, @NotBlank @Size(max = 100) String name) {}

  public record UpdateSlaPolicyRequest(
      @NotNull @Min(1) @Max(525_600) Integer firstResponseMinutes,
      @NotNull @Min(1) @Max(525_600) Integer resolutionMinutes,
      @NotNull Boolean businessHoursOnly) {}
}
