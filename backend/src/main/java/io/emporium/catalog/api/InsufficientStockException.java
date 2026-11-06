package io.emporium.catalog.api;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.Map;
import java.util.UUID;

public class InsufficientStockException extends DomainException {

    private final UUID productId;
    private final String sku;
    private final int requested;
    private final int available;

    public InsufficientStockException(UUID productId, String sku, int requested, int available) {
        super(
                ErrorCode.INSUFFICIENT_STOCK,
                "Only " + available + " unit(s) of " + sku + " are in stock, but " + requested + " were requested");
        this.productId = productId;
        this.sku = sku;
        this.requested = requested;
        this.available = available;
    }

    @Override
    public Map<String, Object> details() {
        return Map.of("productId", productId, "sku", sku, "requested", requested, "available", available);
    }
}
