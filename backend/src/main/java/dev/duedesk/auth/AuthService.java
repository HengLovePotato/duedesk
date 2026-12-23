package dev.duedesk.auth;

import dev.duedesk.auth.AuthDtos.AuthResponse;
import dev.duedesk.auth.AuthDtos.LoginRequest;
import dev.duedesk.auth.AuthDtos.RegisterRequest;
import dev.duedesk.common.ApiException;
import dev.duedesk.user.Role;
import dev.duedesk.user.User;
import dev.duedesk.user.UserDtos.UserView;
import dev.duedesk.user.UserRepository;
import dev.duedesk.user.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

  private final UserRepository users;
  private final UserService userService;
  private final PasswordEncoder passwordEncoder;
  private final TokenService tokens;

  /** A real hash compared against when the email is unknown, so timing does not reveal accounts. */
  private final String dummyHash;

  public AuthService(
      UserRepository users,
      UserService userService,
      PasswordEncoder passwordEncoder,
      TokenService tokens) {
    this.users = users;
    this.userService = userService;
    this.passwordEncoder = passwordEncoder;
    this.tokens = tokens;
    this.dummyHash = passwordEncoder.encode("duedesk-timing-equalizer");
  }

  /** Self-service sign-up always creates a requester; staff are added by an admin. */
  @Transactional
  public AuthResponse register(RegisterRequest req) {
    User user = userService.create(req.email(), req.name(), req.password(), Role.REQUESTER);
    return respond(user);
  }

  @Transactional(readOnly = true)
  public AuthResponse login(LoginRequest req) {
    User user = users.findByEmailIgnoreCase(req.email().trim()).orElse(null);
    String hash = user == null ? dummyHash : user.getPasswordHash();
    boolean matches = passwordEncoder.matches(req.password(), hash);
    if (user == null || !matches) {
      throw ApiException.unauthorized("Email or password is incorrect.");
    }
    if (!user.isActive()) {
      throw ApiException.unauthorized("Your account has been deactivated.");
    }
    return respond(user);
  }

  private AuthResponse respond(User user) {
    TokenService.IssuedToken token = tokens.issue(user);
    return new AuthResponse(token.value(), token.expiresAt(), UserView.of(user));
  }
}
