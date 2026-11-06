package io.emporium.ordering.infrastructure;

import io.emporium.ordering.domain.DuplicateIdempotencyKeyException;
import io.emporium.ordering.domain.IdempotencyKey;
import io.emporium.ordering.domain.IdempotencyRecord;
import io.emporium.ordering.domain.IdempotencyRepository;
import io.emporium.shared.infrastructure.DatabaseTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcIdempotencyRepository implements IdempotencyRepository {

    private final JdbcClient jdbc;

    JdbcIdempotencyRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<IdempotencyRecord> find(String customer, IdempotencyKey key) {
        return jdbc.sql("""
                        SELECT request_fingerprint, order_id, created_at
                          FROM idempotency_keys
                         WHERE customer = :customer AND idempotency_key = :key
                        """)
                .param("customer", customer)
                .param("key", key.value())
                .query((rs, row) -> new IdempotencyRecord(
                        customer,
                        key,
                        rs.getString("request_fingerprint"),
                        rs.getObject("order_id", UUID.class),
                        DatabaseTime.instant(rs, "created_at")))
                .optional();
    }

    @Override
    public void save(IdempotencyRecord record) {
        try {
            jdbc.sql("""
                            INSERT INTO idempotency_keys (customer, idempotency_key, request_fingerprint, order_id,
                                                          created_at)
                            VALUES (:customer, :key, :fingerprint, :orderId, :createdAt)
                            """)
                    .param("customer", record.customer())
                    .param("key", record.key().value())
                    .param("fingerprint", record.requestFingerprint())
                    .param("orderId", record.orderId())
                    .param("createdAt", DatabaseTime.toDatabase(record.createdAt()))
                    .update();
        } catch (DuplicateKeyException e) {
            throw new DuplicateIdempotencyKeyException(record.key());
        }
    }
}
