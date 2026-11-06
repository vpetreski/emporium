package io.emporium.imports.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;

public class ImportHasErrorsException extends DomainException {

    public ImportHasErrorsException(long rejectedRows) {
        super(
                ErrorCode.IMPORT_HAS_ERRORS,
                "Strict mode applies all rows or none, and " + rejectedRows + " row(s) are rejected");
    }
}
