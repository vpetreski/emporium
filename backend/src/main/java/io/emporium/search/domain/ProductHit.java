package io.emporium.search.domain;

import io.emporium.shared.domain.Money;
import java.util.UUID;

public record ProductHit(
        UUID id, String sku, String name, String description, String category, Money price, int stock) {}
