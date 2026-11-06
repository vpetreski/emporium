package io.emporium.imports.domain;

import io.emporium.catalog.api.ProductDraft;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record ParsedRow(int line, boolean blank, @Nullable ProductDraft draft, List<RowIssue> issues) {

    public ParsedRow {
        issues = List.copyOf(issues);
    }

    public boolean hasErrors() {
        return issues.stream().anyMatch(issue -> issue.severity() == Severity.ERROR);
    }

    public boolean hasErrorIn(String column) {
        return issues.stream().anyMatch(issue -> issue.severity() == Severity.ERROR && column.equals(issue.column()));
    }
}
