package io.emporium.ordering.domain;

import io.emporium.shared.domain.Page;
import io.emporium.shared.domain.PageQuery;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {

    void insert(Order order);

    Order transition(Order order, OrderStatus from);

    Optional<Order> findById(UUID id);

    Optional<Order> findForCustomer(UUID id, String customer);

    Page<Order> findByCustomer(String customer, PageQuery page);
}
