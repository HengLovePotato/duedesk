package dev.duedesk.sla;

import java.time.Duration;

/** The response and resolution targets a ticket is held to, plus which clock they run on. */
public record SlaTarget(Duration firstResponse, Duration resolution, boolean businessHoursOnly) {

  public SlaTarget {
    if (firstResponse.isNegative() || firstResponse.isZero()) {
      throw new IllegalArgumentException("firstResponse must be positive");
    }
    if (resolution.compareTo(firstResponse) < 0) {
      throw new IllegalArgumentException("resolution must not be shorter than firstResponse");
    }
  }

  public static SlaTarget ofMinutes(
      long firstResponse, long resolution, boolean businessHoursOnly) {
    return new SlaTarget(
        Duration.ofMinutes(firstResponse), Duration.ofMinutes(resolution), businessHoursOnly);
  }
}
