# Changelog

All notable changes to this project are documented here. The format is based on
[Keep a Changelog 1.1.0](https://keepachangelog.com/en/1.1.0/), and this project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.1.0] - 2026-12-24

### Added

- Ticket queue sorted by what breaches first, with *My queue*, *Unassigned*, *At risk*, *Overdue*,
  *All open*, *Resolved* and *Everything* views, search by subject or ticket number, priority filter
  and sorting.
- First-response and resolution SLA targets per priority, each on a business-hours or 24/7 clock,
  with weekly opening hours, holidays and a workspace time zone.
- Resolution clock that pauses while a ticket waits on the customer or is resolved, and moves the due
  date by the working time paused when it resumes.
- Ticket lifecycle New → Open ⇄ Waiting on customer → Resolved → Closed, reopen on requester
  reply, auto-close after a configurable number of days, and an audit trail of every change.
- Public replies and internal notes, with reply-and-set-status in one step.
- Dashboard with assigned, unassigned, at-risk and overdue counts, the next five breaches, 30-day
  SLA compliance and team workload.
- Admin settings for SLA policies, business hours, holidays, time zone, at-risk threshold and
  auto-close days, and a team page to add people, change roles and deactivate accounts.
- Requester, agent and admin roles; self sign-up creates requesters.
- JWT authentication, RFC 9457 problem responses and an OpenAPI 3.1 description.
- Demo workspace with six accounts and 14 back-dated tickets.
- Docker Compose stack, GitHub Actions CI (API, web, end-to-end and Docker jobs) and Dependabot.
- Documentation: architecture (C4), database, API, tutorial, how-to guides, ADRs and diagrams.

[Unreleased]: https://github.com/HengLovePotato/duedesk/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/HengLovePotato/duedesk/releases/tag/v0.1.0
