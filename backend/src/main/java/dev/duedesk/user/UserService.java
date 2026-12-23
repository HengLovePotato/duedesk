package dev.duedesk.user;

import dev.duedesk.common.ApiException;
import dev.duedesk.user.UserDtos.CreateUserRequest;
import dev.duedesk.user.UserDtos.UpdateUserRequest;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

  private final UserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final Clock clock;

  public UserService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.clock = clock;
  }

  /** Creates a user with a hashed password; emails are unique regardless of case. */
  @Transactional
  public User create(String email, String name, String rawPassword, Role role) {
    String normalized = email.trim().toLowerCase();
    if (users.existsByEmailIgnoreCase(normalized)) {
      throw ApiException.conflict("email_taken", "An account with that email already exists.");
    }
    return users.save(
        new User(
            normalized, name.trim(), passwordEncoder.encode(rawPassword), role, clock.instant()));
  }

  @Transactional(readOnly = true)
  public List<User> list(User actor, boolean staffOnly) {
    requireStaff(actor);
    if (staffOnly || actor.getRole() != Role.ADMIN) {
      return users.findByRoleInOrderByNameAsc(EnumSet.of(Role.ADMIN, Role.AGENT));
    }
    return users.findAllByOrderByRoleAscNameAsc();
  }

  @Transactional
  public User createByAdmin(User actor, CreateUserRequest req) {
    requireAdmin(actor);
    return create(req.email(), req.name(), req.password(), req.role());
  }

  @Transactional
  public User update(User actor, Long id, UpdateUserRequest req) {
    requireAdmin(actor);
    User target = users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
    boolean self = target.getId().equals(actor.getId());
    if (self && req.role() != null && req.role() != Role.ADMIN) {
      throw ApiException.conflict("cannot_demote_self", "You cannot remove your own admin role.");
    }
    if (self && Boolean.FALSE.equals(req.active())) {
      throw ApiException.conflict("cannot_deactivate_self", "You cannot deactivate yourself.");
    }
    if (req.name() != null) {
      target.setName(req.name().trim());
    }
    if (req.role() != null) {
      target.setRole(req.role());
    }
    if (req.active() != null) {
      target.setActive(req.active());
    }
    return target;
  }

  public static void requireStaff(User actor) {
    if (!actor.isStaff()) {
      throw ApiException.forbidden("Only support staff can do that.");
    }
  }

  public static void requireAdmin(User actor) {
    if (actor.getRole() != Role.ADMIN) {
      throw ApiException.forbidden("Only admins can do that.");
    }
  }
}
