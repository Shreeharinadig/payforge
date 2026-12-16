package io.github.shreeharinadig.payforge.admin;

import java.time.Instant;

public record AdminTokenResponse(String accessToken, Instant expiresAt) {
}
