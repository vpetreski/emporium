package io.emporium.imports.domain;

import java.util.List;

public record ImportCounts(
        int totalRows, int create, int update, int unchanged, int superseded, int rejected, int skipped, int warnings) {

    public static final ImportCounts NONE = new ImportCounts(0, 0, 0, 0, 0, 0, 0, 0);

    public static ImportCounts of(List<RowResult> rows) {
        return new ImportCounts(
                rows.size(),
                count(rows, RowOutcome.CREATE),
                count(rows, RowOutcome.UPDATE),
                count(rows, RowOutcome.UNCHANGED),
                count(rows, RowOutcome.SUPERSEDED),
                count(rows, RowOutcome.REJECTED),
                count(rows, RowOutcome.SKIPPED),
                (int) rows.stream()
                        .flatMap(row -> row.issues().stream())
                        .filter(issue -> issue.severity() == Severity.WARNING)
                        .count());
    }

    private static int count(List<RowResult> rows, RowOutcome outcome) {
        return (int) rows.stream().filter(row -> row.outcome() == outcome).count();
    }
}
