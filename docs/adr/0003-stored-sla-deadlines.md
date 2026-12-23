---
status: accepted
date: 2026-12-24
---

# Snapshot SLA targets and store computed deadlines on tickets

## Context and Problem Statement

Every queue view needs to know which tickets are overdue or at risk *right now*, sorted by what
breaches first. Deadlines depend on business hours, holidays, the workspace time zone, the
priority's policy, and how long the ticket has spent waiting on the customer. How should Duedesk
compute and query them?

## Decision Drivers

* Queue filters ("overdue", "at risk") must be fast and paginate correctly in SQL
* Changing a policy or the opening hours must not silently rewrite the history of old tickets
* The rules must be easy to test

## Considered Options

* Compute every deadline on read from the policy, calendar and event history
* Store a snapshot of the targets and concrete due/warn instants on each ticket, recomputed on events
* Run a background job that marks tickets as at risk / breached

## Decision Outcome

Chosen option: "Store a snapshot and concrete instants", because:

* Working time is additive, so a ticket paused for *p* working minutes is due exactly
  `target + p` working minutes after creation. The pause is banked in `sla_paused_seconds` when the
  clock resumes; only creation, re-prioritisation and resuming recompute deadlines.
* With `first_response_due_at`, `first_response_warn_at`, `resolution_due_at` and
  `resolution_warn_at` stored, "overdue" is `due_at <= now` and "at risk" is
  `warn_at <= now < due_at`: plain indexed comparisons that sort and paginate in PostgreSQL.
* The snapshot (`sla_*_minutes`, `sla_business_hours`) keeps old tickets measured against the
  promise made when they were opened.

### Consequences

* Good, because queue queries need no calendar logic and use a partial index on running tickets.
* Good, because the state shown to users (`SlaState`) is a pure function of stored instants and now.
* Bad, because changes to hours, holidays or the at-risk percentage apply only to tickets created or
  re-prioritised afterwards. This is documented as a known limitation.
* Bad, because pause time is measured in the clock of the priority at the time; switching a paused
  ticket between a 24/7 and a business-hours priority does not convert banked minutes.

## Pros and Cons of the Options

### Compute on read

* Good, because settings changes apply everywhere instantly.
* Bad, because filtering "at risk" means loading every running ticket and evaluating it in Java,
  which breaks database pagination and gets slower as the queue grows.

### Background job

* Good, because it can also send notifications later.
* Bad, because flags are only as fresh as the last run, and it adds moving parts.
