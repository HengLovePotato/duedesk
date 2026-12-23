package dev.duedesk.sla;

/** Where one SLA target stands right now. */
public enum SlaState {
  /** Clock running, plenty of time left. */
  ON_TRACK,
  /** Clock running and the remaining working time is below the at-risk threshold. */
  AT_RISK,
  /** Clock running and the due time has passed. */
  OVERDUE,
  /** Clock stopped while the ticket waits on the requester. */
  PAUSED,
  /** Target achieved on time. */
  MET,
  /** Target achieved, but after the due time. */
  MISSED
}
