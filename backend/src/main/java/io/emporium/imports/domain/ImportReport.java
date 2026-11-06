package io.emporium.imports.domain;

import java.util.List;

public record ImportReport(List<FileIssue> fileIssues, List<RowResult> rows) {

    public ImportReport {
        fileIssues = List.copyOf(fileIssues);
        rows = List.copyOf(rows);
    }

    public static ImportReport rejected(List<FileIssue> fileIssues) {
        return new ImportReport(fileIssues, List.of());
    }

    public boolean hasFileErrors() {
        return fileIssues.stream().anyMatch(issue -> issue.severity() == Severity.ERROR);
    }

    public ImportCounts counts() {
        return ImportCounts.of(rows);
    }
}
