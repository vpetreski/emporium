package io.emporium.ordering.web;

import io.emporium.ordering.domain.CartLine;
import io.emporium.ordering.domain.Quantity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

record CartLineRequest(
        @NotNull UUID productId,
        @NotNull @Min(1) @Max(Quantity.MAX_PER_LINE) Integer quantity) {

    CartLine toCartLine() {
        return new CartLine(productId, new Quantity(quantity));
    }
}
