package io.github.shreeharinadig.payforge.payment.dto;

import io.github.shreeharinadig.payforge.payment.Refund;
import java.time.Instant;
import java.util.UUID;

public record RefundResponse(UUID id, UUID paymentId, long amountMinor, String currency, Instant createdAt) {

    /** Call inside a transaction: the payment is loaded lazily. */
    public static RefundResponse from(Refund refund) {
        return new RefundResponse(refund.id(), refund.payment().id(), refund.amountMinor(),
                refund.payment().currency(), refund.createdAt());
    }
}
