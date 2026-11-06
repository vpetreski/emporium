package io.emporium.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PlainTextTest {

    @ParameterizedTest
    @ValueSource(
            strings = {
                "<script>alert('xss')</script>",
                "<img src=x onerror=alert(1)>",
                "a </b> c",
                "< svg onload=x>",
                "<!-- x -->"
            })
    void detectsMarkup(String value) {
        assertThat(PlainText.containsMarkup(value)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Robert'); DROP TABLE products;--",
                "3 < 5 and 7 > 2",
                "Quote \"Inside\" Name",
                "1L — keeps drinks cold™"
            })
    void acceptsOrdinaryText(String value) {
        assertThat(PlainText.containsMarkup(value)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"line\u0000break", "bell\u0007"})
    void detectsControlCharacters(String value) {
        assertThat(PlainText.containsControlCharacters(value, true)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"first line\nsecond line", "tab\tseparated"})
    void allowsLineBreaksWhenAsked(String value) {
        assertThat(PlainText.containsControlCharacters(value, true)).isFalse();
        assertThat(PlainText.containsControlCharacters(value, false)).isTrue();
    }
}
