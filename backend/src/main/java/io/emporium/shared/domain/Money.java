package io.emporium.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record Money(BigDecimal amount) implements Comparable<Money> {

    public static final String CURRENCY = "USD";
    public static final int SCALE = 2;
    public static final int MAX_INTEGER_DIGITS = 10;
    public static final Money ZERO = new Money(BigDecimal.ZERO);

    public Money {
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() < 0) {
            throw new InvalidValueException("must not be negative");
        }
        BigDecimal plain = amount.stripTrailingZeros();
        if (plain.scale() > SCALE) {
            throw new InvalidValueException("must have at most 2 decimal places");
        }
        // Checked before setScale, which would write out every digit of an amount such as 1e100000000.
        if ((long) plain.precision() - plain.scale() > MAX_INTEGER_DIGITS) {
            throw new InvalidValueException(
                    "must have at most " + MAX_INTEGER_DIGITS + " digits before the decimal point");
        }
        amount = amount.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    public static Money of(BigDecimal amount) {
        return new Money(amount);
    }

    public static Money of(String amount) {
        try {
            return new Money(new BigDecimal(amount.strip()));
        } catch (NumberFormatException e) {
            throw new InvalidValueException("must be a decimal amount such as 19.99");
        }
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money times(int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity must not be negative");
        }
        return new Money(amount.multiply(BigDecimal.valueOf(quantity)));
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    @Override
    public int compareTo(Money other) {
        return amount.compareTo(other.amount);
    }

    @Override
    public String toString() {
        return amount.toPlainString();
    }
}
