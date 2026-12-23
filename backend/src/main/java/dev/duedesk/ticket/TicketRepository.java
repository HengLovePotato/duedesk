package dev.duedesk.ticket;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository
    extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

  @Override
  @EntityGraph(attributePaths = {"requester", "assignee"})
  Page<Ticket> findAll(Specification<Ticket> spec, Pageable pageable);

  @EntityGraph(attributePaths = {"requester", "assignee"})
  Optional<Ticket> findWithPeopleById(Long id);

  @Query("select t.status as status, count(t) as total from Ticket t group by t.status")
  List<StatusCount> countByStatus();

  long countByAssigneeIsNullAndStatusIn(Collection<TicketStatus> statuses);

  long countByAssigneeIdAndStatusIn(Long assigneeId, Collection<TicketStatus> statuses);

  @Query(
      """
      select count(t) as total,
             coalesce(sum(case when t.firstRespondedAt <= t.firstResponseDueAt then 1 else 0 end), 0)
               as firstResponseMet,
             coalesce(sum(case when t.resolvedAt <= t.resolutionDueAt then 1 else 0 end), 0)
               as resolutionMet
      from Ticket t
      where t.resolvedAt >= :since
      """)
  Compliance complianceSince(@Param("since") Instant since);

  @Query(
      """
      select t.assignee.id as agentId, t.assignee.name as agentName, count(t) as open,
             coalesce(sum(case when t.status in (dev.duedesk.ticket.TicketStatus.NEW, dev.duedesk.ticket.TicketStatus.OPEN) and t.resolutionDueAt <= :now
                               then 1 else 0 end), 0) as overdue
      from Ticket t
      where t.assignee is not null and t.status in (dev.duedesk.ticket.TicketStatus.NEW, dev.duedesk.ticket.TicketStatus.OPEN, dev.duedesk.ticket.TicketStatus.PENDING)
      group by t.assignee.id, t.assignee.name
      order by count(t) desc
      """)
  List<Workload> workload(@Param("now") Instant now);

  @Query(
      "select t from Ticket t where t.status = dev.duedesk.ticket.TicketStatus.RESOLVED and t.resolvedAt <= :cutoff")
  List<Ticket> findResolvedBefore(@Param("cutoff") Instant cutoff);

  interface StatusCount {
    TicketStatus getStatus();

    long getTotal();
  }

  interface Compliance {
    long getTotal();

    long getFirstResponseMet();

    long getResolutionMet();
  }

  interface Workload {
    Long getAgentId();

    String getAgentName();

    long getOpen();

    long getOverdue();
  }
}
