# 6. Checkout reserves stock atomically and is idempotent

Status: Accepted, 6 November 2026

## Context

Two shoppers can buy the last unit at the same moment, a shopper can double-click "Pay" or retry after a timeout,
and the payment provider is a remote call that can be slow or fail. Stock must never go negative, a card must not
be charged twice for one intent, and no database transaction should stay open while a payment is in flight.

## Decision

- The browser sends only product ids and quantities. Prices, line totals and the order total are always computed
  on the server. The browser also sends the total it showed the shopper; if prices changed in the meantime the
  checkout fails with `PRICE_CHANGED` and the shopper sees the new quote.
- Checkout runs in three steps:
  1. **Reserve.** In one transaction, each line runs `UPDATE products SET stock = stock - :qty WHERE id = :id AND
     stock >= :qty AND status = 'ACTIVE' RETURNING ...`, in a fixed product id order to avoid deadlocks. The
     order is stored as `PENDING_PAYMENT` with price snapshots, together with the idempotency key.
  2. **Pay.** The payment gateway is called outside any transaction.
  3. **Settle.** In a second transaction the order becomes `PAID`, or `PAYMENT_FAILED` and the reserved stock is
     released.
- The database keeps `CHECK (stock >= 0)` as a last line of defence.
- Every checkout carries an `Idempotency-Key` header. Keys are stored per customer with a SHA-256 fingerprint of
  the request. The same key with the same request returns the original result with `Idempotent-Replayed: true`;
  the same key with a different request is refused (`IDEMPOTENCY_KEY_REUSED`); a key whose checkout is still
  running gets `CHECKOUT_IN_PROGRESS`.
- Card numbers are never stored. Orders keep the card brand and last four digits only.

## Alternatives considered

- **Pessimistic `SELECT ... FOR UPDATE` then update**: correct, but two statements per line and longer lock time
  than a conditional update.
- **Optimistic version checks on products**: correct, but under contention shoppers get retry errors instead of a
  clear "only N left".
- **Holding the transaction open across the payment call**: simplest code, but locks stock rows and a connection
  for the duration of a remote call.
- **Reservations with expiry in a separate table**: needed for long checkouts and carts that hold stock; more
  than this flow requires.

## Consequences

Concurrency tests show that 20 simultaneous buyers of 5 units produce exactly 5 paid orders and stock 0, and that
concurrent requests with the same key create one order. If the process stops between steps 1 and 3, an order
stays `PENDING_PAYMENT` with its stock reserved; a recovery job is listed in [KNOWN_ISSUES.md](../../KNOWN_ISSUES.md).
