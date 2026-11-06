package io.emporium.shared.domain;

import java.util.List;
import java.util.Map;

public class ValidationFailedException extends DomainException {

    private final List<Violation> violations;

    public ValidationFailedException(List<Violation> violations) {
        super(ErrorCode.VALIDATION_FAILED, "The request contains invalid values");
        this.violations = List.copyOf(violations);
    }

    public List<Violation> violations() {
        return violations;
    }

    @Override
    public Map<String, Object> details() {
        return Map.of("errors", violations);
    }
}
