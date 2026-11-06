package io.emporium.ordering.domain;

import io.emporium.shared.domain.DomainException;
import io.emporium.shared.domain.ErrorCode;
import io.emporium.shared.domain.Money;
import java.util.Map;

public class PriceChangedException extends DomainException {

    private final Map<String, Object> details;

    public PriceChangedException(Money expectedTotal, Money currentTotal) {
        super(
                ErrorCode.PRICE_CHANGED,
                "Prices changed since the cart was priced: the total is now " + currentTotal + " USD instead of "
                        + expectedTotal + " USD");
        this.details = Map.of("expectedTotal", expectedTotal.toString(), "currentTotal", currentTotal.toString());
    }

    @Override
    public Map<String, Object> details() {
        return details;
    }
}
