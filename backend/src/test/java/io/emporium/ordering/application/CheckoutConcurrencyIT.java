package io.emporium.ordering.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.emporium.catalog.api.InsufficientStockException;
import io.emporium.catalog.api.ProductDraft;
import io.emporium.catalog.application.ProductService;
import io.emporium.catalog.domain.Product;
import io.emporium.ordering.domain.CartLine;
import io.emporium.ordering.domain.IdempotencyKey;
import io.emporium.ordering.domain.OrderStatus;
import io.emporium.ordering.domain.Quantity;
import io.emporium.payments.api.PaymentCard;
import io.emporium.support.DatabaseCleaner;
import io.emporium.support.IntegrationTest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class CheckoutConcurrencyIT {

    private static final PaymentCard APPROVED = new PaymentCard("4242424242424242", 12, 2030, "123", "Ada Lovelace");

    @Autowired
    CheckoutService checkout;

    @Autowired
    ProductService products;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void cleanDatabase() {
        DatabaseCleaner.truncateAll(jdbc);
    }

    @Test
    void parallelCheckoutsNeverSellMoreThanTheStock() throws Exception {
        Product lamp = create("DL-001", "Desk Lamp", 5);
        int buyers = 20;

        List<Object> outcomes = runConcurrently(
                buyers,
                i -> () -> checkout.checkout("buyer-" + i, key(i), command(List.of(line(lamp, 1))))
                        .order()
                        .status());

        assertThat(outcomes).filteredOn(OrderStatus.PAID::equals).hasSize(5);
        assertThat(outcomes)
                .filteredOn(InsufficientStockException.class::isInstance)
                .hasSize(buyers - 5);
        assertThat(stock(lamp)).isZero();
        assertThat(jdbc.sql("SELECT coalesce(sum(quantity), 0) FROM order_lines WHERE product_id = :id")
                        .param("id", lamp.id())
                        .query(Long.class)
                        .single())
                .isEqualTo(5);
    }

    @Test
    void ordersThatLockTheSameProductsInOppositeOrderDoNotDeadlock() throws Exception {
        Product first = create("AA-001", "First", 100);
        Product second = create("BB-001", "Second", 100);

        List<Object> outcomes = runConcurrently(
                40,
                i -> () -> checkout.checkout(
                                "buyer-" + i,
                                key(i),
                                command(
                                        i % 2 == 0
                                                ? List.of(line(first, 1), line(second, 1))
                                                : List.of(line(second, 1), line(first, 1))))
                        .order()
                        .status());

        assertThat(outcomes).containsOnly(OrderStatus.PAID);
        assertThat(stock(first)).isEqualTo(60);
        assertThat(stock(second)).isEqualTo(60);
    }

    @Test
    void concurrentRetriesWithOneIdempotencyKeyPlaceOneOrder() throws Exception {
        Product lamp = create("DL-002", "Desk Lamp", 10);
        IdempotencyKey sharedKey = new IdempotencyKey("retry-" + UUID.randomUUID());

        List<Object> outcomes = runConcurrently(
                8,
                i -> () -> checkout.checkout("buyer", sharedKey, command(List.of(line(lamp, 2))))
                        .order()
                        .id());

        assertThat(outcomes).doesNotHaveAnyElementsOfTypes(Throwable.class);
        assertThat(outcomes.stream().distinct()).hasSize(1);
        assertThat(stock(lamp)).isEqualTo(8);
    }

    @Test
    void concurrentRetriesForTheLastUnitAllGetTheOrderThatTookIt() throws Exception {
        for (int round = 0; round < 10; round++) {
            Product lamp = create("DL-10" + round, "Desk Lamp", 1);
            IdempotencyKey sharedKey = new IdempotencyKey("retry-" + UUID.randomUUID());

            List<Object> outcomes = runConcurrently(
                    8,
                    i -> () -> checkout.checkout("buyer", sharedKey, command(List.of(line(lamp, 1))))
                            .order()
                            .id());

            assertThat(outcomes).doesNotHaveAnyElementsOfTypes(Throwable.class);
            assertThat(outcomes.stream().distinct()).hasSize(1);
            assertThat(stock(lamp)).isZero();
        }
    }

    private List<Object> runConcurrently(int tasks, TaskFactory factory) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(tasks)) {
            for (int i = 0; i < tasks; i++) {
                Callable<Object> task = factory.create(i);
                futures.add(executor.submit(() -> {
                    start.await();
                    try {
                        return task.call();
                    } catch (RuntimeException e) {
                        return e;
                    }
                }));
            }
            start.countDown();
            List<Object> outcomes = new ArrayList<>();
            for (Future<Object> future : futures) {
                outcomes.add(future.get());
            }
            return outcomes;
        }
    }

    private Product create(String sku, String name, int stock) {
        return products.create(new ProductDraft(sku, name, "", "Home", new BigDecimal("10.00"), stock, null));
    }

    private int stock(Product product) {
        return jdbc.sql("SELECT stock FROM products WHERE id = :id")
                .param("id", product.id())
                .query(Integer.class)
                .single();
    }

    private static CheckoutCommand command(List<CartLine> lines) {
        return new CheckoutCommand(lines, APPROVED, null);
    }

    private static CartLine line(Product product, int quantity) {
        return new CartLine(product.id(), new Quantity(quantity));
    }

    private static IdempotencyKey key(int i) {
        return new IdempotencyKey("checkout-" + i + "-" + UUID.randomUUID());
    }

    @FunctionalInterface
    private interface TaskFactory {
        Callable<Object> create(int index);
    }
}
