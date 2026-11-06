package io.emporium.ordering.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.emporium.catalog.api.ProductDraft;
import io.emporium.catalog.application.ProductService;
import io.emporium.catalog.domain.Product;
import io.emporium.catalog.domain.ProductInUseException;
import io.emporium.support.DatabaseCleaner;
import io.emporium.support.IntegrationTest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@IntegrationTest
class CheckoutApiIT {

    static final String APPROVED = "4242 4242 4242 4242";
    static final String DECLINED = "4000 0000 0000 0002";
    static final String INSUFFICIENT_FUNDS = "4000 0000 0000 9995";
    private static final RequestPostProcessor CUSTOMER = user("customer").roles("CUSTOMER");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ProductService products;

    private Product shoes;
    private Product speaker;

    @BeforeEach
    void seedCatalogue() {
        DatabaseCleaner.truncateAll(jdbc);
        shoes = create("RS-001", "Running Shoes", "94.99", 10);
        speaker = create("BS-021", "Bluetooth Speaker", "59.99", 1);
    }

    @Test
    void quotesTheCartWithServerSidePrices() throws Exception {
        mvc.perform(post("/api/v1/cart/quote")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"lines":[{"productId":"%s","quantity":2},{"productId":"%s","quantity":3},
                                          {"productId":"%s","quantity":1}]}
                                """.formatted(shoes.id(), speaker.id(), UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].unitPrice").value("94.99"))
                .andExpect(jsonPath("$.lines[0].lineTotal").value("189.98"))
                .andExpect(jsonPath("$.lines[0].availability").value("AVAILABLE"))
                .andExpect(jsonPath("$.lines[1].availability").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.lines[1].availableStock").value(1))
                .andExpect(jsonPath("$.lines[2].availability").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.total").value("369.95"))
                .andExpect(jsonPath("$.purchasable").value(false));
    }

    @Test
    void anApprovedPaymentPlacesTheOrderAndDecrementsStock() throws Exception {
        checkout("key-approved-1", APPROVED, 2, "189.98")
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "false"))
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.total").value("189.98"))
                .andExpect(jsonPath("$.cardBrand").value("VISA"))
                .andExpect(jsonPath("$.cardLastFour").value("4242"))
                .andExpect(jsonPath("$.lines[0].unitPrice").value("94.99"));

        assertThat(stock(shoes)).isEqualTo(8);
        assertThat(jdbc.sql("SELECT count(*) FROM orders WHERE card_last_four = '4242'")
                        .query(Long.class)
                        .single())
                .isEqualTo(1);
    }

    @Test
    void aDeclinedPaymentLeavesStockUnchangedAndRecordsTheFailure() throws Exception {
        checkout("key-declined-1", DECLINED, 2, null)
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.code").value("PAYMENT_DECLINED"))
                .andExpect(jsonPath("$.reason").value("CARD_DECLINED"));
        checkout("key-declined-2", INSUFFICIENT_FUNDS, 1, null)
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.reason").value("INSUFFICIENT_FUNDS"));

        assertThat(stock(shoes)).isEqualTo(10);
        mvc.perform(get("/api/v1/orders").with(CUSTOMER))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].status").value("PAYMENT_FAILED"));
    }

    @Test
    void replayingAnIdempotencyKeyReturnsTheSameOrderWithoutChargingTwice() throws Exception {
        String first = body(checkout("key-replay-0001", APPROVED, 1, null).andExpect(status().isCreated()));

        String replay = body(checkout("key-replay-0001", APPROVED, 1, null)
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true")));

        assertThat(JsonPath.<String>read(replay, "$.id")).isEqualTo(JsonPath.read(first, "$.id"));
        assertThat(stock(shoes)).isEqualTo(9);
        checkout("key-replay-0001", APPROVED, 3, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void requiresAnIdempotencyKey() throws Exception {
        checkout(null, APPROVED, 1, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"));
    }

    @Test
    void rejectsACheckoutWhosePricesChangedSinceTheQuote() throws Exception {
        checkout("key-price-0001", APPROVED, 1, "89.99")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRICE_CHANGED"))
                .andExpect(jsonPath("$.currentTotal").value("94.99"));

        assertThat(stock(shoes)).isEqualTo(10);
    }

    @Test
    void refusesToSellMoreThanTheStock() throws Exception {
        mvc.perform(post("/api/v1/orders")
                        .with(CUSTOMER)
                        .with(csrf())
                        .header("Idempotency-Key", "key-stock-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request(speaker.id(), 2, APPROVED, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.available").value(1));
    }

    @Test
    void refusesArchivedProducts() throws Exception {
        products.archive(shoes.id(), shoes.version());

        checkout("key-archived-01", APPROVED, 1, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRODUCT_UNAVAILABLE"));
    }

    @Test
    void ordersStayPrivateAndKeepTheirPriceSnapshot() throws Exception {
        String orderId = JsonPath.read(body(checkout("key-private-01", APPROVED, 1, null)), "$.id");
        Product current = products.get(shoes.id());
        products.update(
                current.id(),
                current.version(),
                new ProductDraft("RS-001", "Running Shoes", "", "Footwear", new BigDecimal("120.00"), 9, null));

        mvc.perform(get("/api/v1/orders/{id}", orderId).with(CUSTOMER))
                .andExpect(jsonPath("$.lines[0].unitPrice").value("94.99"));
        mvc.perform(get("/api/v1/orders/{id}", orderId)
                        .with(user("someone-else").roles("CUSTOMER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
        mvc.perform(get("/api/v1/orders").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
    }

    @Test
    void anOrderedProductCanBeArchivedButNotDeleted() throws Exception {
        checkout("key-delete-0001", APPROVED, 1, null).andExpect(status().isCreated());
        Product ordered = products.get(shoes.id());

        assertThatThrownBy(() -> products.delete(ordered.id(), ordered.version()))
                .isInstanceOf(ProductInUseException.class);
        assertThat(products.archive(ordered.id(), ordered.version()).isActive()).isFalse();
    }

    @Test
    void validatesTheCheckoutRequest() throws Exception {
        mvc.perform(post("/api/v1/orders")
                        .with(CUSTOMER)
                        .with(csrf())
                        .header("Idempotency-Key", "key-invalid-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request(shoes.id(), 1, "4242 4242 4242 4241", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("card"))
                .andExpect(jsonPath("$.errors[0].message").value("card number is not valid"));
    }

    private ResultActions checkout(String key, String card, int quantity, String expectedTotal) throws Exception {
        var request = post("/api/v1/orders")
                .with(CUSTOMER)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(request(shoes.id(), quantity, card, expectedTotal));
        return mvc.perform(key == null ? request : request.header("Idempotency-Key", key));
    }

    static String request(UUID productId, int quantity, String card, String expectedTotal) {
        return """
                {"lines":[{"productId":"%s","quantity":%d}],
                 "card":{"number":"%s","expiryMonth":12,"expiryYear":2030,"cvc":"123","holderName":"Ada Lovelace"},
                 "expectedTotal":%s}
                """.formatted(productId, quantity, card, expectedTotal == null ? "null" : "\"" + expectedTotal + "\"");
    }

    private static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }

    private int stock(Product product) {
        return jdbc.sql("SELECT stock FROM products WHERE id = :id")
                .param("id", product.id())
                .query(Integer.class)
                .single();
    }

    private Product create(String sku, String name, String price, int stock) {
        return products.create(new ProductDraft(sku, name, "", "Footwear", new BigDecimal(price), stock, null));
    }
}
