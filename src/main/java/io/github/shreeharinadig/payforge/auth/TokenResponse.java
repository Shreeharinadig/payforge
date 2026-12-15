package io.github.shreeharinadig.payforge.auth;

import java.time.Instant;
import java.util.UUID;

/** Send the token as {@code Authorization: Bearer <accessToken>}. */
public record TokenResponse(String accessToken, Instant expiresAt, UUID merchantId) {
}
