---
status: accepted
date: 2026-12-24
---

# Record architecture decisions

## Context and Problem Statement

Duedesk is a portfolio project that others may pick up later. Without a record, the reasons behind
choices such as "why are SLA deadlines stored?" get lost and are re-litigated.

## Considered Options

* No formal record; rely on commit messages
* Architecture decision records in the repository (MADR)
* A wiki outside the repository

## Decision Outcome

Chosen option: "Architecture decision records in the repository (MADR)", because they are
versioned with the code, reviewed in pull requests and readable on GitHub.

### Consequences

* Good, because every significant decision has a short, discoverable rationale.
* Bad, because writing them takes a little discipline; the PR template reminds contributors.
