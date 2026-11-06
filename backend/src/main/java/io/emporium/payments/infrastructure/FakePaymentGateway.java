package io.emporium.payments.infrastructure;

import io.emporium.payments.api.DeclineReason;
import io.emporium.payments.api.PaymentCard;
import io.emporium.payments.api.PaymentGateway;
import io.emporium.payments.api.PaymentRequest;
import io.emporium.payments.api.PaymentResult;
import java.time.Clock;
import java.time.YearMonth;
import java.util.HexFormat;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class FakePaymentGateway implements PaymentGateway {

    static final String APPROVED_CARD = "4242424242424242";
    static final String DECLINED_CARD = "4000000000000002";
    static final String INSUFFICIENT_FUNDS_CARD = "4000000000009995";

    private static final Logger log = LoggerFactory.getLogger(FakePaymentGateway.class);

    private final Clock clock;

    FakePaymentGateway(Clock clock) {
        this.clock = clock;
    }

    @Override
    public PaymentResult authorize(PaymentRequest request) {
        PaymentCard card = request.card();
        PaymentResult result = decide(card);
        log.info("Payment for order {} of {} USD with {}: {}", request.orderId(), request.amount(), card, result);
        return result;
    }

    private PaymentResult decide(PaymentCard card) {
        if (card.isExpiredAt(YearMonth.now(clock))) {
            return new PaymentResult.Declined(DeclineReason.EXPIRED_CARD);
        }
        return switch (card.number()) {
            case APPROVED_CARD -> new PaymentResult.Approved("pay_" + randomHex());
            case INSUFFICIENT_FUNDS_CARD -> new PaymentResult.Declined(DeclineReason.INSUFFICIENT_FUNDS);
            default -> new PaymentResult.Declined(DeclineReason.CARD_DECLINED);
        };
    }

    private static String randomHex() {
        byte[] bytes = new byte[12];
        ThreadLocalRandom.current().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
