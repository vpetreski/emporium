package io.emporium.catalog.domain;

import io.emporium.shared.domain.InvalidValueException;
import io.emporium.shared.domain.PlainText;

public record ProductName(String value) {

    public static final int MAX_LENGTH = 200;

    public ProductName {
        String normalized = value == null ? "" : value.strip();
        if (normalized.isEmpty()) {
            throw new InvalidValueException("is required");
        }
        if (normalized.length() > MAX_LENGTH) {
            throw new InvalidValueException("must be at most " + MAX_LENGTH + " characters");
        }
        if (PlainText.containsMarkup(normalized)) {
            throw new InvalidValueException("must be plain text; HTML or other markup is not allowed");
        }
        if (PlainText.containsControlCharacters(normalized, false)) {
            throw new InvalidValueException("must not contain control characters");
        }
        value = normalized;
    }

    @Override
    public String toString() {
        return value;
    }
}
