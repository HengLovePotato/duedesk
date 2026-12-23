# How-to guides

Short recipes for common tasks. Each assumes the stack is running (see the
[README quick start](../README.md#quick-start)).

- [Change the opening hours or time zone](#change-the-opening-hours-or-time-zone)
- [Add a holiday](#add-a-holiday)
- [Change an SLA target](#change-an-sla-target)
- [Add an agent or another admin](#add-an-agent-or-another-admin)
- [Reset the demo data](#reset-the-demo-data)
- [Run the API tests against your own PostgreSQL](#run-the-api-tests-against-your-own-postgresql)
- [Run the end-to-end smoke test](#run-the-end-to-end-smoke-test)
- [Refresh the screenshots](#refresh-the-screenshots)
- [Regenerate the OpenAPI spec](#regenerate-the-openapi-spec)
- [Edit a diagram](#edit-a-diagram)
- [Add a database migration](#add-a-database-migration)

## Change the opening hours or time zone

Sign in as an admin → **SLA settings** → **Business hours**: tick the open days, set the times and
click **Save hours**. The time zone is under **Workspace** (an IANA name such as
`Europe/London`). Or via the API:

```bash
curl -X PUT $API/api/v1/settings/workspace -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Lantern & Co. Support","timeZone":"Europe/London","atRiskPercent":25,"autoCloseDays":7}'
```

New and re-prioritised tickets use the new calendar; existing deadlines are not rewritten.

## Add a holiday

**SLA settings** → **Holidays** → pick a date, give it a name, **Add**. Or
`POST /api/v1/settings/holidays` with `{"day":"2027-02-06","name":"Lunar New Year"}`.

## Change an SLA target

**SLA settings** → **Targets by priority**. Values are minutes of working time; the hint beside
each field shows the hours. Untick **Business hours** for a 24/7 clock. Resolution must be at least
as long as first response.

## Add an agent or another admin

Admins: **Team** → **Add someone** with a role. People who sign up themselves are always
requesters; promote them on the same page. Deactivating someone signs them out on their next
request.

## Reset the demo data

The seeder only runs on an empty database:

```bash
docker compose down -v        # drops the db-data volume
docker compose up --build
```

Locally: drop and recreate the `duedesk` database, then start the API with `SEED_DEMO_DATA=true`.

## Run the API tests against your own PostgreSQL

The integration tests use a real database (no mocks, no in-memory substitute):

```bash
createdb duedesk_test
cd backend
TEST_DATABASE_URL=jdbc:postgresql://localhost:5432/duedesk_test \
DATABASE_USERNAME=duedesk DATABASE_PASSWORD=duedesk ./mvnw verify
```

`./mvnw test` runs only the unit tests and needs no database.

## Run the end-to-end smoke test

With the API seeded and the web app running (for example `npm run build && npx vite preview`):

```bash
cd frontend
BASE_URL=http://localhost:4173 CHROME_PATH=/usr/bin/google-chrome npm run e2e
```

It signs in as an agent, a requester and an admin, works a ticket, checks a phone-sized viewport,
and fails on any browser console error. It uses `playwright-core` with an installed Chrome, so no
browser download is needed. Run it against fresh demo data for the most predictable result.

## Refresh the screenshots

```bash
cd frontend
SCREENSHOT_DIR=../docs/screenshots BASE_URL=http://localhost:4173 npm run e2e
```

## Regenerate the OpenAPI spec

```bash
./scripts/export-openapi.sh            # API_URL defaults to http://localhost:8080
```

## Edit a diagram

1. Edit `docs/diagrams/<name>.mmd`.
2. Render it: `npx -p @mermaid-js/mermaid-cli mmdc -i docs/diagrams/<name>.mmd -o docs/diagrams/<name>.svg -b white -t neutral`
3. Copy it into the docs that embed it: `python3 scripts/sync-diagrams.py`
   (`--check` reports stale docs without changing them).

## Add a database migration

Create `backend/src/main/resources/db/migration/V4__short_description.sql`, update the matching
entity, and run `./mvnw verify`: Flyway applies it in the tests and Hibernate validates the
entities against it. Never edit a released migration. See [DATABASE.md](DATABASE.md#migrations).
