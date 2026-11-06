package io.emporium.ordering.web;

import io.emporium.ordering.domain.Quote;
import io.emporium.shared.domain.Money;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record QuoteResponse(List<Line> lines, String total, String currency, boolean purchasable) {

    static QuoteResponse from(Quote quote) {
        return new QuoteResponse(
                quote.lines().stream().map(Line::from).toList(),
                quote.total().toString(),
                Money.CURRENCY,
                quote.purchasable());
    }

    record Line(
            UUID productId,
            @Nullable String sku,
            @Nullable String name,
            @Nullable String unitPrice,
            int quantity,
            @Nullable String lineTotal,
            int availableStock,
            Quote.Availability availability) {

        static Line from(Quote.Line line) {
            return new Line(
                    line.productId(),
                    line.sku(),
                    line.name(),
                    line.unitPrice() == null ? null : line.unitPrice().toString(),
                    line.quantity(),
                    line.lineTotal() == null ? null : line.lineTotal().toString(),
                    line.availableStock(),
                    line.availability());
        }
    }
}
