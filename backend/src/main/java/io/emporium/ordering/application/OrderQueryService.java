package io.emporium.ordering.application;

import io.emporium.ordering.domain.Order;
import io.emporium.ordering.domain.OrderNotFoundException;
import io.emporium.ordering.domain.OrderRepository;
import io.emporium.shared.domain.Page;
import io.emporium.shared.domain.PageQuery;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OrderQueryService {

    private final OrderRepository orders;

    public OrderQueryService(OrderRepository orders) {
        this.orders = orders;
    }

    public Page<Order> history(String customer, PageQuery page) {
        return orders.findByCustomer(customer, page);
    }

    public Order get(String customer, UUID id) {
        return orders.findForCustomer(id, customer).orElseThrow(() -> new OrderNotFoundException(id));
    }
}
