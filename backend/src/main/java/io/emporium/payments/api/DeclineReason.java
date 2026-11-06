package io.emporium.payments.api;

public enum DeclineReason {
    CARD_DECLINED,
    INSUFFICIENT_FUNDS,
    EXPIRED_CARD,
    GATEWAY_ERROR
}
