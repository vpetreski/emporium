package io.emporium.ordering.infrastructure;

import io.emporium.ordering.domain.InvalidOrderTransitionException;
import io.emporium.ordering.domain.Order;
import io.emporium.ordering.domain.OrderLine;
import io.emporium.ordering.domain.OrderRepository;
import io.emporium.ordering.domain.OrderStatus;
import io.emporium.ordering.domain.Quantity;
import io.emporium.shared.domain.Money;
import io.emporium.shared.domain.Page;
import io.emporium.shared.domain.PageQuery;
import io.emporium.shared.infrastructure.DatabaseTime;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOrderRepository implements OrderRepository {

    private static final String ORDER_COLUMNS = "id, customer, status, total, card_brand, card_last_four, "
            + "payment_reference, failure_reason, created_at, updated_at";

    private final JdbcClient jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    JdbcOrderRepository(JdbcClient jdbc, NamedParameterJdbcTemplate namedJdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
    }

    @Override
    public void insert(Order order) {
        jdbc.sql("""
                        INSERT INTO orders (id, customer, status, currency, total, card_brand, card_last_four,
                                            payment_reference, failure_reason, created_at, updated_at)
                        VALUES (:id, :customer, :status, 'USD', :total, :cardBrand, :cardLastFour,
                                :paymentReference, :failureReason, :createdAt, :updatedAt)
                        """).paramSource(parameters(order)).update();
        namedJdbc.batchUpdate(
                """
                INSERT INTO order_lines (order_id, line_number, product_id, sku, product_name, unit_price, quantity,
                                         line_total)
                VALUES (:orderId, :lineNumber, :productId, :sku, :productName, :unitPrice, :quantity, :lineTotal)
                """,
                order.lines().stream()
                        .map(line -> lineParameters(order.id(), line))
                        .toArray(SqlParameterSource[]::new));
    }

    @Override
    public Order transition(Order order, OrderStatus from) {
        int updated = jdbc.sql("""
                        UPDATE orders
                           SET status = :status, payment_reference = :paymentReference,
                               failure_reason = :failureReason, updated_at = :updatedAt
                         WHERE id = :id AND status = :from
                        """)
                .paramSource(parameters(order).addValue("from", from.name()))
                .update();
        if (updated == 0) {
            throw new InvalidOrderTransitionException(order.id(), from, order.status());
        }
        return order;
    }

    @Override
    public Optional<Order> findById(UUID id) {
        return jdbc.sql("SELECT " + ORDER_COLUMNS + " FROM orders WHERE id = :id")
                .param("id", id)
                .query(JdbcOrderRepository::header)
                .optional()
                .map(header -> withLines(List.of(header)).getFirst());
    }

    @Override
    public Optional<Order> findForCustomer(UUID id, String customer) {
        return findById(id).filter(order -> order.customer().equals(customer));
    }

    @Override
    public Page<Order> findByCustomer(String customer, PageQuery page) {
        long total = jdbc.sql("SELECT count(*) FROM orders WHERE customer = :customer")
                .param("customer", customer)
                .query(Long.class)
                .single();
        List<OrderHeader> headers = jdbc.sql("SELECT " + ORDER_COLUMNS + " FROM orders WHERE customer = :customer"
                        + " ORDER BY created_at DESC, id LIMIT :limit OFFSET :offset")
                .param("customer", customer)
                .param("limit", page.size())
                .param("offset", page.offset())
                .query(JdbcOrderRepository::header)
                .list();
        return Page.of(withLines(headers), page, total);
    }

    private List<Order> withLines(List<OrderHeader> headers) {
        if (headers.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<OrderLine>> lines = jdbc
                .sql("""
                        SELECT order_id, line_number, product_id, sku, product_name, unit_price, quantity
                          FROM order_lines
                         WHERE order_id IN (:ids)
                         ORDER BY order_id, line_number
                        """)
                .param("ids", headers.stream().map(OrderHeader::id).toList())
                .query((rs, row) -> Map.entry(rs.getObject("order_id", UUID.class), line(rs)))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        return headers.stream()
                .map(header -> header.toOrder(lines.getOrDefault(header.id(), List.of())))
                .toList();
    }

    private static OrderLine line(ResultSet rs) throws SQLException {
        return new OrderLine(
                rs.getInt("line_number"),
                rs.getObject("product_id", UUID.class),
                rs.getString("sku"),
                rs.getString("product_name"),
                Money.of(rs.getBigDecimal("unit_price")),
                new Quantity(rs.getInt("quantity")));
    }

    private static OrderHeader header(ResultSet rs, int rowNum) throws SQLException {
        return new OrderHeader(
                rs.getObject("id", UUID.class),
                rs.getString("customer"),
                OrderStatus.valueOf(rs.getString("status")),
                Money.of(rs.getBigDecimal("total")),
                rs.getString("card_brand"),
                rs.getString("card_last_four"),
                rs.getString("payment_reference"),
                rs.getString("failure_reason"),
                DatabaseTime.instant(rs, "created_at"),
                DatabaseTime.instant(rs, "updated_at"));
    }

    private static MapSqlParameterSource parameters(Order order) {
        return new MapSqlParameterSource()
                .addValue("id", order.id())
                .addValue("customer", order.customer())
                .addValue("status", order.status().name())
                .addValue("total", order.total().amount())
                .addValue("cardBrand", order.cardBrand())
                .addValue("cardLastFour", order.cardLastFour())
                .addValue("paymentReference", order.paymentReference(), Types.VARCHAR)
                .addValue("failureReason", order.failureReason(), Types.VARCHAR)
                .addValue("createdAt", DatabaseTime.toDatabase(order.createdAt()))
                .addValue("updatedAt", DatabaseTime.toDatabase(order.updatedAt()));
    }

    private static MapSqlParameterSource lineParameters(UUID orderId, OrderLine line) {
        return new MapSqlParameterSource()
                .addValue("orderId", orderId)
                .addValue("lineNumber", line.lineNumber())
                .addValue("productId", line.productId())
                .addValue("sku", line.sku())
                .addValue("productName", line.productName())
                .addValue("unitPrice", line.unitPrice().amount())
                .addValue("quantity", line.quantity().value())
                .addValue("lineTotal", line.lineTotal().amount());
    }

    private record OrderHeader(
            UUID id,
            String customer,
            OrderStatus status,
            Money total,
            String cardBrand,
            String cardLastFour,
            @Nullable String paymentReference,
            @Nullable String failureReason,
            Instant createdAt,
            Instant updatedAt) {

        Order toOrder(List<OrderLine> lines) {
            return new Order(
                    id,
                    customer,
                    status,
                    lines,
                    total,
                    cardBrand,
                    cardLastFour,
                    paymentReference,
                    failureReason,
                    createdAt,
                    updatedAt);
        }
    }
}
