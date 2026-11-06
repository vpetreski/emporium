package io.emporium.catalog.domain;

import io.emporium.shared.domain.InvalidValueException;
import io.emporium.shared.domain.PlainText;
import java.util.Locale;

public record Category(String name) {

    public static final int MAX_LENGTH = 60;

    public Category {
        String normalized = name == null ? "" : name.strip().replaceAll("\\s+", " ");
        if (normalized.isEmpty()) {
            throw new InvalidValueException("is required");
        }
        if (normalized.length() > MAX_LENGTH) {
            throw new InvalidValueException("must be at most " + MAX_LENGTH + " characters");
        }
        if (PlainText.containsMarkup(normalized) || PlainText.containsControlCharacters(normalized, false)) {
            throw new InvalidValueException("must be plain text");
        }
        name = normalized;
    }

    public String key() {
        return name.toLowerCase(Locale.ROOT);
    }

    @Override
    public String toString() {
        return name;
    }
}
