package io.emporium.catalog.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.Map;

public class DuplicateSkuException extends DomainException {

    private final Sku sku;

    public DuplicateSkuException(Sku sku) {
        super(ErrorCode.SKU_ALREADY_EXISTS, "Another product already uses SKU " + sku);
        this.sku = sku;
    }

    @Override
    public Map<String, Object> details() {
        return Map.of("sku", sku.value());
    }
}
