package io.emporium.catalog.domain;

import io.emporium.shared.domain.InvalidValueException;

public record Stock(int units) {

    public static final int MAX_UNITS = 1_000_000;

    public Stock {
        if (units < 0) {
            throw new InvalidValueException("must be zero or greater");
        }
        if (units > MAX_UNITS) {
            throw new InvalidValueException("must be at most " + MAX_UNITS);
        }
    }

    public boolean isEmpty() {
        return units == 0;
    }
}
