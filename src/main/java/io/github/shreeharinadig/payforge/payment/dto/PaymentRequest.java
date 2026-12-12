package io.github.shreeharinadig.payforge.payment.dto;

import io.github.shreeharinadig.payforge.payment.PaymentMethod;
import jakarta.validation.constraints.NotNull;

/** Body for paying an order. There is no amount: it always comes from the order. */
public record PaymentRequest(
        @NotNull(message = "is required")
        PaymentMethod method) {
}
