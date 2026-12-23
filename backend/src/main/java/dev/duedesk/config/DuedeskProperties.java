package dev.duedesk.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed application settings bound from the {@code duedesk.*} keys. */
@ConfigurationProperties(prefix = "duedesk")
public record DuedeskProperties(Jwt jwt, Cors cors, Seed seed, AutoClose autoClose) {

  public record Jwt(String secret, Duration ttl) {
    public Jwt {
      if (secret == null || secret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32) {
        throw new IllegalArgumentException(
            "duedesk.jwt.secret (JWT_SECRET) must be at least 32 bytes");
      }
      if (ttl == null) {
        ttl = Duration.ofHours(8);
      }
    }
  }

  public record Cors(List<String> allowedOrigins) {}

  public record Seed(boolean enabled) {}

  public record AutoClose(boolean enabled, Duration interval) {}
}
