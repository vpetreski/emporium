package io.emporium.ordering.web;

import io.emporium.ordering.application.QuoteService;
import io.emporium.shared.domain.Violations;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CartController {

    private final QuoteService quotes;

    CartController(QuoteService quotes) {
        this.quotes = quotes;
    }

    @PostMapping("/api/v1/cart/quote")
    QuoteResponse quote(@Valid @RequestBody QuoteRequest request) {
        Violations violations = new Violations();
        var lines = violations.capture(
                "lines",
                () -> request.lines().stream().map(CartLineRequest::toCartLine).toList());
        violations.throwIfAny();
        return QuoteResponse.from(quotes.quote(lines));
    }
}
