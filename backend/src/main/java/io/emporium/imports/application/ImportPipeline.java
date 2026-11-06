package io.emporium.imports.application;

import io.emporium.catalog.api.DraftCheck;
import io.emporium.catalog.api.ImportDecision;
import io.emporium.catalog.api.ProductDraft;
import io.emporium.catalog.api.ProductImports;
import io.emporium.imports.domain.DuplicateSkuPolicy;
import io.emporium.imports.domain.FileIssue;
import io.emporium.imports.domain.ImportHasErrorsException;
import io.emporium.imports.domain.ImportReport;
import io.emporium.imports.domain.ImportRow;
import io.emporium.imports.domain.IssueCode;
import io.emporium.imports.domain.ParsedRow;
import io.emporium.imports.domain.ProductCsvHeader;
import io.emporium.imports.domain.ProductRowParser;
import io.emporium.imports.domain.RowIssue;
import io.emporium.imports.domain.RowOutcome;
import io.emporium.imports.parser.CsvFormatException;
import io.emporium.imports.parser.CsvReader;
import io.emporium.imports.parser.CsvRecord;
import io.emporium.shared.domain.Violation;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
public class ImportPipeline {

    private final ProductImports catalog;
    private final ImportProperties properties;

    public ImportPipeline(ProductImports catalog, ImportProperties properties) {
        this.catalog = catalog;
        this.properties = properties;
    }

    public ImportReport preview(byte[] content) {
        return run(content, false, false);
    }

    public ImportReport apply(byte[] content, boolean strict) {
        return run(content, strict, true);
    }

    private ImportReport run(byte[] content, boolean strict, boolean write) {
        ParsedFile file = read(content);
        if (file.header() == null) {
            return ImportReport.rejected(file.issues());
        }
        ProductRowParser parser = new ProductRowParser(file.header());
        List<ImportRow> rows = file.records().stream()
                .map(record -> analyse(file.header(), parser, record))
                .toList();
        DuplicateSkuPolicy.apply(rows);
        List<ImportRow> pending = rows.stream().filter(ImportRow::isPending).toList();
        List<ProductDraft> drafts = pending.stream().map(ImportRow::draft).toList();
        Map<String, ImportDecision> decisions = catalog.plan(drafts);
        if (write) {
            long rejected = rows.stream().filter(ImportRow::isRejected).count()
                    + decisions.values().stream()
                            .filter(decision -> decision == ImportDecision.ARCHIVED)
                            .count();
            if (strict && rejected > 0) {
                throw new ImportHasErrorsException(rejected);
            }
            decisions = catalog.apply(drafts);
        }
        for (ImportRow row : pending) {
            settle(row, decisions.get(row.sku()));
        }
        return new ImportReport(
                file.issues(), rows.stream().map(ImportRow::toResult).toList());
    }

    private ImportRow analyse(ProductCsvHeader header, ProductRowParser parser, CsvRecord record) {
        ParsedRow parsed = parser.parse(record);
        if (parsed.blank()) {
            return new ImportRow(record.line(), null, null, null, List.of(), true);
        }
        String rawSku = blankToNull(header.value(record.fields(), "sku"));
        String rawName = blankToNull(header.value(record.fields(), "name"));
        if (parsed.draft() == null) {
            return new ImportRow(record.line(), rawSku, rawName, null, parsed.issues(), false);
        }
        DraftCheck check = catalog.check(parsed.draft());
        List<RowIssue> issues = new ArrayList<>(parsed.issues());
        for (Violation violation : check.violations()) {
            String column = column(violation.field());
            if (!parsed.hasErrorIn(column)) {
                issues.add(RowIssue.error(
                        IssueCode.INVALID_VALUE,
                        column,
                        header.value(record.fields(), column),
                        column + " " + violation.message()));
            }
        }
        boolean valid = check.valid() && !parsed.hasErrors();
        String sku = check.sku() != null ? check.sku() : rawSku;
        return new ImportRow(record.line(), sku, rawName, valid ? check.normalized() : null, issues, false);
    }

    private static void settle(ImportRow row, ImportDecision decision) {
        switch (decision) {
            case CREATE -> row.decide(RowOutcome.CREATE);
            case UPDATE -> row.decide(RowOutcome.UPDATE);
            case UNCHANGED -> row.decide(RowOutcome.UNCHANGED);
            case ARCHIVED ->
                row.reject(RowIssue.error(
                        IssueCode.ARCHIVED_PRODUCT,
                        "sku",
                        row.sku(),
                        "SKU " + row.sku() + " belongs to an archived product; restore it before importing changes"));
        }
    }

    private ParsedFile read(byte[] content) {
        if (content.length == 0) {
            return ParsedFile.failed(FileIssue.error(IssueCode.EMPTY_FILE, "The file is empty"));
        }
        try (CsvReader reader = CsvReader.utf8(new ByteArrayInputStream(content))) {
            CsvRecord headerRecord = reader.read();
            if (headerRecord == null) {
                return ParsedFile.failed(FileIssue.error(IssueCode.EMPTY_FILE, "The file is empty"));
            }
            ProductCsvHeader header = ProductCsvHeader.resolve(headerRecord.fields());
            if (!header.isUsable()) {
                return new ParsedFile(null, List.of(), header.issues());
            }
            List<CsvRecord> records = new ArrayList<>();
            for (CsvRecord record = reader.read(); record != null; record = reader.read()) {
                if (records.size() == properties.maxRows()) {
                    return ParsedFile.failed(FileIssue.error(
                            IssueCode.TOO_MANY_ROWS,
                            "The file has more than " + properties.maxRows()
                                    + " data rows; split it into smaller files"));
                }
                records.add(record);
            }
            if (records.isEmpty()) {
                return ParsedFile.failed(
                        FileIssue.error(IssueCode.NO_DATA_ROWS, "The file has a header but no data rows"));
            }
            return new ParsedFile(header, records, header.issues());
        } catch (CsvFormatException e) {
            return ParsedFile.failed(FileIssue.error(IssueCode.MALFORMED_CSV, e.getMessage()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String column(String field) {
        return "weightKg".equals(field) ? "weight_kg" : field;
    }

    private static @Nullable String blankToNull(String value) {
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    private record ParsedFile(@Nullable ProductCsvHeader header, List<CsvRecord> records, List<FileIssue> issues) {

        static ParsedFile failed(FileIssue issue) {
            return new ParsedFile(null, List.of(), List.of(issue));
        }
    }
}
