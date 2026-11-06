package io.emporium.catalog.application;

import io.emporium.catalog.api.InsufficientStockException;
import io.emporium.catalog.api.Inventory;
import io.emporium.catalog.api.ProductUnavailableException;
import io.emporium.catalog.api.ReservedItem;
import io.emporium.catalog.api.StockRequest;
import io.emporium.catalog.domain.Product;
import io.emporium.catalog.domain.ProductRepository;
import io.emporium.shared.domain.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class InventoryService implements Inventory {

    private final ProductRepository products;
    private final Clock clock;

    InventoryService(ProductRepository products, Clock clock) {
        this.products = products;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<ReservedItem> reserve(List<StockRequest> requests) {
        Instant now = clock.instant();
        List<ReservedItem> reserved = new ArrayList<>();
        for (Map.Entry<UUID, Integer> request : inLockOrder(requests).entrySet()) {
            UUID id = request.getKey();
            int quantity = request.getValue();
            Product product =
                    products.reserveStock(id, quantity, now).orElseThrow(() -> reservationFailure(id, quantity));
            reserved.add(new ReservedItem(
                    id,
                    product.sku().value(),
                    product.details().name().value(),
                    product.details().price(),
                    quantity));
        }
        return reserved;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void release(List<StockRequest> requests) {
        Instant now = clock.instant();
        inLockOrder(requests).forEach((id, quantity) -> products.releaseStock(id, quantity, now));
    }

    private DomainException reservationFailure(UUID id, int requested) {
        return products.findById(id)
                .filter(Product::isActive)
                .<DomainException>map(product -> new InsufficientStockException(
                        id,
                        product.sku().value(),
                        requested,
                        product.details().stock().units()))
                .orElseGet(() -> new ProductUnavailableException(id));
    }

    private static SortedMap<UUID, Integer> inLockOrder(List<StockRequest> requests) {
        SortedMap<UUID, Integer> merged = new TreeMap<>();
        requests.forEach(request -> merged.merge(request.productId(), request.quantity(), Integer::sum));
        return merged;
    }
}
