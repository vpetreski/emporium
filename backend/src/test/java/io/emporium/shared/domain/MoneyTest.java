package io.emporium.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MoneyTest {

    @Test
    void normalisesToTwoDecimalPlaces() {
        assertThat(Money.of("18.7").toString()).isEqualTo("18.70");
        assertThat(Money.of("100").toString()).isEqualTo("100.00");
        assertThat(Money.of("19.990")).isEqualTo(Money.of("19.99"));
    }

    @Test
    void addsAndMultipliesWithoutFloatingPointError() {
        Money total = Money.of("0.10").plus(Money.of("0.20")).times(3);
        assertThat(total).isEqualTo(Money.of("0.90"));
    }

    @Test
    void rejectsNegativeAmounts() {
        assertThatThrownBy(() -> Money.of(new BigDecimal("-0.01")))
                .isInstanceOf(InvalidValueException.class)
                .hasMessage("must not be negative");
    }

    @Test
    void rejectsSubCentPrecisionInsteadOfRounding() {
        assertThatThrownBy(() -> Money.of("19.999"))
                .isInstanceOf(InvalidValueException.class)
                .hasMessage("must have at most 2 decimal places");
    }

    @ParameterizedTest
    @ValueSource(strings = {"10000000000", "1e100000000", "1e2147483647"})
    void rejectsAmountsTooLargeToStoreWithoutWritingThemOut(String value) {
        assertThatThrownBy(() -> Money.of(value))
                .isInstanceOf(InvalidValueException.class)
                .hasMessage("must have at most 10 digits before the decimal point");
        assertThat(Money.of("9999999999.99").toString()).isEqualTo("9999999999.99");
    }

    @ParameterizedTest
    @ValueSource(strings = {"free", "$29.99", "", "1,299.00"})
    void rejectsTextThatIsNotADecimal(String value) {
        assertThatThrownBy(() -> Money.of(value)).isInstanceOf(InvalidValueException.class);
    }

    @Test
    void comparesByValue() {
        assertThat(Money.of("10.00")).isGreaterThan(Money.of("9.99"));
        assertThat(Money.ZERO.isZero()).isTrue();
    }
}
