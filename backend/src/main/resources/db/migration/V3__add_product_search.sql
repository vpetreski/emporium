CREATE EXTENSION IF NOT EXISTS pg_trgm;

ALTER TABLE products
    ADD COLUMN search_vector tsvector GENERATED ALWAYS AS (
        setweight(to_tsvector('simple', sku), 'A')
            || setweight(to_tsvector('english', name), 'A')
            || setweight(to_tsvector('english', category), 'B')
            || setweight(to_tsvector('english', description), 'C')
    ) STORED;

CREATE INDEX products_search_vector_idx ON products USING gin (search_vector);
CREATE INDEX products_name_trgm_idx ON products USING gin (name gin_trgm_ops);
CREATE INDEX products_price_idx ON products (price) WHERE status = 'ACTIVE';
