# Contributing to Duedesk

Thanks for helping. This guide covers how to set up, what a good change looks like, and how to
get it merged.

## Set up

Follow the [local development quick start](README.md#local-development). You need Java 21,
Node 22 and PostgreSQL 16 (with a `duedesk_test` database for the integration tests).

## Make a change

1. Open or pick an issue so we agree on the problem before code is written.
2. Branch from `main`: `git switch -c feat/canned-replies`.
3. Keep rules in the right place:
   - lifecycle and SLA maths: `TicketWorkflow`, `SlaEngine`, `BusinessHoursCalendar` (no Spring),
   - authorization, loading, saving, auditing: the `*Service` classes,
   - HTTP shape and validation: controllers and request records.
4. Schema changes go in a **new** Flyway migration (`V4__...sql`); never edit a released one.
5. Add tests at the lowest level that proves the behaviour: unit tests for rules, an `*IT` test for
   anything involving HTTP, security or SQL, a Vitest test for UI logic.
6. Update the docs you touched: README, `docs/`, an ADR if you change a recorded decision, and the
   `Unreleased` section of [CHANGELOG.md](CHANGELOG.md). If you edit a diagram, re-render it and run
   `python3 scripts/sync-diagrams.py`.

## Check before you push

```bash
cd backend  && ./mvnw spotless:apply && ./mvnw verify
cd frontend && npm run format && npm run lint && npm run typecheck && npm test && npm run build
```

UI changes: also run the [end-to-end smoke test](docs/HOW-TO.md#run-the-end-to-end-smoke-test).

## Commit messages

We use [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/):

```text
feat(tickets): let agents merge duplicate tickets
fix(sla): count a holiday that starts at midnight in the workspace zone
docs(adr): record the decision to keep one workspace per deployment
```

Common types: `feat`, `fix`, `refactor`, `test`, `docs`, `build`, `ci`, `chore`. Scopes match the
area (`api`, `web`, `db`, `sla`, `tickets`, `auth`, `settings`, `e2e`).

## Pull requests

Fill in the template, keep the PR focused, and make sure CI is green. A maintainer reviews within a
few days. By contributing you agree that your work is released under the [MIT License](LICENSE) and
that you follow the [Code of Conduct](CODE_OF_CONDUCT.md).
