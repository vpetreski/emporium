package io.emporium.catalog.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Product(
        UUID id, ProductDetails details, ProductStatus status, long version, Instant createdAt, Instant updatedAt) {

    public Product {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(details, "details");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }

    public static Product create(ProductDetails details, Instant now) {
        return new Product(UUID.randomUUID(), details, ProductStatus.ACTIVE, 0, now, now);
    }

    public Product revise(ProductDetails changed, Instant now) {
        return new Product(id, changed, status, version, createdAt, now);
    }

    public Product archive(Instant now) {
        return status == ProductStatus.ARCHIVED ? this : withStatus(ProductStatus.ARCHIVED, now);
    }

    public Product restore(Instant now) {
        return status == ProductStatus.ACTIVE ? this : withStatus(ProductStatus.ACTIVE, now);
    }

    public boolean isActive() {
        return status == ProductStatus.ACTIVE;
    }

    public Sku sku() {
        return details.sku();
    }

    private Product withStatus(ProductStatus newStatus, Instant now) {
        return new Product(id, details, newStatus, version, createdAt, now);
    }
}
