package io.emporium.shared.domain;

import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

public final class PlainText {

    private static final Pattern MARKUP = Pattern.compile("<\\s*(?:!|[/?]?\\s*[A-Za-z])");

    private PlainText() {}

    public static boolean containsMarkup(String value) {
        return MARKUP.matcher(value).find();
    }

    public static boolean containsControlCharacters(String value, boolean allowLineBreaks) {
        return value.chars().anyMatch(c -> Character.isISOControl(c) && !(allowLineBreaks && isLineBreakOrTab(c)));
    }

    public static @Nullable String requirePrintable(String name, @Nullable String value) {
        if (value != null && containsControlCharacters(value, true)) {
            throw new InvalidValueException(name + " must not contain control characters");
        }
        return value;
    }

    private static boolean isLineBreakOrTab(int c) {
        return c == '\n' || c == '\r' || c == '\t';
    }
}
