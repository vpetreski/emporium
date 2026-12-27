package io.emporium.imports.parser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CsvReaderTest {

    @Test
    void readsQuotedFieldsWithCommasAndEscapedQuotes() throws Exception {
        List<CsvRecord> records = readAll("\"Comma, In Product Name\",CI-001\r\n\"Quote \"\"Inside\"\" Name\",QI-001");

        assertThat(records)
                .extracting(CsvRecord::fields)
                .containsExactly(
                        List.of("Comma, In Product Name", "CI-001"), List.of("Quote \"Inside\" Name", "QI-001"));
    }

    @Test
    void tracksPhysicalLineNumbersAcrossEmbeddedLineBreaks() throws Exception {
        List<CsvRecord> records = readAll("a,b\n\"multi\nline\",x\nlast,y\n");

        assertThat(records).extracting(CsvRecord::line).containsExactly(1, 2, 4);
        assertThat(records.get(1).fields()).containsExactly("multi\nline", "x");
    }

    @Test
    void acceptsCrLfLfAndCrLineEndingsAndAMissingFinalNewline() throws Exception {
        assertThat(readAll("a\r\nb\nc\rd"))
                .extracting(r -> r.fields().getFirst())
                .containsExactly("a", "b", "c", "d");
        assertThat(readAll("a\r\n")).hasSize(1);
    }

    @Test
    void keepsEmptyFieldsAndRecognisesBlankRecords() throws Exception {
        CsvRecord record = readAll(",,,,,,").getFirst();

        assertThat(record.fields()).hasSize(7).allMatch(String::isEmpty);
        assertThat(record.isBlank()).isTrue();
    }

    @Test
    void preservesNonAsciiTextAndSkipsAByteOrderMark() throws Exception {
        CsvRecord record = readAll("﻿name,description\n").getFirst();
        CsvRecord text = readAll("\"Stainless steel, 1L — keeps drinks cold for 24hrs™\"")
                .getFirst();

        assertThat(record.fields()).containsExactly("name", "description");
        assertThat(text.fields()).containsExactly("Stainless steel, 1L — keeps drinks cold for 24hrs™");
    }

    @Test
    void reportsAnUnclosedQuoteWithTheLineWhereItStarted() {
        assertThatThrownBy(() -> readAll("ok,1\n\"never closed,2\nmore"))
                .isInstanceOfSatisfying(
                        CsvFormatException.class, e -> assertThat(e.line()).isEqualTo(2))
                .hasMessage("Line 2: a quoted field is never closed");
    }

    @Test
    void reportsTextAfterAClosingQuote() {
        assertThatThrownBy(() -> readAll("\"quoted\"tail,1"))
                .hasMessage("Line 1: unexpected text after a closing quote");
    }

    @Test
    void rejectsBytesThatAreNotUtf8() {
        byte[] latin1 = "café,1".getBytes(StandardCharsets.ISO_8859_1);

        assertThatThrownBy(() -> readAll(latin1)).hasMessageContaining("not valid UTF-8");
    }

    @Test
    void rejectsNulCharacters() {
        assertThatThrownBy(() -> readAll("name,sku\nDesk\0Lamp,DL-1"))
                .hasMessage("Line 2: the file contains a NUL character; save it as UTF-8 text");
    }

    private static List<CsvRecord> readAll(String text) throws Exception {
        return readAll(text.getBytes(StandardCharsets.UTF_8));
    }

    private static List<CsvRecord> readAll(byte[] bytes) throws Exception {
        List<CsvRecord> records = new ArrayList<>();
        try (CsvReader reader = CsvReader.utf8(new ByteArrayInputStream(bytes))) {
            CsvRecord record;
            while ((record = reader.read()) != null) {
                records.add(record);
            }
        }
        return records;
    }
}
