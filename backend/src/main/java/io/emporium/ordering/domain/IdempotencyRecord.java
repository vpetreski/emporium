package io.emporium.ordering.domain;

import java.time.Instant;
import java.util.UUID;

public record IdempotencyRecord(
        String customer, IdempotencyKey key, String requestFingerprint, UUID orderId, Instant createdAt) {}
