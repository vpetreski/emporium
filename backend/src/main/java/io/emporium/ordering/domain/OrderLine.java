package io.emporium.ordering.domain;

import io.emporium.shared.domain.Money;
import java.util.UUID;

public record OrderLine(
        int lineNumber, UUID productId, String sku, String productName, Money unitPrice, Quantity quantity) {

    public Money lineTotal() {
        return unitPrice.times(quantity.value());
    }
}
