package io.emporium.catalog.domain;

import io.emporium.shared.domain.InvalidValueException;
import io.emporium.shared.domain.Money;
import io.emporium.shared.domain.Violations;
import java.math.BigDecimal;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public record ProductDetails(
        Sku sku,
        ProductName name,
        Description description,
        Category category,
        Money price,
        Stock stock,
        @Nullable Weight weight) {

    public static final BigDecimal MAX_PRICE = new BigDecimal("1000000.00");

    public ProductDetails {
        Objects.requireNonNull(sku, "sku");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(price, "price");
        Objects.requireNonNull(stock, "stock");
    }

    public static ProductDetails of(
            @Nullable String sku,
            @Nullable String name,
            @Nullable String description,
            @Nullable String category,
            @Nullable BigDecimal price,
            @Nullable Integer stock,
            @Nullable BigDecimal weightKg) {
        Violations violations = new Violations();
        Sku validSku = violations.capture("sku", () -> new Sku(sku));
        ProductName validName = violations.capture("name", () -> new ProductName(name));
        Description validDescription = violations.capture("description", () -> new Description(description));
        Category validCategory = violations.capture("category", () -> new Category(category));
        Money validPrice = violations.capture("price", () -> price(price));
        Stock validStock = violations.capture("stock", () -> new Stock(Violations.required(stock)));
        Weight validWeight = weightKg == null ? null : violations.capture("weightKg", () -> new Weight(weightKg));
        violations.throwIfAny();
        return new ProductDetails(
                validSku, validName, validDescription, validCategory, validPrice, validStock, validWeight);
    }

    public static Money price(@Nullable BigDecimal amount) {
        Money money = Money.of(Violations.required(amount));
        if (money.amount().compareTo(MAX_PRICE) > 0) {
            throw new InvalidValueException("must be at most " + MAX_PRICE.toPlainString());
        }
        return money;
    }

    public ProductDetails withCategory(Category newCategory) {
        return new ProductDetails(sku, name, description, newCategory, price, stock, weight);
    }
}
