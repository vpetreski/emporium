package io.emporium.ordering.web;

import io.emporium.ordering.application.CheckoutCommand;
import io.emporium.ordering.domain.CartLine;
import io.emporium.payments.api.PaymentCard;
import io.emporium.shared.domain.Money;
import io.emporium.shared.domain.Violations;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

record CheckoutRequest(
        @NotNull @Size(min = 1, max = 50) List<@Valid @NotNull CartLineRequest> lines,
        @NotNull @Valid CardRequest card,
        @Nullable BigDecimal expectedTotal) {

    CheckoutCommand toCommand() {
        Violations violations = new Violations();
        List<CartLine> cartLines = violations.capture(
                "lines",
                () -> CartLine.merge(
                        lines.stream().map(CartLineRequest::toCartLine).toList()));
        PaymentCard paymentCard = violations.capture(
                "card",
                () -> new PaymentCard(
                        card.number(), card.expiryMonth(), card.expiryYear(), card.cvc(), card.holderName()));
        Money expected =
                expectedTotal == null ? null : violations.capture("expectedTotal", () -> Money.of(expectedTotal));
        violations.throwIfAny();
        return new CheckoutCommand(cartLines, paymentCard, expected);
    }

    record CardRequest(
            @NotBlank String number,
            @NotNull Integer expiryMonth,
            @NotNull Integer expiryYear,
            @NotBlank String cvc,
            @NotBlank String holderName) {}
}
