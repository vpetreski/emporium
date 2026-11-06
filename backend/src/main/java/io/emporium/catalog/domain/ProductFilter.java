package io.emporium.catalog.domain;

import org.jspecify.annotations.Nullable;

public record ProductFilter(@Nullable String text, StatusFilter status) {

    public enum StatusFilter {
        ACTIVE,
        ARCHIVED,
        ALL
    }
}
