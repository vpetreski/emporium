package io.emporium.ordering.application;

import io.emporium.ordering.domain.Order;

public record CheckoutResult(Order order, boolean replayed) {}
