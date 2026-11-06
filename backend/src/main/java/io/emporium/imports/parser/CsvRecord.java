package io.emporium.imports.parser;

import java.util.List;

public record CsvRecord(int line, List<String> fields) {

    public CsvRecord {
        fields = List.copyOf(fields);
    }

    public boolean isBlank() {
        return fields.stream().allMatch(String::isBlank);
    }
}
