package io.emporium.ordering.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.Map;
import java.util.UUID;

public class InvalidOrderTransitionException extends DomainException {

    private final Map<String, Object> details;

    public InvalidOrderTransitionException(UUID orderId, OrderStatus from, OrderStatus to) {
        super(ErrorCode.INVALID_ORDER_TRANSITION, "Order " + orderId + " cannot move from " + from + " to " + to);
        this.details = Map.of("orderId", orderId, "status", from.name());
    }

    @Override
    public Map<String, Object> details() {
        return details;
    }
}
