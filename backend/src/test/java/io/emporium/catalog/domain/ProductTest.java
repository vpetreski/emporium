package io.emporium.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProductTest {

    private static final Instant CREATED = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant LATER = Instant.parse("2026-01-02T10:00:00Z");

    private final ProductDetails details =
            ProductDetails.of("RS-001", "Running Shoes", "", "Footwear", new BigDecimal("89.99"), 150, null);

    @Test
    void startsActiveAtVersionZero() {
        Product product = Product.create(details, CREATED);

        assertThat(product.isActive()).isTrue();
        assertThat(product.version()).isZero();
        assertThat(product.createdAt()).isEqualTo(product.updatedAt());
    }

    @Test
    void archivingIsIdempotentAndReversible() {
        Product archived = Product.create(details, CREATED).archive(LATER);

        assertThat(archived.status()).isEqualTo(ProductStatus.ARCHIVED);
        assertThat(archived.archive(LATER)).isSameAs(archived);
        assertThat(archived.restore(LATER).isActive()).isTrue();
    }

    @Test
    void revisionKeepsIdentityAndCreationTime() {
        Product product = Product.create(details, CREATED);
        Product revised = product.revise(details.withCategory(new Category("Shoes")), LATER);

        assertThat(revised.id()).isEqualTo(product.id());
        assertThat(revised.createdAt()).isEqualTo(CREATED);
        assertThat(revised.updatedAt()).isEqualTo(LATER);
    }

    @Test
    void categoryDirectoryKeepsTheFirstSpellingOfACategory() {
        CategoryDirectory directory = new CategoryDirectory(List.of(new Category("Home & Office")));

        assertThat(directory.canonical(new Category("home &  office"))).isEqualTo(new Category("Home & Office"));
        assertThat(directory.canonical(new Category("Garden"))).isEqualTo(new Category("Garden"));
        assertThat(directory.canonical(new Category("GARDEN"))).isEqualTo(new Category("Garden"));
    }
}
