package dev.duedesk.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class UserDtos {

  private UserDtos() {}

  /** Public view of a user. */
  public record UserView(
      Long id, String email, String name, Role role, boolean active, Instant createdAt) {
    public static UserView of(User u) {
      return new UserView(
          u.getId(), u.getEmail(), u.getName(), u.getRole(), u.isActive(), u.getCreatedAt());
    }
  }

  /** Minimal reference used inside other resources. */
  public record UserRef(Long id, String name) {
    public static UserRef of(User u) {
      return u == null ? null : new UserRef(u.getId(), u.getName());
    }
  }

  public record CreateUserRequest(
      @NotBlank @Email @Size(max = 254) String email,
      @NotBlank @Size(max = 100) String name,
      @NotBlank @Size(min = 8, max = 72) String password,
      @NotNull Role role) {}

  public record UpdateUserRequest(
      @Size(min = 1, max = 100) String name, Role role, Boolean active) {}
}
