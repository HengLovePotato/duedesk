# Architecture

This document explains how Duedesk is built and why. It follows the
[C4 model](https://c4model.com/) from the outside in: context, containers, components, then the
flows and cross-cutting concerns that tie them together.

- [Goals and non-goals](#goals-and-non-goals)
- [System context](#system-context)
- [Containers](#containers)
- [API components](#api-components)
- [Frontend structure](#frontend-structure)
- [The SLA model](#the-sla-model)
- [Key flows](#key-flows)
- [Data flow](#data-flow)
- [Cross-cutting concerns](#cross-cutting-concerns)
- [Deployment](#deployment)
- [Known limitations](#known-limitations)

## Goals and non-goals

**Goals**

- Give a small team (two to ten people) one shared queue where the next ticket to work is the one
  closest to breaching its target.
- Make SLA clocks honest: count only opening hours, skip holidays, and stop while the team is
  waiting on the customer.
- Keep requesters' view simple and private: their own tickets, public replies, nothing internal.
- Be easy to run: one `docker compose up`, one database, no message broker or cache.

**Non-goals (for 0.1)**

- Email-in / email-out. Conversations happen in the web app.
- Multiple workspaces (tenants) in one deployment.
- Per-team or per-customer SLA policies; there is one policy per priority.
- Real-time push. Live views poll once a minute, which is accurate enough for minute-level timers.

## System context

Three kinds of people use one system. There are no external systems in 0.1.

<!-- diagram:c4-context -->
```mermaid
flowchart TB
    REQ["<b>Requester</b><br/>[Person]<br/>Raises tickets and replies,<br/>sees only their own tickets"]
    AGT["<b>Agent</b><br/>[Person]<br/>Works the queue against<br/>response and resolution targets"]
    ADM["<b>Admin</b><br/>[Person]<br/>Sets SLA targets, opening<br/>hours, holidays and roles"]

    DD["<b>Duedesk</b><br/>[Software system]<br/>Helpdesk ticketing with SLA<br/>clocks that run in business hours"]

    REQ -- "Raises and follows tickets<br/>[HTTPS]" --> DD
    AGT -- "Replies, assigns, resolves<br/>[HTTPS]" --> DD
    ADM -- "Configures the helpdesk<br/>[HTTPS]" --> DD

    classDef person fill:#14213d,stroke:#14213d,color:#ffffff;
    classDef system fill:#fca311,stroke:#c77d00,color:#14213d;
    class REQ,AGT,ADM person;
    class DD system;
```

<sub>Source: [`c4-context.mmd`](../docs/diagrams/c4-context.mmd) · rendered: [`c4-context.svg`](../docs/diagrams/c4-context.svg)</sub>
<!-- /diagram -->

| Person | Can | Cannot |
| --- | --- | --- |
| **Requester** | Sign up, raise tickets, reply on their own tickets | See other people's tickets, internal notes, the audit trail; change status, priority or assignee |
| **Agent** | Everything a requester can, on every ticket, plus assign, re-prioritise, change status, add internal notes; read settings | Change settings or people |
| **Admin** | Everything an agent can, plus edit SLA policies, business hours, holidays, workspace settings and users | Demote or deactivate themselves |

## Containers

<!-- diagram:c4-container -->
```mermaid
flowchart TB
    USER["<b>Helpdesk user</b><br/>[Person]<br/>Requester, agent or admin"]

    subgraph duedesk ["Duedesk [Software system]"]
        direction TB
        WEB["<b>Web app</b><br/>[Container: React 19, TypeScript, Vite]<br/>Queue, conversations, dashboard<br/>and settings, served by nginx"]
        API["<b>API</b><br/>[Container: Java 21, Spring Boot 4]<br/>REST /api/v1, JWT auth, ticket workflow,<br/>SLA engine, auto-close job"]
        DB[("<b>Database</b><br/>[Container: PostgreSQL 16]<br/>Users, tickets, comments,<br/>events, SLA policies, calendar")]
    end

    USER -- "Uses<br/>[HTTPS]" --> WEB
    WEB -- "JSON over /api<br/>[HTTPS, bearer JWT]" --> API
    API -- "Reads and writes<br/>[JDBC, Flyway migrations]" --> DB

    classDef person fill:#14213d,stroke:#14213d,color:#ffffff;
    classDef container fill:#fff7e6,stroke:#fca311,color:#14213d,stroke-width:2px;
    classDef store fill:#f4f6fb,stroke:#3c4a6e,color:#14213d;
    class USER person;
    class WEB,API container;
    class DB store;
    style duedesk fill:#ffffff,stroke:#7d8bab,stroke-dasharray: 5 5
```

<sub>Source: [`c4-container.mmd`](../docs/diagrams/c4-container.mmd) · rendered: [`c4-container.svg`](../docs/diagrams/c4-container.svg)</sub>
<!-- /diagram -->

| Container | Technology | Responsibility |
| --- | --- | --- |
| Web app | React 19, TypeScript 6, Vite 8, React Router 8, TanStack Query 5, Tailwind CSS 4; served by nginx | All screens. Talks only to `/api` on its own origin. |
| API | Java 21, Spring Boot 4.2 (Spring MVC, Spring Security 7, Spring Data JPA / Hibernate 7), Flyway, springdoc-openapi | REST API under `/api/v1`, authentication, authorization, the ticket workflow, SLA arithmetic, the auto-close job. |
| Database | PostgreSQL 16 | Durable state. Lifecycle invariants are also enforced with `CHECK` constraints. |

The web app and API are separate containers so each can be built, tested and scaled independently,
but in production they share an origin through nginx, which removes CORS from the normal path.

## API components

<!-- diagram:c4-component -->
```mermaid
flowchart TB
    WEB["Web app"]
    DB[("PostgreSQL")]

    subgraph api ["API container (Spring Boot)"]
        direction TB
        SEC["<b>Security filter chain</b><br/>OAuth2 resource server,<br/>HS256 JWT, CORS"]
        CTRL["<b>REST controllers</b><br/>auth, users, tickets,<br/>settings, dashboard"]
        CU["<b>CurrentUser</b><br/>re-reads user each request"]
        TS["<b>TicketService</b><br/>visibility rules, audit trail,<br/>transactions"]
        WF["<b>TicketWorkflow</b><br/>pure state machine,<br/>pause / resume"]
        SLA["<b>SlaEngine + SlaCalendar</b><br/>business-hours arithmetic,<br/>due and warn instants"]
        CAL["<b>CalendarService</b><br/>builds calendar from<br/>hours, holidays, zone"]
        MAP["<b>TicketMapper</b><br/>SLA state and<br/>remaining minutes"]
        SET["<b>SettingsService</b><br/>admin configuration"]
        DASH["<b>DashboardService</b><br/>counts, compliance,<br/>workload"]
        JOB["<b>AutoCloseJob</b><br/>@Scheduled"]
        REPO["<b>Spring Data JPA repositories</b><br/>+ Specifications"]
        ERR["<b>GlobalExceptionHandler</b><br/>RFC 9457 problem details"]
    end

    WEB --> SEC --> CTRL
    CTRL --> CU
    CTRL --> TS
    CTRL --> SET
    CTRL --> DASH
    CTRL -.-> ERR
    TS --> WF --> SLA
    TS --> CAL
    TS --> MAP --> SLA
    DASH --> TS
    JOB --> TS
    SET --> CAL
    TS --> REPO
    SET --> REPO
    DASH --> REPO
    CAL --> REPO
    REPO --> DB

    classDef comp fill:#fff7e6,stroke:#fca311,color:#14213d;
    classDef pure fill:#ecfdf5,stroke:#059669,color:#14213d;
    classDef ext fill:#f4f6fb,stroke:#3c4a6e,color:#14213d;
    class SEC,CTRL,CU,TS,CAL,MAP,SET,DASH,JOB,REPO,ERR comp;
    class WF,SLA pure;
    class WEB,DB ext;
    style api fill:#ffffff,stroke:#7d8bab,stroke-dasharray: 5 5
```

<sub>Source: [`c4-component.mmd`](../docs/diagrams/c4-component.mmd) · rendered: [`c4-component.svg`](../docs/diagrams/c4-component.svg)</sub>
<!-- /diagram -->

The API is a layered Spring application organised **by feature** (`auth`, `user`, `ticket`, `sla`,
`calendar`, `settings`, `dashboard`, `seed`) rather than by layer. Inside the `ticket` feature:

| Component | Kind | What it does |
| --- | --- | --- |
| `TicketController` | Web | Maps HTTP to service calls; validation with Jakarta Bean Validation. |
| `TicketService` | Application service | Transactions, visibility rules, loading and saving, writing the audit trail. |
| `TicketWorkflow` | **Pure domain logic** | The state machine and its SLA side effects. No Spring, no database. |
| `TicketMapper` | Presentation | Evaluates SLA states and remaining working minutes for API views. |
| `TicketSpecifications` | Query | Composable JPA Criteria filters for the queue. |
| `AutoCloseJob` | Scheduler | Every 15 minutes, closes tickets resolved more than *N* days ago. |

Shared building blocks: `SlaEngine` and `SlaCalendar` (pure arithmetic, see below),
`CalendarService` (builds a calendar from the settings tables), `CurrentUser` (resolves the user
behind the bearer token), and `GlobalExceptionHandler` (turns every error into an RFC 9457 problem
document with a stable `code`).

The green boxes in the diagram are framework-free. They hold the rules that matter most and are
covered by fast unit tests (see [ADR 0004](adr/0004-pure-domain-workflow.md)).

## Frontend structure

```text
frontend/src
├── api/          client.ts (fetch wrapper, ApiError), hooks.ts (TanStack Query), types.ts
├── auth/         AuthContext (token + current user), RequireAuth (route guard), useAuth
├── components/   Layout, Badges (status, priority, SLA), SlaTimerCard, Avatar, EmptyState, ...
├── lib/          format.ts (durations, labels), queueViews.ts, sla.ts, errors.ts, demo.ts
├── pages/        Login, Register, Dashboard, Tickets, NewTicket, TicketDetail, Settings, Team, NotFound
└── __tests__/    Vitest + Testing Library
```

- **Server state lives in TanStack Query.** Every ticket mutation returns the full ticket detail,
  which is written straight into the cache; lists and the dashboard are invalidated.
- **Live views poll every 60 seconds** (`refetchInterval`), so countdowns stay current without
  websockets.
- **The URL is the state of the queue** (`?view=overdue&q=printer&sort=newest&page=1`), so views
  can be bookmarked and shared.
- **Role-aware UI, server-enforced rules.** The UI hides what a role cannot do, but every rule is
  enforced again by the API.

## The SLA model

Each ticket is held to two targets from its priority's policy:

| Target | Achieved when | Clock |
| --- | --- | --- |
| **First response** | the first *public* staff reply, or the ticket is resolved | never pauses |
| **Resolution** | the ticket is resolved | runs only while the ticket is `NEW` or `OPEN` |

Each policy says whether its clock counts **business hours** (the workspace's weekly opening hours
in its time zone, minus holidays) or **24/7** time. The defaults:

| Priority | First response | Resolution | Clock |
| --- | --- | --- | --- |
| Urgent | 30 min | 4 h | 24/7 |
| High | 1 h | 8 h | business hours |
| Normal | 4 h | 27 h (3 business days of 9 h) | business hours |
| Low | 8 h | 45 h (5 business days) | business hours |

Three ideas keep this simple and fast (details in [ADR 0003](adr/0003-stored-sla-deadlines.md)):

1. **Targets are snapshotted onto the ticket** when it is created or re-prioritised, so later
   policy edits never rewrite history.
2. **Working time is additive.** If a ticket has been paused for *p* working minutes, its
   resolution is due exactly `target + p` working minutes after creation. The pause is banked in
   `sla_paused_seconds` when the clock resumes, and the due date is recomputed.
3. **Deadlines are stored, not computed per query.** Each ticket stores `*_due_at` and `*_warn_at`
   instants (warn = the moment only `at_risk_percent` of the target is left). "Overdue" and "at risk"
   queues are then plain indexed timestamp comparisons in SQL.

`SlaState` is derived when a ticket is shown: `ON_TRACK`, `AT_RISK`, `OVERDUE`, `PAUSED`, `MET` or
`MISSED`. `remainingMinutes` counts *working* minutes, negative once overdue.

### Ticket lifecycle

<!-- diagram:ticket-state -->
```mermaid
stateDiagram-v2
    direction LR
    [*] --> NEW: ticket raised<br/>(SLA snapshot, deadlines)

    state "Clock running" as running {
        NEW --> OPEN: assigned or<br/>first public reply
    }
    state "Clock paused" as paused {
        PENDING
        RESOLVED
    }

    NEW --> PENDING: agent waits on customer
    NEW --> RESOLVED: agent resolves
    OPEN --> PENDING: agent waits on customer
    OPEN --> RESOLVED: agent resolves
    PENDING --> OPEN: requester replies<br/>or agent reopens
    PENDING --> RESOLVED: agent resolves
    RESOLVED --> OPEN: requester replies<br/>(reopened_count + 1)
    RESOLVED --> CLOSED: agent closes or<br/>auto-close after N days
    CLOSED --> [*]

    note right of paused
        Leaving a paused state adds the
        working time paused to the
        resolution due date.
    end note
```

<sub>Source: [`ticket-state.mmd`](../docs/diagrams/ticket-state.mmd) · rendered: [`ticket-state.svg`](../docs/diagrams/ticket-state.svg)</sub>
<!-- /diagram -->

| From | Allowed to | Side effects |
| --- | --- | --- |
| `NEW` | `OPEN`, `PENDING`, `RESOLVED` | Assigning a `NEW` ticket or replying publicly opens it. |
| `OPEN` | `PENDING`, `RESOLVED` | Leaving the running states starts a pause. |
| `PENDING` | `OPEN`, `RESOLVED` | A requester reply wakes the ticket (`OPEN`) and banks the pause. |
| `RESOLVED` | `OPEN`, `CLOSED` | A requester reply reopens it (`reopened_count + 1`). Auto-closes after `auto_close_days`. |
| `CLOSED` | — | Terminal. Replies are refused with `409 ticket_closed`. |

## Key flows

### Sign in and authenticated requests

<!-- diagram:sequence-auth -->
```mermaid
sequenceDiagram
    autonumber
    actor U as User
    participant W as Web app
    participant S as Security filter chain
    participant A as AuthController / AuthService
    participant DB as PostgreSQL

    U->>W: Email + password
    W->>A: POST /api/v1/auth/login
    Note over W,A: /auth/login and /auth/register are public, everything else needs a token
    A->>DB: SELECT user WHERE lower(email) = ?
    A->>A: BCrypt.matches (dummy hash if unknown email)
    alt wrong password, unknown email or inactive
        A-->>W: 401 problem+json "Email or password is incorrect."
    else valid
        A->>A: Sign HS256 JWT (sub = user id, role, exp = now + 8h)
        A-->>W: 200 { token, expiresAt, user }
        W->>W: Keep token in localStorage
    end

    U->>W: Open the queue
    W->>S: GET /api/v1/tickets (Authorization: Bearer ...)
    S->>S: Verify signature, issuer, expiry
    alt invalid or expired
        S-->>W: 401 problem+json
        W->>W: Clear token, go to /login
    else valid
        S->>A: Request reaches controller
        A->>DB: CurrentUser: SELECT user by id (must be active)
        A-->>W: 200 page of tickets (role-filtered)
    end
```

<sub>Source: [`sequence-auth.mmd`](../docs/diagrams/sequence-auth.mmd) · rendered: [`sequence-auth.svg`](../docs/diagrams/sequence-auth.svg)</sub>
<!-- /diagram -->

### Waiting on the customer pauses the clock

The core flow: an agent replies and parks the ticket, the requester answers the next morning, and
the due date moves by exactly the working time that passed.

<!-- diagram:sequence-pending -->
```mermaid
sequenceDiagram
    autonumber
    actor Ag as Agent
    actor Rq as Requester
    participant API as TicketController / TicketService
    participant WF as TicketWorkflow
    participant CAL as SlaCalendar
    participant DB as PostgreSQL

    Note over Ag,DB: HIGH ticket created Mon 10:00, resolution due Mon 18:00 (8 business hours)
    Ag->>API: POST /tickets/1002/comments {body, status: PENDING} at Mon 12:00
    API->>DB: load ticket (requester, assignee) with version
    API->>WF: recordStaffReply (first response achieved)
    API->>WF: transition(OPEN to PENDING)
    WF->>WF: sla_paused_since = Mon 12:00
    API->>DB: INSERT comment + events, UPDATE ticket (version check)
    API-->>Ag: 201 detail: resolution PAUSED, 360 min left

    Note over Rq,DB: Overnight the clock is stopped and the office is closed
    Rq->>API: POST /tickets/1002/comments {body} at Tue 10:00
    API->>WF: requesterReplied
    WF->>CAL: between(Mon 12:00, Tue 10:00)
    CAL-->>WF: 7 business hours (6h Mon + 1h Tue)
    WF->>WF: paused += 7h, paused_since = null, status = OPEN
    WF->>CAL: add(created, 8h target + 7h paused)
    CAL-->>WF: Tue 16:00 (warn at Tue 14:00)
    API->>DB: INSERT comment + events, UPDATE ticket
    API-->>Rq: 201 detail: resolution ON_TRACK, due Tue 16:00
```

<sub>Source: [`sequence-pending.mmd`](../docs/diagrams/sequence-pending.mmd) · rendered: [`sequence-pending.svg`](../docs/diagrams/sequence-pending.svg)</sub>
<!-- /diagram -->

## Data flow

Level 0 shows Duedesk as one process and what crosses its boundary.

<!-- diagram:dfd-level0 -->
```mermaid
%%{init: {"flowchart": {"nodeSpacing": 60, "rankSpacing": 80}}}%%
flowchart LR
    REQ["<b>Requester</b><br/>outlet manager<br/>or customer"]
    SYS(("<b>0</b><br/>Duedesk<br/>helpdesk"))
    AGT["<b>Agent</b>"]
    ADM["<b>Admin</b>"]

    REQ <-- "<b>in:</b> new tickets, replies<br/><b>out:</b> own tickets, public<br/>replies, SLA status" --> SYS
    SYS <-- "<b>in:</b> replies, notes, status,<br/>assignment, priority<br/><b>out:</b> queue, SLA timers,<br/>dashboard, audit trail" --> AGT
    SYS <-- "<b>in:</b> SLA targets, hours,<br/>holidays, people<br/><b>out:</b> settings, team,<br/>compliance" --> ADM

    classDef ext fill:#eef2ff,stroke:#3c4a6e,color:#14213d;
    classDef proc fill:#fff7e6,stroke:#fca311,color:#14213d,stroke-width:2px;
    class REQ,AGT,ADM ext;
    class SYS proc;
```

<sub>Source: [`dfd-level0.mmd`](../docs/diagrams/dfd-level0.mmd) · rendered: [`dfd-level0.svg`](../docs/diagrams/dfd-level0.svg)</sub>
<!-- /diagram -->

Level 1 breaks it into processes and data stores (the stores are the tables in
[DATABASE.md](DATABASE.md)).

<!-- diagram:dfd-level1 -->
```mermaid
flowchart TB
    REQ["Requester"]
    AGT["Agent / Admin"]

    P1(("1<br/>Authenticate"))
    P2(("2<br/>Raise and<br/>converse"))
    P3(("3<br/>Work ticket<br/>lifecycle"))
    P4(("4<br/>Compute SLA<br/>deadlines"))
    P5(("5<br/>Report queue<br/>health"))
    P6(("6<br/>Configure<br/>calendar and SLAs"))
    P7(("7<br/>Auto-close<br/>job"))

    D1[("D1 users")]
    D2[("D2 tickets")]
    D3[("D3 comments")]
    D4[("D4 events")]
    D5[("D5 sla_policies")]
    D6[("D6 business_hours,<br/>holidays, settings")]

    REQ -- credentials --> P1
    AGT -- credentials --> P1
    P1 <-- "lookup / create" --> D1
    P1 -- "JWT" --> REQ
    P1 -- "JWT" --> AGT

    REQ -- "subject, description, reply" --> P2
    AGT -- "reply or internal note" --> P2
    P2 --> D3
    P2 -- "first reply, wake-up" --> P3

    AGT -- "status, assignee, priority" --> P3
    P3 <--> D2
    P3 --> D4
    P3 -- "pause / resume / re-prioritise" --> P4
    P4 -- "targets" --- D5
    P4 -- "hours, holidays, zone" --- D6
    P4 -- "due + warn instants" --> D2

    D2 --> P5
    P5 -- "dashboard, at-risk and<br/>overdue queues" --> AGT

    AGT -- "admin changes" --> P6
    P6 --> D5
    P6 --> D6

    D6 -- "auto-close days" --> P7
    P7 -- "RESOLVED to CLOSED" --> D2
    P7 --> D4

    classDef ext fill:#eef2ff,stroke:#3c4a6e,color:#14213d;
    classDef proc fill:#fff7e6,stroke:#fca311,color:#14213d,stroke-width:2px;
    classDef store fill:#f4f6fb,stroke:#7d8bab,color:#14213d;
    class REQ,AGT ext;
    class P1,P2,P3,P4,P5,P6,P7 proc;
    class D1,D2,D3,D4,D5,D6 store;
```

<sub>Source: [`dfd-level1.mmd`](../docs/diagrams/dfd-level1.mmd) · rendered: [`dfd-level1.svg`](../docs/diagrams/dfd-level1.svg)</sub>
<!-- /diagram -->

## Cross-cutting concerns

| Concern | Approach |
| --- | --- |
| **Authentication** | Stateless HS256 JWT bearer tokens issued by the API (Spring Security OAuth2 resource server with Nimbus). 8-hour lifetime. BCrypt password hashes. Login compares against a dummy hash for unknown emails so response time does not reveal which emails exist. See [ADR 0005](adr/0005-stateless-jwt-with-live-user-check.md). |
| **Authorization** | Endpoint rules only distinguish public vs. signed in. Role checks live in the services and read the user from the database on every request, so deactivation and role changes apply immediately. Requesters get `404` (not `403`) for other people's tickets so ticket numbers do not leak. |
| **Validation** | Jakarta Bean Validation on request records, then domain checks in services (for example "resolution target must not be shorter than first response"). Field errors come back as an `errors` map. |
| **Errors** | One `GlobalExceptionHandler` renders [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) `application/problem+json` with a stable `code`; the web client turns it into an `ApiError`. Unexpected errors are logged with a stack trace and returned as a generic `500`. |
| **Consistency** | Each command runs in one transaction. Tickets carry a JPA `@Version`; concurrent edits get `409 concurrent_update`. PostgreSQL `CHECK` constraints back up the lifecycle invariants (for example, the clock is paused exactly when the status is not `NEW`/`OPEN`). |
| **Time** | All instants are `timestamptz` / `Instant` in UTC. A single injectable `java.time.Clock` is used everywhere, which lets the integration tests move time forward by hours or days. Business hours are interpreted in the workspace's IANA time zone, so daylight-saving changes are handled. |
| **Audit trail** | Every state change writes a `ticket_events` row (who, what, from, to, when). System actions such as auto-close have a null actor. |
| **API contract** | springdoc-openapi generates OpenAPI 3.1 from the code; a copy is kept in [`openapi.yaml`](openapi.yaml). |
| **Observability** | Spring Boot Actuator health (`/actuator/health`, liveness and readiness probes) and structured application logs for ticket creation and auto-close runs. |
| **Accessibility** | Labelled form controls, visible focus rings, a skip link, `aria-live` status text, SLA badges with spoken labels ("Resolve: 1h 20m over") rather than colour alone. |

## Deployment

<!-- diagram:deployment -->
```mermaid
flowchart LR
    BROWSER["<b>Browser</b><br/>desktop or phone"]

    subgraph host ["Docker host · docker compose"]
        subgraph webc ["web · nginx:1.29-alpine · port 80"]
            PROXY["<b>nginx</b><br/>serves the React build<br/>proxies /api/* to api:8080"]
        end
        subgraph apic ["api · eclipse-temurin:21-jre · port 8080"]
            JAR["<b>duedesk-api.jar</b><br/>Flyway migrates on start<br/>healthcheck /actuator/health"]
        end
        subgraph dbc ["db · postgres:16-alpine · port 5432"]
            PG[("<b>duedesk</b> database<br/>volume db-data")]
        end
    end

    BROWSER -- "HTTP :8081<br/>pages and /api" --> PROXY
    PROXY -- "HTTP<br/>JSON + JWT" --> JAR
    JAR -- "JDBC" --> PG

    classDef box fill:#fff7e6,stroke:#fca311,color:#14213d;
    classDef store fill:#f4f6fb,stroke:#3c4a6e,color:#14213d;
    classDef ext fill:#14213d,stroke:#14213d,color:#ffffff;
    class PROXY,JAR box;
    class PG store;
    class BROWSER ext;
```

<sub>Source: [`deployment.mmd`](../docs/diagrams/deployment.mmd) · rendered: [`deployment.svg`](../docs/diagrams/deployment.svg)</sub>
<!-- /diagram -->

- `docker compose up --build` starts PostgreSQL, the API (which runs Flyway migrations on start)
  and nginx serving the built web app on <http://localhost:8081>.
- The API image is a two-stage build (JDK to build, JRE Alpine to run) and runs as a non-root user
  with a readiness healthcheck; the web container waits for it.
- Configuration is through environment variables only (see the README's configuration table).
- Any platform that runs containers and a managed PostgreSQL fits: set `DATABASE_URL`,
  `DATABASE_USERNAME`, `DATABASE_PASSWORD` and a strong `JWT_SECRET`, and route `/api` to the API.

## Known limitations

- **One workspace per deployment.** There is a single settings row and one set of policies.
- **Paused time and clock changes.** Banked pause time is measured in the clock of the priority at
  the time. If a paused ticket's priority changes between a 24/7 and a business-hours policy, the
  banked minutes are not converted.
- **Settings changes are not retroactive.** New hours, holidays or targets apply to tickets created
  or re-prioritised afterwards; existing tickets keep their snapshot and stored deadlines.
- **Polling, not push.** Two agents editing the same ticket see each other's changes within a
  minute, and a simultaneous edit is rejected with `409` rather than merged.
- **No email.** Requesters must sign in to see replies.
- **Token storage.** The web app keeps the JWT in `localStorage`, which is simple but exposed to
  XSS; there is no refresh token, so users sign in again after 8 hours.
- **Docker images are not built in the development sandbox** that produced 0.1.0 (Docker Hub was
  unreachable there); they are built by the `docker` CI job.
