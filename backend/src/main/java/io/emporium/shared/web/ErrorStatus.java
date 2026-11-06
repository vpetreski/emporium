package io.emporium.shared.web;

import io.emporium.shared.domain.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

public final class ErrorStatus {

    private ErrorStatus() {}

    public static HttpStatus of(ErrorCode code) {
        return switch (code) {
            case VALIDATION_FAILED, MALFORMED_REQUEST, IDEMPOTENCY_KEY_REQUIRED -> HttpStatus.BAD_REQUEST;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case PAYMENT_DECLINED -> HttpStatus.PAYMENT_REQUIRED;
            case ACCESS_DENIED -> HttpStatus.FORBIDDEN;
            case RESOURCE_NOT_FOUND, PRODUCT_NOT_FOUND, ORDER_NOT_FOUND, IMPORT_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case METHOD_NOT_ALLOWED -> HttpStatus.METHOD_NOT_ALLOWED;
            case SKU_ALREADY_EXISTS,
                    PRODUCT_IN_USE,
                    PRODUCT_UNAVAILABLE,
                    INSUFFICIENT_STOCK,
                    PRICE_CHANGED,
                    CHECKOUT_IN_PROGRESS,
                    INVALID_ORDER_TRANSITION,
                    IMPORT_ALREADY_APPLIED -> HttpStatus.CONFLICT;
            case VERSION_MISMATCH -> HttpStatus.PRECONDITION_FAILED;
            case FILE_TOO_LARGE -> HttpStatus.valueOf(413);
            case UNSUPPORTED_MEDIA_TYPE -> HttpStatus.UNSUPPORTED_MEDIA_TYPE;
            case IDEMPOTENCY_KEY_REUSED, IMPORT_REJECTED, IMPORT_HAS_ERRORS -> HttpStatus.valueOf(422);
            case PRECONDITION_REQUIRED -> HttpStatus.PRECONDITION_REQUIRED;
            case INTERNAL_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    public static ErrorCode codeFor(HttpStatusCode status) {
        return switch (status.value()) {
            case 401 -> ErrorCode.UNAUTHENTICATED;
            case 403 -> ErrorCode.ACCESS_DENIED;
            case 404 -> ErrorCode.RESOURCE_NOT_FOUND;
            case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
            case 413 -> ErrorCode.FILE_TOO_LARGE;
            case 415 -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
            default -> status.is5xxServerError() ? ErrorCode.INTERNAL_ERROR : ErrorCode.MALFORMED_REQUEST;
        };
    }
}
