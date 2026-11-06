package io.emporium.catalog.domain;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public final class CategoryDirectory {

    private final Map<String, Category> byKey = new HashMap<>();

    public CategoryDirectory(Collection<Category> existing) {
        existing.forEach(this::canonical);
    }

    public Category canonical(Category category) {
        return byKey.computeIfAbsent(category.key(), key -> category);
    }
}
