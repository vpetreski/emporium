CREATE TABLE products (
    id          uuid           PRIMARY KEY,
    sku         varchar(64)    NOT NULL,
    name        varchar(200)   NOT NULL,
    description varchar(2000)  NOT NULL DEFAULT '',
    category    varchar(60)    NOT NULL,
    price       numeric(12, 2) NOT NULL,
    stock       integer        NOT NULL,
    weight_kg   numeric(10, 3),
    status      varchar(16)    NOT NULL DEFAULT 'ACTIVE',
    version     bigint         NOT NULL DEFAULT 0,
    created_at  timestamptz    NOT NULL,
    updated_at  timestamptz    NOT NULL,
    CONSTRAINT products_sku_key UNIQUE (sku),
    CONSTRAINT products_sku_normalised CHECK (sku <> '' AND sku = upper(btrim(sku))),
    CONSTRAINT products_price_non_negative CHECK (price >= 0),
    CONSTRAINT products_stock_non_negative CHECK (stock >= 0),
    CONSTRAINT products_weight_non_negative CHECK (weight_kg >= 0),
    CONSTRAINT products_status_valid CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);

CREATE INDEX products_category_idx ON products (category);
CREATE INDEX products_updated_at_idx ON products (updated_at DESC, id);
