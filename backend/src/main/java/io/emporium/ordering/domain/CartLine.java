package io.emporium.ordering.domain;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record CartLine(UUID productId, Quantity quantity) {

    public CartLine {
        Objects.requireNonNull(productId, "productId");
        Objects.requireNonNull(quantity, "quantity");
    }

    public static List<CartLine> merge(List<CartLine> lines) {
        Map<UUID, Integer> merged = new LinkedHashMap<>();
        lines.forEach(line -> merged.merge(line.productId(), line.quantity().value(), Integer::sum));
        return merged.entrySet().stream()
                .map(entry -> new CartLine(entry.getKey(), new Quantity(entry.getValue())))
                .toList();
    }
}
