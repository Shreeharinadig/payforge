package io.github.shreeharinadig.payforge.merchant.dto;

import io.github.shreeharinadig.payforge.common.validation.SupportedCurrency;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body for POST (create) and PUT (replace). Both need every field.
 * It has no id or createdAt, so a client cannot choose them.
 */
public record MerchantRequest(
        @NotBlank(message = "is required")
        @Size(min = 2, max = 100, message = "must be 2 to 100 characters")
        String name,

        @NotBlank(message = "is required")
        @Email(message = "must be a valid email address")
        @Size(max = 254, message = "must be at most 254 characters")
        String email,

        @NotBlank(message = "is required")
        @SupportedCurrency
        String settlementCurrency) {

    // Trim before validation, so "  a  " is judged as "a".
    public MerchantRequest {
        name = name == null ? null : name.strip();
        email = email == null ? null : email.strip();
    }
}
