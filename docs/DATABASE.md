# Database

Duedesk uses PostgreSQL 16. The schema is owned by **Flyway** migrations in
[`backend/src/main/resources/db/migration`](../backend/src/main/resources/db/migration); Hibernate
only *validates* it at start-up (`ddl-auto: validate`) and never changes it.

## Entity-relationship diagram

<!-- diagram:erd -->
```mermaid
erDiagram
    USERS ||--o{ TICKETS : "requests"
    USERS |o--o{ TICKETS : "is assigned"
    USERS ||--o{ TICKET_COMMENTS : "writes"
    USERS |o--o{ TICKET_EVENTS : "acts in"
    TICKETS ||--o{ TICKET_COMMENTS : "has"
    TICKETS ||--o{ TICKET_EVENTS : "records"
    SLA_POLICIES ||..o{ TICKETS : "snapshotted onto"

    USERS {
        bigint id PK
        varchar email UK "unique on lower(email)"
        varchar name
        varchar password_hash "BCrypt"
        varchar role "ADMIN | AGENT | REQUESTER"
        boolean active
        timestamptz created_at
    }
    TICKETS {
        bigint id PK "starts at 1001"
        varchar subject
        text description
        varchar status "NEW | OPEN | PENDING | RESOLVED | CLOSED"
        varchar priority "URGENT | HIGH | NORMAL | LOW"
        bigint requester_id FK
        bigint assignee_id FK "nullable"
        timestamptz created_at
        timestamptz first_responded_at
        timestamptz resolved_at
        timestamptz closed_at
        int reopened_count
        int sla_first_response_minutes "snapshot"
        int sla_resolution_minutes "snapshot"
        boolean sla_business_hours "snapshot"
        timestamptz first_response_warn_at
        timestamptz first_response_due_at
        timestamptz resolution_warn_at
        timestamptz resolution_due_at
        timestamptz sla_paused_since "null while clock runs"
        bigint sla_paused_seconds
        bigint version "optimistic lock"
    }
    TICKET_COMMENTS {
        bigint id PK
        bigint ticket_id FK
        bigint author_id FK
        text body
        boolean internal
        timestamptz created_at
    }
    TICKET_EVENTS {
        bigint id PK
        bigint ticket_id FK
        bigint actor_id FK "null = system"
        varchar type
        varchar from_value
        varchar to_value
        timestamptz created_at
    }
    SLA_POLICIES {
        varchar priority PK
        int first_response_minutes
        int resolution_minutes
        boolean business_hours_only
    }
    BUSINESS_HOURS {
        smallint weekday PK "1 = Monday"
        boolean is_open
        time open_time
        time close_time
    }
    HOLIDAYS {
        bigint id PK
        date day UK
        varchar name
    }
    WORKSPACE_SETTINGS {
        smallint id PK "always 1"
        varchar name
        varchar time_zone "IANA zone"
        int at_risk_percent
        int auto_close_days
    }
```

<sub>Source: [`erd.mmd`](../docs/diagrams/erd.mmd) · rendered: [`erd.svg`](../docs/diagrams/erd.svg)</sub>
<!-- /diagram -->

## Tables

### `users`

People who can sign in.

| Column | Type | Notes |
| --- | --- | --- |
| `id` | `bigint` identity | Primary key |
| `email` | `varchar(254)` | Stored lower-case; unique on `lower(email)` |
| `name` | `varchar(100)` | Not blank |
| `password_hash` | `varchar(100)` | BCrypt |
| `role` | `varchar(16)` | `ADMIN`, `AGENT` or `REQUESTER` |
| `active` | `boolean` | Inactive users cannot sign in and their tokens stop working |
| `created_at` | `timestamptz` | |

### `tickets`

A support request plus everything needed to evaluate its SLA without other tables.

| Column | Type | Notes |
| --- | --- | --- |
| `id` | `bigint` identity | Starts at **1001** so ticket numbers look like real ones |
| `subject` | `varchar(200)` | Not blank |
| `description` | `text` | 1 to 10,000 characters |
| `status` | `varchar(10)` | `NEW`, `OPEN`, `PENDING`, `RESOLVED`, `CLOSED` |
| `priority` | `varchar(8)` | `URGENT`, `HIGH`, `NORMAL`, `LOW` |
| `requester_id` | `bigint` → `users` | Who the ticket is for |
| `assignee_id` | `bigint` → `users` | Nullable; must be active staff (checked in the service) |
| `created_at`, `updated_at` | `timestamptz` | |
| `first_responded_at` | `timestamptz` | First public staff reply (or resolution) |
| `resolved_at` | `timestamptz` | Set while `RESOLVED` or `CLOSED`; cleared on reopen |
| `closed_at` | `timestamptz` | Set only when `CLOSED` |
| `reopened_count` | `integer` | Times a resolved ticket was reopened |
| `sla_first_response_minutes` | `integer` | **Snapshot** of the policy target |
| `sla_resolution_minutes` | `integer` | **Snapshot** of the policy target |
| `sla_business_hours` | `boolean` | **Snapshot**: business-hours clock or 24/7 |
| `first_response_warn_at`, `first_response_due_at` | `timestamptz` | Stored deadlines |
| `resolution_warn_at`, `resolution_due_at` | `timestamptz` | Stored deadlines, recomputed when a pause ends |
| `sla_paused_since` | `timestamptz` | Non-null exactly while the resolution clock is stopped |
| `sla_paused_seconds` | `bigint` | Working time banked from finished pauses |
| `version` | `bigint` | Optimistic locking (`@Version`) |

### `ticket_comments`

Public replies and internal notes. `internal = true` rows are never returned to requesters.

| Column | Type | Notes |
| --- | --- | --- |
| `id` | `bigint` identity | |
| `ticket_id` | `bigint` → `tickets` | `ON DELETE CASCADE` |
| `author_id` | `bigint` → `users` | |
| `body` | `text` | 1 to 10,000 characters after trimming |
| `internal` | `boolean` | |
| `created_at` | `timestamptz` | |

### `ticket_events`

Append-only audit trail.

| Column | Type | Notes |
| --- | --- | --- |
| `id` | `bigint` identity | |
| `ticket_id` | `bigint` → `tickets` | `ON DELETE CASCADE` |
| `actor_id` | `bigint` → `users` | Null for system actions (auto-close) |
| `type` | `varchar(20)` | `CREATED`, `STATUS_CHANGED`, `ASSIGNED`, `PRIORITY_CHANGED`, `REPLIED`, `NOTE_ADDED` |
| `from_value`, `to_value` | `varchar(100)` | For example `PENDING` → `OPEN`, or old → new assignee name |
| `created_at` | `timestamptz` | |

### Configuration tables

| Table | Shape | Purpose |
| --- | --- | --- |
| `sla_policies` | One row per priority (primary key `priority`) | `first_response_minutes`, `resolution_minutes`, `business_hours_only` |
| `business_hours` | One row per ISO weekday 1–7 | `is_open`, `open_time`, `close_time` (one window per day) |
| `holidays` | One row per date (`day` unique) | Days the business-hours clock skips |
| `workspace_settings` | Exactly one row (`id = 1`) | `name`, `time_zone` (IANA), `at_risk_percent`, `auto_close_days` |

Migration `V2` inserts sensible defaults for all four, so a fresh database works immediately:
Mon–Fri 09:00–18:00 in `Asia/Kuala_Lumpur`, 25 % at-risk threshold, auto-close after 7 days, and
the policies listed in [ARCHITECTURE.md](ARCHITECTURE.md#the-sla-model).

## Constraints

The application enforces the rules first; the database enforces the ones that would corrupt data
if a bug slipped through.

| Constraint | Rule |
| --- | --- |
| `tickets_clock_matches_status` | `sla_paused_since IS NULL` exactly when `status IN ('NEW', 'OPEN')` |
| `tickets_resolved_at_matches_status` | `resolved_at IS NOT NULL` exactly when `RESOLVED` or `CLOSED` |
| `tickets_closed_at_matches_status` | `closed_at IS NOT NULL` exactly when `CLOSED` |
| `tickets_warn_before_due` | Each warn instant is not after its due instant |
| `tickets_status_check`, `tickets_priority_check` | Enumerations |
| `tickets_paused_seconds_non_negative`, `tickets_reopened_non_negative` | Counters never negative |
| `sla_policies_resolution_after_response` | Resolution target ≥ first-response target; first response > 0 |
| `business_hours_times` | Open days have both times with open < close; closed days have neither |
| `workspace_settings_singleton` | Only `id = 1` can exist |
| `workspace_settings_at_risk_range`, `..._auto_close_range` | 5–90 % and 1–90 days |
| `users_role_check`, `users_email_format`, `users_name_not_blank` | Basic hygiene |

An integration test (`TicketApiIT.databaseRejectsInconsistentClockState`) proves that the clock
constraint fires.

## Indexes

| Index | Serves |
| --- | --- |
| `users_email_lower_key` (unique) | Case-insensitive sign-in and duplicate checks |
| `users_role_active_idx` | Staff lists for assignment |
| `tickets_status_idx` | Status counts and status filters |
| `tickets_assignee_status_idx` | "My queue", workload per agent |
| `tickets_requester_created_idx` | A requester's own tickets, newest first |
| `tickets_running_resolution_due_idx` (partial, `status IN ('NEW','OPEN')`) | "Breaching next" and overdue/at-risk resolution filters |
| `tickets_resolved_at_idx` (partial) | 30-day compliance and auto-close |
| `ticket_comments_ticket_created_idx`, `ticket_events_ticket_created_idx` | Loading one ticket's conversation and history in order |

## Migrations

| Version | File | Contents |
| --- | --- | --- |
| V1 | `V1__users.sql` | `users` with role and email constraints |
| V2 | `V2__workspace_calendar_and_sla.sql` | `workspace_settings`, `business_hours`, `holidays`, `sla_policies` and their defaults |
| V3 | `V3__tickets.sql` | `tickets`, `ticket_comments`, `ticket_events`, constraints and indexes |

Rules for new migrations:

- Never edit a migration that has been released; add `V4__...` instead.
- Keep each migration reversible by hand (Flyway Community has no automatic undo) and describe
  the rollback in the pull request.
- Run `./mvnw verify` locally: the integration tests apply every migration to a real database and
  Hibernate validates the result.

## Demo data

With `SEED_DEMO_DATA=true` the API seeds an **empty** database on start-up
(`DemoDataSeeder`): six users, two holidays and 14 tickets for a fictional coffee-roaster chain.
Ticket histories are replayed through the real workflow at back-dated instants measured in
*working* minutes before "now", so whenever you run it the queue shows a mix of on-track, at-risk,
overdue, paused, met and missed timers. The seeder does nothing if any user already exists.
