package io.emporium.catalog.api;

import java.util.UUID;

public record StockRequest(UUID productId, int quantity) {}
