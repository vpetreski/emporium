# 2. PostgreSQL with plain SQL through JdbcClient and Flyway

Status: Accepted, 6 November 2026

## Context

The application needs transactions, constraints that protect stock, full-text and fuzzy search, and JSON storage
for import reports. The schema must be reproducible on every machine and in CI.

## Decision

- PostgreSQL 17 is the only data store.
- Flyway migrations in `backend/src/main/resources/db/migration` own the schema.
- Repositories use Spring's `JdbcClient` with hand-written SQL and explicit row mappers. There is no JPA.
- Integrity rules live in the database as well as in the domain: unique SKUs, `CHECK (stock >= 0)`, price and
  weight ranges, a restrictive foreign key from order lines to products, and a line total consistency check.
- Integration tests run against a real PostgreSQL container through Testcontainers.

## Alternatives considered

- **JPA with Hibernate**: less mapping code, but the important queries here (conditional stock updates with
  `RETURNING`, `tsvector` ranking, trigram similarity, `ON CONFLICT`) are SQL anyway, and lazy loading and dirty
  checking would hide what each request does.
- **jOOQ**: type-safe SQL, but it adds code generation to the build for a schema of five tables.
- **H2 for tests**: faster to start, but it does not support the PostgreSQL features the application depends on.

## Consequences

Every query is visible and reviewable. Mapping code is written by hand and covered by repository integration
tests. Schema changes always go through a new migration.
