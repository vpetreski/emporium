package io.emporium.catalog.api;

import java.util.List;
import java.util.Map;

public interface ProductImports {

    DraftCheck check(ProductDraft draft);

    Map<String, ImportDecision> plan(List<ProductDraft> drafts);

    Map<String, ImportDecision> apply(List<ProductDraft> drafts);
}
