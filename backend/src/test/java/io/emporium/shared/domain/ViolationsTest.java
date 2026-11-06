package io.emporium.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ViolationsTest {

    @Test
    void collectsEveryViolationBeforeFailing() {
        Violations violations = new Violations();

        Money price = violations.capture("price", () -> Money.of("free"));
        Money total = violations.capture("total", () -> Money.of("10.00"));
        Object stock = violations.capture("stock", () -> Violations.required(null));

        assertThat(price).isNull();
        assertThat(total).isEqualTo(Money.of("10"));
        assertThat(stock).isNull();
        assertThatThrownBy(violations::throwIfAny)
                .isInstanceOfSatisfying(
                        ValidationFailedException.class,
                        e -> assertThat(e.violations())
                                .extracting(Violation::field)
                                .containsExactly("price", "stock"));
    }

    @Test
    void pageQueryRejectsOversizedPages() {
        assertThatThrownBy(() -> new PageQuery(0, 101)).hasMessage("size must be between 1 and 100");
        assertThat(new PageQuery(2, 20).offset()).isEqualTo(40);
    }
}
