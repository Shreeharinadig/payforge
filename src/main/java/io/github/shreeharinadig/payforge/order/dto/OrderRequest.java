package io.github.shreeharinadig.payforge.order.dto;

import io.github.shreeharinadig.payforge.common.validation.SupportedCurrency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Body for creating an order. It has no status, so a client cannot choose it.
 * {@code amountMinor} is a {@code Long}, not {@code long}: a missing value then stays
 * null and is reported as missing.
 */
public record OrderRequest(
        @NotNull(message = "is required")
        UUID merchantId,

        @NotNull(message = "is required")
        @Positive(message = "must be greater than zero")
        Long amountMinor,

        @NotBlank(message = "is required")
        @SupportedCurrency
        String currency,

        @Size(max = 40, message = "must be at most 40 characters")
        String receipt) {

    // A blank receipt means "no receipt".
    public OrderRequest {
        receipt = receipt == null || receipt.isBlank() ? null : receipt.strip();
    }
}
