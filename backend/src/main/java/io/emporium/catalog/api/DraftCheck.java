package io.emporium.catalog.api;

import io.emporium.shared.domain.Violation;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record DraftCheck(@Nullable String sku, @Nullable ProductDraft normalized, List<Violation> violations) {

    public DraftCheck {
        violations = List.copyOf(violations);
    }

    public boolean valid() {
        return violations.isEmpty();
    }
}
