package io.emporium.ordering.application;

import io.emporium.catalog.api.ProductCatalog;
import io.emporium.catalog.api.ProductSnapshot;
import io.emporium.ordering.domain.CartLine;
import io.emporium.ordering.domain.Quote;
import io.emporium.shared.domain.Money;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class QuoteService {

    private final ProductCatalog catalog;

    public QuoteService(ProductCatalog catalog) {
        this.catalog = catalog;
    }

    public Quote quote(List<CartLine> requested) {
        List<CartLine> lines = CartLine.merge(requested);
        Map<UUID, ProductSnapshot> products =
                catalog.findByIds(lines.stream().map(CartLine::productId).toList());
        List<Quote.Line> quoted = lines.stream()
                .map(line -> quoteLine(line, products.get(line.productId())))
                .toList();
        Money total = quoted.stream()
                .map(Quote.Line::lineTotal)
                .filter(Objects::nonNull)
                .reduce(Money.ZERO, Money::plus);
        boolean purchasable = !quoted.isEmpty()
                && quoted.stream().allMatch(line -> line.availability() == Quote.Availability.AVAILABLE);
        return new Quote(quoted, total, purchasable);
    }

    private static Quote.Line quoteLine(CartLine line, ProductSnapshot product) {
        int quantity = line.quantity().value();
        if (product == null) {
            return new Quote.Line(
                    line.productId(), null, null, null, quantity, null, 0, Quote.Availability.UNAVAILABLE);
        }
        if (!product.active()) {
            return new Quote.Line(
                    product.id(),
                    product.sku(),
                    product.name(),
                    null,
                    quantity,
                    null,
                    0,
                    Quote.Availability.UNAVAILABLE);
        }
        Quote.Availability availability =
                product.stock() >= quantity ? Quote.Availability.AVAILABLE : Quote.Availability.INSUFFICIENT_STOCK;
        return new Quote.Line(
                product.id(),
                product.sku(),
                product.name(),
                product.price(),
                quantity,
                product.price().times(quantity),
                product.stock(),
                availability);
    }
}
