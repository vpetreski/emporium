package io.emporium.catalog.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.Map;
import java.util.UUID;

public class ProductVersionMismatchException extends DomainException {

    private final UUID productId;
    private final long currentVersion;

    public ProductVersionMismatchException(UUID productId, long expectedVersion, long currentVersion) {
        super(
                ErrorCode.VERSION_MISMATCH,
                "Product " + productId + " was changed by someone else (expected version " + expectedVersion
                        + ", current version " + currentVersion + ")");
        this.productId = productId;
        this.currentVersion = currentVersion;
    }

    @Override
    public Map<String, Object> details() {
        return Map.of("productId", productId, "currentVersion", currentVersion);
    }
}
