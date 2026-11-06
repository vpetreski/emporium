package io.emporium.imports.parser;

public class CsvFormatException extends Exception {

    private final int line;

    public CsvFormatException(int line, String message) {
        super("Line " + line + ": " + message);
        this.line = line;
    }

    public int line() {
        return line;
    }
}
