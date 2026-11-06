package io.emporium.imports.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.UUID;

public class ImportNotFoundException extends DomainException {

    public ImportNotFoundException(UUID id) {
        super(ErrorCode.IMPORT_NOT_FOUND, "Import " + id + " does not exist");
    }
}
