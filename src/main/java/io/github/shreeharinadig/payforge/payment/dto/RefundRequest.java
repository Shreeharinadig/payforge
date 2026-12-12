package io.github.shreeharinadig.payforge.payment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Body for a refund. The amount is in minor units (paise), and may be less than the payment. */
public record RefundRequest(
        @NotNull(message = "is required")
        @Positive(message = "must be greater than zero")
        Long amountMinor) {
}
