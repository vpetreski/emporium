package io.emporium.imports.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.emporium.imports.parser.CsvRecord;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProductRowParserTest {

    private final ProductRowParser parser = new ProductRowParser(ProductCsvHeader.resolve(ProductCsvHeader.COLUMNS));

    @Test
    void stripsADollarSignWithAWarning() {
        ParsedRow row = parse("Wireless Mouse", "WM-042", "Electronics", "$29.99", "75", "0.12");

        assertThat(row.draft().price()).isEqualByComparingTo("29.99");
        assertThat(row.issues()).extracting(RowIssue::code).containsExactly(IssueCode.CURRENCY_SYMBOL_REMOVED);
        assertThat(row.hasErrors()).isFalse();
    }

    @Test
    void rejectsWordsInPlaceOfAPrice() {
        ParsedRow row = parse("Yoga Mat", "YM-015", "Sports", "free", "200", "1.2");

        assertThat(row.hasErrorIn("price")).isTrue();
        assertThat(row.issues().getFirst().message()).startsWith("price must be a decimal amount");
    }

    @Test
    void warnsAboutZeroPricesMissingWeightsAndMissingCategories() {
        ParsedRow mysteryBox = parse("Mystery Box", "MB-001", "Gifts", "0.00", "50", "1.0");
        ParsedRow keyboard = parse("Gaming Keyboard", "GK-088", "Electronics", "129.99", "45", "");
        ParsedRow giftCard = parse("Gift Card", "GC-025", "", "25.00", "99999", "0");

        assertThat(mysteryBox.issues()).extracting(RowIssue::code).containsExactly(IssueCode.ZERO_PRICE);
        assertThat(keyboard.draft().weightKg()).isNull();
        assertThat(keyboard.issues()).extracting(RowIssue::code).containsExactly(IssueCode.WEIGHT_MISSING);
        assertThat(giftCard.draft().category()).isEqualTo("Uncategorized");
        assertThat(giftCard.draft().weightKg()).isEqualTo(BigDecimal.ZERO);
        assertThat(giftCard.issues()).extracting(RowIssue::code).containsExactly(IssueCode.CATEGORY_DEFAULTED);
    }

    @Test
    void leavesRangeChecksToTheCatalogue() {
        ParsedRow row = parse("Desk Lamp", "DL-007", "Home & Office", "45.50", "-5", "2.1");

        assertThat(row.draft().stock()).isEqualTo(-5);
        assertThat(row.issues()).isEmpty();
    }

    @Test
    void rejectsFractionalStock() {
        assertThat(parse("Lamp", "L-1", "Home", "1.00", "2.5", "1").hasErrorIn("stock"))
                .isTrue();
    }

    @Test
    void recognisesBlankRowsAndWrongFieldCounts() {
        assertThat(parser.parse(new CsvRecord(62, List.of("", "", "", "", "", "", "")))
                        .blank())
                .isTrue();
        assertThat(parser.parse(new CsvRecord(9, List.of("only", "three", "fields")))
                        .issues())
                .extracting(RowIssue::code)
                .containsExactly(IssueCode.FIELD_COUNT_MISMATCH);
    }

    @Test
    void resolvesHeadersCaseInsensitivelyAndReportsUnknownAndMissingColumns() {
        ProductCsvHeader header = ProductCsvHeader.resolve(List.of(" Name ", "SKU", "Price", "colour"));

        assertThat(header.isUsable()).isFalse();
        assertThat(header.issues())
                .extracting(FileIssue::code)
                .containsExactly(
                        IssueCode.UNKNOWN_COLUMN,
                        IssueCode.MISSING_COLUMN,
                        IssueCode.MISSING_COLUMN,
                        IssueCode.MISSING_COLUMN,
                        IssueCode.MISSING_COLUMN);
    }

    private ParsedRow parse(String name, String sku, String category, String price, String stock, String weight) {
        return parser.parse(new CsvRecord(2, List.of(name, sku, "description", category, price, stock, weight)));
    }
}
