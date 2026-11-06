package io.emporium.catalog.domain;

import io.emporium.shared.domain.InvalidValueException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record Weight(BigDecimal kilograms) {

    public static final int SCALE = 3;
    public static final BigDecimal MAX_KILOGRAMS = new BigDecimal("10000");

    public Weight {
        Objects.requireNonNull(kilograms, "kilograms");
        if (kilograms.signum() < 0) {
            throw new InvalidValueException("must be zero or greater");
        }
        if (kilograms.compareTo(MAX_KILOGRAMS) > 0) {
            throw new InvalidValueException("must be at most " + MAX_KILOGRAMS + " kg");
        }
        if (kilograms.stripTrailingZeros().scale() > SCALE) {
            throw new InvalidValueException("must have at most 3 decimal places");
        }
        kilograms = kilograms.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    @Override
    public String toString() {
        return kilograms.toPlainString();
    }
}
