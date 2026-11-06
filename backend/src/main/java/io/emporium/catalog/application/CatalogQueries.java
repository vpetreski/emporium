package io.emporium.catalog.application;

import io.emporium.catalog.api.ProductCatalog;
import io.emporium.catalog.api.ProductSnapshot;
import io.emporium.catalog.domain.Product;
import io.emporium.catalog.domain.ProductRepository;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CatalogQueries implements ProductCatalog {

    private final ProductRepository products;

    CatalogQueries(ProductRepository products) {
        this.products = products;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, ProductSnapshot> findByIds(Collection<UUID> ids) {
        return products.findByIds(ids).stream()
                .map(CatalogQueries::snapshot)
                .collect(Collectors.toMap(ProductSnapshot::id, Function.identity()));
    }

    static ProductSnapshot snapshot(Product product) {
        return new ProductSnapshot(
                product.id(),
                product.sku().value(),
                product.details().name().value(),
                product.details().price(),
                product.details().stock().units(),
                product.isActive());
    }
}
