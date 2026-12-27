package io.emporium.ordering.application;

import io.emporium.catalog.api.Inventory;
import io.emporium.catalog.api.ReservedItem;
import io.emporium.catalog.api.StockRequest;
import io.emporium.ordering.domain.CartLine;
import io.emporium.ordering.domain.DuplicateIdempotencyKeyException;
import io.emporium.ordering.domain.IdempotencyKey;
import io.emporium.ordering.domain.IdempotencyKeyReusedException;
import io.emporium.ordering.domain.IdempotencyRecord;
import io.emporium.ordering.domain.IdempotencyRepository;
import io.emporium.ordering.domain.Order;
import io.emporium.ordering.domain.OrderLine;
import io.emporium.ordering.domain.OrderRepository;
import io.emporium.ordering.domain.OrderStatus;
import io.emporium.ordering.domain.PriceChangedException;
import io.emporium.payments.api.DeclineReason;
import io.emporium.payments.api.PaymentCard;
import io.emporium.payments.api.PaymentGateway;
import io.emporium.payments.api.PaymentRequest;
import io.emporium.payments.api.PaymentResult;
import io.emporium.shared.domain.DomainException;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

    private final Inventory inventory;
    private final PaymentGateway payments;
    private final OrderRepository orders;
    private final IdempotencyRepository idempotency;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final MeterRegistry meters;

    public CheckoutService(
            Inventory inventory,
            PaymentGateway payments,
            OrderRepository orders,
            IdempotencyRepository idempotency,
            TransactionTemplate transactions,
            Clock clock,
            MeterRegistry meters) {
        this.inventory = inventory;
        this.payments = payments;
        this.orders = orders;
        this.idempotency = idempotency;
        this.transactions = transactions;
        this.clock = clock;
        this.meters = meters;
    }

    public CheckoutResult checkout(String customer, IdempotencyKey key, CheckoutCommand command) {
        String fingerprint = command.fingerprint();
        Optional<CheckoutResult> earlier = replay(customer, key, fingerprint);
        if (earlier.isPresent()) {
            return earlier.get();
        }
        Order placed;
        try {
            placed = transactions.execute(status -> reserveAndPlace(customer, key, fingerprint, command));
        } catch (DuplicateIdempotencyKeyException | DomainException e) {
            // The request with this key that got there first may have taken the last units: its order is the answer.
            return replay(customer, key, fingerprint).orElseThrow(() -> e);
        }
        PaymentResult payment = authorize(placed, command.card());
        Order settled = transactions.execute(status -> settle(placed, payment));
        meters.counter(
                        "emporium.orders.placed",
                        "status",
                        settled.status().name().toLowerCase(Locale.ROOT))
                .increment();
        log.info("Order {} for {} settled as {} ({} USD)", settled.id(), customer, settled.status(), settled.total());
        return new CheckoutResult(settled, false);
    }

    private Optional<CheckoutResult> replay(String customer, IdempotencyKey key, String fingerprint) {
        return idempotency.find(customer, key).map(record -> {
            if (!record.requestFingerprint().equals(fingerprint)) {
                throw new IdempotencyKeyReusedException(key);
            }
            Order order = orders.findById(record.orderId()).orElseThrow();
            return new CheckoutResult(order, true);
        });
    }

    private Order reserveAndPlace(String customer, IdempotencyKey key, String fingerprint, CheckoutCommand command) {
        List<ReservedItem> reserved = inventory.reserve(stockRequests(command.lines()));
        Map<UUID, ReservedItem> byProduct =
                reserved.stream().collect(Collectors.toMap(ReservedItem::productId, Function.identity()));
        List<OrderLine> lines = new ArrayList<>();
        for (CartLine cartLine : command.lines()) {
            ReservedItem item = byProduct.get(cartLine.productId());
            lines.add(new OrderLine(
                    lines.size() + 1,
                    item.productId(),
                    item.sku(),
                    item.name(),
                    item.unitPrice(),
                    cartLine.quantity()));
        }
        PaymentCard card = command.card();
        Order order = Order.place(customer, lines, card.brand(), card.lastFour(), clock.instant());
        if (command.expectedTotal() != null && !command.expectedTotal().equals(order.total())) {
            throw new PriceChangedException(command.expectedTotal(), order.total());
        }
        orders.insert(order);
        idempotency.save(new IdempotencyRecord(customer, key, fingerprint, order.id(), clock.instant()));
        return order;
    }

    private PaymentResult authorize(Order order, PaymentCard card) {
        try {
            return payments.authorize(new PaymentRequest(order.id(), order.total(), card));
        } catch (RuntimeException e) {
            log.warn("Payment gateway failed for order {}", order.id(), e);
            return new PaymentResult.Declined(DeclineReason.GATEWAY_ERROR);
        }
    }

    private Order settle(Order order, PaymentResult payment) {
        return switch (payment) {
            case PaymentResult.Approved approved ->
                orders.transition(order.markPaid(approved.reference(), clock.instant()), OrderStatus.PENDING_PAYMENT);
            case PaymentResult.Declined declined -> {
                inventory.release(order.lines().stream()
                        .map(line -> new StockRequest(
                                line.productId(), line.quantity().value()))
                        .toList());
                yield orders.transition(
                        order.markPaymentFailed(declined.reason().name(), clock.instant()),
                        OrderStatus.PENDING_PAYMENT);
            }
        };
    }

    private static List<StockRequest> stockRequests(List<CartLine> lines) {
        return lines.stream()
                .map(line -> new StockRequest(line.productId(), line.quantity().value()))
                .toList();
    }
}
