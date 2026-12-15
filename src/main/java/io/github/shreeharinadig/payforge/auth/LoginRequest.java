package io.github.shreeharinadig.payforge.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "is required") @Size(max = 254) String email,
        @NotBlank(message = "is required") @Size(max = 72) String password) {

    @Override
    public String toString() {
        return "LoginRequest[hidden]";
    }
}
