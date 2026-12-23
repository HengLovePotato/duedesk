package dev.duedesk.ticket;

import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.Collection;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Composable queue filters. SLA filters are plain timestamp comparisons on stored deadlines. */
final class TicketSpecifications {

  private TicketSpecifications() {}

  static Specification<Ticket> statusIn(Collection<TicketStatus> statuses) {
    return (root, q, cb) -> root.get("status").in(statuses);
  }

  static Specification<Ticket> priorityIn(Collection<dev.duedesk.sla.Priority> priorities) {
    return (root, q, cb) -> root.get("priority").in(priorities);
  }

  static Specification<Ticket> requester(Long userId) {
    return (root, q, cb) -> cb.equal(root.get("requester").get("id"), userId);
  }

  static Specification<Ticket> assignee(Long userId) {
    return (root, q, cb) -> cb.equal(root.get("assignee").get("id"), userId);
  }

  static Specification<Ticket> unassigned() {
    return (root, q, cb) -> cb.isNull(root.get("assignee"));
  }

  /** Subject contains the text, or the text is a ticket number such as "1042" or "#1042". */
  static Specification<Ticket> matches(String text) {
    String trimmed = text.trim();
    String like =
        "%" + trimmed.toLowerCase(Locale.ROOT).replace("%", "\\%").replace("_", "\\_") + "%";
    String digits = trimmed.startsWith("#") ? trimmed.substring(1) : trimmed;
    return (root, q, cb) -> {
      Predicate subject = cb.like(cb.lower(root.get("subject")), like, '\\');
      if (!digits.isEmpty()
          && digits.length() < 18
          && digits.chars().allMatch(Character::isDigit)) {
        return cb.or(subject, cb.equal(root.get("id"), Long.parseLong(digits)));
      }
      return subject;
    };
  }

  /** Any running target is past its due time. */
  static Specification<Ticket> overdue(Instant now) {
    return (root, q, cb) ->
        cb.or(
            cb.and(
                cb.isNull(root.get("firstRespondedAt")),
                cb.lessThanOrEqualTo(root.get("firstResponseDueAt"), now)),
            cb.and(
                root.get("status").in(TicketStatus.NEW, TicketStatus.OPEN),
                cb.lessThanOrEqualTo(root.get("resolutionDueAt"), now)));
  }

  /** Any running target has passed its warning time but is not yet due. */
  static Specification<Ticket> atRisk(Instant now) {
    return (root, q, cb) ->
        cb.or(
            cb.and(
                cb.isNull(root.get("firstRespondedAt")),
                cb.lessThanOrEqualTo(root.get("firstResponseWarnAt"), now),
                cb.greaterThan(root.get("firstResponseDueAt"), now)),
            cb.and(
                root.get("status").in(TicketStatus.NEW, TicketStatus.OPEN),
                cb.lessThanOrEqualTo(root.get("resolutionWarnAt"), now),
                cb.greaterThan(root.get("resolutionDueAt"), now)));
  }
}
