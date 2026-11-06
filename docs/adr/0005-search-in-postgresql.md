# 5. Search runs in PostgreSQL

Status: Accepted, 6 November 2026

## Context

Shoppers search by product name, SKU, category and description, and they make typos ("blutooth speker"). They
also filter by category, price and availability and sort the results. The catalogue holds hundreds to a few
thousand products.

## Decision

Search uses PostgreSQL itself:

- A `tsvector` column, computed and stored by PostgreSQL whenever a row changes, weights the SKU and name
  highest, then the category, then the description, with English stemming for text and the `simple`
  configuration for SKUs. A GIN index covers it.
- Every search word becomes a prefix term, so partial words match while the user types.
- A trigram index on the name (`pg_trgm`) catches misspellings through word similarity, with a threshold of 0.4
  set for the search transaction only.
- Results are ranked with an exact SKU match first, then by text rank plus trigram similarity. Filters and the
  other sort orders (price, name, newest) are plain SQL on the same query.
- Only active products are searchable. The query is limited to 100 characters and pages to 100 results.

The search module reads the products table through its own port (`ProductSearchIndex`), so it does not depend on
catalogue internals and can be backed by another engine later.

## Alternatives considered

- **Elasticsearch or OpenSearch**: better relevance tuning, synonyms, facets and scale, but another stateful
  service to run, plus an indexing pipeline and eventual consistency between a stock change and the index.
- **Meilisearch or Typesense**: excellent typo tolerance out of the box, with the same synchronisation cost.
- **`LIKE '%term%'`**: no ranking, no typo tolerance and no index use.

## Consequences

Search is always consistent with the catalogue, including stock, and needs no extra infrastructure. Relevance is
good for English product names but not tunable per language. This decision should be revisited when the
catalogue grows into the hundreds of thousands of products or needs synonyms, facets or several languages.
