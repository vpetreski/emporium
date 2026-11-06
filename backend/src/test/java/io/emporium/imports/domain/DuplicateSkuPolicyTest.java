package io.emporium.imports.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.emporium.catalog.api.ProductDraft;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class DuplicateSkuPolicyTest {

    @Test
    void theLastOccurrenceOfASkuWins() {
        ImportRow original = row(11, "BS-021", "59.99");
        ImportRow conflicting = row(56, "BS-021", "49.99");
        ImportRow repeat = row(89, "BS-021", "59.99");
        ImportRow unrelated = row(12, "TS-041", "14.99");

        DuplicateSkuPolicy.apply(List.of(original, unrelated, conflicting, repeat));

        assertThat(original.toResult().outcome()).isEqualTo(RowOutcome.SUPERSEDED);
        assertThat(original.toResult().issues().getFirst().message())
                .isEqualTo(
                        "SKU BS-021 appears again on line 89 with identical values; that later row is the one applied");
        assertThat(conflicting.toResult().issues().getFirst().message())
                .isEqualTo(
                        "SKU BS-021 appears again on line 89 with different values; the last occurrence in the file wins");
        assertThat(repeat.isPending()).isTrue();
        assertThat(unrelated.isPending()).isTrue();
    }

    @Test
    void aRejectedLastOccurrenceLeavesTheSkuUnchanged() {
        ImportRow valid = row(2, "RS-001", "89.99");
        ImportRow rejected = new ImportRow(
                36,
                "RS-001",
                "Running Shoes",
                null,
                List.of(RowIssue.error(IssueCode.INVALID_NUMBER, "price", "free", "bad price")),
                false);

        DuplicateSkuPolicy.apply(List.of(valid, rejected));

        assertThat(valid.toResult().outcome()).isEqualTo(RowOutcome.SUPERSEDED);
        assertThat(valid.toResult().issues().getFirst().message())
                .endsWith("which is rejected, so this SKU is left unchanged");
        assertThat(rejected.toResult().outcome()).isEqualTo(RowOutcome.REJECTED);
    }

    private static ImportRow row(int line, String sku, String price) {
        ProductDraft draft = new ProductDraft(
                sku, "Bluetooth Speaker", "Portable", "Electronics", new BigDecimal(price), 110, new BigDecimal("0.8"));
        return new ImportRow(line, sku, "Bluetooth Speaker", draft, List.of(), false);
    }
}
