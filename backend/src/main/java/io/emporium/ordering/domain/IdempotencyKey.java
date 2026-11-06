package io.emporium.ordering.domain;

import io.emporium.shared.domain.InvalidValueException;
import java.util.regex.Pattern;

public record IdempotencyKey(String value) {

    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9._:-]{8,128}");

    public IdempotencyKey {
        if (value == null || value.isBlank()) {
            throw new IdempotencyKeyRequiredException();
        }
        if (!FORMAT.matcher(value).matches()) {
            throw new InvalidValueException(
                    "Idempotency-Key must be 8 to 128 characters of letters, digits, '.', '_', ':' or '-'");
        }
    }
}
