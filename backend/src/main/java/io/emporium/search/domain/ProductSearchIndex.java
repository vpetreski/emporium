package io.emporium.search.domain;

import io.emporium.shared.domain.Page;

public interface ProductSearchIndex {

    Page<ProductHit> search(SearchCriteria criteria);
}
