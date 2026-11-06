package io.emporium.ordering.web;

import io.emporium.ordering.domain.Order;
import io.emporium.ordering.domain.OrderLine;
import io.emporium.ordering.domain.OrderStatus;
import io.emporium.shared.domain.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record OrderResponse(
        UUID id,
        OrderStatus status,
        List<Line> lines,
        int itemCount,
        String total,
        String currency,
        String cardBrand,
        String cardLastFour,
        @Nullable String paymentReference,
        @Nullable String failureReason,
        Instant createdAt,
        Instant updatedAt) {

    static OrderResponse from(Order order) {
        return new OrderResponse(
                order.id(),
                order.status(),
                order.lines().stream().map(Line::from).toList(),
                order.itemCount(),
                order.total().toString(),
                Money.CURRENCY,
                order.cardBrand(),
                order.cardLastFour(),
                order.paymentReference(),
                order.failureReason(),
                order.createdAt(),
                order.updatedAt());
    }

    record Line(
            int lineNumber, UUID productId, String sku, String name, String unitPrice, int quantity, String lineTotal) {

        static Line from(OrderLine line) {
            return new Line(
                    line.lineNumber(),
                    line.productId(),
                    line.sku(),
                    line.productName(),
                    line.unitPrice().toString(),
                    line.quantity().value(),
                    line.lineTotal().toString());
        }
    }
}
