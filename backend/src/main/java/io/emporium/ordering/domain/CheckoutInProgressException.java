package io.emporium.ordering.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.Map;
import java.util.UUID;

public class CheckoutInProgressException extends DomainException {

    private final Map<String, Object> details;

    public CheckoutInProgressException(UUID orderId) {
        super(
                ErrorCode.CHECKOUT_IN_PROGRESS,
                "The checkout for this Idempotency-Key is still being processed; retry shortly");
        this.details = Map.of("orderId", orderId);
    }

    @Override
    public Map<String, Object> details() {
        return details;
    }
}
