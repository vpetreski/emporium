package io.emporium.ordering.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;

public class IdempotencyKeyReusedException extends DomainException {

    public IdempotencyKeyReusedException(IdempotencyKey key) {
        super(
                ErrorCode.IDEMPOTENCY_KEY_REUSED,
                "Idempotency key " + key.value() + " was already used for a different checkout request");
    }
}
