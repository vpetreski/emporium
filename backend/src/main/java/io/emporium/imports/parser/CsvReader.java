package io.emporium.imports.parser;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

public final class CsvReader implements Closeable {

    private static final int END = -1;
    private static final int NONE = -2;
    private static final int NUL = 0;
    private static final int BYTE_ORDER_MARK = '﻿';

    private final Reader reader;
    private int line = 1;
    private int pushedBack = NONE;
    private boolean started;

    public CsvReader(Reader reader) {
        this.reader = reader instanceof BufferedReader ? reader : new BufferedReader(reader);
    }

    public static CsvReader utf8(InputStream input) {
        CharsetDecoder decoder = StandardCharsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        return new CsvReader(new InputStreamReader(input, decoder));
    }

    public @Nullable CsvRecord read() throws CsvFormatException {
        int first = next();
        if (first == END) {
            return null;
        }
        pushedBack = first;
        int recordLine = line;
        List<String> fields = new ArrayList<>();
        boolean moreFields;
        do {
            moreFields = readField(fields);
        } while (moreFields);
        return new CsvRecord(recordLine, fields);
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }

    private boolean readField(List<String> fields) throws CsvFormatException {
        StringBuilder value = new StringBuilder();
        int c = next();
        if (c == '"') {
            int openedOn = line;
            while (true) {
                c = next();
                if (c == END) {
                    throw new CsvFormatException(openedOn, "a quoted field is never closed");
                }
                if (c == '"') {
                    int following = next();
                    if (following == '"') {
                        value.append('"');
                        continue;
                    }
                    fields.add(value.toString());
                    return endOfField(following, openedOn);
                }
                if (c == '\n') {
                    line++;
                }
                value.append((char) c);
            }
        }
        while (c != END && c != ',' && c != '\n' && c != '\r') {
            value.append((char) c);
            c = next();
        }
        fields.add(value.toString());
        return endOfField(c, line);
    }

    private boolean endOfField(int c, int fieldLine) throws CsvFormatException {
        switch (c) {
            case ',' -> {
                return true;
            }
            case END -> {
                return false;
            }
            case '\n' -> {
                line++;
                return false;
            }
            case '\r' -> {
                int following = next();
                if (following != '\n') {
                    pushedBack = following;
                }
                line++;
                return false;
            }
            default -> throw new CsvFormatException(fieldLine, "unexpected text after a closing quote");
        }
    }

    private int next() throws CsvFormatException {
        if (pushedBack != NONE) {
            int c = pushedBack;
            pushedBack = NONE;
            return c;
        }
        try {
            int c = reader.read();
            if (!started) {
                started = true;
                if (c == BYTE_ORDER_MARK) {
                    c = reader.read();
                }
            }
            if (c == NUL) {
                throw new CsvFormatException(line, "the file contains a NUL character; save it as UTF-8 text");
            }
            return c;
        } catch (CharacterCodingException e) {
            throw new CsvFormatException(line, "the file is not valid UTF-8 text");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
