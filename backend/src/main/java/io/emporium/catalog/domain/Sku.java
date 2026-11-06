package io.emporium.catalog.domain;

import io.emporium.shared.domain.InvalidValueException;
import java.util.Locale;
import java.util.regex.Pattern;

public record Sku(String value) {

    public static final int MAX_LENGTH = 64;
    private static final Pattern FORMAT = Pattern.compile("[A-Z0-9]+(?:[-_.][A-Z0-9]+)*");

    public Sku {
        String normalized = value == null ? "" : value.strip().toUpperCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new InvalidValueException("is required");
        }
        if (normalized.length() > MAX_LENGTH) {
            throw new InvalidValueException("must be at most " + MAX_LENGTH + " characters");
        }
        if (!FORMAT.matcher(normalized).matches()) {
            throw new InvalidValueException("may contain only letters, digits and single '-', '_' or '.' separators");
        }
        value = normalized;
    }

    @Override
    public String toString() {
        return value;
    }
}
