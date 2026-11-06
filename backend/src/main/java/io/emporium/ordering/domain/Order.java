package io.emporium.ordering.domain;

import io.emporium.shared.domain.InvalidValueException;
import io.emporium.shared.domain.Money;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record Order(
        UUID id,
        String customer,
        OrderStatus status,
        List<OrderLine> lines,
        Money total,
        String cardBrand,
        String cardLastFour,
        @Nullable String paymentReference,
        @Nullable String failureReason,
        Instant createdAt,
        Instant updatedAt) {

    public Order {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(customer, "customer");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(total, "total");
        lines = List.copyOf(lines);
    }

    public static Order place(
            String customer, List<OrderLine> lines, String cardBrand, String cardLastFour, Instant now) {
        if (lines.isEmpty()) {
            throw new InvalidValueException("an order needs at least one line");
        }
        Money total = lines.stream().map(OrderLine::lineTotal).reduce(Money.ZERO, Money::plus);
        return new Order(
                UUID.randomUUID(),
                customer,
                OrderStatus.PENDING_PAYMENT,
                lines,
                total,
                cardBrand,
                cardLastFour,
                null,
                null,
                now,
                now);
    }

    public Order markPaid(String reference, Instant now) {
        return transitionTo(OrderStatus.PAID, reference, null, now);
    }

    public Order markPaymentFailed(String reason, Instant now) {
        return transitionTo(OrderStatus.PAYMENT_FAILED, null, reason, now);
    }

    public int itemCount() {
        return lines.stream().mapToInt(line -> line.quantity().value()).sum();
    }

    private Order transitionTo(OrderStatus next, @Nullable String reference, @Nullable String reason, Instant now) {
        if (!status.canTransitionTo(next)) {
            throw new InvalidOrderTransitionException(id, status, next);
        }
        return new Order(id, customer, next, lines, total, cardBrand, cardLastFour, reference, reason, createdAt, now);
    }
}
