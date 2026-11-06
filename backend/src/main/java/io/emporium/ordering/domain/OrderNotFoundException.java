package io.emporium.ordering.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.Map;
import java.util.UUID;

public class OrderNotFoundException extends DomainException {

    private final Map<String, Object> details;

    public OrderNotFoundException(UUID orderId) {
        super(ErrorCode.ORDER_NOT_FOUND, "Order " + orderId + " does not exist");
        this.details = Map.of("orderId", orderId);
    }

    @Override
    public Map<String, Object> details() {
        return details;
    }
}
