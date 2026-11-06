package io.emporium.ordering.web;

import io.emporium.ordering.application.CheckoutResult;
import io.emporium.ordering.application.CheckoutService;
import io.emporium.ordering.application.OrderQueryService;
import io.emporium.ordering.domain.CheckoutInProgressException;
import io.emporium.ordering.domain.IdempotencyKey;
import io.emporium.ordering.domain.Order;
import io.emporium.ordering.domain.PaymentDeclinedException;
import io.emporium.shared.domain.PageQuery;
import io.emporium.shared.web.PageResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.security.Principal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/orders")
class OrderController {

    static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    static final String IDEMPOTENT_REPLAYED = "Idempotent-Replayed";

    private final CheckoutService checkout;
    private final OrderQueryService orders;

    OrderController(CheckoutService checkout, OrderQueryService orders) {
        this.checkout = checkout;
        this.orders = orders;
    }

    @PostMapping
    ResponseEntity<OrderResponse> checkout(
            @RequestHeader(name = IDEMPOTENCY_KEY, required = false) @Nullable String idempotencyKey,
            @Valid @RequestBody CheckoutRequest request,
            Principal principal) {
        IdempotencyKey key = new IdempotencyKey(idempotencyKey);
        CheckoutResult result = checkout.checkout(principal.getName(), key, request.toCommand());
        Order order = result.order();
        switch (order.status()) {
            case PAYMENT_FAILED -> throw new PaymentDeclinedException(order.id(), order.failureReason());
            case PENDING_PAYMENT -> throw new CheckoutInProgressException(order.id());
            case PAID -> {}
        }
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(order.id())
                .toUri();
        return ResponseEntity.created(location)
                .header(IDEMPOTENT_REPLAYED, String.valueOf(result.replayed()))
                .body(OrderResponse.from(order));
    }

    @GetMapping
    PageResponse<OrderResponse> history(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Principal principal) {
        return PageResponse.of(orders.history(principal.getName(), new PageQuery(page, size)), OrderResponse::from);
    }

    @GetMapping("/{id}")
    OrderResponse get(@PathVariable UUID id, Principal principal) {
        return OrderResponse.from(orders.get(principal.getName(), id));
    }
}
