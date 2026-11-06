package io.emporium.catalog.infrastructure;

import io.emporium.catalog.domain.Category;
import io.emporium.catalog.domain.CategorySummary;
import io.emporium.catalog.domain.Description;
import io.emporium.catalog.domain.DuplicateSkuException;
import io.emporium.catalog.domain.Product;
import io.emporium.catalog.domain.ProductDetails;
import io.emporium.catalog.domain.ProductFilter;
import io.emporium.catalog.domain.ProductInUseException;
import io.emporium.catalog.domain.ProductName;
import io.emporium.catalog.domain.ProductNotFoundException;
import io.emporium.catalog.domain.ProductRepository;
import io.emporium.catalog.domain.ProductStatus;
import io.emporium.catalog.domain.ProductVersionMismatchException;
import io.emporium.catalog.domain.Sku;
import io.emporium.catalog.domain.Stock;
import io.emporium.catalog.domain.Weight;
import io.emporium.shared.domain.Money;
import io.emporium.shared.domain.Page;
import io.emporium.shared.domain.PageQuery;
import io.emporium.shared.infrastructure.DatabaseTime;
import io.emporium.shared.infrastructure.LikePatterns;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcProductRepository implements ProductRepository {

    static final String COLUMNS =
            "id, sku, name, description, category, price, stock, weight_kg, status, version, created_at, updated_at";

    private static final String INSERT = """
            INSERT INTO products (id, sku, name, description, category, price, stock, weight_kg, status, version,
                                  created_at, updated_at)
            VALUES (:id, :sku, :name, :description, :category, :price, :stock, :weightKg, :status, :version,
                    :createdAt, :updatedAt)
            """;

    private static final String UPDATE = """
            UPDATE products
               SET sku = :sku, name = :name, description = :description, category = :category, price = :price,
                   stock = :stock, weight_kg = :weightKg, status = :status, version = version + 1,
                   updated_at = :updatedAt
             WHERE id = :id AND version = :version
            """;

    private final JdbcClient jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    JdbcProductRepository(JdbcClient jdbc, NamedParameterJdbcTemplate namedJdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
    }

    @Override
    public Optional<Product> findById(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM products WHERE id = :id")
                .param("id", id)
                .query(JdbcProductRepository::map)
                .optional();
    }

    @Override
    public List<Product> findByIds(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("SELECT " + COLUMNS + " FROM products WHERE id IN (:ids)")
                .param("ids", List.copyOf(ids))
                .query(JdbcProductRepository::map)
                .list();
    }

    @Override
    public List<Product> findBySkus(Collection<Sku> skus, boolean lockForUpdate) {
        if (skus.isEmpty()) {
            return List.of();
        }
        String sql = "SELECT " + COLUMNS + " FROM products WHERE sku IN (:skus) ORDER BY sku"
                + (lockForUpdate ? " FOR UPDATE" : "");
        return jdbc.sql(sql)
                .param("skus", skus.stream().map(Sku::value).toList())
                .query(JdbcProductRepository::map)
                .list();
    }

    @Override
    public Product insert(Product product) {
        try {
            jdbc.sql(INSERT).paramSource(parameters(product)).update();
        } catch (DuplicateKeyException e) {
            throw new DuplicateSkuException(product.sku());
        }
        return product;
    }

    @Override
    public Product update(Product product) {
        int updated;
        try {
            updated = jdbc.sql(UPDATE).paramSource(parameters(product)).update();
        } catch (DuplicateKeyException e) {
            throw new DuplicateSkuException(product.sku());
        }
        if (updated == 0) {
            throw versionConflict(product.id(), product.version());
        }
        return nextVersion(product);
    }

    @Override
    public void delete(UUID id, long expectedVersion) {
        int deleted;
        try {
            deleted = jdbc.sql("DELETE FROM products WHERE id = :id AND version = :version")
                    .param("id", id)
                    .param("version", expectedVersion)
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ProductInUseException(id);
        }
        if (deleted == 0) {
            throw versionConflict(id, expectedVersion);
        }
    }

    @Override
    public void insertAll(List<Product> products) {
        if (!products.isEmpty()) {
            namedJdbc.batchUpdate(INSERT, batchParameters(products));
        }
    }

    @Override
    public void updateAll(List<Product> products) {
        if (products.isEmpty()) {
            return;
        }
        int[] counts = namedJdbc.batchUpdate(UPDATE, batchParameters(products));
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] == 0) {
                throw versionConflict(products.get(i).id(), products.get(i).version());
            }
        }
    }

    @Override
    public Page<Product> list(ProductFilter filter, PageQuery page) {
        StringBuilder where = new StringBuilder(" WHERE TRUE");
        Map<String, Object> params = new HashMap<>();
        if (filter.status() != ProductFilter.StatusFilter.ALL) {
            where.append(" AND status = :status");
            params.put("status", filter.status().name());
        }
        if (filter.text() != null && !filter.text().isBlank()) {
            where.append(" AND (name ILIKE :pattern OR sku ILIKE :pattern)");
            params.put("pattern", LikePatterns.contains(filter.text().strip()));
        }
        long total = jdbc.sql("SELECT count(*) FROM products" + where)
                .params(params)
                .query(Long.class)
                .single();
        List<Product> items = jdbc.sql("SELECT " + COLUMNS + " FROM products" + where
                        + " ORDER BY updated_at DESC, id LIMIT :limit OFFSET :offset")
                .params(params)
                .param("limit", page.size())
                .param("offset", page.offset())
                .query(JdbcProductRepository::map)
                .list();
        return Page.of(items, page, total);
    }

    @Override
    public List<CategorySummary> activeCategories() {
        return jdbc.sql("""
                        SELECT category, count(*) AS product_count
                          FROM products
                         WHERE status = 'ACTIVE'
                         GROUP BY category
                         ORDER BY category
                        """)
                .query((rs, row) -> new CategorySummary(rs.getString("category"), rs.getLong("product_count")))
                .list();
    }

    @Override
    public List<Category> allCategories() {
        return jdbc.sql("SELECT DISTINCT category FROM products ORDER BY category")
                .query((rs, row) -> new Category(rs.getString("category")))
                .list();
    }

    @Override
    public Optional<Product> reserveStock(UUID id, int quantity, Instant now) {
        return jdbc.sql("UPDATE products SET stock = stock - :quantity, version = version + 1, updated_at = :now"
                        + " WHERE id = :id AND status = 'ACTIVE' AND stock >= :quantity RETURNING " + COLUMNS)
                .param("id", id)
                .param("quantity", quantity)
                .param("now", DatabaseTime.toDatabase(now))
                .query(JdbcProductRepository::map)
                .optional();
    }

    @Override
    public void releaseStock(UUID id, int quantity, Instant now) {
        jdbc.sql("UPDATE products SET stock = stock + :quantity, version = version + 1, updated_at = :now"
                        + " WHERE id = :id")
                .param("id", id)
                .param("quantity", quantity)
                .param("now", DatabaseTime.toDatabase(now))
                .update();
    }

    static Product map(ResultSet rs, int rowNum) throws SQLException {
        BigDecimal weight = rs.getBigDecimal("weight_kg");
        ProductDetails details = new ProductDetails(
                new Sku(rs.getString("sku")),
                new ProductName(rs.getString("name")),
                new Description(rs.getString("description")),
                new Category(rs.getString("category")),
                Money.of(rs.getBigDecimal("price")),
                new Stock(rs.getInt("stock")),
                weight == null ? null : new Weight(weight));
        return new Product(
                rs.getObject("id", UUID.class),
                details,
                ProductStatus.valueOf(rs.getString("status")),
                rs.getLong("version"),
                DatabaseTime.instant(rs, "created_at"),
                DatabaseTime.instant(rs, "updated_at"));
    }

    private RuntimeException versionConflict(UUID id, long expectedVersion) {
        return findById(id)
                .<RuntimeException>map(
                        current -> new ProductVersionMismatchException(id, expectedVersion, current.version()))
                .orElseGet(() -> new ProductNotFoundException(id));
    }

    private static Product nextVersion(Product product) {
        return new Product(
                product.id(),
                product.details(),
                product.status(),
                product.version() + 1,
                product.createdAt(),
                product.updatedAt());
    }

    private SqlParameterSource[] batchParameters(List<Product> products) {
        return products.stream().map(JdbcProductRepository::parameters).toArray(SqlParameterSource[]::new);
    }

    private static MapSqlParameterSource parameters(Product product) {
        ProductDetails details = product.details();
        return new MapSqlParameterSource()
                .addValue("id", product.id())
                .addValue("sku", details.sku().value())
                .addValue("name", details.name().value())
                .addValue("description", details.description().value())
                .addValue("category", details.category().name())
                .addValue("price", details.price().amount())
                .addValue("stock", details.stock().units())
                .addValue(
                        "weightKg",
                        details.weight() == null ? null : details.weight().kilograms(),
                        Types.NUMERIC)
                .addValue("status", product.status().name())
                .addValue("version", product.version())
                .addValue("createdAt", DatabaseTime.toDatabase(product.createdAt()))
                .addValue("updatedAt", DatabaseTime.toDatabase(product.updatedAt()));
    }
}
