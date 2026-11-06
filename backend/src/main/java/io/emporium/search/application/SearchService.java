package io.emporium.search.application;

import io.emporium.search.domain.ProductHit;
import io.emporium.search.domain.ProductSearchIndex;
import io.emporium.search.domain.SearchCriteria;
import io.emporium.shared.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SearchService {

    private final ProductSearchIndex index;

    public SearchService(ProductSearchIndex index) {
        this.index = index;
    }

    @Transactional(readOnly = true)
    public Page<ProductHit> search(SearchCriteria criteria) {
        return index.search(criteria);
    }
}
