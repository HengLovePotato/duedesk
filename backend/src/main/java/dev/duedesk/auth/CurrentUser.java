package dev.duedesk.auth;

import dev.duedesk.common.ApiException;
import dev.duedesk.user.User;
import dev.duedesk.user.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Resolves the signed-in user from the bearer token on every request. The user is re-read from the
 * database so deactivation and role changes take effect immediately, not when the token expires.
 */
@Component
public class CurrentUser {

  private final UserRepository users;

  public CurrentUser(UserRepository users) {
    this.users = users;
  }

  public User require() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
      throw ApiException.unauthorized("Sign in to continue.");
    }
    long id;
    try {
      id = Long.parseLong(jwt.getSubject());
    } catch (NumberFormatException e) {
      throw ApiException.unauthorized("Invalid token subject.");
    }
    return users
        .findById(id)
        .filter(User::isActive)
        .orElseThrow(() -> ApiException.unauthorized("Your account is not active."));
  }
}
