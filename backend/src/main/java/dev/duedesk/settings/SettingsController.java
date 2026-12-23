package dev.duedesk.settings;

import dev.duedesk.auth.CurrentUser;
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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/settings")
@Tag(name = "Settings", description = "Workspace, business hours, holidays and SLA policies")
public class SettingsController {

  private final SettingsService settings;
  private final CurrentUser currentUser;

  public SettingsController(SettingsService settings, CurrentUser currentUser) {
    this.settings = settings;
    this.currentUser = currentUser;
  }

  @GetMapping
  @Operation(summary = "All settings (staff)")
  public SettingsView get() {
    return settings.get(currentUser.require());
  }

  @PutMapping("/workspace")
  @Operation(summary = "Update name, time zone, at-risk threshold and auto-close days (admin)")
  public WorkspaceView updateWorkspace(@Valid @RequestBody UpdateWorkspaceRequest request) {
    return settings.updateWorkspace(currentUser.require(), request);
  }

  @PutMapping("/business-hours")
  @Operation(summary = "Replace the weekly opening hours; send all seven days (admin)")
  public List<BusinessDayView> updateBusinessHours(
      @Valid @RequestBody UpdateBusinessHoursRequest request) {
    return settings.updateBusinessHours(currentUser.require(), request);
  }

  @PostMapping("/holidays")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Add a holiday (admin)")
  public HolidayView addHoliday(@Valid @RequestBody CreateHolidayRequest request) {
    return settings.addHoliday(currentUser.require(), request);
  }

  @DeleteMapping("/holidays/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Remove a holiday (admin)")
  public void deleteHoliday(@PathVariable Long id) {
    settings.deleteHoliday(currentUser.require(), id);
  }

  @PutMapping("/sla-policies/{priority}")
  @Operation(summary = "Change the targets for one priority (admin)")
  public SlaPolicyView updatePolicy(
      @PathVariable Priority priority, @Valid @RequestBody UpdateSlaPolicyRequest request) {
    return settings.updatePolicy(currentUser.require(), priority, request);
  }
}
