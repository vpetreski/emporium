package io.emporium.catalog.web;

import io.emporium.catalog.domain.Product;
import io.emporium.catalog.domain.ProductDetails;
import io.emporium.catalog.domain.ProductStatus;
import io.emporium.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ProductResponse(
        UUID id,
        String sku,
        String name,
        String description,
        String category,
        String price,
        String currency,
        int stock,
        @Nullable String weightKg,
        ProductStatus status,
        long version,
        Instant createdAt,
        Instant updatedAt) {

    static ProductResponse from(Product product) {
        ProductDetails details = product.details();
        return new ProductResponse(
                product.id(),
                details.sku().value(),
                details.name().value(),
                details.description().value(),
                details.category().name(),
                details.price().toString(),
                Money.CURRENCY,
                details.stock().units(),
                details.weight() == null ? null : details.weight().toString(),
                product.status(),
                product.version(),
                product.createdAt(),
                product.updatedAt());
    }
}
