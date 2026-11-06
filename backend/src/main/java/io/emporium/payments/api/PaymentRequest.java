package io.emporium.payments.api;

import io.emporium.shared.domain.Money;
import java.util.Objects;
import java.util.UUID;

public record PaymentRequest(UUID orderId, Money amount, PaymentCard card) {

    public PaymentRequest {
        Objects.requireNonNull(orderId, "orderId");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(card, "card");
    }
}
