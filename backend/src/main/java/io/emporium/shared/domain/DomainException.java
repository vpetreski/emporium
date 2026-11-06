package io.emporium.shared.domain;

import java.util.Map;

public abstract class DomainException extends RuntimeException {

    private final ErrorCode code;

    protected DomainException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public ErrorCode code() {
        return code;
    }

    public Map<String, Object> details() {
        return Map.of();
    }
}
