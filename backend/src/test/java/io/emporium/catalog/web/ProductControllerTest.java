package io.emporium.catalog.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.emporium.catalog.application.ProductService;
import io.emporium.catalog.domain.Product;
import io.emporium.catalog.domain.ProductDetails;
import io.emporium.catalog.domain.ProductVersionMismatchException;
import io.emporium.security.SecurityConfiguration;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProductController.class)
@Import(SecurityConfiguration.class)
class ProductControllerTest {

    private static final String BODY = """
            {"sku":"RS-001","name":"Running Shoes","description":"","category":"Footwear",
             "price":"94.99","stock":120,"weightKg":"0.35"}
            """;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ProductService products;

    private final Product product = Product.create(
            ProductDetails.of(
                    "RS-001", "Running Shoes", "", "Footwear", new BigDecimal("89.9"), 150, new BigDecimal("0.35")),
            Instant.parse("2026-11-06T10:00:00Z"));

    @Test
    void returnsTheVersionAsAnEntityTagAndMoneyAsAString() throws Exception {
        when(products.get(product.id())).thenReturn(product);

        mvc.perform(get("/api/v1/products/{id}", product.id()))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"0\""))
                .andExpect(jsonPath("$.price").value("89.90"))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.weightKg").value("0.350"));
    }

    @Test
    void requiresIfMatchForUpdates() throws Exception {
        mvc.perform(put("/api/v1/products/{id}", product.id())
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isPreconditionRequired())
                .andExpect(jsonPath("$.code").value("PRECONDITION_REQUIRED"));
        verifyNoInteractions(products);
    }

    @Test
    void reportsStaleUpdatesAsPreconditionFailed() throws Exception {
        UUID id = product.id();
        when(products.update(eq(id), eq(3L), any())).thenThrow(new ProductVersionMismatchException(id, 3, 4));

        mvc.perform(put("/api/v1/products/{id}", id)
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .header("If-Match", "\"3\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.type").value("urn:emporium:problem:version-mismatch"))
                .andExpect(jsonPath("$.code").value("VERSION_MISMATCH"))
                .andExpect(jsonPath("$.currentVersion").value(4));
    }

    @Test
    void rejectsMalformedEntityTags() throws Exception {
        mvc.perform(put("/api/v1/products/{id}", product.id())
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .header("If-Match", "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void customersCannotChangeTheCatalogue() throws Exception {
        mvc.perform(put("/api/v1/products/{id}", product.id())
                        .with(user("customer").roles("CUSTOMER"))
                        .with(csrf())
                        .header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void reportsUnreadableBodiesAsMalformedRequests() throws Exception {
        mvc.perform(put("/api/v1/products/{id}", product.id())
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .header("If-Match", "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stock\": \"many\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }
}
