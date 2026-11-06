package io.emporium.shared.domain;

import java.util.regex.Pattern;

public final class PlainText {

    private static final Pattern MARKUP = Pattern.compile("<\\s*(?:!|[/?]?\\s*[A-Za-z])");

    private PlainText() {}

    public static boolean containsMarkup(String value) {
        return MARKUP.matcher(value).find();
    }

    public static boolean containsControlCharacters(String value, boolean allowLineBreaks) {
        return value.chars().anyMatch(c -> Character.isISOControl(c) && !(allowLineBreaks && isLineBreakOrTab(c)));
    }

    private static boolean isLineBreakOrTab(int c) {
        return c == '\n' || c == '\r' || c == '\t';
    }
}
