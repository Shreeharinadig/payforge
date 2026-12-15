package io.github.shreeharinadig.payforge.auth;

import io.github.shreeharinadig.payforge.merchant.dto.MerchantRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import io.github.shreeharinadig.payforge.common.validation.SupportedCurrency;
import jakarta.validation.constraints.Email;

/** Body for registering: the merchant's details and a password. */
public record RegisterRequest(
        @NotBlank(message = "is required")
        @Size(min = 2, max = 100, message = "must be 2 to 100 characters")
        String name,

        @NotBlank(message = "is required")
        @Email(message = "must be a valid email address")
        @Size(max = 254, message = "must be at most 254 characters")
        String email,

        @NotBlank(message = "is required")
        @SupportedCurrency
        String settlementCurrency,

        // BCrypt reads at most 72 bytes; limiting to ASCII makes 72 characters exactly that.
        @NotBlank(message = "is required")
        @Size(min = 8, max = 72, message = "must be 8 to 72 characters")
        @Pattern(regexp = "[\\x20-\\x7E]*", message = "must use plain ASCII characters")
        String password) {

    public RegisterRequest {
        name = name == null ? null : name.strip();
        email = email == null ? null : email.strip();
    }

    MerchantRequest details() {
        return new MerchantRequest(name, email, settlementCurrency);
    }

    @Override
    public String toString() {
        return "RegisterRequest[password hidden]"; // never let a password reach a log
    }
}
