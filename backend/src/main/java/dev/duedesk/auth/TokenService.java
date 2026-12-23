package dev.duedesk.auth;

import dev.duedesk.config.DuedeskProperties;
import dev.duedesk.user.User;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Issues short-lived HS256 access tokens. */
@Service
public class TokenService {

  public static final String ISSUER = "duedesk";

  private final JwtEncoder encoder;
  private final DuedeskProperties properties;
  private final Clock clock;

  public TokenService(JwtEncoder encoder, DuedeskProperties properties, Clock clock) {
    this.encoder = encoder;
    this.properties = properties;
    this.clock = clock;
  }

  public record IssuedToken(String value, Instant expiresAt) {}

  public IssuedToken issue(User user) {
    Instant now = clock.instant();
    Instant expiresAt = now.plus(properties.jwt().ttl());
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(ISSUER)
            .subject(String.valueOf(user.getId()))
            .issuedAt(now)
            .expiresAt(expiresAt)
            .claim("name", user.getName())
            .claim("role", user.getRole().name())
            .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    return new IssuedToken(token, expiresAt);
  }
}
