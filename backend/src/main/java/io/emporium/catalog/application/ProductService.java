package io.emporium.catalog.application;

import io.emporium.catalog.api.ProductDraft;
import io.emporium.catalog.domain.CategoryDirectory;
import io.emporium.catalog.domain.CategorySummary;
import io.emporium.catalog.domain.Product;
import io.emporium.catalog.domain.ProductDetails;
import io.emporium.catalog.domain.ProductFilter;
import io.emporium.catalog.domain.ProductNotFoundException;
import io.emporium.catalog.domain.ProductRepository;
import io.emporium.catalog.domain.ProductVersionMismatchException;
import io.emporium.shared.domain.Page;
import io.emporium.shared.domain.PageQuery;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProductService {

    private final ProductRepository products;
    private final Clock clock;

    public ProductService(ProductRepository products, Clock clock) {
        this.products = products;
        this.clock = clock;
    }

    public Product create(ProductDraft draft) {
        ProductDetails details = withCanonicalCategory(toDetails(draft));
        return products.insert(Product.create(details, clock.instant()));
    }

    @Transactional(readOnly = true)
    public Product get(UUID id) {
        return products.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    public Product update(UUID id, long expectedVersion, ProductDraft draft) {
        Product current = current(id, expectedVersion);
        ProductDetails details = withCanonicalCategory(toDetails(draft));
        if (current.details().equals(details)) {
            return current;
        }
        return products.update(current.revise(details, clock.instant()));
    }

    public Product archive(UUID id, long expectedVersion) {
        Product current = current(id, expectedVersion);
        return current.isActive() ? products.update(current.archive(clock.instant())) : current;
    }

    public Product restore(UUID id, long expectedVersion) {
        Product current = current(id, expectedVersion);
        return current.isActive() ? current : products.update(current.restore(clock.instant()));
    }

    public void delete(UUID id, long expectedVersion) {
        current(id, expectedVersion);
        products.delete(id, expectedVersion);
    }

    @Transactional(readOnly = true)
    public Page<Product> list(ProductFilter filter, PageQuery page) {
        return products.list(filter, page);
    }

    @Transactional(readOnly = true)
    public List<CategorySummary> categories() {
        return products.activeCategories();
    }

    static ProductDetails toDetails(ProductDraft draft) {
        return ProductDetails.of(
                draft.sku(),
                draft.name(),
                draft.description(),
                draft.category(),
                draft.price(),
                draft.stock(),
                draft.weightKg());
    }

    private ProductDetails withCanonicalCategory(ProductDetails details) {
        CategoryDirectory categories = new CategoryDirectory(products.allCategories());
        return details.withCategory(categories.canonical(details.category()));
    }

    private Product current(UUID id, long expectedVersion) {
        Product product = get(id);
        if (product.version() != expectedVersion) {
            throw new ProductVersionMismatchException(id, expectedVersion, product.version());
        }
        return product;
    }
}
