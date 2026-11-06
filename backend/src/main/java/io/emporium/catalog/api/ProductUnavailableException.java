package io.emporium.catalog.api;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.Map;
import java.util.UUID;

public class ProductUnavailableException extends DomainException {

    private final UUID productId;

    public ProductUnavailableException(UUID productId) {
        super(ErrorCode.PRODUCT_UNAVAILABLE, "Product " + productId + " is not available for sale");
        this.productId = productId;
    }

    @Override
    public Map<String, Object> details() {
        return Map.of("productId", productId);
    }
}
