package io.emporium.ordering.domain;

import io.emporium.shared.domain.Money;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record Quote(List<Line> lines, Money total, boolean purchasable) {

    public Quote {
        lines = List.copyOf(lines);
    }

    public enum Availability {
        AVAILABLE,
        INSUFFICIENT_STOCK,
        UNAVAILABLE
    }

    public record Line(
            UUID productId,
            @Nullable String sku,
            @Nullable String name,
            @Nullable Money unitPrice,
            int quantity,
            @Nullable Money lineTotal,
            int availableStock,
            Availability availability) {}
}
