package io.emporium.imports.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.UUID;

public class ImportAlreadyAppliedException extends DomainException {

    public ImportAlreadyAppliedException(UUID id) {
        super(ErrorCode.IMPORT_ALREADY_APPLIED, "Import " + id + " has already been applied");
    }
}
