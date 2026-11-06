package io.emporium.shared.domain;

public class InvalidValueException extends DomainException {

    public InvalidValueException(String message) {
        super(ErrorCode.VALIDATION_FAILED, message);
    }
}
