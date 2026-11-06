package io.emporium.ordering.application;

import io.emporium.ordering.domain.CartLine;
import io.emporium.payments.api.PaymentCard;
import io.emporium.shared.domain.InvalidValueException;
import io.emporium.shared.domain.Money;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

public record CheckoutCommand(
        List<CartLine> lines, PaymentCard card, @Nullable Money expectedTotal) {

    public CheckoutCommand {
        Objects.requireNonNull(card, "card");
        lines = CartLine.merge(lines);
        if (lines.isEmpty()) {
            throw new InvalidValueException("the cart is empty");
        }
    }

    public String fingerprint() {
        String canonical = lines.stream()
                        .sorted(Comparator.comparing(CartLine::productId))
                        .map(line -> line.productId() + "x" + line.quantity().value())
                        .collect(Collectors.joining(","))
                + "|" + card.brand() + "|" + card.lastFour() + "|" + card.expiryMonth() + "/" + card.expiryYear()
                + "|" + (expectedTotal == null ? "" : expectedTotal.toString());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
