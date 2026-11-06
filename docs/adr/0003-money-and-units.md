# 3. Money as exact decimals, in one currency

Status: Accepted, 6 November 2026

## Context

Prices arrive from a CSV file and from forms, are multiplied by quantities and are charged to a card. Binary
floating point cannot represent most cents exactly.

## Decision

- A `Money` value object wraps `BigDecimal` with scale 2. It rejects negative amounts and more than two decimals
  instead of rounding them silently.
- The database stores `numeric(12,2)`.
- The API sends and receives amounts as decimal strings (`"59.99"`), so no JSON client turns them into floats.
- The browser formats those strings with `Intl.NumberFormat` and never does arithmetic on them; totals always come
  from the server.
- The catalogue has one currency, USD, stated in the UI. Weight uses kilograms with up to three decimals.

## Alternatives considered

- **Integer minor units** (cents): exact and compact, but less readable in the API and in SQL for a single
  currency.
- **A money library** (JSR 354): useful with many currencies and rounding rules, unnecessary for one.

## Consequences

Adding currencies later means a currency column on products and orders, prices per currency or an exchange rate
source, and rounding rules per currency.
