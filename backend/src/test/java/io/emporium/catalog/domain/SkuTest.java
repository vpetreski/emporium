package io.emporium.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.emporium.shared.domain.InvalidValueException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SkuTest {

    @Test
    void trimsAndUppercases() {
        assertThat(new Sku("  rs-001 ")).isEqualTo(new Sku("RS-001"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "RS 001", "RS--001", "-RS", "RS-", "RS/001", "<b>"})
    void rejectsMalformedValues(String value) {
        assertThatThrownBy(() -> new Sku(value)).isInstanceOf(InvalidValueException.class);
    }

    @Test
    void rejectsMissingAndOverlongValues() {
        assertThatThrownBy(() -> new Sku(null)).hasMessage("is required");
        assertThatThrownBy(() -> new Sku("A".repeat(65))).hasMessage("must be at most 64 characters");
    }
}
