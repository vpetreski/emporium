package io.emporium.search.domain;

import io.emporium.shared.domain.InvalidValueException;
import io.emporium.shared.domain.Money;
import io.emporium.shared.domain.PageQuery;
import io.emporium.shared.domain.PlainText;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public record SearchCriteria(
        @Nullable String text,
        @Nullable String category,
        @Nullable Money minPrice,
        @Nullable Money maxPrice,
        boolean inStockOnly,
        SortOrder sort,
        PageQuery page) {

    public static final int MAX_TEXT_LENGTH = 100;

    public SearchCriteria {
        text = blankToNull(PlainText.requirePrintable("q", text));
        category = blankToNull(PlainText.requirePrintable("category", category));
        Objects.requireNonNull(sort, "sort");
        Objects.requireNonNull(page, "page");
        if (text != null && text.length() > MAX_TEXT_LENGTH) {
            throw new InvalidValueException("q must be at most " + MAX_TEXT_LENGTH + " characters");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new InvalidValueException("minPrice must not be greater than maxPrice");
        }
    }

    public List<String> terms() {
        if (text == null) {
            return List.of();
        }
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(term -> !term.isEmpty())
                .toList();
    }

    public boolean hasText() {
        return !terms().isEmpty();
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
