package io.emporium.ordering.domain;

import io.emporium.shared.domain.InvalidValueException;

public record Quantity(int value) {

    public static final int MAX_PER_LINE = 100;

    public Quantity {
        if (value < 1 || value > MAX_PER_LINE) {
            throw new InvalidValueException("quantity must be between 1 and " + MAX_PER_LINE);
        }
    }
}
