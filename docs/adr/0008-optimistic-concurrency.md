# 8. Optimistic concurrency for catalogue edits

Status: Accepted, 6 November 2026

## Context

Two administrators can open the same product, change different fields and save. Without a check, the second save
silently overwrites the first.

## Decision

- Every product has a `version` that increases on each change.
- `GET /api/v1/products/{id}` returns it as an `ETag` (`"3"`), and every write (`PUT`, archive, restore, `DELETE`)
  must send it back in `If-Match`.
- A missing `If-Match` is refused with `428 Precondition Required`. A stale one is refused with
  `412 Precondition Failed`, code `VERSION_MISMATCH` and the current version, and the UI offers to reload the
  latest data.
- The update itself is a single conditional statement (`... WHERE id = :id AND version = :version`), so the check
  cannot race.
- Deleting a product that appears on an order is refused with `409 PRODUCT_IN_USE`; such products are archived
  instead, which hides them from the shop and keeps order history intact.

## Alternatives considered

- **Last write wins**: simple and wrong for shared data.
- **Pessimistic locks while a form is open**: locks would outlive requests and need expiry.
- **Versions in the request body**: works, but `ETag` and `If-Match` are the standard HTTP mechanism and are
  understood by caches and tools.

## Consequences

Stock changes from checkout also increase the version, so an administrator editing a busy product may need to
reload before saving. This is recorded in [KNOWN_ISSUES.md](../../KNOWN_ISSUES.md).
