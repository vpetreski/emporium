package io.emporium.catalog.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.Map;
import java.util.UUID;

public class ProductNotFoundException extends DomainException {

    private final UUID productId;

    public ProductNotFoundException(UUID productId) {
        super(ErrorCode.PRODUCT_NOT_FOUND, "Product " + productId + " does not exist");
        this.productId = productId;
    }

    @Override
    public Map<String, Object> details() {
        return Map.of("productId", productId);
    }
}
