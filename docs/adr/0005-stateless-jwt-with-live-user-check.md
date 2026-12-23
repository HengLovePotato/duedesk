---
status: accepted
date: 2026-12-24
---

# Stateless JWT with a per-request user check

## Context and Problem Statement

The API is used by a single-page app and could later be used by scripts or integrations. How
should requests be authenticated, and how quickly must role changes and deactivation take effect?

## Decision Drivers

* No server-side session store to run
* A deactivated agent must lose access immediately, not when a token expires
* Use maintained building blocks rather than hand-rolled token parsing

## Considered Options

* Server sessions with cookies (Spring Session)
* Stateless JWTs only, trusting the role claim until expiry
* Stateless JWTs for identity, plus loading the user from the database on every request

## Decision Outcome

Chosen option: "JWT for identity plus a per-request user check". The API signs HS256 tokens with
`JWT_SECRET` (minimum 32 bytes, checked at start-up) using Spring Security's Nimbus encoder, and
validates them with the OAuth2 resource-server support (signature, issuer, expiry against the
injected clock). `CurrentUser` then loads the user by the token's subject and rejects inactive
users; services read the role from that row, not from the token.

### Consequences

* Good, because there is no session state, and one indexed primary-key lookup per request keeps
  role changes and deactivation immediate.
* Good, because errors are uniform `401`/`403` problem documents from custom entry points.
* Bad, because there is no refresh token or revocation list; users sign in again after 8 hours.
* Bad, because the web app stores the token in `localStorage`, which XSS could read. Moving to an
  `HttpOnly` cookie is on the roadmap.
