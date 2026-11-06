package io.emporium.catalog.web;

import io.emporium.catalog.api.ProductDraft;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

record ProductRequest(
        @Nullable String sku,
        @Nullable String name,
        @Nullable String description,
        @Nullable String category,
        @Nullable BigDecimal price,
        @Nullable Integer stock,
        @Nullable BigDecimal weightKg) {

    ProductDraft toDraft() {
        return new ProductDraft(sku, name, description, category, price, stock, weightKg);
    }
}
