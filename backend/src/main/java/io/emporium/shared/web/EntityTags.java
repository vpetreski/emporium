package io.emporium.shared.web;

import io.emporium.shared.domain.InvalidValueException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

public final class EntityTags {

    private static final Pattern STRONG_TAG = Pattern.compile("\"(\\d{1,18})\"");

    private EntityTags() {}

    public static String of(long version) {
        return "\"" + version + "\"";
    }

    public static long requiredVersion(@Nullable String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw new PreconditionRequiredException();
        }
        Matcher matcher = STRONG_TAG.matcher(ifMatch.strip());
        if (!matcher.matches()) {
            throw new InvalidValueException("If-Match must contain a single entity tag such as \"3\"");
        }
        return Long.parseLong(matcher.group(1));
    }
}
