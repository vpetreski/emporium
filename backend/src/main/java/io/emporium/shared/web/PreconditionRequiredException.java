package io.emporium.shared.web;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;

public class PreconditionRequiredException extends DomainException {

    public PreconditionRequiredException() {
        super(
                ErrorCode.PRECONDITION_REQUIRED,
                "This request must send an If-Match header with the entity tag of the version being changed");
    }
}
