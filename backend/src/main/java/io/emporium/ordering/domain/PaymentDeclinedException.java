package io.emporium.ordering.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.Map;
import java.util.UUID;

public class PaymentDeclinedException extends DomainException {

    private final Map<String, Object> details;

    public PaymentDeclinedException(UUID orderId, String reason) {
        super(
                ErrorCode.PAYMENT_DECLINED,
                "The payment was declined (" + reason + "); the order was not placed and the stock was released");
        this.details = Map.of("orderId", orderId, "reason", reason);
    }

    @Override
    public Map<String, Object> details() {
        return details;
    }
}
