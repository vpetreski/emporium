package io.emporium.catalog.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.emporium.catalog.domain.Category;
import io.emporium.catalog.domain.DuplicateSkuException;
import io.emporium.catalog.domain.Product;
import io.emporium.catalog.domain.ProductDetails;
import io.emporium.catalog.domain.ProductFilter;
import io.emporium.catalog.domain.ProductRepository;
import io.emporium.catalog.domain.ProductVersionMismatchException;
import io.emporium.catalog.domain.Sku;
import io.emporium.shared.domain.Page;
import io.emporium.shared.domain.PageQuery;
import io.emporium.support.DatabaseCleaner;
import io.emporium.support.IntegrationTest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class JdbcProductRepositoryIT {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @Autowired
    ProductRepository products;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void cleanDatabase() {
        DatabaseCleaner.truncateAll(jdbc);
    }

    @Test
    void storesAndLoadsEveryField() {
        Product product = products.insert(Product.create(details("WB-033", "Water Bottle", "24.99", 300), NOW));

        Product loaded = products.findById(product.id()).orElseThrow();

        assertThat(loaded).isEqualTo(product);
        assertThat(loaded.details().description().value()).isEqualTo("1L — keeps drinks cold™");
    }

    @Test
    void storesSqlLookingNamesAsPlainTextAndKeepsTheTable() {
        Product product = products.insert(
                Product.create(details("SQL-001", "Robert'); DROP TABLE products;--", "9.99", 50), NOW));

        assertThat(products.findById(product.id())
                        .orElseThrow()
                        .details()
                        .name()
                        .value())
                .isEqualTo("Robert'); DROP TABLE products;--");
        assertThat(jdbc.sql("SELECT count(*) FROM products").query(Long.class).single())
                .isEqualTo(1L);
    }

    @Test
    void enforcesUniqueSkus() {
        products.insert(Product.create(details("RS-001", "Running Shoes", "89.99", 150), NOW));

        assertThatThrownBy(() -> products.insert(Product.create(details("rs-001", "Other", "1.00", 1), NOW)))
                .isInstanceOf(DuplicateSkuException.class);
    }

    @Test
    void updatesIncrementTheVersionAndRejectStaleWrites() {
        Product original = products.insert(Product.create(details("RS-001", "Running Shoes", "89.99", 150), NOW));
        Product updated = products.update(
                original.revise(details("RS-001", "Running Shoes v2", "94.99", 120), NOW.plusSeconds(1)));

        assertThat(updated.version()).isEqualTo(1);
        assertThatThrownBy(() -> products.update(original.revise(details("RS-001", "Lost", "1.00", 1), NOW)))
                .isInstanceOfSatisfying(
                        ProductVersionMismatchException.class,
                        e -> assertThat(e.details()).containsEntry("currentVersion", 1L));
    }

    @Test
    void theDatabaseRejectsNegativeStockAsALastLineOfDefence() {
        Product product = products.insert(Product.create(details("VC-001", "Vintage Clock", "299.99", 0), NOW));

        assertThatThrownBy(() -> jdbc.sql("UPDATE products SET stock = stock - 1 WHERE id = :id")
                        .param("id", product.id())
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void listsWithFiltersAndPaging() {
        products.insertAll(List.of(
                Product.create(details("RS-001", "Running Shoes", "89.99", 150), NOW),
                Product.create(details("RS-050", "Running Shoes", "49.99", 200), NOW.plusSeconds(1)),
                Product.create(details("BS-099", "Bluetooth Speaker", "24.99", 300), NOW.plusSeconds(2))));
        Product archived =
                products.findBySkus(List.of(new Sku("BS-099")), false).getFirst();
        products.update(archived.archive(NOW.plusSeconds(3)));

        Page<Product> active =
                products.list(new ProductFilter("running", ProductFilter.StatusFilter.ACTIVE), new PageQuery(0, 1));

        assertThat(active.totalItems()).isEqualTo(2);
        assertThat(active.totalPages()).isEqualTo(2);
        assertThat(active.items()).extracting(p -> p.sku().value()).containsExactly("RS-050");
        assertThat(products.activeCategories()).extracting("name").containsExactly("Footwear");
        assertThat(products.allCategories()).containsExactly(new Category("Footwear"));
    }

    private static ProductDetails details(String sku, String name, String price, int stock) {
        return ProductDetails.of(
                sku, name, "1L — keeps drinks cold™", "Footwear", new BigDecimal(price), stock, new BigDecimal("0.35"));
    }
}
