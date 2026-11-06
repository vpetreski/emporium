package io.emporium.payments.api;

public interface PaymentGateway {

    PaymentResult authorize(PaymentRequest request);
}
