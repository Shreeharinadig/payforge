package io.github.shreeharinadig.payforge.common.api;

import java.time.Instant;

/** The common shape of every API response. Exactly one of data and error is set. */
public record ApiResponse<T>(Instant timestamp, T data, ApiError error) {

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(Instant.now(), data, null);
    }

    public static ApiResponse<Void> failure(ApiError error) {
        return new ApiResponse<>(Instant.now(), null, error);
    }
}
