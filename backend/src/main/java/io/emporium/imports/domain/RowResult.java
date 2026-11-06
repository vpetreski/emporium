package io.emporium.imports.domain;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record RowResult(
        int line, @Nullable String sku, @Nullable String name, RowOutcome outcome, List<RowIssue> issues) {

    public RowResult {
        issues = List.copyOf(issues);
    }
}
