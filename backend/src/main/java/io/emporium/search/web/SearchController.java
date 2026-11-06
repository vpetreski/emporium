package io.emporium.search.web;

import io.emporium.search.application.SearchService;
import io.emporium.search.domain.ProductHit;
import io.emporium.search.domain.SearchCriteria;
import io.emporium.search.domain.SortOrder;
import io.emporium.shared.domain.Money;
import io.emporium.shared.domain.PageQuery;
import io.emporium.shared.domain.Violations;
import io.emporium.shared.web.PageResponse;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SearchController {

    private final SearchService search;

    SearchController(SearchService search) {
        this.search = search;
    }

    @GetMapping("/api/v1/search/products")
    PageResponse<ProductHitResponse> searchProducts(
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(required = false) @Nullable String category,
            @RequestParam(required = false) @Nullable BigDecimal minPrice,
            @RequestParam(required = false) @Nullable BigDecimal maxPrice,
            @RequestParam(defaultValue = "false") boolean inStock,
            @RequestParam(defaultValue = "RELEVANCE") SortOrder sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size) {
        Violations violations = new Violations();
        Money min = minPrice == null ? null : violations.capture("minPrice", () -> Money.of(minPrice));
        Money max = maxPrice == null ? null : violations.capture("maxPrice", () -> Money.of(maxPrice));
        violations.throwIfAny();
        SearchCriteria criteria = new SearchCriteria(q, category, min, max, inStock, sort, new PageQuery(page, size));
        return PageResponse.of(search.search(criteria), ProductHitResponse::from);
    }

    record ProductHitResponse(
            UUID id,
            String sku,
            String name,
            String description,
            String category,
            String price,
            String currency,
            int stock,
            boolean inStock) {

        static ProductHitResponse from(ProductHit hit) {
            return new ProductHitResponse(
                    hit.id(),
                    hit.sku(),
                    hit.name(),
                    hit.description(),
                    hit.category(),
                    hit.price().toString(),
                    Money.CURRENCY,
                    hit.stock(),
                    hit.stock() > 0);
        }
    }
}
