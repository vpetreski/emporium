package io.emporium.imports.domain;

import io.emporium.catalog.api.ProductDraft;
import io.emporium.imports.parser.CsvRecord;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

public final class ProductRowParser {

    public static final String DEFAULT_CATEGORY = "Uncategorized";

    private static final Pattern DECIMAL = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final Pattern WHOLE_NUMBER = Pattern.compile("[+-]?\\d{1,9}");

    private final ProductCsvHeader header;

    public ProductRowParser(ProductCsvHeader header) {
        this.header = header;
    }

    public ParsedRow parse(CsvRecord record) {
        if (record.isBlank()) {
            return new ParsedRow(record.line(), true, null, List.of());
        }
        List<RowIssue> issues = new ArrayList<>();
        if (record.fields().size() != header.width()) {
            issues.add(RowIssue.error(
                    IssueCode.FIELD_COUNT_MISMATCH,
                    null,
                    null,
                    "Expected " + header.width() + " fields but found "
                            + record.fields().size()));
            return new ParsedRow(record.line(), false, null, issues);
        }
        List<String> fields = record.fields();
        ProductDraft draft = new ProductDraft(
                header.value(fields, "sku"),
                header.value(fields, "name"),
                header.value(fields, "description"),
                category(header.value(fields, "category"), issues),
                price(header.value(fields, "price"), issues),
                stock(header.value(fields, "stock"), issues),
                weight(header.value(fields, "weight_kg"), issues));
        return new ParsedRow(record.line(), false, draft, issues);
    }

    private static String category(String raw, List<RowIssue> issues) {
        if (!raw.isBlank()) {
            return raw;
        }
        issues.add(RowIssue.warning(
                IssueCode.CATEGORY_DEFAULTED,
                "category",
                raw,
                "category is empty, so the product is filed under " + DEFAULT_CATEGORY));
        return DEFAULT_CATEGORY;
    }

    private static @Nullable BigDecimal price(String raw, List<RowIssue> issues) {
        String value = raw.strip();
        if (value.isEmpty()) {
            return null;
        }
        if (value.startsWith("$")) {
            value = value.substring(1).strip();
            issues.add(RowIssue.warning(
                    IssueCode.CURRENCY_SYMBOL_REMOVED,
                    "price",
                    raw,
                    "the leading $ was removed; all prices are in USD"));
        }
        if (!DECIMAL.matcher(value).matches()) {
            issues.add(RowIssue.error(
                    IssueCode.INVALID_NUMBER,
                    "price",
                    raw,
                    "price must be a decimal amount such as 19.99 (use 0.00 for a free product)"));
            return null;
        }
        BigDecimal amount = new BigDecimal(value);
        if (amount.signum() == 0) {
            issues.add(RowIssue.warning(
                    IssueCode.ZERO_PRICE, "price", raw, "price is 0.00, so the product is sold free of charge"));
        }
        return amount;
    }

    private static @Nullable Integer stock(String raw, List<RowIssue> issues) {
        String value = raw.strip();
        if (value.isEmpty()) {
            return null;
        }
        if (!WHOLE_NUMBER.matcher(value).matches()) {
            issues.add(RowIssue.error(IssueCode.INVALID_NUMBER, "stock", raw, "stock must be a whole number"));
            return null;
        }
        return Integer.valueOf(value);
    }

    private static @Nullable BigDecimal weight(String raw, List<RowIssue> issues) {
        String value = raw.strip();
        if (value.isEmpty()) {
            issues.add(RowIssue.warning(
                    IssueCode.WEIGHT_MISSING,
                    "weight_kg",
                    raw,
                    "weight_kg is empty, so shipping cannot be calculated for this product"));
            return null;
        }
        if (!DECIMAL.matcher(value).matches()) {
            issues.add(RowIssue.error(
                    IssueCode.INVALID_NUMBER, "weight_kg", raw, "weight_kg must be a decimal number of kilograms"));
            return null;
        }
        return new BigDecimal(value);
    }
}
