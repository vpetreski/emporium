package io.emporium.imports.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import java.util.UUID;

public class ImportRejectedException extends DomainException {

    public ImportRejectedException(UUID id) {
        super(
                ErrorCode.IMPORT_REJECTED,
                "Import " + id + " was rejected because the file itself is invalid; fix the file and upload it again");
    }
}
