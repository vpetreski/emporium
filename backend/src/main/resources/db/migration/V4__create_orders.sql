CREATE TABLE orders (
    id                uuid           PRIMARY KEY,
    customer          varchar(100)   NOT NULL,
    status            varchar(20)    NOT NULL,
    currency          char(3)        NOT NULL DEFAULT 'USD',
    total             numeric(12, 2) NOT NULL,
    card_brand        varchar(20)    NOT NULL,
    card_last_four    char(4)        NOT NULL,
    payment_reference varchar(64),
    failure_reason    varchar(40),
    created_at        timestamptz    NOT NULL,
    updated_at        timestamptz    NOT NULL,
    CONSTRAINT orders_status_valid CHECK (status IN ('PENDING_PAYMENT', 'PAID', 'PAYMENT_FAILED')),
    CONSTRAINT orders_total_non_negative CHECK (total >= 0),
    CONSTRAINT orders_paid_has_reference CHECK (status <> 'PAID' OR payment_reference IS NOT NULL)
);

CREATE INDEX orders_customer_created_at_idx ON orders (customer, created_at DESC);

CREATE TABLE order_lines (
    order_id     uuid           NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    line_number  integer        NOT NULL,
    product_id   uuid           NOT NULL REFERENCES products (id) ON DELETE RESTRICT,
    sku          varchar(64)    NOT NULL,
    product_name varchar(200)   NOT NULL,
    unit_price   numeric(12, 2) NOT NULL,
    quantity     integer        NOT NULL,
    line_total   numeric(12, 2) NOT NULL,
    PRIMARY KEY (order_id, line_number),
    CONSTRAINT order_lines_quantity_positive CHECK (quantity > 0),
    CONSTRAINT order_lines_total_consistent CHECK (line_total = unit_price * quantity)
);

CREATE INDEX order_lines_product_id_idx ON order_lines (product_id);

CREATE TABLE idempotency_keys (
    customer            varchar(100) NOT NULL,
    idempotency_key     varchar(128) NOT NULL,
    request_fingerprint char(64)     NOT NULL,
    order_id            uuid         NOT NULL REFERENCES orders (id),
    created_at          timestamptz  NOT NULL,
    PRIMARY KEY (customer, idempotency_key)
);
