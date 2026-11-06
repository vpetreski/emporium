package io.emporium.catalog.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.Map;
import java.util.UUID;

public class ProductInUseException extends DomainException {

    private final UUID productId;

    public ProductInUseException(UUID productId) {
        super(
                ErrorCode.PRODUCT_IN_USE,
                "Product " + productId + " appears in orders and cannot be deleted; archive it instead");
        this.productId = productId;
    }

    @Override
    public Map<String, Object> details() {
        return Map.of("productId", productId);
    }
}
