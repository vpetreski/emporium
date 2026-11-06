package io.emporium.payments.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PaymentCardTest {

    @Test
    void normalisesTheNumberAndExposesOnlyBrandAndLastFourDigits() {
        PaymentCard card = new PaymentCard("4242 4242 4242 4242", 12, 2030, "123", " Ada Lovelace ");

        assertThat(card.number()).isEqualTo("4242424242424242");
        assertThat(card.brand()).isEqualTo("VISA");
        assertThat(card.lastFour()).isEqualTo("4242");
        assertThat(card.holderName()).isEqualTo("Ada Lovelace");
        assertThat(card.toString()).isEqualTo("PaymentCard[VISA ending 4242]").doesNotContain("123");
        assertThat(new PaymentCard("5555555555554444", 1, 2030, "123", "A").brand())
                .isEqualTo("MASTERCARD");
    }

    @ParameterizedTest
    @ValueSource(strings = {"4242424242424241", "1234", "abcd efgh ijkl mnop", ""})
    void rejectsNumbersThatFailTheLuhnCheck(String number) {
        assertThatThrownBy(() -> new PaymentCard(number, 12, 2030, "123", "Ada"))
                .hasMessage("card number is not valid");
    }

    @Test
    void validatesExpiryAndSecurityCode() {
        assertThatThrownBy(() -> new PaymentCard("4242424242424242", 13, 2030, "123", "Ada"))
                .hasMessage("expiry month must be between 1 and 12");
        assertThatThrownBy(() -> new PaymentCard("4242424242424242", 12, 2030, "12", "Ada"))
                .hasMessage("security code must be 3 or 4 digits");
        assertThat(new PaymentCard("4242424242424242", 10, 2026, "123", "Ada").isExpiredAt(YearMonth.of(2026, 11)))
                .isTrue();
    }
}
