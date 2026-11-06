package io.emporium.ordering.domain;

import java.util.Optional;

public interface IdempotencyRepository {

    Optional<IdempotencyRecord> find(String customer, IdempotencyKey key);

    void save(IdempotencyRecord record);
}
