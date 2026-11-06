package io.emporium.shared.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

public final class Violations {

    private final List<Violation> violations = new ArrayList<>();

    public <T> @Nullable T capture(String field, Supplier<T> factory) {
        try {
            return factory.get();
        } catch (InvalidValueException e) {
            violations.add(new Violation(field, e.getMessage()));
            return null;
        }
    }

    public static <T> T required(@Nullable T value) {
        if (value == null) {
            throw new InvalidValueException("is required");
        }
        return value;
    }

    public boolean isEmpty() {
        return violations.isEmpty();
    }

    public List<Violation> list() {
        return List.copyOf(violations);
    }

    public void throwIfAny() {
        if (!violations.isEmpty()) {
            throw new ValidationFailedException(violations);
        }
    }
}
