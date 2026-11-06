package io.emporium.ordering.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.emporium.shared.domain.InvalidValueException;
import io.emporium.shared.domain.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class OrderTest {

    private static final Instant NOW = Instant.parse("2026-11-06T12:00:00Z");

    @Test
    void totalsTheSnapshottedLinePrices() {
        Order order = place();

        assertThat(order.status()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(order.total()).isEqualTo(Money.of("194.97"));
        assertThat(order.itemCount()).isEqualTo(3);
    }

    @Test
    void movesFromPendingToPaidOrToPaymentFailedOnly() {
        Order paid = place().markPaid("pay_1", NOW);
        Order failed = place().markPaymentFailed("CARD_DECLINED", NOW);

        assertThat(paid.status()).isEqualTo(OrderStatus.PAID);
        assertThat(paid.paymentReference()).isEqualTo("pay_1");
        assertThat(failed.failureReason()).isEqualTo("CARD_DECLINED");
        assertThatThrownBy(() -> paid.markPaymentFailed("CARD_DECLINED", NOW))
                .isInstanceOf(InvalidOrderTransitionException.class);
        assertThatThrownBy(() -> failed.markPaid("pay_2", NOW)).isInstanceOf(InvalidOrderTransitionException.class);
    }

    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    void finalStatesHaveNoWayOut(OrderStatus status) {
        if (status != OrderStatus.PENDING_PAYMENT) {
            assertThat(OrderStatus.values()).noneMatch(status::canTransitionTo);
        }
    }

    @Test
    void refusesEmptyOrdersAndOutOfRangeQuantities() {
        assertThatThrownBy(() -> Order.place("customer", List.of(), "VISA", "4242", NOW))
                .isInstanceOf(InvalidValueException.class);
        assertThatThrownBy(() -> new Quantity(0)).hasMessage("quantity must be between 1 and 100");
        assertThatThrownBy(() -> new Quantity(101)).isInstanceOf(InvalidValueException.class);
    }

    @Test
    void mergesRepeatedCartLinesForTheSameProduct() {
        UUID shoes = UUID.randomUUID();
        UUID socks = UUID.randomUUID();

        List<CartLine> merged = CartLine.merge(List.of(
                new CartLine(shoes, new Quantity(1)),
                new CartLine(socks, new Quantity(2)),
                new CartLine(shoes, new Quantity(3))));

        assertThat(merged).containsExactly(new CartLine(shoes, new Quantity(4)), new CartLine(socks, new Quantity(2)));
    }

    private static Order place() {
        return Order.place(
                "customer",
                List.of(
                        new OrderLine(
                                1, UUID.randomUUID(), "RS-001", "Running Shoes", Money.of("94.99"), new Quantity(1)),
                        new OrderLine(
                                2,
                                UUID.randomUUID(),
                                "BS-021",
                                "Bluetooth Speaker",
                                Money.of("49.99"),
                                new Quantity(2))),
                "VISA",
                "4242",
                NOW);
    }
}
