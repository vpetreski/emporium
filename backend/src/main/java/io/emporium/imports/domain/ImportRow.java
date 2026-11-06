package io.emporium.imports.domain;

import io.emporium.catalog.api.ProductDraft;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

public final class ImportRow {

    private final int line;
    private final @Nullable String sku;
    private final @Nullable String name;
    private final @Nullable ProductDraft draft;
    private final List<RowIssue> issues;
    private @Nullable RowOutcome outcome;

    public ImportRow(
            int line,
            @Nullable String sku,
            @Nullable String name,
            @Nullable ProductDraft draft,
            List<RowIssue> issues,
            boolean blank) {
        this.line = line;
        this.sku = sku;
        this.name = name;
        this.draft = draft;
        this.issues = new ArrayList<>(issues);
        boolean hasErrors = issues.stream().anyMatch(issue -> issue.severity() == Severity.ERROR);
        this.outcome = blank ? RowOutcome.SKIPPED : hasErrors || draft == null ? RowOutcome.REJECTED : null;
    }

    public int line() {
        return line;
    }

    public @Nullable String sku() {
        return sku;
    }

    public @Nullable ProductDraft draft() {
        return draft;
    }

    public boolean isPending() {
        return outcome == null;
    }

    public boolean isRejected() {
        return outcome == RowOutcome.REJECTED;
    }

    public boolean isBlank() {
        return outcome == RowOutcome.SKIPPED;
    }

    public void supersede(RowIssue reason) {
        issues.add(reason);
        outcome = RowOutcome.SUPERSEDED;
    }

    public void reject(RowIssue reason) {
        issues.add(reason);
        outcome = RowOutcome.REJECTED;
    }

    public void decide(RowOutcome decided) {
        outcome = decided;
    }

    public RowResult toResult() {
        if (outcome == null) {
            throw new IllegalStateException("Row " + line + " has no outcome yet");
        }
        return new RowResult(line, sku, name, outcome, issues);
    }
}
