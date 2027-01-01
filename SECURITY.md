# Security policy

## Supported versions

| Version | Supported |
| --- | --- |
| 0.1.x | Yes |

## Reporting a vulnerability

Please **do not open a public issue**. Report it privately through GitHub's
[security advisories](https://github.com/HengLovePotato/duedesk/security/advisories/new) for this
repository. Include what you found, how to reproduce it, and the impact you expect. You will get a
reply within a few days, and we will agree on a disclosure date once a fix is ready.

## Running Duedesk safely

- Set a long random `JWT_SECRET` (at least 32 bytes; the API refuses shorter ones). Rotating it
  signs everyone out.
- Never enable `SEED_DEMO_DATA` outside a demo: the demo passwords are public.
- Serve the app over HTTPS and keep the API behind the same origin (the bundled nginx config does
  this), so CORS stays closed.
- Use a dedicated database user with access only to the Duedesk database.
- Keep dependencies current; Dependabot opens weekly update PRs.

## Known trade-offs

The web app stores its token in `localStorage` and there is no refresh token or server-side
revocation; deactivating a user takes effect on their next request because the API re-reads the
user every time. See [ADR 0005](docs/adr/0005-stateless-jwt-with-live-user-check.md).
