package io.github.shreeharinadig.payforge.merchant.dto;

import io.github.shreeharinadig.payforge.common.validation.SupportedCurrency;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body for PATCH (partial update). A field that is missing, or null, stays unchanged.
 * A field that is present must still be valid. Constraints other than not-null ones accept null.
 */
public record MerchantPatchRequest(
        @Size(min = 2, max = 100, message = "must be 2 to 100 characters")
        String name,

        // @Email accepts an empty string, so require at least one non-space character too.
        @Pattern(regexp = ".*\\S.*", message = "must not be blank")
        @Email(message = "must be a valid email address")
        @Size(max = 254, message = "must be at most 254 characters")
        String email,

        @SupportedCurrency
        String settlementCurrency) {

    public MerchantPatchRequest {
        name = name == null ? null : name.strip();
        email = email == null ? null : email.strip();
    }
}
