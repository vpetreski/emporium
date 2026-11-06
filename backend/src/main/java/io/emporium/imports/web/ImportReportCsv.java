package io.emporium.imports.web;

import io.emporium.imports.domain.FileIssue;
import io.emporium.imports.domain.ImportJob;
import io.emporium.imports.domain.RowIssue;
import io.emporium.imports.domain.RowResult;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

final class ImportReportCsv {

    private static final String BYTE_ORDER_MARK = "﻿";
    private static final List<String> HEADER =
            List.of("line", "sku", "outcome", "severity", "code", "column", "value", "message");

    private ImportReportCsv() {}

    static byte[] render(ImportJob job) {
        StringBuilder csv = new StringBuilder(BYTE_ORDER_MARK).append(line(HEADER));
        for (FileIssue issue : job.report().fileIssues()) {
            csv.append(line(
                    Stream.of("", "", "", issue.severity().name(), issue.code().name(), "", "", issue.message())
                            .toList()));
        }
        for (RowResult row : job.report().rows()) {
            for (RowIssue issue : row.issues()) {
                csv.append(line(Stream.of(
                                String.valueOf(row.line()),
                                row.sku(),
                                row.outcome().name(),
                                issue.severity().name(),
                                issue.code().name(),
                                issue.column(),
                                issue.value(),
                                issue.message())
                        .toList()));
            }
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String line(List<@Nullable String> cells) {
        return cells.stream().map(ImportReportCsv::cell).collect(Collectors.joining(",", "", "\r\n"));
    }

    private static String cell(@Nullable String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
