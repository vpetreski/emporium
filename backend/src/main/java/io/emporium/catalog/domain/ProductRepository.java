package io.emporium.catalog.domain;

import io.emporium.shared.domain.Page;
import io.emporium.shared.domain.PageQuery;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository {

    Optional<Product> findById(UUID id);

    List<Product> findByIds(Collection<UUID> ids);

    List<Product> findBySkus(Collection<Sku> skus, boolean lockForUpdate);

    Product insert(Product product);

    Product update(Product product);

    void delete(UUID id, long expectedVersion);

    void insertAll(List<Product> products);

    void updateAll(List<Product> products);

    Page<Product> list(ProductFilter filter, PageQuery page);

    List<CategorySummary> activeCategories();

    List<Category> allCategories();

    Optional<Product> reserveStock(UUID id, int quantity, Instant now);

    void releaseStock(UUID id, int quantity, Instant now);
}
