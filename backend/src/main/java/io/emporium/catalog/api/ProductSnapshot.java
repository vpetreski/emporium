package io.emporium.catalog.api;

import io.emporium.shared.domain.Money;
import java.util.UUID;

public record ProductSnapshot(UUID id, String sku, String name, Money price, int stock, boolean active) {}
