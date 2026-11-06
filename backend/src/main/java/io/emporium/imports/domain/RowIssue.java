package io.emporium.imports.domain;

import org.jspecify.annotations.Nullable;

public record RowIssue(
        Severity severity,
        IssueCode code,
        @Nullable String column,
        @Nullable String value,
        String message) {

    public static RowIssue error(IssueCode code, @Nullable String column, @Nullable String value, String message) {
        return new RowIssue(Severity.ERROR, code, column, value, message);
    }

    public static RowIssue warning(IssueCode code, @Nullable String column, @Nullable String value, String message) {
        return new RowIssue(Severity.WARNING, code, column, value, message);
    }
}
