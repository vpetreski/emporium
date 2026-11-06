package io.emporium.payments.api;

public sealed interface PaymentResult {

    record Approved(String reference) implements PaymentResult {}

    record Declined(DeclineReason reason) implements PaymentResult {}
}
