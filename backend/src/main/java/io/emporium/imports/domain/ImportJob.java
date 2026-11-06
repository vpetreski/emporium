package io.emporium.imports.domain;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ImportJob(
        UUID id,
        String fileName,
        long fileSize,
        String sha256,
        boolean strict,
        ImportStatus status,
        ImportReport report,
        String createdBy,
        Instant createdAt,
        @Nullable String appliedBy,
        @Nullable Instant appliedAt) {

    public static final int MAX_FILE_NAME_LENGTH = 255;

    public static ImportJob received(
            @Nullable String fileName, byte[] content, boolean strict, ImportReport report, String user, Instant now) {
        ImportStatus status = report.hasFileErrors() ? ImportStatus.REJECTED : ImportStatus.VALIDATED;
        return new ImportJob(
                UUID.randomUUID(),
                cleanFileName(fileName),
                content.length,
                sha256(content),
                strict,
                status,
                report,
                user,
                now,
                null,
                null);
    }

    public ImportCounts counts() {
        return report.counts();
    }

    public boolean canApply() {
        return status == ImportStatus.VALIDATED && !(strict && counts().rejected() > 0);
    }

    public void requireApplicable() {
        switch (status) {
            case REJECTED -> throw new ImportRejectedException(id);
            case APPLIED -> throw new ImportAlreadyAppliedException(id);
            case VALIDATED -> {
                if (strict && counts().rejected() > 0) {
                    throw new ImportHasErrorsException(counts().rejected());
                }
            }
        }
    }

    public ImportJob applied(ImportReport appliedReport, String user, Instant now) {
        requireApplicable();
        return new ImportJob(
                id,
                fileName,
                fileSize,
                sha256,
                strict,
                ImportStatus.APPLIED,
                appliedReport,
                createdBy,
                createdAt,
                user,
                now);
    }

    public ImportJobOverview overview() {
        return new ImportJobOverview(
                id,
                fileName,
                fileSize,
                strict,
                status,
                counts(),
                canApply(),
                createdBy,
                createdAt,
                appliedBy,
                appliedAt);
    }

    private static String cleanFileName(@Nullable String fileName) {
        String name = fileName == null
                ? ""
                : fileName.replaceAll("^.*[/\\\\]", "")
                        .replaceAll("\\p{Cntrl}", "")
                        .strip();
        if (name.isEmpty()) {
            return "upload.csv";
        }
        return name.length() > MAX_FILE_NAME_LENGTH ? name.substring(0, MAX_FILE_NAME_LENGTH) : name;
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
