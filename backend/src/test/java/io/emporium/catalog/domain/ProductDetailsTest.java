package io.emporium.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.emporium.shared.domain.Money;
import io.emporium.shared.domain.ValidationFailedException;
import io.emporium.shared.domain.Violation;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProductDetailsTest {

    @Test
    void normalisesEveryField() {
        ProductDetails details = ProductDetails.of(
                " wb-033 ",
                "  Water Bottle ",
                "Stainless steel, 1L — keeps drinks cold for 24hrs™",
                "  Sports   Gear ",
                new BigDecimal("24.9"),
                300,
                new BigDecimal("0.45"));

        assertThat(details.sku().value()).isEqualTo("WB-033");
        assertThat(details.name().value()).isEqualTo("Water Bottle");
        assertThat(details.description().value()).endsWith("24hrs™");
        assertThat(details.category().name()).isEqualTo("Sports Gear");
        assertThat(details.price()).isEqualTo(Money.of("24.90"));
        assertThat(details.weight()).isEqualTo(new Weight(new BigDecimal("0.450")));
    }

    @Test
    void reportsEveryInvalidFieldAtOnce() {
        assertThatThrownBy(() -> ProductDetails.of(
                        "",
                        "<script>alert('xss')</script>",
                        null,
                        null,
                        new BigDecimal("-1"),
                        -5,
                        new BigDecimal("-0.1")))
                .isInstanceOfSatisfying(
                        ValidationFailedException.class,
                        e -> assertThat(e.violations())
                                .extracting(Violation::field)
                                .containsExactly("sku", "name", "category", "price", "stock", "weightKg"));
    }

    @Test
    void acceptsZeroPriceAndZeroWeightAndMissingWeight() {
        ProductDetails giftCard =
                ProductDetails.of("GC-025", "Gift Card", "", "Gifts", BigDecimal.ZERO, 99999, BigDecimal.ZERO);
        ProductDetails keyboard =
                ProductDetails.of("GK-088", "Gaming Keyboard", "", "Electronics", new BigDecimal("129.99"), 45, null);

        assertThat(giftCard.price().isZero()).isTrue();
        assertThat(giftCard.weight()).isEqualTo(new Weight(BigDecimal.ZERO));
        assertThat(keyboard.weight()).isNull();
    }

    @Test
    void keepsSqlLookingTextVerbatim() {
        ProductDetails details = ProductDetails.of(
                "SQL-001", "Robert'); DROP TABLE products;--", "", "Games", new BigDecimal("9.99"), 50, null);

        assertThat(details.name().value()).isEqualTo("Robert'); DROP TABLE products;--");
    }

    @Test
    void rejectsPricesAboveTheCeiling() {
        assertThatThrownBy(() -> ProductDetails.price(new BigDecimal("1000000.01")))
                .hasMessage("must be at most 1000000.00");
    }
}
