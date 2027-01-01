<div align="center">

<img src="frontend/public/favicon.svg" alt="Duedesk logo" width="72" />

# Duedesk

**A helpdesk for small teams, with SLA clocks that respect your opening hours.**

[![CI](https://github.com/HengLovePotato/duedesk/actions/workflows/ci.yml/badge.svg)](https://github.com/HengLovePotato/duedesk/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-fca311.svg)](LICENSE)
![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![TypeScript](https://img.shields.io/badge/TypeScript-6-3178C6?logo=typescript&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)

<img src="docs/screenshots/queue.png" alt="Duedesk ticket queue sorted by what breaches first, with reply and resolve SLA badges" width="860" />

</div>

## Why

Small teams (an IT person and two helpers, a clinic's front office, the ops crew of a few shops)
promise things like "we'll reply within four hours". Most simple ticket tools time that promise
on the wall clock, so a ticket raised at 5 pm on Friday shows as breached by Saturday morning, and
the clock keeps running while you wait for the customer to send a photo. The queue fills with
false alarms and the real ones get lost.

Duedesk keeps the promise the way people mean it: **targets count business hours** in your time
zone, **holidays are skipped**, the **resolution clock pauses while you're waiting on the
customer**, and the queue is **sorted by what breaches next**.

## Features

- ⏱️ **Business-hours SLAs** per priority: first response and resolution targets, each on a
  business-hours or 24/7 clock, with weekly opening hours, holidays and an IANA time zone
- ⏸️ **Pause and resume**: *Waiting on customer* and *Resolved* stop the resolution clock; the
  customer's reply resumes it and pushes the due date by exactly the working time paused
- 🚦 **At risk and overdue views**: a ticket is *at risk* once less than 25 % (configurable) of its
  target is left; both are instant filters on the queue and counters on the dashboard
- 🔁 **Clear lifecycle**: New → Open ⇄ Waiting on customer → Resolved → Closed, with reopen on
  reply, auto-close after 7 days (configurable) and a full audit trail
- 💬 **Conversations** with public replies and **internal notes**; reply and change status in
  one step
- 👥 **Three roles**: requesters see only their own tickets; agents work the queue; admins manage
  targets, hours, holidays and people
- 📊 **Dashboard**: what's assigned to me, unassigned, at risk, overdue, what breaches next,
  30-day SLA compliance and team workload
- 🔐 **JWT auth** with BCrypt, role checks re-read from the database on every request, and
  RFC 9457 problem responses
- 📱 **Responsive and accessible**: works on a phone, labelled controls, spoken SLA badges, keyboard
  friendly

## Screenshots

| Dashboard | Ticket |
| --- | --- |
| <img src="docs/screenshots/dashboard.png" alt="Dashboard with at-risk and overdue counts, breaching next, compliance and workload" /> | <img src="docs/screenshots/ticket.png" alt="Ticket waiting on the customer with a paused resolution clock" /> |
| **SLA settings** | **Team** |
| <img src="docs/screenshots/settings.png" alt="SLA targets per priority, business hours and holidays" /> | <img src="docs/screenshots/team.png" alt="Team page with roles and an add-person form" /> |

<p align="center">
  <img src="docs/screenshots/mobile-queue.png" alt="Ticket queue on a phone" width="260" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/login.png" alt="Sign-in page with demo accounts" width="430" />
</p>

## Tech stack

| Layer | Technology |
| --- | --- |
| Frontend | React 19, TypeScript 6, Vite 8, React Router 8, TanStack Query 5, Tailwind CSS 4 |
| Backend | Java 21, Spring Boot 4.2 (Spring MVC, Spring Security 7 OAuth2 resource server, Spring Data JPA / Hibernate 7, Bean Validation, Actuator), springdoc-openapi |
| Database | PostgreSQL 16, Flyway migrations with `CHECK` constraints |
| Auth | HS256 JWT bearer tokens (Nimbus), BCrypt |
| Testing | JUnit 5 + AssertJ (unit), Spring Boot Test + MockMvc against real PostgreSQL (integration), Vitest + Testing Library (web), Playwright with Chrome (end-to-end) |
| Tooling | Maven wrapper, Spotless (google-java-format), `-Werror`, ESLint, Prettier, Docker Compose, GitHub Actions, Dependabot |

## Architecture

The React app talks only to `/api` on its own origin; nginx (or the Vite dev server) proxies to the
Spring Boot API, which owns all rules and the PostgreSQL schema. The lifecycle and the
business-hours arithmetic are plain Java classes with no framework dependencies, so they are fast to
test. SLA deadlines are stored on each ticket, which makes "overdue" and "at risk" simple indexed
queries ([ADR 0003](docs/adr/0003-stored-sla-deadlines.md)).

```mermaid
flowchart LR
    U["Requester / Agent / Admin"] -->|HTTPS| W["Web app<br/>React 19 + Vite, nginx"]
    subgraph API ["API · Spring Boot 4"]
        direction TB
        C["REST controllers<br/>JWT security"] --> TS["TicketService<br/>authz, audit, transactions"]
        TS --> WF["TicketWorkflow<br/>state machine"]
        WF --> SLA["SlaEngine +<br/>BusinessHoursCalendar"]
    end
    W -->|"/api, JSON + JWT"| C
    TS -->|"JPA / JDBC"| D[("PostgreSQL 16")]
```

More in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): C4 context, container and component
diagrams, the SLA model, sequence diagrams, data-flow diagrams, deployment and known limitations.

## Quick start

### With Docker (one command)

```bash
git clone https://github.com/HengLovePotato/duedesk.git
cd duedesk
docker compose up --build
```

Open <http://localhost:8081>. The API (with Swagger UI at <http://localhost:8080/api/docs>) seeds
demo data into the empty database on first start. To start again from scratch:
`docker compose down -v`.

### Local development

Requirements: Java 21, Node 22, PostgreSQL 16.

```bash
# 1. Database (any PostgreSQL 16; these match the defaults in application.yml)
createuser --pwprompt duedesk          # password: duedesk
createdb --owner duedesk duedesk
createdb --owner duedesk duedesk_test  # only needed for ./mvnw verify

# 2. API on http://localhost:8080 (Flyway migrates on start)
cd backend
SEED_DEMO_DATA=true ./mvnw spring-boot:run

# 3. Web app on http://localhost:5173 (proxies /api to :8080)
cd ../frontend
npm ci
npm run dev
```

## Demo accounts

All demo accounts use the password **`duedesk-demo`**. The sign-in page has one-click buttons.

| Role | Email | Name |
| --- | --- | --- |
| Admin | `farah@duedesk.test` | Farah Rahman |
| Agent | `aisha@duedesk.test` | Aisha Karim |
| Agent | `ben@duedesk.test` | Ben Tan |
| Requester | `mei@lantern.test` | Mei Ling (Bangsar outlet) |
| Requester | `raj@lantern.test` | Raj Kumar (Mont Kiara outlet) |
| Requester | `sofia@lantern.test` | Sofia Lim (Roastery) |

The workspace is a fictional coffee-roaster chain with 14 tickets whose histories are back-dated in
working time, so the queue always shows a mix of on-track, at-risk, overdue, paused, met and missed
timers. Demo data is only created when `SEED_DEMO_DATA=true` and the database has no users.

## Configuration

API (environment variables; defaults in [`application.yml`](backend/src/main/resources/application.yml)):

| Variable | Default | Description |
| --- | --- | --- |
| `DATABASE_URL` | `jdbc:postgresql://localhost:5432/duedesk` | JDBC URL |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | `duedesk` / `duedesk` | Database credentials |
| `JWT_SECRET` | dev-only value | HMAC key, **at least 32 bytes**; the API refuses to start with less. Always set it in real deployments. |
| `JWT_TTL` | `PT8H` | Token lifetime (ISO-8601 duration) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Comma-separated origins, only needed when the web app is served from another origin |
| `SEED_DEMO_DATA` | `false` | Seed demo accounts and tickets into an empty database |
| `AUTO_CLOSE_ENABLED` | `true` | Run the auto-close job |
| `AUTO_CLOSE_INTERVAL` | `PT15M` | How often the job runs |
| `PORT` | `8080` | HTTP port |
| `TEST_DATABASE_URL` | `jdbc:postgresql://localhost:5432/duedesk_test` | Database used by the integration tests |

Web app ([`frontend/.env.example`](frontend/.env.example)): `VITE_API_URL` (empty = same origin) and
`API_PROXY_TARGET` (where the dev/preview proxy sends `/api`). Docker Compose
([`.env.example`](.env.example)): `POSTGRES_PASSWORD`, `JWT_SECRET`, `SEED_DEMO_DATA`, `WEB_PORT`,
`API_PORT`.

Business hours, holidays, time zone, SLA targets, the at-risk percentage and auto-close days are
data, edited in the app under **SLA settings**.

## Scripts

| Where | Command | What it does |
| --- | --- | --- |
| `backend/` | `./mvnw spring-boot:run` | Run the API |
| `backend/` | `./mvnw test` | Unit tests (no database needed) |
| `backend/` | `./mvnw verify` | Compile with `-Werror`, unit tests, then integration tests against PostgreSQL |
| `backend/` | `./mvnw spotless:check` / `spotless:apply` | Check / fix Java formatting |
| `backend/` | `./mvnw package -DskipTests` | Build `target/duedesk-api.jar` |
| `frontend/` | `npm run dev` | Vite dev server with `/api` proxy |
| `frontend/` | `npm run build` / `npm run preview` | Type-check and build / serve the build |
| `frontend/` | `npm run lint` · `npm run typecheck` · `npm run format:check` | ESLint · TypeScript · Prettier |
| `frontend/` | `npm test` | Vitest unit and component tests |
| `frontend/` | `npm run e2e` | Playwright smoke journey against a running, seeded stack |
| root | `./scripts/export-openapi.sh` | Save the live OpenAPI spec to `docs/openapi.yaml` |
| root | `python3 scripts/sync-diagrams.py` | Copy `docs/diagrams/*.mmd` into the docs that embed them |

## Project structure

```text
duedesk/
├── backend/                     Spring Boot API (Maven)
│   ├── src/main/java/dev/duedesk/
│   │   ├── auth/                login, register, JWT, CurrentUser
│   │   ├── calendar/            BusinessHoursCalendar, SlaCalendar, hours/holiday entities
│   │   ├── sla/                 SlaEngine, SlaState, SlaPolicy, Priority
│   │   ├── ticket/              Ticket, TicketWorkflow, TicketService, controller, specs, job
│   │   ├── settings/ user/ dashboard/ seed/ config/ common/
│   ├── src/main/resources/      application.yml, db/migration (Flyway V1–V3)
│   └── src/test/java/dev/duedesk/
│       ├── calendar/ sla/ ticket/   unit tests
│       └── api/                     *IT integration tests (MockMvc + PostgreSQL)
├── frontend/                    React app (Vite)
│   ├── src/{api,auth,components,lib,pages,__tests__}
│   ├── e2e/smoke.mjs            Playwright journey
│   └── nginx.conf, Dockerfile
├── docs/                        architecture, API, database, ADRs, diagrams, screenshots
├── scripts/                     export-openapi.sh, sync-diagrams.py
├── .github/                     CI workflow, Dependabot, issue and PR templates
└── docker-compose.yml
```

## Testing

| Suite | Tool | Count | What it covers |
| --- | --- | --- | --- |
| API unit | JUnit 5 | 46 | Business-hours arithmetic (weekends, holidays, DST, inverse checks), SLA states, every lifecycle transition, pause and resume maths |
| API integration | Spring Boot Test + MockMvc, real PostgreSQL | 34 | Auth and token expiry, visibility and role rules, SLA pause/resume end to end with a controllable clock, queue filters, settings, dashboard, auto-close, demo seed, a database constraint |
| Web | Vitest + Testing Library | 33 | API client and errors, formatting, queue views, SLA badges and timer card, reply composer, sign-in page |
| End-to-end | Playwright (Chrome) | 1 journey, 13 checks | Agent, requester and admin flows plus a phone viewport; fails on any console error |

```bash
cd backend && ./mvnw verify
cd frontend && npm run lint && npm run typecheck && npm test
```

CI runs all four suites on every push and pull request, and builds the Docker images. In the
sandbox where 0.1.0 was built, everything except the Docker image build was run locally (Docker
Hub was not reachable there); the `docker` CI job covers it.

## Deployment

Build the two images (`docker compose build`) and run them next to a managed PostgreSQL 16. Set
`DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` and a long random `JWT_SECRET`, leave
`SEED_DEMO_DATA` unset, and route `/api/*` to the API (the provided `nginx.conf` does this). The API
runs migrations on start and exposes `/actuator/health/readiness` for your platform's health check.
See [Deployment](docs/ARCHITECTURE.md#deployment).

## Roadmap

- [ ] Email in and out (reply by email, notifications when a ticket is at risk)
- [ ] Recompute open tickets' deadlines when hours, holidays or targets change
- [ ] Per-customer or per-category SLA policies
- [ ] `HttpOnly` cookie sessions and refresh tokens
- [ ] Canned replies and ticket tags
- [ ] Multiple workspaces per deployment

## Contributing

Contributions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) and the
[Code of Conduct](CODE_OF_CONDUCT.md). Security issues: see [SECURITY.md](SECURITY.md).
Documentation lives in [docs/](docs/README.md); changes are tracked in [CHANGELOG.md](CHANGELOG.md).

## License

[MIT](LICENSE)
