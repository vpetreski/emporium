package io.emporium.imports.domain;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class DuplicateSkuPolicy {

    private DuplicateSkuPolicy() {}

    public static void apply(List<ImportRow> rows) {
        Map<String, ImportRow> lastOccurrence = new HashMap<>();
        rows.stream()
                .filter(row -> row.sku() != null && !row.isBlank())
                .forEach(row -> lastOccurrence.put(row.sku(), row));
        for (ImportRow row : rows) {
            if (!row.isPending()) {
                continue;
            }
            ImportRow last = lastOccurrence.get(row.sku());
            if (last != null && last != row) {
                row.supersede(RowIssue.warning(IssueCode.DUPLICATE_SKU, "sku", row.sku(), reason(row, last)));
            }
        }
    }

    private static String reason(ImportRow row, ImportRow last) {
        String prefix = "SKU " + row.sku() + " appears again on line " + last.line();
        if (last.isRejected()) {
            return prefix + ", which is rejected, so this SKU is left unchanged";
        }
        if (Objects.equals(row.draft(), last.draft())) {
            return prefix + " with identical values; that later row is the one applied";
        }
        return prefix + " with different values; the last occurrence in the file wins";
    }
}
