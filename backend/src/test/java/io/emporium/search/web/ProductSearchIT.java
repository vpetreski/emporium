package io.emporium.search.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.emporium.catalog.api.ProductDraft;
import io.emporium.catalog.application.ProductService;
import io.emporium.catalog.domain.Product;
import io.emporium.security.SecurityConfiguration;
import io.emporium.support.DatabaseCleaner;
import io.emporium.support.IntegrationTest;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class ProductSearchIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ProductService products;

    @BeforeEach
    void seedCatalogue() {
        DatabaseCleaner.truncateAll(jdbc);
        create("BS-021", "Bluetooth Speaker", "Portable waterproof speaker, 10W", "Electronics", "59.99", 110);
        create("BS-099", "Bluetooth Speaker", "Mini speaker, 5W output, clip-on design", "Electronics", "24.99", 300);
        create("SS-022", "Shower Speaker", "Bluetooth shower speaker, suction cup mount", "Electronics", "15.99", 0);
        create("WM-042", "Wireless Mouse", "Ergonomic wireless mouse with USB receiver", "Electronics", "29.99", 75);
        create("WC-028", "Wireless Charger", "15W fast wireless charging pad", "Electronics", "19.99", 350);
        create("RS-001", "Running Shoes", "Lightweight running shoes for daily training", "Footwear", "89.99", 150);
        create("HB-002", "Hiking Boots", "Waterproof full-grain leather hiking boots", "Footwear", "159.99", 40);
        Product archived = create("CT-005", "Camping Speaker Tent", "Archived product", "Outdoors", "199.99", 25);
        products.archive(archived.id(), archived.version());
    }

    @Test
    void toleratesTyposInTheProductName() throws Exception {
        mvc.perform(get("/api/v1/search/products").param("q", "blutooth speker"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].name").value("Bluetooth Speaker"))
                .andExpect(jsonPath("$.items[*].sku").value(hasItem("BS-099")));
        mvc.perform(get("/api/v1/search/products").param("q", "wireles mous"))
                .andExpect(jsonPath("$.items[0].sku").value("WM-042"));
    }

    @Test
    void matchesPrefixesWhileTheCustomerIsStillTyping() throws Exception {
        mvc.perform(get("/api/v1/search/products").param("q", "runn"))
                .andExpect(jsonPath("$.items[0].sku").value("RS-001"));
        mvc.perform(get("/api/v1/search/products").param("q", "waterpr"))
                .andExpect(jsonPath("$.items[*].sku").value(hasItem("HB-002")));
    }

    @Test
    void putsAnExactSkuMatchFirst() throws Exception {
        mvc.perform(get("/api/v1/search/products").param("q", "bs-099"))
                .andExpect(jsonPath("$.items[0].sku").value("BS-099"));
    }

    @Test
    void ranksNameMatchesAboveDescriptionMatches() throws Exception {
        mvc.perform(get("/api/v1/search/products").param("q", "speaker").param("size", "3"))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.items[*].sku").value(not(hasItem("CT-005"))));
    }

    @Test
    void filtersByCategoryPriceAndStockAndSortsByPrice() throws Exception {
        mvc.perform(get("/api/v1/search/products")
                        .param("category", "electronics")
                        .param("minPrice", "15")
                        .param("maxPrice", "60")
                        .param("inStock", "true")
                        .param("sort", "PRICE_ASC"))
                .andExpect(jsonPath("$.items[*].sku").value(contains("WC-028", "BS-099", "WM-042", "BS-021")))
                .andExpect(jsonPath("$.items[*].inStock").value(everyItem(is(true))))
                .andExpect(jsonPath("$.items[0].price").value("19.99"));
    }

    @Test
    void neverReturnsArchivedProducts() throws Exception {
        mvc.perform(get("/api/v1/search/products").param("q", "tent"))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void rejectsInvalidCriteria() throws Exception {
        mvc.perform(get("/api/v1/search/products").param("minPrice", "10").param("maxPrice", "5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(get("/api/v1/search/products").param("minPrice", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("minPrice"));
        mvc.perform(get("/api/v1/search/products").param("maxPrice", "1e100000000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("maxPrice"));
        for (String parameter : List.of("q", "category")) {
            mvc.perform(get("/api/v1/search/products").param(parameter, "speaker\0"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(parameter + " must not contain control characters"));
        }
    }

    @Test
    void returnsStoredMarkupAsInertJsonText() throws Exception {
        jdbc.sql("""
                        INSERT INTO products (id, sku, name, description, category, price, stock, created_at, updated_at)
                        VALUES (:id, 'LEGACY-1', '<img src=x onerror=alert(1)>', '', 'Legacy', 1.00, 1, :now, :now)
                        """)
                .param("id", UUID.randomUUID())
                .param("now", OffsetDateTime.now())
                .update();

        mvc.perform(get("/api/v1/search/products").param("category", "Legacy"))
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_JSON_VALUE))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Security-Policy", SecurityConfiguration.CONTENT_SECURITY_POLICY))
                .andExpect(jsonPath("$.items[0].name").value("<img src=x onerror=alert(1)>"));
    }

    private Product create(String sku, String name, String description, String category, String price, int stock) {
        return products.create(new ProductDraft(
                sku, name, description, category, new BigDecimal(price), stock, new BigDecimal("0.5")));
    }
}
