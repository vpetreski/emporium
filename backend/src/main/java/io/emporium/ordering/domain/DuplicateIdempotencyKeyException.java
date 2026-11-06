package io.emporium.ordering.domain;

public class DuplicateIdempotencyKeyException extends RuntimeException {

    public DuplicateIdempotencyKeyException(IdempotencyKey key) {
        super("Idempotency key " + key.value() + " was stored concurrently by another request");
    }
}
