# Emporium

[![CI](https://github.com/vpetreski/emporium/actions/workflows/ci.yml/badge.svg)](https://github.com/vpetreski/emporium/actions/workflows/ci.yml)

Emporium is a small online shop. Administrators manage a product catalogue by hand or by importing a CSV file;
shoppers search the catalogue, fill a cart and pay with a simulated card payment.

It is a Spring Boot 4 application on Java 25 with PostgreSQL 17, and a React single-page application served by
the same container.

![The shop](docs/images/shop.png)

## Contents

- [Run it](#run-it)
- [What it does](#what-it-does)
- [Approach](#approach)
- [Architecture](#architecture)
- [Decisions](#decisions)
- [Questions for the product owner](#questions-for-the-product-owner)
- [The example CSV file](#the-example-csv-file)
- [API overview](#api-overview)
- [Testing strategy](#testing-strategy)
- [Production next steps](#production-next-steps)
- [Repository layout](#repository-layout)
- [License](#license)

## Run it

You need Docker with Compose v2. Nothing else has to be installed.

```bash
docker compose up --build
```

Open <http://localhost:8080> once the `app` container reports healthy (about a minute on the first build). The
database starts empty; sign in as the administrator and import `samples/products.csv` from the Imports page to
fill the catalogue.

| User | Password | Can |
|---|---|---|
| `admin` | `admin123` | manage products and import CSV files |
| `customer` | `customer123` | check out and see their own orders |

Browsing, search and the cart need no sign-in. Passwords and ports can be changed through the variables in
[`.env.example`](.env.example) (copy it to `.env`).

Test cards for the simulated payment:

| Card number | Result |
|---|---|
| `4242 4242 4242 4242` | approved |
| `4000 0000 0000 0002` | declined |
| `4000 0000 0000 9995` | declined, insufficient funds |

Any future expiry date and any three- or four-digit CVC work. An expired card is declined.

### Make targets

| Command | What it does |
|---|---|
| `make up` | build and start the stack, wait until it is healthy |
| `make down` | stop the stack and keep the data |
| `make clean` | stop the stack and delete the database volume |
| `make test` | backend build and tests, frontend lint, type check and tests |
| `make smoke` | scripted smoke test against the running stack (needs `curl` and `jq`) |
| `make e2e` | Playwright end-to-end tests against the running stack |

### Developing without the container

Backend (JDK 25 and a running Docker daemon for the database container):

```bash
cd backend
./mvnw spring-boot:test-run
```

`spring-boot:test-run` starts the application with a throw-away PostgreSQL container from Testcontainers. To use
your own database instead, set `DATABASE_URL`, `DATABASE_USERNAME` and `DATABASE_PASSWORD` and run
`./mvnw spring-boot:run`.

Frontend (Node 22 or later):

```bash
cd frontend
npm ci
npm run dev
```

Vite serves the UI on <http://localhost:5173> and forwards `/api` to the backend on port 8080. The API is
described at <http://localhost:8080/swagger-ui.html>.

## What it does

- **Catalogue administration.** Create, edit, archive, restore and delete products. Edits are protected against
  lost updates; a product that appears on an order can be archived but not deleted.
- **CSV import.** Upload a file, review a row-by-row report of what will be created, updated, skipped or rejected
  and why, then apply it. Partial mode applies the valid rows; strict mode applies all rows or none. The issue
  list can be downloaded as CSV.
- **Search.** Full-text search over SKU, name, category and description, tolerant of typos in product names, with
  filters for category, price range and availability, and five sort orders.
- **Cart and checkout.** The cart is priced by the server. Checkout reserves stock atomically, takes a simulated
  card payment, and is safe to retry.
- **Orders.** Customers see their order history with the prices they paid.

![The import report](docs/images/import-report.png)

## Approach

I started from the data and the money. Every problem in the example CSV file became a named rule with a test
(see the [data quality report](docs/data-quality-report.md)). Checkout was designed around the two failures that
matter in a shop: selling stock that does not exist and charging a card twice.

The order of work followed the dependencies: shared primitives and the catalogue domain, the schema, security,
the catalogue API, the import pipeline, search, payment and checkout, operations, then the UI, the container and
the end-to-end tests. Each step is a separate commit with its own tests.

Choices were made for clarity over cleverness. The code has one deployable, one database, plain SQL and no
framework magic in the domain, so that every behaviour can be found by reading one module.

## Architecture

```mermaid
flowchart LR
    Browser["Browser<br/>React single-page app"]

    subgraph Container["emporium container"]
        Static["Static UI bundle"]
        subgraph Spring["Spring Boot application"]
            Security["security<br/>session login, CSRF, roles"]
            Catalog["catalog<br/>products, categories, stock"]
            Imports["imports<br/>CSV parsing, validation, jobs"]
            Search["search<br/>full-text and fuzzy search"]
            Ordering["ordering<br/>cart quotes, checkout, orders"]
            Payments["payments<br/>simulated card gateway"]
        end
    end

    DB[("PostgreSQL 17")]

    Browser -->|"HTML, JS"| Static
    Browser -->|"JSON over HTTP"| Security
    Security --> Catalog
    Security --> Imports
    Security --> Search
    Security --> Ordering
    Imports -->|"catalog.api"| Catalog
    Ordering -->|"catalog.api"| Catalog
    Ordering -->|"payments.api"| Payments
    Catalog --> DB
    Imports --> DB
    Search --> DB
    Ordering --> DB
```

The backend is a modular monolith ([ADR 1](docs/adr/0001-modular-monolith.md)). Each module is split into
`domain` (records and value objects with no framework code), `application` (use cases and transactions),
`infrastructure` (JDBC adapters) and `web` (controllers). Modules talk to each other only through an `api`
package, and ArchUnit tests fail the build if that or any other layering rule is broken.

Checkout keeps the payment call outside database transactions ([ADR 6](docs/adr/0006-checkout-consistency-and-idempotency.md)):

```mermaid
sequenceDiagram
    participant UI as Browser
    participant API as Checkout
    participant DB as PostgreSQL
    participant PG as Payment gateway

    UI->>API: POST /api/v1/orders (Idempotency-Key)
    API->>DB: key already used?
    alt same key and same request
        API-->>UI: original result, Idempotent-Replayed: true
    else new key
        API->>DB: transaction 1: reserve stock, store order PENDING_PAYMENT and the key
        API->>PG: authorise the total
        PG-->>API: approved or declined
        API->>DB: transaction 2: PAID, or PAYMENT_FAILED and release stock
        API-->>UI: 201 order, or 402 payment declined
    end
```

Errors use RFC 9457 Problem Details everywhere, with a stable `code` the UI can switch on, field errors when
there are any, and the request id that also appears in the logs:

```json
{
  "type": "urn:emporium:problem:product-not-found",
  "title": "Not Found",
  "status": 404,
  "detail": "Product 00000000-0000-0000-0000-000000000000 does not exist",
  "instance": "/api/v1/products/00000000-0000-0000-0000-000000000000",
  "code": "PRODUCT_NOT_FOUND",
  "requestId": "d47f8634-725f-4ed7-a182-9adfbc7dae33"
}
```

Operations: liveness and readiness probes (readiness includes the database), Prometheus metrics with counters
for orders by outcome and imported rows by outcome, structured JSON logs in the container, an `X-Request-Id` on
every response, and virtual threads for request handling.

## Decisions

Each decision has a short record in [`docs/adr`](docs/adr).

| Decision | Chosen | Main alternatives |
|---|---|---|
| [Structure](docs/adr/0001-modular-monolith.md) | Modular monolith, ports and adapters per module, rules enforced by ArchUnit | Layered packages; microservices; Spring Modulith |
| [Persistence](docs/adr/0002-postgresql-jdbc-flyway.md) | PostgreSQL, plain SQL with `JdbcClient`, Flyway, constraints in the schema | JPA and Hibernate; jOOQ; H2 for tests |
| [Money](docs/adr/0003-money-and-units.md) | `BigDecimal` with scale 2, decimal strings in JSON, one currency | Integer cents; JSR 354 |
| [CSV import](docs/adr/0004-two-step-csv-import.md) | Validate, review, then apply; partial or strict; last duplicate wins | Import directly; reject the whole file; first duplicate wins |
| [Search](docs/adr/0005-search-in-postgresql.md) | PostgreSQL full-text search with trigram typo tolerance | Elasticsearch or OpenSearch; Meilisearch or Typesense |
| [Checkout](docs/adr/0006-checkout-consistency-and-idempotency.md) | Conditional stock updates, payment outside transactions, idempotency keys | `SELECT FOR UPDATE`; one long transaction; reservations with expiry |
| [Authentication](docs/adr/0007-session-authentication.md) | Session cookie, CSRF tokens, two roles | JWT bearer tokens; an external identity provider |
| [Concurrent edits](docs/adr/0008-optimistic-concurrency.md) | Version column exposed as `ETag`, `If-Match` required | Last write wins; pessimistic locks |
| [Packaging](docs/adr/0009-single-image-deployment.md) | One image serves UI and API, Compose adds PostgreSQL | Separate nginx container; buildpacks; native image |

The frontend uses React with TypeScript and Vite, TanStack Query for server state, React Router and Mantine
components. Server state is never copied into local state: the cart stores only product ids and quantities, and
every price on screen comes from the API.

## Questions for the product owner

These questions came up while reading the example file and designing the flows. Each one has the assumption the
current version makes, so the answer changes configuration or a small rule rather than the design.

| Question | Assumption made |
|---|---|
| When a SKU appears more than once in a file, which row is right? | The last occurrence wins; earlier ones are reported as superseded. |
| Is stock in the file an absolute count or a change? | Absolute. Re-importing a file resets stock to the file's values ([known issue](KNOWN_ISSUES.md)). |
| Should a file with some bad rows be imported at all? | Yes by default: valid rows are applied and the rest reported. Strict mode is available. |
| Is a price of 0.00 legitimate? | Yes (free samples, promotions), with a warning on import. |
| What should happen to a product without a category? | It is filed under `Uncategorized` with a warning. |
| Is shipping in scope, and is weight required? | Shipping is not in scope; weight is optional and flagged when missing. |
| Which currencies are sold in? | USD only; a leading `$` in the file is accepted. |
| Can guests check out? | No. Browsing, search and the cart are public; checkout needs a customer account. |
| Should adding to the cart hold stock? | No. Stock is reserved only at checkout. |
| Can a product that has been sold be deleted? | No. It can be archived, which hides it from the shop and keeps order history. |
| May an import bring back an archived product? | No. The row is rejected; restoring is a deliberate action in the UI. |
| Is there a maximum quantity per order line? | 100 units per line. |
| Which languages does search need? | English. |
| Are prices shown with or without tax? | Tax is out of scope; prices are final. |

## The example CSV file

The example catalogue file was downloaded on 6 November 2026 and is kept unmodified, byte for byte, in
[`samples/products.csv`](samples/products.csv).

It has 97 data records (95 with data and 2 empty) and several deliberate problems. Importing it into an empty
catalogue gives:

| Outcome | Rows | Examples |
|---|---:|---|
| Created | 87 | 4 of them with a warning: `$29.99` normalised, a zero price, a missing weight, a missing category |
| Superseded by a later row with the same SKU | 3 | `RS-001` (line 2, replaced by line 36), `BS-021` (lines 11 and 56, replaced by line 89), each with a warning |
| Rejected | 5 | price `free`, stock `-5`, a `<script>` tag as the name, two empty names |
| Skipped | 2 | the empty rows `,,,,,,` |

Importing the same file again changes nothing: all 87 products are reported as unchanged. Text such as
`Robert'); DROP TABLE products;--`, quoted commas, escaped quotes and non-ASCII characters are stored exactly
as written.

The [data quality report](docs/data-quality-report.md) lists every affected line, the outcome and the reason, and
explains each policy. `SampleCatalogImportIT` imports this exact file and asserts all of it.

## API overview

All endpoints are under `/api/v1` and exchange JSON. Amounts are decimal strings. State-changing requests need the
CSRF token from the `XSRF-TOKEN` cookie in an `X-XSRF-TOKEN` header. The full description is served as OpenAPI at
`/v3/api-docs` and browsable at `/swagger-ui.html`.

| Method and path | Access | Purpose |
|---|---|---|
| `GET /auth/session` | public | current user and roles; issues the CSRF cookie |
| `POST /auth/login`, `POST /auth/logout` | public | form login (`username`, `password`) and logout |
| `GET /search/products` | public | search: `q`, `category`, `minPrice`, `maxPrice`, `inStock`, `sort`, `page`, `size` |
| `GET /categories` | public | categories with product counts |
| `GET /products/{id}` | public | one product, with its version as `ETag` |
| `GET /products` | admin | administrative list including archived products: `q`, `status`, `page`, `size` |
| `POST /products` | admin | create a product |
| `PUT /products/{id}` | admin | replace a product; requires `If-Match` |
| `POST /products/{id}/archive`, `POST /products/{id}/restore` | admin | hide from or return to the shop; requires `If-Match` |
| `DELETE /products/{id}` | admin | delete a product that was never ordered; requires `If-Match` |
| `POST /imports` | admin | upload a CSV file (`file`, `strict`) and get the validation report |
| `GET /imports`, `GET /imports/{id}` | admin | import history and one import with its report |
| `POST /imports/{id}/apply` | admin | apply a validated import |
| `GET /imports/{id}/report.csv` | admin | the issue list as CSV |
| `POST /cart/quote` | public | price a cart and report the availability of each line |
| `POST /orders` | customer | check out; requires `Idempotency-Key` |
| `GET /orders`, `GET /orders/{id}` | customer | the customer's own orders |

Operational endpoints: `/actuator/health/liveness`, `/actuator/health/readiness` and `/actuator/prometheus`.

Status codes worth knowing: `400` validation errors with a list of field errors, `402` a declined payment, `404`
unknown resources, `409` conflicts such as a duplicate SKU, insufficient stock, a changed price or a checkout still
in progress, `412` a stale `If-Match`, `413` a file that is too large, `422` an idempotency key reused for a
different request or an import that cannot be applied, `428` a missing `If-Match`.

## Testing strategy

The tests follow the risk. Rules about values and money are unit tests; anything that depends on SQL, transactions
or concurrency runs against a real PostgreSQL in a container; the user journeys run in a real browser against the
real image.

| Suite | Count | Command | What it covers |
|---|---:|---|---|
| Backend unit tests | 103 | `cd backend && ./mvnw test` | value objects, validation messages, the CSV reader, the row parser, duplicate policy, payment rules, order state transitions, request fingerprints, controller mapping, architecture rules |
| Backend integration tests | 55 | `cd backend && ./mvnw verify` | repositories, every API flow, the exact example CSV file, search relevance and typos, checkout with idempotency, 20 buyers racing for 5 units, opposite-order multi-line checkouts, security headers, CSRF, problem responses, the OpenAPI document, UI routing |
| Frontend unit tests | 29 | `cd frontend && npm test` | money formatting, the cart reducer, the API client and CSRF retry, markup rendered as text, the import report, test cards, search parameters |
| Smoke test | 1 script | `./scripts/smoke.sh` | the running container: import, apply, typo search, an approved, a declined and a replayed checkout |
| End-to-end tests | 5 | `cd e2e && npx playwright test` | a purchase with a typo in the search, a declined card, product administration, a conflicting edit, the CSV import in the UI |

`./mvnw verify` also checks formatting with Spotless; `npm run lint` runs ESLint and Prettier. The CI workflow
runs all suites on every push and pull request, then builds the image and runs the smoke and end-to-end tests
against it. The documentation screenshots are taken by an opt-in Playwright spec (`npm run screenshots` in
`e2e`).

## Production next steps

In rough order of value:

1. **Real payments.** A provider integration with its own idempotency keys, 3-D Secure, webhooks for asynchronous
   results, and a recovery job for orders left in `PENDING_PAYMENT`.
2. **Accounts.** An identity provider (OpenID Connect) for customers and staff, registration, and a shared session
   store so the application can run as several instances.
3. **Events.** A transactional outbox for `OrderPlaced`, `OrderPaid` and `CatalogueChanged`, feeding emails,
   fulfilment and a search index.
4. **Inventory as its own concept.** Stock movements with reasons instead of an absolute number, so imports,
   sales and returns cannot overwrite each other.
5. **Commerce basics.** Shipping addresses and rates using product weight, taxes, multiple currencies, discounts.
6. **Search at scale.** OpenSearch or a hosted engine once the catalogue or the relevance requirements outgrow
   PostgreSQL, fed from the outbox.
7. **Imports at scale.** Object storage for uploads, background processing with progress, scheduled feeds.
8. **Hardening.** Rate limiting on login and checkout, account lockout, metrics on an internal port, secrets from
   a vault, dependency and image scanning in CI.
9. **Observability.** Tracing with OpenTelemetry, dashboards and alerts on payment declines, checkout latency and
   import failures.
10. **Performance.** HTTP caching for product reads, a CDN for the static bundle, and load tests for checkout
    under contention.

Current limitations are listed in [KNOWN_ISSUES.md](KNOWN_ISSUES.md).

## Repository layout

```text
backend/            Spring Boot application (Maven wrapper)
  src/main/java/io/emporium/
    catalog/        products, categories, stock
    imports/        CSV reader, row validation, import jobs
    search/         product search
    ordering/       cart quotes, checkout, orders, idempotency
    payments/       payment port and the simulated gateway
    security/       login, CSRF, roles, security headers
    shared/         money, validation, errors, request ids
  src/main/resources/db/migration/   Flyway migrations
frontend/           React application (Vite)
e2e/                Playwright tests
scripts/smoke.sh    smoke test for a running stack
samples/            the example catalogue file
docs/adr/           architecture decision records
docs/               data quality report and screenshots
```

![Product administration](docs/images/admin-products.png)

## License

The code is under the [MIT License](LICENSE). The example catalogue in `samples/` was downloaded, not written for this
project, and is not covered by it.
