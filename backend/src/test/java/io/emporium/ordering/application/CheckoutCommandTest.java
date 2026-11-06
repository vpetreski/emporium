package io.emporium.ordering.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.emporium.ordering.domain.CartLine;
import io.emporium.ordering.domain.Quantity;
import io.emporium.payments.api.PaymentCard;
import io.emporium.shared.domain.Money;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CheckoutCommandTest {

    private final UUID shoes = UUID.randomUUID();
    private final UUID socks = UUID.randomUUID();
    private final PaymentCard card = new PaymentCard("4242424242424242", 12, 2030, "123", "Ada Lovelace");

    @Test
    void theFingerprintIgnoresLineOrderAndTheCardSecrets() {
        CheckoutCommand first = command(List.of(line(shoes, 1), line(socks, 2)), card);
        CheckoutCommand reordered = command(List.of(line(socks, 2), line(shoes, 1)), card);
        CheckoutCommand otherCvc = command(
                List.of(line(shoes, 1), line(socks, 2)), new PaymentCard("4242424242424242", 12, 2030, "999", "Ada"));

        assertThat(first.fingerprint())
                .hasSize(64)
                .isEqualTo(reordered.fingerprint())
                .isEqualTo(otherCvc.fingerprint());
    }

    @Test
    void theFingerprintChangesWhenTheOrderChanges() {
        CheckoutCommand original = command(List.of(line(shoes, 1)), card);

        assertThat(command(List.of(line(shoes, 2)), card).fingerprint()).isNotEqualTo(original.fingerprint());
        assertThat(new CheckoutCommand(List.of(line(shoes, 1)), card, Money.of("10")).fingerprint())
                .isNotEqualTo(original.fingerprint());
    }

    private static CheckoutCommand command(List<CartLine> lines, PaymentCard card) {
        return new CheckoutCommand(lines, card, null);
    }

    private static CartLine line(UUID product, int quantity) {
        return new CartLine(product, new Quantity(quantity));
    }
}
