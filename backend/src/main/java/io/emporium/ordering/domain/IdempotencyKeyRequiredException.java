package io.emporium.ordering.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;

public class IdempotencyKeyRequiredException extends DomainException {

    public IdempotencyKeyRequiredException() {
        super(ErrorCode.IDEMPOTENCY_KEY_REQUIRED, "Checkout requests must send an Idempotency-Key header");
    }
}
