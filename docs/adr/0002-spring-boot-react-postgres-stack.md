---
status: accepted
date: 2026-12-24
---

# Spring Boot 4 + React + PostgreSQL stack

## Context and Problem Statement

Duedesk needs a typed backend with strong transaction and validation support, a responsive web
UI and a relational database for tickets, conversations and audit history. The project brief asks
for a non-JavaScript backend with a React or HTMX frontend and PostgreSQL.

## Decision Drivers

* Mature transaction handling, validation and security for a business application
* A large ecosystem for persistence and migrations
* Good fit for small-business teams who may already run Java services
* Toolchain available in the environment the project was built in

## Considered Options

* Go (chi + sqlc + pgx + goose) with React
* Java 21 + Spring Boot 4 (Spring MVC, Data JPA, Security, Flyway) with React
* Ruby on Rails 7 with Hotwire
* Rust (axum + sqlx) with React

## Decision Outcome

Chosen option: "Java 21 + Spring Boot 4 with React", because it covers every driver with
first-party modules (Spring Security's OAuth2 resource server for JWT, Bean Validation, Data JPA
Specifications for composable queue filters, Flyway, Actuator, springdoc for OpenAPI).

Go was the first candidate, but its module proxy could not be reached from the build environment,
and RubyGems was blocked as well; Maven Central and npm were available. Rust was ruled out for
build times in a project this size.

The frontend is React 19 + TypeScript + Vite with TanStack Query for server state and Tailwind CSS 4.

### Consequences

* Good, because the domain rules can be expressed as plain Java with records and enums, and tested
  without Spring (see ADR 0004).
* Good, because Hibernate's `validate` mode catches drift between entities and migrations at start-up.
* Bad, because the JVM image is larger and slower to start than a Go binary.
* Bad, because Spring Boot 4 ships Jackson 3, which rejects missing primitive fields; request records
  use wrapper types for optional flags.
