package dev.duedesk.user;

import dev.duedesk.auth.CurrentUser;
import dev.duedesk.user.UserDtos.CreateUserRequest;
import dev.duedesk.user.UserDtos.UpdateUserRequest;
import dev.duedesk.user.UserDtos.UserView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "Team members and requesters")
public class UserController {

  private final UserService userService;
  private final CurrentUser currentUser;

  public UserController(UserService userService, CurrentUser currentUser) {
    this.userService = userService;
    this.currentUser = currentUser;
  }

  @GetMapping
  @Operation(summary = "List users. Staff see the team; admins can list everyone.")
  public List<UserView> list(@RequestParam(defaultValue = "true") boolean staffOnly) {
    return userService.list(currentUser.require(), staffOnly).stream().map(UserView::of).toList();
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Create a user with any role (admin only)")
  public UserView create(@Valid @RequestBody CreateUserRequest request) {
    return UserView.of(userService.createByAdmin(currentUser.require(), request));
  }

  @PatchMapping("/{id}")
  @Operation(summary = "Rename, change role, or (de)activate a user (admin only)")
  public UserView update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request) {
    return UserView.of(userService.update(currentUser.require(), id, request));
  }
}
