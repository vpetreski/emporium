package io.emporium.payments.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import io.emporium.payments.api.DeclineReason;
import io.emporium.payments.api.PaymentCard;
import io.emporium.payments.api.PaymentRequest;
import io.emporium.payments.api.PaymentResult;
import io.emporium.shared.domain.Money;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FakePaymentGatewayTest {

    private final FakePaymentGateway gateway =
            new FakePaymentGateway(Clock.fixed(Instant.parse("2026-11-06T12:00:00Z"), ZoneOffset.UTC));

    @Test
    void approvesTheApprovalTestCard() {
        assertThat(authorize(FakePaymentGateway.APPROVED_CARD, 2030))
                .isInstanceOfSatisfying(
                        PaymentResult.Approved.class,
                        approved -> assertThat(approved.reference()).matches("pay_[0-9a-f]{24}"));
    }

    @Test
    void declinesTheDeclineAndInsufficientFundsTestCards() {
        assertThat(authorize(FakePaymentGateway.DECLINED_CARD, 2030))
                .isEqualTo(new PaymentResult.Declined(DeclineReason.CARD_DECLINED));
        assertThat(authorize(FakePaymentGateway.INSUFFICIENT_FUNDS_CARD, 2030))
                .isEqualTo(new PaymentResult.Declined(DeclineReason.INSUFFICIENT_FUNDS));
        assertThat(authorize("5555555555554444", 2030))
                .isEqualTo(new PaymentResult.Declined(DeclineReason.CARD_DECLINED));
    }

    @Test
    void declinesExpiredCards() {
        assertThat(authorize(FakePaymentGateway.APPROVED_CARD, 2025))
                .isEqualTo(new PaymentResult.Declined(DeclineReason.EXPIRED_CARD));
    }

    private PaymentResult authorize(String number, int expiryYear) {
        PaymentCard card = new PaymentCard(number, 10, expiryYear, "123", "Ada Lovelace");
        return gateway.authorize(new PaymentRequest(UUID.randomUUID(), Money.of("10.00"), card));
    }
}
