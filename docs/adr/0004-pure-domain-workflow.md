---
status: accepted
date: 2026-12-24
---

# Keep the ticket workflow and SLA arithmetic framework-free

## Context and Problem Statement

The lifecycle (which status can follow which, when the clock pauses, what counts as a first
response) and the business-hours arithmetic are the heart of Duedesk and the easiest place to
introduce subtle bugs. Where should these rules live?

## Considered Options

* In the JPA entity (rich domain model with entity methods)
* In the Spring `@Service` alongside persistence and authorization
* In plain classes with no framework dependencies, called by the service

## Decision Outcome

Chosen option: "plain classes". `BusinessHoursCalendar`, `SlaEngine` and `TicketWorkflow` take
their inputs (ticket, target, calendar, at-risk percent, *now*) explicitly and return the changes
to record. `TicketService` handles transactions, authorization, loading, saving and the audit trail.
The entity's setters are package-private so only the workflow (same package) can change state.

### Consequences

* Good, because the rules are covered by fast unit tests (calendar edge cases including
  weekends, holidays and a daylight-saving transition; every transition; pause and resume maths)
  that run in well under a second.
* Good, because the demo seeder replays realistic histories through the same workflow, so seeded
  data obeys the same rules (and the database constraints) as real use.
* Neutral, because time is always passed in; the service gets it from an injectable `Clock`, which
  also lets the integration tests move time forward.
* Bad, because there is one more layer to understand than a single service class.
