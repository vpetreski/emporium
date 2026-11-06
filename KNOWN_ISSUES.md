# Known issues and limitations

These are deliberate limits of the current version or behaviours found while testing it. Each entry says why it
is acceptable for now and what would fix it.

## Catalogue and imports

- **Re-importing a file restores its stock levels.** Stock in the CSV file is an absolute count. If a product sold
  one unit after an import, importing the same file again reports that product as an update and sets its stock
  back to the value in the file. This was observed with the example file (Running Shoes went from 119 back to
  120). A real feed would either send stock as a delta, carry a timestamp to compare, or leave stock to a
  separate inventory feed. This needs a product owner decision.
- **Stock changes increase the product version.** Checkout changes stock with the same version counter that
  protects administrative edits, so an administrator editing a product that is selling at that moment can get a
  `412 VERSION_MISMATCH` and must reload. Separating inventory from product details, with its own version, would
  remove these conflicts.
- **The first spelling of a category wins.** Categories are matched case-insensitively and with whitespace
  collapsed, and new rows adopt the spelling already in the catalogue. Renaming a category for every product is
  not available yet.
- **Uploaded files are kept in the database.** Each import job stores its file (up to 5 MB) so that it can be
  applied and audited later. There is no retention policy; object storage and a clean-up job would be needed
  for regular large imports.
- **Imports run inside the request.** Validation and application of 10,000 rows take seconds, which is fine for
  this size. Larger files would need a background worker and progress reporting.
- **Rules are checked when rows are read.** Value objects validate data loaded from the database too. If a
  validation rule is tightened later, existing rows that break the new rule will fail to load until a migration
  fixes them. Every rule change therefore needs a data migration in the same release.

## Checkout and payments

- **An order can stay `PENDING_PAYMENT`.** Stock is reserved and the order stored before the payment call, and the
  order is settled afterwards. If the process stops between those steps, the order keeps its reserved stock. A
  scheduled recovery job that checks the payment provider and settles or releases old pending orders is the
  next step.
- **A gateway failure is treated as a decline.** The simulated gateway either approves or declines. With a real
  provider a timeout is ambiguous, because the charge may have succeeded, so the provider's own idempotency keys
  and a status query would be needed before releasing stock.
- **Idempotency keys never expire.** They are stored per customer forever. A retention period (for example 24
  hours, as payment providers use) and a clean-up job would bound the table.
- **Only completed checkouts are replayed.** A key is stored together with its order. A checkout refused before an
  order exists (insufficient stock, a changed price, invalid input) leaves no record, so a retry with the same key
  runs again. This is intended: nothing was charged or reserved.
- **A free order still calls the payment gateway.** An order whose total is 0.00 (for example a free sample)
  still requires a card.
- **No shipping, tax, addresses or emails.** Orders record items, totals and the payment result only.
- **The cart lives in the browser.** It stores product ids and quantities in local storage and is re-priced by the
  server on every view, so it does not follow the shopper across devices.

## Search

- **English only.** Stemming uses PostgreSQL's English configuration, so other languages match only on exact or
  prefix words.
- **Typo tolerance covers product names only**, with a fixed similarity threshold of 0.4. A typo in a description
  or category word is not corrected.

## Security and operations

- **Local users only.** Two users are configured in memory with passwords from the environment. There is no
  registration, password reset or account lockout.
- **Sessions are held in memory.** Running more than one instance requires sticky sessions or a shared session
  store such as Spring Session with Redis or JDBC.
- **The metrics endpoint is public.** `/actuator/prometheus` is open so that a local Prometheus can scrape it. In
  production it belongs on a separate management port or an internal network.
- **No rate limiting.** Login, search and checkout are not throttled at the application level.
- **End-to-end tests leave data behind.** They run against the live stack and create products with unique SKUs.
  `make clean` removes the database volume.
