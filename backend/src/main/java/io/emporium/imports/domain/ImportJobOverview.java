package io.emporium.imports.domain;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ImportJobOverview(
        UUID id,
        String fileName,
        long fileSize,
        boolean strict,
        ImportStatus status,
        ImportCounts counts,
        boolean canApply,
        String createdBy,
        Instant createdAt,
        @Nullable String appliedBy,
        @Nullable Instant appliedAt) {}
