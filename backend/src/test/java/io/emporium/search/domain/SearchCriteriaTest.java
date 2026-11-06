package io.emporium.search.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.emporium.shared.domain.Money;
import io.emporium.shared.domain.PageQuery;
import org.junit.jupiter.api.Test;

class SearchCriteriaTest {

    @Test
    void splitsTextIntoSafeSearchTerms() {
        SearchCriteria criteria = criteria("  USB-C cable & 'quotes':* ");

        assertThat(criteria.terms()).containsExactly("usb", "c", "cable", "quotes");
        assertThat(criteria.hasText()).isTrue();
    }

    @Test
    void treatsPunctuationOnlyTextAsNoText() {
        assertThat(criteria("!!! ***").hasText()).isFalse();
        assertThat(criteria("   ").text()).isNull();
    }

    @Test
    void rejectsAnInvertedPriceRange() {
        assertThatThrownBy(() -> new SearchCriteria(
                        null, null, Money.of("50"), Money.of("10"), false, SortOrder.RELEVANCE, new PageQuery(0, 10)))
                .hasMessage("minPrice must not be greater than maxPrice");
    }

    private static SearchCriteria criteria(String text) {
        return new SearchCriteria(text, null, null, null, false, SortOrder.RELEVANCE, new PageQuery(0, 10));
    }
}
