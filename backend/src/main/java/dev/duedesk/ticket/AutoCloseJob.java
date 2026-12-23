package dev.duedesk.ticket;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Periodically closes tickets that have been resolved for longer than the configured days. */
@Component
@ConditionalOnProperty(
    name = "duedesk.auto-close.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class AutoCloseJob {

  private final TicketService tickets;

  public AutoCloseJob(TicketService tickets) {
    this.tickets = tickets;
  }

  @Scheduled(fixedDelayString = "${duedesk.auto-close.interval:PT15M}", initialDelayString = "PT1M")
  public void run() {
    tickets.autoCloseResolved();
  }
}
