package io.emporium.catalog.api;

import io.emporium.shared.domain.Money;
import java.util.UUID;

public record ReservedItem(UUID productId, String sku, String name, Money unitPrice, int quantity) {}
