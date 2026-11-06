package io.emporium.search.infrastructure;

import io.emporium.search.domain.ProductHit;
import io.emporium.search.domain.ProductSearchIndex;
import io.emporium.search.domain.SearchCriteria;
import io.emporium.shared.domain.Money;
import io.emporium.shared.domain.Page;
import io.emporium.shared.infrastructure.LikePatterns;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PostgresProductSearch implements ProductSearchIndex {

    private static final String MATCHES_TEXT = """
             AND (p.search_vector @@ to_tsquery('english', :tsQuery)
                  OR CAST(:text AS text) <% p.name
                  OR p.sku LIKE :skuPrefix)
            """;

    private static final String RELEVANCE = """
            (p.sku = :exactSku) DESC,
            ts_rank_cd(p.search_vector, to_tsquery('english', :tsQuery))
                + word_similarity(CAST(:text AS text), p.name) DESC,
            p.name, p.id
            """;

    private static final String FUZZY_THRESHOLD = "0.4";

    private final JdbcClient jdbc;

    PostgresProductSearch(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Page<ProductHit> search(SearchCriteria criteria) {
        StringBuilder where = new StringBuilder(" WHERE p.status = 'ACTIVE'");
        Map<String, Object> params = new HashMap<>();
        if (criteria.hasText()) {
            jdbc.sql("SELECT set_config('pg_trgm.word_similarity_threshold', :threshold, true)")
                    .param("threshold", FUZZY_THRESHOLD)
                    .query(String.class)
                    .single();
            where.append(MATCHES_TEXT);
            params.put(
                    "tsQuery",
                    criteria.terms().stream().map(term -> term + ":*").collect(Collectors.joining(" & ")));
            params.put("text", criteria.text());
            params.put("exactSku", criteria.text().toUpperCase(Locale.ROOT));
            params.put("skuPrefix", LikePatterns.startsWith(criteria.text().toUpperCase(Locale.ROOT)));
        }
        if (criteria.category() != null) {
            where.append(" AND lower(p.category) = lower(:category)");
            params.put("category", criteria.category());
        }
        if (criteria.minPrice() != null) {
            where.append(" AND p.price >= :minPrice");
            params.put("minPrice", criteria.minPrice().amount());
        }
        if (criteria.maxPrice() != null) {
            where.append(" AND p.price <= :maxPrice");
            params.put("maxPrice", criteria.maxPrice().amount());
        }
        if (criteria.inStockOnly()) {
            where.append(" AND p.stock > 0");
        }
        long total = jdbc.sql("SELECT count(*) FROM products p" + where)
                .params(params)
                .query(Long.class)
                .single();
        List<ProductHit> hits = jdbc.sql("SELECT p.id, p.sku, p.name, p.description, p.category, p.price, p.stock"
                        + " FROM products p" + where + " ORDER BY " + orderBy(criteria)
                        + " LIMIT :limit OFFSET :offset")
                .params(params)
                .param("limit", criteria.page().size())
                .param("offset", criteria.page().offset())
                .query(PostgresProductSearch::hit)
                .list();
        return Page.of(hits, criteria.page(), total);
    }

    private static String orderBy(SearchCriteria criteria) {
        return switch (criteria.sort()) {
            case RELEVANCE -> criteria.hasText() ? RELEVANCE : "p.name, p.id";
            case PRICE_ASC -> "p.price, p.name, p.id";
            case PRICE_DESC -> "p.price DESC, p.name, p.id";
            case NAME -> "p.name, p.id";
            case NEWEST -> "p.created_at DESC, p.id";
        };
    }

    private static ProductHit hit(ResultSet rs, int rowNum) throws SQLException {
        return new ProductHit(
                rs.getObject("id", UUID.class),
                rs.getString("sku"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getString("category"),
                Money.of(rs.getBigDecimal("price")),
                rs.getInt("stock"));
    }
}
