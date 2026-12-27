package io.emporium.catalog.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.emporium.support.DatabaseCleaner;
import io.emporium.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@IntegrationTest
class ProductApiIT {

    private static final RequestPostProcessor ADMIN = user("admin").roles("ADMIN");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void cleanDatabase() {
        DatabaseCleaner.truncateAll(jdbc);
    }

    @Test
    void createsReadsUpdatesArchivesAndDeletesAProduct() throws Exception {
        String id = create(body("rs-001", "Running Shoes", "89.99", 150));

        mvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("RS-001"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mvc.perform(put("/api/v1/products/{id}", id)
                        .with(ADMIN)
                        .with(csrf())
                        .header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("RS-001", "Running Shoes", "94.99", 120)))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"1\""))
                .andExpect(jsonPath("$.price").value("94.99"));

        mvc.perform(post("/api/v1/products/{id}/archive", id)
                        .with(ADMIN)
                        .with(csrf())
                        .header("If-Match", "\"1\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.version").value(2));

        mvc.perform(delete("/api/v1/products/{id}", id).with(ADMIN).with(csrf()).header("If-Match", "\"2\""))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
    }

    @Test
    void rejectsAStaleUpdateFromASecondEditor() throws Exception {
        String id = create(body("RS-001", "Running Shoes", "89.99", 150));
        update(id, "\"0\"", body("RS-001", "Running Shoes", "94.99", 150)).andExpect(status().isOk());

        update(id, "\"0\"", body("RS-001", "Running Shoes", "79.99", 150))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.code").value("VERSION_MISMATCH"))
                .andExpect(jsonPath("$.currentVersion").value(1));
    }

    @Test
    void reportsEveryInvalidFieldAsProblemDetails() throws Exception {
        mvc.perform(post("/api/v1/products")
                        .with(ADMIN)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("", "<script>alert('xss')</script>", "-1", -5)))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", containsString("application/problem+json")))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field").value(contains("sku", "name", "price", "stock")))
                .andExpect(jsonPath("$.errors[1].message")
                        .value("must be plain text; HTML or other markup is not allowed"));
    }

    @Test
    void rejectsDuplicateSkusAfterNormalisation() throws Exception {
        create(body("RS-001", "Running Shoes", "89.99", 150));

        mvc.perform(post("/api/v1/products")
                        .with(ADMIN)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(" rs-001 ", "Other Shoes", "10.00", 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SKU_ALREADY_EXISTS"));
    }

    @Test
    void reusesTheExistingSpellingOfACategory() throws Exception {
        create(body("RS-001", "Running Shoes", "89.99", 150));
        String id = create(body("RS-050", "Running Shoes", "49.99", 200).replace("Footwear", "  FOOTWEAR "));

        mvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(jsonPath("$.category").value("Footwear"));
        mvc.perform(get("/api/v1/categories"))
                .andExpect(jsonPath("$[0].name").value("Footwear"))
                .andExpect(jsonPath("$[0].productCount").value(2));
    }

    @Test
    void listsProductsForAdministratorsOnly() throws Exception {
        create(body("RS-001", "Running Shoes", "89.99", 150));

        mvc.perform(get("/api/v1/products").param("q", "running").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].sku").value("RS-001"));
        mvc.perform(get("/api/v1/products").with(user("customer").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/products").param("size", "500").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("size must be between 1 and 100"));
        mvc.perform(get("/api/v1/products").param("q", "running\0").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("q must not contain control characters"));
    }

    private String create(String json) throws Exception {
        String response = mvc.perform(post("/api/v1/products")
                        .with(ADMIN)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(header().string("ETag", "\"0\""))
                .andExpect(header().string("Location", containsString("/api/v1/products/")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private ResultActions update(String id, String ifMatch, String json) throws Exception {
        return mvc.perform(put("/api/v1/products/{id}", id)
                .with(ADMIN)
                .with(csrf())
                .header("If-Match", ifMatch)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    static String body(String sku, String name, String price, int stock) {
        return """
                {"sku":"%s","name":"%s","description":"Lightweight running shoes","category":"Footwear",
                 "price":"%s","stock":%d,"weightKg":"0.35"}
                """.formatted(sku, name.replace("\"", "\\\""), price, stock);
    }
}
