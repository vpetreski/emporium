package io.emporium.imports.web;

import io.emporium.imports.domain.FileIssue;
import io.emporium.imports.domain.ImportCounts;
import io.emporium.imports.domain.ImportJob;
import io.emporium.imports.domain.ImportStatus;
import io.emporium.imports.domain.RowResult;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ImportJobResponse(
        UUID id,
        String fileName,
        long fileSize,
        String sha256,
        boolean strict,
        ImportStatus status,
        boolean canApply,
        ImportCounts counts,
        List<FileIssue> fileIssues,
        List<RowResult> rows,
        String createdBy,
        Instant createdAt,
        @Nullable String appliedBy,
        @Nullable Instant appliedAt) {

    static ImportJobResponse from(ImportJob job) {
        return new ImportJobResponse(
                job.id(),
                job.fileName(),
                job.fileSize(),
                job.sha256(),
                job.strict(),
                job.status(),
                job.canApply(),
                job.counts(),
                job.report().fileIssues(),
                job.report().rows(),
                job.createdBy(),
                job.createdAt(),
                job.appliedBy(),
                job.appliedAt());
    }
}
