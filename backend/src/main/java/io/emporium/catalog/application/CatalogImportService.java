package io.emporium.catalog.application;

import io.emporium.catalog.api.DraftCheck;
import io.emporium.catalog.api.ImportDecision;
import io.emporium.catalog.api.ProductDraft;
import io.emporium.catalog.api.ProductImports;
import io.emporium.catalog.domain.CategoryDirectory;
import io.emporium.catalog.domain.Product;
import io.emporium.catalog.domain.ProductDetails;
import io.emporium.catalog.domain.ProductRepository;
import io.emporium.catalog.domain.Sku;
import io.emporium.shared.domain.InvalidValueException;
import io.emporium.shared.domain.ValidationFailedException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CatalogImportService implements ProductImports {

    private final ProductRepository products;
    private final Clock clock;

    CatalogImportService(ProductRepository products, Clock clock) {
        this.products = products;
        this.clock = clock;
    }

    @Override
    public DraftCheck check(ProductDraft draft) {
        String sku = normalizedSku(draft.sku());
        try {
            return new DraftCheck(sku, toDraft(ProductService.toDetails(draft)), List.of());
        } catch (ValidationFailedException e) {
            return new DraftCheck(sku, null, e.violations());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, ImportDecision> plan(List<ProductDraft> drafts) {
        return decide(drafts, false).decisions();
    }

    @Override
    @Transactional
    public Map<String, ImportDecision> apply(List<ProductDraft> drafts) {
        Plan plan = decide(drafts, true);
        products.insertAll(plan.creates());
        products.updateAll(plan.updates());
        return plan.decisions();
    }

    private Plan decide(List<ProductDraft> drafts, boolean lockForUpdate) {
        List<ProductDetails> incoming =
                drafts.stream().map(ProductService::toDetails).toList();
        Map<Sku, Product> existing =
                products.findBySkus(incoming.stream().map(ProductDetails::sku).toList(), lockForUpdate).stream()
                        .collect(Collectors.toMap(Product::sku, Function.identity()));
        CategoryDirectory categories = new CategoryDirectory(products.allCategories());
        Instant now = clock.instant();
        Plan plan = new Plan(new LinkedHashMap<>(), new ArrayList<>(), new ArrayList<>());
        for (ProductDetails proposed : incoming) {
            ProductDetails details = proposed.withCategory(categories.canonical(proposed.category()));
            String sku = details.sku().value();
            if (plan.decisions().containsKey(sku)) {
                throw new IllegalArgumentException("SKU " + sku + " appears more than once in one import batch");
            }
            plan.decisions().put(sku, decide(existing.get(details.sku()), details, now, plan));
        }
        return plan;
    }

    private static ImportDecision decide(@Nullable Product current, ProductDetails details, Instant now, Plan plan) {
        if (current == null) {
            plan.creates().add(Product.create(details, now));
            return ImportDecision.CREATE;
        }
        if (!current.isActive()) {
            return ImportDecision.ARCHIVED;
        }
        if (current.details().equals(details)) {
            return ImportDecision.UNCHANGED;
        }
        plan.updates().add(current.revise(details, now));
        return ImportDecision.UPDATE;
    }

    private static @Nullable String normalizedSku(@Nullable String raw) {
        try {
            return new Sku(raw).value();
        } catch (InvalidValueException e) {
            return null;
        }
    }

    private static ProductDraft toDraft(ProductDetails details) {
        return new ProductDraft(
                details.sku().value(),
                details.name().value(),
                details.description().value(),
                details.category().name(),
                details.price().amount(),
                details.stock().units(),
                details.weight() == null ? null : details.weight().kilograms());
    }

    private record Plan(Map<String, ImportDecision> decisions, List<Product> creates, List<Product> updates) {}
}
