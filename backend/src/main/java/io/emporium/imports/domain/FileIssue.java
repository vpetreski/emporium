package io.emporium.imports.domain;

public record FileIssue(Severity severity, IssueCode code, String message) {

    public static FileIssue error(IssueCode code, String message) {
        return new FileIssue(Severity.ERROR, code, message);
    }

    public static FileIssue warning(IssueCode code, String message) {
        return new FileIssue(Severity.WARNING, code, message);
    }
}
