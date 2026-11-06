package io.emporium.imports.domain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ProductCsvHeader {

    public static final List<String> COLUMNS =
            List.of("name", "sku", "description", "category", "price", "stock", "weight_kg");

    private final Map<String, Integer> positions;
    private final int width;
    private final List<FileIssue> issues;

    private ProductCsvHeader(Map<String, Integer> positions, int width, List<FileIssue> issues) {
        this.positions = Map.copyOf(positions);
        this.width = width;
        this.issues = List.copyOf(issues);
    }

    public static ProductCsvHeader resolve(List<String> header) {
        Map<String, Integer> positions = new HashMap<>();
        List<FileIssue> issues = new ArrayList<>();
        for (int i = 0; i < header.size(); i++) {
            String column = normalise(header.get(i));
            if (positions.containsKey(column)) {
                issues.add(
                        FileIssue.error(IssueCode.DUPLICATE_COLUMN, "Column '" + column + "' appears more than once"));
            } else if (COLUMNS.contains(column)) {
                positions.put(column, i);
            } else {
                positions.put(column, i);
                issues.add(FileIssue.warning(
                        IssueCode.UNKNOWN_COLUMN,
                        "Column '" + header.get(i).strip() + "' is not recognised and is ignored"));
            }
        }
        COLUMNS.stream()
                .filter(column -> !positions.containsKey(column))
                .forEach(column -> issues.add(
                        FileIssue.error(IssueCode.MISSING_COLUMN, "Required column '" + column + "' is missing")));
        return new ProductCsvHeader(positions, header.size(), issues);
    }

    public List<FileIssue> issues() {
        return issues;
    }

    public boolean isUsable() {
        return issues.stream().noneMatch(issue -> issue.severity() == Severity.ERROR);
    }

    public int width() {
        return width;
    }

    public String value(List<String> fields, String column) {
        Integer position = positions.get(column);
        return position == null || position >= fields.size() ? "" : fields.get(position);
    }

    private static String normalise(String column) {
        return column.strip().toLowerCase(Locale.ROOT).replaceAll("[\\s-]+", "_");
    }
}
