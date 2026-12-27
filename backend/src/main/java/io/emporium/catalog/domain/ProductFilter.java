package io.emporium.catalog.domain;

import io.emporium.shared.domain.PlainText;
import org.jspecify.annotations.Nullable;

public record ProductFilter(@Nullable String text, StatusFilter status) {

    public ProductFilter {
        PlainText.requirePrintable("q", text);
    }

    public enum StatusFilter {
        ACTIVE,
        ARCHIVED,
        ALL
    }
}
