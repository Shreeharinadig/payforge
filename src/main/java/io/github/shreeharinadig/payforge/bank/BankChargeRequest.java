package io.github.shreeharinadig.payforge.bank;

import java.util.Objects;
import java.util.UUID;

/**
 * A request to take pretend money.
 *
 * @param paymentId   identifies the payment being charged
 * @param amountMinor amount in the smallest unit (paise), so 10050 means INR 100.50
 */
public record BankChargeRequest(UUID paymentId, long amountMinor) {

    /** A compact constructor: these checks run every time the record is created. */
    public BankChargeRequest {
        Objects.requireNonNull(paymentId, "paymentId is required");
        if (amountMinor <= 0) {
            throw new IllegalArgumentException("amountMinor must be positive");
        }
    }
}
